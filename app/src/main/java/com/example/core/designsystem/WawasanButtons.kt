package com.example.core.designsystem

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.WawasanTheme

/** Material's button in the brand colour and the app's one button shape. Import this one, not Material's. */
@Composable
fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(
        containerColor = WawasanTheme.colors.accentFill,
        contentColor = WawasanTheme.colors.onAccentFill,
    ),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) = androidx.compose.material3.Button(
    onClick, modifier, enabled, CircleShape, colors, contentPadding = contentPadding, content = content,
)

/** The quieter button beside or under the main one: the same shape on a soft ground. */
@Composable
fun SoftButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = softButtonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) = androidx.compose.material3.Button(
    onClick, modifier, enabled, CircleShape, colors,
    contentPadding = contentPadding, interactionSource = interactionSource, content = content,
)

@Composable
fun softButtonColors(content: Color = MaterialTheme.colorScheme.primary): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = WawasanTheme.colors.surfaceElevated,
    contentColor = content,
)

private val TextButtonInset = 12.dp

/** Puts the words of a text button on the line where the text above it starts. The touch area stays whole. */
fun Modifier.flushStart(): Modifier = offset(x = -TextButtonInset)

/** Puts the words of a text button on the end line of its card or screen. */
fun Modifier.flushEnd(): Modifier = offset(x = TextButtonInset)

/** Lets a row that scrolls sideways reach both edges of the screen, past the [margin] of its list. */
fun Modifier.bleed(margin: Dp): Modifier = layout { measurable, constraints ->
    val extra = margin.roundToPx()
    val width = constraints.maxWidth + 2 * extra
    val row = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, row.height) { row.placeRelative(-extra, 0) }
}
