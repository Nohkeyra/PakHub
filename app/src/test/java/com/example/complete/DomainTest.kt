package com.example.complete

import com.example.domain.model.nextStep
import com.example.domain.model.OrderStep
import com.example.domain.billing.OrderPricing
import com.example.domain.booking.BookingMeal
import com.example.domain.booking.MenuDish
import com.example.domain.booking.Reorder
import com.example.domain.calendar.CalendarMonth
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.domain.model.ordersToCsv
import com.example.widget.upcomingOrders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainTest {

    private val order = OrderRecord(
        id = "a", to = "Contoh Sdn Bhd", name = "Ali", email = "ali@example.com", billingAddress = "KL",
        eventDateRaw = "2027-01-05", quantity = 50, meals = listOf("lunch"), status = OrderStatus.BILLED,
        billingMode = "consolidated", totalAmount = 500.0,
    )

    /** 400 orders priced by Pu's own TypeScript; the server refuses a total that differs by one cent. */
    @Test
    fun `totals match Pu to the cent`() {
        val rows = javaClass.getResourceAsStream("/order_pricing_from_pu.csv")!!.bufferedReader().readLines()
        assertEquals(400, rows.size)
        rows.map { it.split(",") }.forEach { row ->
            val n = row.drop(1).map(String::toLong)
            val quote = OrderPricing.quote(
                order = order.copy(
                    quantity = n[0].toInt(),
                    meals = listOf("breakfast", "lunch"),
                    paxByMeal = mapOf("breakfast" to n[1].toInt(), "lunch" to n[0].toInt()),
                    preparationType = if (row[0] == "true") "buffet" else "meal_box",
                ),
                pricesCents = mapOf("breakfast" to n[2], "lunch" to n[3]),
                deliveryCents = n[4],
                serviceRateHundredths = n[5],
            )!!
            assertEquals(row.toString(), n[6], quote.serviceCents)
            assertEquals(row.toString(), n[7], quote.totalCents)
        }
    }

    @Test
    fun `amounts are read exactly`() {
        assertEquals(1250L, OrderPricing.parseHundredths("12.5"))
        assertEquals(1205L, OrderPricing.parseHundredths(" 12.05 "))
        listOf("", "-1", "1.234", "1e3", ".5", "RM5").forEach { assertNull(it, OrderPricing.parseHundredths(it)) }
    }

    @Test
    fun `a missing price gives no total and pickup has no delivery charge`() {
        assertNull(OrderPricing.quote(order, mapOf("lunch" to null), 0, 0))
        assertNull(OrderPricing.quote(order, mapOf("lunch" to 0L), 0, 0))
        val pickup = OrderPricing.quote(order.copy(isPickup = true), mapOf("lunch" to 1000L), 9900, 0)!!
        assertEquals(50_000L, pickup.totalCents)
    }

    @Test
    fun `a paid invoice and a consolidated page cannot be priced again`() {
        val invoiced = order.copy(officialInvoiceNo = "RW260001", billingMode = "individual")
        assertTrue(OrderPricing.canPrice(invoiced))
        assertFalse(OrderPricing.canPrice(invoiced.copy(paymentStatus = "paid")))
        assertFalse(OrderPricing.canPrice(order.copy(invoiceBatchNo = "RW260002")))
    }

    @Test
    fun `only matching orders share a consolidated invoice`() {
        val groups = OrderPricing.consolidationGroups(
            listOf(
                order,
                order.copy(id = "b", to = " CONTOH  sdn bhd ", eventDateRaw = "2027-01-02"),
                order.copy(id = "c", name = "Abu"),
                order.copy(id = "d", officialInvoiceNo = "RW260001"),
                order.copy(id = "e", billingMode = "individual"),
            ),
        )
        assertEquals(listOf(listOf("b", "a"), listOf("c")), groups.map { group -> group.map { it.id } })
    }

    @Test
    fun `reorder restores exact dishes and leaves the date empty`() {
        val menu = listOf(
            MenuDish("l1", nameBm = "Laksa Johor", category = "breakfast"),
            MenuDish("l2", nameBm = "Laksa Johor", category = "hi tea"),
            MenuDish("x", nameBm = "Ayam", category = "lunch", available = false),
        )
        val draft = Reorder.draftFrom(
            order.copy(meals = listOf("breakfast", "lunch"), menu = "Sarapan: Laksa Johor, Tiada Lagi | Tengahari: Ayam"),
            menu,
        )
        assertEquals(listOf("l1"), draft.dishes.map { it.id })
        assertEquals(listOf(BookingMeal.BREAKFAST, BookingMeal.LUNCH), draft.meals)
        assertEquals("", draft.date)
    }

    @Test
    fun `months start on Monday and cross years`() {
        val february = CalendarMonth(2027, 2)
        assertEquals(1, february.weeks().first().first())
        assertEquals(28, february.dayCount)
        assertEquals(listOf(null, null, null, null, 1, 2, 3), CalendarMonth(2027, 1).weeks().first())
        assertEquals(CalendarMonth(2027, 1), CalendarMonth(2026, 12).plus(1))
        assertEquals(CalendarMonth(2026, 12), CalendarMonth(2027, 1).plus(-1))
        assertEquals("2026-12-23", CalendarMonth.todayKey(java.time.Instant.parse("2026-12-22T16:00:00Z").toEpochMilli()))
    }

    @Test
    fun `export cannot run formulas and keeps quotes`() {
        val csv = ordersToCsv(listOf(order.copy(name = "=HYPERLINK(\"x\")", notes = "satu \"dua\"")))
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("\"'=HYPERLINK(\"\"x\"\")\""))
        assertTrue(csv.contains("\"satu \"\"dua\"\"\""))
    }

    @Test
    fun `widget lists only orders still to come`() {
        val shown = upcomingOrders(
            listOf(
                order,
                order.copy(id = "early", eventDateRaw = "2027-01-04"),
                order.copy(id = "past", eventDateRaw = "2026-12-01"),
                order.copy(id = "sent", deliveryStage = "delivered"),
                order.copy(id = "off", status = OrderStatus.CANCELLED),
            ),
            today = "2026-12-22",
        )
        assertEquals(listOf("early", "a"), shown.map { it.id })
    }

    @Test
    fun `the order sheet offers the step that comes next`() {
        val new = OrderRecord(id = "o", status = OrderStatus.PENDING)
        val billed = new.copy(status = OrderStatus.BILLED, officialInvoiceNo = "RW990001", totalAmount = 900.0)
        val away = billed.copy(deliveryStage = "on_the_way")
        val there = billed.copy(deliveryStage = "delivered")
        val steps = listOf(
            new to (OrderStep.PRICE to OrderStep.REMIND),
            billed to (OrderStep.ON_THE_WAY to OrderStep.OPEN_INVOICE),
            billed.copy(isPickup = true) to (OrderStep.MARK_PAID to OrderStep.OPEN_INVOICE),
            away to (OrderStep.DELIVERED to OrderStep.TRACK),
            there to (OrderStep.MARK_PAID to OrderStep.OPEN_INVOICE),
            there.copy(paymentStatus = "paid") to (null to OrderStep.OPEN_INVOICE),
            billed.copy(status = OrderStatus.CANCEL_REQUESTED, billedAt = "2026-12-01") to (OrderStep.DECIDE to OrderStep.OPEN_INVOICE),
            new.copy(status = OrderStatus.REJECTED) to (null to OrderStep.REORDER),
            new.copy(status = OrderStatus.CANCELLED) to (null to OrderStep.REORDER),
        )
        steps.forEach { (order, expected) ->
            assertEquals("restaurant, $order", expected.first, order.nextStep(isAdmin = true))
            assertEquals("customer, $order", expected.second, order.nextStep(isAdmin = false))
        }
    }
}
