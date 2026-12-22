package com.example

import android.app.Application
import com.example.di.AppContainer
import com.example.di.DefaultAppContainer
import com.example.push.PushManager

/**
 * Restoran Wawasan native Android application entry point.
 */
class WawasanApplication : Application() {

    lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        appContainer = DefaultAppContainer(this)
        PushManager.createChannel(this)
    }
}
