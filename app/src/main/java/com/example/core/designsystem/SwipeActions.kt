package com.example.core.designsystem

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.WawasanTheme
import kotlin.math.abs
import kotlin.math.roundToInt

class SwipeAction(val icon: ImageVector, val label: String, val onSwipe: () -> Unit)

/**
 * A shortcut to actions that the content also offers by a press. The content always comes back to
 * its place; the action runs only when the finger lets go past the mark, where the colour fills.
 */
@Composable
fun SwipeActions(
    toRight: SwipeAction?,
    toLeft: SwipeAction?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (toRight == null && toLeft == null) {
        Box(modifier) { content() }
        return
    }
    val mark = with(LocalDensity.current) { 96.dp.toPx() }
    val haptics = LocalHapticFeedback.current
    var offset by remember { mutableFloatStateOf(0f) }
    val action = if (offset > 0f) toRight else toLeft
    val isArmed = abs(offset) >= mark

    Box(
        modifier = modifier.draggable(
            orientation = Orientation.Horizontal,
            state = rememberDraggableState { delta ->
                val wasArmed = abs(offset) >= mark
                offset = (offset + delta).coerceIn(if (toLeft == null) 0f else -mark * 1.25f, if (toRight == null) 0f else mark * 1.25f)
                if (!wasArmed && abs(offset) >= mark) {
                    haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                }
            },
            onDragStopped = {
                val chosen = (if (offset > 0f) toRight else toLeft).takeIf { abs(offset) >= mark }
                chosen?.onSwipe?.invoke()
                animate(offset, 0f) { value, _ -> offset = value }
            },
        ),
    ) {
        if (offset != 0f && action != null) {
            val ink = if (isArmed) WawasanTheme.colors.onAccentFill else WawasanTheme.colors.accentSoftContent
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(MaterialTheme.shapes.large)
                    .background(if (isArmed) WawasanTheme.colors.accentFill else WawasanTheme.colors.accentSoft)
                    .clearAndSetSemantics {},
                contentAlignment = if (offset > 0f) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(action.icon, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
                    Text(action.label, style = MaterialTheme.typography.labelMedium, color = ink)
                }
            }
        }
        Box(Modifier.offset { IntOffset(offset.roundToInt(), 0) }) { content() }
    }
}
