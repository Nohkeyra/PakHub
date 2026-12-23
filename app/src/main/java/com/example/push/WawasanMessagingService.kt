package com.example.push

import com.example.WawasanApplication
import com.example.widget.OrderWidgets
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** Firebase calls both methods on a background thread and keeps the app alive until they return. */
class WawasanMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) = runBlocking { PushManager.onNewToken(applicationContext, token) }

    override fun onMessageReceived(message: RemoteMessage) {
        if (!PushManager.isEnabled(this)) return
        if (message.data["type"] in setOf("widget_refresh", "new_order")) {
            runBlocking { OrderWidgets.refresh(applicationContext) }
        }
        val title = message.notification?.title ?: message.data["title"] ?: return
        val body = message.notification?.body ?: message.data["body"]
        val language = runBlocking { (application as WawasanApplication).appContainer.preferencesRepository.preferences.first().language }
        OrderNotifications.show(this, title, body, message.data, message.messageId, language)
    }
}
