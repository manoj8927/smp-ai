package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.material.icons.rounded.Explore
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ai.AiChatEngine
import com.example.ai.AiMediaEngine
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlowOrNull
import com.example.auth.isFirebaseConfigured
import com.example.auth.safeCurrentUser
import com.example.auth.signOut
import com.example.data.firebase.FirestoreSyncRepository
import com.example.data.local.StudioDatabase
import com.example.data.prefs.AppSettingsDataStore
import com.example.data.prefs.StudioSettings
import com.example.data.repository.StudioRepository
import com.example.security.configureAppCheck
import com.example.ui.components.AnimatedSplashOverlay
import com.example.ui.components.AnimatedStudioBackground
import com.example.ui.components.BackgroundMood
import com.example.ui.components.GlassStudioCard
import com.example.ui.components.GradientNeonButton
import com.example.ui.components.ModelSelectorBottomSheet
import com.example.ui.components.SmpCrownLogo
import com.example.ui.components.SmpStudioBottomBar
import com.example.ui.components.backgroundMoodForRoute
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AiToolsScreen
import com.example.ui.screens.AuthGateScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.GatewayConfigScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HistoryTab
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.ImageStudioScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.ModelExplorerScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ProvidersScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VideoStudioScreen
import com.example.ui.screens.VoiceStudioScreen
import com.example.ui.theme.LocalStudioAccent
import com.example.ui.theme.SmpElectricBlue
import com.example.ui.theme.SmpGlowCyan
import com.example.ui.theme.SmpNeonPink
import com.example.ui.theme.SmpNeonPurple
import com.example.ui.theme.SmpAiStudioTheme
import com.example.viewmodel.ChatViewModel
import com.example.viewmodel.MainViewModel
import com.example.viewmodel.StudiosViewModel
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // REQUIRED: Configure Firebase App Check before Compose UI or ViewModels
        configureAppCheck(this, intent)

        setContent {
            SmpAiStudioRoot()
        }
    }
}

private data class DrawerNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val DRAWER_ITEMS = listOf(
    DrawerNavItem("home", "Home", Icons.Rounded.Home),
    DrawerNavItem("chat", "AI Chat", Icons.Rounded.ChatBubble),
    DrawerNavItem("image_studio", "Image Generator", Icons.Rounded.Image),
    DrawerNavItem("video_studio", "Video Generator", Icons.Rounded.Videocam),
    DrawerNavItem("voice_studio", "Voice Studio", Icons.Rounded.GraphicEq),
    DrawerNavItem("ai_tools", "AI Tools", Icons.Rounded.Build),
    DrawerNavItem("history", "Chat History", Icons.Rounded.History),
    DrawerNavItem("favorites", "Favorites", Icons.Rounded.Favorite),
    DrawerNavItem("memory", "AI Memory", Icons.Rounded.Psychology),
    DrawerNavItem("providers", "Providers & Gateways", Icons.Rounded.Key),
    DrawerNavItem("model_explorer", "Model Explorer", Icons.Rounded.Explore),
    DrawerNavItem("profile", "Profile", Icons.Rounded.Person),
    DrawerNavItem("settings", "Settings", Icons.Rounded.Settings),
    DrawerNavItem("help", "Help & Support", Icons.AutoMirrored.Rounded.HelpOutline),
    DrawerNavItem("about", "About App", Icons.Rounded.Info)
)

@Composable
fun SmpAiStudioRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsStore = remember { AppSettingsDataStore(context.applicationContext) }
    val settings by settingsStore.settingsFlow.collectAsStateWithLifecycle(initialValue = StudioSettings())
    // Firebase is optional: without google-services.json no FirebaseApp
    // exists and Firebase.auth throws IllegalStateException. In that
    // case observe a constant null user so Guest Mode still works
    // instead of crashing right after the splash screen.
    val firebaseConfigured = remember { isFirebaseConfigured(context.applicationContext) }
    val currentUser by remember(firebaseConfigured) {
        authStateFlowOrNull() ?: flowOf<FirebaseUser?>(null)
    }.collectAsStateWithLifecycle(initialValue = safeCurrentUser())

    var showSplash by remember { mutableStateOf(true) }
    var checkedStartupLock by remember { mutableStateOf(false) }
    var isAppLocked by remember { mutableStateOf(false) }
    var currentMood by remember { mutableStateOf(BackgroundMood.COSMIC_HOME) }

    LaunchedEffect(firebaseConfigured) {
        if (!firebaseConfigured) return@LaunchedEffect
        val cm = CredentialManager.create(context)
        attemptAutoSignIn(
            context = context,
            credentialManager = cm,
            onAuthSuccess = {},
            onUnauthenticated = {},
            scope = scope
        )
    }

    LaunchedEffect(settings.appLockEnabled) {
        if (!settings.appLockEnabled) {
            isAppLocked = false
        }
    }

    SmpAiStudioTheme(settings = settings) {
        AnimatedStudioBackground(
            mood = currentMood,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
        ) {
            val isAuthenticatedOrGuest = currentUser != null || settings.guestModeEnabled

            if (!isAuthenticatedOrGuest) {
                Box(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
                    AuthGateScreen(
                        onGoogleAuthSuccess = {
                            scope.launch { settingsStore.updateGuestMode(false) }
                        },
                        onContinueGuest = {
                            scope.launch { settingsStore.updateGuestMode(true) }
                        }
                    )
                }
            } else {
                val accountId = currentUser?.uid ?: StudioRepository.GUEST_ACCOUNT_ID
                val isGuest = currentUser == null
                key(accountId) {
                    StudioWorkspaceHost(
                        accountId = accountId,
                        currentUser = currentUser,
                        isGuest = isGuest,
                        settingsStore = settingsStore,
                        onRouteChanged = { route -> currentMood = backgroundMoodForRoute(route) }
                    )
                }
            }

            if (isAppLocked && settings.appLockEnabled && settings.appLockPin.isNotBlank()) {
                AppLockGateOverlay(
                    expectedPin = settings.appLockPin,
                    onUnlocked = { isAppLocked = false }
                )
            }

            AnimatedSplashOverlay(
                visible = showSplash,
                onSplashComplete = {
                    showSplash = false
                    if (!checkedStartupLock) {
                        checkedStartupLock = true
                        if (settings.appLockEnabled && settings.appLockPin.isNotBlank()) {
                            isAppLocked = true
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun AppLockGateOverlay(
    expectedPin: String,
    onUnlocked: () -> Unit
) {
    var pinInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF040612).copy(alpha = 0.96f))
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassStudioCard(
            highlightBorder = true,
            cornerRadius = 28.dp,
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SmpCrownLogo(size = 48.dp)
                Icon(Icons.Rounded.Lock, contentDescription = "Locked", tint = SmpGlowCyan, modifier = Modifier.size(28.dp))
                Text(
                    text = "SMP AI Studio Locked",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Enter your App Lock PIN to unlock your encrypted workspace.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pinInput = it },
                    label = { Text("PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("applock_pin_input")
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
                GradientNeonButton(
                    onClick = {
                        if (pinInput == expectedPin) {
                            onUnlocked()
                        } else {
                            errorMsg = "Incorrect PIN. Please try again."
                            pinInput = ""
                        }
                    },
                    colors = listOf(SmpElectricBlue, SmpNeonPurple, SmpNeonPink),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("applock_unlock_button")
                ) {
                    Text("Unlock", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun StudioWorkspaceHost(
    accountId: String,
    currentUser: FirebaseUser?,
    isGuest: Boolean,
    settingsStore: AppSettingsDataStore,
    onRouteChanged: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val aiChatEngine = remember { AiChatEngine() }
    val aiMediaEngine = remember { AiMediaEngine() }
    val repository = remember(accountId) {
        val db = StudioDatabase.getInstance(context.applicationContext)
        val firestore = FirestoreSyncRepository(context.applicationContext)
        StudioRepository(context.applicationContext, db, firestore)
    }

    val mainViewModel: MainViewModel = viewModel(
        key = "main_$accountId",
        factory = viewModelFactory {
            initializer {
                MainViewModel(accountId, repository, settingsStore, aiChatEngine)
            }
        }
    )

    val chatViewModel: ChatViewModel = viewModel(
        key = "chat_$accountId",
        factory = viewModelFactory {
            initializer {
                ChatViewModel(accountId, repository, aiChatEngine)
            }
        }
    )

    val studiosViewModel: StudiosViewModel = viewModel(
        key = "studios_$accountId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                StudiosViewModel(accountId, repository, AppSettingsDataStore(app), aiChatEngine, aiMediaEngine)
            }
        }
    )

    LaunchedEffect(currentUser?.uid) {
        if (currentUser != null) {
            repository.syncCloudProfile(
                displayName = currentUser.displayName ?: "Studio User",
                email = currentUser.email,
                photoUrl = currentUser.photoUrl?.toString()
            )
        }
    }

    val settings by mainViewModel.settings.collectAsStateWithLifecycle()
    val providers by mainViewModel.providers.collectAsStateWithLifecycle()
    val conversations by chatViewModel.conversations.collectAsStateWithLifecycle()
    val imageHistory by studiosViewModel.imageHistory.collectAsStateWithLifecycle()
    val memories by studiosViewModel.memories.collectAsStateWithLifecycle()
    val (activeProvider, activeModel) = remember(providers, settings) {
        mainViewModel.activeProviderAndModel(providers, settings)
    }

    var showModelSelector by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: "home"
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    LaunchedEffect(currentRoute) {
        onRouteChanged(currentRoute)
    }

    val navigateTo: (String) -> Unit = { route ->
        scope.launch { drawerState.close() }
        if (route == "help") {
            showHelpDialog = true
        } else if (currentRoute != route) {
            navController.navigate(route) {
                popUpTo("home") { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val userLabel = currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "Creator"
    val userPhotoUrl = currentUser?.photoUrl?.toString()
    val accountLabel = if (isGuest) "Guest Mode" else (currentUser?.email ?: userLabel)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        val drawerContent: @Composable () -> Unit = {
            StudioDrawerContent(
                currentRoute = currentRoute,
                accountLabel = accountLabel,
                onSelectRoute = navigateTo,
                onLogOutClick = {
                    scope.launch { drawerState.close() }
                    if (currentUser != null) {
                        signOut(credentialManager, scope) { mainViewModel.updateGuestMode(false) }
                    } else {
                        mainViewModel.updateGuestMode(false)
                    }
                }
            )
        }

        val workspaceBody: @Composable (Modifier) -> Unit = { contentModifier ->
            val doAnim = settings.animationsEnabled && !settings.reduceMotion
            val animMillis = if (doAnim) (260 / settings.animationIntensity.speedMultiplier).toInt().coerceIn(140, 420) else 0
            NavHost(
                navController = navController,
                startDestination = "home",
                enterTransition = {
                    if (doAnim) {
                        fadeIn(tween(animMillis, easing = FastOutSlowInEasing)) +
                            slideInHorizontally(tween(animMillis, easing = FastOutSlowInEasing)) { it / 10 } +
                            scaleIn(initialScale = 0.97f, animationSpec = tween(animMillis))
                    } else fadeIn(tween(0))
                },
                exitTransition = {
                    if (doAnim) {
                        fadeOut(tween(animMillis / 2)) +
                            slideOutHorizontally(tween(animMillis)) { -it / 14 }
                    } else fadeOut(tween(0))
                },
                popEnterTransition = {
                    if (doAnim) {
                        fadeIn(tween(animMillis, easing = FastOutSlowInEasing)) +
                            slideInHorizontally(tween(animMillis, easing = FastOutSlowInEasing)) { -it / 10 }
                    } else fadeIn(tween(0))
                },
                popExitTransition = {
                    if (doAnim) {
                        fadeOut(tween(animMillis / 2)) +
                            slideOutHorizontally(tween(animMillis)) { it / 10 } +
                            scaleOut(targetScale = 0.97f, animationSpec = tween(animMillis))
                    } else fadeOut(tween(0))
                },
                modifier = contentModifier
            ) {
                composable("home") {
                    HomeDashboardScreen(
                        userDisplayName = userLabel,
                        userPhotoUrl = userPhotoUrl,
                        isGuest = isGuest,
                        activeProvider = activeProvider,
                        activeModel = activeModel,
                        recentConversations = conversations,
                        recentImages = imageHistory,
                        memories = memories,
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        onOpenModelSelector = { showModelSelector = true },
                        onNewChat = {
                            chatViewModel.startNewChat()
                            navigateTo("chat")
                        },
                        onOpenConversation = { convId ->
                            chatViewModel.selectConversation(convId)
                            navigateTo("chat")
                        },
                        onNavigateRoute = navigateTo
                    )
                }
                composable("chat") {
                    ChatScreen(
                        viewModel = chatViewModel,
                        activeProvider = activeProvider,
                        activeModel = activeModel,
                        userPhotoUrl = userPhotoUrl,
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        onOpenModelSelector = { showModelSelector = true },
                        onToggleStreaming = { mainViewModel.updateStreamingEnabled(it) },
                        onNavigateRoute = navigateTo
                    )
                }
                composable("image_studio") {
                    ImageStudioScreen(
                        viewModel = studiosViewModel,
                        providers = providers,
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        onOpenProviders = { navigateTo("providers") }
                    )
                }
                composable("video_studio") {
                    VideoStudioScreen(
                        viewModel = studiosViewModel,
                        providers = providers,
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        onOpenProviders = { navigateTo("providers") },
                        onOpenHistory = { navigateTo("history") }
                    )
                }
                composable("voice_studio") {
                    VoiceStudioScreen(
                        viewModel = studiosViewModel,
                        activeProvider = activeProvider,
                        activeModel = activeModel,
                        onOpenDrawer = { scope.launch { drawerState.open() } }
                    )
                }
                composable("ai_tools") {
                    AiToolsScreen(
                        viewModel = studiosViewModel,
                        activeProvider = activeProvider,
                        activeModel = activeModel,
                        onOpenDrawer = { scope.launch { drawerState.open() } }
                    )
                }
                composable("history") {
                    HistoryScreen(
                        chatViewModel = chatViewModel,
                        studiosViewModel = studiosViewModel,
                        initialTab = HistoryTab.ALL,
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        onOpenConversation = { convId ->
                            chatViewModel.selectConversation(convId)
                            navigateTo("chat")
                        },
                        onNavigateRoute = navigateTo
                    )
                }
                composable("favorites") {
                    HistoryScreen(
                        chatViewModel = chatViewModel,
                        studiosViewModel = studiosViewModel,
                        initialTab = HistoryTab.FAVORITES,
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        onOpenConversation = { convId ->
                            chatViewModel.selectConversation(convId)
                            navigateTo("chat")
                        },
                        onNavigateRoute = navigateTo
                    )
                }
                composable("providers") {
                    ProvidersScreen(
                        mainViewModel = mainViewModel,
                        activeProviderId = activeProvider?.id.orEmpty(),
                        activeModelId = activeModel?.id.orEmpty(),
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        onAddGateway = { navController.navigate("add_gateway") },
                        onConfigureProvider = { pid -> navController.navigate("edit_gateway/$pid") },
                        onOpenModelExplorer = { pid ->
                            if (pid.isNullOrBlank()) navController.navigate("model_explorer")
                            else navController.navigate("model_explorer?providerId=$pid")
                        }
                    )
                }
                composable("add_gateway") {
                    GatewayConfigScreen(
                        mainViewModel = mainViewModel,
                        existingProviderId = null,
                        onBack = { if (!navController.popBackStack()) navigateTo("providers") },
                        onOpenModelExplorer = { pid ->
                            navController.navigate("model_explorer?providerId=$pid")
                        }
                    )
                }
                composable(
                    route = "edit_gateway/{providerId}",
                    arguments = listOf(navArgument("providerId") { type = NavType.StringType })
                ) { backStackEntry ->
                    val pid = backStackEntry.arguments?.getString("providerId")
                    GatewayConfigScreen(
                        mainViewModel = mainViewModel,
                        existingProviderId = pid,
                        onBack = { if (!navController.popBackStack()) navigateTo("providers") },
                        onOpenModelExplorer = { targetId ->
                            navController.navigate("model_explorer?providerId=$targetId")
                        }
                    )
                }
                composable(
                    route = "model_explorer?providerId={providerId}",
                    arguments = listOf(
                        navArgument("providerId") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        }
                    )
                ) { backStackEntry ->
                    val initialPid = backStackEntry.arguments?.getString("providerId")
                    ModelExplorerScreen(
                        mainViewModel = mainViewModel,
                        activeProviderId = activeProvider?.id.orEmpty(),
                        activeModelId = activeModel?.id.orEmpty(),
                        initialProviderId = initialPid,
                        onBack = { if (!navController.popBackStack()) navigateTo("providers") },
                        onAddGateway = { navController.navigate("add_gateway") },
                        onModelSelected = {
                            if (!navController.popBackStack()) navigateTo("chat")
                        }
                    )
                }
                composable("memory") {
                    MemoryScreen(
                        viewModel = studiosViewModel,
                        accountLabel = accountLabel,
                        onOpenDrawer = { scope.launch { drawerState.open() } }
                    )
                }
                composable("profile") {
                    ProfileScreen(
                        mainViewModel = mainViewModel,
                        currentUser = currentUser,
                        isGuest = isGuest,
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        onNavigateRoute = navigateTo,
                        onExitGuestToAuth = { mainViewModel.updateGuestMode(false) }
                    )
                }
                composable("settings") {
                    SettingsScreen(
                        mainViewModel = mainViewModel,
                        currentUser = currentUser,
                        isGuest = isGuest,
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        onNavigateRoute = navigateTo,
                        onExitGuestToAuth = { mainViewModel.updateGuestMode(false) }
                    )
                }
                composable("about") {
                    AboutScreen(
                        onBack = {
                            if (!navController.popBackStack()) navigateTo("home")
                        }
                    )
                }
            }
        }

        if (isExpanded) {
            PermanentNavigationDrawer(
                drawerContent = {
                    PermanentDrawerSheet(
                        drawerContainerColor = MaterialTheme.colorScheme.surface,
                        drawerContentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.width(276.dp)
                    ) {
                        drawerContent()
                    }
                }
            ) {
                workspaceBody(Modifier.fillMaxSize().navigationBarsPadding())
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = MaterialTheme.colorScheme.surface,
                        drawerContentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.width(292.dp)
                    ) {
                        drawerContent()
                    }
                }
            ) {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        SmpStudioBottomBar(
                            currentRoute = currentRoute,
                            onSelectRoute = navigateTo,
                            onCenterAiAssistantClick = {
                                if (currentRoute != "chat") {
                                    navigateTo("chat")
                                } else {
                                    chatViewModel.startNewChat()
                                }
                            }
                        )
                    }
                ) { innerPadding ->
                    workspaceBody(
                        Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    )
                }
            }
        }
    }

    if (showModelSelector) {
        ModelSelectorBottomSheet(
            providers = providers,
            activeProviderId = activeProvider?.id.orEmpty(),
            activeModelId = activeModel?.id.orEmpty(),
            streamingEnabled = settings.streamingEnabled,
            onToggleStreaming = { mainViewModel.updateStreamingEnabled(it) },
            filterChatOnly = true,
            onSelect = { provider, model ->
                mainViewModel.selectProviderAndModel(provider.id, model.id)
            },
            onManageProviders = { navigateTo("providers") },
            onOpenModelExplorer = { navigateTo("model_explorer") },
            onAddGateway = { navController.navigate("add_gateway") },
            onDismiss = { showModelSelector = false }
        )
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            title = { Text("Help & Support") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("• Google Gemini runs out-of-the-box via Firebase AI Logic.")
                    Text("• Configure OpenAI, Groq, OpenRouter or Custom endpoints under AI Providers.")
                    Text("• All features (Chat, Image, Video, Voice, Tools, Memory) are 100% free with zero ads.")
                }
            },
            confirmButton = {
                TextButton(onClick = { showHelpDialog = false }) { Text("Got it") }
            },
            dismissButton = {
                TextButton(onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "SMP AI Studio Support")
                    }
                    context.startActivity(Intent.createChooser(intent, "Contact Support"))
                    showHelpDialog = false
                }) { Text("Contact") }
            }
        )
    }
}

@Composable
private fun StudioDrawerContent(
    currentRoute: String,
    accountLabel: String,
    onSelectRoute: (String) -> Unit,
    onLogOutClick: () -> Unit
) {
    val accent = LocalStudioAccent.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SmpCrownLogo(size = 38.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("SMP AI Studio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    accountLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent.gradientStart
                )
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

        DRAWER_ITEMS.forEach { item ->
            NavigationDrawerItem(
                label = { Text(item.label) },
                icon = { Icon(item.icon, contentDescription = null) },
                selected = currentRoute == item.route,
                onClick = { onSelectRoute(item.route) },
                colors = NavigationDrawerItemDefaults.colors(
                    selectedContainerColor = accent.gradientStart.copy(alpha = 0.16f),
                    selectedIconColor = accent.gradientStart,
                    selectedTextColor = accent.gradientStart,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp)
            )
        }

        Spacer(Modifier.height(10.dp))
        GradientNeonButton(
            onClick = onLogOutClick,
            colors = listOf(SmpNeonPurple, SmpNeonPink),
            height = 46.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("drawer_logout_button")
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Log Out / Switch", color = Color.White, fontWeight = FontWeight.Bold)
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            Text(
                text = "Version 1.0 • Think • Create • Innovate",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "𝗦𝗮𝗻𝗷𝗼𝘆 𝗧𝗲𝗰𝗵 ⚡",
                style = MaterialTheme.typography.labelLarge,
                color = accent.gradientStart
            )
        }
    }
}
