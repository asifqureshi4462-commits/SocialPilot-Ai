package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.OfficialPlatformSpecs
import com.example.data.model.SocialPlatform
import com.example.data.model.safeEnum
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.PlatformBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.statusColor
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.SocialPilotViewModel
import com.example.ui.viewmodel.UiState

@Composable
fun AccountsScreen(
    viewModel: SocialPilotViewModel,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val accountsState by viewModel.accountsState.collectAsStateWithLifecycle()
    val backendUrl by viewModel.backendUrl.collectAsStateWithLifecycle()

    var showConnectDialog by remember { mutableStateOf(false) }
    var selectedPlatform by remember { mutableStateOf(SocialPlatform.YOUTUBE) }
    var handleInput by remember { mutableStateOf("") }
    var displayNameInput by remember { mutableStateOf("") }
    var externalIdInput by remember { mutableStateOf("") }
    var expandedSpecPlatform by remember { mutableStateOf<SocialPlatform?>(SocialPlatform.YOUTUBE) }

    val accounts = (accountsState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Social Accounts",
                subtitle = "YouTube, Instagram Professional & Facebook Pages",
                trailing = {
                    Button(
                        onClick = { showConnectDialog = true },
                        modifier = Modifier.testTag("connect_account_button")
                    ) {
                        Icon(Icons.Rounded.AddLink, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Connect")
                    }
                }
            )
        }

        item {
            Surface(
                color = StatusWarning.copy(alpha = 0.12f),
                shape = MaterialTheme.shapes.medium,
                border = androidx.compose.foundation.BorderStroke(1.dp, StatusWarning.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = StatusWarning)
                        Text("Official OAuth 2.0 & API Policy", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = if (backendUrl.isBlank()) {
                            "No HTTPS backend URL is currently configured. OAuth tokens are never stored on the Android device. Configure your Node.js backend in Profile -> Settings to complete live Google/Meta OAuth."
                        } else {
                            "Backend server configured: $backendUrl. Tap 'Launch OAuth' on any platform below to request an official authorization URL."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (backendUrl.isBlank()) {
                        TextButton(onClick = onOpenSettings) {
                            Text("Configure Backend Server in Settings")
                        }
                    }
                }
            }
        }

        if (accountsState is UiState.Error) {
            item { ErrorBanner((accountsState as UiState.Error).message) }
        }

        if (accounts.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.LinkOff,
                    title = "No social accounts linked",
                    message = "Register a YouTube channel, Instagram Professional account, or Facebook Page target or launch OAuth via your backend."
                ) {
                    Button(onClick = { showConnectDialog = true }) {
                        Text("Add Account Target")
                    }
                }
            }
        } else {
            items(accounts, key = { it.id }) { account ->
                val platform = safeEnum(account.platform, SocialPlatform.YOUTUBE)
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
                            PlatformBadge(platform)
                            StatusPill(text = account.status, color = statusColor(account.status))
                        }
                        Text(account.displayName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${account.accountHandle} • ID: ${account.externalAccountId}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Scopes: ${account.grantedScopes.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!account.lastError.isNullOrBlank()) {
                            Text(
                                text = account.lastError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = StatusWarning
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.requestBackendOAuthUrl(platform) { authUrl ->
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(authUrl))
                                        context.startActivity(intent)
                                    }
                                }
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Reauthorize OAuth")
                            }
                            IconButton(onClick = { viewModel.removeAccount(account.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Disconnect account",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Platform API Requirements",
                subtitle = "Scopes, eligibility & app review details"
            )
        }

        items(SocialPlatform.entries) { platform ->
            val spec = OfficialPlatformSpecs.specs.getValue(platform)
            val expanded = expandedSpecPlatform == platform
            GlassCard(onClick = { expandedSpecPlatform = if (expanded) null else platform }) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlatformBadge(platform)
                        Text(
                            text = if (expanded) "Hide details" else "View API rules",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(spec.officialApiName, style = MaterialTheme.typography.titleMedium)

                    if (expanded) {
                        Text("Required OAuth Scopes:", style = MaterialTheme.typography.labelLarge)
                        spec.requiredScopes.forEach { scope ->
                            Text(
                                text = "• $scope",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text("Eligibility:", style = MaterialTheme.typography.labelLarge)
                        spec.eligibilityRequirements.forEach { req ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    Icons.Rounded.CheckCircleOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(req, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Text("Quota & Review Notes:", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = spec.appReviewAndQuotaNotes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                viewModel.requestBackendOAuthUrl(platform) { authUrl ->
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(authUrl)))
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Launch ${platform.displayName} OAuth")
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showConnectDialog) {
        AlertDialog(
            onDismissRequest = { showConnectDialog = false },
            title = { Text("Configure Social Target") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SocialPlatform.entries.forEach { platform ->
                            FilterChip(
                                selected = selectedPlatform == platform,
                                onClick = { selectedPlatform = platform },
                                label = { Text(platform.displayName) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = displayNameInput,
                        onValueChange = { displayNameInput = it },
                        label = { Text("Channel / Page Name") },
                        placeholder = { Text("AI Content Studio") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = handleInput,
                        onValueChange = { handleInput = it },
                        label = { Text("Handle (@username)") },
                        placeholder = { Text("@aicontentstudio") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = externalIdInput,
                        onValueChange = { externalIdInput = it },
                        label = { Text("Channel / Page ID") },
                        placeholder = { Text("UC_xxxx or Page ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Note: Account stays in Pending App Review / Reauth Required until verified via official OAuth 2.0 on your backend.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val spec = OfficialPlatformSpecs.specs.getValue(selectedPlatform)
                        viewModel.saveAccountConfiguration(
                            platform = selectedPlatform,
                            handle = handleInput,
                            displayName = displayNameInput,
                            externalId = externalIdInput,
                            scopes = spec.requiredScopes
                        )
                        handleInput = ""
                        displayNameInput = ""
                        externalIdInput = ""
                        showConnectDialog = false
                    }
                ) {
                    Text("Save Target")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConnectDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
