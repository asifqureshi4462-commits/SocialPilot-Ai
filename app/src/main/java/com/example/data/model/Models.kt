package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class SocialPlatform(val displayName: String, val apiName: String) {
    YOUTUBE("YouTube", "YouTube Data API v3"),
    INSTAGRAM("Instagram", "Instagram Graph API"),
    FACEBOOK("Facebook", "Facebook Pages Graph API")
}

enum class PostContentType(val displayName: String, val platform: SocialPlatform) {
    YOUTUBE_VIDEO("YouTube Video", SocialPlatform.YOUTUBE),
    YOUTUBE_SHORT("YouTube Short", SocialPlatform.YOUTUBE),
    INSTAGRAM_POST("Instagram Post", SocialPlatform.INSTAGRAM),
    INSTAGRAM_REEL("Instagram Reel", SocialPlatform.INSTAGRAM),
    FACEBOOK_POST("Facebook Post", SocialPlatform.FACEBOOK),
    FACEBOOK_VIDEO("Facebook Video", SocialPlatform.FACEBOOK)
}

enum class PostStatus(val displayName: String) {
    DRAFT("Draft"),
    PENDING_APPROVAL("Pending Approval"),
    SCHEDULED("Scheduled"),
    QUEUED_BACKEND("Queued for Backend"),
    PUBLISHED("Published"),
    FAILED("Failed")
}

enum class AccountStatus(val displayName: String) {
    CONFIGURED("Configured"),
    REAUTH_REQUIRED("Reauth Required"),
    PENDING_APP_REVIEW("Pending App Review"),
    DISCONNECTED("Disconnected"),
    ERROR("Connection Error")
}

enum class CommentStatus(val displayName: String) {
    UNREAD("Unread"),
    NEEDS_APPROVAL("Needs Approval"),
    AI_SUGGESTED("AI Draft Ready"),
    REPLIED("Replied"),
    FAILED("Reply Failed")
}

enum class ReplyTone(val displayName: String) {
    PROFESSIONAL("Professional"),
    FRIENDLY("Friendly"),
    WITTY("Witty"),
    CONCISE("Concise"),
    EMPATHETIC("Empathetic")
}

enum class AutomationTrigger(val displayName: String) {
    NEW_COMMENT("New Comment Received"),
    SCHEDULED_TIME("Scheduled Time Reached"),
    PUBLISH_FAILURE("Publishing Failure"),
    ACCOUNT_EXPIRED("Account Auth Expired"),
    NEW_ACTIVITY("New Channel Activity")
}

enum class AutomationAction(val displayName: String) {
    GENERATE_AI_REPLY("Generate AI Reply Draft"),
    REQUEST_APPROVAL("Request Team Approval"),
    PUBLISH_SUPPORTED_POST("Dispatch Supported Post"),
    SEND_NOTIFICATION("Send Alert Notification"),
    UPDATE_DASHBOARD("Refresh Dashboard Summary")
}

enum class TeamRole(val displayName: String, val canPublishDefault: Boolean, val canApproveDefault: Boolean) {
    OWNER("Owner", true, true),
    ADMIN("Admin", true, true),
    EDITOR("Editor", true, false),
    APPROVER("Approver", false, true),
    VIEWER("Viewer", false, false)
}

enum class NotificationCategory(val displayName: String) {
    PUBLISH_SUCCESS("Publish Success"),
    PUBLISH_FAILED("Publish Failed"),
    NEW_COMMENT("New Comment"),
    AUTH_EXPIRED("Auth Expired"),
    AUTOMATION_ERROR("Automation Error"),
    SCHEDULE_REMINDER("Schedule Reminder")
}

inline fun <reified T : Enum<T>> safeEnum(raw: String?, default: T): T {
    return enumValues<T>().firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: default
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val brandName: String = "AI Content Studio",
    val themeMode: String = "SYSTEM",
    val plan: String = "FREE",
    val defaultReplyTone: String = "FRIENDLY",
    val autoReplyLimitPerHour: Long = 15L,
    val backendBaseUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ConnectedAccount(
    @DocumentId val id: String = "",
    val platform: String = SocialPlatform.YOUTUBE.name,
    val accountHandle: String = "",
    val displayName: String = "",
    val externalAccountId: String = "",
    val status: String = AccountStatus.PENDING_APP_REVIEW.name,
    val grantedScopes: List<String> = emptyList(),
    val apiAccessLevel: String = "",
    val followersCount: Long = 0L,
    val viewsCount: Long = 0L,
    val lastError: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SocialPost(
    @DocumentId val id: String = "",
    val title: String = "",
    val caption: String = "",
    val hashtags: List<String> = emptyList(),
    val platform: String = SocialPlatform.YOUTUBE.name,
    val contentType: String = PostContentType.YOUTUBE_VIDEO.name,
    val targetAccountId: String? = null,
    val mediaUri: String? = null,
    val mediaType: String = "NONE",
    val status: String = PostStatus.DRAFT.name,
    val scheduledForEpochMs: Long = 0L,
    val failureReason: String? = null,
    val viewsCount: Long = 0L,
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlatformComment(
    @DocumentId val id: String = "",
    val platform: String = SocialPlatform.YOUTUBE.name,
    val accountName: String = "",
    val postTitle: String = "",
    val authorName: String = "",
    val commentText: String = "",
    val replyStatus: String = CommentStatus.UNREAD.name,
    val suggestedReply: String? = null,
    val approvedReply: String? = null,
    val tone: String = ReplyTone.FRIENDLY.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AutomationRule(
    @DocumentId val id: String = "",
    val name: String = "",
    val triggerType: String = AutomationTrigger.NEW_COMMENT.name,
    val actionType: String = AutomationAction.REQUEST_APPROVAL.name,
    val platformFilter: String = "ALL",
    val replyTone: String = ReplyTone.FRIENDLY.name,
    val maxActionsPerHour: Long = 10L,
    val enabled: Boolean = true,
    val lastTriggeredNote: String? = null,
    val executionCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TeamMember(
    @DocumentId val id: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = TeamRole.EDITOR.name,
    val inviteStatus: String = "INVITED",
    val canPublish: Boolean = false,
    val canApprove: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val category: String = NotificationCategory.SCHEDULE_REMINDER.name,
    val readFlag: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLogEntry(
    @DocumentId val id: String = "",
    val action: String = "",
    val detail: String = "",
    val actorUid: String = "",
    val severity: String = "INFO",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
