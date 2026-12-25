package com.example.complete

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.compose.runtime.CompositionLocalProvider
import com.example.core.time.rememberToday
import com.example.domain.calendar.CalendarMonth
import com.example.domain.model.AdminDay
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AdminDayTest {
    @get:Rule val compose = createComposeRule()

    private fun order(id: String, date: String, status: OrderStatus = OrderStatus.PENDING, time: String = "") =
        OrderRecord(id = id, eventDateRaw = date, status = status, time = time)

    private fun nearest(vararg orders: OrderRecord) = AdminDay.from(orders.toList(), "2026-12-23").nearestWaiting?.id

    @Test
    fun `the waiting order that comes first is named`() {
        assertEquals("b", nearest(order("a", "2027-01-06"), order("b", "2026-12-24"), order("c", "2026-12-23", OrderStatus.BILLED)))
        assertEquals("early", nearest(order("late", "2026-12-24", time = "01:00 PM"), order("early", "2026-12-24", time = "08:30 AM")))
        assertNull(nearest(order("c", "2026-12-23", OrderStatus.BILLED), order("x", "2026-12-23", OrderStatus.CANCELLED)))
        assertNull(nearest(order("n", "")))
    }

    @Test
    fun `a forgotten order does not hide the one of tomorrow`() {
        assertEquals("b", nearest(order("old", "2026-12-01"), order("b", "2026-12-24")))
        assertEquals("old", nearest(order("old", "2026-12-20"), order("older", "2026-12-01")))
    }

    @Test
    fun `an invoice whose e-mail did not go out waits for the restaurant`() {
        val invoice = order("i", "2026-12-23", OrderStatus.BILLED).copy(officialInvoiceNo = "RW260001", totalAmount = 90.0)
        val orders = listOf(
            invoice.copy(id = "failed", invoiceDeliveryStatus = "failed"), invoice.copy(id = "unknown", invoiceDeliveryStatus = "uncertain"),
            invoice.copy(id = "sent", invoiceDeliveryStatus = "delivered"), invoice.copy(id = "off", invoiceDeliveryStatus = "failed", status = OrderStatus.CANCELLED),
        )
        assertEquals(listOf("failed", "unknown"), AdminDay.from(orders, "2026-12-23").emailProblems.map { it.id })
    }

    @Test
    fun `the day after crosses months, years and leap days`() {
        assertEquals("2026-12-24", CalendarMonth.dayAfter("2026-12-23"))
        assertEquals("2027-01-01", CalendarMonth.dayAfter("2026-12-31"))
        assertEquals("2028-02-29", CalendarMonth.dayAfter("2028-02-28"))
        assertEquals("2027-03-01", CalendarMonth.dayAfter("2027-02-28"))
    }

    @Test
    fun `a screen left open overnight knows the new day when the app comes back`() {
        var now = 1_798_038_000_000L
        var seen = ""
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
        compose.runOnUiThread { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        compose.setContent { CompositionLocalProvider(LocalLifecycleOwner provides owner) { seen = rememberToday { now } } }
        compose.waitForIdle()
        val first = seen
        compose.runOnIdle { owner.lifecycle.currentState = Lifecycle.State.STARTED }
        now += 24 * 60 * 60 * 1000L
        compose.runOnIdle { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        compose.waitForIdle()
        assertEquals(CalendarMonth.dayAfter(first), seen)
    }
}
