package com.example.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.WawasanTheme

/** The one place to type in the app: a filled box, with an outline only while it is used or wrong. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WawasanField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    prefix: String? = null,
    /** One short line under the field; a problem takes its place. */
    hint: String? = null,
    problem: String? = null,
    isError: Boolean = problem != null,
    /** A lit edge around the box, for something confirmed. Always with a word or an icon beside it. */
    lit: Color? = null,
    isReadOnly: Boolean = false,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    contentPadding: PaddingValues? = null,
    /** False inside a card that already has the edge of the field. */
    isFramed: Boolean = true,
) {
    val source = remember { MutableInteractionSource() }
    val colors = MaterialTheme.colorScheme
    val fieldModifier = modifier
        .semantics(mergeDescendants = true) { if (problem != null) error(problem) }
        .defaultMinSize(minHeight = 56.dp)
    val style = textStyle.copy(color = colors.onSurface)
    val cursor = SolidColor(if (isError) colors.error else colors.primary)
    val decoration: @Composable (@Composable () -> Unit) -> Unit = { field ->
        TextFieldDefaults.DecorationBox(
            value = value,
            innerTextField = field,
            enabled = true,
            singleLine = minLines == 1,
            visualTransformation = visualTransformation,
            interactionSource = source,
            isError = isError,
            label = label?.let { { Text(it) } },
            placeholder = placeholder?.let { { Text(it) } },
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            prefix = prefix?.let { { Text(it + "\u00A0", style = textStyle) } },
            supportingText = (problem ?: hint)?.let { { Text(it) } },
            colors = TextFieldDefaults.colors(
                unfocusedLabelColor = WawasanTheme.colors.textMuted,
                unfocusedPlaceholderColor = WawasanTheme.colors.textMuted,
                focusedPlaceholderColor = WawasanTheme.colors.textMuted,
                unfocusedLeadingIconColor = WawasanTheme.colors.textMuted,
                focusedLeadingIconColor = WawasanTheme.colors.textMuted,
            ),
            contentPadding = contentPadding ?: if (label == null) {
                TextFieldDefaults.contentPaddingWithoutLabel()
            } else {
                TextFieldDefaults.contentPaddingWithLabel()
            },
            container = {
                if (isFramed) Box(Modifier.fieldGround(source, MaterialTheme.shapes.medium, WawasanTheme.colors.surfaceElevated, isError, lit.takeIf { !isError }))
            },
        )
    }
    if (keyboardOptions.keyboardType == KeyboardType.Number || keyboardOptions.keyboardType == KeyboardType.Decimal) {
        FigureInput(value, onValueChange, fieldModifier, style, cursor, source, keyboardOptions, decoration)
    } else {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = fieldModifier,
            readOnly = isReadOnly,
            textStyle = style,
            cursorBrush = cursor,
            interactionSource = source,
            singleLine = minLines == 1,
            minLines = minLines,
            keyboardOptions = keyboardOptions,
            visualTransformation = visualTransformation,
            decorationBox = decoration,
        )
    }
}

/** A figure is replaced, where a sentence is continued: tapping "50" and typing 60 must not give 5060. */
@Composable
private fun FigureInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier,
    style: TextStyle,
    cursor: SolidColor,
    source: MutableInteractionSource,
    keyboardOptions: KeyboardOptions,
    decoration: @Composable (@Composable () -> Unit) -> Unit,
) {
    val isFocused by source.collectIsFocusedAsState()
    var typed by remember { mutableStateOf(TextFieldValue(value)) }
    LaunchedEffect(isFocused) {
        if (isFocused) typed = TextFieldValue(value, TextRange(0, value.length))
    }
    BasicTextField(
        value = if (typed.text == value) typed else typed.copy(text = value),
        onValueChange = {
            val before = typed.text
            typed = it
            if (it.text != before) onValueChange(it.text)
        },
        modifier = modifier,
        textStyle = style,
        cursorBrush = cursor,
        interactionSource = source,
        singleLine = true,
        keyboardOptions = keyboardOptions,
        decorationBox = decoration,
    )
}

/** The ground of a field. The outline comes and goes without moving the words. */
@Composable
private fun Modifier.fieldGround(source: MutableInteractionSource, shape: Shape, ground: Color, isError: Boolean, lit: Color? = null): Modifier {
    val isFocused by source.collectIsFocusedAsState()
    val edge by animateColorAsState(
        when {
            isError -> MaterialTheme.colorScheme.error
            lit != null -> lit
            isFocused -> MaterialTheme.colorScheme.primary
            else -> ground
        },
        tween(WawasanMotion.QUICK),
        label = "edge",
    )
    val glow = if (lit == null) Modifier else Modifier.drawBehind { drawGlow(lit, shape.createOutline(size, layoutDirection, this)) }
    return this.then(glow).background(ground, shape).border(2.dp, edge, shape)
}

/** Rings that fade outwards: light, where Android's own shadow cannot take a colour on old phones. */
private fun DrawScope.drawGlow(colour: Color, outline: Outline) {
    for (step in GLOW_STEPS downTo 1) {
        drawOutline(outline, colour.copy(alpha = 0.10f), style = Stroke(width = (step * 4).dp.toPx()))
    }
}

private const val GLOW_STEPS = 3

/** The search of a list. Material's own field cannot be lower than 56 dp without cutting its letters. */
@Composable
fun WawasanSearch(query: String, onQuery: (String) -> Unit, hint: String, modifier: Modifier = Modifier, minHeight: Dp = 52.dp) {
    val source = remember { MutableInteractionSource() }
    val style = MaterialTheme.typography.bodyLarge
    BasicTextField(
        value = query,
        onValueChange = onQuery,
        singleLine = true,
        textStyle = style.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        interactionSource = source,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = hint },
    ) { field ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .fieldGround(source, CircleShape, MaterialTheme.colorScheme.surface, isError = false)
                .heightIn(min = minHeight)
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Search, contentDescription = null, tint = WawasanTheme.colors.textMuted)
            Box(modifier = Modifier.weight(1f).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(hint, style = style, color = WawasanTheme.colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                field()
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQuery("") }) {
                    Icon(Icons.Outlined.Close, stringResource(R.string.search_clear), tint = WawasanTheme.colors.textMuted)
                }
            }
        }
    }
}
