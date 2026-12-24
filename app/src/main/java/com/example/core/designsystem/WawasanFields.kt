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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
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
    problem: String? = null,
    isError: Boolean = problem != null,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    contentPadding: PaddingValues? = null,
) {
    val source = remember { MutableInteractionSource() }
    val colors = MaterialTheme.colorScheme
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .semantics(mergeDescendants = true) { if (problem != null) error(problem) }
            .defaultMinSize(minHeight = 56.dp),
        textStyle = textStyle.copy(color = colors.onSurface),
        cursorBrush = SolidColor(if (isError) colors.error else colors.primary),
        interactionSource = source,
        singleLine = minLines == 1,
        minLines = minLines,
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
    ) { field ->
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
            prefix = prefix?.let { { Text(it, style = MaterialTheme.typography.bodyMedium) } },
            supportingText = problem?.let { { Text(it) } },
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
                Box(Modifier.fieldGround(source, MaterialTheme.shapes.medium, WawasanTheme.colors.surfaceElevated, isError))
            },
        )
    }
}

/** The ground of a field. The outline comes and goes without moving the words. */
@Composable
private fun Modifier.fieldGround(source: MutableInteractionSource, shape: Shape, ground: Color, isError: Boolean): Modifier {
    val isFocused by source.collectIsFocusedAsState()
    val edge by animateColorAsState(
        when {
            isError -> MaterialTheme.colorScheme.error
            isFocused -> MaterialTheme.colorScheme.primary
            else -> ground
        },
        tween(WawasanMotion.QUICK),
        label = "edge",
    )
    return background(ground, shape).border(2.dp, edge, shape)
}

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
