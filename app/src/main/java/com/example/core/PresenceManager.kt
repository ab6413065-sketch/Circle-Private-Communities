package com.example.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Reliable, Spark-plan compatible real-time presence manager.
 *
 * - Marks the authenticated user `online = true` + refreshes `lastActiveAt` while CIRCLE is in
 *   the foreground and has internet connectivity (45s heartbeat).
 * - Immediately writes `online = false` + `lastSeenAt = serverTimestamp()` when the app enters
 *   the background (`onStop`) or on sign-out.
 * - Re-syncs presence automatically when connectivity is lost/regained via `ConnectivityManager`.
 * - Respects `showOnlineStatus` and `showLastSeen` privacy controls — when hidden, `online` is
 *   kept `false` in `publicProfiles` so nobody sees the user as online.
 * - Combined with `PublicProfile.isEffectivelyOnline()` (120s stale window), users are NEVER
 *   stuck permanently online after a crash or sudden network drop.
 */
object PresenceManager : DefaultLifecycleObserver {

    private const val TAG = "CirclePresence"
    private const val HEARTBEAT_INTERVAL_MS = 45_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var isInitialized = false

    @Volatile
    private var isForeground = false

    @Volatile
    private var isNetworkAvailable = true

    @Volatile
    private var showOnlineStatusPref = true

    @Volatile
    private var showLastSeenPref = true

    private var heartbeatJob: Job? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    fun initialize(context: Context) {
        if (isInitialized) return
        isInitialized = true
        appContext = context.applicationContext

        runCatching {
            ProcessLifecycleOwner.get().lifecycle.addObserver(this)
        }.onFailure {
            Log.w(TAG, "Unable to attach ProcessLifecycleOwner observer: ${it.message}")
        }

        registerNetworkCallback(context.applicationContext)
    }

    fun updatePrivacyPrefs(showOnlineStatus: Boolean, showLastSeen: Boolean) {
        val changed = (showOnlineStatusPref != showOnlineStatus) || (showLastSeenPref != showLastSeen)
        showOnlineStatusPref = showOnlineStatus
        showLastSeenPref = showLastSeen
        if (changed) {
            scope.launch {
                pushPresence(online = isForeground && isNetworkAvailable && showOnlineStatusPref)
            }
        }
    }

    fun onUserSignedIn(showOnlineStatus: Boolean = true, showLastSeen: Boolean = true) {
        showOnlineStatusPref = showOnlineStatus
        showLastSeenPref = showLastSeen
        isForeground = true
        startHeartbeat()
        scope.launch {
            pushPresence(online = isNetworkAvailable && showOnlineStatusPref)
        }
    }

    fun onUserSigningOut() {
        stopHeartbeat()
        scope.launch {
            pushPresence(online = false)
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        isForeground = true
        startHeartbeat()
        scope.launch {
            pushPresence(online = isNetworkAvailable && showOnlineStatusPref)
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        isForeground = false
        stopHeartbeat()
        scope.launch {
            pushPresence(online = false)
        }
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && isForeground) {
                delay(HEARTBEAT_INTERVAL_MS)
                if (isForeground && isNetworkAvailable) {
                    pushPresence(online = showOnlineStatusPref)
                }
            }
        }
    }

    private fun stopHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = null
    }

    private fun registerNetworkCallback(context: Context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        isNetworkAvailable = isCurrentlyConnected(cm)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                isNetworkAvailable = true
                if (isForeground) {
                    scope.launch { pushPresence(online = showOnlineStatusPref) }
                }
            }

            override fun onLost(network: Network) {
                isNetworkAvailable = isCurrentlyConnected(cm)
                if (!isNetworkAvailable) {
                    Log.d(TAG, "Network lost; remote peers will time out presence automatically.")
                }
            }
        }
        networkCallback = callback
        runCatching { cm.registerDefaultNetworkCallback(callback) }
            .onFailure { Log.w(TAG, "Unable to register NetworkCallback: ${it.message}") }
    }

    private fun isCurrentlyConnected(cm: ConnectivityManager): Boolean {
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private suspend fun pushPresence(online: Boolean) {
        val ctx = appContext ?: return
        val uid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull() ?: return
        val db = runCatching {
            val databaseId = ctx.getString(R.string.firestore_database_id)
            FirebaseFirestore.getInstance(FirebaseApp.getInstance(), databaseId)
        }.getOrNull() ?: return

        val effectiveOnline = online && showOnlineStatusPref
        val payload = hashMapOf<String, Any>(
            "online" to effectiveOnline,
            "showOnlineStatus" to showOnlineStatusPref,
            "showLastSeen" to showLastSeenPref,
            "lastActiveAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!effectiveOnline) {
            payload["lastSeenAt"] = FieldValue.serverTimestamp()
        }

        runCatching {
            db.collection("users").document(uid).update(payload).await()
        }.onFailure {
            Log.d(TAG, "User presence update deferred until profile exists: ${it.message}")
        }
        runCatching {
            db.collection("publicProfiles").document(uid).update(payload).await()
        }.onFailure {
            Log.d(TAG, "Public profile presence update deferred until profile exists: ${it.message}")
        }
    }
}
