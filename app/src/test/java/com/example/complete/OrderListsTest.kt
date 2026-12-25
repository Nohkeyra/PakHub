package com.example.complete

import com.example.domain.model.OrderPeriod
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.domain.model.SavedLocation
import com.example.domain.model.groupByPeriod
import com.example.domain.model.ordersToRepeat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class OrderListsTest {

    private fun order(id: String, date: String, menu: String = id, status: OrderStatus = OrderStatus.COMPLETED) =
        OrderRecord(id = id, eventDateRaw = date, menu = menu, status = status)

    @Test
    fun `orders are grouped by date, the nearest first and the past from the latest back`() {
        // 23 December 2026 is a Wednesday; the week ends on Sunday the 27th.
        val orders = listOf(
            order("old", "2026-11-01"), order("yesterday", "2026-12-22"), order("today", "2026-12-23"),
            order("sunday", "2026-12-27"), order("thursday", "2026-12-24"), order("monday", "2026-12-28"),
            order("undated", ""), order("next year", "2027-01-03"),
        )
        val groups = groupByPeriod(orders, "2026-12-23").map { (period, group) -> period to group.map { it.id } }
        assertEquals(
            listOf(
                OrderPeriod.TODAY to listOf("today"),
                OrderPeriod.THIS_WEEK to listOf("thursday", "sunday"),
                OrderPeriod.LATER to listOf("monday", "next year"),
                OrderPeriod.PAST to listOf("yesterday", "old"),
                OrderPeriod.NO_DATE to listOf("undated"),
            ),
            groups,
        )
        // On a Sunday nothing is left of the week, and on a Monday all of it.
        assertEquals(OrderPeriod.LATER, groupByPeriod(listOf(order("a", "2026-12-28")), "2026-12-27").single().first)
        assertEquals(OrderPeriod.THIS_WEEK, groupByPeriod(listOf(order("a", "2027-01-03")), "2026-12-28").single().first)
    }

    @Test
    fun `an order can be repeated once per menu, never one that was cancelled or is still to come`() {
        val orders = listOf(
            order("a", "2026-12-01", "Ayam"), order("b", "2026-12-10", "ayam"),
            order("cancelled", "2026-12-15", "Ikan", OrderStatus.CANCELLED), order("coming", "2026-12-30", "Daging"),
            order("c", "2026-11-01", "Udang"),
        )
        assertEquals(listOf("b", "c"), ordersToRepeat(orders, "2026-12-23").map { it.id })
    }

    @Test
    fun `dish names leave out the meals`() {
        assertEquals("Ayam, Ikan, Kuih", order("a", "", "Tengahari: Ayam, Ikan | Hi Tea: Kuih").dishNames)
    }

    private val web = mapOf(
        "id" to "loc_1", "label" to "Pejabat", "address" to "Menara A", "isDefault" to true,
        "coordinates" to mapOf("lat" to 2.9, "lng" to 101.7),
    )

    @Test
    fun `changing a location keeps the others and what only the web app knows`() {
        val other = mapOf("id" to "loc_2", "label" to "Dewan", "address" to "Dewan B")
        val location = SavedLocation.listFrom(listOf(web, other)).first()
        assertEquals(2.9, location.latitude!!, 0.0)

        val changed = SavedLocation.put(listOf(web, other), location.copy(label = "HQ", details = " Aras 3 "), "new")
        assertEquals(listOf(web + mapOf("label" to "HQ", "details" to "Aras 3"), other), changed)

        val moved = SavedLocation.put(listOf(web), location.copy(address = "Menara C"), "new").single() as Map<*, *>
        assertFalse("the pin belongs to the old address", "coordinates" in moved)
        assertEquals(true, moved["isDefault"])
    }

    @Test
    fun `one location is the main one and comes first`() {
        val other = mapOf("id" to "loc_2", "label" to "Dewan", "address" to "Dewan B")
        val hall = SavedLocation.listFrom(listOf(web, other)).last()
        assertEquals("loc_2", hall.id)
        val changed = SavedLocation.put(listOf(web, other), hall.copy(isMain = true), "new")
        assertEquals(listOf(web + ("isDefault" to false), other + ("isDefault" to true)), changed)
        assertEquals(listOf("loc_2", "loc_1"), SavedLocation.listFrom(changed).map { it.id })
    }

    @Test
    fun `a new location gets an id, and one that is gone elsewhere is added again`() {
        val added = SavedLocation.put(null, SavedLocation(label = "Rumah", address = "Jalan 1"), "loc_9")
        assertEquals(listOf(mapOf("id" to "loc_9", "label" to "Rumah", "address" to "Jalan 1")), added)
        assertEquals(1, SavedLocation.put(emptyList<Any>(), SavedLocation("loc_1", "Rumah", "Jalan 1"), "loc_9").size)
        assertEquals(emptyList<Any?>(), SavedLocation.remove(listOf(web), "loc_1"))
        assertEquals(emptyList<SavedLocation>(), SavedLocation.listFrom("not a list"))
    }
}
