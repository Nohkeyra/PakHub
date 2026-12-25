package com.example.core.scene3d

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.view.Choreographer
import android.view.TextureView

/**
 * Shows a 3D scene. Frames are drawn on their own thread and only while something moves:
 * a still scene costs no battery.
 */
@SuppressLint("ViewConstructor")
internal class SceneTextureView<View : Any>(
    context: Context,
    private val onReady: () -> Unit,
    private val onUnavailable: () -> Unit,
    /** Called on the drawing thread, again when Android took the graphics chip away. */
    private val newScene: () -> GlScene<View>,
    /** The same view, seen from a phone that leans. Without it the scene does not follow the phone. */
    private val leaning: ((View, yaw: Float, tilt: Float) -> View)? = null,
) : TextureView(context), TextureView.SurfaceTextureListener {
    /** Outlives the surface, so the scene comes back as it was after the app was in the background. */
    @Volatile
    private var wanted: View? = null
    private var leanYaw = 0f
    private var leanTilt = 0f
    private var asked: View? = null
    private val lean = PhoneLeanSensor(this) { yaw, tilt ->
        leanYaw = yaw
        leanTilt = tilt
        show()
    }
    private var loop: Loop? = null

    /** The screen has shown a frame. Until then a still scene is drawn again, because one lost frame would hide it for good. */
    @Volatile
    private var isSeen = false

    init {
        isOpaque = false
        surfaceTextureListener = this
    }

    /** The scene as the screen wants it. How the phone leans is known here only. */
    fun showScene(view: View, isStill: Boolean) {
        lean.isWanted = leaning != null && !isStill
        asked = view
        show()
    }

    private fun show() {
        val view = asked?.let { leaning?.invoke(it, leanYaw, leanTilt) ?: it }
        if (view == wanted) return
        wanted = view
        loop?.wake()
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        loop = Loop(surface, width, height)
        lean.start()
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        loop?.resize(width, height)
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE && loop != null) lean.start() else lean.stop()
    }

    /** Android calls this in the middle of drawing the screen, so the news waits until that is done. */
    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
        if (isSeen) return
        isSeen = true
        Log.i("Scene3D", "On the screen")
        post(onReady)
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        lean.stop()
        loop?.stop()
        loop = null
        // The drawing thread still uses the surface; it lets go of it when it stops.
        return false
    }

    /** One surface with its own thread. Everything below [handler] runs on that thread. */
    private inner class Loop(private val surface: SurfaceTexture, width: Int, height: Int) : Choreographer.FrameCallback {
        private val thread = HandlerThread("scene-3d").apply { start() }
        private val handler = Handler(thread.looper)
        private var screen: Screen? = null

        // Never shared: the thread of an earlier surface may still be finishing its last frame.
        private var scene = newScene()
        private var width = width
        private var height = height
        private var hasRetried = false
        private var isWaiting = false
        private var lastFrame = 0L
        private var unseenFrames = 0
        private val started = SystemClock.uptimeMillis()

        init {
            handler.post(::open)
        }

        private fun open() {
            try {
                screen = Screen(surface)
                scene.create()
                scene.resize(width, height)
                request()
            } catch (error: RuntimeException) {
                fail(error)
            }
        }

        fun wake() {
            handler.post(::request)
        }

        fun resize(newWidth: Int, newHeight: Int) {
            handler.post {
                width = newWidth
                height = newHeight
                scene.resize(newWidth, newHeight)
                request()
            }
        }

        fun stop() {
            handler.post {
                close()
                surface.release()
            }
            thread.quitSafely()
        }

        private fun request() {
            if (isWaiting || screen == null) return
            isWaiting = true
            Choreographer.getInstance().postFrameCallback(this)
        }

        override fun doFrame(now: Long) {
            isWaiting = false
            val screen = screen ?: return
            val view = wanted ?: return
            // After a rest the clock starts again, so nothing jumps.
            val seconds = if (lastFrame == 0L) 1 / 60f else ((now - lastFrame) / 1e9f).coerceIn(0f, 0.05f)
            try {
                val isMoving = scene.draw(view, seconds)
                screen.swap()
                hasRetried = false
                lastFrame = if (isMoving) now else 0L
                if (unseenFrames == 0) Log.i("Scene3D", "First frame after ${SystemClock.uptimeMillis() - started} ms")
                if (isMoving || (!isSeen && unseenFrames < MOST_UNSEEN)) request()
                unseenFrames++
            } catch (error: RuntimeException) {
                fail(error)
            }
        }

        /** Android may take the context away at any time, so one fresh start comes before giving up. */
        private fun fail(error: RuntimeException) {
            close()
            if (!hasRetried) {
                hasRetried = true
                Log.i("Scene3D", "Starting again", error)
                scene = newScene()
                open()
                return
            }
            Log.w("Scene3D", "3D is not available", error)
            post(onUnavailable)
        }

        private fun close() {
            screen?.close()
            screen = null
        }
    }

    private companion object {
        /** About two seconds: an app that went to the background is not drawn for ever. */
        const val MOST_UNSEEN = 120
    }

    /** The link between OpenGL and one surface. */
    private class Screen(surface: SurfaceTexture) {
        private val display: EGLDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        private var context: EGLContext = EGL14.EGL_NO_CONTEXT
        private var window: EGLSurface = EGL14.EGL_NO_SURFACE

        init {
            check(EGL14.eglInitialize(display, IntArray(2), 0, IntArray(2), 1)) { "No display" }
            try {
                val config = checkNotNull(config(depth = 24, samples = 4) ?: config(24, 0) ?: config(16, 0)) { "No format" }
                val version = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
                context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, version, 0)
                window = EGL14.eglCreateWindowSurface(display, config, surface, intArrayOf(EGL14.EGL_NONE), 0)
                check(EGL14.eglMakeCurrent(display, window, window, context)) { "No context" }
            } catch (error: RuntimeException) {
                close()
                throw error
            }
        }

        private fun config(depth: Int, samples: Int): EGLConfig? {
            val wanted = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
                EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, depth, EGL14.EGL_SAMPLE_BUFFERS, if (samples > 0) 1 else 0, EGL14.EGL_SAMPLES, samples,
                EGL14.EGL_NONE,
            )
            val found = arrayOfNulls<EGLConfig>(1)
            val count = IntArray(1)
            EGL14.eglChooseConfig(display, wanted, 0, found, 0, 1, count, 0)
            return found[0].takeIf { count[0] > 0 }
        }

        fun swap() = check(EGL14.eglSwapBuffers(display, window)) { "Lost the surface: ${EGL14.eglGetError()}" }

        fun close() {
            // The display is shared with the rest of the app, so it is not terminated.
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (window != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, window)
            if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
            EGL14.eglReleaseThread()
        }
    }
}
