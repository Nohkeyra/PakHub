package com.example.feature.boxpreview

import android.view.View
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.content.Context
import com.example.core.designsystem.lampLight
import android.graphics.drawable.BitmapDrawable
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.example.core.designsystem.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import com.example.R
import com.example.core.designsystem.WawasanMotion
import com.example.core.designsystem.pressScale
import com.example.domain.booking.BookingDraft
import com.example.domain.booking.BoxPacking
import com.example.domain.booking.MenuDish
import com.example.domain.booking.ServingStyle
import com.example.feature.booking.dishImageModel
import com.example.ui.theme.WawasanTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI

/** The chosen dishes that are packed one by one, in a kraft box or a paper bowl: not a buffet, not a drink. */
fun packedDishes(draft: BookingDraft): List<MenuDish> =
    if (draft.servingStyle != ServingStyle.MEAL_BOX) emptyList()
    else draft.dishes.filter { !it.isDrink }

/** Everything that can stand on one table: a buffet, or more than one box, bowl or drink. */
fun tableDishes(draft: BookingDraft): List<MenuDish> =
    if (draft.servingStyle == ServingStyle.BUFFET || draft.dishes.size > 1) draft.dishes else emptyList()

/** Drinks alone have nothing to show in a box. */
fun hasPreview(draft: BookingDraft): Boolean = packedDishes(draft).isNotEmpty() || tableDishes(draft).isNotEmpty()

/** The chip that shows everything on one table. */
private const val TABLE = ""

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoxPreviewSheet(draft: BookingDraft, english: Boolean, startWithLast: Boolean, onDismiss: () -> Unit) {
    val dishes = packedDishes(draft)
    val table = tableDishes(draft)
    var chosenId by rememberSaveable {
        mutableStateOf(if (table.isNotEmpty() && (!startWithLast || dishes.isEmpty())) TABLE else dishes.lastOrNull()?.id)
    }
    // Null shows the table.
    val dish = if (chosenId == TABLE && table.isNotEmpty()) null else dishes.firstOrNull { it.id == chosenId } ?: dishes.firstOrNull()
    if (dish == null && table.isEmpty()) return
    var isClosed by rememberSaveable { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        val side = Modifier.padding(horizontal = 20.dp)
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.box_preview_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = side.semantics { heading() },
                )
                // The row runs to the edge of the screen, so a cut-off name shows there is more.
                if (dishes.isNotEmpty()) Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()).then(side),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (table.isNotEmpty()) {
                        Choice(stringResource(R.string.box_preview_all), isChosen = dish == null) { chosenId = TABLE }
                    }
                    dishes.forEach { option ->
                        Choice(option.name(english), isChosen = option.id == dish?.id) {
                            chosenId = option.id
                            isClosed = false
                        }
                    }
                }
            }
            if (dish == null) {
                TableStage(table, isBuffet = draft.servingStyle == ServingStyle.BUFFET, english, side)
            } else {
                KraftBoxStage(dish, english, isClosed, onToggle = { isClosed = !isClosed }, modifier = side)
            }
        }
    }
}

@Composable
private fun Choice(name: String, isChosen: Boolean, onChoose: () -> Unit) = FilterChip(
    selected = isChosen,
    onClick = onChoose,
    label = { Text(name) },
    colors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = WawasanTheme.colors.accentSoft,
        selectedLabelColor = WawasanTheme.colors.accentSoftContent,
    ),
)

@Composable
private fun Note(text: Int, modifier: Modifier = Modifier) = Text(
    text = stringResource(text),
    style = MaterialTheme.typography.bodySmall,
    color = WawasanTheme.colors.textMuted,
    modifier = modifier.fillMaxWidth(),
)

private enum class DishPicture { LOADING, READY, MISSING }

@Composable
private fun KraftBoxStage(
    dish: MenuDish,
    english: Boolean,
    isClosed: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) = Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val image = dishImageModel(dish.image)
    val isBowl = BoxPacking.usesBowl(dish)
    val instant = rememberInstant()
    var view by remember { mutableStateOf(BoxView(instant = instant)) }

    var picture by remember { mutableStateOf(DishPicture.LOADING) }

    LaunchedEffect(image, isBowl) {
        // The old dish must not stand in for a new one that is slow to arrive.
        val waiting = launch {
            delay(200)
            picture = DishPicture.LOADING
            view = view.copy(food = null)
        }
        val food = image?.let {
            loadPicture(context, it)?.let { withContext(Dispatchers.Default) { if (isBowl) BoxPictures.soup(it) else BoxPictures.food(it) } }
        }
        waiting.cancelAndJoin()
        view = view.copy(food = food)
        picture = if (food == null) DishPicture.MISSING else DishPicture.READY
    }

    val description = stringResource(
        if (isBowl) R.string.box_preview_description_bowl else R.string.box_preview_description, dish.name(english),
    )
    val toggle by rememberUpdatedState(onToggle)
    val isShown = Stage(
        view = view.copy(bowl = isBowl, closed = isClosed),
        description = description,
        isLoading = picture == DishPicture.LOADING,
        image = image,
        onTurn = { yaw, tilt, zoom -> view = view.turned(yaw, tilt, zoom) },
        onTap = { toggle() },
    ) { host ->
        val batik = { BitmapFactory.decodeResource(context.resources, R.drawable.batik_cloth) }
        KraftBoxRenderer(batik, { HallFiles.read(context.assets) }, onClosed = { host.post { haptics.performHapticFeedback(HapticFeedbackType.Confirm) } })
    }
    if (!isShown) return@Column
    Note(if (picture == DishPicture.MISSING) R.string.box_preview_no_picture else R.string.box_preview_hint)
    val press = remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onToggle,
        interactionSource = press,
        modifier = Modifier.padding(top = 12.dp).pressScale(press).fillMaxWidth().heightIn(min = 48.dp).testTag("box_toggle"),
        shape = MaterialTheme.shapes.medium,
    ) { Text(stringResource(
        when {
            isBowl && isClosed -> R.string.box_preview_open_bowl
            isBowl -> R.string.box_preview_close_bowl
            isClosed -> R.string.box_preview_open_box
            else -> R.string.box_preview_close_box
        },
    )) }
}

/** Everything on one table. The pictures come one by one, so an empty tray fills when its picture is there. */
@Composable
private fun TableStage(dishes: List<MenuDish>, isBuffet: Boolean, english: Boolean, modifier: Modifier = Modifier) =
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val context = LocalContext.current
        val images = dishes.map { dishImageModel(it.image) }
        val instant = rememberInstant()
        // Boxes stand open with their lids up, so they are seen from higher.
        var view by remember { mutableStateOf(BoxView(yaw = 0.35f, tilt = if (isBuffet) 1.1f else 0.85f, instant = instant)) }
        var table by remember {
            mutableStateOf(
                dishes.map { dish ->
                    val isSoup = BoxPacking.usesBowl(dish)
                    TableDish(
                        id = dish.id,
                        serving = when {
                            dish.isDrink -> Serving.GLASS
                            isBuffet -> if (isSoup) Serving.POT else Serving.TRAY
                            else -> if (isSoup) Serving.BOWL else Serving.BOX
                        },
                    )
                },
            )
        }
        LaunchedEffect(images) {
            table.forEachIndexed { index, place ->
                val bitmap = images[index]?.let { loadPicture(context, it) } ?: return@forEachIndexed
                val filled = withContext(Dispatchers.Default) {
                    when (place.serving) {
                        Serving.GLASS -> BoxPictures.drinkColour(bitmap)?.let { place.copy(colour = it) } ?: place
                        Serving.POT, Serving.BOWL -> place.copy(food = BoxPictures.soup(bitmap))
                        Serving.TRAY, Serving.BOX -> place.copy(food = BoxPictures.food(bitmap))
                    }
                }
                table = table.toMutableList().also { it[index] = filled }
            }
        }
        val isShown = Stage(
            view = view.copy(table = table),
            description = stringResource(R.string.box_preview_description_table, dishes.joinToString { it.name(english) }),
            isLoading = false,
            image = null,
            onTurn = { yaw, tilt, zoom -> view = view.turned(yaw, tilt, zoom) },
            onTap = {},
        ) { TableRenderer({ BitmapFactory.decodeResource(context.resources, R.drawable.batik_cloth) }) { HallFiles.read(context.assets) } }
        if (isShown) Note(R.string.box_preview_hint)
    }

/** The phone has animations switched off. */
@Composable
private fun rememberInstant(): Boolean {
    val context = LocalContext.current
    return remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

private suspend fun loadPicture(context: Context, image: String): Bitmap? {
    val request = ImageRequest.Builder(context).data(image).allowHardware(false).build()
    return (context.imageLoader.execute(request).drawable as? BitmapDrawable)?.bitmap
}

/** The lit place where a 3D scene is drawn and turned. False when this phone cannot draw it; [image] then stands in. */
@Composable
private fun Stage(
    view: BoxView,
    description: String,
    isLoading: Boolean,
    image: String?,
    onTurn: (yaw: Float, tilt: Float, zoom: Float) -> Unit,
    onTap: () -> Unit,
    newScene: (host: View) -> GlScene,
): Boolean {
    var isReady by remember { mutableStateOf(false) }
    var isUnavailable by remember { mutableStateOf(false) }
    if (isUnavailable) {
        if (image != null) AsyncImage(model = image, contentDescription = null, modifier = Modifier.fillMaxWidth().height(200.dp))
        Text(
            text = stringResource(R.string.box_preview_unavailable),
            style = MaterialTheme.typography.bodyMedium,
            color = WawasanTheme.colors.textMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        return false
    }
    // A phone on its side still needs room for the button below.
    val stageHeight = (LocalConfiguration.current.screenHeightDp * 0.45f).coerceIn(160f, 320f).dp
    // Not fully clear at first: Android may skip a clear view, and then the scene would never start.
    val appear = animateFloatAsState(if (isReady) 1f else 0.02f, tween(WawasanMotion.STANDARD), label = "boxAppear")
    val glow = if (WawasanTheme.colors.isDark) 0.8f else 1.05f
    val turn by rememberUpdatedState(onTurn)
    val tap by rememberUpdatedState(onTap)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(stageHeight)
            .clip(MaterialTheme.shapes.medium)
            .background(lampLight())
            .testTag("box_stage")
            .semantics { contentDescription = description }
            .pointerInput(Unit) { turnWithFinger(onTurn = { yaw, tilt, zoom -> turn(yaw, tilt, zoom) }, onTap = { tap() }) },
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = {
                lateinit var host: SceneTextureView
                host = SceneTextureView(it, onReady = { isReady = true }, onUnavailable = { isUnavailable = true }) { newScene(host) }
                host
            },
            update = { it.showScene(view.copy(glow = glow)) },
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = appear.value },
        )
        if (!isReady || isLoading) CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
    }
    return true
}

/**
 * One finger turns, two fingers zoom, a tap opens or closes. The touch stays here, so the sheet
 * around the carton does not move with it.
 */
private suspend fun PointerInputScope.turnWithFinger(
    onTurn: (yaw: Float, tilt: Float, zoom: Float) -> Unit,
    onTap: () -> Unit,
) = awaitEachGesture {
    val first = awaitFirstDown(requireUnconsumed = false)
    val radians = PI.toFloat() / size.height
    val tracker = VelocityTracker().apply { addPointerInputChange(first) }
    var isTap = true
    var fingers = 1
    do {
        val event = awaitPointerEvent()
        fingers = maxOf(fingers, event.changes.count { it.pressed })
        val pan = event.calculatePan()
        val zoom = event.calculateZoom()
        event.changes.firstOrNull { it.id == first.id }?.let {
            tracker.addPointerInputChange(it)
            if ((it.position - first.position).getDistance() > viewConfiguration.touchSlop) isTap = false
        }
        if (fingers > 1) isTap = false
        if (!isTap) onTurn(-pan.x * radians, -pan.y * radians, zoom)
        event.changes.forEach { if (it.positionChanged() || it.changedToUp()) it.consume() }
    } while (event.changes.any { it.pressed })
    if (isTap) {
        onTap()
    } else if (fingers == 1) {
        // The carton turns on a little after a quick swipe.
        val speed = tracker.calculateVelocity()
        onTurn(-speed.x * radians * 0.1f, -speed.y * radians * 0.04f, 1f)
    }
}
