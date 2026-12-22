package com.example.feature.boxpreview

import android.graphics.drawable.BitmapDrawable
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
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
import com.example.domain.booking.BookingDraft
import com.example.domain.booking.BoxPacking
import com.example.domain.booking.MenuDish
import com.example.domain.booking.ServingStyle
import com.example.feature.booking.dishImageModel
import com.example.ui.theme.WawasanTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI

/** The chosen dishes that travel in a kraft box: not a buffet, not a drink, not a soup. */
fun boxDishes(draft: BookingDraft): List<MenuDish> =
    if (draft.servingStyle != ServingStyle.MEAL_BOX) emptyList()
    else draft.dishes.filter { !it.isDrink && !BoxPacking.usesBowl(it) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoxPreviewSheet(draft: BookingDraft, english: Boolean, startWithLast: Boolean, onDismiss: () -> Unit) {
    val dishes = boxDishes(draft)
    var chosenId by rememberSaveable { mutableStateOf((if (startWithLast) dishes.lastOrNull() else dishes.firstOrNull())?.id) }
    val dish = dishes.firstOrNull { it.id == chosenId } ?: dishes.firstOrNull() ?: return
    var isClosed by rememberSaveable { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.box_preview_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                dishes.forEach { option ->
                    FilterChip(
                        selected = option.id == dish.id,
                        onClick = {
                            chosenId = option.id
                            isClosed = false
                        },
                        label = { Text(option.name(english)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = WawasanTheme.colors.accentSoft,
                            selectedLabelColor = WawasanTheme.colors.accentSoftContent,
                        ),
                    )
                }
            }
            KraftBoxStage(dish, english, isClosed, onToggle = { isClosed = !isClosed })
            if (draft.dishes.any { !it.isDrink && BoxPacking.usesBowl(it) }) {
                Text(
                    text = stringResource(R.string.box_preview_bowls),
                    style = MaterialTheme.typography.bodySmall,
                    color = WawasanTheme.colors.textMuted,
                )
            }
        }
    }
}

@Composable
private fun KraftBoxStage(dish: MenuDish, english: Boolean, isClosed: Boolean, onToggle: () -> Unit) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val image = dishImageModel(dish.image)
    val instant = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    var isReady by remember { mutableStateOf(false) }
    var isUnavailable by remember { mutableStateOf(false) }
    var view by remember { mutableStateOf(BoxView(instant = instant)) }

    LaunchedEffect(image) {
        val food = image?.let {
            val request = ImageRequest.Builder(context).data(it).allowHardware(false).build()
            val bitmap = (context.imageLoader.execute(request).drawable as? BitmapDrawable)?.bitmap
            bitmap?.let { withContext(Dispatchers.Default) { BoxPictures.food(it) } }
        }
        view = view.copy(food = food)
    }

    if (isUnavailable) {
        AsyncImage(model = image, contentDescription = null, modifier = Modifier.fillMaxWidth().height(200.dp))
        Text(
            text = stringResource(R.string.box_preview_unavailable),
            style = MaterialTheme.typography.bodyMedium,
            color = WawasanTheme.colors.textMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        return
    }

    val description = stringResource(R.string.box_preview_description, dish.name(english))
    val toggle by rememberUpdatedState(onToggle)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(320.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(
                Brush.verticalGradient(listOf(WawasanTheme.colors.surfaceElevated, WawasanTheme.colors.border)),
            )
            .testTag("box_stage")
            .semantics { contentDescription = description }
            .pointerInput(Unit) {
                turnWithFinger(onTurn = { yaw, tilt, zoom -> view = view.turned(yaw, tilt, zoom) }, onTap = { toggle() })
            },
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = {
                KraftBoxTextureView(
                    context = it,
                    onReady = { isReady = true },
                    onUnavailable = { isUnavailable = true },
                    onClosed = { haptics.performHapticFeedback(HapticFeedbackType.Confirm) },
                )
            },
            update = { it.show(view.copy(closed = isClosed)) },
            modifier = Modifier.fillMaxSize(),
        )
        if (!isReady) CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
    }
    Text(
        text = stringResource(R.string.box_preview_hint),
        style = MaterialTheme.typography.bodySmall,
        color = WawasanTheme.colors.textMuted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedButton(
        onClick = onToggle,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("box_toggle"),
        shape = MaterialTheme.shapes.medium,
    ) { Text(stringResource(if (isClosed) R.string.box_preview_open_box else R.string.box_preview_close_box)) }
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
