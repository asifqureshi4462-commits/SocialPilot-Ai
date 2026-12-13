package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AppNotification
import com.example.data.model.AuditLogEntry
import com.example.data.model.AutomationRule
import com.example.data.model.ConnectedAccount
import com.example.data.model.NotificationCategory
import com.example.data.model.PlatformComment
import com.example.data.model.PostContentType
import com.example.data.model.PostStatus
import com.example.data.model.ReplyTone
import com.example.data.model.SocialPlatform
import com.example.data.model.SocialPost
import com.example.data.model.TeamMember
import com.example.data.model.TeamRole
import com.example.data.model.UserProfile
import com.example.data.remote.BackendConnectionResult
import com.example.data.remote.BackendPublishRequest
import com.example.data.remote.BackendSyncClient
import com.example.data.repository.CalendarDayIdea
import com.example.data.repository.GeminiAiRepository
import com.example.data.repository.GeneratedCommentReply
import com.example.data.repository.GeneratedContentPack
import com.example.data.repository.SocialPilotRepository
import com.example.security.LocalPreferencesManager
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private const val TAG = "SocialPilotVM"
private const val STOP_TIMEOUT_MS = 5000L

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data object Loading : AiTaskState<Nothing>
    data class Streaming(val partialText: String) : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}

class SocialPilotViewModel(
    private val repository: SocialPilotRepository,
    private val aiRepository: GeminiAiRepository,
    private val backendClient: BackendSyncClient,
    private val preferencesManager: LocalPreferencesManager,
    val currentUserId: String
) : ViewModel() {

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeProfile(currentUserId).toUiState("profile")

    val accountsState: StateFlow<UiState<List<ConnectedAccount>>> =
        repository.observeConnectedAccounts(currentUserId).toUiState("connected accounts")

    val postsState: StateFlow<UiState<List<SocialPost>>> =
        repository.observePosts(currentUserId).toUiState("posts")

    val commentsState: StateFlow<UiState<List<PlatformComment>>> =
        repository.observeComments(currentUserId).toUiState("comments")

    val rulesState: StateFlow<UiState<List<AutomationRule>>> =
        repository.observeAutomationRules(currentUserId).toUiState("automation rules")

    val teamState: StateFlow<UiState<List<TeamMember>>> =
        repository.observeTeamMembers(currentUserId).toUiState("team members")

    val notificationsState: StateFlow<UiState<List<AppNotification>>> =
        repository.observeNotifications(currentUserId).toUiState("notifications")

    val auditLogsState: StateFlow<UiState<List<AuditLogEntry>>> =
        repository.observeAuditLogs(currentUserId).toUiState("audit logs")

    val themeMode: StateFlow<String> = preferencesManager.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), "SYSTEM")

    val backendUrl: StateFlow<String> = preferencesManager.backendUrl
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), "")

    private val _contentPackState = MutableStateFlow<AiTaskState<GeneratedContentPack>>(AiTaskState.Idle)
    val contentPackState: StateFlow<AiTaskState<GeneratedContentPack>> = _contentPackState.asStateFlow()

    private val _commentReplyState = MutableStateFlow<AiTaskState<GeneratedCommentReply>>(AiTaskState.Idle)
    val commentReplyState: StateFlow<AiTaskState<GeneratedCommentReply>> = _commentReplyState.asStateFlow()

    private val _calendarState = MutableStateFlow<AiTaskState<List<CalendarDayIdea>>>(AiTaskState.Idle)
    val calendarState: StateFlow<AiTaskState<List<CalendarDayIdea>>> = _calendarState.asStateFlow()

    private val _assistantState = MutableStateFlow<AiTaskState<String>>(AiTaskState.Idle)
    val assistantState: StateFlow<AiTaskState<String>> = _assistantState.asStateFlow()

    private val _backendStatus = MutableStateFlow<BackendConnectionResult>(BackendConnectionResult.NotConfigured)
    val backendStatus: StateFlow<BackendConnectionResult> = _backendStatus.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureProfileInitialized().onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Unable to initialize workspace profile."
            }
        }
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun resetContentPackState() {
        _contentPackState.value = AiTaskState.Idle
    }

    fun generateAiContentPack(topic: String, contentType: PostContentType, tone: ReplyTone) {
        if (topic.isBlank()) {
            _contentPackState.value = AiTaskState.Error("Enter a topic or brief before generating.")
            return
        }
        viewModelScope.launch {
            _contentPackState.value = AiTaskState.Loading
            try {
                val pack = aiRepository.generateContentPack(topic.trim(), contentType, tone)
                _contentPackState.value = AiTaskState.Success(pack)
            } catch (e: TimeoutCancellationException) {
                _contentPackState.value = AiTaskState.Error("Gemini generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI content pack failed", e)
                _contentPackState.value = AiTaskState.Error(e.localizedMessage ?: "AI generation failed.")
            }
        }
    }

    fun generateAiCommentReply(comment: PlatformComment, tone: ReplyTone, recentReplies: List<String>) {
        viewModelScope.launch {
            _commentReplyState.value = AiTaskState.Loading
            try {
                val platform = com.example.data.model.safeEnum(comment.platform, SocialPlatform.YOUTUBE)
                val result = aiRepository.generateCommentReply(
                    platform = platform,
                    authorName = comment.authorName,
                    postTitle = comment.postTitle,
                    commentText = comment.commentText,
                    tone = tone,
                    priorReplies = recentReplies
                )
                repository.updateCommentReply(
                    commentId = comment.id,
                    replyStatus = if (result.appropriate) "AI_SUGGESTED" else "NEEDS_APPROVAL",
                    suggestedReply = result.replyText,
                    tone = tone.name
                )
                _commentReplyState.value = AiTaskState.Success(result)
                _actionMessage.value = if (result.appropriate) {
                    "AI reply draft ready for review."
                } else {
                    "Flagged for careful manual review: ${result.safetyNote}"
                }
            } catch (e: TimeoutCancellationException) {
                _commentReplyState.value = AiTaskState.Error("AI reply timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI reply failed", e)
                _commentReplyState.value = AiTaskState.Error(e.localizedMessage ?: "Failed to generate reply.")
            }
        }
    }

    fun generateAiCalendar(nicheOrBrand: String) {
        if (nicheOrBrand.isBlank()) {
            _calendarState.value = AiTaskState.Error("Enter your channel niche or campaign theme.")
            return
        }
        viewModelScope.launch {
            _calendarState.value = AiTaskState.Loading
            try {
                val ideas = aiRepository.generateWeeklyCalendar(nicheOrBrand.trim())
                _calendarState.value = AiTaskState.Success(ideas)
            } catch (e: TimeoutCancellationException) {
                _calendarState.value = AiTaskState.Error("Calendar generation timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI calendar failed", e)
                _calendarState.value = AiTaskState.Error(e.localizedMessage ?: "Failed to generate calendar.")
            }
        }
    }

    fun askAiAssistant(prompt: String) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _assistantState.value = AiTaskState.Loading
            try {
                val full = aiRepository.streamAssistantPrompt(prompt.trim()) { partial ->
                    _assistantState.value = AiTaskState.Streaming(partial)
                }
                _assistantState.value = AiTaskState.Success(full)
            } catch (e: TimeoutCancellationException) {
                _assistantState.value = AiTaskState.Error("AI Assistant timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Assistant failed", e)
                _assistantState.value = AiTaskState.Error(e.localizedMessage ?: "AI Assistant error.")
            }
        }
    }

    fun saveAccountConfiguration(
        platform: SocialPlatform,
        handle: String,
        displayName: String,
        externalId: String,
        scopes: List<String>
    ) {
        viewModelScope.launch {
            val status = if (backendStatus.value is BackendConnectionResult.Connected) {
                "REAUTH_REQUIRED"
            } else {
                "PENDING_APP_REVIEW"
            }
            val account = ConnectedAccount(
                platform = platform.name,
                accountHandle = handle,
                displayName = displayName,
                externalAccountId = externalId,
                status = status,
                grantedScopes = scopes,
                apiAccessLevel = "${platform.apiName} • OAuth Required",
                lastError = "Awaiting official OAuth 2.0 backend token exchange."
            )
            repository.registerAccountConfiguration(account)
                .onSuccess {
                    _actionMessage.value = "${platform.displayName} target saved ($status). Complete OAuth via backend to authorize live API access."
                }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to save account." }
        }
    }

    fun removeAccount(accountId: String) {
        viewModelScope.launch {
            repository.removeConnectedAccount(accountId)
                .onSuccess { _actionMessage.value = "Account disconnected from workspace." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to disconnect account." }
        }
    }

    fun requestBackendOAuthUrl(platform: SocialPlatform, onUrlReady: (String) -> Unit) {
        viewModelScope.launch {
            val baseUrl = backendUrl.value
            if (baseUrl.isBlank()) {
                _actionMessage.value = "Configure your HTTPS SocialPilot Backend URL in Profile -> Settings to launch official ${platform.displayName} OAuth."
                return@launch
            }
            try {
                val token = Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
                if (token.isNullOrBlank()) {
                    _actionMessage.value = "Unable to verify Firebase session token."
                    return@launch
                }
                backendClient.fetchOAuthUrl(
                    baseUrl = baseUrl,
                    firebaseIdToken = token,
                    platform = platform.name,
                    redirectUri = "$baseUrl/api/v1/oauth/${platform.name.lowercase()}/callback"
                ).onSuccess { resp ->
                    onUrlReady(resp.authorizationUrl)
                }.onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Backend OAuth initiation failed."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _actionMessage.value = e.localizedMessage ?: "OAuth initiation failed."
            }
        }
    }

    fun saveOrPublishPost(
        post: SocialPost,
        existingId: String? = null,
        dispatchToBackendNow: Boolean = false
    ) {
        viewModelScope.launch {
            if (!dispatchToBackendNow) {
                repository.savePost(post, existingId)
                    .onSuccess {
                        val label = when (post.status) {
                            PostStatus.SCHEDULED.name -> "Post scheduled in calendar."
                            PostStatus.PENDING_APPROVAL.name -> "Submitted for team approval."
                            else -> "Draft saved to workspace."
                        }
                        if (post.status == PostStatus.SCHEDULED.name) {
                            repository.createNotification(
                                title = "Post Scheduled (${post.platform})",
                                message = "\"${post.title.ifBlank { post.caption.take(40) }}\" scheduled.",
                                category = NotificationCategory.SCHEDULE_REMINDER
                            )
                        }
                        _actionMessage.value = label
                    }
                    .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to save post." }
                return@launch
            }

            // Real backend publishing dispatch (never simulated!)
            val baseUrl = backendUrl.value
            val saveRes = repository.savePost(
                post.copy(status = PostStatus.QUEUED_BACKEND.name),
                existingId
            )
            saveRes.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Validation error saving post."
                return@launch
            }
            val savedId = saveRes.getOrThrow()

            if (!backendClient.isValidHttpsUrl(baseUrl)) {
                val reason = "Live publishing requires connecting your HTTPS SocialPilot Node.js backend and completing official ${post.platform} OAuth approval."
                repository.updatePostStatus(savedId, PostStatus.FAILED, reason)
                repository.createNotification(
                    title = "Publish Blocked: Backend Not Connected",
                    message = reason,
                    category = NotificationCategory.PUBLISH_FAILED
                )
                _actionMessage.value = reason
                return@launch
            }

            try {
                val idToken = Firebase.auth.currentUser?.getIdToken(false)?.await()?.token.orEmpty()
                val req = BackendPublishRequest(
                    postId = savedId,
                    platform = post.platform,
                    contentType = post.contentType,
                    targetAccountId = post.targetAccountId.orEmpty(),
                    title = post.title,
                    caption = post.caption,
                    hashtags = post.hashtags,
                    mediaUrl = post.mediaUri,
                    scheduledForEpochMs = post.scheduledForEpochMs
                )
                backendClient.dispatchPublish(baseUrl, idToken, req)
                    .onSuccess { resp ->
                        if (resp.accepted) {
                            repository.updatePostStatus(savedId, PostStatus.PUBLISHED)
                            repository.createNotification(
                                title = "Published to ${post.platform}",
                                message = resp.message.ifBlank { "Published via official API." },
                                category = NotificationCategory.PUBLISH_SUCCESS
                            )
                            _actionMessage.value = "Published via backend: ${resp.message}"
                        } else {
                            val msg = resp.message.ifBlank { "Rejected by platform API." }
                            repository.updatePostStatus(savedId, PostStatus.FAILED, msg)
                            repository.createNotification(
                                title = "Publish Rejected (${post.platform})",
                                message = msg,
                                category = NotificationCategory.PUBLISH_FAILED
                            )
                            _actionMessage.value = msg
                        }
                    }
                    .onFailure { err ->
                        val msg = err.localizedMessage ?: "Backend publishing failed."
                        repository.updatePostStatus(savedId, PostStatus.FAILED, msg)
                        repository.createNotification(
                            title = "Publish Failed (${post.platform})",
                            message = msg,
                            category = NotificationCategory.PUBLISH_FAILED
                        )
                        _actionMessage.value = msg
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Publishing failed."
                repository.updatePostStatus(savedId, PostStatus.FAILED, msg)
                _actionMessage.value = msg
            }
        }
    }

    fun retryFailedPost(post: SocialPost) {
        saveOrPublishPost(post, existingId = post.id, dispatchToBackendNow = true)
    }

    fun approvePost(postId: String) {
        viewModelScope.launch {
            repository.updatePostStatus(postId, PostStatus.SCHEDULED)
                .onSuccess { _actionMessage.value = "Post approved and moved to Scheduled queue." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to approve post." }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            repository.deletePost(postId)
                .onSuccess { _actionMessage.value = "Post deleted." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Delete failed." }
        }
    }

    fun addCommentToInbox(
        platform: SocialPlatform,
        accountName: String,
        postTitle: String,
        authorName: String,
        commentText: String
    ) {
        viewModelScope.launch {
            repository.addCommentRecord(
                PlatformComment(
                    platform = platform.name,
                    accountName = accountName,
                    postTitle = postTitle,
                    authorName = authorName,
                    commentText = commentText,
                    replyStatus = "UNREAD",
                    tone = ReplyTone.FRIENDLY.name
                )
            ).onSuccess {
                repository.createNotification(
                    title = "Comment Logged (${platform.displayName})",
                    message = "$authorName commented on $postTitle",
                    category = NotificationCategory.NEW_COMMENT
                )
                _actionMessage.value = "Comment added to Unified Inbox."
            }.onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to save comment." }
        }
    }

    fun approveCommentReply(commentId: String, replyText: String) {
        if (replyText.isBlank()) return
        viewModelScope.launch {
            repository.updateCommentReply(
                commentId = commentId,
                replyStatus = "REPLIED",
                approvedReply = replyText.trim()
            ).onSuccess {
                _actionMessage.value = "Reply approved & recorded. Live dispatch requires connected backend OAuth."
            }.onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to update comment." }
        }
    }

    fun deleteComment(commentId: String) {
        viewModelScope.launch {
            repository.deleteComment(commentId)
        }
    }

    fun createAutomationRule(rule: AutomationRule) {
        viewModelScope.launch {
            repository.createAutomationRule(rule)
                .onSuccess { _actionMessage.value = "Automation rule created." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to create rule." }
        }
    }

    fun toggleAutomationRule(ruleId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleAutomationRule(ruleId, enabled)
        }
    }

    fun deleteAutomationRule(ruleId: String) {
        viewModelScope.launch {
            repository.deleteAutomationRule(ruleId)
        }
    }

    fun inviteTeamMember(name: String, email: String, role: TeamRole) {
        viewModelScope.launch {
            repository.inviteTeamMember(name, email, role)
                .onSuccess { _actionMessage.value = "Team invitation recorded for $email." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Invite failed." }
        }
    }

    fun updateMemberRole(memberId: String, role: TeamRole) {
        viewModelScope.launch {
            repository.updateTeamMemberRole(memberId, role)
        }
    }

    fun removeTeamMember(memberId: String) {
        viewModelScope.launch {
            repository.deleteTeamMember(memberId)
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch {
            repository.markNotificationRead(id)
        }
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch {
            preferencesManager.setThemeMode(mode)
            val profile = (profileState.value as? UiState.Success)?.data
            if (profile != null) {
                repository.updateProfilePreferences(
                    displayName = profile.displayName,
                    brandName = profile.brandName,
                    themeMode = mode,
                    defaultReplyTone = profile.defaultReplyTone,
                    autoReplyLimitPerHour = profile.autoReplyLimitPerHour.toInt(),
                    backendBaseUrl = profile.backendBaseUrl
                )
            }
        }
    }

    fun saveSettings(
        displayName: String,
        brandName: String,
        themeMode: String,
        defaultTone: ReplyTone,
        autoReplyLimit: Int,
        backendUrlInput: String
    ) {
        viewModelScope.launch {
            preferencesManager.setThemeMode(themeMode)
            preferencesManager.setBackendUrl(backendUrlInput)
            repository.updateProfilePreferences(
                displayName = displayName,
                brandName = brandName,
                themeMode = themeMode,
                defaultReplyTone = defaultTone.name,
                autoReplyLimitPerHour = autoReplyLimit,
                backendBaseUrl = backendUrlInput.takeIf { it.isNotBlank() }
            ).onSuccess {
                _actionMessage.value = "Settings saved."
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to save settings."
            }
            if (backendUrlInput.isNotBlank()) {
                _backendStatus.value = backendClient.verifyHealth(backendUrlInput)
            } else {
                _backendStatus.value = BackendConnectionResult.NotConfigured
            }
        }
    }

    fun testBackendConnection(url: String) {
        viewModelScope.launch {
            preferencesManager.setBackendUrl(url)
            _backendStatus.value = backendClient.verifyHealth(url)
        }
    }
}
