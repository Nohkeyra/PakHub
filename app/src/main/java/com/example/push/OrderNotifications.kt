package com.example.push

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.R
import com.example.core.localization.AppLanguage
import com.example.core.localization.localized
import com.example.data.remote.InboxMessageDto
import com.example.feature.delivery.RiderService
import com.example.navigation.AppPlace

/** What the phone shows for a message about an order. */
object OrderNotifications {
    private const val ON_THE_WAY = "in_transit"
    private const val DELIVERED = "delivered"

    /** After these there is nothing left to follow. */
    private val ENDED = setOf("rejected", "cancelled", "completed")

    /** The bar has two parts: confirmed to on the way, and on the way to delivered. */
    private const val HALF = 50
    private const val ON_THE_WAY_AT = 70

    private const val TEST_ID = 1

    /** A delivery that was never closed must not stay on the lock screen. */
    private const val LONGEST_MS = 4 * 60 * 60_000L

    fun show(
        context: Context,
        title: String?,
        body: String?,
        data: Map<String, String>,
        messageId: String?,
        language: AppLanguage,
        now: Long = System.currentTimeMillis(),
    ) {
        if (!mayNotify(context)) return
        val manager = NotificationManagerCompat.from(context)
        val orderId = data[MainActivity.EXTRA_ORDER_ID].orEmpty()
        val status = data["status"]
        // One notification per delivery, so that its bar moves instead of a second one appearing.
        val deliveryId = "delivery $orderId".hashCode()
        // Only PakHub's own messages carry a title in their data; see `sendOrderStatusPush` in Pu.
        if ("title" in data && orderId.isNotBlank() && (status == ON_THE_WAY || status == DELIVERED)) {
            val sentAt = data["timestamp"]?.let(RiderService::millis) ?: now
            val left = LONGEST_MS - (now - sentAt)
            if (status == DELIVERED || left > 0) {
                manager.notify(deliveryId, delivery(context, data, status == DELIVERED, left, language))
            }
            return
        }
        if (status in ENDED) manager.cancel(deliveryId)
        manager.notify(
            messageId.hashCode(),
            builder(
                context,
                orderId,
                when {
                    data["type"] == "operational_exception" -> AppPlace.HEALTH
                    status == InboxMessageDto.RESTAURANT -> AppPlace.INBOX
                    else -> null
                },
            )
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .build(),
        )
    }

    private fun mayNotify(context: Context) = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Shows that this phone lets the app's notifications through. */
    fun showTest(context: Context) {
        if (!mayNotify(context)) return
        NotificationManagerCompat.from(context).notify(
            TEST_ID,
            builder(context, "")
                .setContentTitle(context.getString(R.string.app_name))
                .setContentText(context.getString(R.string.push_test_body))
                .setAutoCancel(true)
                .build(),
        )
    }

    private fun delivery(context: Context, data: Map<String, String>, isDelivered: Boolean, left: Long, language: AppLanguage): Notification {
        val words = context.localized(language)
        val gold = ContextCompat.getColor(context, R.color.wawasan_dark_accent)
        val style = NotificationCompat.ProgressStyle()
            .setProgressSegments(List(2) { NotificationCompat.ProgressStyle.Segment(HALF).setColor(gold) })
            .setProgressTrackerIcon(IconCompat.createWithResource(context, R.drawable.ic_rider))
            .setProgress(if (isDelivered) 2 * HALF else ON_THE_WAY_AT)
        val pax = data["pax"].orEmpty().ifBlank { null }?.let { "$it pax" }
        val details = listOfNotNull(pax, data["location"]?.takeIf(String::isNotBlank))
            .ifEmpty { listOfNotNull(data["invoiceNo"]) }
        return builder(context, data[MainActivity.EXTRA_ORDER_ID].orEmpty())
            .setContentTitle(words.getString(if (isDelivered) R.string.push_delivered else R.string.progress_delivery))
            .setContentText(details.joinToString(" · "))
            .setStyle(style)
            .setOngoing(!isDelivered)
            .setAutoCancel(isDelivered)
            // Android 16 keeps it at the top of the lock screen and shows the short text beside the clock.
            .setRequestPromotedOngoing(!isDelivered)
            .setShortCriticalText("OTW".takeUnless { isDelivered })
            .apply { if (!isDelivered) setTimeoutAfter(left) }
            .build()
    }

    private fun builder(context: Context, orderId: String, place: AppPlace? = null) = NotificationCompat.Builder(context, PushManager.CHANNEL_ORDERS)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentIntent(
            PendingIntent.getActivity(
                context,
                // One code per order and one for a place; otherwise a later message would change where an earlier one leads.
                (place?.key ?: orderId).hashCode(),
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(MainActivity.EXTRA_ORDER_ID, orderId.takeIf { place == null && it.isNotBlank() })
                    .putExtra(MainActivity.EXTRA_PLACE, place?.key),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ),
        )
}
