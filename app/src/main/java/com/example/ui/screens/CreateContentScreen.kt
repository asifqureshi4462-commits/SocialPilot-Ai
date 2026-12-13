package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.PostContentType
import com.example.data.model.PostStatus
import com.example.data.model.ReplyTone
import com.example.data.model.SocialPost
import com.example.ui.components.ErrorBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.PlatformBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.ElectricBlue
import com.example.ui.viewmodel.AiTaskState
import com.example.ui.viewmodel.SocialPilotViewModel
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateContentScreen(
    viewModel: SocialPilotViewModel
) {
    val context = LocalContext.current
    val accountsState by viewModel.accountsState.collectAsStateWithLifecycle()
    val contentPackState by viewModel.contentPackState.collectAsStateWithLifecycle()

    var selectedType by remember { mutableStateOf(PostContentType.YOUTUBE_VIDEO) }
    var selectedTone by remember { mutableStateOf(ReplyTone.FRIENDLY) }
    var aiTopicPrompt by remember { mutableStateOf("") }
    var titleInput by remember { mutableStateOf("") }
    var captionInput by remember { mutableStateOf("") }
    var hashtagsInput by remember { mutableStateOf("") }
    var pickedMediaUri by remember { mutableStateOf<Uri?>(null) }
    var mediaKind by remember { mutableStateOf("NONE") }
    var selectedAccountId by remember { mutableStateOf<String?>(null) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var scheduleOffsetHours by remember { mutableIntStateOf(24) }
    var generatedIdeas by remember { mutableStateOf<List<String>>(emptyList()) }

    val accounts = (accountsState as? UiState.Success)?.data.orEmpty()
    val matchingAccounts = accounts.filter { it.platform == selectedType.platform.name }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedMediaUri = uri
            val mime = context.contentResolver.getType(uri).orEmpty()
            mediaKind = if (mime.startsWith("video")) "VIDEO" else "IMAGE"
        }
    }

    LaunchedEffect(contentPackState) {
        val success = contentPackState as? AiTaskState.Success
        if (success != null) {
            val pack = success.data
            titleInput = pack.title
            captionInput = buildString {
                append(pack.caption)
                if (pack.description.isNotBlank() && pack.description != pack.caption) {
                    append("\n\n")
                    append(pack.description)
                }
            }
            hashtagsInput = pack.hashtags.joinToString(" ")
            generatedIdeas = pack.contentIdeas
            viewModel.resetContentPackState()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "AI Content Studio",
                subtitle = "Create, preview, schedule & publish official platform posts"
            )
        }

        item {
            GlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("1. Target Format", style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PostContentType.entries.forEach { type ->
                            FilterChip(
                                selected = selectedType == type,
                                onClick = {
                                    selectedType = type
                                    selectedAccountId = null
                                },
                                label = { Text(type.displayName) }
                            )
                        }
                    }

                    if (matchingAccounts.isNotEmpty()) {
                        Text("Destination Account", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            matchingAccounts.forEach { acc ->
                                FilterChip(
                                    selected = selectedAccountId == acc.id,
                                    onClick = { selectedAccountId = acc.id },
                                    label = { Text(acc.displayName) }
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "No ${selectedType.platform.displayName} account configured yet — post will be saved to your workspace queue.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            GlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = CyanAccent)
                        Text("2. AI Content Generator", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = aiTopicPrompt,
                        onValueChange = { aiTopicPrompt = it },
                        label = { Text("Topic or video brief") },
                        placeholder = { Text("e.g. 5 Gemini productivity workflows for creators") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Writing Tone", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReplyTone.entries.forEach { tone ->
                            FilterChip(
                                selected = selectedTone == tone,
                                onClick = { selectedTone = tone },
                                label = { Text(tone.displayName) }
                            )
                        }
                    }
                    Button(
                        onClick = {
                            viewModel.generateAiContentPack(aiTopicPrompt, selectedType, selectedTone)
                        },
                        enabled = contentPackState !is AiTaskState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("generate_ai_content_button")
                    ) {
                        if (contentPackState is AiTaskState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Generating with Gemini...")
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Generate Title, Caption & Hashtags")
                        }
                    }

                    if (contentPackState is AiTaskState.Error) {
                        ErrorBanner((contentPackState as AiTaskState.Error).message)
                    }

                    AnimatedVisibility(visible = generatedIdeas.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Follow-up Ideas:", style = MaterialTheme.typography.labelLarge)
                            generatedIdeas.forEach { idea ->
                                Text(
                                    text = "• $idea",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            GlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("3. Compose & Media", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("Title / Hook") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = captionInput,
                        onValueChange = { captionInput = it },
                        label = { Text("Caption / Description") },
                        minLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("post_caption_input")
                    )
                    OutlinedTextField(
                        value = hashtagsInput,
                        onValueChange = { hashtagsInput = it },
                        label = { Text("Hashtags (space or comma separated)") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pick_media_button")
                    ) {
                        Icon(Icons.Rounded.PermMedia, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (pickedMediaUri == null) "Attach Photo or Video (Photo Picker)" else "Change Selected Media ($mediaKind)")
                    }

                    pickedMediaUri?.let { uri ->
                        AsyncImage(
                            model = uri,
                            contentDescription = "Selected media preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(MaterialTheme.shapes.small)
                        )
                    }
                }
            }
        }

        item {
            GlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("4. Live Post Preview", style = MaterialTheme.typography.titleMedium)
                        PlatformBadge(selectedType.platform)
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusPill(text = selectedType.displayName, color = ElectricBlue)
                            if (titleInput.isNotBlank()) {
                                Text(titleInput, style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                text = captionInput.ifBlank { "Your caption preview will appear here..." },
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (hashtagsInput.isNotBlank()) {
                                Text(
                                    text = hashtagsInput,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CyanAccent
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            fun buildPost(status: PostStatus, scheduledMs: Long = 0L): SocialPost {
                val parsedTags = hashtagsInput
                    .split(" ", ",", "\n")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .take(30)
                return SocialPost(
                    title = titleInput.trim(),
                    caption = captionInput.trim(),
                    hashtags = parsedTags,
                    platform = selectedType.platform.name,
                    contentType = selectedType.name,
                    targetAccountId = selectedAccountId,
                    mediaUri = pickedMediaUri?.toString(),
                    mediaType = mediaKind,
                    status = status.name,
                    scheduledForEpochMs = scheduledMs
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (captionInput.isNotBlank()) {
                                viewModel.saveOrPublishPost(buildPost(PostStatus.DRAFT))
                            }
                        },
                        enabled = captionInput.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_draft_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Draft")
                    }
                    OutlinedButton(
                        onClick = { showScheduleDialog = true },
                        enabled = captionInput.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("schedule_post_button")
                    ) {
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Schedule")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            viewModel.saveOrPublishPost(buildPost(PostStatus.PENDING_APPROVAL))
                        },
                        enabled = captionInput.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Team Approval")
                    }
                    Button(
                        onClick = {
                            viewModel.saveOrPublishPost(
                                post = buildPost(PostStatus.QUEUED_BACKEND),
                                dispatchToBackendNow = true
                            )
                        },
                        enabled = captionInput.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("publish_now_button")
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Publish API")
                    }
                }
            }
        }

        item { Spacer(Modifier.height(28.dp)) }
    }

    if (showScheduleDialog) {
        AlertDialog(
            onDismissRequest = { showScheduleDialog = false },
            title = { Text("Schedule Post") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Choose when to schedule this ${selectedType.displayName} in your Content Calendar:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2, 6, 24, 48, 72).forEach { hours ->
                            FilterChip(
                                selected = scheduleOffsetHours == hours,
                                onClick = { scheduleOffsetHours = hours },
                                label = { Text("In ${hours}h") }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val scheduledMs = System.currentTimeMillis() + scheduleOffsetHours * 3_600_000L
                        val parsedTags = hashtagsInput
                            .split(" ", ",", "\n")
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .take(30)
                        viewModel.saveOrPublishPost(
                            SocialPost(
                                title = titleInput.trim(),
                                caption = captionInput.trim(),
                                hashtags = parsedTags,
                                platform = selectedType.platform.name,
                                contentType = selectedType.name,
                                targetAccountId = selectedAccountId,
                                mediaUri = pickedMediaUri?.toString(),
                                mediaType = mediaKind,
                                status = PostStatus.SCHEDULED.name,
                                scheduledForEpochMs = scheduledMs
                            )
                        )
                        showScheduleDialog = false
                    }
                ) {
                    Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Confirm Schedule")
                }
            },
            dismissButton = {
                TextButton(onClick = { showScheduleDialog = false }) { Text("Cancel") }
            }
        )
    }
}
