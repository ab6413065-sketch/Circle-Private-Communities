package com.example.ui.profile

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.APP_VERSION
import com.example.core.AppUpdateState
import com.example.core.CircleNotificationManager
import com.example.core.CloudStorageUploader
import com.example.core.MediaUtils
import com.example.core.ThemePreferenceState
import com.example.data.model.AdminAccessLevel
import com.example.data.model.ProfileBadges
import com.example.data.model.ProfileFrames
import com.example.data.model.ProfileThemes
import com.example.data.model.PublicProfile
import com.example.data.model.SocialPost
import com.example.data.model.UiState
import com.example.ui.components.CircleInlineVideoPlayer
import com.example.ui.components.CircleLoadingState
import com.example.ui.components.CircleMediaImage
import com.example.ui.components.GlassCard
import com.example.ui.components.MultiStoryViewerDialog
import com.example.ui.components.NativeVideoPlayerDialog
import com.example.ui.components.ProfileThemeBanner
import com.example.ui.components.ReportContentDialog
import com.example.ui.components.RolePill
import com.example.ui.components.StoryAvatarWithRing
import com.example.ui.components.StoryUnseenRingBrush
import com.example.ui.components.UserAvatar
import com.example.ui.components.UserProfilePreviewDialog
import com.example.ui.components.extractPlayableVideoUrl
import com.example.ui.components.formatDuration
import com.example.ui.theme.CircleThemeAccent
import com.example.ui.theme.ClassicNavy
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.CircleViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    viewModel: CircleViewModel,
    themeState: ThemePreferenceState,
    onToggleDarkMode: (Boolean) -> Unit,
    onSelectAccent: (CircleThemeAccent) -> Unit,
    onToggleReducedMotion: (Boolean) -> Unit = {},
    onOpenCommunity: (String) -> Unit,
    onOpenPrivateChat: (String) -> Unit = {},
    onOpenSuperAdmin: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val isSuperAdmin by viewModel.isSuperAdmin.collectAsStateWithLifecycle()
    val isOwnerSuperAdmin by viewModel.isOwnerSuperAdmin.collectAsStateWithLifecycle()
    val adminAccessLevel by viewModel.adminAccessLevel.collectAsStateWithLifecycle()
    val membershipsState by viewModel.membershipsState.collectAsStateWithLifecycle()
    val mySocialPosts by viewModel.mySocialPostsState.collectAsStateWithLifecycle()
    val savedPostsState by viewModel.savedPostsState.collectAsStateWithLifecycle()
    val collectionsState by viewModel.collectionsState.collectAsStateWithLifecycle()
    val draftsState by viewModel.draftsState.collectAsStateWithLifecycle()
    val hiddenPostIds by viewModel.hiddenPostIdsState.collectAsStateWithLifecycle()
    val blockedUsersState by viewModel.blockedUsersState.collectAsStateWithLifecycle()
    val restrictedUsers by viewModel.restrictedUsersState.collectAsStateWithLifecycle()
    val myReportsState by viewModel.myReportsState.collectAsStateWithLifecycle()
    val friendsState by viewModel.friendsState.collectAsStateWithLifecycle()
    val incomingReqState by viewModel.incomingFriendRequestsState.collectAsStateWithLifecycle()
    val outgoingReqState by viewModel.outgoingFriendRequestsState.collectAsStateWithLifecycle()
    val followersState by viewModel.followersState.collectAsStateWithLifecycle()
    val followingState by viewModel.followingState.collectAsStateWithLifecycle()
    val closeFriends by viewModel.closeFriendsState.collectAsStateWithLifecycle()
    val incomingFollowRequests by viewModel.incomingFollowRequestsState.collectAsStateWithLifecycle()
    val friendSearchState by viewModel.friendSearchResults.collectAsStateWithLifecycle()
    val appUpdateState by viewModel.appUpdateState.collectAsStateWithLifecycle()
    val storyGroupsByAuthor by viewModel.activeStoryGroupsByAuthorState.collectAsStateWithLifecycle()
    var viewingStoryAuthorId by remember { mutableStateOf<String?>(null) }
    var osPushPermitted by remember { mutableStateOf(CircleNotificationManager.hasNotificationPermission(context)) }

    val pushPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        osPushPermitted = granted && CircleNotificationManager.hasNotificationPermission(context)
        viewModel.syncPushNotifications(context)
        if (osPushPermitted) {
            viewModel.showMessage("Push notifications enabled!")
        } else {
            viewModel.showMessage("Notification permission denied. Enable it in system settings.")
        }
    }

    val memberships = (membershipsState as? UiState.Success)?.data ?: emptyList()
    val savedPosts = (savedPostsState as? UiState.Success)?.data ?: emptyList()
    val collections = (collectionsState as? UiState.Success)?.data ?: emptyList()
    val drafts = (draftsState as? UiState.Success)?.data ?: emptyList()
    val blockedUsers = (blockedUsersState as? UiState.Success)?.data ?: emptyList()
    val myReports = (myReportsState as? UiState.Success)?.data ?: emptyList()
    val friends = (friendsState as? UiState.Success)?.data ?: emptyList()
    val closeFriendUidSet = remember(closeFriends) {
        closeFriends.map { it.friendUid.ifBlank { it.id } }.toSet()
    }
    val incomingRequests = (incomingReqState as? UiState.Success)?.data ?: emptyList()
    val outgoingReqUids = remember(outgoingReqState) {
        ((outgoingReqState as? UiState.Success)?.data ?: emptyList()).map { it.toUid }.toSet()
    }
    val followers = (followersState as? UiState.Success)?.data ?: emptyList()
    val following = (followingState as? UiState.Success)?.data ?: emptyList()

    // 0 = Posts Grid, 1 = Videos Grid, 2 = Communities, 3 = Saved & Collections
    var selectedGridTab by remember { mutableIntStateOf(0) }
    var selectedCollectionId by remember { mutableStateOf<String?>(null) }

    var showProfileMenuSheet by remember { mutableStateOf(false) }
    var showCustomizeDialog by remember { mutableStateOf(false) }
    var showSocialGraphSheet by remember { mutableStateOf(false) }
    var socialGraphTab by remember { mutableIntStateOf(0) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showCreateCollectionDialog by remember { mutableStateOf(false) }
    var showDeleteAccountConfirm by remember { mutableStateOf(false) }
    var appealReportId by remember { mutableStateOf<String?>(null) }
    var appealText by remember { mutableStateOf("") }
    var selectedPostPreview by remember { mutableStateOf<SocialPost?>(null) }
    var fullscreenVideoPost by remember { mutableStateOf<SocialPost?>(null) }

    val profile = (profileState as? UiState.Success)?.data

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && profile != null) {
            scope.launch {
                viewModel.showMessage("Uploading profile photo...")
                CloudStorageUploader.uploadImageUri(
                    context = context,
                    uri = uri,
                    folderPath = "users/${viewModel.currentUserId}/avatars",
                    maxDimension = 512
                ).onSuccess { res ->
                    viewModel.updateUserProfile(
                        displayName = profile.displayName,
                        username = profile.username,
                        bio = profile.bio,
                        aboutText = profile.aboutText,
                        interests = profile.interests,
                        profileTheme = profile.profileTheme,
                        profileFrame = profile.profileFrame,
                        profileBadge = profile.profileBadge,
                        accountPrivate = profile.accountPrivate,
                        avatarData = res.downloadUrl
                    )
                }.onFailure { err ->
                    viewModel.showMessage(err.localizedMessage ?: "Avatar upload failed.")
                }
            }
        }
    }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && profile != null) {
            scope.launch {
                viewModel.showMessage("Uploading cover photo...")
                CloudStorageUploader.uploadImageUri(
                    context = context,
                    uri = uri,
                    folderPath = "users/${viewModel.currentUserId}/covers",
                    maxDimension = 1280
                ).onSuccess { res ->
                    viewModel.updateUserProfile(
                        displayName = profile.displayName,
                        username = profile.username,
                        bio = profile.bio,
                        aboutText = profile.aboutText,
                        interests = profile.interests,
                        profileTheme = profile.profileTheme,
                        profileFrame = profile.profileFrame,
                        profileBadge = profile.profileBadge,
                        accountPrivate = profile.accountPrivate,
                        coverData = res.downloadUrl
                    )
                }.onFailure { err ->
                    viewModel.showMessage(err.localizedMessage ?: "Cover upload failed.")
                }
            }
        }
    }

    // FULLSCREEN VIDEO PLAYER FOR PROFILE GRID
    if (fullscreenVideoPost != null) {
        val vp = fullscreenVideoPost!!
        NativeVideoPlayerDialog(
            videoUrl = extractPlayableVideoUrl(vp.videoUrl, vp.caption),
            thumbnailBase64 = vp.mediaData,
            caption = vp.caption,
            onDismiss = { fullscreenVideoPost = null }
        )
    }

    // GRID TILE POST PREVIEW DIALOG
    if (selectedPostPreview != null) {
        val post = selectedPostPreview!!
        val videoUrl = extractPlayableVideoUrl(post.videoUrl, post.caption)
        val isVideo = post.postType == "VIDEO" || post.postType == "SHORT_VIDEO" || videoUrl != null
        AlertDialog(
            onDismissRequest = { selectedPostPreview = null },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RolePill(post.postType)
                    RolePill(post.audience)
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isVideo) {
                        CircleInlineVideoPlayer(
                            videoUrl = videoUrl,
                            thumbnailBase64 = post.mediaData,
                            cornerRadius = 12.dp,
                            onExpandFullscreen = {
                                selectedPostPreview = null
                                fullscreenVideoPost = post
                            }
                        )
                    } else if (!post.mediaData.isNullOrBlank()) {
                        CircleMediaImage(
                            source = post.mediaData,
                            contentDescription = "Post photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                    if (post.caption.isNotBlank()) {
                        Text(post.caption, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (!post.pollQuestion.isNullOrBlank()) {
                        Text("Poll: ${post.pollQuestion}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        text = "${post.likeCount} likes · ${post.commentCount} comments",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedPostPreview = null }) { Text("Close") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        selectedPostPreview = null
                        viewModel.deleteSocialPost(post)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Delete")
                }
            }
        )
    }

    // TOP-RIGHT INSTAGRAM MENU SHEET (Settings, Theme Picker, Check for Updates, Super Admin, Sign Out)
    if (showProfileMenuSheet && profile != null) {
        val isCheckingUpdate = appUpdateState is AppUpdateState.Checking
        val availableUpdate = (appUpdateState as? AppUpdateState.UpdateAvailable)?.info
        ModalBottomSheet(
            onDismissRequest = { showProfileMenuSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 6.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Menu & Controls",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                // Role-Aware Governance Console Entry (Server-Verified Only)
                if (adminAccessLevel !is AdminAccessLevel.None) {
                    val (consoleTitle, consoleSubtitle) = when (adminAccessLevel) {
                        is AdminAccessLevel.OwnerSuperAdmin ->
                            "Super Admin Dashboard" to "Owner Governance, Admin Roles, Moderation & Updates"
                        is AdminAccessLevel.CoSuperAdmin ->
                            "Co-Super Admin Console" to "Delegated Operations, Moderation & Communities"
                        is AdminAccessLevel.AppController ->
                            "App Controller Console" to "Scoped Safety Reports & Content Moderation"
                        AdminAccessLevel.None -> "" to ""
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showProfileMenuSheet = false
                                onOpenSuperAdmin()
                            }
                            .testTag("open_super_admin_dashboard"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = ClassicNavy),
                        border = BorderStroke(1.dp, Color(0xFFD6B26B))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = Color(0xFFD6B26B), modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(consoleTitle, style = MaterialTheme.typography.titleSmall, color = Color(0xFFF6ECDA), fontWeight = FontWeight.Bold)
                                Text(consoleSubtitle, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color(0xFFD6B26B))
                        }
                    }
                }

                // Inline Quick Theme Picker
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Text("Dark Mode", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Switch(
                                checked = themeState.darkMode,
                                onCheckedChange = onToggleDarkMode,
                                modifier = Modifier.testTag("menu_dark_mode_switch")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CircleThemeAccent.entries.forEach { acc ->
                                FilterChip(
                                    selected = themeState.accent == acc,
                                    onClick = { onSelectAccent(acc) },
                                    label = { Text(acc.displayName, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }

                ProfileMenuRow(
                    icon = Icons.Default.Settings,
                    title = "Settings, Privacy & Push",
                    subtitle = "Account privacy, push alerts, blocked users & appeals",
                    testTagName = "open_settings_button",
                    onClick = {
                        showProfileMenuSheet = false
                        showSettingsSheet = true
                    }
                )

                ProfileMenuRow(
                    icon = Icons.Default.SystemUpdate,
                    title = if (isCheckingUpdate) "Checking for Updates..." else "Check for Updates",
                    subtitle = when (val st = appUpdateState) {
                        is AppUpdateState.UpdateAvailable -> "v${st.info.latestVersionName} (#${st.info.latestVersionCode}) available now!"
                        is AppUpdateState.UpToDate -> "Up to date · v$APP_VERSION (#${com.example.core.AppUpdateManager.currentVersionCode})"
                        is AppUpdateState.Error -> st.message
                        else -> "Current version v$APP_VERSION (#${com.example.core.AppUpdateManager.currentVersionCode})"
                    },
                    highlight = availableUpdate != null,
                    testTagName = "menu_check_update_button",
                    onClick = {
                        showProfileMenuSheet = false
                        viewModel.checkForUpdatesManually()
                    }
                )

                ProfileMenuRow(
                    icon = Icons.Default.People,
                    title = "Friends, Requests & Find People",
                    subtitle = "${friends.size} friends · ${incomingRequests.size} pending requests",
                    testTagName = "menu_friends_button",
                    onClick = {
                        showProfileMenuSheet = false
                        socialGraphTab = if (incomingRequests.isNotEmpty()) 0 else 1
                        showSocialGraphSheet = true
                    }
                )

                ProfileMenuRow(
                    icon = Icons.Default.Bookmark,
                    title = "Saved & Collections",
                    subtitle = "${savedPosts.size} saved items in ${collections.size} folders",
                    onClick = {
                        showProfileMenuSheet = false
                        selectedGridTab = 3
                    }
                )

                ProfileMenuRow(
                    icon = Icons.Default.PhotoCamera,
                    title = "Change Cover Banner",
                    subtitle = "Upload a custom cloud profile banner",
                    onClick = {
                        showProfileMenuSheet = false
                        coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                ProfileMenuRow(
                    icon = Icons.AutoMirrored.Filled.Logout,
                    title = "Sign Out",
                    subtitle = "Switch account or sign out of CIRCLE",
                    isDestructive = true,
                    testTagName = "menu_sign_out_button",
                    onClick = {
                        showProfileMenuSheet = false
                        onSignOut()
                    }
                )

                Spacer(Modifier.height(10.dp))
            }
        }
    }

    // CUSTOMIZE PROFILE & LIVE PREVIEW DIALOG
    if (showCustomizeDialog && profile != null) {
        var displayName by remember(profile) { mutableStateOf(profile.displayName) }
        var username by remember(profile) { mutableStateOf(profile.username) }
        var bio by remember(profile) { mutableStateOf(profile.bio) }
        var aboutText by remember(profile) { mutableStateOf(profile.aboutText) }
        var interestsText by remember(profile) { mutableStateOf(profile.interests.joinToString(", ")) }
        var selectedTheme by remember(profile) { mutableStateOf(profile.profileTheme) }
        var selectedFrame by remember(profile) { mutableStateOf(profile.profileFrame) }
        var selectedBadge by remember(profile) { mutableStateOf(profile.profileBadge) }

        AlertDialog(
            onDismissRequest = { showCustomizeDialog = false },
            title = { Text("Edit Profile") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.fillMaxWidth().height(106.dp)) {
                            ProfileThemeBanner(selectedTheme, profile.coverData, Modifier.fillMaxSize())
                            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
                            Row(
                                modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(displayName, profile.avatarData, size = 48.dp, online = true, profileFrame = selectedFrame)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(displayName.ifBlank { "Your Name" }, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        RolePill(selectedBadge)
                                    }
                                    Text("@${username.ifBlank { "username" }}", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }

                    OutlinedTextField(value = displayName, onValueChange = { displayName = it.take(60) }, label = { Text("Display Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = username, onValueChange = { username = it.take(30) }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = bio, onValueChange = { bio = it.take(280) }, label = { Text("Bio") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = aboutText, onValueChange = { aboutText = it.take(600) }, label = { Text("About") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = interestsText, onValueChange = { interestsText = it.take(200) }, label = { Text("Interests (comma separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                    Text("Profile Theme", style = MaterialTheme.typography.labelLarge)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ProfileThemes.forEach { t ->
                            FilterChip(selected = selectedTheme == t, onClick = { selectedTheme = t }, label = { Text(t.replace("_", " "), style = MaterialTheme.typography.labelSmall) })
                        }
                    }

                    Text("Avatar Frame", style = MaterialTheme.typography.labelLarge)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ProfileFrames.forEach { f ->
                            FilterChip(selected = selectedFrame == f, onClick = { selectedFrame = f }, label = { Text(f.replace("_", " "), style = MaterialTheme.typography.labelSmall) })
                        }
                    }

                    Text("Profile Badge", style = MaterialTheme.typography.labelLarge)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ProfileBadges.forEach { b ->
                            FilterChip(selected = selectedBadge == b, onClick = { selectedBadge = b }, label = { Text(b, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showCustomizeDialog = false
                    val interestList = interestsText.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    viewModel.updateUserProfile(
                        displayName = displayName,
                        username = username,
                        bio = bio,
                        aboutText = aboutText,
                        interests = interestList,
                        profileTheme = selectedTheme,
                        profileFrame = selectedFrame,
                        profileBadge = selectedBadge,
                        accountPrivate = profile.accountPrivate
                    )
                }) { Text("Save Profile") }
            },
            dismissButton = { TextButton(onClick = { showCustomizeDialog = false }) { Text("Cancel") } }
        )
    }

    // FRIENDS & FOLLOWING SHEET (with Report User dialog wired)
    if (showSocialGraphSheet) {
        val friendUids = friends.map { it.friendUid }.toSet()
        val followingUids = following.map { it.userId }.toSet()
        var findFriendsQuery by remember { mutableStateOf("") }
        var previewUser by remember { mutableStateOf<PublicProfile?>(null) }
        var reportUserTarget by remember { mutableStateOf<PublicProfile?>(null) }

        if (reportUserTarget != null) {
            val target = reportUserTarget!!
            ReportContentDialog(
                targetLabel = "${target.displayName} (@${target.username})",
                onDismiss = { reportUserTarget = null },
                onSubmit = { reason ->
                    reportUserTarget = null
                    viewModel.submitReport(
                        targetType = "USER",
                        targetId = target.userId,
                        communityId = "",
                        targetSummary = "${target.displayName} (@${target.username})",
                        reason = reason
                    )
                }
            )
        }

        if (previewUser != null) {
            val target = previewUser!!
            val targetStory = storyGroupsByAuthor[target.userId]
            UserProfilePreviewDialog(
                profile = target,
                isFriend = friendUids.contains(target.userId),
                isFollowing = followingUids.contains(target.userId),
                isRequestPending = outgoingReqUids.contains(target.userId),
                onSendFriendRequest = { viewModel.sendFriendRequest(target) },
                onToggleFollow = {
                    if (followingUids.contains(target.userId)) viewModel.unfollowUser(target.userId)
                    else viewModel.followUser(target)
                },
                onMessage = {
                    previewUser = null
                    showSocialGraphSheet = false
                    viewModel.clearFriendSearch()
                    viewModel.openPrivateChatWith(target.userId, target.displayName, onOpenPrivateChat)
                },
                onReport = {
                    previewUser = null
                    reportUserTarget = target
                },
                onDismiss = { previewUser = null },
                hasActiveStory = targetStory != null && targetStory.stories.isNotEmpty(),
                hasUnseenStory = targetStory?.hasUnseen == true,
                onViewStory = if (targetStory != null && targetStory.stories.isNotEmpty()) {
                    {
                        previewUser = null
                        showSocialGraphSheet = false
                        viewingStoryAuthorId = target.userId
                    }
                } else null
            )
        }

        ModalBottomSheet(onDismissRequest = {
            showSocialGraphSheet = false
            viewModel.clearFriendSearch()
        }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .navigationBarsPadding()
            ) {
                Text("Friends & Following", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(8.dp))
                val totalPendingRequests = incomingRequests.size + incomingFollowRequests.size
                ScrollableTabRow(selectedTabIndex = socialGraphTab, edgePadding = 0.dp) {
                    Tab(selected = socialGraphTab == 0, onClick = { socialGraphTab = 0 }, text = { Text("Requests ($totalPendingRequests)") })
                    Tab(selected = socialGraphTab == 1, onClick = { socialGraphTab = 1 }, text = { Text("Friends (${friends.size})") })
                    Tab(selected = socialGraphTab == 2, onClick = { socialGraphTab = 2 }, text = { Text("Followers (${followers.size})") })
                    Tab(selected = socialGraphTab == 3, onClick = { socialGraphTab = 3 }, text = { Text("Following (${following.size})") })
                    Tab(selected = socialGraphTab == 4, onClick = { socialGraphTab = 4 }, text = { Text("Find Friends") })
                }
                Spacer(Modifier.height(10.dp))
                if (socialGraphTab == 4) {
                    OutlinedTextField(
                        value = findFriendsQuery,
                        onValueChange = {
                            findFriendsQuery = it
                            viewModel.searchFriends(it)
                        },
                        placeholder = { Text("Type exact name or @username...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("profile_find_friends_input")
                    )
                    Spacer(Modifier.height(10.dp))
                }
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    when (socialGraphTab) {
                        0 -> {
                            if (incomingRequests.isEmpty() && incomingFollowRequests.isEmpty()) {
                                item { Text("No pending friend or follow requests.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            } else {
                                if (incomingFollowRequests.isNotEmpty()) {
                                    item(key = "follow_req_header") {
                                        Text("Follow Requests (Private Account)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                                    }
                                    items(incomingFollowRequests, key = { "foll_${it.id}" }) { req ->
                                        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                                            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                                UserAvatar(req.fromName, req.fromAvatarData, size = 40.dp)
                                                Spacer(Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(req.fromName, style = MaterialTheme.typography.titleSmall)
                                                    Text("@${req.fromUsername} · wants to follow", style = MaterialTheme.typography.labelSmall)
                                                }
                                                TextButton(onClick = { viewModel.rejectFollowRequest(req.id) }) { Text("Decline") }
                                                Button(onClick = { viewModel.approveFollowRequest(req) }) { Text("Approve") }
                                            }
                                        }
                                    }
                                }
                                if (incomingRequests.isNotEmpty()) {
                                    item(key = "friend_req_header") {
                                        Text("Friend Requests", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    }
                                    items(incomingRequests, key = { it.id }) { req ->
                                        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                                            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                                UserAvatar(req.fromName, req.fromAvatarData, size = 40.dp)
                                                Spacer(Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(req.fromName, style = MaterialTheme.typography.titleSmall)
                                                    Text("@${req.fromUsername}", style = MaterialTheme.typography.labelSmall)
                                                }
                                                TextButton(onClick = { viewModel.rejectFriendRequest(req.id) }) { Text("Decline") }
                                                Button(onClick = { viewModel.acceptFriendRequest(req) }) { Text("Accept") }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        1 -> {
                            if (friends.isEmpty()) {
                                item { Text("No friends added yet. Use Find Friends to search by name or @username!", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            } else {
                                item(key = "close_friends_tip") {
                                    Text(
                                        "Tap the star icon to add or remove a friend from your Close Friends list for private stories.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                items(friends, key = { it.friendUid.ifBlank { it.id } }) { f ->
                                    val resolvedUid = f.friendUid.ifBlank { f.id }
                                    val isCloseFriend = closeFriendUidSet.contains(resolvedUid)
                                    val friendStory = storyGroupsByAuthor[resolvedUid]
                                    val hasFriendStory = friendStory != null && friendStory.stories.isNotEmpty()
                                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            StoryAvatarWithRing(
                                                displayName = f.displayName,
                                                avatarData = f.avatarData,
                                                size = 40.dp,
                                                hasActiveStory = hasFriendStory,
                                                hasUnseenStory = friendStory?.hasUnseen == true,
                                                onClick = if (hasFriendStory) {
                                                    {
                                                        showSocialGraphSheet = false
                                                        viewingStoryAuthorId = resolvedUid
                                                    }
                                                } else null
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(f.displayName, style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    if (isCloseFriend) "@${f.username} · Close Friend" else "@${f.username}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isCloseFriend) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    viewModel.toggleCloseFriend(f, !isCloseFriend)
                                                }
                                            ) {
                                                Icon(
                                                    if (isCloseFriend) Icons.Default.Star else Icons.Default.StarBorder,
                                                    contentDescription = if (isCloseFriend) "Remove Close Friend" else "Add Close Friend",
                                                    tint = if (isCloseFriend) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            OutlinedButton(onClick = {
                                                showSocialGraphSheet = false
                                                viewModel.openPrivateChatWith(resolvedUid, f.displayName, onOpenPrivateChat)
                                            }) { Text("Chat") }
                                            IconButton(onClick = { viewModel.removeFriend(resolvedUid, f.displayName) }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Unfriend", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        2 -> {
                            if (followers.isEmpty()) {
                                item { Text("No followers yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            } else {
                                items(followers, key = { it.userId.ifBlank { it.id } }) { f ->
                                    val resolvedUid = f.userId.ifBlank { f.id }
                                    val followerStory = storyGroupsByAuthor[resolvedUid]
                                    val hasFollowerStory = followerStory != null && followerStory.stories.isNotEmpty()
                                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            StoryAvatarWithRing(
                                                displayName = f.displayName,
                                                avatarData = f.avatarData,
                                                size = 40.dp,
                                                hasActiveStory = hasFollowerStory,
                                                hasUnseenStory = followerStory?.hasUnseen == true,
                                                onClick = if (hasFollowerStory) {
                                                    {
                                                        showSocialGraphSheet = false
                                                        viewingStoryAuthorId = resolvedUid
                                                    }
                                                } else null
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(f.displayName, style = MaterialTheme.typography.titleSmall)
                                                Text("@${f.username}", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        3 -> {
                            if (following.isEmpty()) {
                                item { Text("Not following anyone yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            } else {
                                items(following, key = { it.userId.ifBlank { it.id } }) { f ->
                                    val resolvedUid = f.userId.ifBlank { f.id }
                                    val followingStory = storyGroupsByAuthor[resolvedUid]
                                    val hasFollowingStory = followingStory != null && followingStory.stories.isNotEmpty()
                                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            StoryAvatarWithRing(
                                                displayName = f.displayName,
                                                avatarData = f.avatarData,
                                                size = 40.dp,
                                                hasActiveStory = hasFollowingStory,
                                                hasUnseenStory = followingStory?.hasUnseen == true,
                                                onClick = if (hasFollowingStory) {
                                                    {
                                                        showSocialGraphSheet = false
                                                        viewingStoryAuthorId = resolvedUid
                                                    }
                                                } else null
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(f.displayName, style = MaterialTheme.typography.titleSmall)
                                                Text("@${f.username}", style = MaterialTheme.typography.labelSmall)
                                            }
                                            OutlinedButton(onClick = { viewModel.unfollowUser(resolvedUid) }) { Text("Unfollow") }
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            // STRICT SEARCH PRIVACY: Zero initial user suggestions when search query is blank
                            if (findFriendsQuery.trim().removePrefix("@").trim().isEmpty()) {
                                item {
                                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                            Text(
                                                "Type a name or @username to search for friends. For privacy, CIRCLE never pre-loads user suggestions.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            } else {
                                when (val s = friendSearchState) {
                                    is UiState.Loading -> {
                                        item {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                                Spacer(Modifier.width(8.dp))
                                                Text("Searching accounts...", style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                    is UiState.Error -> {
                                        item { Text(s.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                                    }
                                    is UiState.Success -> {
                                        if (s.data.isEmpty()) {
                                            item { Text("No accounts found matching \"$findFriendsQuery\".", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
                                        } else {
                                            items(s.data, key = { it.userId }) { p ->
                                                val isFriend = friendUids.contains(p.userId)
                                                val reqPending = outgoingReqUids.contains(p.userId)
                                                GlassCard(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable { previewUser = p },
                                                    cornerRadius = 14.dp
                                                ) {
                                                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                                        val searchStory = storyGroupsByAuthor[p.userId]
                                                        val hasSearchStory = searchStory != null && searchStory.stories.isNotEmpty()
                                                        StoryAvatarWithRing(
                                                            displayName = p.displayName,
                                                            avatarData = p.avatarData,
                                                            size = 40.dp,
                                                            hasActiveStory = hasSearchStory,
                                                            hasUnseenStory = searchStory?.hasUnseen == true,
                                                            online = p.isEffectivelyOnline(),
                                                            onClick = if (hasSearchStory) {
                                                                {
                                                                    showSocialGraphSheet = false
                                                                    viewingStoryAuthorId = p.userId
                                                                }
                                                            } else null
                                                        )
                                                        Spacer(Modifier.width(10.dp))
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(p.displayName, style = MaterialTheme.typography.titleSmall)
                                                            Text("@${p.username}", style = MaterialTheme.typography.labelSmall)
                                                        }
                                                        if (!isFriend && !reqPending) {
                                                            IconButton(onClick = { viewModel.sendFriendRequest(p) }) {
                                                                Icon(Icons.Default.PersonAdd, contentDescription = "Send Friend Request", tint = MaterialTheme.colorScheme.primary)
                                                            }
                                                        } else if (reqPending) {
                                                            RolePill("PENDING")
                                                        } else {
                                                            RolePill("FRIENDS")
                                                        }
                                                        OutlinedButton(onClick = { previewUser = p }) {
                                                            Text("Profile", style = MaterialTheme.typography.labelSmall)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // ORGANIZED SETTINGS SHEET (Opened from Top-Right Menu)
    if (showSettingsSheet && profile != null) {
        var privAccount by remember(profile) { mutableStateOf(profile.accountPrivate) }
        var showOnline by remember(profile) { mutableStateOf(profile.showOnlineStatus) }
        var showLastSeen by remember(profile) { mutableStateOf(profile.showLastSeen) }
        var showReadReceipts by remember(profile) { mutableStateOf(profile.showReadReceipts) }
        var whoFriendReq by remember(profile) { mutableStateOf(profile.whoCanFriendRequest) }
        var whoFollow by remember(profile) { mutableStateOf(profile.whoCanFollow) }
        var whoSeeFriends by remember(profile) { mutableStateOf(profile.whoCanSeeFriends) }
        var whoMessage by remember(profile) { mutableStateOf(profile.whoCanMessage) }
        var whoReplyStories by remember(profile) { mutableStateOf(profile.whoCanReplyToStories) }

        ModalBottomSheet(onDismissRequest = { showSettingsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Settings & Privacy", style = MaterialTheme.typography.headlineMedium)

                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Appearance & Accessibility", style = MaterialTheme.typography.titleMedium)
                        }
                        PrefToggleRow("Dark Mode (Obsidian Glass)", themeState.darkMode, onToggleDarkMode, "dark_mode_switch")
                        PrefToggleRow("Reduced Motion", themeState.reducedMotion, onToggleReducedMotion, "reduced_motion_switch")
                        Text("Accent Lighting Palette", style = MaterialTheme.typography.labelLarge)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircleThemeAccent.entries.forEach { acc ->
                                FilterChip(
                                    selected = themeState.accent == acc,
                                    onClick = { onSelectAccent(acc) },
                                    label = { Text(acc.displayName, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }

                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Privacy Controls", style = MaterialTheme.typography.titleMedium)
                        PrefToggleRow("Private Account (Approve Followers)", privAccount, { privAccount = it })
                        PrefToggleRow("Show Online Status", showOnline, { showOnline = it })
                        PrefToggleRow("Show Last Seen", showLastSeen, { showLastSeen = it })
                        PrefToggleRow("Show Read Receipts", showReadReceipts, { showReadReceipts = it })

                        Text("Who can follow you", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("EVERYONE", "APPROVAL").forEach { opt ->
                                FilterChip(selected = whoFollow == opt, onClick = { whoFollow = opt }, label = { Text(if (opt == "APPROVAL") "Approval Required" else "Everyone", style = MaterialTheme.typography.labelSmall) })
                            }
                        }
                        Text("Who can send friend requests", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("EVERYONE", "FRIENDS_OF_FRIENDS", "NOBODY").forEach { opt ->
                                FilterChip(selected = whoFriendReq == opt, onClick = { whoFriendReq = opt }, label = { Text(opt.replace("_", " "), style = MaterialTheme.typography.labelSmall) })
                            }
                        }
                        Text("Who can message you", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("EVERYONE", "FRIENDS").forEach { opt ->
                                FilterChip(selected = whoMessage == opt, onClick = { whoMessage = opt }, label = { Text(opt, style = MaterialTheme.typography.labelSmall) })
                            }
                        }
                        Text("Who can reply to your stories", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("EVERYONE", "FRIENDS", "OFF").forEach { opt ->
                                FilterChip(selected = whoReplyStories == opt, onClick = { whoReplyStories = opt }, label = { Text(opt, style = MaterialTheme.typography.labelSmall) })
                            }
                        }
                        Button(
                            onClick = {
                                viewModel.updatePrivacySettings(
                                    accountPrivate = privAccount,
                                    showOnlineStatus = showOnline,
                                    showReadReceipts = showReadReceipts,
                                    whoCanFriendRequest = whoFriendReq,
                                    whoCanFollow = whoFollow,
                                    whoCanSeeFriends = whoSeeFriends,
                                    whoCanMessage = whoMessage,
                                    showLastSeen = showLastSeen,
                                    whoCanReplyToStories = whoReplyStories
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Save Privacy Controls") }
                    }
                }

                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Push Notifications", style = MaterialTheme.typography.titleMedium)
                            RolePill(if (osPushPermitted && profile.pushEnabled) "ACTIVE" else "PAUSED")
                        }
                        PrefToggleRow(
                            label = "Enable Device Push Alerts",
                            checked = profile.pushEnabled && osPushPermitted,
                            onCheckedChange = { wantEnabled ->
                                if (wantEnabled && !CircleNotificationManager.hasNotificationPermission(context)) {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        pushPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        runCatching {
                                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                            }
                                            context.startActivity(intent)
                                        }
                                    }
                                } else {
                                    osPushPermitted = CircleNotificationManager.hasNotificationPermission(context)
                                    viewModel.setPushEnabled(context, wantEnabled)
                                }
                            },
                            testTagName = "push_notifications_master_switch"
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            if (!osPushPermitted) {
                                OutlinedButton(
                                    onClick = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            pushPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            runCatching {
                                                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                                }
                                                context.startActivity(intent)
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f).testTag("enable_push_permission_button")
                                ) {
                                    Text("Allow Permission", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    osPushPermitted = CircleNotificationManager.hasNotificationPermission(context)
                                    if (!osPushPermitted) {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            pushPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            viewModel.showMessage("Enable notifications for Circle in Android Settings.")
                                        }
                                    } else {
                                        val sent = CircleNotificationManager.sendTestNotification(context)
                                        viewModel.showMessage(
                                            if (sent) "Test push notification sent!" else "Unable to post notification."
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("send_test_notification_button")
                            ) {
                                Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Test Push", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        HorizontalDivider()
                        PrefToggleRow("Messages & Groups", profile.notifyMessages, {
                            viewModel.updateDetailedNotificationPrefs(it, profile.notifyPosts, profile.notifyLikes, profile.notifyComments, profile.notifyFriendRequests, profile.notifyInvites, profile.notifyAnnouncements, profile.notifyMentions)
                        })
                        PrefToggleRow("Likes & Reactions", profile.notifyLikes, {
                            viewModel.updateDetailedNotificationPrefs(profile.notifyMessages, profile.notifyPosts, it, profile.notifyComments, profile.notifyFriendRequests, profile.notifyInvites, profile.notifyAnnouncements, profile.notifyMentions)
                        })
                        PrefToggleRow("Comments & Replies", profile.notifyComments, {
                            viewModel.updateDetailedNotificationPrefs(profile.notifyMessages, profile.notifyPosts, profile.notifyLikes, it, profile.notifyFriendRequests, profile.notifyInvites, profile.notifyAnnouncements, profile.notifyMentions)
                        })
                        PrefToggleRow("Friend Requests & Follows", profile.notifyFriendRequests, {
                            viewModel.updateDetailedNotificationPrefs(profile.notifyMessages, profile.notifyPosts, profile.notifyLikes, profile.notifyComments, it, profile.notifyInvites, profile.notifyAnnouncements, profile.notifyMentions)
                        })
                        PrefToggleRow("Community Invites", profile.notifyInvites, {
                            viewModel.updateDetailedNotificationPrefs(profile.notifyMessages, profile.notifyPosts, profile.notifyLikes, profile.notifyComments, profile.notifyFriendRequests, it, profile.notifyAnnouncements, profile.notifyMentions)
                        })
                        PrefToggleRow("Global Announcements", profile.notifyAnnouncements, {
                            viewModel.updateDetailedNotificationPrefs(profile.notifyMessages, profile.notifyPosts, profile.notifyLikes, profile.notifyComments, profile.notifyFriendRequests, profile.notifyInvites, it, profile.notifyMentions)
                        })
                    }
                }

                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Content, Security & Safety", style = MaterialTheme.typography.titleMedium)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                            Text("Google Identity + Zero-Trust Firestore Active", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("UID: ${profile.userId.take(18)}...", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFamily, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            IconButton(onClick = {
                                clipboard.setText(AnnotatedString(profile.userId))
                                viewModel.showMessage("User UID copied!")
                            }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy UID", modifier = Modifier.size(16.dp))
                            }
                        }
                        Text("Drafts: ${drafts.size} · Hidden Posts: ${hiddenPostIds.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (hiddenPostIds.isNotEmpty()) {
                            OutlinedButton(onClick = { hiddenPostIds.forEach { viewModel.unhideFeedItem(it) } }) {
                                Text("Restore All Hidden Posts")
                            }
                        }
                        if (blockedUsers.isNotEmpty()) {
                            HorizontalDivider()
                            Text("Blocked Accounts (${blockedUsers.size})", style = MaterialTheme.typography.titleSmall)
                            blockedUsers.forEach { bu ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(bu.blockedUsername, style = MaterialTheme.typography.bodySmall)
                                    TextButton(onClick = { viewModel.unblockUser(bu.blockedUid) }) { Text("Unblock") }
                                }
                            }
                        }
                        if (restrictedUsers.isNotEmpty()) {
                            HorizontalDivider()
                            Text("Restricted Users (${restrictedUsers.size})", style = MaterialTheme.typography.titleSmall)
                            restrictedUsers.forEach { (uid, name) ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(name, style = MaterialTheme.typography.bodySmall)
                                    TextButton(onClick = { viewModel.unrestrictUser(uid) }) { Text("Unrestrict") }
                                }
                            }
                        }
                        if (myReports.isNotEmpty()) {
                            HorizontalDivider()
                            Text("Safety Reports & Appeals (${myReports.size})", style = MaterialTheme.typography.titleSmall)
                            myReports.take(5).forEach { rep ->
                                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text("${rep.targetType} · ${rep.status}", style = MaterialTheme.typography.labelMedium)
                                        if (rep.appealText.isNullOrBlank()) {
                                            TextButton(onClick = { appealReportId = rep.id }) { Text("Appeal") }
                                        }
                                    }
                                    Text(rep.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Account Management", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(
                            onClick = { viewModel.setAccountDeactivated(!profile.deactivated) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (profile.deactivated) "Reactivate Account" else "Temporarily Deactivate Account")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = onSignOut, modifier = Modifier.weight(1f).testTag("sign_out_button")) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Sign Out")
                            }
                            OutlinedButton(
                                onClick = { showSettingsSheet = false; showDeleteAccountConfirm = true },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                modifier = Modifier.weight(1f).testTag("delete_account_button")
                            ) {
                                Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Delete")
                            }
                        }
                        HorizontalDivider()
                        val isCheckingUpdate = appUpdateState is AppUpdateState.Checking
                        val availableUpdate = (appUpdateState as? AppUpdateState.UpdateAvailable)?.info
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "App Version v$APP_VERSION (#${com.example.core.AppUpdateManager.currentVersionCode})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                when (val st = appUpdateState) {
                                    is AppUpdateState.UpdateAvailable -> {
                                        Text(
                                            text = "v${st.info.latestVersionName} (#${st.info.latestVersionCode}) available",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    is AppUpdateState.UpToDate -> {
                                        Text(
                                            text = "Up to date",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    is AppUpdateState.Error -> {
                                        Text(
                                            text = st.message,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    else -> Unit
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            withContext(Dispatchers.IO) {
                                                MediaUtils.clearBitmapCache()
                                                runCatching {
                                                    context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
                                                }
                                            }
                                            viewModel.showMessage("Temporary cache cleared.")
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("clear_cache_button")
                                ) {
                                    Icon(Icons.Default.CleaningServices, contentDescription = "Clear cache", modifier = Modifier.size(16.dp))
                                }
                                OutlinedButton(
                                    onClick = {
                                        showSettingsSheet = false
                                        viewModel.checkForUpdatesManually()
                                    },
                                    enabled = !isCheckingUpdate,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("check_update_button")
                                ) {
                                    if (isCheckingUpdate) {
                                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                                    } else {
                                        Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (isCheckingUpdate) "Checking..." else "Check Update",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showCreateCollectionDialog) {
        var folderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateCollectionDialog = false },
            title = { Text("Create Saved Collection") },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it.take(50) },
                    label = { Text("Collection Name") },
                    placeholder = { Text("e.g., Inspiration, Tutorials") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createCollection(folderName)
                        showCreateCollectionDialog = false
                    },
                    enabled = folderName.trim().isNotBlank()
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateCollectionDialog = false }) { Text("Cancel") } }
        )
    }

    if (showDeleteAccountConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountConfirm = false },
            title = { Text("Delete Account Permanently?") },
            text = { Text("Your profile data and Firebase authentication record will be deleted. This cannot be undone.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showDeleteAccountConfirm = false
                        viewModel.deleteAccount(onSignOut)
                    }
                ) { Text("Delete Account") }
            },
            dismissButton = { TextButton(onClick = { showDeleteAccountConfirm = false }) { Text("Cancel") } }
        )
    }

    if (appealReportId != null) {
        AlertDialog(
            onDismissRequest = { appealReportId = null },
            title = { Text("Submit Appeal") },
            text = {
                OutlinedTextField(
                    value = appealText,
                    onValueChange = { appealText = it.take(600) },
                    label = { Text("Explain your appeal") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.submitAppeal(appealReportId!!, appealText)
                        appealReportId = null
                        appealText = ""
                    },
                    enabled = appealText.trim().length >= 3
                ) { Text("Send Appeal") }
            },
            dismissButton = { TextButton(onClick = { appealReportId = null }) { Text("Cancel") } }
        )
    }

    val activeViewingGroup = viewingStoryAuthorId?.let { storyGroupsByAuthor[it] }
    if (activeViewingGroup != null) {
        MultiStoryViewerDialog(
            group = activeViewingGroup,
            currentUserId = viewModel.currentUserId,
            onViewed = { story -> viewModel.markStoryViewed(story) },
            onReact = { story, emoji -> viewModel.reactToStory(story, emoji) },
            onReplyMessage = { story ->
                viewingStoryAuthorId = null
                if (story.authorId != viewModel.currentUserId) {
                    viewModel.openPrivateChatWith(story.authorId, story.authorName, onOpenPrivateChat)
                }
            },
            onReplyInline = { story, text -> viewModel.replyToStoryInline(story, text) },
            onDelete = { story -> viewModel.deleteStory(story.id) },
            onDismiss = { viewingStoryAuthorId = null }
        )
    } else if (viewingStoryAuthorId != null) {
        LaunchedEffect(viewingStoryAuthorId) { viewingStoryAuthorId = null }
    }

    if (profile == null) {
        CircleLoadingState("Loading your profile...")
        return
    }

    val myVideos = remember(mySocialPosts) {
        mySocialPosts.filter { it.postType == "VIDEO" || it.postType == "SHORT_VIDEO" || !it.videoUrl.isNullOrBlank() }
    }
    val hasUpdateAvailable = appUpdateState is AppUpdateState.UpdateAvailable
    val myStoryGroup = storyGroupsByAuthor[viewModel.currentUserId]
    val hasMyActiveStory = myStoryGroup != null && myStoryGroup.stories.isNotEmpty()
    val hasMyUnseenStory = myStoryGroup?.hasUnseen == true
    val seenRingColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
    val neutralRingColor = MaterialTheme.colorScheme.outlineVariant
    val activeProfileRingBrush = remember(hasMyActiveStory, hasMyUnseenStory, seenRingColor, neutralRingColor) {
        when {
            hasMyActiveStory && hasMyUnseenStory -> StoryUnseenRingBrush
            hasMyActiveStory -> Brush.linearGradient(listOf(seenRingColor, seenRingColor))
            else -> Brush.linearGradient(listOf(neutralRingColor, neutralRingColor))
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Instagram-Style Top Bar: @username + Requests + Menu Drawer Trigger
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (profile.accountPrivate) {
                    Icon(
                        Icons.Default.Lock,
                        contentDescription = "Private account",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = "@${profile.username}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(8.dp))
                RolePill(profile.profileBadge)
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = {
                        socialGraphTab = if (incomingRequests.isNotEmpty()) 0 else 4
                        showSocialGraphSheet = true
                    },
                    modifier = Modifier.testTag("friends_sheet_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (incomingRequests.isNotEmpty()) {
                                Badge { Text("${incomingRequests.size}") }
                            }
                        }
                    ) {
                        Icon(Icons.Default.People, contentDescription = "Friends and requests")
                    }
                }
                IconButton(
                    onClick = { showProfileMenuSheet = true },
                    modifier = Modifier.testTag("profile_menu_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (hasUpdateAvailable) {
                                Badge(containerColor = MaterialTheme.colorScheme.primary)
                            }
                        }
                    ) {
                        Icon(Icons.Default.Menu, contentDescription = "Open profile menu")
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            // Instagram Header: Story-Ring Avatar + Horizontal Stats (Posts | Friends | Communities)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Circular Avatar with Live Story Ring (only active when user has <24h story) & Edit Badge
                    Box(
                        modifier = Modifier
                            .size(90.dp)
                            .testTag("profile_avatar_picker"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(88.dp)
                                .clip(CircleShape)
                                .border(
                                    width = if (hasMyActiveStory) 3.dp else 1.5.dp,
                                    brush = activeProfileRingBrush,
                                    shape = CircleShape
                                )
                                .clickable {
                                    if (hasMyActiveStory) {
                                        viewingStoryAuthorId = viewModel.currentUserId
                                    } else {
                                        avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    }
                                }
                                .padding(4.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface),
                            contentAlignment = Alignment.Center
                        ) {
                            UserAvatar(
                                displayName = profile.displayName,
                                avatarData = profile.avatarData,
                                size = 76.dp,
                                online = false,
                                profileFrame = profile.profileFrame
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            border = BorderStroke(2.dp, MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(28.dp)
                                .clickable {
                                    avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                                .testTag("profile_avatar_camera_badge")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.CameraAlt,
                                    contentDescription = "Change profile photo",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.width(16.dp))

                    // Horizontal Stats: Posts | Friends | Communities
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        InstagramStatColumn(
                            count = "${mySocialPosts.size}",
                            label = "Posts",
                            onClick = { selectedGridTab = 0 }
                        )
                        InstagramStatColumn(
                            count = "${friends.size}",
                            label = "Friends",
                            onClick = {
                                socialGraphTab = 1
                                showSocialGraphSheet = true
                            }
                        )
                        InstagramStatColumn(
                            count = "${memberships.size}",
                            label = "Communities",
                            onClick = { selectedGridTab = 2 }
                        )
                    }
                }

                // Name, Status Pills, Bio & Interests
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = profile.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (profile.deactivated) RolePill("DEACTIVATED")
                        when (adminAccessLevel) {
                            is AdminAccessLevel.OwnerSuperAdmin -> RolePill("FOUNDER")
                            is AdminAccessLevel.CoSuperAdmin -> RolePill("CO_ADMIN")
                            is AdminAccessLevel.AppController -> RolePill("CONTROLLER")
                            AdminAccessLevel.None -> Unit
                        }
                    }
                    Text(
                        text = profile.bio.ifBlank { "Tap Edit Profile to add your bio and interests." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (profile.bio.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                    )
                    if (profile.aboutText.isNotBlank()) {
                        Text(
                            text = profile.aboutText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (profile.interests.isNotEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            profile.interests.forEach { interest ->
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "#$interest",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Action Buttons Row: Edit Profile | Share Profile | Find Friends
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = { showCustomizeDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).height(40.dp).testTag("edit_profile_button")
                    ) {
                        Text("Edit Profile", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    }
                    FilledTonalButton(
                        onClick = {
                            val shareText = "Connect with ${profile.displayName} (@${profile.username}) on CIRCLE — Private Communities!"
                            clipboard.setText(AnnotatedString("@${profile.username}"))
                            runCatching {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "CIRCLE Profile")
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Profile"))
                            }.onFailure {
                                viewModel.showMessage("Copied @${profile.username} to clipboard!")
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).height(40.dp).testTag("share_profile_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share Profile", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                socialGraphTab = 4
                                showSocialGraphSheet = true
                            }
                            .testTag("profile_find_friends_quick_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.PersonAdd,
                                contentDescription = "Find friends",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Instagram-Style Icon TabRow: Grid (Posts) | Reels/Videos | Communities | Saved
            TabRow(
                selectedTabIndex = selectedGridTab,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(
                    selected = selectedGridTab == 0,
                    onClick = { selectedGridTab = 0 },
                    icon = { Icon(Icons.Default.GridOn, contentDescription = "Posts grid") },
                    modifier = Modifier.testTag("profile_tab_grid")
                )
                Tab(
                    selected = selectedGridTab == 1,
                    onClick = { selectedGridTab = 1 },
                    icon = { Icon(Icons.Default.PlayCircleOutline, contentDescription = "Videos grid") },
                    modifier = Modifier.testTag("profile_tab_videos")
                )
                Tab(
                    selected = selectedGridTab == 2,
                    onClick = { selectedGridTab = 2 },
                    icon = { Icon(Icons.Default.Groups, contentDescription = "Communities") },
                    modifier = Modifier.testTag("profile_tab_communities")
                )
                Tab(
                    selected = selectedGridTab == 3,
                    onClick = { selectedGridTab = 3 },
                    icon = { Icon(Icons.Default.BookmarkBorder, contentDescription = "Saved items") },
                    modifier = Modifier.testTag("profile_tab_saved")
                )
            }

            // Tab Content
            when (selectedGridTab) {
                0 -> InstagramMediaGrid(
                    posts = mySocialPosts,
                    emptyTitle = "No Posts Yet",
                    emptySubtitle = "Share photos, videos, or thoughts from the Create tab to build your profile grid.",
                    onSelectPost = { selectedPostPreview = it }
                )
                1 -> InstagramMediaGrid(
                    posts = myVideos,
                    emptyTitle = "No Videos Yet",
                    emptySubtitle = "Record or upload cloud videos & reels from Create Studio.",
                    onSelectPost = { selectedPostPreview = it }
                )
                2 -> {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (memberships.isEmpty()) {
                            Text(
                                "You haven't joined any communities yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 24.dp)
                            )
                        } else {
                            memberships.forEach { m ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenCommunity(m.communityId) }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Default.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                            }
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            m.communityName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        RolePill(m.role)
                                        Spacer(Modifier.width(4.dp))
                                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Saved & Collections (${savedPosts.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { showCreateCollectionDialog = true }) {
                                Icon(Icons.Default.CreateNewFolder, contentDescription = "New collection")
                            }
                        }
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = selectedCollectionId == null, onClick = { selectedCollectionId = null }, label = { Text("All Saved") })
                            collections.forEach { col ->
                                FilterChip(
                                    selected = selectedCollectionId == col.id,
                                    onClick = { selectedCollectionId = col.id },
                                    leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                    label = { Text(col.name) }
                                )
                            }
                        }
                        val displayedSaved = if (selectedCollectionId == null) savedPosts
                        else savedPosts.filter { it.collectionId == selectedCollectionId }
                        if (displayedSaved.isEmpty()) {
                            Text("No saved items in this folder yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            displayedSaved.forEach { sp ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { if (sp.communityId.isNotBlank()) onOpenCommunity(sp.communityId) }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${sp.authorName} · ${sp.communityName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            Text(sp.caption.ifBlank { sp.postType }, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                        if (collections.isNotEmpty() && sp.collectionId != collections.first().id) {
                                            TextButton(onClick = { viewModel.moveSavedToCollection(sp.id, collections.first().id) }) {
                                                Text("File", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (selectedCollectionId != null) {
                            TextButton(onClick = {
                                viewModel.deleteCollection(selectedCollectionId!!)
                                selectedCollectionId = null
                            }) {
                                Text("Delete Selected Collection", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            Text(
                text = "CIRCLE · v$APP_VERSION · Created by ABU HURAIRA KHAN",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun InstagramStatColumn(
    count: String,
    label: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = count,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun InstagramMediaGrid(
    posts: List<SocialPost>,
    emptyTitle: String,
    emptySubtitle: String,
    onSelectPost: (SocialPost) -> Unit
) {
    if (posts.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 42.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Default.GridOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(40.dp)
            )
            Text(emptyTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                emptySubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    val rows = remember(posts) { posts.chunked(3) }
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        rows.forEach { rowPosts ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                rowPosts.forEach { post ->
                    val isVideo = post.postType == "VIDEO" || post.postType == "SHORT_VIDEO" || !post.videoUrl.isNullOrBlank()
                    val hasImage = !post.mediaData.isNullOrBlank()
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { onSelectPost(post) }
                    ) {
                        if (hasImage) {
                            CircleMediaImage(
                                source = post.mediaData,
                                contentDescription = post.caption.ifBlank { "Profile post" },
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            // Stylized text / poll / file tile for non-image posts
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primaryContainer,
                                                MaterialTheme.colorScheme.secondaryContainer
                                            )
                                        )
                                    )
                                    .padding(8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    when {
                                        post.postType == "POLL" -> Icon(Icons.Default.Poll, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                        !post.fileUrl.isNullOrBlank() -> Icon(Icons.Default.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                    }
                                    Text(
                                        text = post.caption.ifBlank { post.pollQuestion ?: post.mediaFileName ?: post.postType },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                        if (isVideo) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.align(Alignment.TopEnd).padding(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Video", tint = Color.White, modifier = Modifier.size(13.dp))
                                    if (post.videoDurationSec > 0L) {
                                        Text(
                                            text = formatDuration(post.videoDurationSec),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                repeat(3 - rowPosts.size) {
                    Spacer(Modifier.weight(1f).aspectRatio(1f))
                }
            }
        }
    }
}

@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    highlight: Boolean = false,
    isDestructive: Boolean = false,
    testTagName: String? = null,
    onClick: () -> Unit
) {
    val contentTint = when {
        isDestructive -> MaterialTheme.colorScheme.error
        highlight -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp)
            .let { if (testTagName != null) it.testTag(testTagName) else it },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentTint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = contentTint
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun PrefToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTagName: String? = null
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (testTagName != null) Modifier.testTag(testTagName) else Modifier
        )
    }
}
