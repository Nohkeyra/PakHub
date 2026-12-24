package com.example.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalThemeToggle
import com.example.ui.theme.WawasanTheme

/** A quiet round button for the corner of a page: 40dp to look at and 48dp to touch. */
@Composable
fun RoundIconButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    Surface(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
            onClick()
        },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, WawasanTheme.colors.border),
        modifier = modifier.size(40.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, description, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

/** Light or dark, at the end of the header of every page. The picture shows what a press brings. */
@Composable
fun ThemeSwitch(modifier: Modifier = Modifier) {
    val toggle = LocalThemeToggle.current ?: return
    val isDark = WawasanTheme.colors.isDark
    RoundIconButton(
        icon = if (isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
        description = stringResource(if (isDark) R.string.theme_to_light else R.string.theme_to_dark),
        onClick = toggle,
        modifier = modifier.testTag("theme_switch"),
    )
}

/** For the pages before signing in, where the language may still be the wrong one. */
@Composable
fun LanguageSwitch(onToggle: () -> Unit) = RoundIconButton(
    icon = Icons.Outlined.Language,
    description = stringResource(R.string.action_toggle_language),
    onClick = onToggle,
    modifier = Modifier.testTag("language_switch"),
)

/** The flower of a header; its stem ends at the theme switch. [margin] is the space between the switch and the edge. */
@Composable
fun FlowerWithThemeSwitch(margin: Dp, modifier: Modifier = Modifier) {
    Box(modifier = modifier.width(110.dp + margin)) {
        BatikFlower()
        // Past the leaf, so the flower stays whole.
        ThemeSwitch(Modifier.align(Alignment.CenterEnd).padding(end = margin))
    }
}
