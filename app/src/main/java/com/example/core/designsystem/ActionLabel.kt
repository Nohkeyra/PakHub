package com.example.core.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.WawasanTheme

enum class ActionStep {
    READY, BUSY,

    /** Only after the server has confirmed it. */
    DONE,
}

/** How long a finished button stays, so the tick is seen before the screen moves on. */
const val DONE_MILLIS = 1_000L

/** The words inside a button: what it does, that it is busy, and then that it is done. */
@Composable
fun ActionLabel(step: ActionStep, text: String, doneText: String, icon: ImageVector? = null) {
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(step) { if (step == ActionStep.DONE) haptics.performHapticFeedback(HapticFeedbackType.Confirm) }
    AnimatedContent(
        targetState = step,
        transitionSpec = {
            (fadeIn(tween(WawasanMotion.QUICK)) + scaleIn(spring(dampingRatio = 0.6f), initialScale = 0.8f))
                .togetherWith(fadeOut(tween(WawasanMotion.QUICK / 2)))
        },
        contentAlignment = Alignment.Center,
        label = "action",
    ) { shown ->
        when (shown) {
            ActionStep.BUSY -> CircularProgressIndicator(Modifier.size(20.dp), LocalContentColor.current, strokeWidth = 2.dp)
            else -> Row(
                modifier = if (shown == ActionStep.DONE) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val mark = if (shown == ActionStep.DONE) Icons.Rounded.Check else icon
                if (mark != null) Icon(mark, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(if (shown == ActionStep.DONE) doneText else text)
            }
        }
    }
}

/** A button cannot be pressed while it is busy or done, but a done one must not look switched off. */
@Composable
fun doneButtonColors(step: ActionStep, isOutlined: Boolean = false): ButtonColors {
    val usual = if (isOutlined) ButtonDefaults.outlinedButtonColors() else ButtonDefaults.buttonColors(
        containerColor = WawasanTheme.colors.accentFill,
        contentColor = WawasanTheme.colors.onAccentFill,
    )
    if (step != ActionStep.DONE) return usual
    return usual.copy(disabledContainerColor = WawasanTheme.colors.accentFill, disabledContentColor = WawasanTheme.colors.onAccentFill)
}
