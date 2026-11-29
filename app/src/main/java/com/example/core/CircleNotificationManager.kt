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

    const val EXTRA_NOTIF_TYPE = "circle_extra_notif_type"
    const val EXTRA_NOTIF_TARGET_ID = "circle_extra_notif_target_id"
    const val EXTRA_NOTIF_SECONDARY_ID = "circle_extra_notif_secondary_id"
    const val EXTRA_NOTIF_ID = "circle_extra_notif_id"

    private const val PREFS_NAME = "circle_push_prefs"
    private const val KEY_FCM_TOKEN = "fcm_token"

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

    fun shouldNotifyUser(profile: UserProfile?, type: String): Boolean {
        if (profile == null) return true
        if (!profile.pushEnabled) return false
        return when (type.uppercase()) {
            "MESSAGE", "COMMUNITY_MESSAGE", "STORY_REPLY" -> profile.notifyMessages
            "LIKE", "STORY_REACTION" -> profile.notifyLikes
            "COMMENT", "REPLY" -> profile.notifyComments
            "FRIEND_REQUEST", "FRIEND_ACCEPTED", "FOLLOW" -> profile.notifyFriendRequests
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
        else -> CHANNEL_SOCIAL
    }

    fun markAlreadySeen(ids: Collection<String>) {
        dispatchedIds.addAll(ids)
    }

    fun clearSessionCache() {
        dispatchedIds.clear()
    }

    fun notifyFirestoreItemIfNew(
        context: Context,
        item: NotificationItem,
        profile: UserProfile?
    ): Boolean {
        val dedupeKey = "notif_${item.id}"
        if (item.id.isBlank() || item.read) return false
        if (!dispatchedIds.add(dedupeKey)) return false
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
        if (!dispatchedIds.add(dedupeKey)) return false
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

    fun sendTestNotification(context: Context): Boolean {
        return showSystemNotification(
            context = context,
            notificationKey = "test_${System.currentTimeMillis()}",
            type = "ANNOUNCEMENT",
            title = "Circle Push Notifications Active",
            body = "You'll receive real-time alerts for messages, likes, comments, friend requests, community invites, and updates.",
            targetId = null
        )
    }
}
