package com.example.feature.opener

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.R
import com.example.core.designsystem.WawasanMotion
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The finished icon rests for a moment, until its sound has ended. */
private const val ZOOM_AT_MS = IconDrawing.DONE_MS + 130f

/** The way through the icon to the page. */
private const val ZOOM_MS = 650f

/**
 * The writing leaves the circle first and the yellow ground after it, each over [FADE] of the way. Letters over the
 * words of the page would read as a fault.
 */
private const val LETTERS_LEAVE_AT = 0.15f
private const val GROUND_LEAVES_AT = 0.45f
private const val FADE = 0.3f

/** How small the page is when the way through the icon begins; it comes forward to its full size. */
private const val PAGE_FROM = 0.92f

private val ZoomEasing = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)

/** The size of the page [way] of the way through the icon: full before and after it. */
private fun pageSize(way: Float) = if (way > 0f && way < 1f) PAGE_FROM + (1f - PAGE_FROM) * ZoomEasing.transform(way) else 1f

/** A phone that is busy starting the app may drop pictures. The pens then wait instead of jumping ahead. */
private const val LONGEST_STEP_MS = 34f

/** How far the picture may fall behind its sound before it catches up. */
private const val LAG_MS = 120f

/** The icon is drawn once a day, when the app is opened by its own icon. Whoever comes for an order or a page goes straight there. */
fun isOpenerDue(context: Context, intent: Intent, isNewStart: Boolean, lastSeen: String?, today: String): Boolean =
    isNewStart && lastSeen != today &&
        intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_LAUNCHER) &&
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f

/** The pencil is heard only while it [isOn] in Settings, and on a phone that rings, never on one set to silent or vibrate. */
fun isSoundWanted(context: Context, isOn: Boolean): Boolean =
    isOn && context.getSystemService(AudioManager::class.java).ringerMode == AudioManager.RINGER_MODE_NORMAL

/** Played like a sound of the phone itself, so it follows that volume and leaves other music playing. */
private fun pencilSound(context: Context): MediaPlayer? = try {
    val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    val session = context.getSystemService(AudioManager::class.java).generateAudioSessionId()
    MediaPlayer.create(context, R.raw.opener_pencil, attributes, session)
} catch (_: Exception) {
    // An ornament must never keep anyone out of the app.
    null
}

/**
 * Draws the app's icon by hand over the first page, which loads underneath in the meantime, then goes into the icon
 * and out on that page. A tap ends it.
 * [content] learns when it comes into view. [onReady] is called when the first picture can be shown.
 */
@Composable
fun Opener(isDue: Boolean, onReady: () -> Unit, onSeen: () -> Unit, hasSound: Boolean = true, content: @Composable (isInView: Boolean) -> Unit) {
    var isRunning by remember { mutableStateOf(isDue) }
    var isInView by remember { mutableStateOf(!isDue) }
    val zoom = remember { mutableFloatStateOf(0f) }
    val ready by rememberUpdatedState(onReady)
    val seen by rememberUpdatedState(onSeen)
    Box {
        Box(
            Modifier.graphicsLayer {
                scaleX = pageSize(zoom.floatValue)
                scaleY = scaleX
            },
        ) { content(isInView) }
        if (isRunning) {
            Drawing(zoom, hasSound, onReady = { ready(); seen() }, onReveal = { isInView = true }, onEnd = { isInView = true; isRunning = false })
        }
    }
    LaunchedEffect(Unit) { if (!isDue) ready() }
}

@Composable
private fun Drawing(zoom: MutableFloatState, hasSound: Boolean, onReady: () -> Unit, onReveal: () -> Unit, onEnd: () -> Unit) {
    val context = LocalContext.current
    val resources = context.resources
    val night = colorResource(R.color.wawasan_dark_bg)
    val ground = resources.getColor(R.color.launcher_ground, null)
    var drawing by remember { mutableStateOf<IconDrawing?>(null) }
    var sound by remember { mutableStateOf<MediaPlayer?>(null) }
    var time by remember { mutableFloatStateOf(0f) }
    var leaving by remember { mutableFloatStateOf(0f) }
    var isSkipped by remember { mutableStateOf(false) }
    fun hush() {
        sound?.takeIf { it.isPlaying }?.pause()
    }
    fun skip() {
        // Once on the way into the icon, the page is nearly there.
        if (zoom.floatValue > 0f) return
        isSkipped = true
        hush()
    }
    DisposableEffect(Unit) {
        onDispose {
            sound?.release()
            sound = null
        }
    }
    // Whoever leaves the app in the middle does not want to hear the rest.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        skip()
        hush()
    }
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
        if (isSoundWanted(context, hasSound)) sound = pencilSound(context)
        // Ready only in the first frame, back on the screen's own thread: the page and the pens then begin together.
        var last = withFrameNanos { it }
        onReady()
        suspend fun step() = withFrameNanos { now -> min((now - last) / 1_000_000f, LONGEST_STEP_MS).also { last = now } }
        // The page underneath is built in the first frames. Picture and sound begin after them, together.
        repeat(2) { withFrameNanos { last = it } }
        if (!isSkipped) sound?.start()
        while (time < ZOOM_AT_MS && !isSkipped) {
            time += step()
            sound?.takeIf { it.isPlaying }?.let { time = max(time, it.currentPosition - LAG_MS) }
        }
        if (isSkipped) {
            onReveal()
            while (leaving < 1f) leaving += step() / WawasanMotion.STANDARD
        } else {
            while (zoom.floatValue < 1f) zoom.floatValue = min(1f, zoom.floatValue + step() / ZOOM_MS)
            // Only now: a locked app asks for the finger as soon as its page is in view.
            onReveal()
        }
        onEnd()
    }
    Canvas(
        Modifier
            .fillMaxSize()
            .testTag("opener")
            .pointerInput(Unit) { detectTapGestures(onPress = { skip() }) }
            .graphicsLayer { alpha = (1f - leaving).coerceAtLeast(0f) },
    ) {
        val icon = drawing
        if (icon == null) drawRect(night) else drawOpener(icon, time, night, zoom.floatValue)
    }
}

/**
 * The night of the opening with the icon in its middle, [time] ms after the pencil began. With [zoom], from 0 to 1,
 * the view goes into the icon: its circle grows past the screen, the icon fades and the page shows through.
 */
fun DrawScope.drawOpener(drawing: IconDrawing, time: Float, night: Color, zoom: Float = 0f) {
    // As large as Android draws an icon while it starts an app.
    val side = 288.dp.toPx()
    val radius = side / 3
    val eased = ZoomEasing.transform(zoom)
    // The circle grows by the same share each moment, which the eye reads as one even movement towards it.
    val grown = ((hypot(size.width, size.height) / 2 + 2f) / radius).pow(eased)
    if (zoom <= 0f) drawRect(night)
    val shown = 1f - ((zoom - GROUND_LEAVES_AT) / FADE).coerceIn(0f, 1f)
    if (shown > 0f) {
        val letters = 1f - ((zoom - LETTERS_LEAVE_AT) / FADE).coerceIn(0f, 1f)
        drawIcon(drawing, time, grown * side / IconDrawing.SHEET, shown, letters)
    }
    if (zoom <= 0f || zoom >= 1f) return
    // On top of the icon: the page is seen only where the circle and the page, still a little small, both are.
    // A hair inside both, so that no light shows at either edge.
    val circle = Path().apply { addOval(Rect(center, radius * grown - 1f)) }
    val page = Path().apply {
        val half = Offset(center.x * pageSize(zoom) - 1f, center.y * pageSize(zoom) - 1f)
        addRoundRect(RoundRect(Rect(center - half, center + half), CornerRadius(32.dp.toPx() * (1f - eased))))
    }
    val window = Path().apply { op(circle, page, PathOperation.Intersect) }
    val whole = Path().apply { addRect(size.toRect()) }
    drawPath(Path().apply { op(whole, window, PathOperation.Difference) }, night)
}

/** The icon [scale] times its sheet in the middle, [shown] from 0 to 1. */
private fun DrawScope.drawIcon(drawing: IconDrawing, time: Float, scale: Float, shown: Float, letters: Float) {
    drawIntoCanvas { canvas ->
        val sheet = canvas.nativeCanvas
        val saved = if (shown < 1f) sheet.saveLayerAlpha(null, (shown * 255).toInt()) else sheet.save()
        sheet.translate(center.x, center.y)
        sheet.scale(scale, scale)
        sheet.translate(-IconDrawing.SHEET / 2, -IconDrawing.SHEET / 2)
        drawing.draw(sheet, time, letters)
        sheet.restoreToCount(saved)
    }
}
