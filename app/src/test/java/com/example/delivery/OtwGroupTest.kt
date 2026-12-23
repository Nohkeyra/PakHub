package com.example.delivery

import com.example.domain.delivery.OtwGroup
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.feature.delivery.whatsappNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The cases of `src/lib/otwSession.test.ts` in Pu, and the 60-minute window of `server/services/otwOrders.ts`. */
class OtwGroupTest {
    private val today = "2026-11-03"

    private fun order(id: String, date: String, time: String, status: OrderStatus = OrderStatus.APPROVED) =
        OrderRecord(id = id, eventDateRaw = date, time = time, status = status, isDelivery = true)

    private fun group(source: OrderRecord, vararg others: OrderRecord) =
        OtwGroup.of(source, listOf(source, *others), today).map { it.id }

    @Test
    fun `honors the 10_00 and 14_00 boundaries`() {
        assertEquals(OtwGroup.Meal.BREAKFAST, OtwGroup.mealAt(600))
        assertEquals(OtwGroup.Meal.LUNCH, OtwGroup.mealAt(601))
        assertEquals(OtwGroup.Meal.LUNCH, OtwGroup.mealAt(840))
        assertEquals(OtwGroup.Meal.HI_TEA, OtwGroup.mealAt(841))
        assertEquals(listOf("a"), group(order("a", today, "09:45"), order("b", today, "10:15")))
    }

    @Test
    fun `reads the usual times and refuses others`() {
        assertEquals(510, OtwGroup.minuteOf("8:30 AM"))
        assertEquals(841, OtwGroup.minuteOf("14:01"))
        assertEquals(0, OtwGroup.minuteOf("12:00 am"))
        assertNull(OtwGroup.minuteOf("25:00"))
        assertNull(OtwGroup.minuteOf("8 AM"))
    }

    @Test
    fun `takes the deliveries of the same meal in the next hour of today`() {
        val found = group(
            order("a", today, "08:00"), order("late", today, "09:01"), order("c", today, "09:00"), order("b", today, "08:30"),
            order("before", today, "07:59"), order("lunch", today, "11:00"), order("tomorrow", "2026-11-04", "08:00"),
            order("done", today, "09:00", OrderStatus.COMPLETED), order("pickup", today, "09:00").copy(isDelivery = false),
            order("removed", today, "08:30").copy(deletedByAdmin = true),
        )
        assertEquals(listOf("a", "b", "c"), found)
    }

    @Test
    fun `nothing leaves on another day, at an invalid time or cancelled`() {
        assertEquals(emptyList<String>(), group(order("a", "2026-02-30", "08:00")))
        assertEquals(emptyList<String>(), group(order("b", today, "25:00")))
        assertEquals(emptyList<String>(), group(order("c", today, "08:00", OrderStatus.CANCELLED)))
    }

    @Test
    fun `keeps billed and older orders but never one that left or arrived`() {
        val found = group(
            order("billed", today, "08:00", OrderStatus.BILLED),
            order("batched", today, "08:10", OrderStatus.BILLED).copy(otwBatchId = "batch-1", deliveryStage = "on_the_way"),
            order("handed", today, "08:20").copy(deliveryStage = "delivered"),
            order("legacy", today, "08:30", OrderStatus.IN_TRANSIT),
        )
        assertEquals(listOf("billed", "legacy"), found)
    }

    @Test
    fun `WhatsApp gets the country code`() {
        assertEquals("60123456789", whatsappNumber("012-345 6789"))
        assertEquals("60123456789", whatsappNumber("+60 12-345 6789"))
    }
}
