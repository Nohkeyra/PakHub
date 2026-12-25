package com.example.core.scene3d

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.LifecycleStartEffect
import kotlin.math.abs
import kotlin.math.exp

/**
 * How far the phone leans away from the way it is held. The way it is held is wherever it rests for
 * a few seconds, so the carton is straight on a table, in bed and at a desk.
 */
internal class PhoneLean {
    var yaw = 0f
        private set
    var tilt = 0f
        private set

    /** Turns about the width and the height of the screen, in radians, right-handed, since [seconds] ago. */
    fun add(aboutWidth: Float, aboutHeight: Float, seconds: Float) {
        val keep = exp(-seconds / REST_SECONDS)
        yaw = ((yaw - aboutHeight * SHARE) * keep).coerceIn(-MOST, MOST)
        tilt = ((tilt - aboutWidth * SHARE) * keep).coerceIn(-MOST, MOST)
    }

    companion object {
        /** About 15 degrees: enough to feel depth, never enough to lose the dish. */
        const val MOST = 0.26f
        const val SHARE = 0.7f
        const val REST_SECONDS = 5f

        /** The sensor speaks of the phone upright; on its side, width and height trade places. */
        fun onScreen(aboutX: Float, aboutY: Float, rotation: Int): Pair<Float, Float> = when (rotation) {
            Surface.ROTATION_90 -> aboutY to -aboutX
            Surface.ROTATION_180 -> -aboutX to -aboutY
            Surface.ROTATION_270 -> -aboutY to aboutX
            else -> aboutX to aboutY
        }
    }
}

/** Listens only while the carton is on screen. A phone without this sensor just keeps the finger. */
internal class PhoneLeanSensor(private val view: View, private val onLean: (yaw: Float, tilt: Float) -> Unit) : SensorEventListener {
    private val manager = view.context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val sensor = manager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
    private val lean = PhoneLean()
    private var before = FloatArray(9)
    private var now = FloatArray(9)
    private val change = FloatArray(3)
    private var lastTime = 0L
    private var shownYaw = 0f
    private var shownTilt = 0f
    private var isListening = false

    var isWanted = false
        set(value) {
            if (field == value) return
            field = value
            if (value && view.isAttachedToWindow && view.windowVisibility == View.VISIBLE) start() else if (!value) stop()
        }

    fun start() {
        if (!isWanted || isListening || sensor == null) return
        lastTime = 0L
        isListening = manager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME) == true
    }

    fun stop() {
        if (isListening) manager?.unregisterListener(this)
        isListening = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        SensorManager.getRotationMatrixFromVector(now, event.values)
        if (lastTime != 0L) {
            SensorManager.getAngleChange(change, now, before)
            val (aboutWidth, aboutHeight) = PhoneLean.onScreen(change[1], change[2], view.display?.rotation ?: Surface.ROTATION_0)
            lean.add(aboutWidth, aboutHeight, (event.timestamp - lastTime) / 1e9f)
            // A hand is never quite still; only what the eye can see is worth a new frame.
            if (abs(lean.yaw - shownYaw) + abs(lean.tilt - shownTilt) > 0.003f) {
                shownYaw = lean.yaw
                shownTilt = lean.tilt
                onLean(shownYaw, shownTilt)
            }
        }
        lastTime = event.timestamp
        before = now.also { now = before }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}

/** How far the phone leans, from -1 to 1 to the right and down, for something that should seem nearer than the page. */
@Composable
internal fun rememberLean(isStill: Boolean): State<Offset> {
    val view = LocalView.current
    val lean = remember { mutableStateOf(Offset.Zero) }
    LifecycleStartEffect(view, isStill) {
        val sensor = PhoneLeanSensor(view) { yaw, tilt -> lean.value = Offset(-yaw, tilt) / PhoneLean.MOST }
        sensor.isWanted = !isStill
        sensor.start()
        onStopOrDispose { sensor.stop() }
    }
    return lean
}
