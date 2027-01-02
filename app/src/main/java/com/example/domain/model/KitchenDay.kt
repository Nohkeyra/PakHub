package com.example.domain.model

import com.example.domain.booking.BookingPolicy
import com.example.domain.booking.DishPcs
import com.example.domain.delivery.OtwGroup

/** One dish for the whole day, added up over the orders. [pieces] is set for a dish that is counted by the piece. */
data class KitchenDish(val name: String, val portions: Int, val pieces: Int?)

/** What one meal needs: "lunch" with its dishes, the most portions first. */
data class KitchenMeal(val meal: String, val dishes: List<KitchenDish>)

/** What the kitchen cooks on one day. Only orders the restaurant has accepted count. */
data class KitchenDay(
    val orders: List<OrderRecord>,
    val meals: List<KitchenMeal>,
    /** Orders of the day without an answer yet: not counted, and said so. */
    val undecided: Int,
) {
    companion object {
        private val ORDER_OF_MEALS = listOf("breakfast", "lunch", "hi_tea", "dinner", "")
        private val ACCEPTED = setOf(
            OrderStatus.APPROVED, OrderStatus.BILLED, OrderStatus.IN_TRANSIT, OrderStatus.DELIVERED, OrderStatus.COMPLETED,
        )
        private val SECTION_MEAL = mapOf("sarapan" to "breakfast", "tengahari" to "lunch", "hi tea" to "hi_tea")
        private val SECTIONS = SECTION_MEAL.keys + setOf("minuman", "lauk utama")
        private const val OTHER = "menu lain"

        fun from(orders: List<OrderRecord>, date: String): KitchenDay {
            val day = orders.filter { !it.deletedByAdmin && !it.isStopped && it.eventDateKey == date }
            val accepted = day.filter { it.status in ACCEPTED }
                .sortedBy { OtwGroup.minuteOf(it.time) ?: Int.MAX_VALUE }
            val meals = accepted.flatMap(::linesOf).groupBy { it.meal }.map { (meal, lines) ->
                KitchenMeal(
                    meal,
                    lines.groupBy { it.name.lowercase() to (it.pcs != null) }.values.map { same ->
                        KitchenDish(
                            same.first().name,
                            same.sumOf { it.portions },
                            if (same.first().pcs == null) null else same.sumOf { it.portions * (it.pcs ?: 0) },
                        )
                    }.sortedWith(compareByDescending<KitchenDish> { it.portions }.thenBy { it.name.lowercase() }),
                )
            }.sortedBy { ORDER_OF_MEALS.indexOf(it.meal).let { at -> if (at < 0) ORDER_OF_MEALS.size else at } }
            return KitchenDay(accepted, meals, day.size - accepted.size)
        }

        /** The dishes of one meal of an order as they were written, "Kuih Muih Campur (4 pcs per pax)". */
        fun dishesOf(order: OrderRecord, meal: String): List<String> {
            val lines = linesOf(order)
            // An order without meals has one price for everything.
            val own = if (order.meals.isEmpty()) lines else lines.filter { it.meal == mealKey(meal) }
            return own.map { DishPcs.nameWith(it.name, it.pcs) }.distinct()
        }

        private class Line(val meal: String, val name: String, val pcs: Int?, val portions: Int)

        private fun linesOf(order: OrderRecord): List<Line> {
            val meals = order.meals.ifEmpty { listOf("") }
            val written = meals.filter { order.menuByMeal[it].orEmpty().isNotBlank() }
            return if (written.isNotEmpty()) {
                written.flatMap { linesOf(order, order.menuByMeal.getValue(it), it) }
            } else {
                linesOf(order, order.menu, meals.first())
            }
        }

        /** [text] is "Tengahari: Ayam, Ikan | Minuman: Teh". A section named after another meal of the order belongs to that one. */
        private fun linesOf(order: OrderRecord, text: String, meal: String): List<Line> =
            text.split(" | ").map { it.trim() }.filter { it.isNotBlank() }.flatMap { section ->
                val label = section.substringBefore(": ", "").trim().lowercase()
                val body = section.substringAfter(": ").trim()
                val at = order.meals.firstOrNull { mealKey(it) == SECTION_MEAL[label] } ?: meal
                val portions = order.paxByMeal[at] ?: order.quantity
                // The customer's own words are not taken apart: a comma there does not always part two dishes.
                val isList = label in SECTIONS || label.isEmpty() && !BookingPolicy.isEmptyMenuTitle(section)
                val names = if (isList) body.split(", ") else listOf(if (label == OTHER) body else section)
                names.map { it.trim() }.filter { it.isNotBlank() }.map { name ->
                    val (dish, pcs) = DishPcs.split(name)
                    Line(mealKey(at), dish, pcs, portions)
                }
            }

        /** The two names of tea are one meal. */
        fun mealKey(meal: String): String = if (meal == "hi_tea_break" || meal == "tea_break") "hi_tea" else meal
    }
}
