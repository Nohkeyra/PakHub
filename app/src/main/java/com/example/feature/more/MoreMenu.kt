package com.example.feature.more

import com.example.core.permissions.PermissionSettings
import com.example.core.permissions.PermissionNotice
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.core.app.NotificationManagerCompat
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.R
import com.example.core.designsystem.failureText
import com.example.data.repository.AdminActionResult
import com.example.core.designsystem.RowCardPadding
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.WawasanSwitch
import com.example.domain.calendar.CalendarMonth
import com.example.domain.model.CustomerNotice
import com.example.domain.model.OrderRecord
import com.example.domain.model.ordersToCsv
import com.example.feature.lock.AppLock
import com.example.push.PushManager
import com.example.ui.theme.WawasanTheme
import com.example.widget.OrderWidgets
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MoreMenu(
    isAdmin: Boolean,
    onProfile: () -> Unit,
    onConsolidated: () -> Unit,
    onPaymentAdvice: () -> Unit,
    onClients: () -> Unit,
    onMenuAdmin: () -> Unit,
    onExport: () -> Unit,
    onDiagnostics: () -> Unit,
    onHelp: () -> Unit,
) {
    val context = LocalContext.current
    val canAddWidgets = remember { WidgetPinning.isAvailable(context) }
    var isPickingWidget by remember { mutableStateOf(false) }
    if (isPickingWidget) WidgetPickerSheet(onDismiss = { isPickingWidget = false })
    WawasanSurfaceCard(contentPadding = RowCardPadding) {
        val rows = buildList {
            add(R.string.profile_title to onProfile)
            if (isAdmin) {
                add(R.string.consolidated_title to onConsolidated)
                add(R.string.more_payment_advice to onPaymentAdvice)
                add(R.string.nav_clients to onClients)
                add(R.string.menu_admin_title to onMenuAdmin)
                add(R.string.more_export to onExport)
                add(R.string.diagnostics_title to onDiagnostics)
            }
            if (canAddWidgets) {
                add(R.string.more_widgets to { if (isAdmin) isPickingWidget = true else WidgetPinning.request(context, HomeWidget.UPCOMING) })
            }
            add(R.string.help_title to onHelp)
        }
        rows.forEachIndexed { index, (label, onClick) ->
            if (index > 0) HorizontalDivider(color = WawasanTheme.colors.border)
            Row(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(label),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = WawasanTheme.colors.textMuted,
                )
            }
        }
    }
}

@Composable
fun DeviceSwitches(isAdmin: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pushOn by remember { mutableStateOf(PushManager.isEnabled(context)) }
    var pushBusy by remember { mutableStateOf(false) }
    var pushError by remember { mutableStateOf<AdminActionResult.Failure?>(null) }
    var lockOn by remember { mutableStateOf(AppLock.isEnabled(context)) }
    val lockTitle = stringResource(R.string.lock_title)
    // Notifications can be blocked in Android's settings at any time, also after they were turned on here.
    var isAllowed by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    var wantsPush by remember { mutableStateOf(false) }

    fun setPush(enabled: Boolean) {
        pushBusy = true
        pushError = null
        scope.launch {
            if (enabled) pushError = PushManager.turnOn(context, isAdmin) else PushManager.turnOff(context)
            pushOn = PushManager.isEnabled(context)
            pushBusy = false
        }
    }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        isAllowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (granted) setPush(true) else wantsPush = true
    }
    LifecycleResumeEffect(Unit) {
        isAllowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (isAllowed && wantsPush) {
            wantsPush = false
            setPush(true)
        }
        onPauseOrDispose {}
    }

    WawasanSurfaceCard(contentPadding = RowCardPadding) {
        Column {
            SwitchRow(stringResource(R.string.push_title), stringResource(R.string.push_body), pushOn, !pushBusy) { on ->
                val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
                when {
                    !on -> {
                        wantsPush = false
                        setPush(false)
                    }
                    needsPermission -> askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    !isAllowed -> wantsPush = true
                    else -> setPush(true)
                }
            }
            if (!isAllowed && (pushOn || wantsPush)) {
                PermissionNotice(stringResource(R.string.push_denied)) { PermissionSettings.openNotifications(context) }
                Spacer(Modifier.height(12.dp))
            }
            pushError?.let { ToolMessage(stringResource(R.string.push_failed, failureText(it)), isError = true) }
            val activity = LocalActivity.current
            if (activity != null && AppLock.isAvailable(context)) {
                HorizontalDivider(color = WawasanTheme.colors.border)
                SwitchRow(stringResource(R.string.lock_setting), stringResource(R.string.lock_body), lockOn, true) { on ->
                    // Both directions ask first, so nobody else can switch the lock off.
                    AppLock.ask(activity, lockTitle) {
                        AppLock.setEnabled(context, on)
                        AppLock.hideFromRecents(activity)
                        lockOn = on
                        scope.launch { OrderWidgets.redraw(context) }
                    }
                }
            }
        }
    }
}

/** What the restaurant tells this customer by notification and e-mail; kept with the account, also for the web. */
@Composable
fun CustomerNotices(muted: Set<CustomerNotice>, onChange: suspend (CustomerNotice, Boolean) -> Boolean) {
    val scope = rememberCoroutineScope()
    var shown by remember(muted) { mutableStateOf(muted) }
    var isBusy by remember { mutableStateOf(false) }
    var hasFailed by remember { mutableStateOf(false) }
    WawasanSurfaceCard(contentPadding = RowCardPadding) {
        CustomerNotice.entries.forEachIndexed { index, notice ->
            if (index > 0) HorizontalDivider(color = WawasanTheme.colors.border)
            val (title, body) = when (notice) {
                CustomerNotice.STATUS -> R.string.notice_status to R.string.notice_status_body
                CustomerNotice.BILL -> R.string.notice_bill to R.string.notice_bill_body
                CustomerNotice.CANCELLATION -> R.string.notice_cancellation to R.string.notice_cancellation_body
            }
            SwitchRow(stringResource(title), stringResource(body), notice !in shown, !isBusy) { on ->
                shown = if (on) shown - notice else shown + notice
                isBusy = true
                hasFailed = false
                scope.launch {
                    if (!onChange(notice, on)) {
                        shown = muted
                        hasFailed = true
                    }
                    isBusy = false
                }
            }
        }
        if (hasFailed) ToolMessage(stringResource(R.string.notice_failed), isError = true, modifier = Modifier.padding(bottom = 12.dp))
    }
}

@Composable
internal fun SwitchRow(title: String, body: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = { on ->
                haptics.performHapticFeedback(if (on) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                onChange(on)
            }),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(body, style = MaterialTheme.typography.bodySmall, color = WawasanTheme.colors.textMuted)
        }
        WawasanSwitch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

/** Writes the file inside the app and opens Android's share sheet. */
suspend fun shareOrdersCsv(context: Context, orders: List<OrderRecord>) {
    val file = withContext(Dispatchers.IO) {
        File(File(context.cacheDir, "pdfs").apply { mkdirs() }, "Wawasan_Orders_${CalendarMonth.todayKey()}.csv")
            .apply { writeText(ordersToCsv(orders)) }
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/csv")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
