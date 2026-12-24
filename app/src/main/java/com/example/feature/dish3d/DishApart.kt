package com.example.feature.dish3d

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import com.example.core.designsystem.WawasanMotion
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** How far a dish is taken apart and turned, by the finger or by itself. The last thing asked always wins. */
@Stable
internal class DishApart(private val scope: CoroutineScope) {
    private val opening = Animatable(0f)
    private val turning = Animatable(0f)
    private var move: Job? = null
    private var spin: Job? = null

    /** The scene has been drawn once, so the picture may leave. */
    var isReady by mutableStateOf(false)

    /** This phone cannot draw it: the card stays as it is for other dishes. */
    var isUnavailable by mutableStateOf(false)
        private set

    /** Someone used the dish, so it no longer opens by itself. */
    var isTouched = false
        private set

    /** Where it is going, not where it is. */
    var isWanted by mutableStateOf(false)
        private set

    val open get() = opening.value
    val turn get() = turning.value

    /** Everything stands where it was placed, so the names fit. */
    val isAtRest get() = open >= DishMotion.APART && abs(turn - DishMotion.nearestFront(turn)) < 0.12f

    /** Whatever was apart is whole again, so the picture on the card comes back. */
    fun giveUp() {
        isUnavailable = true
        isReady = false
        isWanted = false
        move?.cancel()
        move = scope.launch { opening.snapTo(0f) }
    }

    fun toggle() {
        isTouched = true
        show(!isWanted)
    }

    fun show(apart: Boolean) {
        if (!isReady) return
        isWanted = apart
        move?.cancel()
        move = scope.launch {
            val left = abs((if (apart) 1f else 0f) - opening.value)
            opening.animateTo(if (apart) 1f else 0f, tween(((if (apart) OPEN_MS else CLOSE_MS) * left).toInt(), easing = LinearEasing))
        }
    }

    /** The finger holds the dish at [open]. */
    fun hold(open: Float) {
        if (!isReady) return
        isTouched = true
        move?.cancel()
        move = scope.launch { opening.snapTo(open.coerceIn(0f, 1f)) }
    }

    /** The finger left: it goes to the nearer end. */
    fun release() = show(opening.value > 0.5f)

    fun turnBy(radians: Float) {
        isTouched = true
        spin?.cancel()
        val to = turning.value + radians
        spin = scope.launch { turning.snapTo(to) }
    }

    fun turnBack() {
        spin?.cancel()
        spin = scope.launch { turning.animateTo(DishMotion.nearestFront(turning.value), tween(WawasanMotion.GRAND, easing = WawasanMotion.Emphasized)) }
    }

    private companion object {
        const val OPEN_MS = 1_700
        const val CLOSE_MS = 1_100
    }
}

@Composable
internal fun rememberDishApart(key: Any): DishApart {
    val scope = rememberCoroutineScope()
    return remember(key) { DishApart(scope) }
}

/** Up and down takes the dish apart and puts it together, sideways turns it, a tap is for [onTap]. */
internal suspend fun PointerInputScope.moveDish(apart: DishApart, onTap: (at: Offset, isTaken: Boolean) -> Unit) = awaitEachGesture {
    // A stroke may begin anywhere, on the card too; a tap may already be taken by a button or by the card.
    val down = awaitFirstDown(requireUnconsumed = false)
    val isTaken = down.isConsumed
    val start = apart.open
    val travel = TRAVEL * density
    val slop = viewConfiguration.touchSlop
    var isUpright: Boolean? = null
    var last = down.position
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
        val moved = change.position - down.position
        if (isUpright == null && moved.getDistance() > slop) isUpright = abs(moved.y) >= abs(moved.x)
        when (isUpright) {
            true -> apart.hold(start - moved.y / travel)
            false -> if (apart.open > 0f) apart.turnBy((change.position.x - last.x) / (TURN * density))
            null -> Unit
        }
        last = change.position
        if (isUpright != null) change.consume()
        if (!change.pressed) {
            if (isUpright == null) onTap(change.position, isTaken)
            break
        }
    }
    if (isUpright == true) apart.release() else if (isUpright == false) apart.turnBack()
}

/** So many dp of the finger take the dish fully apart, and so many turn it by one radian. */
private const val TRAVEL = 320
private const val TURN = 70
