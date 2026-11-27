package com.example.ui.profile

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AppUpdateState
import com.example.core.CircleNotificationManager
import com.example.core.MediaUtils
import com.example.core.ThemePreferenceState
import com.example.data.model.ProfileBadges
import com.example.data.model.ProfileFrames
import com.example.data.model.ProfileThemes
import com.example.data.model.UiState
import com.example.ui.components.CircleLoadingState
import com.example.ui.components.GlassCard
import com.example.ui.components.ProfileThemeBanner
import com.example.ui.components.RolePill
import com.example.ui.components.UserAvatar
import com.example.ui.components.rememberBase64Bitmap
import com.example.ui.theme.CircleThemeAccent
import com.example.ui.theme.ClassicNavy
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.APP_VERSION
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
    val followersState by viewModel.followersState.collectAsStateWithLifecycle()
    val followingState by viewModel.followingState.collectAsStateWithLifecycle()
    val profilesState by viewModel.discoverableProfilesState.collectAsStateWithLifecycle()
    val appUpdateState by viewModel.appUpdateState.collectAsStateWithLifecycle()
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
    val incomingRequests = (incomingReqState as? UiState.Success)?.data ?: emptyList()
    val followers = (followersState as? UiState.Success)?.data ?: emptyList()
    val following = (followingState as? UiState.Success)?.data ?: emptyList()
    val discoverProfiles = (profilesState as? UiState.Success)?.data ?: emptyList()

    var selectedContentTab by remember { mutableIntStateOf(0) } // 0 Posts, 1 Videos, 2 Photos, 3 Shared, 4 Communities
    var selectedCollectionId by remember { mutableStateOf<String?>(null) }

    var showCustomizeDialog by remember { mutableStateOf(false) }
    var showSocialGraphSheet by remember { mutableStateOf(false) }
    var socialGraphTab by remember { mutableIntStateOf(0) } // 0 Requests, 1 Friends, 2 Followers, 3 Following, 4 Discover
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showCreateCollectionDialog by remember { mutableStateOf(false) }
    var showDeleteAccountConfirm by remember { mutableStateOf(false) }
    var appealReportId by remember { mutableStateOf<String?>(null) }
    var appealText by remember { mutableStateOf("") }

    val profile = (profileState as? UiState.Success)?.data

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && profile != null) {
            scope.launch {
                val res = MediaUtils.compressUriToBase64(context, uri, maxDimension = 512, maxChars = 200_000)
                if (res != null) {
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
                        avatarData = res.base64
                    )
                }
            }
        }
    }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && profile != null) {
            scope.launch {
                val res = MediaUtils.compressUriToBase64(context, uri, maxDimension = 1080, maxChars = 300_000)
                if (res != null) {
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
                        coverData = res.base64
                    )
                }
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
            title = { Text("Customize Profile (Live Preview)") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Live Preview Banner Card
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.fillMaxWidth().height(112.dp)) {
                            ProfileThemeBanner(selectedTheme, profile.coverData, Modifier.fillMaxSize())
                            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
                            Row(
                                modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(displayName, profile.avatarData, size = 50.dp, online = true, profileFrame = selectedFrame)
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

    // FRIENDS & FOLLOWING SHEET
    if (showSocialGraphSheet) {
        val friendUids = friends.map { it.friendUid }.toSet()
        val followingUids = following.map { it.userId }.toSet()
        ModalBottomSheet(onDismissRequest = { showSocialGraphSheet = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                Text("Friends & Following", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(8.dp))
                ScrollableTabRow(selectedTabIndex = socialGraphTab, edgePadding = 0.dp) {
                    Tab(selected = socialGraphTab == 0, onClick = { socialGraphTab = 0 }, text = { Text("Requests (${incomingRequests.size})") })
                    Tab(selected = socialGraphTab == 1, onClick = { socialGraphTab = 1 }, text = { Text("Friends (${friends.size})") })
                    Tab(selected = socialGraphTab == 2, onClick = { socialGraphTab = 2 }, text = { Text("Followers (${followers.size})") })
                    Tab(selected = socialGraphTab == 3, onClick = { socialGraphTab = 3 }, text = { Text("Following (${following.size})") })
                    Tab(selected = socialGraphTab == 4, onClick = { socialGraphTab = 4 }, text = { Text("Suggested") })
                }
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    when (socialGraphTab) {
                        0 -> {
                            if (incomingRequests.isEmpty()) {
                                item { Text("No pending friend requests.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            } else {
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
                        1 -> {
                            if (friends.isEmpty()) {
                                item { Text("No friends added yet. Explore Suggested people to connect!", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            } else {
                                items(friends, key = { it.friendUid }) { f ->
                                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            UserAvatar(f.displayName, f.avatarData, size = 40.dp)
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(f.displayName, style = MaterialTheme.typography.titleSmall)
                                                Text("@${f.username}", style = MaterialTheme.typography.labelSmall)
                                            }
                                            OutlinedButton(onClick = {
                                                showSocialGraphSheet = false
                                                viewModel.openPrivateChatWith(f.friendUid, f.displayName, onOpenPrivateChat)
                                            }) { Text("Chat") }
                                            IconButton(onClick = { viewModel.removeFriend(f.friendUid, f.displayName) }) {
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
                                items(followers, key = { it.userId }) { f ->
                                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            UserAvatar(f.displayName, f.avatarData, size = 40.dp)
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
                                items(following, key = { it.userId }) { f ->
                                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            UserAvatar(f.displayName, f.avatarData, size = 40.dp)
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(f.displayName, style = MaterialTheme.typography.titleSmall)
                                                Text("@${f.username}", style = MaterialTheme.typography.labelSmall)
                                            }
                                            OutlinedButton(onClick = { viewModel.unfollowUser(f.userId) }) { Text("Unfollow") }
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            val suggested = discoverProfiles.filter { !friendUids.contains(it.userId) }
                            if (suggested.isEmpty()) {
                                item { Text("No new suggested profiles yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            } else {
                                items(suggested, key = { it.userId }) { p ->
                                    val isFollowing = followingUids.contains(p.userId)
                                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            UserAvatar(p.displayName, p.avatarData, size = 40.dp, online = p.online)
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(p.displayName, style = MaterialTheme.typography.titleSmall)
                                                Text("@${p.username}", style = MaterialTheme.typography.labelSmall)
                                            }
                                            IconButton(onClick = { viewModel.sendFriendRequest(p) }) {
                                                Icon(Icons.Default.PersonAdd, contentDescription = "Add Friend", tint = MaterialTheme.colorScheme.primary)
                                            }
                                            OutlinedButton(onClick = {
                                                if (isFollowing) viewModel.unfollowUser(p.userId) else viewModel.followUser(p)
                                            }) { Text(if (isFollowing) "Following" else "Follow") }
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

    // ORGANIZED SETTINGS SHEET
    if (showSettingsSheet && profile != null) {
        var privAccount by remember(profile) { mutableStateOf(profile.accountPrivate) }
        var showOnline by remember(profile) { mutableStateOf(profile.showOnlineStatus) }
        var showReadReceipts by remember(profile) { mutableStateOf(profile.showReadReceipts) }
        var whoFriendReq by remember(profile) { mutableStateOf(profile.whoCanFriendRequest) }
        var whoFollow by remember(profile) { mutableStateOf(profile.whoCanFollow) }
        var whoSeeFriends by remember(profile) { mutableStateOf(profile.whoCanSeeFriends) }
        var whoMessage by remember(profile) { mutableStateOf(profile.whoCanMessage) }

        ModalBottomSheet(onDismissRequest = { showSettingsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Settings & Privacy", style = MaterialTheme.typography.headlineMedium)

                // Appearance
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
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

                // Privacy Controls
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Privacy Controls", style = MaterialTheme.typography.titleMedium)
                        PrefToggleRow("Private Account", privAccount, { privAccount = it })
                        PrefToggleRow("Show Online Status", showOnline, { showOnline = it })
                        PrefToggleRow("Show Read Receipts", showReadReceipts, { showReadReceipts = it })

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
                        Button(
                            onClick = {
                                viewModel.updatePrivacySettings(privAccount, showOnline, showReadReceipts, whoFriendReq, whoFollow, whoSeeFriends, whoMessage)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Save Privacy Controls") }
                    }
                }

                // Granular Push Notifications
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

                // Content & Safety
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Content, Security & Safety", style = MaterialTheme.typography.titleMedium)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                            Text("Google Identity + Zero-Trust Firestore Active", style = MaterialTheme.typography.bodySmall)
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

                // Account Management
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
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "App Version v$APP_VERSION",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (availableUpdate != null) {
                                        Text(
                                            text = "v${availableUpdate.latestVersionName} available",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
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
                                        Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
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
                                            CircularProgressIndicator(
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(14.dp)
                                            )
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
                }

                Spacer(Modifier.height(24.dp))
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

    if (profile == null) {
        CircleLoadingState("Loading your profile...")
        return
    }

    val myVideos = remember(mySocialPosts) { mySocialPosts.filter { it.postType == "VIDEO" || it.postType == "SHORT_VIDEO" } }
    val myPhotos = remember(mySocialPosts) { mySocialPosts.filter { it.postType == "PHOTO" || it.postType == "AI_ART" } }
    val myShared = remember(mySocialPosts) { mySocialPosts.filter { it.postType == "SHARED" } }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        // Customizable Cover & Avatar Header
        Box(modifier = Modifier.fillMaxWidth().height(190.dp)) {
            ProfileThemeBanner(profile.profileTheme, profile.coverData, Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.34f)))

            Row(
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Cover", style = MaterialTheme.typography.labelSmall)
                }
                IconButton(
                    onClick = { showSettingsSheet = true },
                    modifier = Modifier.testTag("open_settings_button")
                ) {
                    Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White)
                }
            }

            Row(
                modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.clickable { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                    UserAvatar(
                        displayName = profile.displayName,
                        avatarData = profile.avatarData,
                        size = 74.dp,
                        online = profile.showOnlineStatus,
                        profileFrame = profile.profileFrame
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(profile.displayName, style = MaterialTheme.typography.headlineMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        RolePill(profile.profileBadge)
                    }
                    Text("@${profile.username}", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
                }
            }
        }

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // Super Admin Control Card (Server-Verified Only)
            if (isSuperAdmin) {
                Card(
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenSuperAdmin).testTag("open_super_admin_dashboard"),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = ClassicNavy),
                    border = BorderStroke(1.dp, Color(0xFFD6B26B))
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = Color(0xFFD6B26B), modifier = Modifier.size(34.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("SUPER ADMIN CONTROL", style = MaterialTheme.typography.titleMedium, color = Color(0xFFF6ECDA))
                            Text("ABU HURAIRA KHAN · Global Users, Communities, Moderation & Audit Log", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.82f))
                        }
                    }
                }
            }

            // Stats Row (Friends, Followers, Following, Posts, Videos)
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ProfileStatCell("${friends.size}", "Friends") { socialGraphTab = 1; showSocialGraphSheet = true }
                    ProfileStatCell("${followers.size}", "Followers") { socialGraphTab = 2; showSocialGraphSheet = true }
                    ProfileStatCell("${following.size}", "Following") { socialGraphTab = 3; showSocialGraphSheet = true }
                    ProfileStatCell("${mySocialPosts.size}", "Posts") { selectedContentTab = 0 }
                    ProfileStatCell("${myVideos.size}", "Videos") { selectedContentTab = 1 }
                }
            }

            // Quick Actions: Customize Profile | Friends & Requests | Settings
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { showCustomizeDialog = true },
                    modifier = Modifier.weight(1f).testTag("edit_profile_button")
                ) {
                    Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Customize", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = { socialGraphTab = if (incomingRequests.isNotEmpty()) 0 else 1; showSocialGraphSheet = true },
                    modifier = Modifier.weight(1f).testTag("friends_sheet_button")
                ) {
                    Icon(Icons.Default.People, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (incomingRequests.isNotEmpty()) "Requests (${incomingRequests.size})" else "Friends",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            // Bio, About & Interests Card
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RolePill(profile.status)
                        if (profile.accountPrivate) RolePill("PRIVATE ACCOUNT")
                        if (profile.deactivated) RolePill("DEACTIVATED")
                    }
                    Text(profile.bio.ifBlank { "Tap Customize to add your bio, theme, frame, and interests." }, style = MaterialTheme.typography.bodyMedium)
                    if (profile.aboutText.isNotBlank()) {
                        Text(profile.aboutText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (profile.interests.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            profile.interests.forEach { interest ->
                                Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f), shape = RoundedCornerShape(8.dp)) {
                                    Text(interest, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                }
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("UID: ${profile.userId.take(16)}...", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFamily, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        IconButton(onClick = {
                            clipboard.setText(AnnotatedString(profile.userId))
                            viewModel.showMessage("User UID copied!")
                        }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy UID", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // 5 Content Tabs: Posts | Videos | Photos | Shared | Communities
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(bottom = 14.dp)) {
                    ScrollableTabRow(selectedTabIndex = selectedContentTab, edgePadding = 8.dp, containerColor = Color.Transparent) {
                        Tab(selected = selectedContentTab == 0, onClick = { selectedContentTab = 0 }, text = { Text("Posts (${mySocialPosts.size})") })
                        Tab(selected = selectedContentTab == 1, onClick = { selectedContentTab = 1 }, text = { Text("Videos (${myVideos.size})") })
                        Tab(selected = selectedContentTab == 2, onClick = { selectedContentTab = 2 }, text = { Text("Photos (${myPhotos.size})") })
                        Tab(selected = selectedContentTab == 3, onClick = { selectedContentTab = 3 }, text = { Text("Shared (${myShared.size})") })
                        Tab(selected = selectedContentTab == 4, onClick = { selectedContentTab = 4 }, text = { Text("Communities (${memberships.size})") })
                    }
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        when (selectedContentTab) {
                            0 -> ProfilePostSummaryList(mySocialPosts, "No posts yet. Tap + to share your first post!")
                            1 -> ProfilePostSummaryList(myVideos, "No videos uploaded yet.")
                            2 -> ProfilePostSummaryList(myPhotos, "No photos or AI art yet.")
                            3 -> ProfilePostSummaryList(myShared, "No shared posts yet.")
                            else -> {
                                if (memberships.isEmpty()) {
                                    Text("You haven't joined any communities yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    memberships.forEach { m ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().clickable { onOpenCommunity(m.communityId) }.padding(vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(m.communityName, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                            RolePill(m.role)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Saved Content & Collections
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Saved & Collections (${savedPosts.size})", style = MaterialTheme.typography.titleMedium)
                        }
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
                        displayedSaved.take(8).forEach { sp ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { if (sp.communityId.isNotBlank()) onOpenCommunity(sp.communityId) }
                                    .padding(vertical = 4.dp),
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

            Spacer(Modifier.height(8.dp))
            Text(
                text = "CIRCLE V2 · Created by ABU HURAIRA KHAN",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun ProfileStatCell(value: String, label: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ProfilePostSummaryList(posts: List<com.example.data.model.SocialPost>, emptyMsg: String) {
    if (posts.isEmpty()) {
        Text(emptyMsg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else {
        posts.take(8).forEach { p ->
            val bmp = rememberBase64Bitmap(p.mediaData)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Post thumbnail",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            RolePill(p.postType)
                            RolePill(p.audience)
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(p.caption.ifBlank { p.pollQuestion ?: "Media" }, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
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
