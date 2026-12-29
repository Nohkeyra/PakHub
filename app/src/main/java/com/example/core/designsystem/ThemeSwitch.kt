package com.example.core.designsystem

import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalThemeToggle
import com.example.ui.theme.WawasanWelcomeHaloDark
import com.example.ui.theme.WawasanWelcomeHaloLight
import com.example.ui.theme.WawasanWelcomeInk
import com.example.ui.theme.WawasanTheme

/**
 * The round button of a header or a bar. While it [isBusy] it turns and cannot be pressed.
 * [isPlain] leaves the round ground out, for the first screen: the picture stands on the wall with a soft halo.
 */
@Composable
fun RoundIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isBusy: Boolean = false,
    isPlain: Boolean = false,
) {
    val haptics = LocalHapticFeedback.current
    val isDark = WawasanTheme.colors.isDark
    val tint = if (isPlain && !isDark) WawasanWelcomeInk else MaterialTheme.colorScheme.primary
    val halo = if (isDark) WawasanWelcomeHaloDark else WawasanWelcomeHaloLight
    Surface(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
            onClick()
        },
        enabled = enabled && !isBusy,
        shape = CircleShape,
        color = if (isPlain) Color.Transparent else WawasanTheme.colors.surfaceElevated,
        modifier = modifier.size(48.dp),
    ) {
        Box(
            modifier = if (!isPlain) Modifier else Modifier.drawBehind {
                drawCircle(Brush.radialGradient(0f to halo, 0.45f to halo.copy(alpha = halo.alpha * 0.6f), 1f to Color.Transparent))
            },
            contentAlignment = Alignment.Center,
        ) {
            if (isBusy) BusyMark(description)
            else Icon(icon, description, Modifier.size(24.dp), tint = tint.copy(alpha = if (enabled) 1f else 0.4f))
        }
    }
}

/** Light or dark, at the end of the header of every page. The picture shows what a press brings. */
@Composable
fun ThemeSwitch(modifier: Modifier = Modifier, isPlain: Boolean = false) {
    val toggle = LocalThemeToggle.current ?: return
    val isDark = WawasanTheme.colors.isDark
    RoundIconButton(
        icon = if (isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
        description = stringResource(if (isDark) R.string.theme_to_light else R.string.theme_to_dark),
        onClick = toggle,
        modifier = modifier.testTag("theme_switch"),
        isPlain = isPlain,
    )
}

/** For the pages before signing in, where the language may still be the wrong one. */
@Composable
fun LanguageSwitch(onToggle: () -> Unit, isPlain: Boolean = false) = RoundIconButton(
    icon = Icons.Outlined.Language,
    description = stringResource(R.string.action_toggle_language),
    onClick = onToggle,
    modifier = Modifier.testTag("language_switch"),
    isPlain = isPlain,
)
