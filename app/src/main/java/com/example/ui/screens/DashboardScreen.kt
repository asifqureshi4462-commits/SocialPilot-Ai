package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.PostStatus
import com.example.data.model.SocialPlatform
import com.example.data.model.safeEnum
import com.example.data.remote.BackendConnectionResult
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.PlatformBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.SocialPilotLogoBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.statusColor
import com.example.ui.theme.BrandPurple
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.AiTaskState
import com.example.ui.viewmodel.SocialPilotViewModel
import com.example.ui.viewmodel.UiState

enum class HubDestination(val label: String, val icon: ImageVector) {
    SCHEDULER("Scheduler", Icons.Rounded.Schedule),
    CALENDAR("AI Calendar", Icons.Rounded.CalendarMonth),
    ANALYTICS("Analytics", Icons.Rounded.Insights),
    AUTOMATIONS("Automations", Icons.Rounded.Bolt),
    TEAM("Team", Icons.Rounded.Group),
    NOTIFICATIONS("Alerts", Icons.Rounded.NotificationsActive)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: SocialPilotViewModel,
    onOpenHub: (HubDestination) -> Unit,
    onNavigateCreate: () -> Unit,
    onNavigateAccounts: () -> Unit,
    onNavigateInbox: () -> Unit
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val accountsState by viewModel.accountsState.collectAsStateWithLifecycle()
    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val commentsState by viewModel.commentsState.collectAsStateWithLifecycle()
    val rulesState by viewModel.rulesState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val backendStatus by viewModel.backendStatus.collectAsStateWithLifecycle()
    val assistantState by viewModel.assistantState.collectAsStateWithLifecycle()

    var showAiSheet by remember { mutableStateOf(false) }
    var aiPromptInput by remember { mutableStateOf("") }

    val profile = (profileState as? UiState.Success)?.data
    val accounts = (accountsState as? UiState.Success)?.data.orEmpty()
    val posts = (postsState as? UiState.Success)?.data.orEmpty()
    val comments = (commentsState as? UiState.Success)?.data.orEmpty()
    val rules = (rulesState as? UiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()

    val unreadNotifications = notifications.count { !it.readFlag }
    val totalFollowers = accounts.sumOf { it.followersCount }
    val totalViews = accounts.sumOf { it.viewsCount } + posts.sumOf { it.viewsCount }
    val scheduledCount = posts.count { it.status == PostStatus.SCHEDULED.name }
    val activeRulesCount = rules.count { it.enabled }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    SocialPilotLogoBadge(size = 42.dp)
                    Column {
                        Text(
                            text = profile?.brandName?.ifBlank { "AI Content Studio" } ?: "AI Content Studio",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Welcome, ${profile?.displayName ?: "Creator"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showAiSheet = true },
                        modifier = Modifier.testTag("open_ai_assistant_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Open AI Strategist",
                            tint = CyanAccent
                        )
                    }
                    IconButton(
                        onClick = { onOpenHub(HubDestination.NOTIFICATIONS) },
                        modifier = Modifier.testTag("open_notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadNotifications > 0) {
                                    Badge { Text("$unreadNotifications") }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = "Notifications"
                            )
                        }
                    }
                }
            }
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_dashboard_banner),
                    contentDescription = "SocialPilot AI Command Banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(NavyDeep.copy(alpha = 0.88f), NavyDeep.copy(alpha = 0.45f))
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "SocialPilot Command",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White
                            )
                            val backendBadgeText = when (backendStatus) {
                                is BackendConnectionResult.Connected -> "API Connected"
                                is BackendConnectionResult.Error -> "API Error"
                                BackendConnectionResult.NotConfigured -> "Backend Unlinked"
                            }
                            val backendBadgeColor = when (backendStatus) {
                                is BackendConnectionResult.Connected -> StatusSuccess
                                is BackendConnectionResult.Error -> StatusError
                                BackendConnectionResult.NotConfigured -> StatusWarning
                            }
                            StatusPill(text = backendBadgeText, color = backendBadgeColor)
                        }
                        Text(
                            text = "Manage YouTube, Instagram & Facebook workflows with real OAuth controls & Gemini AI.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 2
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onNavigateCreate,
                                modifier = Modifier.testTag("dashboard_create_button"),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text("New AI Post")
                            }
                            OutlinedButton(
                                onClick = { showAiSheet = true },
                                shape = MaterialTheme.shapes.small
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = CyanAccent
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Ask AI", color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        if (postsState is UiState.Error) {
            item { ErrorBanner((postsState as UiState.Error).message) }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                KpiMetricCard(
                    label = "Accounts",
                    value = "${accounts.size}",
                    accent = ElectricBlue,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    label = "Followers",
                    value = formatCompactNumber(totalFollowers),
                    accent = BrandPurple,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    label = "Total Views",
                    value = formatCompactNumber(totalViews),
                    accent = CyanAccent,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                KpiMetricCard(
                    label = "Scheduled",
                    value = "$scheduledCount",
                    accent = StatusSuccess,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    label = "Inbox Items",
                    value = "${comments.size}",
                    accent = StatusWarning,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    label = "Automations",
                    value = "$activeRulesCount active",
                    accent = ElectricBlue,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            SectionHeader(
                title = "Studio Modules",
                subtitle = "Scheduler, AI Calendar, Analytics, Automations & Team"
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(HubDestination.entries) { dest ->
                    Surface(
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.medium)
                            .clickable { onOpenHub(dest) }
                            .testTag("hub_${dest.name.lowercase()}"),
                        color = MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.medium,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = dest.label,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = dest.label,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Account Connection Status",
                subtitle = "Official API channels",
                trailing = {
                    OutlinedButton(onClick = onNavigateAccounts) {
                        Text("Manage")
                    }
                }
            )
        }

        if (accounts.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Insights,
                    title = "No social channels configured yet",
                    message = "Connect YouTube, Instagram Professional, or Facebook Pages via official OAuth 2.0 scopes in the Accounts tab."
                ) {
                    Button(onClick = onNavigateAccounts) {
                        Text("Configure Accounts")
                    }
                }
            }
        } else {
            items(accounts.take(3), key = { it.id }) { account ->
                val platform = safeEnum(account.platform, SocialPlatform.YOUTUBE)
                GlassCard(onClick = onNavigateAccounts) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            PlatformBadge(platform)
                            Text(account.displayName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${account.accountHandle} • ${account.apiAccessLevel}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(text = account.status, color = statusColor(account.status))
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Recent & Scheduled Posts",
                subtitle = "Latest drafts and scheduled queue",
                trailing = {
                    OutlinedButton(onClick = { onOpenHub(HubDestination.SCHEDULER) }) {
                        Text("Scheduler")
                    }
                }
            )
        }

        if (posts.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Schedule,
                    title = "No posts created yet",
                    message = "Use the Create tab to draft a YouTube video, Short, Instagram Reel, or Facebook post with Gemini AI."
                ) {
                    Button(onClick = onNavigateCreate) {
                        Text("Create First Post")
                    }
                }
            }
        } else {
            items(posts.take(4), key = { it.id }) { post ->
                val platform = safeEnum(post.platform, SocialPlatform.YOUTUBE)
                GlassCard(onClick = { onOpenHub(HubDestination.SCHEDULER) }) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlatformBadge(platform)
                            StatusPill(text = post.status, color = statusColor(post.status))
                        }
                        Text(
                            text = post.title.ifBlank { post.caption.take(60) },
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = post.caption,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!post.failureReason.isNullOrBlank()) {
                            Text(
                                text = post.failureReason,
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusError
                            )
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Recent Inbox Comments",
                subtitle = "Unified comments & AI reply drafts",
                trailing = {
                    OutlinedButton(onClick = onNavigateInbox) {
                        Text("Open Inbox")
                    }
                }
            )
        }

        if (comments.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.ChatBubbleOutline,
                    title = "Inbox is clear",
                    message = "Log or sync comments in the Inbox tab to generate tone-matched AI reply suggestions."
                )
            }
        } else {
            items(comments.take(3), key = { it.id }) { comment ->
                val platform = safeEnum(comment.platform, SocialPlatform.YOUTUBE)
                GlassCard(onClick = onNavigateInbox) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            PlatformBadge(platform)
                            StatusPill(text = comment.replyStatus, color = statusColor(comment.replyStatus))
                        }
                        Text(
                            text = "${comment.authorName} on ${comment.postTitle}",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = comment.commentText,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAiSheet) {
        ModalBottomSheet(onDismissRequest = { showAiSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = CyanAccent)
                    Text("SocialPilot AI Strategist", style = MaterialTheme.typography.headlineSmall)
                }
                Text(
                    text = "Ask for YouTube hook ideas, Instagram Reel scripts, Facebook engagement prompts, or posting strategy.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = aiPromptInput,
                    onValueChange = { aiPromptInput = it },
                    label = { Text("Ask AI Strategist") },
                    placeholder = { Text("e.g. Give me 3 YouTube Short hooks for AI tools") },
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = {
                        IconButton(onClick = { viewModel.askAiAssistant(aiPromptInput) }) {
                            Icon(Icons.Rounded.Send, contentDescription = "Send prompt")
                        }
                    }
                )

                when (val state = assistantState) {
                    AiTaskState.Idle -> Unit
                    AiTaskState.Loading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text("Thinking with Gemini...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    is AiTaskState.Streaming -> {
                        GlassCard {
                            Text(
                                text = state.partialText,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                    is AiTaskState.Success -> {
                        GlassCard {
                            Text(
                                text = state.data,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                    is AiTaskState.Error -> {
                        ErrorBanner(state.message)
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun KpiMetricCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(24.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(accent)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

fun formatCompactNumber(value: Long): String = when {
    value >= 1_000_000 -> String.format("%.1fM", value / 1_000_000.0)
    value >= 1_000 -> String.format("%.1fK", value / 1_000.0)
    else -> value.toString()
}
