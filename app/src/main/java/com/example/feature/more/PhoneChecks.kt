package com.example.feature.more

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.annotation.StringRes
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.di.AppContainer
import com.example.push.PushManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** One thing only this phone can answer. [value] fills the gap in [help], where it has one. */
data class PhoneRow(@StringRes val name: Int, val ok: Boolean, @StringRes val help: Int, val value: String = "")

/** The same checks as System health in Pu, asked the Android way. */
suspend fun phoneChecks(context: Context, container: AppContainer): List<PhoneRow> = coroutineScope {
    val reached = async {
        try {
            container.operationsApi.ready().isSuccessful
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }
    val newer = async { container.appUpdates.newer() }
    val version = newer.await()
    listOf(
        PhoneRow(R.string.health_connection, reached.await(), R.string.health_connection_fix),
        PhoneRow(
            R.string.health_version,
            version != null && version.isEmpty(),
            if (version == null) R.string.health_version_unknown else R.string.health_version_fix,
            version.orEmpty(),
        ),
        PhoneRow(R.string.health_notify, canNotify(context), R.string.health_notify_fix),
        PhoneRow(
            R.string.health_location,
            isGiven(context, Manifest.permission.ACCESS_FINE_LOCATION),
            R.string.health_location_fix,
        ),
        PhoneRow(
            R.string.health_battery,
            context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName),
            R.string.health_battery_fix,
        ),
    )
}

private fun isGiven(context: Context, permission: String) =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

/** On in this app, allowed by Android, and the order channel not silenced. */
private fun canNotify(context: Context) = PushManager.isEnabled(context) && isAllowedToNotify(context)

/** Allowed by Android, and the order channel not silenced. */
fun isAllowedToNotify(context: Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !isGiven(context, Manifest.permission.POST_NOTIFICATIONS)) return false
    val manager = NotificationManagerCompat.from(context)
    return manager.areNotificationsEnabled() &&
        manager.getNotificationChannelCompat(PushManager.CHANNEL_ORDERS)?.importance != NotificationManager.IMPORTANCE_NONE
}
