package com.example.kitchen

import com.example.domain.billing.PriceHint
import com.example.domain.billing.PriceHints
import com.example.domain.booking.MenuDish
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PriceHintsTest {
    private val menu = listOf(
        MenuDish("a", "Fried Noodles", "Mee Goreng", price = 8.0, category = "breakfast"),
        MenuDish("k1", "Kuih Mix", "Kuih Campur", price = 3.5, category = "breakfast", pricePcs = 2),
        MenuDish("k2", "Kuih Mix", "Kuih Campur", price = 4.0, category = "hi tea", pricePcs = 2),
    )
    private val now = OrderRecord(
        id = "now", to = "Contoh Sdn Bhd", eventDateRaw = "2027-01-04", quantity = 50, meals = listOf("breakfast"),
        menu = "Sarapan: Mee Goreng, Kuih Campur (2 pcs per pax)", preparationType = "meal_box",
    )
    private fun past(id: String, day: String, price: Double) =
        now.copy(id = id, eventDateRaw = day, prices = mapOf("breakfast" to price), status = OrderStatus.BILLED)

    private fun hint(vararg orders: OrderRecord, order: OrderRecord = now) = PriceHints.of(order, order.meals.first(), orders.toList(), menu)

    @Test
    fun `the newest price of the same client and dishes, in any language and order`() {
        val english = past("new", "2026-12-12", 9.5).copy(to = "contoh  sdn bhd", menu = "Sarapan: Kuih Mix (2 pcs per pax), Fried Noodles")
        assertEquals(PriceHint.Last(950, "2026-12-12"), hint(past("old", "2026-10-01", 9.0), english))
    }

    @Test
    fun `another client, other dishes or pieces, a buffet and a stopped order say nothing`() {
        val like = past("x", "2026-12-12", 9.0)
        assertNull(
            hint(
                like.copy(to = "Lain Sdn Bhd"), like.copy(menu = "Sarapan: Mee Goreng"), like.copy(menu = "Sarapan: Mee Goreng, Kuih Campur (4 pcs per pax)"),
                like.copy(preparationType = "buffet"), like.copy(status = OrderStatus.CANCELLED), like.copy(prices = emptyMap()), like.copy(id = "now"),
            ),
        )
    }

    @Test
    fun `private events are not one client`() {
        val private = "Majlis Persendirian"
        assertNull(hint(past("x", "2026-12-12", 9.0).copy(to = private), order = now.copy(to = private)))
    }

    @Test
    fun `one dish has the price of the menu, by the piece and of its own meal`() {
        assertEquals(PriceHint.Menu(800), hint(order = now.copy(menu = "Sarapan: Mee Goreng")))
        val tea = now.copy(meals = listOf("tea_break"), menu = "Hi Tea: Kuih Campur (4 pcs per pax)")
        assertEquals(PriceHint.Menu(800), hint(order = tea))
        assertNull(hint(order = now.copy(menu = "Menu Lain: Laksa")))
    }

    @Test
    fun `a rice set has his own price, not that of the rice alone`() {
        val rice = MenuDish("m", "Nasi Minyak", "Nasi Minyak", price = 5.0, category = "lunch")
        val set = now.copy(meals = listOf("lunch"), menu = "Tengahari: Nasi Minyak, Ayam Masak Merah | Minuman: Sirap Bandung")
        fun of(order: OrderRecord, vararg past: OrderRecord) = PriceHints.of(order, "lunch", past.toList(), menu + rice)
        assertEquals(PriceHint.RiceSet(2_000), of(set))
        assertEquals(PriceHint.RiceSet(2_000), of(set.copy(menu = "Tengahari: Nasi Minyak")))
        assertEquals(PriceHint.RiceSet(2_000), of(set.copy(menu = "Menu Lain: nasi briyani ayam, acar")))
        assertNull(of(set.copy(menu = "Tengahari: Nasi Minyak", preparationType = "buffet")))
        val paid = set.copy(id = "p", eventDateRaw = "2026-12-12", prices = mapOf("lunch" to 18.0), status = OrderStatus.BILLED)
        assertEquals(PriceHint.Last(1_800, "2026-12-12"), of(set, paid))
    }

    @Test
    fun `the market differs for a box and a buffet`() {
        assertEquals(1_440L..1_992L, PriceHints.market(now, "lunch"))
        assertEquals(4_145L..6_490L, PriceHints.market(now.copy(preparationType = "buffet"), "lunch"))
        assertNull(PriceHints.market(now, "default"))
    }
}
