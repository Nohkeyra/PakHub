package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.background.CacheHygieneWorker
import com.example.background.WawasanWork
import com.example.core.auth.SignedOutCache
import com.example.core.diagnostics.CrashLog
import com.example.di.AppContainer
import com.example.di.DefaultAppContainer
import com.example.feature.dish3d.DishCache
import com.example.push.PushManager
import com.example.widget.WidgetWallpaper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Restoran Wawasan native Android application entry point.
 */
class WawasanApplication : Application(), ImageLoaderFactory {

    lateinit var appContainer: AppContainer
        private set

    /** For short work that must finish after its screen has closed. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        SignedOutCache.watch(this)
        appContainer = DefaultAppContainer(this)
        PushManager.createChannel(this)
        WawasanWork.createReminderChannel(this)
        WawasanWork.scheduleAll(this)
        WidgetWallpaper.watch(this)
        scope.launch { DishCache.warmIndex(this@WawasanApplication) }
        scope.launch(Dispatchers.IO) { CrashLog.send(this@WawasanApplication) { appContainer.operationsApi } }
        scope.launch(Dispatchers.IO) {
            if (appContainer.reportOutbox.waiting().isNotEmpty()) WawasanWork.sendReports(this@WawasanApplication)
        }
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .memoryCache {
            MemoryCache.Builder(this)
                .maxSizePercent(IMAGE_MEMORY_PERCENT)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve(IMAGE_CACHE_DIR))
                .maxSizeBytes(IMAGE_DISK_CACHE_BYTES)
                .build()
        }
        .respectCacheHeaders(false)
        .crossfade(IMAGE_CROSSFADE_MS)
        .build()

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            DishCache.clear()
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        DishCache.clear()
    }

    private companion object {
        const val IMAGE_MEMORY_PERCENT = 0.25
        const val IMAGE_CACHE_DIR = CacheHygieneWorker.IMAGE_CACHE_DIR
        const val IMAGE_DISK_CACHE_BYTES = 24L * 1024L * 1024L
        const val IMAGE_CROSSFADE_MS = 160
    }
}
