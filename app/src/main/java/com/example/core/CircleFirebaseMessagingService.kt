package com.example.core

import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class CircleFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        if (token.isBlank()) return
        CircleNotificationManager.saveCachedFcmToken(applicationContext, token)

        runCatching {
            if (!FirebaseInitHelper.ensureInitialized(applicationContext)) return
            val uid = Firebase.auth.currentUser?.uid ?: return
            val databaseId = getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(FirebaseApp.getInstance(), databaseId)
            db.collection("users").document(uid).update(
                mapOf(
                    "fcmToken" to token,
                    "pushEnabled" to CircleNotificationManager.hasNotificationPermission(applicationContext),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }.onFailure { err ->
            Log.w(TAG, "Deferred FCM token Firestore sync: ${err.message}")
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        if (!CircleNotificationManager.isLocalPushEnabled(applicationContext)) return

        val data = remoteMessage.data
        val type = data["type"]?.takeIf { it.isNotBlank() } ?: "INFO"
        val targetId = data["targetId"]?.takeIf { it.isNotBlank() }
        val secondaryTargetId = data["secondaryTargetId"]?.takeIf { it.isNotBlank() }
        val notifId = data["notificationId"]?.takeIf { it.isNotBlank() }
        val title = remoteMessage.notification?.title
            ?: data["title"]
            ?: getString(R.string.app_name)
        val body = remoteMessage.notification?.body
            ?: data["body"]
            ?: "You have a new update on Circle."

        val dedupeKey = notifId?.let { "notif_$it" }
            ?: remoteMessage.messageId
            ?: "fcm_${System.currentTimeMillis()}"

        // Record in persisted dedupe cache so foreground Firestore listener / background worker never duplicates
        if (!CircleNotificationManager.recordDispatched(applicationContext, dedupeKey)) {
            return
        }

        CircleNotificationManager.showSystemNotification(
            context = applicationContext,
            notificationKey = dedupeKey,
            type = type,
            title = title,
            body = body,
            targetId = targetId,
            secondaryTargetId = secondaryTargetId,
            firestoreNotificationId = notifId
        )
    }

    companion object {
        private const val TAG = "CircleFCMService"
    }
}
