package com.example.ui.components

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.core.CloudStorageUploader
import com.example.core.MediaUtils
import com.example.data.model.PublicProfile
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldBright
import com.example.ui.theme.ClassicNavy
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LightCardGlass
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MidnightIndigo
import com.example.ui.theme.MidnightIndigoDeep
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.RoseQuartzBright
import com.example.ui.theme.RoyalEmerald
import com.example.ui.theme.RoyalEmeraldBright
import com.example.ui.theme.SlateCardGlass
import com.example.ui.theme.WarmEspresso
import com.google.firebase.Timestamp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun CircleAmbientBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val primary = MaterialTheme.colorScheme.primary
    val bgBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                ObsidianVoid,
                ObsidianBg,
                primary.copy(alpha = 0.08f).compositeOverSafe(ObsidianVoid)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                MaterialTheme.colorScheme.background,
                primary.copy(alpha = 0.04f).compositeOverSafe(MaterialTheme.colorScheme.background)
            )
        )
    }
    Box(modifier = modifier.background(bgBrush)) {
        content()
    }
}

private fun Color.compositeOverSafe(base: Color): Color {
    val a = this.alpha
    return Color(
        red = this.red * a + base.red * (1f - a),
        green = this.green * a + base.green * (1f - a),
        blue = this.blue * a + base.blue * (1f - a),
        alpha = 1f
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    borderWidth: Dp = 1.dp,
    cornerRadius: Dp = 22.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val container = if (isDark) SlateCardGlass else LightCardGlass
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = container),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 2.dp),
        border = BorderStroke(borderWidth, borderColor)
    ) {
        content()
    }
}

@Composable
fun CircleLogoMark(size: Dp = 44.dp) {
    Surface(
        modifier = Modifier.size(size),
        shape = CircleShape,
        color = Color.Transparent,
        shadowElevation = 4.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(ClassicNavy, MidnightIndigoDeep)
                    )
                )
                .border(1.dp, ChampagneGoldBright.copy(alpha = 0.55f), CircleShape)
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(size * 0.18f)) {
                val r = this.size.minDimension * 0.34f
                val stroke = Stroke(width = this.size.minDimension * 0.11f)
                drawCircle(
                    color = ChampagneGoldBright,
                    radius = r,
                    center = Offset(center.x - r * 0.42f, center.y),
                    style = stroke
                )
                drawCircle(
                    color = Color(0xFFF6F9FF),
                    radius = r,
                    center = Offset(center.x + r * 0.42f, center.y),
                    style = stroke
                )
            }
        }
    }
}

@Composable
fun rememberBase64Bitmap(base64: String?): Bitmap? {
    val isUrl = CloudStorageUploader.isCloudHttpUrl(base64)
    val state by produceState(
        initialValue = if (isUrl) null else MediaUtils.getCachedBase64Bitmap(base64),
        key1 = base64
    ) {
        if (base64.isNullOrBlank() || isUrl) {
            value = null
        } else if (value == null) {
            value = MediaUtils.decodeBase64BitmapAsync(base64)
        }
    }
    return state
}

/**
 * Unified image renderer that seamlessly loads both Cloud HTTPS URLs (via Coil)
 * and legacy Base64 images.
 */
@Composable
fun CircleMediaImage(
    source: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val clean = source?.trim().orEmpty()
    if (clean.isBlank()) return
    if (CloudStorageUploader.isCloudHttpUrl(clean)) {
        AsyncImage(
            model = clean,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        val bmp = rememberBase64Bitmap(clean)
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = modifier
            )
        }
    }
}

@Composable
fun FileAttachmentCard(
    fileUrl: String,
    fileName: String?,
    fileSizeKb: Long,
    modifier: Modifier = Modifier,
    onError: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val label = fileName?.takeIf { it.isNotBlank() } ?: "Cloud Attachment"
    val sizeText = when {
        fileSizeKb >= 1024L -> String.format(Locale.getDefault(), "%.1f MB", fileSizeKb / 1024.0)
        fileSizeKb > 0L -> "$fileSizeKb KB"
        else -> "Cloud File"
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .clickable {
                runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(fileUrl)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }.onFailure {
                    onError("Unable to open file link.")
                }
            }
            .testTag("file_attachment_card")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.AttachFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$sizeText · Tap to view / download",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = "Open file",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun UserProfilePreviewDialog(
    profile: PublicProfile,
    isFriend: Boolean,
    isFollowing: Boolean,
    isRequestPending: Boolean,
    onSendFriendRequest: () -> Unit,
    onToggleFollow: () -> Unit,
    onMessage: () -> Unit,
    onDismiss: () -> Unit,
    onReport: (() -> Unit)? = null,
    hasActiveStory: Boolean = false,
    hasUnseenStory: Boolean = false,
    onViewStory: (() -> Unit)? = null
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StoryAvatarWithRing(
                    displayName = profile.displayName,
                    avatarData = profile.avatarData,
                    size = 52.dp,
                    hasActiveStory = hasActiveStory,
                    hasUnseenStory = hasUnseenStory,
                    online = profile.isEffectivelyOnline(),
                    profileFrame = profile.profileFrame,
                    onClick = if (hasActiveStory && onViewStory != null) onViewStory else null
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(profile.displayName, style = MaterialTheme.typography.titleLarge)
                    val presence = profile.presenceSubtitle()
                    Text(
                        text = if (presence.isNotBlank()) "@${profile.username} · $presence" else "@${profile.username}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (hasActiveStory && onViewStory != null) {
                        Text(
                            text = if (hasUnseenStory) "Tap photo to view new Story" else "Tap photo to view Story",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RolePill(profile.profileBadge)
                    if (isFriend) RolePill("FRIENDS")
                }
                if (profile.bio.isNotBlank()) {
                    Text(profile.bio, style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text(
                        "CIRCLE community member.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(
                        "${profile.friendsCount} Friends",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "${profile.followersCount} Followers",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(2.dp))
                if (!isFriend) {
                    Button(
                        onClick = onSendFriendRequest,
                        enabled = !isRequestPending,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_preview_friend_request_btn")
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isRequestPending) "Friend Request Pending" else "Send Friend Request")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onToggleFollow,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isFollowing) "Following" else "Follow")
                    }
                    OutlinedButton(
                        onClick = onMessage,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Message")
                    }
                }
                if (onReport != null) {
                    TextButton(
                        onClick = onReport,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_preview_report_btn")
                    ) {
                        Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Report User")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun UserAvatar(
    displayName: String,
    avatarData: String? = null,
    size: Dp = 42.dp,
    online: Boolean = false,
    profileFrame: String = "NONE"
) {
    val isHttpAvatar = CloudStorageUploader.isCloudHttpUrl(avatarData)
    val bmp = rememberBase64Bitmap(avatarData)
    val initials = remember(displayName) {
        displayName.trim().split(" ").filter { it.isNotBlank() }.take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }.ifBlank { "C" }
    }

    val frameBrush: Brush? = when (profileFrame) {
        "GOLD_RING" -> Brush.linearGradient(listOf(ChampagneGold, ChampagneGoldBright, ChampagneGold))
        "AURORA_HALO" -> Brush.linearGradient(listOf(MidnightIndigo, RoyalEmeraldBright, RoseQuartzBright))
        "ROYAL_CREST" -> Brush.linearGradient(listOf(RoyalEmeraldBright, ChampagneGoldBright))
        else -> null
    }
    val framePadding = if (frameBrush != null) 2.5.dp else 0.dp

    Box(
        modifier = Modifier
            .size(size)
            .then(
                if (frameBrush != null) {
                    Modifier
                        .clip(CircleShape)
                        .border(2.2.dp, frameBrush, CircleShape)
                        .padding(framePadding)
                } else Modifier
            )
    ) {
        if (isHttpAvatar) {
            AsyncImage(
                model = avatarData,
                contentDescription = "$displayName avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            )
        } else if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "$displayName avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (online) {
            Box(
                modifier = Modifier
                    .size(size * 0.27f)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(EmeraldSuccess)
                    .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
            )
        }
    }
}

data class CircleGlassNavDestination(
    val route: String,
    val baseRoute: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
    val isCreateCenter: Boolean = false
)

val CircleV2BottomDestinations = listOf(
    CircleGlassNavDestination("home", "home", "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    CircleGlassNavDestination("videos", "videos", "Videos", Icons.Filled.PlayCircle, Icons.Outlined.PlayCircleOutline, "nav_videos"),
    CircleGlassNavDestination("create?mode=0", "create", "Create", Icons.Filled.Add, Icons.Filled.Add, "nav_create", isCreateCenter = true),
    CircleGlassNavDestination("messages", "messages", "Messenger", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_messages"),
    CircleGlassNavDestination("profile", "profile", "Profile", Icons.Filled.Person, Icons.Outlined.PersonOutline, "nav_profile")
)

@Composable
fun CircleGlassBottomBar(
    currentRoute: String,
    unreadMessages: Int,
    pendingFriendRequests: Int,
    onNavigate: (String) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val barBg = if (isDark) Color(0xEB0E1525) else Color(0xF5FFFFFF)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = barBg,
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            CircleV2BottomDestinations.forEach { dest ->
                val selected = currentRoute == dest.baseRoute || currentRoute.startsWith("${dest.baseRoute}?")
                val badgeCount = when (dest.baseRoute) {
                    "messages" -> unreadMessages
                    "profile" -> pendingFriendRequests
                    else -> 0
                }
                if (dest.isCreateCenter) {
                    Box(
                        modifier = Modifier
                            .offset(y = (-6).dp)
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.secondary
                                    )
                                )
                            )
                            .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                            .clickable { onNavigate(dest.route) }
                            .testTag(dest.testTag),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Create post, video, poll or community",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onNavigate(dest.route) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag(dest.testTag),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        BadgedBox(
                            badge = {
                                if (badgeCount > 0) {
                                    Badge(containerColor = CrimsonError) {
                                        Text(
                                            text = if (badgeCount > 9) "9+" else "$badgeCount",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = dest.label,
                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RolePill(label: String) {
    val upper = label.uppercase()
    val (bg, fg) = when (upper) {
        "OWNER", "FOUNDER" -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
        "ADMIN", "CO_ADMIN", "CREATOR" -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        "MODERATOR", "VERIFIED" -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        "PUBLIC", "ACTIVE", "RESOLVED" -> Color(0xFF1A4331) to Color(0xFF7BE8B4)
        "PRIVATE" -> Color(0xFF282040) to Color(0xFFCBB6FF)
        "FRIENDS" -> Color(0xFF1D334D) to Color(0xFF9AC9FF)
        "SUSPENDED", "PENDING", "ADMIN_ONLY" -> Color(0xFF473712) to Color(0xFFFFDE8A)
        "BANNED", "MUTED" -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(color = bg, shape = RoundedCornerShape(8.dp)) {
        Text(
            text = label.replace("_", " "),
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun CommunityCoverBanner(
    coverPreset: String,
    coverData: String?,
    modifier: Modifier = Modifier
) {
    val isHttp = CloudStorageUploader.isCloudHttpUrl(coverData)
    val bmp = rememberBase64Bitmap(coverData)
    if (isHttp) {
        AsyncImage(
            model = coverData,
            contentDescription = "Community cover",
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = "Community cover",
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else if (coverPreset == "CLASSIC") {
        Image(
            painter = painterResource(id = R.drawable.community_cover_classic_1795355987732),
            contentDescription = "Classic community cover",
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        val colors = when (coverPreset) {
            "EMERALD" -> listOf(RoyalEmerald, Color(0xFF287563))
            "ESPRESSO" -> listOf(WarmEspresso, Color(0xFF7A4E3B))
            else -> listOf(ClassicNavy, Color(0xFF335280))
        }
        Box(modifier = modifier.background(Brush.linearGradient(colors)))
    }
}

@Composable
fun ProfileThemeBanner(
    themeKey: String,
    coverData: String?,
    modifier: Modifier = Modifier
) {
    val isHttp = CloudStorageUploader.isCloudHttpUrl(coverData)
    val bmp = rememberBase64Bitmap(coverData)
    if (isHttp) {
        AsyncImage(
            model = coverData,
            contentDescription = "Profile cover",
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = "Profile cover",
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        val colors = when (themeKey) {
            "MIDNIGHT_AURORA" -> listOf(Color(0xFF141E42), Color(0xFF2B4C8C), Color(0xFF1A5A52))
            "CHAMPAGNE_NOIR" -> listOf(Color(0xFF18140F), Color(0xFF5A421C), Color(0xFF2A2116))
            "EMERALD_SILK" -> listOf(Color(0xFF0C2620), Color(0xFF186352), Color(0xFF0F3B33))
            "ROSE_VELVET" -> listOf(Color(0xFF2B1020), Color(0xFF7D2E55), Color(0xFF3A1830))
            else -> listOf(Color(0xFF0D1426), Color(0xFF23325C), Color(0xFF151E34))
        }
        Box(modifier = modifier.background(Brush.linearGradient(colors)))
    }
}

@Composable
fun CircleLoadingState(message: String = "Loading...") {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 42.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CircularProgressIndicator(strokeWidth = 2.5.dp)
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun CircleErrorCard(message: String, onRetry: (() -> Unit)? = null) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                Spacer(Modifier.width(8.dp))
                Text("Unable to complete request", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onErrorContainer)
            }
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
            if (onRetry != null) {
                OutlinedButton(onClick = onRetry) { Text("Try Again") }
            }
        }
    }
}

@Composable
fun CircleEmptyState(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                Icons.Default.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(34.dp)
            )
            Text(title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                Button(onClick = onAction) { Text(actionLabel) }
            }
        }
    }
}

private val ReportReasonPresets = listOf(
    "Spam",
    "Harassment",
    "Fake Account",
    "Inappropriate Media",
    "Scam / Phishing",
    "Other"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportContentDialog(
    targetLabel: String,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var selectedCategory by remember { mutableStateOf(ReportReasonPresets.first()) }
    var extraDetails by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Flag,
                contentDescription = "Report",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = "Report $targetLabel",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Choose a reason below. Reports are sent directly to the CIRCLE Super Admin safety queue.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReportReasonPresets.forEach { preset ->
                        FilterChip(
                            selected = selectedCategory == preset,
                            onClick = { selectedCategory = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.testTag("report_reason_${preset.lowercase().replace(" ", "_")}")
                        )
                    }
                }
                OutlinedTextField(
                    value = extraDetails,
                    onValueChange = { extraDetails = it.take(320) },
                    label = { Text("Additional details (optional)") },
                    placeholder = { Text("Add context to help moderators review faster...") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("report_details_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val details = extraDetails.trim()
                    val combined = if (details.isNotBlank()) "[$selectedCategory] $details" else selectedCategory
                    onSubmit(combined)
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("report_submit_button")
            ) {
                Text("Submit Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatAttachmentSheet(
    onDismiss: () -> Unit,
    onTakePhoto: () -> Unit,
    onRecordVideo: () -> Unit,
    onPickGalleryPhoto: () -> Unit,
    onPickGalleryVideo: () -> Unit,
    onPickDocument: () -> Unit,
    onPasteVideoLink: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Share Attachment",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                AttachmentTile(
                    icon = Icons.Default.CameraAlt,
                    label = "Camera Photo",
                    containerColor = Color(0xFF1976D2),
                    testTagName = "attach_camera_photo",
                    onClick = {
                        onDismiss()
                        onTakePhoto()
                    }
                )
                AttachmentTile(
                    icon = Icons.Default.Videocam,
                    label = "Record Video",
                    containerColor = Color(0xFFD81B60),
                    testTagName = "attach_camera_video",
                    onClick = {
                        onDismiss()
                        onRecordVideo()
                    }
                )
                AttachmentTile(
                    icon = Icons.Default.PhotoLibrary,
                    label = "Gallery Photo",
                    containerColor = Color(0xFF7B1FA2),
                    testTagName = "attach_gallery_photo",
                    onClick = {
                        onDismiss()
                        onPickGalleryPhoto()
                    }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                AttachmentTile(
                    icon = Icons.Default.PlayCircle,
                    label = "Gallery Video",
                    containerColor = Color(0xFFF57C00),
                    testTagName = "attach_gallery_video",
                    onClick = {
                        onDismiss()
                        onPickGalleryVideo()
                    }
                )
                AttachmentTile(
                    icon = Icons.Default.Description,
                    label = "Document / File",
                    containerColor = Color(0xFF00796B),
                    testTagName = "attach_document_file",
                    onClick = {
                        onDismiss()
                        onPickDocument()
                    }
                )
                AttachmentTile(
                    icon = Icons.Default.Link,
                    label = "Video URL",
                    containerColor = Color(0xFF455A64),
                    testTagName = "attach_video_url",
                    onClick = {
                        onDismiss()
                        onPasteVideoLink()
                    }
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun AttachmentTile(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    testTagName: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(96.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag(testTagName),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = containerColor,
            modifier = Modifier.size(54.dp),
            shadowElevation = 3.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun FullScreenCloudMediaDialog(
    mediaSource: String,
    caption: String,
    sizeInfo: String,
    onDismiss: () -> Unit,
    onDownloadSuccess: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isHttp = CloudStorageUploader.isCloudHttpUrl(mediaSource)
    val legacyBitmap = rememberBase64Bitmap(mediaSource)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
            Box(modifier = Modifier.fillMaxSize()) {
                CircleMediaImage(
                    source = mediaSource,
                    contentDescription = "Full screen media",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(vertical = 70.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close viewer", tint = Color.White)
                    }
                    IconButton(onClick = {
                        if (isHttp) {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(mediaSource)).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                )
                            }.onFailure { onDownloadSuccess("Unable to open cloud photo.") }
                        } else if (legacyBitmap != null) {
                            scope.launch {
                                MediaUtils.saveBitmapToGallery(context, legacyBitmap, "CIRCLE_MEDIA")
                                    .onSuccess { onDownloadSuccess("Saved $it to Pictures/Circle") }
                                    .onFailure { onDownloadSuccess("Save failed: ${it.localizedMessage}") }
                            }
                        }
                    }) {
                        Icon(Icons.Default.Download, contentDescription = "Download photo", tint = Color.White)
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomStart)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(16.dp)
                ) {
                    if (caption.isNotBlank()) {
                        Text(caption, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        Spacer(Modifier.height(4.dp))
                    }
                    Text(sizeInfo, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
                }
            }
        }
    }
}

@Composable
fun FullScreenMediaViewerDialog(
    bitmap: Bitmap,
    caption: String,
    sizeInfo: String,
    onDismiss: () -> Unit,
    onDownloadSuccess: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
            Box(modifier = Modifier.fillMaxSize()) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Full screen media",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(vertical = 70.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close viewer", tint = Color.White)
                    }
                    IconButton(onClick = {
                        scope.launch {
                            MediaUtils.saveBitmapToGallery(context, bitmap, "CIRCLE_MEDIA")
                                .onSuccess { onDownloadSuccess("Saved $it to Pictures/Circle") }
                                .onFailure { onDownloadSuccess("Save failed: ${it.localizedMessage}") }
                        }
                    }) {
                        Icon(Icons.Default.Download, contentDescription = "Download photo", tint = Color.White)
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomStart)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(16.dp)
                ) {
                    if (caption.isNotBlank()) {
                        Text(caption, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        Spacer(Modifier.height(4.dp))
                    }
                    Text(sizeInfo, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
                }
            }
        }
    }
}

@Composable
fun NativeVideoPlayerDialog(
    videoUrl: String?,
    thumbnailBase64: String?,
    caption: String,
    initialPositionMs: Long = 0L,
    onDismiss: () -> Unit
) {
    CircleFullscreenVideoDialog(
        videoUrl = videoUrl,
        thumbnailBase64 = thumbnailBase64,
        caption = caption,
        initialPositionMs = initialPositionMs,
        onDismiss = onDismiss
    )
}

fun formatDuration(seconds: Long): String {
    val s = seconds.coerceAtLeast(0L)
    val mins = s / 60
    val rem = s % 60
    return String.format(Locale.getDefault(), "%d:%02d", mins, rem)
}

fun formatTimestampShort(ts: Timestamp?): String {
    if (ts == null) return "Just now"
    val fmt = SimpleDateFormat("MMM d · h:mm a", Locale.getDefault())
    return fmt.format(ts.toDate())
}

fun formatChatListTime(ts: Timestamp?): String {
    if (ts == null) return ""
    val nowMs = System.currentTimeMillis()
    val date = ts.toDate()
    val diffHours = (nowMs - date.time) / (1000L * 60L * 60L)
    return when {
        diffHours < 20L -> SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
        diffHours < 44L -> "Yesterday"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(date)
    }
}
