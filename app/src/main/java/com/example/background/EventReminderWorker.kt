package com.example.background

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.WawasanApplication
import com.example.core.localization.localized
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.domain.model.isRemovedByRestaurant
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Posts one deduplicated local reminder notification per active order scheduled for tomorrow
 * (Malaysia time, Asia/Kuala_Lumpur).
 */
class EventReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!mayNotify(applicationContext)) return Result.success()
        val user = runCatching { Firebase.auth.currentUser }.getOrNull() ?: return Result.success()
        val app = applicationContext as? WawasanApplication ?: return Result.success()

        return try {
            val isAdmin = user.getIdToken(false).await().claims["admin"] == true
            val fetched = app.appContainer.orderRepository.fetchOrders(user.uid, isAdmin)
            val prefs = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val reminded = prefs.getStringSet(KEY_REMINDED, emptySet()).orEmpty().toMutableSet()
            val tomorrowKey = tomorrowMalaysiaDateKey()
            val due = upcomingTomorrow(fetched.orders, tomorrowKey, reminded)
            if (due.isEmpty()) return Result.success()

            val language = app.appContainer.preferencesRepository.preferences.first().language
            val words = applicationContext.localized(language)
            val manager = NotificationManagerCompat.from(applicationContext)

            for (order in due) {
                val body = formatBody(words, order, isAdmin)
                val intent = Intent(applicationContext, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(MainActivity.EXTRA_ORDER_ID, order.id)
                val pending = PendingIntent.getActivity(
                    applicationContext,
                    "reminder_${order.id}".hashCode(),
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                val notification = NotificationCompat.Builder(applicationContext, WawasanWork.CHANNEL_REMINDERS)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(words.getString(R.string.reminder_title))
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    .setContentIntent(pending)
                    .setAutoCancel(true)
                    .build()
                manager.notify("reminder_${order.id}".hashCode(), notification)
                reminded += reminderKey(order)
            }

            // Cap stored keys so SharedPreferences never grows unbounded.
            val bounded = if (reminded.size > MAX_REMEMBERED) {
                reminded.toList().takeLast(MAX_REMEMBERED).toSet()
            } else {
                reminded
            }
            prefs.edit().putStringSet(KEY_REMINDED, bounded).apply()
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.success()
        }
    }

    private fun formatBody(words: Context, order: OrderRecord, isAdmin: Boolean): String {
        val venue = order.location.ifBlank { order.eventDateKey }
        return if (isAdmin) {
            val client = order.to.ifBlank { order.name }.ifBlank { order.id }
            words.getString(R.string.reminder_body_admin, client, order.quantity, venue)
        } else {
            words.getString(R.string.reminder_body_customer, order.quantity, venue)
        }
    }

    private fun mayNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    companion object {
        private const val PREFS_NAME = "wawasan_reminders"
        private const val KEY_REMINDED = "reminded_orders"
        private const val MAX_REMEMBERED = 40
        private const val MAX_RETRIES = 2

        private val ACTIVE_STATUSES = setOf(
            OrderStatus.PENDING,
            OrderStatus.APPROVED,
            OrderStatus.BILLED,
        )

        internal fun reminderKey(order: OrderRecord): String = "${order.id}:${order.eventDateKey}"

        internal fun upcomingTomorrow(
            orders: List<OrderRecord>,
            tomorrowDateKey: String,
            alreadyReminded: Set<String>,
        ): List<OrderRecord> = orders.filter { order ->
            order.eventDateKey == tomorrowDateKey &&
                order.status in ACTIVE_STATUSES &&
                !order.isRemovedByRestaurant &&
                reminderKey(order) !in alreadyReminded
        }

        internal fun tomorrowMalaysiaDateKey(nowMillis: Long = System.currentTimeMillis()): String {
            val zone = TimeZone.getTimeZone("Asia/Kuala_Lumpur")
            val cal = Calendar.getInstance(zone).apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, 1)
            }
            return SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = zone
            }.format(cal.time)
        }
    }
}
