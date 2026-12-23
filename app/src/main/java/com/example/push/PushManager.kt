package com.example.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.example.R
import com.example.WawasanApplication
import com.example.data.remote.PushTokenDto
import com.example.data.remote.PushTopicDto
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

    private suspend fun register(context: Context, token: String, isAdmin: Boolean): AdminActionResult.Failure? {
        val container = (context.applicationContext as WawasanApplication).appContainer
        val result = container.authedCaller.call { bearer ->
            if (isAdmin) {
                container.operationsApi.subscribeToTopic(PushTopicDto(token, ADMIN_TOPIC), bearer)
            } else {
                container.operationsApi.savePushToken(PushTokenDto(token), bearer)
            }
        }
        return result as? AdminActionResult.Failure
    }
}
