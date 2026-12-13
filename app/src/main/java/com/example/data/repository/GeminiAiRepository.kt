package com.example.data.repository

import android.util.Log
import com.example.data.model.PostContentType
import com.example.data.model.ReplyTone
import com.example.data.model.SocialPlatform
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiAiRepo"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class GeneratedContentPack(
    val title: String,
    val caption: String,
    val description: String,
    val hashtags: List<String>,
    val contentIdeas: List<String>
)

data class GeneratedCommentReply(
    val replyText: String,
    val safetyNote: String,
    val appropriate: Boolean
)

data class CalendarDayIdea(
    val dayLabel: String,
    val platform: String,
    val topic: String,
    val hook: String
)

class GeminiAiRepository {
    private val contentPackSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Compelling video or post title"),
            "caption" to Schema.string(description = "Engaging platform-ready post caption"),
            "description" to Schema.string(description = "Detailed description or pinned CTA"),
            "hashtags" to Schema.array(
                items = Schema.string(),
                description = "5 to 10 relevant hashtags starting with #"
            ),
            "contentIdeas" to Schema.array(
                items = Schema.string(),
                description = "3 follow-up content angle ideas"
            )
        )
    )

    private val commentReplySchema = Schema.obj(
        properties = mapOf(
            "replyText" to Schema.string(description = "Concise, helpful, policy-safe comment reply"),
            "safetyNote" to Schema.string(description = "Brief note confirming tone and brand safety"),
            "appropriate" to Schema.boolean(description = "True if comment is safe to reply to publicly")
        )
    )

    private val calendarSchema = Schema.obj(
        properties = mapOf(
            "days" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "dayLabel" to Schema.string(description = "Day e.g. Monday"),
                        "platform" to Schema.string(description = "YouTube, Instagram, or Facebook"),
                        "topic" to Schema.string(description = "Content topic"),
                        "hook" to Schema.string(description = "Opening hook or format")
                    )
                ),
                description = "5 to 7 scheduled daily content slots"
            )
        )
    )

    private val systemPrompt: Content = content {
        text(
            "You are SocialPilot AI, an expert social media strategist for AI Content Studio. " +
                "Create authentic, concise, high-engagement content tailored to YouTube, Instagram, and Facebook official format guidelines. " +
                "Never fabricate metrics, never include spammy claims, and keep replies respectful and policy-compliant."
        )
    }

    private fun buildTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt
        )

    private fun buildStructuredModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int = 4096
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemPrompt
    )

    private val primaryChatModel by lazy { buildTextModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackChatModel by lazy { buildTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private val primaryContentModel by lazy { buildStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, contentPackSchema) }
    private val fallbackContentModel by lazy { buildStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, contentPackSchema) }

    private val primaryReplyModel by lazy { buildStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, commentReplySchema) }
    private val fallbackReplyModel by lazy { buildStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, commentReplySchema) }

    private val primaryCalendarModel by lazy { buildStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, calendarSchema, 8192) }
    private val fallbackCalendarModel by lazy { buildStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, calendarSchema, 8192) }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; falling back to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateContentPack(
        topic: String,
        contentType: PostContentType,
        tone: ReplyTone
    ): GeneratedContentPack {
        val prompt = """
            Generate a complete social media publishing pack for:
            - Platform: ${contentType.platform.displayName}
            - Format: ${contentType.displayName}
            - Writing Tone: ${tone.displayName}
            - Topic / Brief: $topic
            
            Provide a punchy title, platform-appropriate caption, SEO description, 6-8 clean hashtags starting with #, and 3 follow-up content ideas.
        """.trimIndent()

        val jsonText = runWithFallback(primaryContentModel, fallbackContentModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonText.isBlank()) {
            throw IllegalStateException("AI model returned an empty response.")
        }
        val json = JSONObject(jsonText)
        val hashtagsJson = json.getJSONArray("hashtags")
        val ideasJson = json.getJSONArray("contentIdeas")
        return GeneratedContentPack(
            title = json.getString("title"),
            caption = json.getString("caption"),
            description = json.getString("description"),
            hashtags = (0 until hashtagsJson.length()).map { hashtagsJson.getString(it) },
            contentIdeas = (0 until ideasJson.length()).map { ideasJson.getString(it) }
        )
    }

    suspend fun generateCommentReply(
        platform: SocialPlatform,
        authorName: String,
        postTitle: String,
        commentText: String,
        tone: ReplyTone,
        priorReplies: List<String> = emptyList()
    ): GeneratedCommentReply {
        val priorSnippet = if (priorReplies.isEmpty()) "None" else priorReplies.take(5).joinToString(" | ")
        val prompt = """
            Draft a reply to a ${platform.displayName} comment.
            - Post Title: $postTitle
            - Comment Author: $authorName
            - Comment Text: "$commentText"
            - Requested Tone: ${tone.displayName}
            - Recent replies sent (avoid repeating identical wording): $priorSnippet
            
            Evaluate whether the comment is safe to reply to publicly, avoid duplicate phrasing, and keep the reply concise and helpful.
        """.trimIndent()

        val jsonText = runWithFallback(primaryReplyModel, fallbackReplyModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonText.isBlank()) {
            throw IllegalStateException("AI model returned an empty reply.")
        }
        val json = JSONObject(jsonText)
        return GeneratedCommentReply(
            replyText = json.getString("replyText"),
            safetyNote = json.getString("safetyNote"),
            appropriate = json.optBoolean("appropriate", true)
        )
    }

    suspend fun generateWeeklyCalendar(nicheOrBrand: String): List<CalendarDayIdea> {
        val prompt = """
            Build a 5-day cross-platform content calendar for YouTube, Instagram, and Facebook for:
            "$nicheOrBrand"
            Include varied formats (Shorts, Reels, long-form video, Page discussion) with strong hooks.
        """.trimIndent()

        val jsonText = runWithFallback(primaryCalendarModel, fallbackCalendarModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonText.isBlank()) {
            throw IllegalStateException("AI model returned an empty calendar.")
        }
        val json = JSONObject(jsonText)
        val daysArr = json.getJSONArray("days")
        return (0 until daysArr.length()).map { idx ->
            val item = daysArr.getJSONObject(idx)
            CalendarDayIdea(
                dayLabel = item.getString("dayLabel"),
                platform = item.getString("platform"),
                topic = item.getString("topic"),
                hook = item.getString("hook")
            )
        }
    }

    suspend fun streamAssistantPrompt(
        prompt: String,
        onChunk: (String) -> Unit
    ): String {
        val fullText = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
        if (fullText.isBlank()) {
            throw IllegalStateException("AI Assistant returned an empty response.")
        }
        return fullText
    }
}
