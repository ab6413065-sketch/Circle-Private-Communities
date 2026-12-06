package com.example.core

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.R
import com.example.data.model.GlobalAnnouncement
import com.example.data.model.NotificationItem
import com.example.data.model.UserProfile
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

/**
 * 100% FREE Firebase Spark-plan compatible background notification sync worker.
 *
 * Because Cloud Functions for server-triggered FCM fan-out require the paid Firebase Blaze plan,
 * this WorkManager job runs periodically when the device has internet connectivity (even when
 * CIRCLE is backgrounded or swiped closed) to check unread Firestore notifications & global
 * announcements and post Android Notification Bar alerts without duplicates.
 *
 * When FCM server push IS triggered (e.g., via Firebase Console or a future server), both paths
 * share `CircleNotificationManager`'s persisted deduplication cache so alerts are never duplicated.
 */
class BackgroundNotificationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!CircleNotificationManager.hasNotificationPermission(applicationContext)) {
            return Result.success()
        }
        if (!CircleNotificationManager.isLocalPushEnabled(applicationContext)) {
            return Result.success()
        }
        if (!FirebaseInitHelper.ensureInitialized(applicationContext)) {
            return Result.success()
        }

        val uid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
            ?: return Result.success()

        return runCatching {
            val databaseId = applicationContext.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(FirebaseApp.getInstance(), databaseId)

            val profile = db.collection("users").document(uid).get().await()
                .toObject(UserProfile::class.java)
            if (profile != null && !profile.pushEnabled) {
                return@runCatching Result.success()
            }

            // Check unread user notifications under users/{uid}/notifications
            val unreadSnap = db.collection("users").document(uid)
                .collection("notifications")
                .whereEqualTo("read", false)
                .limit(15)
                .get()
                .await()

            unreadSnap.documents.forEach { doc ->
                val item = doc.toObject(NotificationItem::class.java)?.copy(id = doc.id)
                if (item != null) {
                    CircleNotificationManager.notifyFirestoreItemIfNew(applicationContext, item, profile)
                }
            }

            // Check active global announcements
            val annSnap = db.collection("globalAnnouncements")
                .whereEqualTo("active", true)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(3)
                .get()
                .await()

            annSnap.documents.forEach { doc ->
                val ann = doc.toObject(GlobalAnnouncement::class.java)?.copy(id = doc.id)
                if (ann != null) {
                    CircleNotificationManager.notifyAnnouncementIfNew(applicationContext, ann, profile)
                }
            }

            Result.success()
        }.getOrElse { err ->
            Log.w(TAG, "Background notification check skipped: ${err.message}")
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "CircleBgNotifWorker"
        private const val UNIQUE_WORK_NAME = "circle_spark_background_notifications"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<BackgroundNotificationWorker>(
                15L, TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()

            runCatching {
                WorkManager.getInstance(context.applicationContext)
                    .enqueueUniquePeriodicWork(
                        UNIQUE_WORK_NAME,
                        ExistingPeriodicWorkPolicy.KEEP,
                        request
                    )
            }.onFailure {
                Log.w(TAG, "Unable to schedule background notification worker: ${it.message}")
            }
        }

        fun cancel(context: Context) {
            runCatching {
                WorkManager.getInstance(context.applicationContext)
                    .cancelUniqueWork(UNIQUE_WORK_NAME)
            }
        }
    }
}
