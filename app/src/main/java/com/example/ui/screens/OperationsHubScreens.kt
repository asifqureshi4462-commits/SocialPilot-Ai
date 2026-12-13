package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AutomationAction
import com.example.data.model.AutomationRule
import com.example.data.model.AutomationTrigger
import com.example.data.model.PostStatus
import com.example.data.model.ReplyTone
import com.example.data.model.SocialPlatform
import com.example.data.model.TeamRole
import com.example.data.model.safeEnum
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.PlatformBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.platformColor
import com.example.ui.components.statusColor
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.StatusError
import com.example.ui.viewmodel.AiTaskState
import com.example.ui.viewmodel.SocialPilotViewModel
import com.example.ui.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HubSecondaryScreen(
    destination: HubDestination,
    viewModel: SocialPilotViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(destination.label) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (destination) {
                HubDestination.SCHEDULER -> SchedulerContent(viewModel)
                HubDestination.CALENDAR -> AiCalendarContent(viewModel)
                HubDestination.ANALYTICS -> AnalyticsContent(viewModel)
                HubDestination.AUTOMATIONS -> AutomationBuilderContent(viewModel)
                HubDestination.TEAM -> TeamCollaborationContent(viewModel)
                HubDestination.NOTIFICATIONS -> NotificationsAndAuditContent(viewModel)
            }
        }
    }
}

@Composable
private fun SchedulerContent(viewModel: SocialPilotViewModel) {
    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val posts = (postsState as? UiState.Success)?.data.orEmpty()
    val formatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Post Scheduler",
                subtitle = "Manage scheduled, pending approval & failed publishing jobs"
            )
        }
        if (posts.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Schedule,
                    title = "No posts in scheduler",
                    message = "Draft or schedule posts from the Create tab to track publishing queues here."
                )
            }
        } else {
            items(posts, key = { it.id }) { post ->
                val platform = safeEnum(post.platform, SocialPlatform.YOUTUBE)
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
                            StatusPill(text = post.status, color = statusColor(post.status))
                        }
                        Text(post.title.ifBlank { post.contentType }, style = MaterialTheme.typography.titleMedium)
                        Text(post.caption, style = MaterialTheme.typography.bodyMedium, maxLines = 3)
                        if (post.scheduledForEpochMs > 0L) {
                            Text(
                                text = "Scheduled for: ${formatter.format(Date(post.scheduledForEpochMs))}",
                                style = MaterialTheme.typography.labelMedium,
                                color = CyanAccent
                            )
                        }
                        if (!post.failureReason.isNullOrBlank()) {
                            Text(post.failureReason, style = MaterialTheme.typography.labelSmall, color = StatusError)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (post.status == PostStatus.FAILED.name) {
                                Button(onClick = { viewModel.retryFailedPost(post) }) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Retry")
                                }
                            }
                            if (post.status == PostStatus.PENDING_APPROVAL.name) {
                                Button(onClick = { viewModel.approvePost(post.id) }) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Approve")
                                }
                            }
                            OutlinedButton(onClick = { viewModel.deletePost(post.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Delete")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiCalendarContent(viewModel: SocialPilotViewModel) {
    val calendarState by viewModel.calendarState.collectAsStateWithLifecycle()
    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    var campaignInput by remember { mutableStateOf("AI Content Studio Creator Tips") }
    val scheduledPosts = (postsState as? UiState.Success)?.data
        .orEmpty()
        .filter { it.status == PostStatus.SCHEDULED.name || it.status == PostStatus.DRAFT.name }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Gemini AI Content Calendar", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = campaignInput,
                        onValueChange = { campaignInput = it },
                        label = { Text("Channel Niche or Weekly Theme") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { viewModel.generateAiCalendar(campaignInput) },
                        enabled = calendarState !is AiTaskState.Loading,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (calendarState is AiTaskState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Planning Week...")
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Generate 5-Day Cross-Platform Plan")
                        }
                    }
                }
            }
        }

        when (val state = calendarState) {
            is AiTaskState.Error -> item { ErrorBanner(state.message) }
            is AiTaskState.Success -> {
                items(state.data) { idea ->
                    GlassCard {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(idea.dayLabel, style = MaterialTheme.typography.titleMedium, color = CyanAccent)
                                StatusPill(text = idea.platform, color = MaterialTheme.colorScheme.primary)
                            }
                            Text(idea.topic, style = MaterialTheme.typography.titleMedium)
                            Text(idea.hook, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            else -> Unit
        }

        item {
            SectionHeader(
                title = "Planned Workspace Items (${scheduledPosts.size})",
                subtitle = "Drafts & scheduled posts"
            )
        }
        if (scheduledPosts.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.CalendarMonth,
                    title = "No planned posts yet",
                    message = "Generate ideas above or schedule posts in the Create tab."
                )
            }
        } else {
            items(scheduledPosts, key = { it.id }) { post ->
                GlassCard {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(post.title.ifBlank { post.contentType }, style = MaterialTheme.typography.titleMedium)
                        Text(post.caption, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsContent(viewModel: SocialPilotViewModel) {
    val accountsState by viewModel.accountsState.collectAsStateWithLifecycle()
    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val accounts = (accountsState as? UiState.Success)?.data.orEmpty()
    val posts = (postsState as? UiState.Success)?.data.orEmpty()

    val countsByPlatform = SocialPlatform.entries.map { platform ->
        val platformPosts = posts.filter { it.platform == platform.name }
        val platformAccounts = accounts.filter { it.platform == platform.name }
        Triple(platform, platformPosts.size, platformAccounts.sumOf { it.followersCount })
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Analytics & API Metrics",
                subtitle = "Showing strictly verified workspace & synced API counts (zero simulated stats)"
            )
        }

        item {
            GlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Content Output by Platform", style = MaterialTheme.typography.titleMedium)
                    val maxPosts = (countsByPlatform.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                    ) {
                        val barWidth = size.width / (countsByPlatform.size * 2f)
                        countsByPlatform.forEachIndexed { index, (platform, count, _) ->
                            val ratio = count.toFloat() / maxPosts.toFloat()
                            val barHeight = (size.height * 0.8f * ratio).coerceAtLeast(10f)
                            val x = (index * 2f + 0.5f) * barWidth
                            drawRoundRect(
                                color = platformColor(platform),
                                topLeft = Offset(x, size.height - barHeight),
                                size = Size(barWidth, barHeight),
                                cornerRadius = CornerRadius(14f, 14f)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        countsByPlatform.forEach { (platform, count, followers) ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(platform.displayName, style = MaterialTheme.typography.labelLarge)
                                Text("$count posts • $followers followers", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        if (accounts.isEmpty() && posts.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Insights,
                    title = "No live analytics synced yet",
                    message = "Connect YouTube Analytics, Instagram Insights, or Facebook Page Insights via your HTTPS backend to populate live views, likes, and reach."
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AutomationBuilderContent(viewModel: SocialPilotViewModel) {
    val rulesState by viewModel.rulesState.collectAsStateWithLifecycle()
    val rules = (rulesState as? UiState.Success)?.data.orEmpty()
    var showCreateDialog by remember { mutableStateOf(false) }

    var ruleName by remember { mutableStateOf("") }
    var trigger by remember { mutableStateOf(AutomationTrigger.NEW_COMMENT) }
    var action by remember { mutableStateOf(AutomationAction.REQUEST_APPROVAL) }
    var platformFilter by remember { mutableStateOf("ALL") }
    var maxPerHour by remember { mutableIntStateOf(10) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Automation Builder",
                subtitle = "Trigger -> Action rules with hourly rate caps",
                trailing = {
                    Button(onClick = { showCreateDialog = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New Rule")
                    }
                }
            )
        }

        if (rules.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Bolt,
                    title = "No automation workflows yet",
                    message = "Create rules like 'New comment -> Generate AI reply & Request approval' with built-in rate limits."
                ) {
                    Button(onClick = { showCreateDialog = true }) { Text("Create Workflow") }
                }
            }
        } else {
            items(rules, key = { it.id }) { rule ->
                GlassCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(rule.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Switch(
                                checked = rule.enabled,
                                onCheckedChange = { viewModel.toggleAutomationRule(rule.id, it) }
                            )
                        }
                        Text(
                            text = "Trigger: ${safeEnum(rule.triggerType, AutomationTrigger.NEW_COMMENT).displayName}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Action: ${safeEnum(rule.actionType, AutomationAction.REQUEST_APPROVAL).displayName}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Scope: ${rule.platformFilter} • Cap: ${rule.maxActionsPerHour}/hr",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            IconButton(onClick = { viewModel.deleteAutomationRule(rule.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete rule", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create Automation Rule") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = ruleName,
                        onValueChange = { ruleName = it },
                        label = { Text("Rule Name") },
                        placeholder = { Text("Comment Approval Assistant") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Trigger", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AutomationTrigger.entries.take(3).forEach { t ->
                            FilterChip(
                                selected = trigger == t,
                                onClick = { trigger = t },
                                label = { Text(t.displayName) }
                            )
                        }
                    }
                    Text("Action", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AutomationAction.entries.take(4).forEach { a ->
                            FilterChip(
                                selected = action == a,
                                onClick = { action = a },
                                label = { Text(a.displayName) }
                            )
                        }
                    }
                    Text("Platform & Hourly Limit", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ALL", "YOUTUBE", "INSTAGRAM", "FACEBOOK").forEach { pf ->
                            FilterChip(
                                selected = platformFilter == pf,
                                onClick = { platformFilter = pf },
                                label = { Text(pf) }
                            )
                        }
                        listOf(5, 15, 30).forEach { cap ->
                            FilterChip(
                                selected = maxPerHour == cap,
                                onClick = { maxPerHour = cap },
                                label = { Text("$cap/hr") }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createAutomationRule(
                            AutomationRule(
                                name = ruleName.ifBlank { "${trigger.displayName} Rule" },
                                triggerType = trigger.name,
                                actionType = action.name,
                                platformFilter = platformFilter,
                                replyTone = ReplyTone.FRIENDLY.name,
                                maxActionsPerHour = maxPerHour.toLong(),
                                enabled = true
                            )
                        )
                        ruleName = ""
                        showCreateDialog = false
                    }
                ) { Text("Create Rule") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeamCollaborationContent(viewModel: SocialPilotViewModel) {
    val teamState by viewModel.teamState.collectAsStateWithLifecycle()
    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val members = (teamState as? UiState.Success)?.data.orEmpty()
    val pendingPosts = (postsState as? UiState.Success)?.data.orEmpty()
        .filter { it.status == PostStatus.PENDING_APPROVAL.name }

    var showInviteDialog by remember { mutableStateOf(false) }
    var inviteName by remember { mutableStateOf("") }
    var inviteEmail by remember { mutableStateOf("") }
    var inviteRole by remember { mutableStateOf(TeamRole.EDITOR) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Team & Content Approvals",
                subtitle = "Role-based access control (RBAC)",
                trailing = {
                    Button(onClick = { showInviteDialog = true }) {
                        Icon(Icons.Rounded.GroupAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Invite")
                    }
                }
            )
        }

        if (pendingPosts.isNotEmpty()) {
            item {
                Text("Pending Approval (${pendingPosts.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(pendingPosts, key = { it.id }) { post ->
                GlassCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(post.title.ifBlank { post.contentType }, style = MaterialTheme.typography.titleMedium)
                        Text(post.caption, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                        Button(onClick = { viewModel.approvePost(post.id) }) {
                            Text("Approve for Schedule")
                        }
                    }
                }
            }
        }

        if (members.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.GroupAdd,
                    title = "Solo workspace",
                    message = "Invite editors, approvers, or admins to collaborate on content drafts and approvals."
                ) {
                    Button(onClick = { showInviteDialog = true }) { Text("Invite Member") }
                }
            }
        } else {
            items(members, key = { it.id }) { member ->
                val role = safeEnum(member.role, TeamRole.VIEWER)
                GlassCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(member.name, style = MaterialTheme.typography.titleMedium)
                                Text(member.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusPill(text = role.displayName, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            text = "Publish: ${member.canPublish} • Approve: ${member.canApprove} • Status: ${member.inviteStatus}",
                            style = MaterialTheme.typography.labelSmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(TeamRole.ADMIN, TeamRole.EDITOR, TeamRole.APPROVER, TeamRole.VIEWER).forEach { r ->
                                    FilterChip(
                                        selected = role == r,
                                        onClick = { viewModel.updateMemberRole(member.id, r) },
                                        label = { Text(r.displayName) }
                                    )
                                }
                            }
                            IconButton(onClick = { viewModel.removeTeamMember(member.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove member", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showInviteDialog) {
        AlertDialog(
            onDismissRequest = { showInviteDialog = false },
            title = { Text("Invite Team Member") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = inviteName,
                        onValueChange = { inviteName = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = inviteEmail,
                        onValueChange = { inviteEmail = it },
                        label = { Text("Email Address") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(TeamRole.ADMIN, TeamRole.EDITOR, TeamRole.APPROVER, TeamRole.VIEWER).forEach { r ->
                            FilterChip(
                                selected = inviteRole == r,
                                onClick = { inviteRole = r },
                                label = { Text(r.displayName) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.inviteTeamMember(inviteName, inviteEmail, inviteRole)
                        inviteName = ""
                        inviteEmail = ""
                        showInviteDialog = false
                    }
                ) { Text("Send Invite") }
            },
            dismissButton = {
                TextButton(onClick = { showInviteDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun NotificationsAndAuditContent(viewModel: SocialPilotViewModel) {
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val auditLogsState by viewModel.auditLogsState.collectAsStateWithLifecycle()

    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val logs = (auditLogsState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Alerts & Notifications",
                subtitle = "Publishing, OAuth expiration, comments & schedule reminders"
            )
        }
        if (notifications.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.NotificationsNone,
                    title = "No alerts yet",
                    message = "Publishing outcomes, auth expiration alerts, and comment notifications will appear here."
                )
            }
        } else {
            items(notifications, key = { it.id }) { item ->
                GlassCard(onClick = { if (!item.readFlag) viewModel.markNotificationRead(item.id) }) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(item.title, style = MaterialTheme.typography.titleMedium)
                            StatusPill(
                                text = if (item.readFlag) "Read" else "New",
                                color = if (item.readFlag) MaterialTheme.colorScheme.onSurfaceVariant else CyanAccent
                            )
                        }
                        Text(item.message, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Security Audit Log",
                subtitle = "Immutable workspace activity record"
            )
        }
        items(logs.take(15), key = { it.id }) { log ->
            GlassCard {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(log.action, style = MaterialTheme.typography.labelLarge)
                    Text(log.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
