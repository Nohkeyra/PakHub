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
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** How far a dish is taken apart. The last thing asked always wins, but a card that closes goes on closing. */
@Stable
internal class DishApart(private val scope: CoroutineScope) {
    private val opening = Animatable(0f)
    private val closeBlend = Animatable(0f)
    private var move: Job? = null
    private var pieceCount = 1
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
    val closeMix get() = closeBlend.value

    /** The animation timing follows the actual number of meshes in the selected dish. */
    fun setPieceCount(count: Int) {
        pieceCount = count.coerceAtLeast(1)
    }

    /** A dish with its own motion, such as one that opens as a picture, says how long it takes to open. */
    var fixedOpenMs: Int? = null

    /** And how long until it is whole. */
    var fixedCloseMs: Int? = null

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
        move = scope.launch {
            opening.snapTo(0f)
            closeBlend.snapTo(0f)
        }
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
        if (isAsked || open == 0f) {
            isWanted = false
            finish()
        } else {
            moveTo(false, ::finish)
        }
    }

    private fun moveTo(apart: Boolean, then: () -> Unit) {
        isWanted = apart
        move?.cancel()
        move = scope.launch {
            val currentOpen = opening.value
            val targetOpen = if (apart) 1f else 0f
            val targetMix = if (apart) 0f else 1f
            val left = abs(targetOpen - currentOpen)
            val duration = ((if (apart) expandDurationMs() else collapseDurationMs()) * left).roundToInt()
            val easing = if (apart) LinearEasing else COLLAPSE_EASING
            coroutineScope {
                launch {
                    // At rest (open == 0 or open >= 0.98), every piece sits at the same share under both
                    // schedules, so snapping preserves instant reversal order with zero visible pop.
                    if (currentOpen <= 0.001f || currentOpen >= 0.98f || duration == 0) {
                        closeBlend.snapTo(targetMix)
                    } else {
                        val blendMs = duration.coerceAtMost(REVERSE_BLEND_MS)
                        closeBlend.animateTo(targetMix, tween(blendMs, easing = LinearEasing))
                    }
                }
                launch {
                    opening.animateTo(targetOpen, tween(duration, easing = easing))
                }
            }
            then()
        }
    }

    private fun finish() = close.let { then ->
        close = null
        then?.invoke()
    }

    private fun expandDurationMs(): Int {
        fixedOpenMs?.let { return it }
        val share = ((pieceCount - MIN_PIECES).toFloat() / (MAX_PIECES - MIN_PIECES))
            .coerceIn(0f, 1f)
        return (MIN_EXPAND_MS + (MAX_EXPAND_MS - MIN_EXPAND_MS) * share).roundToInt()
    }

    private fun collapseDurationMs(): Int = fixedCloseMs ?: (expandDurationMs() * COLLAPSE_RATIO)
        .roundToInt()
        .coerceIn(MIN_COLLAPSE_MS, MAX_COLLAPSE_MS)

    private companion object {
        const val MIN_PIECES = 3
        const val MAX_PIECES = 29
        const val MIN_EXPAND_MS = 1_050
        const val MAX_EXPAND_MS = 1_350
        const val MIN_COLLAPSE_MS = 600
        const val MAX_COLLAPSE_MS = 800
        const val COLLAPSE_RATIO = 0.60f
        const val REVERSE_BLEND_MS = 260
        // DishMotion already applies smoothstep to share/out/rise; keep outer progress linear
        // so collapse doesn't double-ease and rush the opening frames.
        val COLLAPSE_EASING = LinearEasing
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
