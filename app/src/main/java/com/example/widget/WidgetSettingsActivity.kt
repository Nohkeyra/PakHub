package com.example.widget

import com.example.ui.theme.WawasanTheme
import com.example.core.permissions.PermissionSettings
import com.example.core.permissions.PermissionNotice
import androidx.lifecycle.compose.LifecycleResumeEffect
import android.os.Build
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.R
import com.example.WawasanApplication
import com.example.core.designsystem.Button
import com.example.core.designsystem.OutlinedButton
import com.example.core.designsystem.WawasanSwitch
import com.example.core.localization.LocalizedContent
import com.example.ui.theme.RestoranWawasanTheme
import kotlinx.coroutines.launch

/**
 * Android opens this from a long press on a placed widget. Each choice is drawn on the widget at once,
 * so the widget above the sheet is the preview; leaving without "Save" brings the old look back.
 * Any launcher may start it, so it works only on the ids of this app's own widgets.
 */
class WidgetSettingsActivity : ComponentActivity() {
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var before: WidgetLook? = null
    private var isSaved = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        setResult(Activity.RESULT_CANCELED, result())
        val kind = WidgetLooks.kindOf(this, widgetId)
        if (kind == null) {
            finish()
            return
        }
        val current = WidgetLooks.get(this, widgetId, kind)
        before = savedInstanceState?.let(::readLook) ?: current
        enableEdgeToEdge()
        val preferences = (application as WawasanApplication).appContainer.preferencesRepository.preferences
        setContent {
            val shown by preferences.collectAsStateWithLifecycle(null)
            val ui = shown ?: return@setContent
            var look by remember { mutableStateOf(current) }
            var frost by remember { mutableStateOf(FrostState.READY) }
            // Again on every return, because the permission is given on a page of Android.
            LifecycleResumeEffect(look.style) {
                val job = lifecycleScope.launch {
                    val before = frost
                    frost = when {
                        look.style != WidgetStyle.FROSTED -> FrostState.READY
                        !WidgetWallpaper.isAllowed -> FrostState.NEEDS_PERMISSION
                        WidgetWallpaper.scene(this@WidgetSettingsActivity) == null -> FrostState.NO_PICTURE
                        else -> FrostState.READY
                    }
                    if (before == FrostState.NEEDS_PERMISSION && frost != before) redraw()
                }
                onPauseOrDispose { job.cancel() }
            }
            LocalizedContent(ui.language) {
                RestoranWawasanTheme(themeMode = ui.themeMode) {
                    WidgetSettings(
                        kind = kind,
                        look = look,
                        frost = frost,
                        onAllow = { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) PermissionSettings.openAllFiles(this) },
                        onChange = {
                            look = it
                            draw(it)
                        },
                        onCancel = ::finish,
                        onSave = { isForAll -> save(look, isForAll) },
                    )
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val look = before ?: return
        outState.putString("style", look.style.name)
        outState.putInt("opacity", look.opacity)
        outState.putString("line", look.secondLine.name)
        outState.putBoolean("time", look.showTime)
    }

    private fun readLook(state: Bundle): WidgetLook? {
        val line = state.getString("line") ?: return null
        return WidgetLook(WidgetStyle.valueOf(state.getString("style", "SOLID")), state.getInt("opacity"), SecondLine.valueOf(line), state.getBoolean("time"))
    }

    private fun draw(look: WidgetLook) {
        WidgetLooks.save(this, widgetId, look)
        redraw()
    }

    private fun save(look: WidgetLook, isForAll: Boolean) {
        WidgetLooks.save(this, widgetId, look)
        if (isForAll) WidgetLooks.saveStyleForAll(this, look)
        isSaved = true
        redraw()
        setResult(Activity.RESULT_OK, result())
        finish()
    }

    /** Must outlive this screen, which closes right after the last change. */
    private fun redraw() {
        val app = application as WawasanApplication
        app.scope.launch { OrderWidgets.redraw(app) }
    }

    override fun onDestroy() {
        val look = before
        if (isFinishing && !isSaved && look != null) draw(look)
        super.onDestroy()
    }

    private fun result() = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
}

/** What the frosted glass still lacks. */
internal enum class FrostState { READY, NEEDS_PERMISSION, NO_PICTURE }

@StringRes
private fun title(kind: WidgetKind): Int = when (kind) {
    WidgetKind.UPCOMING -> R.string.widget_upcoming
    WidgetKind.RESPOND -> R.string.widget_respond
    WidgetKind.SET_PRICE -> R.string.widget_price
}

@Composable
internal fun WidgetSettings(
    kind: WidgetKind,
    look: WidgetLook,
    frost: FrostState,
    onAllow: () -> Unit,
    onChange: (WidgetLook) -> Unit,
    onCancel: () -> Unit,
    onSave: (isForAll: Boolean) -> Unit,
) {
    var isForAll by rememberSaveable { mutableStateOf(false) }
    // Light, so the widget behind stays visible.
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.2f))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onCancel),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            // Without its own click handling, a tap between two choices would close the sheet.
            onClick = {},
            interactionSource = null,
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    stringResource(title(kind)),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
                Choice(
                    R.string.widget_look_style,
                    listOfNotNull(
                        WidgetStyle.SOLID to stringResource(R.string.widget_look_solid),
                        WidgetStyle.GLASS to stringResource(R.string.widget_look_glass),
                        (WidgetStyle.FROSTED to stringResource(R.string.widget_look_frosted)).takeIf { WidgetWallpaper.isSupported },
                    ),
                    look.style,
                ) { onChange(look.copy(style = it)) }
                if (look.style == WidgetStyle.FROSTED) {
                    when (frost) {
                        FrostState.READY -> Unit
                        FrostState.NEEDS_PERMISSION -> PermissionNotice(stringResource(R.string.widget_frost_permission), onAllow)
                        FrostState.NO_PICTURE -> Text(
                            stringResource(R.string.widget_frost_no_picture),
                            style = MaterialTheme.typography.bodyMedium,
                            color = WawasanTheme.colors.textMuted,
                        )
                    }
                }
                if (look.style == WidgetStyle.SOLID) {
                    Choice(R.string.widget_look_opacity, WidgetLook.OPACITY_STEPS.map { it to "$it%" }, look.opacity) {
                        onChange(look.copy(opacity = it))
                    }
                }
                if (WidgetLook.hasLineChoices(kind)) {
                    Choice(
                        R.string.widget_look_line,
                        listOf(
                            SecondLine.PLACE to stringResource(R.string.widget_look_place),
                            SecondLine.MENU to stringResource(R.string.widget_look_menu),
                            SecondLine.COMPANY to stringResource(R.string.widget_look_company),
                        ),
                        look.secondLine,
                    ) { onChange(look.copy(secondLine = it)) }
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .toggleable(look.showTime, role = Role.Switch) { onChange(look.copy(showTime = it)) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.widget_look_time), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        WawasanSwitch(checked = look.showTime, onCheckedChange = null)
                    }
                }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(isForAll, role = Role.Checkbox) { isForAll = it },
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = isForAll, onCheckedChange = null)
                    Text(stringResource(R.string.widget_look_all), style = MaterialTheme.typography.bodyMedium)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onCancel, Modifier.weight(1f).heightIn(min = 48.dp)) { Text(stringResource(R.string.widget_look_cancel)) }
                    Button({ onSave(isForAll) }, Modifier.weight(1f).heightIn(min = 48.dp)) { Text(stringResource(R.string.widget_look_save)) }
                }
            }
        }
    }
}

@Composable
private fun <T> Choice(@StringRes label: Int, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(label), style = MaterialTheme.typography.titleMedium)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, (value, text) ->
                SegmentedButton(
                    selected = value == selected,
                    onClick = { onSelect(value) },
                    // The colour marks the choice; a tick would leave too little room for the words.
                    icon = {},
                    shape = SegmentedButtonDefaults.itemShape(index, options.size),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        inactiveContainerColor = Color.Transparent,
                    ),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(text, maxLines = 1) }
            }
        }
    }
}
