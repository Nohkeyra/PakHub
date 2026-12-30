package com.example.ui.theme

import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.core.designsystem.VibrationSetting
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration

enum class AppThemeMode {
    DARK,
    LIGHT,
    /** Light or dark as the phone itself is set. */
    SYSTEM;

    /** Whether the app is dark now. Outside a screen, such as for a widget, the phone is asked. */
    fun isDark(phone: Configuration = Resources.getSystem().configuration): Boolean = when (this) {
        DARK -> true
        LIGHT -> false
        SYSTEM -> phone.uiMode and Configuration.UI_MODE_NIGHT_MASK != Configuration.UI_MODE_NIGHT_NO
    }
}

@Immutable
data class WawasanExtendedColors(
    val border: Color,
    val surfaceElevated: Color,
    val textMuted: Color,
    /** The brand colour behind a button, a tick or a chosen day. As text, use `colorScheme.primary`. */
    val accentFill: Color,
    val onAccentFill: Color,
    val accentSoft: Color,
    val accentSoftContent: Color,
    /** Something that still has to be done, such as a bill that is not paid. */
    val statusWarning: Color,
    val statusSuccess: Color,
    val isDark: Boolean,
)

private val DarkExtendedColors = WawasanExtendedColors(
    border = WawasanDarkBorder,
    surfaceElevated = WawasanDarkSurfaceElevated,
    textMuted = WawasanDarkTextMuted,
    accentFill = WawasanDarkAccent,
    onAccentFill = WawasanDarkOnAccent,
    accentSoft = WawasanDarkAccentContainer,
    accentSoftContent = WawasanDarkOnAccentContainer,
    statusWarning = WawasanDarkWarning,
    statusSuccess = WawasanDarkSuccess,
    isDark = true,
)

private val LightExtendedColors = WawasanExtendedColors(
    border = WawasanLightBorder,
    surfaceElevated = WawasanLightSurfaceElevated,
    textMuted = WawasanLightTextMuted,
    accentFill = WawasanLightAccentFill,
    onAccentFill = WawasanLightOnAccentFill,
    accentSoft = WawasanLightAccentContainer,
    accentSoftContent = WawasanLightOnAccentContainer,
    statusWarning = WawasanLightWarning,
    statusSuccess = WawasanLightSuccess,
    isDark = false,
)

val LocalWawasanColors = staticCompositionLocalOf { DarkExtendedColors }

private val WawasanDarkColorScheme = darkColorScheme(
    primary = WawasanDarkAccent,
    onPrimary = WawasanDarkOnAccent,
    primaryContainer = WawasanDarkAccentContainer,
    onPrimaryContainer = WawasanDarkOnAccentContainer,
    secondary = WawasanDarkSecondary,
    onSecondary = WawasanDarkBackground,
    secondaryContainer = WawasanDarkSurfaceElevated,
    onSecondaryContainer = WawasanDarkText,
    tertiary = WawasanDarkAccent,
    onTertiary = WawasanDarkOnAccent,
    background = WawasanDarkBackground,
    onBackground = WawasanDarkText,
    surface = WawasanDarkSurface,
    onSurface = WawasanDarkText,
    surfaceVariant = WawasanDarkSurfaceElevated,
    onSurfaceVariant = WawasanDarkTextMuted,
    // Dialogs, pickers and switches use these; without them Material shows its own purple-grey.
    surfaceContainerLowest = WawasanDarkBackground,
    surfaceContainerLow = WawasanDarkSurface,
    surfaceContainer = WawasanDarkSurface,
    surfaceContainerHigh = WawasanDarkSurfaceElevated,
    surfaceContainerHighest = WawasanDarkSurfaceElevated,
    surfaceTint = WawasanDarkSurface,
    outline = WawasanDarkBorder,
    outlineVariant = WawasanDarkBorder,
    error = WawasanDarkError,
    onError = WawasanDarkBackground,
)

private val WawasanLightColorScheme = lightColorScheme(
    primary = WawasanLightAccent,
    onPrimary = WawasanLightOnAccent,
    primaryContainer = WawasanLightAccentContainer,
    onPrimaryContainer = WawasanLightOnAccentContainer,
    secondary = WawasanLightSecondary,
    onSecondary = WawasanLightOnAccent,
    secondaryContainer = WawasanLightSurfaceElevated,
    onSecondaryContainer = WawasanLightText,
    tertiary = WawasanLightAccent,
    onTertiary = WawasanLightOnAccent,
    background = WawasanLightBackground,
    onBackground = WawasanLightText,
    surface = WawasanLightSurface,
    onSurface = WawasanLightText,
    surfaceVariant = WawasanLightSurfaceElevated,
    onSurfaceVariant = WawasanLightTextMuted,
    // Dialogs, pickers and switches use these; without them Material shows its own purple-grey.
    surfaceContainerLowest = WawasanLightBackground,
    surfaceContainerLow = WawasanLightSurface,
    surfaceContainer = WawasanLightSurface,
    surfaceContainerHigh = WawasanLightSurfaceElevated,
    surfaceContainerHighest = WawasanLightSurfaceElevated,
    surfaceTint = WawasanLightSurface,
    outline = WawasanLightBorder,
    outlineVariant = WawasanLightBorder,
    error = WawasanLightError,
    onError = WawasanLightOnAccent,
)

object WawasanTheme {
    val colors: WawasanExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalWawasanColors.current
}

/** Changes between light and dark from any page. Null where nothing can be changed, as in a picture of one part. */
val LocalThemeToggle = staticCompositionLocalOf<(() -> Unit)?> { null }

/**
 * Restoran Wawasan centralized theme.
 *
 * Defaults strictly to [AppThemeMode.DARK] and disables dynamic colors so the
 * official Restoran Wawasan palette remains consistent across all Android versions.
 */
@Composable
fun RestoranWawasanTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    onToggleTheme: (() -> Unit)? = null,
    vibrates: Boolean = true,
    content: @Composable () -> Unit,
) {
    val isDark = themeMode.isDark(LocalConfiguration.current)
    val colorScheme = if (isDark) WawasanDarkColorScheme else WawasanLightColorScheme
    val extendedColors = if (isDark) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalWawasanColors provides extendedColors, LocalThemeToggle provides onToggleTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = WawasanTypography,
            shapes = WawasanShapes,
        ) { VibrationSetting(vibrates, content) }
    }
}
