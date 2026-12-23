package com.example

import android.app.Application
import com.example.di.AppContainer
import com.example.di.DefaultAppContainer
import com.example.push.PushManager
import com.example.widget.WidgetWallpaper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Restoran Wawasan native Android application entry point.
 */
class WawasanApplication : Application() {

    lateinit var appContainer: AppContainer
        private set

    /** For short work that must finish after its screen has closed. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        appContainer = DefaultAppContainer(this)
        PushManager.createChannel(this)
        WidgetWallpaper.watch(this)
    }
}
