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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ReplyTone
import com.example.data.model.safeEnum
import com.example.data.remote.BackendConnectionResult
import com.example.security.signOutUser
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SocialPilotLogoBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.BrandPurple
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.SocialPilotViewModel
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileAndSettingsScreen(
    viewModel: SocialPilotViewModel,
    onOpenHub: (HubDestination) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val backendUrl by viewModel.backendUrl.collectAsStateWithLifecycle()
    val backendStatus by viewModel.backendStatus.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data

    var displayName by remember { mutableStateOf("") }
    var brandName by remember { mutableStateOf("AI Content Studio") }
    var backendUrlInput by remember { mutableStateOf("") }
    var selectedTone by remember { mutableStateOf(ReplyTone.FRIENDLY) }
    var rateLimit by remember { mutableIntStateOf(15) }

    LaunchedEffect(profile, backendUrl) {
        if (profile != null) {
            displayName = profile.displayName
            brandName = profile.brandName
            selectedTone = safeEnum(profile.defaultReplyTone, ReplyTone.FRIENDLY)
            rateLimit = profile.autoReplyLimitPerHour.toInt()
        }
        if (backendUrlInput.isBlank() && backendUrl.isNotBlank()) {
            backendUrlInput = backendUrl
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GlassCard {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SocialPilotLogoBadge(size = 54.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile?.displayName ?: "Creator",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = profile?.email ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        StatusPill(text = "${profile?.plan ?: "FREE"} PLAN", color = BrandPurple)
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
                        Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = CyanAccent)
                        Text("Appearance & Theme", style = MaterialTheme.typography.titleMedium)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("SYSTEM" to "Automatic", "DARK" to "Dark Mode", "LIGHT" to "Light Mode").forEach { (key, label) ->
                            FilterChip(
                                selected = themeMode.equals(key, ignoreCase = true),
                                onClick = { viewModel.setThemeMode(key) },
                                label = { Text(label) }
                            )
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Backend & OAuth Server", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Enter your deployed SocialPilot Node.js/Express HTTPS URL to enable live YouTube, Instagram, and Facebook OAuth & publishing.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = backendUrlInput,
                        onValueChange = { backendUrlInput = it },
                        label = { Text("HTTPS Backend URL") },
                        placeholder = { Text("https://api.socialpilot.example.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.testBackendConnection(backendUrlInput) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Test Health")
                        }
                        Button(
                            onClick = {
                                viewModel.saveSettings(
                                    displayName = displayName.ifBlank { "Creator" },
                                    brandName = brandName,
                                    themeMode = themeMode,
                                    defaultTone = selectedTone,
                                    autoReplyLimit = rateLimit,
                                    backendUrlInput = backendUrlInput
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_settings_button")
                        ) {
                            Text("Save Settings")
                        }
                    }
                    when (val status = backendStatus) {
                        BackendConnectionResult.NotConfigured -> StatusPill("No backend configured", StatusWarning)
                        is BackendConnectionResult.Connected -> StatusPill(
                            "Connected • PostgreSQL=${status.health.postgresConnected}",
                            StatusSuccess
                        )
                        is BackendConnectionResult.Error -> StatusPill(status.message, StatusError)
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
                    Text("Workspace & AI Defaults", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = brandName,
                        onValueChange = { brandName = it },
                        label = { Text("Brand Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Default AI Reply Tone", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReplyTone.entries.forEach { tone ->
                            FilterChip(
                                selected = selectedTone == tone,
                                onClick = { selectedTone = tone },
                                label = { Text(tone.displayName) }
                            )
                        }
                    }
                    Text("AI Auto-Reply Safety Limit (per hour)", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(5, 15, 30, 50).forEach { limit ->
                            FilterChip(
                                selected = rateLimit == limit,
                                onClick = { rateLimit = limit },
                                label = { Text("$limit/hr") }
                            )
                        }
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = BrandPurple)
                        Text("Subscription Architecture", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Free Tier: 3 channels, AI Studio drafts, manual approval inbox.\nPro / Enterprise (Billing Integration Ready): Unlimited workspaces, team RBAC, automated background scheduling.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { onOpenHub(HubDestination.TEAM) }) {
                            Text("Team & Roles")
                        }
                        OutlinedButton(onClick = { onOpenHub(HubDestination.NOTIFICATIONS) }) {
                            Text("Audit & Alerts")
                        }
                    }
                }
            }
        }

        item {
            GlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = StatusSuccess)
                        Text("Security & API Transparency", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "• OAuth tokens are stored encrypted (AES-256-GCM) strictly on the Node.js backend.\n• Firestore security rules enforce per-user UID isolation and immutable audit logs.\n• Firebase AI Logic uses App Check attestation (no client API keys).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Button(
                onClick = { signOutUser(credentialManager, scope) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StatusError,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}
