package com.example.feature.opener

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.withTranslation
import com.example.R
import com.example.core.designsystem.WawasanMotion
import kotlin.math.min
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Android 12 already shows the finished icon while the app starts, so the brush begins on top of it. */
val startsFromIcon = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

private const val HOLD_MS = 120f
private const val REVEAL_MS = HOLD_MS + IconDrawing.DONE_MS + 80f

/** A phone that is busy starting the app may drop pictures. The pens then wait instead of jumping ahead. */
private const val LONGEST_STEP_MS = 34f

/** The icon is drawn once a day, when the app is opened by its own icon. Whoever comes for an order or a page goes straight there. */
fun isOpenerDue(context: Context, intent: Intent, isNewStart: Boolean, lastSeen: String?, today: String): Boolean =
    isNewStart && lastSeen != today &&
        intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_LAUNCHER) &&
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f

/**
 * Draws the app's icon by hand over the first page, which loads underneath in the meantime. A tap ends it.
 * [content] learns when it comes into view. [onReady] is called when the first picture can be shown.
 */
@Composable
fun Opener(isDue: Boolean, onReady: () -> Unit, onSeen: () -> Unit, content: @Composable (isInView: Boolean) -> Unit) {
    var isRunning by remember { mutableStateOf(isDue) }
    var isInView by remember { mutableStateOf(!isDue) }
    val ready by rememberUpdatedState(onReady)
    val seen by rememberUpdatedState(onSeen)
    Box {
        content(isInView)
        if (isRunning) {
            Drawing(onReady = { ready(); seen() }, onReveal = { isInView = true }, onEnd = { isInView = true; isRunning = false })
        }
    }
    LaunchedEffect(Unit) { if (!isDue) ready() }
}

@Composable
private fun Drawing(onReady: () -> Unit, onReveal: () -> Unit, onEnd: () -> Unit) {
    val resources = LocalContext.current.resources
    val night = colorResource(R.color.wawasan_dark_bg)
    val ground = resources.getColor(R.color.launcher_ground, null)
    var drawing by remember { mutableStateOf<IconDrawing?>(null) }
    var time by remember { mutableFloatStateOf(0f) }
    var leaving by remember { mutableFloatStateOf(0f) }
    var isSkipped by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        try {
            drawing = withContext(Dispatchers.Default) { IconDrawing.read(resources, ground) }
        } catch (stopped: CancellationException) {
            throw stopped
        } catch (_: Exception) {
            // An ornament must never keep anyone out of the app.
            onReady()
            onEnd()
            return@LaunchedEffect
        }
        // Ready only in the first frame, back on the screen's own thread: the page and the pens then begin together.
        var last = withFrameNanos { it }
        onReady()
        suspend fun step() = withFrameNanos { now -> min((now - last) / 1_000_000f, LONGEST_STEP_MS).also { last = now } }
        while (time < REVEAL_MS && !isSkipped) time += step()
        onReveal()
        while (leaving < 1f) leaving += step() / WawasanMotion.STANDARD
        onEnd()
    }
    Canvas(
        Modifier
            .fillMaxSize()
            .testTag("opener")
            .pointerInput(Unit) { detectTapGestures(onPress = { isSkipped = true }) }
            .graphicsLayer { alpha = (1f - leaving).coerceAtLeast(0f) }
            .background(night),
    ) {
        drawing?.let { drawOpener(it, time) }
    }
}

/** The icon in the middle of the whole screen, as large as Android draws it while the app starts. */
fun DrawScope.drawOpener(drawing: IconDrawing, time: Float) {
    val side = 288.dp.toPx()
    drawIntoCanvas { canvas ->
        canvas.nativeCanvas.withTranslation((size.width - side) / 2, (size.height - side) / 2) {
            scale(side / IconDrawing.SHEET, side / IconDrawing.SHEET)
            drawing.draw(this, time - HOLD_MS, startsFromIcon)
        }
    }
}
