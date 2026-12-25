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
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** How far a dish is taken apart. The last thing asked always wins, but a card that closes goes on closing. */
@Stable
internal class DishApart(private val scope: CoroutineScope) {
    private val opening = Animatable(0f)
    private var move: Job? = null
    private var close: (() -> Unit)? by mutableStateOf(null)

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

    /** Everything is where it was placed, so the names fit. */
    val isAtRest get() = isWanted && open >= DishMotion.APART

    /** The card has been told to close and waits for the dish to be whole. */
    val isClosing get() = close != null

    /** Whatever was apart is whole again, so the picture on the card comes back. */
    fun giveUp() {
        isUnavailable = true
        isReady = false
        isWanted = false
        move?.cancel()
        move = scope.launch { opening.snapTo(0f) }
        finish()
    }

    fun toggle() {
        isTouched = true
        show(!isWanted)
    }

    fun show(apart: Boolean) {
        if (!isReady || isClosing) return
        moveTo(apart) {}
    }

    /** The parts go back on the plate, then [then] closes the card. Asked a second time it closes at once. */
    fun close(then: () -> Unit) {
        isTouched = true
        val isAsked = isClosing
        close = then
        if (isAsked || open == 0f) finish() else moveTo(false, ::finish)
    }

    private fun moveTo(apart: Boolean, then: () -> Unit) {
        isWanted = apart
        move?.cancel()
        move = scope.launch {
            val left = abs((if (apart) 1f else 0f) - opening.value)
            opening.animateTo(if (apart) 1f else 0f, tween(((if (apart) OPEN_MS else CLOSE_MS) * left).toInt(), easing = LinearEasing))
            then()
        }
    }

    private fun finish() = close.let { then ->
        close = null
        then?.invoke()
    }

    private companion object {
        const val OPEN_MS = 1_400

        /** Seen every time a card closes, so it must never keep anyone waiting. */
        const val CLOSE_MS = 380
    }
}

@Composable
internal fun rememberDishApart(key: Any): DishApart {
    val scope = rememberCoroutineScope()
    return remember(key) { DishApart(scope) }
}

/** A tap anywhere, also on what takes taps for itself: a button or the card. Then it [isTaken]. */
internal suspend fun PointerInputScope.detectEveryTap(onTap: (at: Offset, isTaken: Boolean) -> Unit) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    val isTaken = down.isConsumed
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
        if (!change.pressed) {
            onTap(change.position, isTaken)
            break
        }
    }
}
