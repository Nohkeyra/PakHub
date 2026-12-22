package com.example.push

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.widget.UpcomingOrdersWidget
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.runBlocking

/** Firebase calls both methods on a background thread and keeps the app alive until they return. */
class WawasanMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) = runBlocking { PushManager.onNewToken(applicationContext, token) }

    override fun onMessageReceived(message: RemoteMessage) {
        if (!PushManager.isEnabled(this)) return
        if (message.data["type"] in setOf("widget_refresh", "new_order")) {
            runBlocking { UpcomingOrdersWidget.refresh(applicationContext) }
        }
        val notification = message.notification ?: return
        val mayNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!mayNotify) return
        val orderId = message.data[MainActivity.EXTRA_ORDER_ID]
        val open = PendingIntent.getActivity(
            this,
            // One code per order; otherwise a later message would change where an earlier one leads.
            orderId.hashCode(),
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(MainActivity.EXTRA_ORDER_ID, orderId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        NotificationManagerCompat.from(this).notify(
            message.messageId.hashCode(),
            NotificationCompat.Builder(this, PushManager.CHANNEL_ORDERS)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(notification.title)
                .setContentText(notification.body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(notification.body))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
    }
}
