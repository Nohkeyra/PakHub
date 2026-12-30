package com.example.background

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.R
import java.util.concurrent.TimeUnit

/**
 * Coordinates OS-managed periodic background work using [WorkManager].
 *
 * Uses [ExistingPeriodicWorkPolicy.KEEP] so repeated app launches never duplicate
 * or churn scheduled jobs, keeping battery impact minimal.
 */
object WawasanWork {
    const val CHANNEL_REMINDERS = "event_reminders"

    private const val WORK_WIDGET_SYNC = "wawasan_widget_sync"
    private const val WORK_WIDGET_SYNC_NOW = "wawasan_widget_sync_now"
    private const val WORK_EVENT_REMINDERS = "wawasan_event_reminders"
    private const val WORK_CACHE_HYGIENE = "wawasan_cache_hygiene"
    private const val WORK_REPORT_SEND = "wawasan_report_send"

    fun createReminderChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(
                CHANNEL_REMINDERS,
                context.getString(R.string.reminder_channel),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
    }

    /** Safely schedules periodic widget refresh, tomorrow event reminders, and stale cache cleanup. */
    fun scheduleAll(context: Context) {
        runCatching {
            val manager = WorkManager.getInstance(context.applicationContext)
            val connected = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val idleMaintenance = Constraints.Builder()
                .setRequiresBatteryNotLow(true)
                .build()

            manager.enqueueUniquePeriodicWork(
                WORK_WIDGET_SYNC,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<WidgetSyncWorker>(2, TimeUnit.HOURS)
                    .setConstraints(connected)
                    .build(),
            )
            manager.enqueueUniquePeriodicWork(
                WORK_EVENT_REMINDERS,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<EventReminderWorker>(6, TimeUnit.HOURS)
                    .setConstraints(connected)
                    .build(),
            )
            manager.enqueueUniquePeriodicWork(
                WORK_CACHE_HYGIENE,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<CacheHygieneWorker>(24, TimeUnit.HOURS)
                    .setConstraints(idleMaintenance)
                    .build(),
            )
        }
    }

    /** Sends waiting self-test reports once there is internet, and again with a growing wait. */
    fun sendReports(context: Context, afterSeconds: Long = 0) {
        runCatching {
            val connected = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                WORK_REPORT_SEND,
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<ReportSendWorker>()
                    .setConstraints(connected)
                    .setInitialDelay(afterSeconds, TimeUnit.SECONDS)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                    .build(),
            )
        }
    }

    /** Queues an expedited widget refresh as soon as the device has connectivity. */
    fun triggerWidgetSyncNow(context: Context) {
        runCatching {
            val connected = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                WORK_WIDGET_SYNC_NOW,
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<WidgetSyncWorker>()
                    .setConstraints(connected)
                    .build(),
            )
        }
    }
}
