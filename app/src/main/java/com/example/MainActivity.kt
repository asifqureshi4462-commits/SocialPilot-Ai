package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.remote.BackendSyncClient
import com.example.data.repository.GeminiAiRepository
import com.example.data.repository.SocialPilotRepository
import com.example.security.LocalPreferencesManager
import com.example.security.authStateFlow
import com.example.security.configureAppCheck
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.AuthAndOnboardingScreen
import com.example.ui.screens.CreateContentScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HubDestination
import com.example.ui.screens.HubSecondaryScreen
import com.example.ui.screens.InboxScreen
import com.example.ui.screens.ProfileAndSettingsScreen
import com.example.ui.theme.SocialPilotTheme
import com.example.ui.viewmodel.SocialPilotViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class MainTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    ACCOUNTS("accounts", "Accounts", Icons.Rounded.Hub, Icons.Outlined.Hub),
    CREATE("create", "Create", Icons.Rounded.AddCircle, Icons.Outlined.AddCircleOutline),
    INBOX("inbox", "Inbox", Icons.Rounded.Inbox, Icons.Outlined.Inbox),
    PROFILE("profile", "Profile", Icons.Rounded.AccountCircle, Icons.Outlined.AccountCircle)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val prefs = remember(context) { LocalPreferencesManager(context.applicationContext) }
            val themeMode by prefs.themeMode.collectAsStateWithLifecycle(initialValue = "SYSTEM")

            SocialPilotTheme(themeMode = themeMode) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SocialPilotAppContent()
                }
            }
        }
    }
}

@Composable
private fun SocialPilotAppContent() {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthAndOnboardingScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedWorkspace(currentUserId = user.uid)
        }
    }
}

@Composable
private fun AuthenticatedWorkspace(currentUserId: String) {
    val viewModel: SocialPilotViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                SocialPilotViewModel(
                    repository = SocialPilotRepository(db),
                    aiRepository = GeminiAiRepository(),
                    backendClient = BackendSyncClient(),
                    preferencesManager = LocalPreferencesManager(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    var activeTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    var activeHub by rememberSaveable { mutableStateOf<HubDestination?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearActionMessage()
        }
    }

    if (activeHub != null) {
        HubSecondaryScreen(
            destination = activeHub!!,
            viewModel = viewModel,
            onBack = { activeHub = null }
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 720.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        MainTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        MainTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.route}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(modifier = Modifier.widthIn(max = 760.dp)) {
                        when (activeTab) {
                            MainTab.HOME -> DashboardScreen(
                                viewModel = viewModel,
                                onOpenHub = { activeHub = it },
                                onNavigateCreate = { activeTab = MainTab.CREATE },
                                onNavigateAccounts = { activeTab = MainTab.ACCOUNTS },
                                onNavigateInbox = { activeTab = MainTab.INBOX }
                            )
                            MainTab.ACCOUNTS -> AccountsScreen(
                                viewModel = viewModel,
                                onOpenSettings = { activeTab = MainTab.PROFILE }
                            )
                            MainTab.CREATE -> CreateContentScreen(viewModel = viewModel)
                            MainTab.INBOX -> InboxScreen(viewModel = viewModel)
                            MainTab.PROFILE -> ProfileAndSettingsScreen(
                                viewModel = viewModel,
                                onOpenHub = { activeHub = it }
                            )
                        }
                    }
                }
            }
        }
    }
}
