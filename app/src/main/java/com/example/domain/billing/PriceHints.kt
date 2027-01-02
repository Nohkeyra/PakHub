package com.example.domain.billing

import com.example.domain.booking.DishPcs
import com.example.domain.booking.MenuDish
import com.example.domain.model.KitchenDay
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus

/** A price per person the admin can take over with one press. He still checks it and bills. */
sealed interface PriceHint {
    val cents: Long

    /** What this client paid for the same dishes, on the event day [date]. */
    data class Last(override val cents: Long, val date: String) : PriceHint

    /** What Noh normally asks for a rice set with a drink. */
    data class RiceSet(override val cents: Long) : PriceHint

    /** The menu's own price, only when one dish was chosen: added up, the dishes of a set cost far too much. */
    data class Menu(override val cents: Long) : PriceHint
}

object PriceHints {
    private val STOPPED = setOf(OrderStatus.PENDING, OrderStatus.CANCELLED, OrderStatus.REJECTED, OrderStatus.CANCEL_REQUESTED)

    /**
     * Prices per person that caterers in Kuala Lumpur and Selangor published themselves, September to December 2026:
     * the middle half of the GatherPlate index for lunch, tea and buffet, and single price lists for breakfast.
     * Only something to compare with. See docs/HARGA-PASARAN.md for the sources and when to look again.
     */
    const val MARKET_YEAR = 2026

    fun market(order: OrderRecord, meal: String): LongRange? {
        val isBuffet = order.preparationType == "buffet"
        return when (KitchenDay.mealKey(meal)) {
            "breakfast" -> if (isBuffet) null else 1_000L..2_000L
            "lunch", "dinner" -> if (isBuffet) 4_145L..6_490L else 1_440L..1_992L
            "hi_tea" -> 1_800L..2_500L
            else -> null
        }
    }

    fun of(order: OrderRecord, meal: String, orders: List<OrderRecord>, menu: List<MenuDish>): PriceHint? =
        last(order, meal, orders, menu) ?: riceSet(order, meal) ?: fromMenu(order, meal, menu)

    /**
     * "Nasi yang berset seperti nasi tomato, nasi briyani, nasi minyak set dgn air, normally saya charge RM20" (Noh, 2 January 2027).
     * The menu holds the price of the rice alone, RM 5 for nasi minyak, so it may not speak for the set.
     */
    private fun riceSet(order: OrderRecord, meal: String): PriceHint.RiceSet? {
        if (order.preparationType == "buffet") return null
        val isSet = KitchenDay.dishesOf(order, meal).any { dish -> SET_RICE.any { dish.contains(it, ignoreCase = true) } }
        return if (isSet) PriceHint.RiceSet(RICE_SET_CENTS) else null
    }

    private const val RICE_SET_CENTS = 2_000L
    private val SET_RICE = listOf("nasi tomato", "nasi briyani", "nasi beriani", "nasi minyak")

    private fun last(order: OrderRecord, meal: String, orders: List<OrderRecord>, menu: List<MenuDish>): PriceHint.Last? {
        val client = OrderPricing.matchText(order.to)
        val dishes = dishesOf(order, meal, menu)
        if (client.isBlank() || client == PRIVATE || dishes.isEmpty()) return null
        return orders.asSequence()
            .filter { it.id != order.id && !it.deletedByAdmin && it.status !in STOPPED }
            .filter { OrderPricing.matchText(it.to) == client && it.preparationType == order.preparationType }
            .sortedByDescending { it.eventDateKey }
            .firstNotNullOfOrNull { past ->
                OrderPricing.mealsOf(past)
                    .firstOrNull { KitchenDay.mealKey(it) == KitchenDay.mealKey(meal) && dishesOf(past, it, menu) == dishes }
                    ?.let { past.prices[it] }
                    ?.let(::centsOf)
                    ?.let { PriceHint.Last(it, past.eventDateKey) }
            }
    }

    private fun fromMenu(order: OrderRecord, meal: String, menu: List<MenuDish>): PriceHint.Menu? {
        val written = KitchenDay.dishesOf(order, meal).singleOrNull() ?: return null
        val (name, pcs) = DishPcs.split(written)
        // In a buffet too, the rice alone is not the price of the meal.
        if (SET_RICE.any { name.contains(it, ignoreCase = true) }) return null
        val named = menu.filter { it.isNamed(name) }
        val category = if (KitchenDay.mealKey(meal) == "hi_tea") "hi tea" else meal
        val dish = named.firstOrNull { it.category == category } ?: named.firstOrNull() ?: return null
        val cents = centsOf(dish.price) ?: return null
        val covered = dish.pricePcs?.takeIf { it > 0 }
        return PriceHint.Menu(if (pcs != null && covered != null) Math.round(cents.toDouble() * pcs / covered) else cents)
    }

    /** The same dish is one dish in either language. */
    private fun dishesOf(order: OrderRecord, meal: String, menu: List<MenuDish>): Set<String> =
        KitchenDay.dishesOf(order, meal).map { written ->
            val (name, pcs) = DishPcs.split(written)
            val known = menu.firstOrNull { it.isNamed(name) }?.nameBm?.ifBlank { null } ?: name
            OrderPricing.matchText(DishPcs.nameWith(known, pcs))
        }.toSet()

    private fun MenuDish.isNamed(name: String) = nameBm.equals(name, ignoreCase = true) || nameEn.equals(name, ignoreCase = true)

    private fun centsOf(price: Double): Long? = price.takeIf { it.isFinite() && it > 0 }?.let { Math.round(it * 100) }

    /** What the server calls every order without a company: not one client. */
    private const val PRIVATE = "majlis persendirian"
}
