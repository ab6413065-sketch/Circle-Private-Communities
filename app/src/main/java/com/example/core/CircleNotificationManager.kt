package com.example.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.GlobalAnnouncement
import com.example.data.model.NotificationItem
import com.example.data.model.UserProfile
import java.util.Collections

object CircleNotificationManager {

    const val CHANNEL_MESSAGES = "circle_messages"
    const val CHANNEL_SOCIAL = "circle_social"
    const val CHANNEL_COMMUNITIES = "circle_communities"
    const val CHANNEL_ANNOUNCEMENTS = "circle_announcements"
    const val CHANNEL_UPLOADS = "circle_uploads"

    const val EXTRA_NOTIF_TYPE = "circle_extra_notif_type"
    const val EXTRA_NOTIF_TARGET_ID = "circle_extra_notif_target_id"
    const val EXTRA_NOTIF_SECONDARY_ID = "circle_extra_notif_secondary_id"
    const val EXTRA_NOTIF_ID = "circle_extra_notif_id"

    private const val PREFS_NAME = "circle_push_prefs"
    private const val KEY_FCM_TOKEN = "fcm_token"
    private const val KEY_DISPATCHED_KEYS = "dispatched_notif_keys"
    private const val KEY_PUSH_ENABLED = "local_push_enabled"
    private const val MAX_PERSISTED_KEYS = 200

    // Deduplicate notifications dispatched during the current app process
    private val dispatchedIds: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val channels = listOf(
            NotificationChannel(
                CHANNEL_MESSAGES,
                context.getString(R.string.notif_channel_messages_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_messages_desc)
                enableVibration(true)
            },
            NotificationChannel(
                CHANNEL_SOCIAL,
                context.getString(R.string.notif_channel_social_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notif_channel_social_desc)
            },
            NotificationChannel(
                CHANNEL_COMMUNITIES,
                context.getString(R.string.notif_channel_communities_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notif_channel_communities_desc)
            },
            NotificationChannel(
                CHANNEL_ANNOUNCEMENTS,
                context.getString(R.string.notif_channel_announcements_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_announcements_desc)
            },
            NotificationChannel(
                CHANNEL_UPLOADS,
                "Media Uploads",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background photo, video, and story upload progress"
                setShowBadge(false)
            }
        )
        manager.createNotificationChannels(channels)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun saveCachedFcmToken(context: Context, token: String) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_FCM_TOKEN, token)
                .apply()
        }
    }

    fun getCachedFcmToken(context: Context): String? {
        return runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_FCM_TOKEN, null)
        }.getOrNull()
    }

    fun setLocalPushEnabled(context: Context, enabled: Boolean) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_PUSH_ENABLED, enabled)
                .apply()
        }
    }

    fun isLocalPushEnabled(context: Context): Boolean {
        return runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_PUSH_ENABLED, true)
        }.getOrDefault(true)
    }

    fun shouldNotifyUser(profile: UserProfile?, type: String): Boolean {
        if (profile == null) return true
        if (!profile.pushEnabled) return false
        return when (type.uppercase()) {
            "MESSAGE", "COMMUNITY_MESSAGE", "STORY_REPLY" -> profile.notifyMessages
            "LIKE", "STORY_REACTION" -> profile.notifyLikes
            "COMMENT", "REPLY" -> profile.notifyComments
            "FRIEND_REQUEST", "FRIEND_ACCEPTED", "FOLLOW", "FOLLOW_REQUEST", "FOLLOW_ACCEPTED" -> profile.notifyFriendRequests
            "INVITE" -> profile.notifyInvites
            "ANNOUNCEMENT", "UPDATE" -> profile.notifyAnnouncements
            "MENTION" -> profile.notifyMentions
            "SHARE", "POST" -> profile.notifyPosts
            else -> true
        }
    }

    fun channelForType(type: String): String = when (type.uppercase()) {
        "MESSAGE", "STORY_REPLY" -> CHANNEL_MESSAGES
        "INVITE", "COMMUNITY_MESSAGE" -> CHANNEL_COMMUNITIES
        "ANNOUNCEMENT", "UPDATE" -> CHANNEL_ANNOUNCEMENTS
        "UPLOAD" -> CHANNEL_UPLOADS
        else -> CHANNEL_SOCIAL
    }

    fun markAlreadySeen(ids: Collection<String>, context: Context? = null) {
        dispatchedIds.addAll(ids)
        if (context != null && ids.isNotEmpty()) {
            persistDispatchedKeys(context, ids)
        }
    }

    fun wasDispatched(context: Context, key: String): Boolean {
        if (dispatchedIds.contains(key)) return true
        val persisted = loadPersistedKeys(context)
        if (persisted.contains(key)) {
            dispatchedIds.add(key)
            return true
        }
        return false
    }

    fun recordDispatched(context: Context, key: String): Boolean {
        if (wasDispatched(context, key)) return false
        dispatchedIds.add(key)
        persistDispatchedKeys(context, listOf(key))
        return true
    }

    fun clearSessionCache(context: Context? = null) {
        dispatchedIds.clear()
        if (context != null) {
            runCatching {
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .remove(KEY_DISPATCHED_KEYS)
                    .apply()
            }
        }
    }

    private fun loadPersistedKeys(context: Context): Set<String> {
        return runCatching {
            val raw = context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_DISPATCHED_KEYS, null)
                .orEmpty()
            if (raw.isBlank()) emptySet() else raw.split("|").filter { it.isNotBlank() }.toSet()
        }.getOrDefault(emptySet())
    }

    private fun persistDispatchedKeys(context: Context, newKeys: Collection<String>) {
        runCatching {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val existing = prefs.getString(KEY_DISPATCHED_KEYS, null)
                .orEmpty()
                .split("|")
                .filter { it.isNotBlank() }
                .toMutableList()
            for (k in newKeys) {
                if (k.isNotBlank() && !existing.contains(k)) existing.add(k)
            }
            val trimmed = if (existing.size > MAX_PERSISTED_KEYS) {
                existing.takeLast(MAX_PERSISTED_KEYS)
            } else {
                existing
            }
            prefs.edit().putString(KEY_DISPATCHED_KEYS, trimmed.joinToString("|")).apply()
        }
    }

    fun notifyFirestoreItemIfNew(
        context: Context,
        item: NotificationItem,
        profile: UserProfile?
    ): Boolean {
        val dedupeKey = "notif_${item.id}"
        if (item.id.isBlank() || item.read) return false
        if (!recordDispatched(context, dedupeKey)) return false
        if (!shouldNotifyUser(profile, item.type)) return false

        return showSystemNotification(
            context = context,
            notificationKey = dedupeKey,
            type = item.type,
            title = item.title.ifBlank { "Circle Notification" },
            body = item.body.ifBlank { "You have a new update on Circle." },
            targetId = item.targetId,
            secondaryTargetId = item.secondaryTargetId,
            firestoreNotificationId = item.id
        )
    }

    fun notifyAnnouncementIfNew(
        context: Context,
        announcement: GlobalAnnouncement,
        profile: UserProfile?
    ): Boolean {
        val dedupeKey = "ann_${announcement.id}"
        if (announcement.id.isBlank() || !announcement.active) return false
        if (!recordDispatched(context, dedupeKey)) return false
        if (!shouldNotifyUser(profile, "ANNOUNCEMENT")) return false

        return showSystemNotification(
            context = context,
            notificationKey = dedupeKey,
            type = "ANNOUNCEMENT",
            title = announcement.title.ifBlank { "Circle Announcement" },
            body = announcement.body,
            targetId = announcement.id
        )
    }

    fun showSystemNotification(
        context: Context,
        notificationKey: String,
        type: String,
        title: String,
        body: String,
        targetId: String? = null,
        secondaryTargetId: String? = null,
        firestoreNotificationId: String? = null
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        createNotificationChannels(context)

        val channelId = channelForType(type)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NOTIF_TYPE, type.uppercase())
            if (!targetId.isNullOrBlank()) {
                putExtra(EXTRA_NOTIF_TARGET_ID, targetId)
            }
            if (!secondaryTargetId.isNullOrBlank()) {
                putExtra(EXTRA_NOTIF_SECONDARY_ID, secondaryTargetId)
            }
            if (!firestoreNotificationId.isNullOrBlank()) {
                putExtra(EXTRA_NOTIF_ID, firestoreNotificationId)
            }
        }

        val requestCode = notificationKey.hashCode()
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val priority = if (channelId == CHANNEL_MESSAGES || channelId == CHANNEL_ANNOUNCEMENTS) {
            NotificationCompat.PRIORITY_HIGH
        } else {
            NotificationCompat.PRIORITY_DEFAULT
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title.take(100))
            .setContentText(body.take(240))
            .setStyle(NotificationCompat.BigTextStyle().bigText(body.take(500)))
            .setPriority(priority)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(requestCode, notification)
            true
        }.getOrDefault(false)
    }

    fun showUploadProgressNotification(
        context: Context,
        uploadId: String,
        title: String,
        status: String,
        progressPercent: Int,
        ongoing: Boolean
    ) {
        if (!hasNotificationPermission(context)) return
        createNotificationChannels(context)
        val notifId = "upload_$uploadId".hashCode()
        val builder = NotificationCompat.Builder(context, CHANNEL_UPLOADS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title.take(90))
            .setContentText(status.take(180))
            .setOngoing(ongoing)
            .setOnlyAlertOnce(true)
            .setAutoCancel(!ongoing)
        if (ongoing) {
            builder.setProgress(100, progressPercent.coerceIn(0, 100), progressPercent <= 0)
        } else {
            builder.setProgress(0, 0, false)
        }
        runCatching {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
        }
    }

    fun cancelUploadNotification(context: Context, uploadId: String) {
        runCatching {
            NotificationManagerCompat.from(context).cancel("upload_$uploadId".hashCode())
        }
    }

    fun sendTestNotification(context: Context): Boolean {
        return showSystemNotification(
            context = context,
            notificationKey = "test_${System.currentTimeMillis()}",
            type = "ANNOUNCEMENT",
            title = "Circle Push Notifications Active",
            body = "You'll receive real-time alerts for messages, likes, comments, story reactions, friend requests, community invites, and updates.",
            targetId = null
        )
    }
}
