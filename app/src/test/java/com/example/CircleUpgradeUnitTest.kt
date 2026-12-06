package com.example

import com.example.core.BackgroundUploadKind
import com.example.core.BackgroundUploadStatus
import com.example.core.BackgroundUploadTask
import com.example.core.CircleMusicLibrary
import com.example.core.CircleNotificationManager
import com.example.data.model.AiChatMessage
import com.example.data.model.PRESENCE_STALE_WINDOW_MS
import com.example.data.model.PublicProfile
import com.example.data.model.UserProfile
import com.example.data.repository.AiAssistantRepository
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.Date

class CircleUpgradeUnitTest {

    @Test
    fun presence_onlineWithinStaleWindow_offlineWhenStaleOrHidden() {
        val nowMs = 1_750_000_000_000L
        val freshTs = Timestamp(Date(nowMs - 30_000L))
        val staleTs = Timestamp(Date(nowMs - PRESENCE_STALE_WINDOW_MS - 15_000L))

        val activeUser = PublicProfile(
            userId = "u1",
            online = true,
            showOnlineStatus = true,
            showLastSeen = true,
            lastActiveAt = freshTs
        )
        assertTrue(activeUser.isEffectivelyOnline(nowMs))
        assertEquals("Online", activeUser.presenceSubtitle(nowMs))

        val staleUser = activeUser.copy(lastActiveAt = staleTs, lastSeenAt = staleTs)
        assertFalse(staleUser.isEffectivelyOnline(nowMs))
        assertTrue(staleUser.presenceSubtitle(nowMs).startsWith("Last seen"))

        val hiddenOnlineUser = activeUser.copy(showOnlineStatus = false, showLastSeen = false)
        assertFalse(hiddenOnlineUser.isEffectivelyOnline(nowMs))
        assertEquals("Offline", hiddenOnlineUser.presenceSubtitle(nowMs))
    }

    @Test
    fun aiAssistant_sanitizeChatHistory_enforcesStrictAlternation() {
        val raw = listOf(
            AiChatMessage(id = "1", isUser = false, text = "Orphan leading model turn"),
            AiChatMessage(id = "2", isUser = true, text = "Hello"),
            AiChatMessage(id = "3", isUser = true, text = "Second consecutive user msg"),
            AiChatMessage(id = "4", isUser = false, text = "Hi there!"),
            AiChatMessage(id = "5", isUser = false, text = "Followup model msg"),
            AiChatMessage(id = "6", isUser = true, text = "Trailing unanswered user msg")
        )
        val clean = AiAssistantRepository.sanitizeChatHistory(raw)
        assertEquals(2, clean.size)
        assertTrue(clean[0].isUser)
        assertTrue(clean[0].text.contains("Hello") && clean[0].text.contains("Second consecutive"))
        assertFalse(clean[1].isUser)
        assertTrue(clean[1].text.contains("Hi there!") && clean[1].text.contains("Followup"))
    }

    @Test
    fun aiAssistant_transientFailureDetection_triggersModelFailover() {
        assertTrue(AiAssistantRepository.isTransientAiFailure(IOException("Network reset")))
        assertTrue(AiAssistantRepository.isTransientAiFailure(RuntimeException("HTTP 503 service unavailable")))
        assertTrue(AiAssistantRepository.isTransientAiFailure(RuntimeException("Model not found")))
        assertFalse(AiAssistantRepository.isTransientAiFailure(IllegalArgumentException("Invalid prompt")))
    }

    @Test
    fun musicLibrary_searchAndClipStartClamping_workReliably() {
        assertTrue(CircleMusicLibrary.tracks.size >= 8)
        val loFiMatches = CircleMusicLibrary.search(query = "", genre = "Lo-Fi")
        assertTrue(loFiMatches.isNotEmpty())
        assertTrue(loFiMatches.all { it.genre == "Lo-Fi" })

        val track = CircleMusicLibrary.tracks.first()
        val clampedHigh = CircleMusicLibrary.clampStartSec(track, requestedStartSec = 999, clipDurationSec = 15)
        assertEquals((track.durationSec - 15).coerceAtLeast(0), clampedHigh)
        val clampedLow = CircleMusicLibrary.clampStartSec(track, requestedStartSec = -5, clipDurationSec = 15)
        assertEquals(0, clampedLow)
    }

    @Test
    fun backgroundUploadTask_metadataAndStateTransitions_areConsistent() {
        val track = CircleMusicLibrary.tracks.first()
        val queued = BackgroundUploadTask(
            clientUploadId = "up_test_12345",
            kind = BackgroundUploadKind.STORY,
            mediaType = "VIDEO",
            localFilePath = "/tmp/sample.mp4",
            originalFileName = "sample.mp4",
            authorId = "u_author",
            authorName = "Alex Rivera",
            authorUsername = "alexr",
            caption = "Golden hour rooftop",
            audience = "CLOSE_FRIENDS",
            tags = listOf("sunset", "circle"),
            musicTrackId = track.id,
            musicTitle = track.title,
            musicArtist = track.artist,
            musicStartSec = 6,
            musicClipDurationSec = 15,
            allowedViewerUids = listOf("u_friend_1", "u_friend_2"),
            videoDurationSec = 18L,
            status = BackgroundUploadStatus.QUEUED
        )
        assertEquals(BackgroundUploadStatus.QUEUED, queued.status)
        assertEquals("CLOSE_FRIENDS", queued.audience)
        assertEquals(listOf("u_friend_1", "u_friend_2"), queued.allowedViewerUids)
        assertEquals(track.id, queued.musicTrackId)
        assertEquals(6, queued.musicStartSec)
        assertEquals(18L, queued.videoDurationSec)

        val uploading = queued.copy(
            status = BackgroundUploadStatus.UPLOADING,
            progress = 0.65f,
            statusLabel = "Uploading video... 65%"
        )
        assertEquals(BackgroundUploadStatus.UPLOADING, uploading.status)
        assertEquals(0.65f, uploading.progress, 0.0001f)

        val failed = uploading.copy(
            status = BackgroundUploadStatus.FAILED,
            errorMessage = "Network timeout"
        )
        assertEquals(BackgroundUploadStatus.FAILED, failed.status)
        assertNotNull(failed.errorMessage)
    }

    @Test
    fun notifications_preferencesRespectPushAndPerTypeToggles() {
        val allEnabled = UserProfile(pushEnabled = true, notifyMessages = true, notifyLikes = true, notifyFriendRequests = true)
        assertTrue(CircleNotificationManager.shouldNotifyUser(allEnabled, "MESSAGE"))
        assertTrue(CircleNotificationManager.shouldNotifyUser(allEnabled, "FOLLOW_REQUEST"))
        assertTrue(CircleNotificationManager.shouldNotifyUser(allEnabled, "STORY_REACTION"))
        assertTrue(CircleNotificationManager.shouldNotifyUser(allEnabled, "STORY_REPLY"))

        val mutedLikes = allEnabled.copy(notifyLikes = false)
        assertFalse(CircleNotificationManager.shouldNotifyUser(mutedLikes, "LIKE"))
        assertFalse(CircleNotificationManager.shouldNotifyUser(mutedLikes, "STORY_REACTION"))
        assertTrue(CircleNotificationManager.shouldNotifyUser(mutedLikes, "MESSAGE"))

        val pushOff = allEnabled.copy(pushEnabled = false)
        assertFalse(CircleNotificationManager.shouldNotifyUser(pushOff, "MESSAGE"))
    }
}
