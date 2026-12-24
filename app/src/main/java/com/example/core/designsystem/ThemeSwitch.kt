package com.example.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalThemeToggle
import com.example.ui.theme.WawasanTheme

/** The round button of a header or a bar. */
@Composable
fun RoundIconButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val haptics = LocalHapticFeedback.current
    Surface(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
            onClick()
        },
        enabled = enabled,
        shape = CircleShape,
        color = WawasanTheme.colors.surfaceElevated,
        modifier = modifier.size(48.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, description, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = if (enabled) 1f else 0.4f))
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

/** The flower of a header, beside the theme switch. */
@Composable
fun FlowerWithThemeSwitch(modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        BatikFlower()
        ThemeSwitch()
    }
}
