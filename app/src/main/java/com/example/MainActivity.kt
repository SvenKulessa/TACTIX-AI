package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.firebase.configureAppCheck
import com.example.data.firebase.currentFirebaseUserOrNull
import com.example.data.firebase.hasDefaultFirebaseApp
import com.example.ui.TactixViewModel
import com.example.ui.screens.AnalyticsHubScreen
import com.example.ui.screens.CoachScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FormationLabScreen
import com.example.ui.screens.KnowledgeCenterScreen
import com.example.ui.screens.MarketRadarScreen
import com.example.ui.screens.MatchAnalysisScreen
import com.example.ui.screens.PlayerComparisonScreen
import com.example.ui.screens.Routes
import com.example.ui.screens.SettingsPrivacyScreen
import com.example.ui.screens.SquadLabScreen
import com.example.ui.screens.TrainingLabScreen
import com.example.ui.screens.VisionLabScreen
import com.example.ui.theme.TactixAiTheme
import com.example.ui.theme.TactixBackground
import com.example.ui.theme.TactixPrimary
import com.example.ui.theme.TactixSurface
import com.example.ui.theme.TactixTextMuted
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase ops
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            TactixAiTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = TactixBackground) {
                    TactixAppRoot()
                }
            }
        }
    }
}

private data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val primaryTabs = listOf(
    BottomNavTab(Routes.DASHBOARD, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    BottomNavTab(Routes.SQUAD, "Squad", Icons.Filled.Groups, Icons.Outlined.Groups, "nav_squad"),
    BottomNavTab(Routes.VISION, "Vision", Icons.Filled.Videocam, Icons.Outlined.Videocam, "nav_vision"),
    BottomNavTab(Routes.ANALYTICS, "Analytics", Icons.Filled.Analytics, Icons.Outlined.Analytics, "nav_analytics"),
    BottomNavTab(Routes.COACH, "Coach", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_coach")
)

@Composable
private fun TactixAppRoot(viewModel: TactixViewModel = viewModel()) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.DASHBOARD

    val data by viewModel.activeCockpitData.collectAsStateWithLifecycle()
    val selectedModel by viewModel.selectedModel.collectAsStateWithLifecycle()
    val selectedPersona by viewModel.selectedPersona.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val isChatLoading by viewModel.isChatLoading.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val quickTipState by viewModel.quickTipState.collectAsStateWithLifecycle()
    val selectedResolution by viewModel.selectedResolution.collectAsStateWithLifecycle()
    val imageGenState by viewModel.imageGenState.collectAsStateWithLifecycle()
    val visionAiState by viewModel.visionAiState.collectAsStateWithLifecycle()
    val extractedDraft by viewModel.extractedDraft.collectAsStateWithLifecycle()
    val isExtractingCard by viewModel.isExtractingCard.collectAsStateWithLifecycle()
    val probeResults by viewModel.probeResults.collectAsStateWithLifecycle()
    val isProbing by viewModel.isProbing.collectAsStateWithLifecycle()
    val knowledgeEntries by viewModel.knowledgeEntries.collectAsStateWithLifecycle()
    val atlasHandoffs by viewModel.atlasHandoffs.collectAsStateWithLifecycle()
    val knowledgeSyncState by viewModel.knowledgeSyncState.collectAsStateWithLifecycle()
    val compareLeftId by viewModel.compareLeftId.collectAsStateWithLifecycle()
    val compareRightId by viewModel.compareRightId.collectAsStateWithLifecycle()
    val selectedMatchId by viewModel.selectedMatchId.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val firebaseReady = remember(context) { hasDefaultFirebaseApp(context) }
    var currentUser by remember { mutableStateOf(currentFirebaseUserOrNull(context)) }
    DisposableEffect(firebaseReady) {
        if (!firebaseReady) {
            currentUser = null
            viewModel.bindCloudUser(null)
            return@DisposableEffect onDispose {}
        }
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            viewModel.bindCloudUser(auth.currentUser?.uid)
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        statusBanner?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusBanner()
        }
    }

    val navigateToTab: (String) -> Unit = { route ->
        if (route in primaryTabs.map { it.route }) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navController.navigate(route) {
                launchSingleTop = true
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val showPrimaryChrome = currentRoute in primaryTabs.map { it.route }

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = TactixBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail && showPrimaryChrome) {
                    NavigationBar(
                        containerColor = TactixSurface,
                        contentColor = TactixPrimary,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        primaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = TactixPrimary,
                                    selectedTextColor = TactixPrimary,
                                    unselectedIconColor = TactixTextMuted,
                                    unselectedTextColor = TactixTextMuted,
                                    indicatorColor = TactixPrimary.copy(alpha = 0.14f)
                                ),
                                modifier = Modifier.testTag(tab.testTag)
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
                if (useRail && showPrimaryChrome) {
                    NavigationRail(
                        containerColor = TactixSurface,
                        contentColor = TactixPrimary
                    ) {
                        primaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = TactixPrimary,
                                    selectedTextColor = TactixPrimary,
                                    unselectedIconColor = TactixTextMuted,
                                    unselectedTextColor = TactixTextMuted,
                                    indicatorColor = TactixPrimary.copy(alpha = 0.14f)
                                )
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.DASHBOARD,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(Routes.DASHBOARD) {
                        DashboardScreen(
                            data = data,
                            quickTipState = quickTipState,
                            isSignedIn = currentUser != null,
                            onSelectDataMode = viewModel::setDataMode,
                            onRequestQuickTip = viewModel::requestQuickTip,
                            onNavigate = navigateToTab
                        )
                    }
                    composable(Routes.SQUAD) {
                        SquadLabScreen(
                            data = data,
                            isSignedIn = currentUser != null,
                            onNavigate = navigateToTab,
                            onToggleSquad = viewModel::toggleSquadSlot,
                            onAddManualPlayer = viewModel::addManualPlayer,
                            onSyncSquadCloud = viewModel::syncCurrentSquadToCloud,
                            onSelectDataMode = viewModel::setDataMode
                        )
                    }
                    composable(Routes.VISION) {
                        VisionLabScreen(
                            data = data,
                            visionAiState = visionAiState,
                            extractedDraft = extractedDraft,
                            isExtractingCard = isExtractingCard,
                            onImportVideo = viewModel::importVideo,
                            onDeleteVideo = viewModel::deleteVideo,
                            onAnalyzeScreenshot = viewModel::analyzeImageWithVision,
                            onExtractPlayerCard = viewModel::extractPlayerCard,
                            onCommitExtractedPlayer = viewModel::commitExtractedPlayer,
                            onDismissExtractedPlayer = viewModel::dismissExtractedPlayer,
                            onCreateMatchFromVideo = viewModel::createMatchFromVideo,
                            onOpenMatchAnalysis = { navigateToTab(Routes.MATCH_ANALYSIS) }
                        )
                    }
                    composable(Routes.ANALYTICS) {
                        AnalyticsHubScreen(
                            data = data,
                            onNavigate = navigateToTab
                        )
                    }
                    composable(Routes.COACH) {
                        CoachScreen(
                            data = data,
                            selectedModel = selectedModel,
                            selectedPersona = selectedPersona,
                            streamingReply = streamingReply,
                            isChatLoading = isChatLoading,
                            chatError = chatError,
                            selectedResolution = selectedResolution,
                            imageGenState = imageGenState,
                            onSelectModel = viewModel::setModel,
                            onSelectPersona = viewModel::setPersona,
                            onSendMessage = viewModel::sendCoachMessage,
                            onClearHistory = viewModel::clearCoachHistory,
                            onSelectResolution = viewModel::setImageResolution,
                            onGenerateImage = viewModel::generateTacticsImage
                        )
                    }
                    composable(Routes.PLAYER_COMPARE) {
                        PlayerComparisonScreen(
                            data = data,
                            leftId = compareLeftId,
                            rightId = compareRightId,
                            onSelectPair = viewModel::setComparePlayers,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Routes.FORMATION) {
                        FormationLabScreen(
                            data = data,
                            onSelectFormation = viewModel::saveFormation,
                            onSaveSnapshot = viewModel::saveSnapshot,
                            onSwapPlayers = viewModel::swapPlayers,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Routes.MATCH_ANALYSIS) {
                        MatchAnalysisScreen(
                            data = data,
                            selectedMatchId = selectedMatchId,
                            isSignedIn = currentUser != null,
                            onSelectMatch = viewModel::setSelectedMatch,
                            onCorrectEvent = viewModel::correctEvent,
                            onAddMatchLog = viewModel::addMatchLog,
                            onSyncMatchCloud = viewModel::syncMatchToCloud,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Routes.TRAINING) {
                        TrainingLabScreen(
                            data = data,
                            isSignedIn = currentUser != null,
                            onToggleDrill = viewModel::toggleDrill,
                            onSyncDrillCloud = viewModel::syncTrainingToCloud,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Routes.MARKET) {
                        MarketRadarScreen(
                            data = data,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Routes.KNOWLEDGE) {
                        com.example.ui.screens.KnowledgeHubScreen(
                            probeResults = probeResults,
                            isProbing = isProbing,
                            knowledgeEntries = knowledgeEntries,
                            atlasHandoffs = atlasHandoffs,
                            knowledgeSyncState = knowledgeSyncState,
                            onRunProbes = viewModel::runConnectionProbes,
                            onSyncKnowledgeBackend = viewModel::syncKnowledgeWithBackend,
                            onAddKnowledgeEntry = viewModel::addKnowledgeEntry,
                            onUpdateHandoffStatus = viewModel::updateHandoffStatus,
                            onNotifyCopied = viewModel::showStatusMessage,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Routes.SETTINGS) {
                        SettingsPrivacyScreen(
                            data = data,
                            currentUserEmail = currentUser?.email,
                            cloudSyncState = cloudSyncState,
                            onSelectDataMode = viewModel::setDataMode,
                            onUpdateConsents = viewModel::updateConsentSettings,
                            onResetDemo = viewModel::resetLocalDemoData,
                            onAuthChanged = { uid ->
                                currentUser = currentFirebaseUserOrNull(context)
                                viewModel.bindCloudUser(uid)
                            },
                            onSyncSquadCloud = viewModel::syncCurrentSquadToCloud,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
