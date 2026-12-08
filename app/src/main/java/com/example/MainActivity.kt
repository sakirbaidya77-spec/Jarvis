package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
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
import com.example.core.configureAppCheck
import com.example.ui.components.CommandConfirmationDialog
import com.example.ui.components.JarvisStatusSafetyBar
import com.example.ui.screens.ApiSettingsScreen
import com.example.ui.screens.FileManagerScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.LiveVoiceScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.PermissionManagerScreen
import com.example.ui.screens.PhoneAutomationScreen
import com.example.ui.screens.PhotoStudioScreen
import com.example.ui.screens.TextChatScreen
import com.example.ui.screens.VideoCreatorScreen
import com.example.ui.screens.WhatsAppAssistantScreen
import com.example.ui.screens.YouTubeStudioScreen
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.ImperialGold
import com.example.ui.theme.JarvisTheme
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextMuted
import com.example.viewmodel.JarvisViewModel

private data class TopNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val TopNavItems = listOf(
    TopNavItem("home", "Hub", Icons.Filled.Dashboard),
    TopNavItem("voice", "Voice", Icons.Filled.Mic),
    TopNavItem("chat", "Chat", Icons.AutoMirrored.Filled.Chat),
    TopNavItem("automation", "Control", Icons.Filled.TouchApp),
    TopNavItem("photo", "Studio", Icons.Filled.Brush)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            JarvisTheme {
                JarvisRootApp()
            }
        }
    }
}

@Composable
fun JarvisRootApp(
    viewModel: JarvisViewModel = viewModel()
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "home"

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val usageMetrics by viewModel.usageMetrics.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val automationState by viewModel.automationState.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val pendingCommand by viewModel.pendingCommand.collectAsStateWithLifecycle()
    val whatsAppDraft by viewModel.whatsAppDraft.collectAsStateWithLifecycle()
    val whatsAppBusy by viewModel.whatsAppBusy.collectAsStateWithLifecycle()
    val photoState by viewModel.photoState.collectAsStateWithLifecycle()
    val videoState by viewModel.videoState.collectAsStateWithLifecycle()
    val youtubeState by viewModel.youtubeState.collectAsStateWithLifecycle()
    val workspaceFiles by viewModel.workspaceFiles.collectAsStateWithLifecycle()
    val termuxHealth by viewModel.termuxHealthMessage.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val navigateTo: (String) -> Unit = { route ->
        if (currentRoute != route) {
            navController.navigate(route) {
                launchSingleTop = true
                restoreState = true
                if (TopNavItems.any { it.route == route }) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                }
            }
        }
    }

    pendingCommand?.let { cmd ->
        CommandConfirmationDialog(
            command = cmd,
            onConfirm = { viewModel.confirmPendingCommand(navigateTo) },
            onDismiss = { viewModel.dismissPendingCommand() }
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBlack,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = ObsidianSurface
                    ) {
                        TopNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag("nav_${item.route}"),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ChampagneGold,
                                    selectedTextColor = ChampagneGold,
                                    indicatorColor = GoldContainer,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                )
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
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = ObsidianSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        TopNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag("rail_${item.route}"),
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ChampagneGold,
                                    selectedTextColor = ChampagneGold,
                                    indicatorColor = GoldContainer,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                )
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    JarvisStatusSafetyBar(
                        voiceState = voiceState,
                        automationState = automationState,
                        onStopAutomation = { viewModel.emergencyStopAutomation() },
                        onResumeAutomation = { viewModel.resumeAutomation() },
                        onStopVoice = { viewModel.stopVoiceOrInterrupt() }
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(max = 860.dp)
                            .fillMaxSize()
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = "home"
                        ) {
                            composable("home") {
                                HomeDashboardScreen(
                                    preferences = preferences,
                                    voiceState = voiceState,
                                    automationState = automationState,
                                    projects = projects,
                                    usageMetrics = usageMetrics,
                                    onNavigate = navigateTo,
                                    onQuickPrompt = { prompt -> viewModel.sendChatMessage(prompt, null) },
                                    onStartVoice = { viewModel.startVoiceListening() }
                                )
                            }
                            composable("voice") {
                                LiveVoiceScreen(
                                    preferences = preferences,
                                    voiceState = voiceState,
                                    aiState = aiState,
                                    onSelectLanguage = { viewModel.setVoiceLanguage(it) },
                                    onStartListening = { viewModel.startVoiceListening() },
                                    onStopOrInterrupt = { viewModel.stopVoiceOrInterrupt() },
                                    onInstallTtsPack = {
                                        context.startActivity(viewModel.voiceController.openInstallTtsDataIntent())
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable("chat") {
                                TextChatScreen(
                                    messages = messages,
                                    aiState = aiState,
                                    preferences = preferences,
                                    onSelectLanguage = { viewModel.setVoiceLanguage(it) },
                                    onSendMessage = { txt, uri -> viewModel.sendChatMessage(txt, uri) },
                                    onClearChat = { viewModel.clearAllChatHistory() },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable("automation") {
                                PhoneAutomationScreen(
                                    automationState = automationState,
                                    automationManager = viewModel.automationManager,
                                    termuxHealthMessage = termuxHealth,
                                    onOpenSettingsSection = { viewModel.automationManager.openAndroidSettings(it) },
                                    onLaunchApp = { pkg ->
                                        viewModel.automationManager.launchApp(pkg)
                                    },
                                    onReadScreen = { viewModel.readVisibleScreen() },
                                    onTapText = { viewModel.tapTextOnScreen(it) },
                                    onTypeText = { viewModel.typeInFocusedInput(it) },
                                    onStopAutomation = { viewModel.emergencyStopAutomation() },
                                    onResumeAutomation = { viewModel.resumeAutomation() },
                                    onTestTermux = { viewModel.testTermuxConnection() },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable("whatsapp") {
                                WhatsAppAssistantScreen(
                                    automationState = automationState,
                                    draftText = whatsAppDraft,
                                    isDrafting = whatsAppBusy,
                                    onUpdateDraft = { viewModel.updateWhatsAppDraft(it) },
                                    onDraftWithAi = { ctx, goal -> viewModel.draftWhatsAppReplyWithAi(ctx, goal) },
                                    onSendAuthorized = { phone -> viewModel.sendAuthorizedWhatsAppDraft(phone) },
                                    onShareMedia = { uri, mime -> viewModel.shareMediaToWhatsApp(uri, mime) },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable("photo") {
                                PhotoStudioScreen(
                                    state = photoState,
                                    onPickPhoto = { viewModel.loadPhotoFromUri(it) },
                                    onUpdateAdjustments = { viewModel.updatePhotoAdjustments(it) },
                                    onApplyAiEdit = { viewModel.applyAiPhotoEdit(it) },
                                    onSaveToGallery = { viewModel.saveCurrentPhotoToGallery() },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable("video") {
                                VideoCreatorScreen(
                                    state = videoState,
                                    onGeneratePlan = { topic, shorts -> viewModel.generateVideoPlan(topic, shorts) },
                                    onAttachScenePhoto = { sceneNum, uri -> viewModel.attachScenePhoto(sceneNum, uri) },
                                    onRenderMp4 = { viewModel.renderLocalVideoAndAssets() },
                                    onSendToYouTube = { navigateTo("youtube") },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable("youtube") {
                                YouTubeStudioScreen(
                                    state = youtubeState,
                                    hasOAuthToken = preferences.youtubeAccessToken.isNotBlank(),
                                    channelName = preferences.youtubeChannelName,
                                    onGenerateMetadata = { viewModel.generateYouTubeMetadata(it) },
                                    onUploadResumable = { privacy, schedule -> viewModel.uploadVideoToYouTubeApi(privacy, schedule) },
                                    onOpenInYouTubeApp = { viewModel.openSelectedVideoInYouTubeApp() },
                                    onGoToSettings = { navigateTo("settings") },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable("files") {
                                FileManagerScreen(
                                    files = workspaceFiles,
                                    onRefresh = { viewModel.refreshWorkspaceFiles() },
                                    onDeleteFile = { viewModel.deleteWorkspaceFile(it) },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable("memory") {
                                MemoryScreen(
                                    memories = memories,
                                    projects = projects,
                                    onAddMemory = { cat, title, content -> viewModel.addManualMemory(cat, title, content) },
                                    onDeleteMemory = { viewModel.deleteMemory(it) },
                                    onDeleteProject = { viewModel.deleteProject(it) },
                                    onClearChatHistory = { viewModel.clearAllChatHistory() },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable("settings") {
                                ApiSettingsScreen(
                                    preferences = preferences,
                                    usageMetrics = usageMetrics,
                                    termuxHealthMessage = termuxHealth,
                                    onSelectLanguage = { viewModel.setVoiceLanguage(it) },
                                    onSetTtsRate = { viewModel.setTtsSpeechRate(it) },
                                    onSetOfflineFirst = { viewModel.setOfflineFirstMode(it) },
                                    onSetRequireConfirm = { viewModel.setRequireConfirmation(it) },
                                    onSaveTermuxUrl = { viewModel.setTermuxServerUrl(it) },
                                    onTestTermux = { viewModel.testTermuxConnection() },
                                    onSaveYouTubeToken = { tok, ch -> viewModel.saveYouTubeOAuthSession(tok, ch) },
                                    onClearYouTubeToken = { viewModel.clearYouTubeSession() },
                                    onClearUsageStats = { viewModel.clearUsageStats() },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable("permissions") {
                                PermissionManagerScreen(
                                    automationState = automationState,
                                    onOpenSettingsSection = { viewModel.automationManager.openAndroidSettings(it) },
                                    onInstallTtsPack = {
                                        context.startActivity(viewModel.voiceController.openInstallTtsDataIntent())
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
