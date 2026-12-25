package com.example.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.WawasanSheetShape
import com.example.ui.theme.WawasanTheme

/**
 * The top of every page: its name, an [action] if the page has one, and the theme switch.
 * A [reference] stands beside the [subtitle], or below it where the line is too short for both.
 */
@Composable
fun PageHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    titleModifier: Modifier = Modifier,
    reference: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (onBack != null) RoundIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.booking_back), onBack)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = if (onBack == null) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = titleModifier.semantics { heading() },
            )
            if (subtitle != null) {
                var isBroken by remember(subtitle, reference) { mutableStateOf(false) }
                Text(
                    if (reference == null) subtitle else subtitle + (if (isBroken) "\n" else " · ") + reference,
                    style = MaterialTheme.typography.bodyMedium,
                    color = WawasanTheme.colors.textMuted,
                    onTextLayout = { if (it.lineCount > 1) isBroken = true },
                )
            }
        }
        action?.invoke()
        ThemeSwitch()
    }
}

/** The top of a home screen: the restaurant's own lettering and one quiet line. */
@Composable
fun BrandHeader(line: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(modifier = Modifier.weight(1f)) {
            // The name is never cut: on a narrow phone, or with large text beside the bell, it becomes smaller.
            val lettering = MaterialTheme.typography.displaySmall
            val smallest = with(LocalDensity.current) { 12.dp.toSp() }
            BasicText(
                stringResource(R.string.app_name),
                style = lettering.copy(color = MaterialTheme.colorScheme.onBackground),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = smallest, maxFontSize = lettering.fontSize),
                modifier = Modifier.semantics { heading() },
            )
            Text(line, style = MaterialTheme.typography.bodyMedium, color = WawasanTheme.colors.textMuted)
        }
        action()
        ThemeSwitch()
    }
}

/** Holds the main button of a page within reach of the thumb. */
@Composable
fun BottomBar(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = WawasanSheetShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 12.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}
