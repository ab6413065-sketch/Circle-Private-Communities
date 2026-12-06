package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.AppUpdateManager
import com.example.core.AppUpdateState
import com.example.core.CircleNotificationManager
import com.example.core.FirebaseInitHelper
import com.example.core.PresenceManager
import com.example.core.ThemePreferenceState
import com.example.core.ThemePreferences
import com.example.core.configureAppCheck
import com.example.data.model.UiState
import com.example.ui.admin.SuperAdminScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.performSecureSignOut
import com.example.ui.communities.CommunityDetailScreen
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.CircleAmbientBackground
import com.example.ui.components.CircleGlassBottomBar
import com.example.ui.components.CircleV2BottomDestinations
import com.example.ui.create.CreateScreen
import com.example.ui.home.HomeScreen
import com.example.ui.messages.MessagesScreen
import com.example.ui.messages.PrivateChatDetailScreen
import com.example.ui.profile.ProfileScreen
import com.example.ui.theme.CircleTheme
import com.example.ui.theme.CircleThemeAccent
import com.example.ui.video.VideoFeedScreen
import com.example.ui.viewmodel.CircleViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

const val APP_VERSION = BuildConfig.VERSION_NAME

private data class NotificationLaunchTarget(
    val type: String,
    val targetId: String?,
    val secondaryTargetId: String?,
    val notificationId: String?
)

const val ROUTE_HOME = "home"
const val ROUTE_VIDEOS = "videos"
const val ROUTE_CREATE = "create"
const val ROUTE_CREATE_WITH_MODE = "create?mode={mode}"
const val ROUTE_MESSAGES = "messages"
const val ROUTE_PROFILE = "profile"
const val ROUTE_COMMUNITY_DETAIL = "community/{communityId}"
const val ROUTE_PRIVATE_CHAT = "private_chat/{chatId}"
const val ROUTE_SUPER_ADMIN = "super_admin"

class MainActivity : ComponentActivity() {

    private var deepLinkInviteCode by mutableStateOf<String?>(null)
    private var pendingNotificationTarget by mutableStateOf<NotificationLaunchTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // CRITICAL: Ensure FirebaseApp and App Check are initialized before setContent or any Firebase SDK calls.
        FirebaseInitHelper.ensureInitialized(applicationContext)
        configureAppCheck(this, intent)
        CircleNotificationManager.createNotificationChannels(this)
        deepLinkInviteCode = extractInviteCode(intent)
        pendingNotificationTarget = extractNotificationTarget(intent)

        setContent {
            val themePreferences = remember { ThemePreferences(applicationContext) }
            val themeState by themePreferences.themeFlow.collectAsStateWithLifecycle(
                initialValue = ThemePreferenceState()
            )
            val appScope = rememberCoroutineScope()

            CircleTheme(
                darkTheme = themeState.darkMode,
                accent = themeState.accent,
                reducedMotion = themeState.reducedMotion
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    CircleRoot(
                        pendingInviteCode = deepLinkInviteCode,
                        onConsumeInviteCode = { deepLinkInviteCode = null },
                        pendingNotificationTarget = pendingNotificationTarget,
                        onConsumeNotificationTarget = { pendingNotificationTarget = null },
                        themeState = themeState,
                        onToggleDarkMode = { enabled ->
                            appScope.launch { themePreferences.setDarkMode(enabled) }
                        },
                        onSelectAccent = { accent ->
                            appScope.launch { themePreferences.setAccent(accent) }
                        },
                        onToggleReducedMotion = { enabled ->
                            appScope.launch { themePreferences.setReducedMotion(enabled) }
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractInviteCode(intent)?.let { code ->
            deepLinkInviteCode = code
        }
        extractNotificationTarget(intent)?.let { target ->
            pendingNotificationTarget = target
        }
    }

    private fun extractInviteCode(intent: Intent?): String? {
        val uri = intent?.data ?: return null
        val path = uri.path ?: return null
        if (path.startsWith("/invite/")) {
            val code = path.removePrefix("/invite/").trim('/').trim()
            if (code.isNotBlank()) return code
        }
        return null
    }

    private fun extractNotificationTarget(intent: Intent?): NotificationLaunchTarget? {
        val type = intent?.getStringExtra(CircleNotificationManager.EXTRA_NOTIF_TYPE)
            ?.takeIf { it.isNotBlank() } ?: return null
        val targetId = intent.getStringExtra(CircleNotificationManager.EXTRA_NOTIF_TARGET_ID)
            ?.takeIf { it.isNotBlank() }
        val secondaryTargetId = intent.getStringExtra(CircleNotificationManager.EXTRA_NOTIF_SECONDARY_ID)
            ?.takeIf { it.isNotBlank() }
        val notifId = intent.getStringExtra(CircleNotificationManager.EXTRA_NOTIF_ID)
            ?.takeIf { it.isNotBlank() }
        return NotificationLaunchTarget(
            type = type,
            targetId = targetId,
            secondaryTargetId = secondaryTargetId,
            notificationId = notifId
        )
    }
}

@Composable
private fun CircleRoot(
    pendingInviteCode: String?,
    onConsumeInviteCode: () -> Unit,
    pendingNotificationTarget: NotificationLaunchTarget?,
    onConsumeNotificationTarget: () -> Unit,
    themeState: ThemePreferenceState,
    onToggleDarkMode: (Boolean) -> Unit,
    onSelectAccent: (CircleThemeAccent) -> Unit,
    onToggleReducedMotion: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var firebaseReady by remember(context) {
        mutableStateOf(FirebaseInitHelper.ensureInitialized(context))
    }

    if (!firebaseReady) {
        val initError = remember(context) {
            FirebaseInitHelper.getInitializationDiagnostic(context)
        }
        CircleAmbientBackground {
            AuthScreen(
                pendingInviteCode = pendingInviteCode,
                initialErrorMessage = initError,
                onAuthSuccess = {
                    if (FirebaseInitHelper.ensureInitialized(context)) {
                        firebaseReady = true
                    }
                }
            )
        }
        return
    }

    var currentUser by remember {
        mutableStateOf(runCatching { Firebase.auth.currentUser }.getOrNull())
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        runCatching { Firebase.auth.addAuthStateListener(listener) }
        onDispose { runCatching { Firebase.auth.removeAuthStateListener(listener) } }
    }

    val user = currentUser
    if (user == null) {
        CircleAmbientBackground {
            AuthScreen(
                pendingInviteCode = pendingInviteCode,
                onAuthSuccess = { currentUser = runCatching { Firebase.auth.currentUser }.getOrNull() }
            )
        }
    } else {
        key(user.uid) {
            CircleAuthenticatedApp(
                currentUserId = user.uid,
                pendingInviteCode = pendingInviteCode,
                onConsumeInviteCode = onConsumeInviteCode,
                pendingNotificationTarget = pendingNotificationTarget,
                onConsumeNotificationTarget = onConsumeNotificationTarget,
                themeState = themeState,
                onToggleDarkMode = onToggleDarkMode,
                onSelectAccent = onSelectAccent,
                onToggleReducedMotion = onToggleReducedMotion
            )
        }
    }
}

@Composable
private fun CircleAuthenticatedApp(
    currentUserId: String,
    pendingInviteCode: String?,
    onConsumeInviteCode: () -> Unit,
    pendingNotificationTarget: NotificationLaunchTarget?,
    onConsumeNotificationTarget: () -> Unit,
    themeState: ThemePreferenceState,
    onToggleDarkMode: (Boolean) -> Unit,
    onSelectAccent: (CircleThemeAccent) -> Unit,
    onToggleReducedMotion: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val viewModel: CircleViewModel = viewModel(
        key = currentUserId,
        factory = CircleViewModel.provideFactory(currentUserId)
    )
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val isSuperAdmin by viewModel.isSuperAdmin.collectAsStateWithLifecycle()
    val adminAccessLevel by viewModel.adminAccessLevel.collectAsStateWithLifecycle()
    val unreadMessagesCount by viewModel.unreadMessagesCount.collectAsStateWithLifecycle()
    val pendingFriendRequestsCount by viewModel.pendingFriendRequestsCount.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val globalAnnouncementsState by viewModel.globalAnnouncementsState.collectAsStateWithLifecycle()
    val appUpdateState by viewModel.appUpdateState.collectAsStateWithLifecycle()
    val updatePromptDismissed by viewModel.updatePromptDismissed.collectAsStateWithLifecycle()
    val updateDownloadState by viewModel.updateDownloadState.collectAsStateWithLifecycle()

    val currentProfile = (profileState as? UiState.Success)?.data
    var hasInitializedNotificationsBaseline by remember(currentUserId) { mutableStateOf(false) }
    var hasInitializedAnnouncementsBaseline by remember(currentUserId) { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.syncPushNotifications(context)
    }

    // Request POST_NOTIFICATIONS cleanly on Android 13+ once authenticated & sync FCM token
    LaunchedEffect(currentUserId) {
        CircleNotificationManager.createNotificationChannels(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !CircleNotificationManager.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.syncPushNotifications(context)
        }
    }

    // Keep real-time PresenceManager privacy flags synchronized with UserProfile
    LaunchedEffect(currentProfile?.showOnlineStatus, currentProfile?.showLastSeen) {
        currentProfile?.let { p ->
            PresenceManager.updatePrivacyPrefs(
                showOnlineStatus = p.showOnlineStatus,
                showLastSeen = p.showLastSeen
            )
        }
    }

    // Real-time Firestore notification bridge -> Android system push notifications
    LaunchedEffect(notificationsState, currentProfile) {
        val list = (notificationsState as? UiState.Success)?.data ?: return@LaunchedEffect
        if (!hasInitializedNotificationsBaseline) {
            CircleNotificationManager.markAlreadySeen(list.map { "notif_${it.id}" })
            hasInitializedNotificationsBaseline = true
        } else {
            list.filter { !it.read && it.senderId != currentUserId }.forEach { notif ->
                CircleNotificationManager.notifyFirestoreItemIfNew(context, notif, currentProfile)
            }
        }
    }

    LaunchedEffect(globalAnnouncementsState, currentProfile) {
        val list = (globalAnnouncementsState as? UiState.Success)?.data ?: return@LaunchedEffect
        if (!hasInitializedAnnouncementsBaseline) {
            CircleNotificationManager.markAlreadySeen(list.map { "ann_${it.id}" })
            hasInitializedAnnouncementsBaseline = true
        } else {
            list.filter { it.active }.forEach { ann ->
                CircleNotificationManager.notifyAnnouncementIfNew(context, ann, currentProfile)
            }
        }
    }

    LaunchedEffect(snackbarMessage) {
        if (!snackbarMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(snackbarMessage!!)
            viewModel.clearSnackbar()
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME
    val isTopLevelRoute = currentRoute == ROUTE_HOME ||
        currentRoute == ROUTE_VIDEOS ||
        currentRoute.startsWith(ROUTE_CREATE) ||
        currentRoute == ROUTE_MESSAGES ||
        currentRoute == ROUTE_PROFILE

    fun navigateTopLevel(route: String) {
        runCatching {
            val startId = navController.graph.findStartDestination().id
            navController.navigate(route) {
                popUpTo(startId) { saveState = true }
                launchSingleTop = true
                restoreState = !route.startsWith(ROUTE_CREATE)
            }
        }
    }

    LaunchedEffect(pendingInviteCode, backStackEntry != null) {
        if (!pendingInviteCode.isNullOrBlank() && backStackEntry != null) {
            navigateTopLevel(ROUTE_MESSAGES)
        }
    }

    // Deep-link route when the user taps an Android push notification
    LaunchedEffect(pendingNotificationTarget, backStackEntry != null) {
        val target = pendingNotificationTarget ?: return@LaunchedEffect
        if (backStackEntry == null) return@LaunchedEffect
        target.notificationId?.let { viewModel.markNotificationRead(it) }
        when (target.type.uppercase()) {
            "MESSAGE" -> {
                if (!target.targetId.isNullOrBlank()) {
                    navController.navigate("private_chat/${target.targetId}")
                } else {
                    navigateTopLevel(ROUTE_MESSAGES)
                }
            }
            "INVITE", "COMMUNITY_MESSAGE" -> {
                val commId = target.secondaryTargetId ?: target.targetId
                if (!commId.isNullOrBlank()) {
                    navController.navigate("community/$commId")
                } else {
                    navigateTopLevel(ROUTE_MESSAGES)
                }
            }
            "COMMENT", "REPLY", "LIKE" -> {
                if (!target.secondaryTargetId.isNullOrBlank()) {
                    navController.navigate("community/${target.secondaryTargetId}")
                } else {
                    target.targetId?.let { viewModel.setDeepLinkPostId(it) }
                    navigateTopLevel(ROUTE_HOME)
                }
            }
            "FRIEND_REQUEST", "FRIEND_ACCEPTED", "FOLLOW", "FOLLOW_REQUEST", "FOLLOW_ACCEPTED" -> navigateTopLevel(ROUTE_PROFILE)
            "STORY_REPLY" -> {
                if (!target.targetId.isNullOrBlank() && target.targetId.contains("_")) {
                    navController.navigate("private_chat/${target.targetId}")
                } else {
                    viewModel.setDeepLinkStoryAuthor(target.secondaryTargetId ?: currentUserId)
                    navigateTopLevel(ROUTE_HOME)
                }
            }
            "STORY_REACTION" -> {
                viewModel.setDeepLinkStoryAuthor(target.secondaryTargetId ?: currentUserId)
                navigateTopLevel(ROUTE_HOME)
            }
            else -> navigateTopLevel(ROUTE_HOME)
        }
        onConsumeNotificationTarget()
    }

    // In-App Update Prompt (direct in-app APK download + FileProvider PackageInstaller + browser fallback)
    val availableUpdate = (appUpdateState as? AppUpdateState.UpdateAvailable)?.info
    if (availableUpdate != null && (!updatePromptDismissed || availableUpdate.isMandatory)) {
        AppUpdateDialog(
            info = availableUpdate,
            downloadState = updateDownloadState,
            onUpdateNow = {
                viewModel.startInAppApkUpdate(context, availableUpdate)
            },
            onInstallDownloaded = {
                viewModel.installDownloadedUpdate(context)
            },
            onCancelDownload = {
                viewModel.cancelUpdateDownload()
            },
            onOpenInBrowser = {
                AppUpdateManager.openUpdateLink(context, availableUpdate.downloadUrl)
                    .onFailure { err ->
                        viewModel.showMessage(err.message ?: "Unable to open update link.")
                    }
            },
            onDismiss = {
                viewModel.resetUpdateDownloadState()
                viewModel.dismissUpdatePrompt()
            },
            onLinkCopied = { viewModel.showMessage("Update link copied to clipboard!") }
        )
    }

    CircleAmbientBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (isTopLevelRoute && !useNavigationRail) {
                        CircleGlassBottomBar(
                            currentRoute = currentRoute,
                            unreadMessages = unreadMessagesCount,
                            pendingFriendRequests = pendingFriendRequestsCount,
                            onNavigate = { route -> navigateTopLevel(route) }
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isTopLevelRoute && useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            CircleV2BottomDestinations.forEach { item ->
                                val selected = currentRoute == item.baseRoute ||
                                    currentRoute.startsWith("${item.baseRoute}?")
                                val badgeCount = when (item.baseRoute) {
                                    ROUTE_MESSAGES -> unreadMessagesCount
                                    ROUTE_PROFILE -> pendingFriendRequestsCount
                                    else -> 0
                                }
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(item.route) },
                                    icon = {
                                        if (badgeCount > 0) {
                                            BadgedBox(
                                                badge = {
                                                    Badge {
                                                        Text(if (badgeCount > 99) "99+" else "$badgeCount")
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    if (selected) item.selectedIcon else item.unselectedIcon,
                                                    contentDescription = item.label
                                                )
                                            }
                                        } else {
                                            Icon(
                                                if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        }
                                    },
                                    label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_HOME,
                            modifier = Modifier
                                .widthIn(max = 820.dp)
                                .fillMaxSize()
                        ) {
                            composable(ROUTE_HOME) {
                                HomeScreen(
                                    viewModel = viewModel,
                                    onOpenCommunity = { commId -> navController.navigate("community/$commId") },
                                    onOpenPrivateChat = { chatId -> navController.navigate("private_chat/$chatId") },
                                    onNavigateToMessenger = { navigateTopLevel(ROUTE_MESSAGES) },
                                    onNavigateToCreate = { mode -> navigateTopLevel("$ROUTE_CREATE?mode=$mode") },
                                    onNavigateToProfile = { navigateTopLevel(ROUTE_PROFILE) }
                                )
                            }
                            composable(ROUTE_VIDEOS) {
                                VideoFeedScreen(
                                    viewModel = viewModel,
                                    onCreateShortVideo = { navigateTopLevel("$ROUTE_CREATE?mode=1") }
                                )
                            }
                            composable(
                                route = ROUTE_CREATE_WITH_MODE,
                                arguments = listOf(navArgument("mode") { type = NavType.IntType; defaultValue = 0 })
                            ) { entry ->
                                val modeArg = entry.arguments?.getInt("mode") ?: 0
                                CreateScreen(
                                    viewModel = viewModel,
                                    initialMode = modeArg,
                                    onCommunityCreatedOpen = { commId -> navController.navigate("community/$commId") },
                                    onPostPublished = { navigateTopLevel(ROUTE_HOME) }
                                )
                            }
                            composable(ROUTE_MESSAGES) {
                                MessagesScreen(
                                    viewModel = viewModel,
                                    initialInviteCode = pendingInviteCode,
                                    onConsumeInitialInvite = onConsumeInviteCode,
                                    onOpenChat = { chatId -> navController.navigate("private_chat/$chatId") },
                                    onOpenCommunity = { commId -> navController.navigate("community/$commId") },
                                    onNavigateToCreateCommunity = { navigateTopLevel("$ROUTE_CREATE?mode=4") }
                                )
                            }
                            composable(ROUTE_PROFILE) {
                                ProfileScreen(
                                    viewModel = viewModel,
                                    themeState = themeState,
                                    onToggleDarkMode = onToggleDarkMode,
                                    onSelectAccent = onSelectAccent,
                                    onToggleReducedMotion = onToggleReducedMotion,
                                    onOpenCommunity = { commId -> navController.navigate("community/$commId") },
                                    onOpenPrivateChat = { chatId -> navController.navigate("private_chat/$chatId") },
                                    onOpenSuperAdmin = { if (isSuperAdmin) navController.navigate(ROUTE_SUPER_ADMIN) },
                                    onSignOut = {
                                        performSecureSignOut(
                                            credentialManager = credentialManager,
                                            scope = scope,
                                            onBeforeSignOut = { viewModel.setOfflineBeforeSignOut() }
                                        )
                                    }
                                )
                            }
                            composable(
                                route = ROUTE_COMMUNITY_DETAIL,
                                arguments = listOf(navArgument("communityId") { type = NavType.StringType })
                            ) { entry ->
                                val communityId = entry.arguments?.getString("communityId") ?: return@composable
                                CommunityDetailScreen(
                                    communityId = communityId,
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenPrivateChat = { chatId -> navController.navigate("private_chat/$chatId") }
                                )
                            }
                            composable(
                                route = ROUTE_PRIVATE_CHAT,
                                arguments = listOf(navArgument("chatId") { type = NavType.StringType })
                            ) { entry ->
                                val chatId = entry.arguments?.getString("chatId") ?: return@composable
                                PrivateChatDetailScreen(
                                    chatId = chatId,
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable(ROUTE_SUPER_ADMIN) {
                                val adminName = (profileState as? UiState.Success)?.data?.displayName ?: "ABU HURAIRA KHAN"
                                SuperAdminScreen(
                                    adminUid = currentUserId,
                                    adminName = adminName,
                                    accessLevel = adminAccessLevel,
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
