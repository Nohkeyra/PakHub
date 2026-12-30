package com.example.feature.settings

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.core.designsystem.EndsRow
import com.example.core.designsystem.LinkRow
import com.example.core.designsystem.RowCardPadding
import com.example.core.designsystem.SwitchRow
import com.example.core.designsystem.WawasanSectionHeader
import com.example.core.designsystem.WawasanSegments
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.flushEnd
import com.example.core.localization.AppLanguage
import com.example.core.preferences.TextSize
import com.example.core.preferences.UiPreferences
import com.example.data.repository.UpdateCheck
import com.example.data.repository.UpdateState
import com.example.domain.model.CustomerNotice
import com.example.feature.more.ToolScreen
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.WawasanTheme
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** What only someone who signed in can set. [muted] is null for an admin, who has no such choice. */
class AccountSettings(
    val isAdmin: Boolean,
    val muted: Set<CustomerNotice>?,
    val onNotice: suspend (CustomerNotice, Boolean) -> Boolean,
    /** "App diagnostics", for anyone signed in. */
    val onSelfTest: () -> Unit = {},
)

/** Every setting of the app in one place, for a guest as well. [onHelp] is for a guest, who has no "More" page. */
@Composable
fun SettingsScreen(
    preferences: UiPreferences,
    onChange: ((UiPreferences) -> UiPreferences) -> Unit,
    onBack: () -> Unit,
    account: AccountSettings? = null,
    onHelp: (() -> Unit)? = null,
    update: UpdateState = UpdateState(),
    onCheckUpdate: () -> Unit = {},
    version: String = BuildConfig.VERSION_NAME,
) = ToolScreen(stringResource(R.string.settings_title), onBack, Modifier.testTag("settings_screen")) {
    item { WawasanSectionHeader(stringResource(R.string.settings_section_appearance)) }
    item {
        WawasanSurfaceCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Choice(listOf(AppThemeMode.SYSTEM, AppThemeMode.DARK, AppThemeMode.LIGHT), preferences.themeMode, ::themeName) {
                    onChange { old -> old.copy(themeMode = it) }
                }
                // Null is "follow the phone", the same first choice as for the colours.
                Choice(listOf(null, AppLanguage.ENGLISH, AppLanguage.BAHASA_MELAYU), preferences.chosenLanguage, ::languageName) {
                    onChange { old -> old.copy(chosenLanguage = it) }
                }
                TextSizeRow(preferences.textSize) { onChange { old -> old.copy(textSize = it) } }
            }
        }
    }
    if (account != null) {
        item { WawasanSectionHeader(stringResource(R.string.push_title)) }
        item { PhoneNotifications(account.isAdmin) }
        if (account.muted != null) item { CustomerNotices(account.muted, account.onNotice) }
    }
    item { WawasanSectionHeader(stringResource(R.string.settings_section_phone)) }
    item {
        WawasanSurfaceCard(contentPadding = RowCardPadding) {
            if (account != null) LockRow()
            SwitchRow(stringResource(R.string.settings_vibration), null, preferences.vibrates) {
                onChange { old -> old.copy(vibrates = it) }
            }
            HorizontalDivider(color = WawasanTheme.colors.border)
            SwitchRow(stringResource(R.string.settings_opener_sound), null, preferences.hasOpenerSound) {
                onChange { old -> old.copy(hasOpenerSound = it) }
            }
            HorizontalDivider(color = WawasanTheme.colors.border)
            SwitchRow(stringResource(R.string.settings_screen_on), null, preferences.keepsScreenOn) {
                onChange { old -> old.copy(keepsScreenOn = it) }
            }
            HorizontalDivider(color = WawasanTheme.colors.border)
            SwitchRow(stringResource(R.string.settings_full_screen), null, preferences.isFullScreen) {
                onChange { old -> old.copy(isFullScreen = it) }
            }
            HorizontalDivider(color = WawasanTheme.colors.border)
            TemporaryFilesRow()
            HorizontalDivider(color = WawasanTheme.colors.border)
            VersionRow(version, update, onCheckUpdate)
        }
    }
    if (account != null) {
        item {
            WawasanSurfaceCard(contentPadding = RowCardPadding) {
                LinkRow(stringResource(R.string.selftest_title), account.onSelfTest)
            }
        }
    }
    if (onHelp != null) {
        item {
            WawasanSurfaceCard(contentPadding = RowCardPadding) { LinkRow(stringResource(R.string.help_title), onHelp) }
        }
    }
}

private fun themeName(mode: AppThemeMode): Int = when (mode) {
    AppThemeMode.SYSTEM -> R.string.follow_system
    AppThemeMode.DARK -> R.string.theme_dark
    AppThemeMode.LIGHT -> R.string.theme_light
}

private fun languageName(language: AppLanguage?): Int = when (language) {
    null -> R.string.follow_system
    AppLanguage.ENGLISH -> R.string.language_en
    AppLanguage.BAHASA_MELAYU -> R.string.language_ms
}

@Composable
private fun <T> Choice(choices: List<T>, chosen: T, label: (T) -> Int, onChoose: (T) -> Unit) {
    // Three names side by side do not fit a phone once the text is large.
    val isStacked = LocalDensity.current.fontScale >= 1.3f && LocalConfiguration.current.screenWidthDp < 600
    WawasanSegments(choices, chosen, onChoose, isStacked = isStacked) { stringResource(label(it)) }
}

@Composable
private fun TextSizeRow(chosen: TextSize, onChoose: (TextSize) -> Unit) {
    val haptics = LocalHapticFeedback.current
    val title = stringResource(R.string.settings_text_size)
    val name = stringResource(
        when (chosen) {
            TextSize.SMALL -> R.string.text_size_small
            TextSize.NORMAL -> R.string.text_size_normal
            TextSize.LARGE -> R.string.text_size_large
            TextSize.LARGEST -> R.string.text_size_largest
        },
    )
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), Arrangement.SpaceBetween) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(name, style = MaterialTheme.typography.bodyMedium, color = WawasanTheme.colors.textMuted)
    }
    Slider(
        value = chosen.ordinal.toFloat(),
        onValueChange = {
            val next = TextSize.entries[it.roundToInt()]
            if (next != chosen) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onChoose(next)
            }
        },
        valueRange = 0f..TextSize.entries.lastIndex.toFloat(),
        steps = TextSize.entries.size - 2,
        modifier = Modifier.testTag("text_size").semantics {
            contentDescription = title
            stateDescription = name
        },
    )
}

/** A row of a card with one thing to do at its end. */
@Composable
internal fun ActionRow(title: String, action: String, detail: String? = null, enabled: Boolean = true, onAction: () -> Unit) {
    EndsRow(Modifier.heightIn(min = 60.dp)) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = WawasanTheme.colors.textMuted)
        TextButton(onAction, Modifier.flushEnd(), enabled) { Text(action) }
    }
}

@Composable
private fun VersionRow(version: String, update: UpdateState, onCheck: () -> Unit) = ActionRow(
    title = stringResource(R.string.settings_version, version),
    action = stringResource(R.string.update_check),
    detail = when {
        update.release != null -> stringResource(R.string.update_available, update.release.versionName)
        update.check == UpdateCheck.LATEST -> stringResource(R.string.update_latest)
        update.check == UpdateCheck.FAILED -> stringResource(R.string.update_check_failed)
        else -> null
    },
    enabled = update.check != UpdateCheck.CHECKING && update.progress == null,
    onAction = onCheck,
)

@Composable
private fun TemporaryFilesRow() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var size by remember { mutableStateOf<Long?>(null) }
    var isBusy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { size = TemporaryFiles.size(context) }
    ActionRow(
        title = stringResource(R.string.settings_storage),
        action = stringResource(R.string.settings_storage_clear),
        detail = size?.let { Formatter.formatShortFileSize(context, it) },
        enabled = !isBusy && (size ?: 0L) > 0L,
    ) {
        isBusy = true
        scope.launch {
            TemporaryFiles.clear(context)
            size = TemporaryFiles.size(context)
            isBusy = false
        }
    }
}
