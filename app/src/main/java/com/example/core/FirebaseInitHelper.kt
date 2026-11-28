package com.example.core

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

/**
 * Thread-safe Firebase initialization guard.
 * Ensures the default FirebaseApp is initialized once using applicationContext
 * before Firebase Auth, App Check, Firestore, or Messaging are accessed.
 */
object FirebaseInitHelper {
    private const val TAG = "FirebaseInitHelper"

    @Synchronized
    fun ensureInitialized(context: Context): Boolean {
        val appContext = context.applicationContext ?: context
        return try {
            if (FirebaseApp.getApps(appContext).isNotEmpty()) {
                return true
            }
            val initialized = FirebaseApp.initializeApp(appContext)
            if (initialized != null) {
                Log.d(TAG, "Default FirebaseApp initialized via FirebaseApp.initializeApp().")
                return true
            }
            val options = FirebaseOptions.fromResource(appContext)
            if (options != null) {
                FirebaseApp.initializeApp(appContext, options)
                Log.d(TAG, "Default FirebaseApp initialized via FirebaseOptions.fromResource().")
                return true
            }
            Log.e(
                TAG,
                "Firebase initialization failed: Firebase resources from app/google-services.json " +
                    "are missing in this build for package ${appContext.packageName}."
            )
            false
        } catch (e: IllegalStateException) {
            // Handles concurrent initialization races cleanly without throwing
            val ready = runCatching { FirebaseApp.getApps(appContext).isNotEmpty() }.getOrDefault(false)
            if (!ready) {
                Log.e(TAG, "IllegalStateException while initializing FirebaseApp", e)
            }
            ready
        } catch (t: Throwable) {
            Log.e(TAG, "Unexpected error initializing FirebaseApp", t)
            false
        }
    }

    fun getInitializationDiagnostic(context: Context): String {
        val appContext = context.applicationContext ?: context
        val alreadyInitialized = runCatching {
            FirebaseApp.getApps(appContext).isNotEmpty()
        }.getOrDefault(false)
        if (alreadyInitialized) return ""

        val hasResourceOptions = runCatching {
            FirebaseOptions.fromResource(appContext) != null
        }.getOrDefault(false)

        return if (!hasResourceOptions) {
            "Firebase is not initialized: Firebase configuration resources from app/google-services.json " +
                "were missing when this APK was built (expected package: ${appContext.packageName}). " +
                "Ensure app/google-services.json is present in your repository/CI build and rebuild the APK."
        } else {
            "Firebase failed to initialize in process ${appContext.packageName}. Please restart the app and try again."
        }
    }
}
