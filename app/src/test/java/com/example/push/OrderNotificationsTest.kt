package com.example.push

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import com.example.MainActivity
import com.example.core.localization.AppLanguage
import com.example.feature.delivery.RiderService
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30, 36], application = Application::class)
class OrderNotificationsTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val shown get() = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications
    private val sentAt = "2026-12-23T04:00:00.000Z"
    private val now = RiderService.millis(sentAt)!!

    @Before
    fun setUp() {
        shadowOf(app).grantPermissions("android.permission.POST_NOTIFICATIONS")
        PushManager.createChannel(app)
    }

    /** The same fields as `sendOrderStatusPush` in Pu sends to PakHub. */
    private fun receive(status: String, orderId: String = "order-1", at: Long = now) = OrderNotifications.show(
        app, "Tajuk", "Isi",
        mapOf(
            "type" to "order_status", "status" to status, "orderId" to orderId, "invoiceNo" to "RW260001",
            "timestamp" to sentAt, "title" to "Tajuk", "body" to "Isi", "pax" to "60", "location" to "Menara Contoh",
        ),
        messageId = "$status $orderId", language = AppLanguage.BAHASA_MELAYU, now = at,
    )

    private fun Notification.text(key: String) = extras.getCharSequence(key).toString()

    @Test
    fun `on the way shows a bar, and delivered fills the same one`() {
        receive("in_transit")
        val moving = shown.single()
        assertEquals("Dalam perjalanan", moving.text(Notification.EXTRA_TITLE))
        assertEquals("60 pax · Menara Contoh", moving.text(Notification.EXTRA_TEXT))
        assertEquals(70, moving.extras.getInt(Notification.EXTRA_PROGRESS))
        assertEquals(true, NotificationCompat.getOngoing(moving))
        receive("delivered")
        val done = shown.single()
        assertEquals("Dah sampai. Selamat menjamu selera!", done.text(Notification.EXTRA_TITLE))
        assertEquals(100, done.extras.getInt(Notification.EXTRA_PROGRESS))
        assertEquals(false, NotificationCompat.getOngoing(done))
    }

    @Test
    fun `each order has its own bar, and a cancelled one goes away`() {
        receive("in_transit")
        receive("in_transit", "order-2")
        assertEquals(2, shown.size)
        receive("cancelled")
        assertEquals(setOf("Tajuk", "Dalam perjalanan"), shown.map { it.text(Notification.EXTRA_TITLE) }.toSet())
        assertEquals(2, shown.size)
    }

    @Test
    fun `other news is an ordinary notification, and an old departure is not shown`() {
        receive("in_transit", at = now + 5 * 60 * 60_000L)
        assertEquals(0, shown.size)
        receive("billed")
        assertEquals("Isi", shown.single().text(Notification.EXTRA_TEXT))
        assertEquals(0, shown.single().extras.getInt(Notification.EXTRA_PROGRESS))
    }

    @Test
    fun `a message from the restaurant opens the messages, other news its order`() {
        fun tapped(status: String) = receive(status).let { shadowOf(shown.single().contentIntent).savedIntent }
        val message = tapped("message")
        assertEquals("inbox", message.getStringExtra(MainActivity.EXTRA_PLACE))
        assertEquals(null, message.getStringExtra(MainActivity.EXTRA_ORDER_ID))
        assertEquals("Isi", shown.single().extras.getCharSequence(Notification.EXTRA_BIG_TEXT).toString())
        app.getSystemService(NotificationManager::class.java).cancelAll()
        val billed = tapped("billed")
        assertEquals("order-1", billed.getStringExtra(MainActivity.EXTRA_ORDER_ID))
        assertEquals(null, billed.getStringExtra(MainActivity.EXTRA_PLACE))
    }
}
