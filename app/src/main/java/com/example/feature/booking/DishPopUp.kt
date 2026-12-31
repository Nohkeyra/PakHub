package com.example.feature.booking

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.Button
import com.example.core.designsystem.SoftButton
import com.example.core.designsystem.WawasanMotion
import com.example.core.designsystem.plateShadow
import com.example.core.designsystem.rememberInstant
import com.example.core.scene3d.rememberLean
import com.example.domain.booking.MenuDish
import com.example.feature.dish3d.DishApart
import com.example.feature.dish3d.DishBurst
import com.example.feature.dish3d.DishBurstNames
import com.example.feature.dish3d.DishBurstScene
import com.example.feature.dish3d.DishBurstView
import com.example.feature.dish3d.DishCache
import com.example.feature.dish3d.DishCrumbs
import com.example.feature.dish3d.DishEgg
import com.example.feature.dish3d.DishEggScene
import com.example.feature.dish3d.DishFrame
import com.example.feature.dish3d.DishMotion
import com.example.feature.dish3d.DishMotion.Companion.mix
import com.example.feature.dish3d.DishMotion.Companion.smooth
import com.example.feature.dish3d.DishNames
import com.example.feature.dish3d.DishPieces
import com.example.feature.dish3d.DishScene
import com.example.feature.dish3d.DishSparkles
import com.example.feature.dish3d.DishStageGlow
import com.example.feature.dish3d.DishView
import com.example.feature.dish3d.detectEveryTap
import com.example.feature.dish3d.partName
import com.example.feature.dish3d.rememberDishApart
import com.example.feature.dish3d.rememberDishSound
import com.example.ui.theme.WawasanTheme
import kotlinx.coroutines.delay

/**
 * What the menu leaves out of a dish, in a card as large as its words; a long press on the dish opens it.
 * Null in place of [onToggle] leaves the button out.
 * A dish that was cut into its parts comes apart above the card, an egg cracks over the fried egg; the others only lean with the phone.
 */
@Composable
internal fun DishPopUp(
    dish: MenuDish,
    english: Boolean,
    isChosen: Boolean,
    onToggle: (() -> Unit)?,
    onClose: () -> Unit,
    pictureModifier: Modifier,
    apart: DishApart = rememberDishApart(dish.id),
    /** What lies behind the card while the dish is whole. */
    ground: Color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.64f),
    /** A dish on its way in or out stays whole. */
    isStill: Boolean = true,
) {
    // Whole again first: it then flies back to its place on the menu.
    val close = { apart.close(onClose) }
    BackHandler(onBack = close)
    val assets = LocalContext.current.assets
    val burst = remember(dish.image) { DishBurst.find(assets, dish.image) }
    val pieces = remember(dish.image) { if (burst != null) null else DishPieces.find(assets, dish.image)?.let { DishCache.pieces(assets, it) } }
    val isEgg = DishEgg.isFor(dish.image)
    LaunchedEffect(apart, pieces, burst) {
        apart.setPieceCount(pieces?.pieces?.size ?: 1)
        apart.fixedOpenMs = if (burst != null) DishBurst.OPEN_MS else DishEgg.OPEN_MS.takeIf { isEgg }
    }
    val instant = rememberInstant()
    val lean by rememberLean(isStill = instant)
    var cardHeight by remember(dish.id) { mutableIntStateOf(0) }
    val name = dish.name(english)
    var isShownChosen by remember(dish.id) { mutableStateOf(isChosen) }
    if (!apart.isClosing) isShownChosen = isChosen
    var isPictureMissing by remember(dish.id) { mutableStateOf(false) }
    val words: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                name,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            if (dish.description(english).isNotBlank()) {
                Text(
                    dish.description(english),
                    style = MaterialTheme.typography.bodyLarge,
                    color = WawasanTheme.colors.textMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            if (burst != null && burst.also.isNotEmpty()) {
                // A guest with an allergy must find it here even when the picture leaves it out.
                Text(
                    stringResource(R.string.dish_also, burst.also.joinToString { DishBurst.word(assets, it, english) }),
                    style = MaterialTheme.typography.bodyMedium,
                    color = WawasanTheme.colors.textMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            val button = Modifier.padding(top = 24.dp).fillMaxWidth().heightIn(min = 52.dp).testTag("dish_choose")
            // Chosen at once, so a phone turned meanwhile forgets nothing; a second tap does not undo it.
            val press = { if (!apart.isClosing) { onToggle?.invoke(); close() } }
            if (onToggle != null && isShownChosen) {
                SoftButton(onClick = press, modifier = button) { Text(stringResource(R.string.dish_remove), textAlign = TextAlign.Center) }
            } else if (onToggle != null) {
                Button(onClick = press, modifier = button) { Text(stringResource(R.string.dish_choose), textAlign = TextAlign.Center) }
            }
        }
    }
    val picture: @Composable (Modifier) -> Unit = { modifier ->
        DishPicture(
            dish.image,
            dish.category,
            modifier
                .graphicsLayer {
                    // The fried egg stays on its plate while the other egg cracks above it.
                    alpha = if (isEgg) 1f else 1 - smooth((apart.open - 0.004f) / 0.07f)
                    translationX = 12.dp.toPx() * lean.x
                    translationY = 12.dp.toPx() * lean.y
                }
                .then(pictureModifier),
            sign = 48.dp,
            shadow = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) 0.42f else 0.26f,
            onMissing = { isPictureMissing = true },
        )
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().testTag("dish_details").semantics { paneTitle = name },
        contentAlignment = Alignment.Center,
    ) {
        // On a phone held sideways the plate stands beside the words, so the button stays in sight.
        val isLow = maxHeight < 480.dp && maxWidth > maxHeight
        // Room beside the plate for the button that closes the card, on a narrow phone too.
        val plate = minOf(maxHeight * 0.4f, (maxWidth - 152.dp) / 1.17f).coerceIn(120.dp, 240.dp)
        // The dish stands out of its card, as on the menu. The sign for a missing picture stays inside.
        val rise = if (isLow || isPictureMissing) 0.dp else plate * 0.48f
        val density = LocalDensity.current
        val frame = remember(constraints, cardHeight, plate, rise) {
            with(density) { apartFrame(maxWidth.toPx(), maxHeight.toPx(), cardHeight.toFloat(), plate.toPx(), rise.toPx()) }
        }.takeIf { (pieces != null || burst != null || isEgg) && !isLow && !isPictureMissing && !apart.isUnavailable }
        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        // Nothing of the menu shines through behind the names of the parts.
        val stage = MaterialTheme.colorScheme.background
        fun view() = DishView(frame!!, apart.open, lean.x, lean.y, instant, apart.closeMix)

        val dishSound = rememberDishSound()
        var lastWantedSound by remember(dish.id) { mutableStateOf(false) }
        LaunchedEffect(apart.isWanted, frame != null, instant) {
            if (frame == null || instant) {
                lastWantedSound = apart.isWanted
                return@LaunchedEffect
            }
            if (apart.isWanted != lastWantedSound) {
                lastWantedSound = apart.isWanted
                if (apart.isWanted) dishSound.playOpen() else dishSound.playClose()
            }
        }
        LaunchedEffect(apart.isReady, frame != null, isStill) {
            if (!isStill) return@LaunchedEffect apart.show(false)
            // The dish has just arrived; let the eye arrive first.
            delay(WawasanMotion.STANDARD.toLong())
            if (frame != null && !instant && !apart.isTouched) apart.show(true)
        }
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind { drawRect(lerp(ground, stage, smooth(apart.open / 0.6f))) }
                .then(
                    if (frame == null) {
                        Modifier.pointerInput(onClose) { detectTapGestures { onClose() } }
                    } else {
                        Modifier.pointerInput(onClose, frame, apart) {
                            detectEveryTap { at, isTaken ->
                                // The lower half of the plate lies over the card, which takes taps for itself.
                                val plateY = mix(frame.plateY, frame.openY, smooth(apart.open / 0.6f))
                                val isOnDish = (at - Offset(frame.plateX, plateY)).getDistance() < frame.picture / 2
                                when {
                                    isOnDish && apart.isReady -> apart.toggle()
                                    isOnDish || isTaken -> Unit
                                    else -> close()
                                }
                            }
                        }
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    // Outside the scrolling, which would cut the card off where it used to be.
                    .graphicsLayer {
                        translationX = -3.dp.toPx() * lean.x
                        translationY = (frame?.cardDown ?: 0f) * smooth(apart.open / 0.6f) - 3.dp.toPx() * lean.y
                    }
                    .verticalScroll(rememberScrollState(), enabled = frame == null)
                    .padding(24.dp)
                    .widthIn(max = if (isLow) 640.dp else 420.dp)
                    .fillMaxWidth()
                    .onSizeChanged { cardHeight = it.height },
                contentAlignment = Alignment.TopCenter,
            ) {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.padding(top = rise).fillMaxWidth().keepTaps(),
                ) {
                    if (isLow) {
                        Row(Modifier.padding(start = 24.dp, end = 48.dp, top = 24.dp, bottom = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                            picture(Modifier.size(200.dp, 160.dp))
                            words(Modifier.weight(1f).padding(start = 24.dp))
                        }
                    } else {
                        val space = if (isPictureMissing) 112.dp else plate - rise + 20.dp
                        words(Modifier.padding(start = 24.dp, end = 24.dp, top = space, bottom = 24.dp))
                    }
                }
                if (frame != null) {
                    Box(
                        Modifier
                            .padding(top = rise)
                            .size(240.dp, 88.dp)
                            .graphicsLayer { alpha = smooth(apart.open / 0.2f) }
                            .plateShadow(if (isDark) 0.42f else 0.26f),
                    )
                }
                if (!isLow) {
                    val size = Modifier.size(plate * 1.2f, if (isPictureMissing) 112.dp else plate)
                    if (frame == null) {
                        picture(size.keepTaps())
                    } else {
                        val parts = pieces?.labels?.map { stringResource(partName(it.name)) } ?: burst?.labels?.map { DishBurst.word(assets, it.name, english) }
                        picture(if (parts != null) size.partsOf(name, parts, apart) else size.cracks(name, apart))
                    }
                }
                IconButton(onClick = close, modifier = Modifier.align(Alignment.TopEnd).padding(top = rise + 8.dp, end = 8.dp)) {
                    Icon(Icons.Outlined.Close, stringResource(R.string.documents_detail_close), tint = WawasanTheme.colors.textMuted)
                }
            }
            if (frame != null && pieces != null) {
                DishStageGlow(frame, { apart.open }, isDark, MaterialTheme.colorScheme.primary)
                DishScene(pieces, view(), apart, Modifier.fillMaxSize())
                DishCrumbs(pieces, view(), apart.isWanted && apart.isReady, instant)
                DishSparkles(
                    seed = dish.id,
                    frame = frame,
                    isBowl = pieces.vessel.isBowl,
                    open = { apart.open },
                    isWanted = apart.isWanted,
                    instant = instant,
                    isDark = isDark,
                )
                val shown by animateFloatAsState(
                    if (apart.isAtRest) 1f else 0f, tween(if (apart.isAtRest) WawasanMotion.GRAND else WawasanMotion.QUICK, easing = LinearEasing), label = "names",
                )
                DishNames(pieces, view(), { shown })
            }
            if (frame != null && burst != null) {
                val burstView = remember(burst, frame) { with(density) { DishBurstView(burst, frame, top = 40.dp.toPx(), names = 24.dp.toPx()) } }
                DishStageGlow(frame, { apart.open }, isDark, MaterialTheme.colorScheme.primary)
                DishBurstScene(burst, burstView, apart)
                val shown by animateFloatAsState(
                    if (apart.isAtRest) 1f else 0f, tween(if (apart.isAtRest) WawasanMotion.GRAND else WawasanMotion.QUICK, easing = LinearEasing), label = "burst names",
                )
                DishBurstNames(burst, burstView, english, { shown })
            }
            if (frame != null && isEgg) {
                val tilt = with(density) { 9.dp.toPx() }
                DishStageGlow(frame, { apart.open }, isDark, MaterialTheme.colorScheme.primary)
                DishEggScene(
                    apart,
                    // Where the card has carried the plate to.
                    centre = { Offset(frame.plateX + tilt * lean.x, frame.plateY + frame.cardDown * smooth(apart.open / 0.6f) + tilt * lean.y) },
                    picture = frame.picture,
                )
            }
        }
    }
}

/** What a screen reader says of the dish, and how it is taken apart without a finger on it. */
@Composable
private fun Modifier.partsOf(name: String, parts: List<String>, apart: DishApart): Modifier {
    val description = stringResource(R.string.dish_parts, name, parts.joinToString())
    val action = stringResource(if (apart.isWanted) R.string.dish_together else R.string.dish_apart)
    return testTag("dish_parts").semantics {
        contentDescription = description
        if (apart.isReady) onClick(action) { apart.toggle(); true }
    }
}

/** The same for the egg, which has no parts to read out. */
@Composable
private fun Modifier.cracks(name: String, apart: DishApart): Modifier {
    val action = stringResource(if (apart.isWanted) R.string.dish_together else R.string.dish_apart)
    return testTag("dish_parts").semantics {
        contentDescription = name
        if (apart.isReady) onClick(action) { apart.toggle(); true }
    }
}

/** Where everything goes when the dish comes apart, or null when there is no room above the card. */
private fun Density.apartFrame(width: Float, height: Float, card: Float, plate: Float, rise: Float): DishFrame? {
    val top = (height - card) / 2
    if (card <= 0f || top < 24.dp.toPx()) return null
    val down = height - 16.dp.toPx() - (top + card)
    val openY = top + down + rise + 14.dp.toPx()
    val unit = minOf(width / 412f, openY / DishMotion.REACH, 1.3.dp.toPx())
    if (unit < DishMotion.SMALLEST_UNIT.dp.toPx()) return null
    return DishFrame(width, height, width / 2, top + plate / 2, openY, plate, unit, down)
}

/** A tap beside the card closes it, a tap on the card does not. */
private fun Modifier.keepTaps() = pointerInput(Unit) { detectTapGestures {} }
