package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.CircleMusicPlayer
import com.example.data.model.StoryItem
import com.example.data.model.UserStoryGroup
import com.example.data.model.isActiveAt
import com.example.ui.theme.ChampagneGoldBright
import com.example.ui.theme.EmeraldSuccess
import kotlinx.coroutines.delay

val StoryUnseenRingBrush: Brush = Brush.sweepGradient(
    listOf(
        Color(0xFFF58529),
        Color(0xFFDD2A7B),
        Color(0xFF8134AF),
        Color(0xFF515BD4),
        Color(0xFFF58529)
    )
)

private val StoryCloseFriendsRingBrush: Brush = Brush.linearGradient(
    listOf(Color(0xFF22C55E), Color(0xFF10B981))
)

/**
 * Wraps [UserAvatar] with an active Story ring driven strictly by live fetched active stories.
 * - Colored gradient ring when [hasActiveStory] && [hasUnseenStory].
 * - Muted neutral ring when [hasActiveStory] && all stories from this user are seen.
 * - No ring when [hasActiveStory] is false.
 */
@Composable
fun StoryAvatarWithRing(
    displayName: String,
    avatarData: String?,
    size: Dp,
    hasActiveStory: Boolean,
    hasUnseenStory: Boolean,
    online: Boolean = false,
    profileFrame: String = "NONE",
    ringWidth: Dp = 2.5.dp,
    ringPadding: Dp = 2.5.dp,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val seenColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
    val seenBrush = remember(seenColor) {
        Brush.linearGradient(listOf(seenColor, seenColor))
    }
    val clickModifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    if (hasActiveStory) {
        val outerSize = size + (ringWidth + ringPadding) * 2
        Box(
            modifier = modifier
                .size(outerSize)
                .clip(CircleShape)
                .border(
                    width = ringWidth,
                    brush = if (hasUnseenStory) StoryUnseenRingBrush else seenBrush,
                    shape = CircleShape
                )
                .then(clickModifier)
                .padding(ringWidth + ringPadding),
            contentAlignment = Alignment.Center
        ) {
            UserAvatar(
                displayName = displayName,
                avatarData = avatarData,
                size = size,
                online = online,
                profileFrame = profileFrame
            )
        }
    } else {
        Box(
            modifier = modifier.then(clickModifier),
            contentAlignment = Alignment.Center
        ) {
            UserAvatar(
                displayName = displayName,
                avatarData = avatarData,
                size = size,
                online = online,
                profileFrame = profileFrame
            )
        }
    }
}

/**
 * Full-screen Instagram-inspired Multi-Story Viewer:
 * - Animated auto-advancing segmented progress bar (pauseable + tap left/right navigation)
 * - Synchronized royalty-free music playback & Music Sticker Pill
 * - Toggleable emoji reactions (tap active reaction again to remove; tap new emoji to switch)
 * - Owner Viewers & Reactions detail sheet showing viewer names and who reacted with which emoji
 * - Inline Story Reply input sending DM + STORY_REPLY notification directly from the viewer
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiStoryViewerDialog(
    group: UserStoryGroup,
    currentUserId: String,
    onViewed: (StoryItem) -> Unit,
    onReact: (StoryItem, String) -> Unit,
    onReplyMessage: (StoryItem) -> Unit,
    onReplyInline: ((StoryItem, String) -> Unit)? = null,
    onDelete: (StoryItem) -> Unit,
    onAddStory: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activeStories = remember(group.stories) {
        val nowSec = System.currentTimeMillis() / 1000L
        group.stories.filter { it.isActiveAt(nowSec) }
    }

    if (activeStories.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    val initialUnseenIndex = remember(group.authorId) {
        val idx = activeStories.indexOfFirst { !it.viewerUids.contains(currentUserId) }
        if (idx >= 0) idx else 0
    }
    var currentIndex by remember(group.authorId) { mutableIntStateOf(initialUnseenIndex) }
    val safeIndex = currentIndex.coerceIn(0, activeStories.lastIndex)
    val story = activeStories[safeIndex]

    var isPaused by remember { mutableStateOf(false) }
    var isMusicMuted by remember { mutableStateOf(false) }
    var showInsightsSheet by remember { mutableStateOf(false) }
    var inlineReplyText by remember(story.id) { mutableStateOf("") }
    var segmentProgress by remember(story.id) { mutableFloatStateOf(0f) }

    val hasImageMedia = !story.mediaData.isNullOrBlank()
    val isVideoStory = story.mediaType == "VIDEO" || !story.videoUrl.isNullOrBlank()
    val isMine = story.authorId == currentUserId

    LaunchedEffect(story.id) {
        onViewed(story)
    }

    // Synchronized Royalty-Free Music Playback for Stories with soundtracks
    LaunchedEffect(story.id, story.musicTrackId, story.musicStartSec, story.musicClipDurationSec) {
        if (!story.musicTrackId.isNullOrBlank()) {
            CircleMusicPlayer.playClip(
                context = context,
                trackId = story.musicTrackId,
                startSec = story.musicStartSec,
                clipDurationSec = story.musicClipDurationSec.coerceIn(5, 30),
                muted = isMusicMuted
            )
        } else {
            CircleMusicPlayer.stop()
        }
    }

    LaunchedEffect(isMusicMuted) {
        CircleMusicPlayer.setMuted(isMusicMuted)
    }

    LaunchedEffect(isPaused, showInsightsSheet) {
        if (isPaused || showInsightsSheet) CircleMusicPlayer.pause() else CircleMusicPlayer.resume()
    }

    DisposableEffect(Unit) {
        onDispose { CircleMusicPlayer.stop() }
    }

    // Animated timed auto-advance for Photo/Text stories (pauses while typing, viewing insights, or paused)
    val shouldPauseTimer = isPaused || showInsightsSheet || inlineReplyText.isNotBlank() || isVideoStory
    LaunchedEffect(story.id, shouldPauseTimer) {
        if (shouldPauseTimer) return@LaunchedEffect
        val totalDurationMs = 6_500L
        val tickMs = 65L
        val step = tickMs.toFloat() / totalDurationMs.toFloat()
        while (segmentProgress < 1f) {
            delay(tickMs)
            segmentProgress = (segmentProgress + step).coerceAtMost(1f)
        }
        if (safeIndex < activeStories.lastIndex) {
            currentIndex = safeIndex + 1
        } else {
            onDismiss()
        }
    }

    val animatedSegmentFill by animateFloatAsState(
        targetValue = if (isVideoStory) 1f else segmentProgress,
        animationSpec = tween(durationMillis = 70, easing = LinearEasing),
        label = "story_progress"
    )

    val audienceLabel = when (story.audience.uppercase()) {
        "CLOSE_FRIENDS" -> "Close Friends"
        "FRIENDS" -> "Friends Only"
        else -> "Public"
    }

    Dialog(
        onDismissRequest = {
            CircleMusicPlayer.stop()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF070A12)) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Story media content
                if (isVideoStory && !story.videoUrl.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 96.dp, horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircleInlineVideoPlayer(
                            videoUrl = story.videoUrl,
                            thumbnailBase64 = story.mediaData,
                            defaultAspectRatio = 9f / 16f,
                            cornerRadius = 18.dp,
                            autoPlay = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else if (hasImageMedia) {
                    CircleMediaImage(
                        source = story.mediaData,
                        contentDescription = "${story.authorName}'s story",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFF1A2540),
                                        Color(0xFF3E1F47),
                                        Color(0xFF0E1320)
                                    )
                                )
                            )
                    )
                }

                // Subtle top & bottom scrims for crisp readability
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.86f))
                            )
                        )
                )

                // Tap left / tap right navigation zones for non-video stories
                if (!isVideoStory && activeStories.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 110.dp, bottom = 190.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable {
                                    if (safeIndex > 0) currentIndex = safeIndex - 1
                                }
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable {
                                    if (safeIndex < activeStories.lastIndex) currentIndex = safeIndex + 1
                                    else onDismiss()
                                }
                        )
                    }
                }

                // TOP BAR: Animated segmented progress + author info + pause/close/delete
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        activeStories.indices.forEach { idx ->
                            val fillFraction = when {
                                idx < safeIndex -> 1f
                                idx == safeIndex -> animatedSegmentFill.coerceIn(0.02f, 1f)
                                else -> 0f
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(3.5.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.White.copy(alpha = 0.28f))
                                    .clickable { currentIndex = idx }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fillFraction)
                                        .fillMaxHeight()
                                        .background(Color.White)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            displayName = group.authorName,
                            avatarData = group.authorAvatarData,
                            size = 38.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (isMine) "Your Story" else group.authorName,
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (story.audience.equals("CLOSE_FRIENDS", ignoreCase = true)) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = EmeraldSuccess.copy(alpha = 0.85f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.Star, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                                            Spacer(Modifier.width(2.dp))
                                            Text("Close Friends", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            Text(
                                text = "${formatStoryRelativeTime(story.createdAt?.seconds)} · $audienceLabel · ${safeIndex + 1}/${activeStories.size}",
                                color = Color.White.copy(alpha = 0.78f),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        if (!isVideoStory) {
                            IconButton(onClick = { isPaused = !isPaused }) {
                                Icon(
                                    imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                    contentDescription = if (isPaused) "Resume story" else "Pause story",
                                    tint = Color.White
                                )
                            }
                        }
                        if (isMine && onAddStory != null) {
                            IconButton(
                                onClick = {
                                    CircleMusicPlayer.stop()
                                    onDismiss()
                                    onAddStory()
                                },
                                modifier = Modifier.testTag("story_viewer_add_story")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Add another story", tint = Color.White)
                            }
                        }
                        if (isMine) {
                            IconButton(
                                onClick = {
                                    onDelete(story)
                                    if (activeStories.size <= 1) {
                                        CircleMusicPlayer.stop()
                                        onDismiss()
                                    } else {
                                        currentIndex = (safeIndex - 1).coerceAtLeast(0)
                                    }
                                },
                                modifier = Modifier.testTag("story_viewer_delete")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete story", tint = Color(0xFFFF8A80))
                            }
                        }
                        IconButton(
                            onClick = {
                                CircleMusicPlayer.stop()
                                onDismiss()
                            },
                            modifier = Modifier.testTag("story_viewer_close")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close story", tint = Color.White)
                        }
                    }

                    // Music Sticker Overlay Pill when story has a royalty-free soundtrack
                    if (!story.musicTrackId.isNullOrBlank() && !story.musicTitle.isNullOrBlank()) {
                        MusicStickerPill(
                            title = story.musicTitle,
                            artist = story.musicArtist ?: "Circle Sound Lab",
                            isMuted = isMusicMuted,
                            onToggleMute = { isMusicMuted = !isMusicMuted },
                            modifier = Modifier.testTag("story_music_sticker")
                        )
                    }
                }

                // Prev / Next arrow controls for multi-story groups
                if (safeIndex > 0) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.45f),
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 10.dp)
                            .size(40.dp)
                    ) {
                        IconButton(
                            onClick = { currentIndex = safeIndex - 1 },
                            modifier = Modifier.testTag("story_viewer_prev")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous story", tint = Color.White)
                        }
                    }
                }
                if (safeIndex < activeStories.lastIndex) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.45f),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 10.dp)
                            .size(40.dp)
                    ) {
                        IconButton(
                            onClick = { currentIndex = safeIndex + 1 },
                            modifier = Modifier.testTag("story_viewer_next")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next story", tint = Color.White)
                        }
                    }
                }

                // Centered text story body when there is no image or video
                if (!hasImageMedia && !isVideoStory && story.caption.isNotBlank()) {
                    Text(
                        text = story.caption,
                        color = Color.White,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 28.dp)
                    )
                }

                // BOTTOM BAR: Caption + Owner Views/Reactions Trigger OR Viewer Reactions + Inline Reply
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if ((hasImageMedia || isVideoStory) && story.caption.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Black.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = story.caption,
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.16f))

                    if (isMine) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color.White.copy(alpha = 0.16f),
                                modifier = Modifier
                                    .clickable { showInsightsSheet = true }
                                    .testTag("story_owner_insights_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Visibility, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("${story.viewerUids.size} views", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Favorite, contentDescription = null, tint = Color(0xFFFF4D6D), modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("${story.reactions.size} reactions", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                            TextButton(onClick = { showInsightsSheet = true }) {
                                Text("View Activity", color = ChampagneGoldBright, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        // Viewer quick emoji reaction bar (toggle/change/remove)
                        val myReaction = story.reactions[currentUserId]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("❤️", "🔥", "😂", "😮", "😍", "👏").forEach { emoji ->
                                    val isSelected = myReaction == emoji
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isSelected) ChampagneGoldBright.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.12f),
                                        border = if (isSelected) BorderStroke(1.2.dp, ChampagneGoldBright) else null,
                                        modifier = Modifier
                                            .clickable { onReact(story, emoji) }
                                            .testTag("story_react_$emoji")
                                    ) {
                                        Text(
                                            text = emoji,
                                            fontSize = 18.sp,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                            if (story.reactions.isNotEmpty()) {
                                Text(
                                    text = "${story.reactions.size}",
                                    color = Color.White.copy(alpha = 0.8f),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }

                        // Inline Story Reply input bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = inlineReplyText,
                                onValueChange = { inlineReplyText = it.take(400) },
                                placeholder = { Text("Reply to ${group.authorName}...", color = Color.White.copy(alpha = 0.65f)) },
                                singleLine = true,
                                shape = RoundedCornerShape(24.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = Color.White.copy(alpha = 0.8f),
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                                    cursorColor = ChampagneGoldBright
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("story_inline_reply_input")
                            )
                            Surface(
                                shape = CircleShape,
                                color = if (inlineReplyText.isNotBlank()) ChampagneGoldBright else Color.White.copy(alpha = 0.18f),
                                modifier = Modifier.size(46.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        val clean = inlineReplyText.trim()
                                        if (clean.isNotBlank() && onReplyInline != null) {
                                            onReplyInline(story, clean)
                                            inlineReplyText = ""
                                        } else {
                                            CircleMusicPlayer.stop()
                                            onReplyMessage(story)
                                        }
                                    },
                                    modifier = Modifier.testTag("story_inline_reply_send")
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Send story reply",
                                        tint = if (inlineReplyText.isNotBlank()) Color.Black else Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // OWNER VIEWERS & REACTIONS DETAIL SHEET
    if (showInsightsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showInsightsSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Story Activity",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "${story.viewerUids.size} views · ${story.reactions.size} reactions",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider()

                val reactionEntries = story.reactions.entries.toList()
                val viewerOnlyUids = story.viewerUids.filterNot { story.reactions.containsKey(it) }

                if (reactionEntries.isEmpty() && story.viewerUids.isEmpty()) {
                    Text(
                        "No views or reactions yet. Friends and followers will appear here as soon as they watch your story.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().height(280.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 18.dp)
                    ) {
                        if (reactionEntries.isNotEmpty()) {
                            item {
                                Text(
                                    "Reactions (${reactionEntries.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            items(reactionEntries, key = { "react_${it.key}" }) { (uid, emoji) ->
                                val name = story.reactionNames[uid]
                                    ?: story.viewerNames[uid]
                                    ?: "Circle Member"
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        UserAvatar(displayName = name, avatarData = null, size = 34.dp)
                                        Spacer(Modifier.width(10.dp))
                                        Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                                        Text(emoji, fontSize = 20.sp)
                                    }
                                }
                            }
                        }

                        if (viewerOnlyUids.isNotEmpty()) {
                            item {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Viewed By (${viewerOnlyUids.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            items(viewerOnlyUids, key = { "view_$it" }) { uid ->
                                val name = story.viewerNames[uid] ?: "Circle Member"
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    UserAvatar(displayName = name, avatarData = null, size = 32.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    Icon(Icons.Default.Visibility, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatStoryRelativeTime(epochSec: Long?): String {
    if (epochSec == null || epochSec <= 0L) return "Just now"
    val diff = (System.currentTimeMillis() / 1000L - epochSec).coerceAtLeast(0L)
    return when {
        diff < 60 -> "Just now"
        diff < 3600 -> "${diff / 60}m ago"
        diff < 86400 -> "${diff / 3600}h ago"
        else -> "${diff / 86400}d ago"
    }
}
