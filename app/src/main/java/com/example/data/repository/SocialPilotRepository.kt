package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AppNotification
import com.example.data.model.AuditLogEntry
import com.example.data.model.AutomationRule
import com.example.data.model.ConnectedAccount
import com.example.data.model.NotificationCategory
import com.example.data.model.PlatformComment
import com.example.data.model.PostStatus
import com.example.data.model.SocialPost
import com.example.data.model.TeamMember
import com.example.data.model.TeamRole
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SocialPilotRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> Flow<T>.handleListenerErrors(uid: String, path: String): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
        }
        throw error
    }

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .handleListenerErrors(uid, path)
        )
    }

    fun observeConnectedAccounts(userId: String): Flow<List<ConnectedAccount>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val path = "users/$uid/connectedAccounts"
        emitAll(
            userDoc(uid).collection("connectedAccounts").snapshots()
                .map { it.toObjects(ConnectedAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleListenerErrors(uid, path)
        )
    }

    fun observePosts(userId: String): Flow<List<SocialPost>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val path = "users/$uid/posts"
        emitAll(
            userDoc(uid).collection("posts").snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SocialPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .handleListenerErrors(uid, path)
        )
    }

    fun observeComments(userId: String): Flow<List<PlatformComment>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val path = "users/$uid/comments"
        emitAll(
            userDoc(uid).collection("comments").snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PlatformComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .handleListenerErrors(uid, path)
        )
    }

    fun observeAutomationRules(userId: String): Flow<List<AutomationRule>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val path = "users/$uid/automationRules"
        emitAll(
            userDoc(uid).collection("automationRules").snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AutomationRule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .handleListenerErrors(uid, path)
        )
    }

    fun observeTeamMembers(userId: String): Flow<List<TeamMember>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val path = "users/$uid/teamMembers"
        emitAll(
            userDoc(uid).collection("teamMembers").snapshots()
                .map { it.toObjects(TeamMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleListenerErrors(uid, path)
        )
    }

    fun observeNotifications(userId: String): Flow<List<AppNotification>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val path = "users/$uid/notifications"
        emitAll(
            userDoc(uid).collection("notifications").snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .handleListenerErrors(uid, path)
        )
    }

    fun observeAuditLogs(userId: String): Flow<List<AuditLogEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val path = "users/$uid/auditLogs"
        emitAll(
            userDoc(uid).collection("auditLogs").snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AuditLogEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .handleListenerErrors(uid, path)
        )
    }

    suspend fun ensureProfileInitialized(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val ref = userDoc(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val user = auth.currentUser!!
                val displayName = (user.displayName?.takeIf { it.isNotBlank() } ?: "Creator").take(80)
                val email = (user.email?.takeIf { it.length >= 3 } ?: "creator@socialpilot.ai").take(120)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "email" to email,
                    "brandName" to "AI Content Studio",
                    "themeMode" to "SYSTEM",
                    "plan" to "FREE",
                    "defaultReplyTone" to "FRIENDLY",
                    "autoReplyLimitPerHour" to 15L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
                logAuditEvent("WORKSPACE_INITIALIZED", "Initialized SocialPilot AI workspace profile", "INFO")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfilePreferences(
        displayName: String,
        brandName: String,
        themeMode: String,
        defaultReplyTone: String,
        autoReplyLimitPerHour: Int,
        backendBaseUrl: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            require(displayName.trim().length in 1..80) { "Display name must be 1–80 characters" }
            require(brandName.trim().length <= 80) { "Brand name must be under 80 characters" }
            val limit = autoReplyLimitPerHour.coerceIn(0, 100).toLong()
            val updateMap = mutableMapOf<String, Any>(
                "displayName" to displayName.trim(),
                "brandName" to brandName.trim(),
                "themeMode" to themeMode.uppercase(),
                "defaultReplyTone" to defaultReplyTone.uppercase(),
                "autoReplyLimitPerHour" to limit,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!backendBaseUrl.isNullOrBlank()) {
                require(backendBaseUrl.trim().length <= 300) { "Backend URL too long" }
                updateMap["backendBaseUrl"] = backendBaseUrl.trim().trimEnd('/')
            }
            userDoc(uid).update(updateMap).await()
            logAuditEvent("PREFERENCES_UPDATED", "Updated workspace preferences & theme ($themeMode)", "INFO")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun registerAccountConfiguration(account: ConnectedAccount): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/connectedAccounts"
        return try {
            require(account.accountHandle.trim().length in 1..100) { "Account handle is required (1–100 chars)" }
            require(account.displayName.trim().length in 1..100) { "Account display name is required" }
            require(account.externalAccountId.trim().length in 1..128) { "Channel/Page ID is required" }
            val docRef = userDoc(uid).collection("connectedAccounts").document()
            val payload = mapOf(
                "platform" to account.platform,
                "accountHandle" to account.accountHandle.trim(),
                "displayName" to account.displayName.trim(),
                "externalAccountId" to account.externalAccountId.trim(),
                "status" to account.status,
                "grantedScopes" to account.grantedScopes.take(20),
                "apiAccessLevel" to account.apiAccessLevel.take(80).ifBlank { "OAuth Setup Pending" },
                "followersCount" to account.followersCount.coerceAtLeast(0L),
                "viewsCount" to account.viewsCount.coerceAtLeast(0L),
                "lastError" to account.lastError?.take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            logAuditEvent(
                "ACCOUNT_CONFIG_SAVED",
                "Registered ${account.platform} target ${account.accountHandle} (${account.status})",
                "INFO"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAccountStatus(accountId: String, status: String, lastError: String?): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/connectedAccounts/$accountId"
        return try {
            require(accountId.isNotBlank())
            val map = mutableMapOf<String, Any>(
                "status" to status,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (lastError != null) {
                map["lastError"] = lastError.take(300)
            }
            userDoc(uid).collection("connectedAccounts").document(accountId).update(map).await()
            logAuditEvent("ACCOUNT_STATUS_CHANGED", "Updated account $accountId status to $status", "INFO")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeConnectedAccount(accountId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/connectedAccounts/$accountId"
        return try {
            userDoc(uid).collection("connectedAccounts").document(accountId).delete().await()
            logAuditEvent("ACCOUNT_DISCONNECTED", "Removed account $accountId from workspace", "WARNING")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun savePost(post: SocialPost, existingId: String? = null): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val col = userDoc(uid).collection("posts")
        val docRef = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
        val path = docRef.path
        return try {
            require(post.caption.trim().length in 1..5000) { "Caption must be between 1 and 5000 characters" }
            require(post.title.trim().length <= 150) { "Title must be <= 150 characters" }
            val cleanHashtags = post.hashtags.map { it.trim() }.filter { it.isNotEmpty() }.take(30)
            if (existingId.isNullOrBlank()) {
                val payload = mapOf(
                    "title" to post.title.trim(),
                    "caption" to post.caption.trim(),
                    "hashtags" to cleanHashtags,
                    "platform" to post.platform,
                    "contentType" to post.contentType,
                    "targetAccountId" to post.targetAccountId?.take(128),
                    "mediaUri" to post.mediaUri?.take(500),
                    "mediaType" to post.mediaType,
                    "status" to post.status,
                    "scheduledForEpochMs" to post.scheduledForEpochMs.coerceAtLeast(0L),
                    "failureReason" to post.failureReason?.take(500),
                    "viewsCount" to 0L,
                    "likesCount" to 0L,
                    "commentsCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
                logAuditEvent("POST_CREATED", "Created ${post.contentType} (${post.status})", "INFO")
            } else {
                val updateMap = mapOf(
                    "title" to post.title.trim(),
                    "caption" to post.caption.trim(),
                    "hashtags" to cleanHashtags,
                    "platform" to post.platform,
                    "contentType" to post.contentType,
                    "targetAccountId" to post.targetAccountId?.take(128),
                    "mediaUri" to post.mediaUri?.take(500),
                    "mediaType" to post.mediaType,
                    "status" to post.status,
                    "scheduledForEpochMs" to post.scheduledForEpochMs.coerceAtLeast(0L),
                    "failureReason" to post.failureReason?.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updateMap).await()
                logAuditEvent("POST_UPDATED", "Updated post $existingId (${post.status})", "INFO")
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePostStatus(postId: String, status: PostStatus, failureReason: String? = null): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/posts/$postId"
        return try {
            val map = mutableMapOf<String, Any>(
                "status" to status.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (failureReason != null) {
                map["failureReason"] = failureReason.take(500)
            }
            userDoc(uid).collection("posts").document(postId).update(map).await()
            logAuditEvent("POST_STATUS_UPDATED", "Post $postId -> ${status.name}", if (status == PostStatus.FAILED) "ERROR" else "INFO")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePost(postId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/posts/$postId"
        return try {
            userDoc(uid).collection("posts").document(postId).delete().await()
            logAuditEvent("POST_DELETED", "Deleted post $postId", "WARNING")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addCommentRecord(comment: PlatformComment): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/comments"
        return try {
            require(comment.commentText.trim().length in 1..2000) { "Comment text must be 1–2000 characters" }
            require(comment.authorName.trim().length in 1..100) { "Author name is required" }
            val docRef = userDoc(uid).collection("comments").document()
            val payload = mapOf(
                "platform" to comment.platform,
                "accountName" to comment.accountName.trim().take(100).ifBlank { "Channel" },
                "postTitle" to comment.postTitle.trim().take(150).ifBlank { "Recent Post" },
                "authorName" to comment.authorName.trim().take(100),
                "commentText" to comment.commentText.trim(),
                "replyStatus" to comment.replyStatus,
                "suggestedReply" to comment.suggestedReply?.take(2000),
                "approvedReply" to comment.approvedReply?.take(2000),
                "tone" to comment.tone,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCommentReply(
        commentId: String,
        replyStatus: String,
        suggestedReply: String? = null,
        approvedReply: String? = null,
        tone: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/comments/$commentId"
        return try {
            val map = mutableMapOf<String, Any>(
                "replyStatus" to replyStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (suggestedReply != null) map["suggestedReply"] = suggestedReply.take(2000)
            if (approvedReply != null) map["approvedReply"] = approvedReply.take(2000)
            if (tone != null) map["tone"] = tone.take(40)
            userDoc(uid).collection("comments").document(commentId).update(map).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(commentId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/comments/$commentId"
        return try {
            userDoc(uid).collection("comments").document(commentId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createAutomationRule(rule: AutomationRule): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/automationRules"
        return try {
            require(rule.name.trim().length in 1..120) { "Rule name must be 1–120 characters" }
            val docRef = userDoc(uid).collection("automationRules").document()
            val payload = mapOf(
                "name" to rule.name.trim(),
                "triggerType" to rule.triggerType,
                "actionType" to rule.actionType,
                "platformFilter" to rule.platformFilter,
                "replyTone" to rule.replyTone,
                "maxActionsPerHour" to rule.maxActionsPerHour.coerceIn(1L, 100L),
                "enabled" to rule.enabled,
                "lastTriggeredNote" to rule.lastTriggeredNote?.take(300),
                "executionCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            logAuditEvent("AUTOMATION_CREATED", "Created automation rule: ${rule.name}", "INFO")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleAutomationRule(ruleId: String, enabled: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/automationRules/$ruleId"
        return try {
            userDoc(uid).collection("automationRules").document(ruleId).update(
                mapOf(
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAuditEvent("AUTOMATION_TOGGLED", "Rule $ruleId enabled=$enabled", "INFO")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAutomationRule(ruleId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/automationRules/$ruleId"
        return try {
            userDoc(uid).collection("automationRules").document(ruleId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun inviteTeamMember(name: String, email: String, role: TeamRole): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/teamMembers"
        return try {
            require(name.trim().length in 1..100) { "Member name is required" }
            require(email.trim().length in 3..120 && "@" in email) { "Valid email address is required" }
            val docRef = userDoc(uid).collection("teamMembers").document()
            val payload = mapOf(
                "name" to name.trim(),
                "email" to email.trim(),
                "role" to role.name,
                "inviteStatus" to "INVITED",
                "canPublish" to role.canPublishDefault,
                "canApprove" to role.canApproveDefault,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            logAuditEvent("TEAM_INVITE_SENT", "Invited ${email.trim()} as ${role.displayName}", "INFO")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTeamMemberRole(memberId: String, role: TeamRole): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/teamMembers/$memberId"
        return try {
            userDoc(uid).collection("teamMembers").document(memberId).update(
                mapOf(
                    "role" to role.name,
                    "canPublish" to role.canPublishDefault,
                    "canApprove" to role.canApproveDefault,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAuditEvent("TEAM_ROLE_UPDATED", "Updated member $memberId role to ${role.name}", "INFO")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTeamMember(memberId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/teamMembers/$memberId"
        return try {
            userDoc(uid).collection("teamMembers").document(memberId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createNotification(title: String, message: String, category: NotificationCategory): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/notifications"
        return try {
            val docRef = userDoc(uid).collection("notifications").document()
            val payload = mapOf(
                "title" to title.take(140).ifBlank { "Alert" },
                "message" to message.take(500).ifBlank { "Workspace update" },
                "category" to category.name,
                "readFlag" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/notifications/$notificationId"
        return try {
            userDoc(uid).collection("notifications").document(notificationId).update(
                mapOf(
                    "readFlag" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun logAuditEvent(action: String, detail: String, severity: String) {
        val uid = auth.currentUser?.uid ?: return
        try {
            val docRef = userDoc(uid).collection("auditLogs").document()
            docRef.set(
                mapOf(
                    "action" to action.take(100),
                    "detail" to detail.take(500),
                    "actorUid" to uid,
                    "severity" to severity,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$uid/auditLogs")
        }
    }
}
