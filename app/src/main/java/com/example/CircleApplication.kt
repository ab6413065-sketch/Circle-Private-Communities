package com.example

import android.app.Application
import com.example.core.FirebaseInitHelper

class CircleApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseInitHelper.ensureInitialized(applicationContext)
    }
}
