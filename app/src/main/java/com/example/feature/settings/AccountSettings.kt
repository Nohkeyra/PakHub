package com.example.feature.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.R
import com.example.core.designsystem.RowCardPadding
import com.example.core.designsystem.SwitchRow
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.failureText
import com.example.core.permissions.PermissionNotice
import com.example.core.permissions.PermissionSettings
import com.example.data.repository.AdminActionResult
import com.example.domain.model.CustomerNotice
import com.example.feature.lock.AppLock
import com.example.feature.more.ToolMessage
import com.example.push.OrderNotifications
import com.example.push.PushManager
import com.example.ui.theme.WawasanTheme
import com.example.widget.OrderWidgets
import kotlinx.coroutines.launch

@Composable
fun PhoneNotifications(isAdmin: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pushOn by remember { mutableStateOf(PushManager.isEnabled(context)) }
    var pushBusy by remember { mutableStateOf(false) }
    var pushError by remember { mutableStateOf<AdminActionResult.Failure?>(null) }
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
            if (pushOn && isAllowed) {
                HorizontalDivider(color = WawasanTheme.colors.border)
                ActionRow(stringResource(R.string.push_test), stringResource(R.string.push_test_send)) { OrderNotifications.showTest(context) }
            }
        }
    }
}

/** Fingerprint, face or the lock of the phone before the app opens. Nothing on a phone without a lock. */
@Composable
fun LockRow() {
    val context = LocalContext.current
    val activity = LocalActivity.current
    if (activity == null || !AppLock.isAvailable(context)) return
    val scope = rememberCoroutineScope()
    val title = stringResource(R.string.lock_title)
    var isOn by remember { mutableStateOf(AppLock.isEnabled(context)) }
    SwitchRow(stringResource(R.string.lock_setting), stringResource(R.string.lock_body), isOn) { on ->
        // Both directions ask first, so nobody else can switch the lock off.
        AppLock.ask(activity, title) {
            AppLock.setEnabled(context, on)
            AppLock.hideFromRecents(activity)
            isOn = on
            scope.launch { OrderWidgets.redraw(context) }
        }
    }
    HorizontalDivider(color = WawasanTheme.colors.border)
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
