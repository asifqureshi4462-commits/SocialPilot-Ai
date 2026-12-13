package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MarkChatRead
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.PlatformComment
import com.example.data.model.ReplyTone
import com.example.data.model.SocialPlatform
import com.example.data.model.safeEnum
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.PlatformBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.statusColor
import com.example.ui.theme.CyanAccent
import com.example.ui.viewmodel.AiTaskState
import com.example.ui.viewmodel.SocialPilotViewModel
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InboxScreen(viewModel: SocialPilotViewModel) {
    val commentsState by viewModel.commentsState.collectAsStateWithLifecycle()
    val replyAiState by viewModel.commentReplyState.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var platformFilter by remember { mutableStateOf<SocialPlatform?>(null) }
    var selectedTone by remember { mutableStateOf(ReplyTone.FRIENDLY) }
    var showAddCommentDialog by remember { mutableStateOf(false) }

    var newPlatform by remember { mutableStateOf(SocialPlatform.YOUTUBE) }
    var newAccount by remember { mutableStateOf("AI Content Studio") }
    var newPostTitle by remember { mutableStateOf("") }
    var newAuthor by remember { mutableStateOf("") }
    var newCommentText by remember { mutableStateOf("") }

    var editingComment by remember { mutableStateOf<PlatformComment?>(null) }
    var replyDraftText by remember { mutableStateOf("") }

    val allComments = (commentsState as? UiState.Success)?.data.orEmpty()
    val filteredComments = remember(allComments, searchQuery, platformFilter) {
        allComments.filter { c ->
            val matchesPlatform = platformFilter == null || c.platform == platformFilter!!.name
            val matchesQuery = searchQuery.isBlank() ||
                c.commentText.contains(searchQuery, ignoreCase = true) ||
                c.authorName.contains(searchQuery, ignoreCase = true) ||
                c.postTitle.contains(searchQuery, ignoreCase = true)
            matchesPlatform && matchesQuery
        }
    }
    val priorReplies = remember(allComments) {
        allComments.mapNotNull { it.approvedReply }.take(5)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Unified Comment Inbox",
                subtitle = "AI Comment Assistant with manual approval & tone guard",
                trailing = {
                    Button(
                        onClick = { showAddCommentDialog = true },
                        modifier = Modifier.testTag("add_comment_button")
                    ) {
                        Icon(Icons.Rounded.AddComment, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Log")
                    }
                }
            )
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("Search comments, authors, or post titles") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = platformFilter == null,
                        onClick = { platformFilter = null },
                        label = { Text("All Platforms") }
                    )
                    SocialPlatform.entries.forEach { platform ->
                        FilterChip(
                            selected = platformFilter == platform,
                            onClick = { platformFilter = platform },
                            label = { Text(platform.displayName) }
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("AI Reply Tone:", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReplyTone.entries.take(4).forEach { tone ->
                            FilterChip(
                                selected = selectedTone == tone,
                                onClick = { selectedTone = tone },
                                label = { Text(tone.displayName) }
                            )
                        }
                    }
                }
            }
        }

        if (commentsState is UiState.Error) {
            item { ErrorBanner((commentsState as UiState.Error).message) }
        }
        if (replyAiState is AiTaskState.Error) {
            item { ErrorBanner((replyAiState as AiTaskState.Error).message) }
        }

        if (filteredComments.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.MarkChatRead,
                    title = "No comments in inbox",
                    message = "Sync comments from your connected backend or tap 'Log' to test Gemini AI reply drafting on any viewer comment."
                ) {
                    Button(onClick = { showAddCommentDialog = true }) {
                        Text("Log Comment to Test AI")
                    }
                }
            }
        } else {
            items(filteredComments, key = { it.id }) { comment ->
                val platform = safeEnum(comment.platform, SocialPlatform.YOUTUBE)
                GlassCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlatformBadge(platform)
                            StatusPill(text = comment.replyStatus, color = statusColor(comment.replyStatus))
                        }
                        Text(
                            text = "${comment.authorName} • ${comment.accountName}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "On: ${comment.postTitle}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = comment.commentText,
                            style = MaterialTheme.typography.bodyLarge
                        )

                        if (!comment.suggestedReply.isNullOrBlank()) {
                            GlassCard {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "AI Suggested Reply (${comment.tone})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyanAccent
                                    )
                                    Text(
                                        text = comment.suggestedReply,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }

                        if (!comment.approvedReply.isNullOrBlank()) {
                            Text(
                                text = "Approved Reply: ${comment.approvedReply}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.generateAiCommentReply(comment, selectedTone, priorReplies)
                                },
                                enabled = replyAiState !is AiTaskState.Loading,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("AI Reply")
                            }
                            Button(
                                onClick = {
                                    editingComment = comment
                                    replyDraftText = comment.suggestedReply ?: comment.approvedReply.orEmpty()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Review")
                            }
                            IconButton(onClick = { viewModel.deleteComment(comment.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete comment",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAddCommentDialog) {
        AlertDialog(
            onDismissRequest = { showAddCommentDialog = false },
            title = { Text("Log Incoming Comment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SocialPlatform.entries.forEach { p ->
                            FilterChip(
                                selected = newPlatform == p,
                                onClick = { newPlatform = p },
                                label = { Text(p.displayName) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = newAccount,
                        onValueChange = { newAccount = it },
                        label = { Text("Account Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPostTitle,
                        onValueChange = { newPostTitle = it },
                        label = { Text("Post / Video Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newAuthor,
                        onValueChange = { newAuthor = it },
                        label = { Text("Comment Author") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newCommentText,
                        onValueChange = { newCommentText = it },
                        label = { Text("Comment Text") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addCommentToInbox(
                            platform = newPlatform,
                            accountName = newAccount,
                            postTitle = newPostTitle,
                            authorName = newAuthor,
                            commentText = newCommentText
                        )
                        newPostTitle = ""
                        newAuthor = ""
                        newCommentText = ""
                        showAddCommentDialog = false
                    }
                ) {
                    Text("Save to Inbox")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddCommentDialog = false }) { Text("Cancel") }
            }
        )
    }

    editingComment?.let { target ->
        AlertDialog(
            onDismissRequest = { editingComment = null },
            title = { Text("Approve Reply to ${target.authorName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "\"${target.commentText}\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = replyDraftText,
                        onValueChange = { replyDraftText = it },
                        label = { Text("Final Reply") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.approveCommentReply(target.id, replyDraftText)
                        editingComment = null
                    },
                    enabled = replyDraftText.isNotBlank()
                ) {
                    Text("Approve Reply")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingComment = null }) { Text("Cancel") }
            }
        )
    }
}
