package com.example.complete

import com.example.domain.model.nextStep
import com.example.domain.model.OrderStep
import com.example.domain.billing.FinanceEmail
import com.example.domain.billing.InvoiceRecipients
import com.example.domain.billing.OrderPricing
import com.example.data.remote.CreateOrderRequestDto
import com.example.domain.booking.BookingDraft
import com.example.domain.booking.BookingEventType
import com.example.domain.booking.BookingField
import com.example.domain.booking.BookingIssue
import com.example.domain.booking.BookingMeal
import com.example.domain.booking.BookingPolicy
import com.example.domain.booking.DeliveryMethod
import com.example.domain.booking.MenuDish
import com.example.domain.booking.Reorder
import com.example.domain.calendar.CalendarMonth
import com.example.domain.model.CancelBlock
import com.example.domain.model.OrderCancellation
import com.example.domain.model.OrderRecord
import com.example.domain.model.cancelBlock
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
    fun `reorder restores exact dishes, keeps the others as a request and leaves the date and notes empty`() {
        val menu = listOf(
            MenuDish("l1", nameBm = "Laksa Johor", category = "breakfast"),
            MenuDish("l2", nameBm = "Laksa Johor", category = "hi tea"),
            MenuDish("x", nameBm = "Ayam", category = "lunch", available = false),
        )
        val draft = Reorder.draftFrom(
            order.copy(meals = listOf("breakfast", "lunch"), menu = "Sarapan: Laksa Johor, Tiada Lagi | Tengahari: Ayam | Menu Lain: Kuih", customMenu = "Kuih", notes = "Lama"),
            menu,
        )
        assertEquals(listOf("l1"), draft.dishes.map { it.id })
        assertEquals(listOf(BookingMeal.BREAKFAST, BookingMeal.LUNCH), draft.meals)
        assertEquals("Kuih, Tiada Lagi, Ayam", draft.customMenu)
        assertEquals("", draft.date + draft.notes)
        val kuih = listOf(MenuDish("k", nameBm = "Kuih Muih Campur", category = "breakfast", pricePcs = 2))
        fun pcs(text: String) = Reorder.draftFrom(order.copy(meals = listOf("breakfast"), menu = text), kuih).dishes.map { it.pcsPerPax }
        assertEquals(listOf(4), pcs("Sarapan: Kuih Muih Campur (4 pcs per pax)"))
        assertEquals(listOf(2), pcs("Sarapan: Kuih Muih Campur"))
        assertEquals("", Reorder.draftFrom(order.copy(menu = "Set Box Makanan & Minuman", customMenu = "Set Box Makanan dan Minuman"), menu).customMenu)
    }

    /** The same answers as `invoiceRecipients.test.ts` in Pu. */
    @Test
    fun `an invoice goes to the finance office with a copy to the customer`() {
        assertEquals(InvoiceRecipients("ali@example.com"), FinanceEmail.recipientsOf(order))
        assertEquals(InvoiceRecipients("ali@example.com"), FinanceEmail.recipientsOf(order.copy(financeEmail = "bukan emel")))
        assertEquals(InvoiceRecipients("fin@example.com", "ali@example.com"), FinanceEmail.recipientsOf(order.copy(financeEmail = "fin@example.com")))
        assertEquals(InvoiceRecipients("ali@example.com"), FinanceEmail.recipientsOf(order.copy(financeEmail = "ALI@example.com")))
        assertEquals(InvoiceRecipients("fin@example.com"), FinanceEmail.recipientsOf(order.copy(email = "", financeEmail = "fin@example.com")))
    }

    @Test
    fun `a consolidated invoice uses the one finance e-mail its orders name`() {
        val held = order.copy(invoiceBatchNo = "B1")
        val named = held.copy(id = "b", financeEmail = "fin@example.com")
        assertEquals("fin@example.com", FinanceEmail.withBatch(held, listOf(held, named)).financeEmail)
        assertEquals("", FinanceEmail.withBatch(held, listOf(held, named, named.copy(id = "c", financeEmail = "lain@example.com"))).financeEmail)
        assertEquals("", FinanceEmail.withBatch(order, listOf(named)).financeEmail)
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

    /** The same cases as `orderCancellation.test.ts` in Pu. */
    @Test
    fun `a customer asks to cancel in the app until ten hours before the event`() {
        val start = BookingPolicy.eventMillis("2027-01-05", "12:30")!!
        val hour = 3_600_000L
        val booked = order.copy(time = "12:30")
        assertNull(booked.cancelBlock(start - 10 * hour))
        assertEquals(CancelBlock.TOO_LATE, booked.cancelBlock(start - 10 * hour + 1))
        assertEquals(CancelBlock.TOO_LATE, booked.cancelBlock(start + hour))
        // Without a readable time the event starts with its day.
        assertEquals(CancelBlock.TOO_LATE, booked.copy(time = "petang").cancelBlock(BookingPolicy.eventMillis("2027-01-05", "00:00")!! - hour))
        assertEquals(CancelBlock.ON_THE_WAY, booked.copy(deliveryStage = "on_the_way").cancelBlock(start - 48 * hour))
        listOf(OrderStatus.CANCEL_REQUESTED, OrderStatus.REJECTED, OrderStatus.CANCELLED, OrderStatus.COMPLETED).forEach {
            assertEquals(CancelBlock.STATUS, booked.copy(status = it).cancelBlock(start - 48 * hour))
        }
    }

    @Test
    fun `a cancellation charge is read exactly or not at all`() {
        assertEquals(15_000L, OrderCancellation.parseCharge("150"))
        assertEquals(150_050L, OrderCancellation.parseCharge(" 1,500.50 "))
        listOf("", "0", "-5", "1,5", "1.234", "RM5", "1,50", "10000000").forEach { assertNull(it, OrderCancellation.parseCharge(it)) }
    }

    @Test
    fun `collecting the food needs no address and sends none`() {
        val collected = BookingDraft(
            eventType = BookingEventType.PRIVATE, meals = listOf(BookingMeal.LUNCH), name = "Ali", phone = "0123456789",
            email = "ali@example.com", date = "2027-01-05", delivery = DeliveryMethod.PICKUP,
        )
        val now = BookingPolicy.eventMillis("2027-01-01", "12:00")!!
        assertEquals(emptyMap<BookingField, BookingIssue>(), BookingPolicy.validateDetails(collected, now))
        assertEquals(
            BookingIssue.LOCATION_REQUIRED,
            BookingPolicy.validateDetails(collected.copy(delivery = DeliveryMethod.DELIVERY), now)[BookingField.LOCATION],
        )
        val request = CreateOrderRequestDto.from(
            collected.copy(location = "Alamat lama", locationDetails = "Aras 2", latitude = 2.9, longitude = 101.7), "uid", "bm", "key",
        )
        assertEquals("pickup", request.delivery)
        assertEquals("", request.location + request.locationDetails)
        assertNull(request.locationCoordinates)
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
            new.copy(status = OrderStatus.APPROVED) to (OrderStep.PRICE to OrderStep.REMIND),
            new.copy(status = OrderStatus.REJECTED) to (null to OrderStep.REORDER),
            new.copy(status = OrderStatus.CANCELLED) to (null to OrderStep.REORDER),
        )
        steps.forEach { (order, expected) ->
            assertEquals("restaurant, $order", expected.first, order.nextStep(isAdmin = true))
            assertEquals("customer, $order", expected.second, order.nextStep(isAdmin = false))
        }
    }
}
