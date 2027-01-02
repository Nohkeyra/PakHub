package com.example.kitchen

import com.example.domain.model.CompanyDebt
import com.example.domain.model.KitchenDay
import com.example.domain.model.KitchenDish
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.domain.model.UnpaidInvoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KitchenAndDebtTest {
    private val day = "2027-01-04"
    private fun order(id: String, menu: String, pax: Int, status: OrderStatus = OrderStatus.APPROVED) =
        OrderRecord(id = id, to = "Contoh Sdn Bhd", eventDateRaw = day, quantity = pax, meals = listOf("lunch"), menu = menu, status = status)

    private fun KitchenDay.of(meal: String) = meals.first { it.meal == meal }.dishes

    @Test
    fun `the same dish of two orders is one line`() {
        val kitchen = KitchenDay.from(
            listOf(order("a", "Tengahari: Ayam Masak Merah, Nasi Putih", 60), order("b", "Tengahari: ayam masak merah | Minuman: Teh O", 45)),
            day,
        )
        assertEquals(
            listOf(KitchenDish("Ayam Masak Merah", 105, null), KitchenDish("Nasi Putih", 60, null), KitchenDish("Teh O", 45, null)),
            kitchen.of("lunch"),
        )
    }

    @Test
    fun `each meal counts its own people, also without a menu per meal`() {
        val two = order("a", "Sarapan: Mihun | Tengahari: Ayam", 150).copy(
            meals = listOf("breakfast", "lunch"), paxByMeal = mapOf("breakfast" to 100, "lunch" to 150),
        )
        val written = two.copy(id = "b", menuByMeal = mapOf("breakfast" to "Mihun | Minuman: Kopi", "lunch" to "Ayam"))
        val kitchen = KitchenDay.from(listOf(two, written), day)
        assertEquals(listOf("breakfast", "lunch"), kitchen.meals.map { it.meal })
        assertEquals(listOf(KitchenDish("Mihun", 200, null), KitchenDish("Kopi", 100, null)), kitchen.of("breakfast"))
        assertEquals(listOf(KitchenDish("Ayam", 300, null)), kitchen.of("lunch"))
    }

    @Test
    fun `kuih is counted by the piece and the customer's own words stay whole`() {
        val kitchen = KitchenDay.from(
            listOf(
                order("a", "Hi Tea: Kuih Muih Campur (4 pcs per pax) | Menu Lain: Kek, potong kecil", 10).copy(meals = listOf("tea_break")),
                order("b", "Hi Tea: Kuih Muih Campur (2 pcs per pax)", 20).copy(meals = listOf("hi_tea")),
            ),
            day,
        )
        assertEquals(listOf(KitchenDish("Kuih Muih Campur", 30, 80), KitchenDish("Kek, potong kecil", 10, null)), kitchen.of("hi_tea"))
    }

    @Test
    fun `an order without an answer is named, a stopped one and another day are not there`() {
        val kitchen = KitchenDay.from(
            listOf(
                order("p", "Ayam", 10, OrderStatus.PENDING), order("c", "Ayam", 10, OrderStatus.CANCEL_REQUESTED),
                order("x", "Ayam", 10, OrderStatus.CANCELLED), order("r", "Ayam", 10, OrderStatus.REJECTED),
                order("o", "Ayam", 10).copy(eventDateRaw = "2027-01-05"), order("d", "Ayam", 10).copy(deletedByAdmin = true),
            ),
            day,
        )
        assertEquals(2, kitchen.undecided)
        assertEquals(emptyList<OrderRecord>(), kitchen.orders)
    }

    private val now = 1_798_848_000_000L // 2027-01-02T00:00:00Z
    private fun bill(id: String, company: String, no: String, rm: Double, issued: String) = order(id, "Ayam", 10, OrderStatus.BILLED)
        .copy(to = company, officialInvoiceNo = no, totalAmount = rm, billedAt = issued, billedAtRaw = issued)

    @Test
    fun `a company owes over all its invoices, however its name is typed`() {
        val debts = CompanyDebt.from(
            listOf(
                bill("a", "Contoh Gas Sdn Bhd", "RW260001", 100.10, "2026-12-03T00:00:00.000Z"),
                bill("b", "contoh gas  sdn bhd ", "RW260002", 200.20, "2026-12-30T00:00:00.000Z"),
                bill("c", "Lain Sdn Bhd", "RW260003", 1000.0, "2026-12-30T00:00:00.000Z"),
                bill("d", "Lain Sdn Bhd", "RW260004", 5000.0, "2026-12-30T00:00:00.000Z").copy(paymentStatus = "paid"),
            ),
            now,
        )
        assertEquals(listOf("Lain Sdn Bhd" to 100_000L, "Contoh Gas Sdn Bhd" to 30_030L), debts.map { it.company to it.cents })
        assertEquals(30, debts[1].oldestDays)
    }

    @Test
    fun `a consolidated invoice is one debt, and an unknown date has no age`() {
        val shared = bill("a", "X", "", 100.0, "").copy(invoiceBatchNo = "B1", consolidatedInvoiceNo = "RW270009")
        val invoices = UnpaidInvoice.listOf(listOf(shared, shared.copy(id = "b", totalAmount = 50.0)), now)
        assertEquals(1, invoices.size)
        assertEquals("RW270009", invoices.single().number)
        assertEquals(15_000L, invoices.single().cents)
        assertNull(invoices.single().days)
    }
}
