package com.example.complete

import com.example.background.EventReminderWorker
import com.example.domain.delivery.arrivesAt
import com.example.domain.model.CancelBlock
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.domain.model.OrderStep
import com.example.domain.model.canHideOwn
import com.example.domain.model.cancelBlock
import com.example.domain.model.deletedOrders
import com.example.domain.model.isRemovedByRestaurant
import com.example.domain.model.nextStep
import com.example.domain.model.visibleOrders
import com.example.domain.model.wasUnpaidWhenDeleted
import com.example.feature.home.orderProgress
import com.example.widget.upcomingOrders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Who may take an order out of a list, and what is left of it. The same cases as `orderRemoval.test.ts` in Pu. */
class OrderRemovalTest {
    private val pending = OrderRecord(id = "p", eventDateRaw = "2099-01-06", time = "12:00", status = OrderStatus.PENDING)
    private val unpaid = pending.copy(
        id = "u", status = OrderStatus.BILLED, officialInvoiceNo = "RW990001", totalAmount = 900.0, billedAt = "2098-12-01",
    )
    private val paid = unpaid.copy(id = "b", paymentStatus = "paid")

    private fun OrderRecord.removed() = copy(id = "$id-", deletedByAdmin = true)

    private fun seenByCustomer(vararg orders: OrderRecord) = visibleOrders(orders.toList(), isAdmin = false).map { it.id }

    @Test
    fun `a customer hides an invoice only after it is paid, or an order the restaurant removed`() {
        assertFalse(pending.canHideOwn)
        assertFalse(unpaid.canHideOwn)
        assertTrue(paid.canHideOwn)
        assertTrue(pending.removed().canHideOwn)
    }

    @Test
    fun `an unpaid invoice that was hidden before shows again`() {
        assertEquals(listOf("u"), seenByCustomer(unpaid.copy(deletedByUser = true), paid.copy(deletedByUser = true)))
    }

    @Test
    fun `the customer still sees an order the restaurant removed, the admin does not`() {
        val orders = listOf(pending, pending.removed())
        assertEquals(listOf("p", "p-"), seenByCustomer(*orders.toTypedArray()))
        assertEquals(listOf("p"), visibleOrders(orders, isAdmin = true).map { it.id })
    }

    @Test
    fun `only an order that was still expected counts as removed`() {
        assertTrue(pending.removed().isRemovedByRestaurant)
        assertTrue(unpaid.removed().isRemovedByRestaurant)
        assertFalse(pending.isRemovedByRestaurant)
        assertFalse(paid.removed().isRemovedByRestaurant)
        listOf(OrderStatus.CANCELLED, OrderStatus.REJECTED, OrderStatus.DELIVERED, OrderStatus.COMPLETED).forEach {
            assertFalse(it.name, pending.removed().copy(status = it).isRemovedByRestaurant)
        }
    }

    @Test
    fun `nothing waits for a removed order`() {
        val gone = pending.removed()
        assertEquals(OrderStep.REORDER, gone.nextStep(isAdmin = false))
        assertEquals(CancelBlock.STATUS, gone.cancelBlock())
        assertNull(orderProgress(gone))
        assertFalse(gone.isWaiting)
        assertNull(gone.copy(latitude = 2.9, longitude = 101.6).arrivesAt)
        assertFalse(unpaid.removed().isUnpaidInvoice)
        assertFalse(unpaid.removed().copy(deliveryStage = "on_the_way").isOnTheWay)
        assertEquals(emptyList<String>(), upcomingOrders(listOf(gone), "2099-01-01").map { it.id })
        assertEquals(emptyList<String>(), EventReminderWorker.upcomingTomorrow(listOf(gone.copy(status = OrderStatus.APPROVED)), "2099-01-06", emptySet()).map { it.id })
    }

    @Test
    fun `the deleted list puts a lost debt first, then the newest`() {
        val old = pending.removed().copy(id = "old", createdAtMillis = 1)
        val new = pending.removed().copy(id = "new", createdAtMillis = 2)
        val debt = unpaid.removed().copy(id = "debt", createdAtMillis = 0)
        val list = deletedOrders(listOf(old, pending, debt, new))
        assertEquals(listOf("debt", "new", "old"), list.map { it.id })
        assertEquals(listOf(true, false, false), list.map { it.wasUnpaidWhenDeleted })
    }
}
