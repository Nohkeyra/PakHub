package com.example.feature.boxpreview

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.Choreographer
import android.view.TextureView
import com.example.R

/**
 * Shows the carton. Frames are drawn on their own thread and only while something moves:
 * a still carton costs no battery.
 */
@SuppressLint("ViewConstructor")
internal class KraftBoxTextureView(
    context: Context,
    private val onReady: () -> Unit,
    private val onUnavailable: () -> Unit,
    onClosed: () -> Unit,
) : TextureView(context), TextureView.SurfaceTextureListener {
    private val reportClosed = Runnable { onClosed() }

    /** Outlives the surface, so the carton comes back as it was after the app was in the background. */
    @Volatile
    private var wanted = BoxView()
    private val lean = PhoneLeanSensor(this) { yaw, tilt -> show(wanted.copy(leanYaw = yaw, leanTilt = tilt)) }
    private var loop: Loop? = null

    init {
        isOpaque = false
        surfaceTextureListener = this
    }

    private fun newRenderer() = KraftBoxRenderer(
        batik = { BitmapFactory.decodeResource(resources, R.drawable.batik_cloth) },
        onClosed = { post(reportClosed) },
    )

    /** The carton as the screen wants it. How the phone leans is known here only. */
    fun showCarton(view: BoxView) {
        lean.isWanted = !view.instant
        show(view.copy(leanYaw = wanted.leanYaw, leanTilt = wanted.leanTilt))
    }

    private fun show(view: BoxView) {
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

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = onReady()

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        lean.stop()
        loop?.stop()
        loop = null
        // The drawing thread still uses the surface; it lets go of it when it stops.
        return false
    }

    /** One surface with its own thread. Everything below [handler] runs on that thread. */
    private inner class Loop(private val surface: SurfaceTexture, width: Int, height: Int) : Choreographer.FrameCallback {
        private val thread = HandlerThread("kraft-box").apply { start() }
        private val handler = Handler(thread.looper)
        private var screen: Screen? = null

        // Never shared: the thread of an earlier surface may still be finishing its last frame.
        private var renderer = newRenderer()
        private var width = width
        private var height = height
        private var hasRetried = false
        private var isWaiting = false
        private var lastFrame = 0L

        init {
            handler.post(::open)
        }

        private fun open() {
            try {
                screen = Screen(surface)
                renderer.create()
                renderer.resize(width, height)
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
                renderer.resize(newWidth, newHeight)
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
            // After a rest the clock starts again, so nothing jumps.
            val seconds = if (lastFrame == 0L) 1 / 60f else ((now - lastFrame) / 1e9f).coerceIn(0f, 0.05f)
            try {
                val isMoving = renderer.draw(wanted, seconds)
                screen.swap()
                hasRetried = false
                lastFrame = if (isMoving) now else 0L
                if (isMoving) request()
            } catch (error: RuntimeException) {
                fail(error)
            }
        }

        /** Android may take the context away at any time, so one fresh start comes before giving up. */
        private fun fail(error: RuntimeException) {
            close()
            if (!hasRetried) {
                hasRetried = true
                Log.i("KraftBox", "Starting again", error)
                renderer = newRenderer()
                open()
                return
            }
            Log.w("KraftBox", "3D is not available", error)
            post(onUnavailable)
        }

        private fun close() {
            screen?.close()
            screen = null
        }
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
