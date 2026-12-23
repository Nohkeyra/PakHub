package com.example.widget

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.annotation.RequiresApi
import com.example.WawasanApplication
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The wallpaper as it fills the screen: small and blurred already, so three widgets cost one read. */
class WallpaperScene(val pixels: IntArray, val width: Int, val height: Int)

/**
 * The home screen wallpaper for the frosted glass. Android gives no blur to widgets and lets an app
 * read the wallpaper only with "All files access", so this is off until the user chooses that style.
 */
object WidgetWallpaper {
    private const val SCENE_WIDTH = 180
    private const val BLUR = 3

    private class Known(val id: Int, val screen: Pair<Int, Int>, val scene: WallpaperScene?)

    private val mutex = Mutex()
    private var known: Known? = null

    val isSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    val isAllowed: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()

    /** Null without the permission, and with a live wallpaper, which has no picture to read. */
    suspend fun scene(context: Context): WallpaperScene? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || !isAllowed) return null
        return withContext(Dispatchers.IO) {
            mutex.withLock {
                val manager = WallpaperManager.getInstance(context)
                val id = manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM)
                val bounds = context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
                val screen = bounds.width() to bounds.height()
                known?.takeIf { it.id == id && it.screen == screen }?.let { return@withLock it.scene }
                val scene = try {
                    read(manager, screen)
                } catch (_: Exception) {
                    // The widget shows the plain glass; a phone maker may refuse this in its own way.
                    null
                }
                known = Known(id, screen, scene)
                scene
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    @Suppress("MissingPermission")
    private fun read(manager: WallpaperManager, screen: Pair<Int, Int>): WallpaperScene? {
        if (manager.wallpaperInfo != null) return null
        fun decode(options: BitmapFactory.Options): Bitmap? =
            manager.getWallpaperFile(WallpaperManager.FLAG_SYSTEM)?.use {
                BitmapFactory.decodeFileDescriptor(it.fileDescriptor, null, options)
            }
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        decode(options)
        if (options.outWidth <= 0) return null
        options.inJustDecodeBounds = false
        options.inSampleSize = max(1, options.outWidth / (SCENE_WIDTH * 3))
        val picture = decode(options) ?: return null
        return sceneOf(picture, screen.first, screen.second)
    }

    /** Fills the screen from the middle, the way the home screen shows the wallpaper. */
    internal fun sceneOf(picture: Bitmap, screenWidth: Int, screenHeight: Int): WallpaperScene {
        val width = SCENE_WIDTH
        val height = (SCENE_WIDTH.toFloat() * screenHeight / screenWidth).roundToInt()
        val scale = max(width.toFloat() / picture.width, height.toFloat() / picture.height)
        val left = (width - picture.width * scale) / 2
        val top = (height - picture.height * scale) / 2
        val small = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(small).drawBitmap(
            picture, null, RectF(left, top, left + picture.width * scale, top + picture.height * scale), Paint(Paint.FILTER_BITMAP_FLAG),
        )
        val pixels = IntArray(width * height)
        small.getPixels(pixels, 0, width, 0, 0, width, height)
        return WallpaperScene(blur(pixels, width, height, BLUR), width, height)
    }

    /** Draws the widgets again when the wallpaper changes while the app is in memory; otherwise their next update does. */
    fun watch(app: WawasanApplication) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        WallpaperManager.getInstance(app).addOnColorsChangedListener(
            { _, which ->
                if (which and WallpaperManager.FLAG_SYSTEM != 0 && isAllowed) app.scope.launch { OrderWidgets.redraw(app) }
            },
            Handler(Looper.getMainLooper()),
        )
    }
}
