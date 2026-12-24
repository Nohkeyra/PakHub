package com.example.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.WawasanTheme

/** One of several choices beside each other. The chosen one is filled with the brand colour. */
@Composable
fun WawasanChip(
    text: String,
    isChosen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    /** On a card or a sheet; the ground of the page needs a lighter chip. */
    isOnCard: Boolean = false,
) {
    val rest = if (isOnCard) WawasanTheme.colors.surfaceElevated else MaterialTheme.colorScheme.surface
    val ground by animateColorAsState(if (isChosen) WawasanTheme.colors.accentFill else rest, tween(WawasanMotion.QUICK), label = "chip")
    Surface(
        selected = isChosen,
        onClick = onClick,
        shape = CircleShape,
        color = ground,
        contentColor = if (isChosen) WawasanTheme.colors.onAccentFill else MaterialTheme.colorScheme.onSurface,
        modifier = modifier.semantics { role = Role.RadioButton },
    ) {
        Row(
            modifier = Modifier.heightIn(min = 40.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(text, style = MaterialTheme.typography.titleSmall, maxLines = 1)
        }
    }
}

/** A few choices of which one is always taken, in one rounded track. */
@Composable
fun <T> WawasanSegments(
    choices: List<T>,
    chosen: T,
    onChoose: (T) -> Unit,
    modifier: Modifier = Modifier,
    isOnCard: Boolean = true,
    label: @Composable (T) -> String,
) {
    val track = if (isOnCard) WawasanTheme.colors.surfaceElevated else MaterialTheme.colorScheme.surface
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(track, MaterialTheme.shapes.large)
            .padding(4.dp)
            .height(IntrinsicSize.Min)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        choices.forEach { choice ->
            val isChosen = choice == chosen
            val ground by animateColorAsState(
                WawasanTheme.colors.accentFill.copy(alpha = if (isChosen) 1f else 0f),
                tween(WawasanMotion.QUICK),
                label = "segment",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(MaterialTheme.shapes.large)
                    .background(ground)
                    .selectable(isChosen, role = Role.RadioButton) { onChoose(choice) }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(choice),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isChosen) WawasanTheme.colors.onAccentFill else MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** How far along something is: filled pieces on a quiet track. */
@Composable
fun StepsBar(count: Int, filled: Int, modifier: Modifier = Modifier, track: Color = WawasanTheme.colors.surfaceElevated) {
    Row(modifier = modifier.fillMaxWidth().height(8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(count) { index ->
            val color by animateColorAsState(
                if (index < filled) WawasanTheme.colors.accentFill else track,
                tween(WawasanMotion.STANDARD),
                label = "step",
            )
            Box(Modifier.weight(1f).fillMaxHeight().background(color, CircleShape))
        }
    }
}
