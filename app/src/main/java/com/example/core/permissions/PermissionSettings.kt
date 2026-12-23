package com.example.core.permissions

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.OutlinedButton
import com.example.ui.theme.WawasanTheme

/** The pages of Android where a permission can still be given after "Don't allow". */
object PermissionSettings {
    /** All permissions of this app, location among them. */
    fun openApp(context: Context) = open(context, Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appUri(context))

    fun openNotifications(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            openApp(context)
            return
        }
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        if (!start(context, intent)) openApp(context)
    }

    @RequiresApi(Build.VERSION_CODES.R)
    fun openAllFiles(context: Context) {
        if (!open(context, Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, appUri(context))) {
            open(context, Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION, null)
        }
    }

    private fun appUri(context: Context) = Uri.fromParts("package", context.packageName, null)

    private fun open(context: Context, action: String, data: Uri?) = start(context, Intent(action, data))

    /** Some phones leave a page out. */
    private fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

/** Says which permission is missing, with the button that leads to it. */
@Composable
fun PermissionNotice(text: String, onOpen: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = WawasanTheme.colors.textMuted)
        OutlinedButton(onOpen, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.permission_open)) }
    }
}
