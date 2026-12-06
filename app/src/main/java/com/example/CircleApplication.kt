package com.example

import android.app.Application
import com.example.core.CircleNotificationManager
import com.example.core.FirebaseInitHelper
import com.example.core.PresenceManager

class CircleApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseInitHelper.ensureInitialized(applicationContext)
        CircleNotificationManager.createNotificationChannels(applicationContext)
        PresenceManager.initialize(applicationContext)
    }
}
