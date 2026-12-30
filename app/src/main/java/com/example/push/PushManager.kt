package com.example.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.example.R
import com.example.WawasanApplication
import com.example.data.remote.PAKHUB
import com.example.data.remote.PushTokenDto
import com.example.data.remote.PushTopicDto
import com.example.data.remote.TestPushDto
import com.example.data.repository.AdminActionResult
import com.example.data.repository.failureOf
import com.google.firebase.Firebase
import com.google.firebase.messaging.messaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Notifications are off until the user turns them on. The server keeps one device per customer
 * account, so turning them on here moves them from the Wawasan Hub app to this one.
 */
object PushManager {
    const val CHANNEL_ORDERS = "order_status"
    private const val ADMIN_TOPIC = "new_orders"
    private const val PREFERENCES = "wawasan_device"
    private const val KEY_ENABLED = "push_enabled"
    private const val KEY_ADMIN = "push_admin"
    private const val KEY_NAMED = "push_named"
    private const val KEY_ALERTS = "push_alerts"

    private fun preferences(context: Context) = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean = preferences(context).getBoolean(KEY_ENABLED, false)

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(
                CHANNEL_ORDERS,
                context.getString(R.string.push_channel),
                NotificationManager.IMPORTANCE_HIGH,
            ),
        )
    }

    /** Null on success, otherwise why it failed. */
    suspend fun turnOn(context: Context, isAdmin: Boolean): AdminActionResult.Failure? = try {
        val token = Firebase.messaging.token.await()
        val error = register(context, token, isAdmin)
        if (error == null) {
            preferences(context).edit().putBoolean(KEY_ENABLED, true).putBoolean(KEY_ADMIN, isAdmin).apply()
        }
        error
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        failureOf(e)
    }

    /** Deleting the token also ends every topic subscription of this device. */
    suspend fun turnOff(context: Context) {
        preferences(context).edit().putBoolean(KEY_ENABLED, false).apply()
        try {
            Firebase.messaging.deleteToken().await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Offline: the setting is off, so messages that still arrive are not shown.
        }
    }

    suspend fun onNewToken(context: Context, token: String) {
        if (isEnabled(context)) register(context, token, preferences(context).getBoolean(KEY_ADMIN, false))
    }

    /**
     * The server sends the delivery progress only to a device that it knows as PakHub, and its own alerts
     * only to the phone saved on an admin's account. Phones that turned notifications on before the server
     * learned either of these register once more.
     */
    suspend fun nameDevice(context: Context) {
        val kept = preferences(context)
        if (!isEnabled(context)) return
        val isAdmin = kept.getBoolean(KEY_ADMIN, false)
        if (kept.getBoolean(if (isAdmin) KEY_ALERTS else KEY_NAMED, false)) return
        try {
            register(context, Firebase.messaging.token.await(), isAdmin)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Tried again the next time the app opens.
        }
    }

    /** A test notification from the server to this phone alone. Null on success. */
    suspend fun sendTest(context: Context, title: String, body: String): AdminActionResult.Failure? = try {
        val container = (context.applicationContext as WawasanApplication).appContainer
        val token = Firebase.messaging.token.await()
        container.authedCaller.call {
            container.operationsApi.testPush(TestPushDto(target = "token", token = token, title = title, body = body), it)
        } as? AdminActionResult.Failure
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        failureOf(e)
    }

    private suspend fun register(context: Context, token: String, isAdmin: Boolean): AdminActionResult.Failure? {
        val container = (context.applicationContext as WawasanApplication).appContainer
        val result = container.authedCaller.call { bearer ->
            if (isAdmin) {
                // The topic brings new orders; the saved phone is what the server's own alerts go to.
                val saved = container.operationsApi.savePushToken(PushTokenDto(token), bearer)
                preferences(context).edit().putBoolean(KEY_ALERTS, saved.isSuccessful).apply()
                container.operationsApi.subscribeToTopic(PushTopicDto(token, ADMIN_TOPIC), bearer)
            } else {
                container.operationsApi.savePushToken(PushTokenDto(token), bearer).also {
                    preferences(context).edit().putBoolean(KEY_NAMED, it.body()?.app == PAKHUB).apply()
                }
            }
        }
        return result as? AdminActionResult.Failure
    }
}
