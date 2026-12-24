package com.example.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

private object Still : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}

/** Stills every vibration of the app, also what Compose does by itself. Sheets and dialogs take it over. */
@Composable
fun VibrationSetting(vibrates: Boolean, content: @Composable () -> Unit) = CompositionLocalProvider(
    LocalHapticFeedback provides if (vibrates) LocalHapticFeedback.current else Still,
    content = content,
)
