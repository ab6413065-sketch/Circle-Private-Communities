package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.StoryItem
import com.example.data.model.UserStoryGroup
import com.example.data.model.isActiveAt
import com.example.ui.theme.ChampagneGoldBright

val StoryUnseenRingBrush: Brush = Brush.sweepGradient(
    listOf(
        Color(0xFFF58529),
        Color(0xFFDD2A7B),
        Color(0xFF8134AF),
        Color(0xFF515BD4),
        Color(0xFFF58529)
    )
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
 * Multi-story full-screen viewer for a single user's active (<24h) stories.
 * Supports segmented progress indicators, previous/next navigation, live view count,
 * emoji reactions, reply in chat, and deleting/adding stories for the author.
 */
@Composable
fun MultiStoryViewerDialog(
    group: UserStoryGroup,
    currentUserId: String,
    onViewed: (StoryItem) -> Unit,
    onReact: (StoryItem, String) -> Unit,
    onReplyMessage: (StoryItem) -> Unit,
    onDelete: (StoryItem) -> Unit,
    onAddStory: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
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

    LaunchedEffect(story.id) {
        onViewed(story)
    }

    val hasImageMedia = !story.mediaData.isNullOrBlank()
    val isVideoStory = story.mediaType == "VIDEO" || !story.videoUrl.isNullOrBlank()
    val audienceLabel = if (story.audience.equals("FRIENDS", ignoreCase = true)) "Friends Only" else "Public"

    Dialog(
        onDismissRequest = onDismiss,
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
                        contentDescription = "${group.authorName} story image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF141E42), Color(0xFF283E7A), Color(0xFF183633))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = story.caption.ifBlank { "CIRCLE Story" },
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            modifier = Modifier.padding(32.dp)
                        )
                    }
                }

                // Multi-story side navigation buttons (explicit 48dp touch targets that don't block video controls)
                if (activeStories.size > 1) {
                    if (safeIndex > 0) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.45f),
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = 10.dp)
                                .size(48.dp)
                                .testTag("story_prev_button")
                        ) {
                            IconButton(onClick = { currentIndex = (safeIndex - 1).coerceAtLeast(0) }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "Previous story",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.45f),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 10.dp)
                            .size(48.dp)
                            .testTag("story_next_button")
                    ) {
                        IconButton(onClick = {
                            if (safeIndex < activeStories.lastIndex) {
                                currentIndex = safeIndex + 1
                            } else {
                                onDismiss()
                            }
                        }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = if (safeIndex < activeStories.lastIndex) "Next story" else "Finish stories",
                                tint = Color.White
                            )
                        }
                    }
                }

                // Top segmented progress bar + Author header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Color.Black.copy(alpha = 0.5f))
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Progress segments
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        activeStories.forEachIndexed { idx, _ ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(
                                        when {
                                            idx < safeIndex -> Color.White.copy(alpha = 0.9f)
                                            idx == safeIndex -> ChampagneGoldBright
                                            else -> Color.White.copy(alpha = 0.3f)
                                        }
                                    )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            UserAvatar(group.authorName, group.authorAvatarData, size = 38.dp)
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (group.authorId == currentUserId) "Your Story" else group.authorName,
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (activeStories.size > 1) {
                                        Text(
                                            text = "${safeIndex + 1}/${activeStories.size}",
                                            color = ChampagneGoldBright,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                Text(
                                    text = "${formatTimestampShort(story.createdAt)} · $audienceLabel",
                                    color = Color.White.copy(alpha = 0.78f),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (story.authorId == currentUserId && onAddStory != null) {
                                IconButton(
                                    onClick = {
                                        onDismiss()
                                        onAddStory()
                                    },
                                    modifier = Modifier.testTag("story_viewer_add_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Add another story", tint = Color.White)
                                }
                            }
                            if (story.authorId == currentUserId) {
                                IconButton(
                                    onClick = {
                                        onDelete(story)
                                        if (activeStories.size <= 1) {
                                            onDismiss()
                                        } else if (safeIndex >= activeStories.lastIndex) {
                                            currentIndex = (safeIndex - 1).coerceAtLeast(0)
                                        }
                                    },
                                    modifier = Modifier.testTag("story_viewer_delete_button")
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete story", tint = Color.White)
                                }
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("story_viewer_close_button")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close story", tint = Color.White)
                            }
                        }
                    }
                }

                // Bottom Overlay: caption, view count, reply & reactions
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .navigationBarsPadding()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (story.caption.isNotBlank() && (hasImageMedia || !story.videoUrl.isNullOrBlank())) {
                        Text(story.caption, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                Icons.Default.Visibility,
                                contentDescription = "Story views",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${story.viewerUids.size} ${if (story.viewerUids.size == 1) "view" else "views"}",
                                color = Color.White.copy(alpha = 0.88f),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        if (story.authorId != currentUserId) {
                            TextButton(onClick = { onReplyMessage(story) }) {
                                Text("Reply in Chat", color = ChampagneGoldBright)
                            }
                        }
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.18f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        listOf("❤️", "🔥", "👏", "😂", "😮").forEach { emoji ->
                            val myReaction = story.reactions[currentUserId] == emoji
                            Surface(
                                shape = CircleShape,
                                color = if (myReaction) ChampagneGoldBright.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.14f),
                                border = if (myReaction) BorderStroke(1.dp, ChampagneGoldBright) else null,
                                modifier = Modifier.clickable { onReact(story, emoji) }
                            ) {
                                Text(emoji, fontSize = 20.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
