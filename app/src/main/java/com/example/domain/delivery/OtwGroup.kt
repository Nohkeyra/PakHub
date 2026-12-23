package com.example.domain.delivery

import com.example.domain.calendar.CalendarMonth
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus

/**
 * Port of `src/lib/otwSession.ts` and of the 60-minute window in `server/services/otwOrders.ts`:
 * the deliveries that leave together with one order. It is a preview; the server selects again.
 */
object OtwGroup {
    enum class Meal { BREAKFAST, LUNCH, HI_TEA }

    private const val WINDOW_MINUTES = 60
    private val STATUSES = setOf(OrderStatus.APPROVED, OrderStatus.BILLED, OrderStatus.IN_TRANSIT)
    private val HOURS_24 = Regex("""(\d{1,2}):(\d{2})(?::00)?""")
    private val HOURS_12 = Regex("""(\d{1,2}):(\d{2})\s*(AM|PM)""", RegexOption.IGNORE_CASE)

    fun minuteOf(time: String): Int? {
        val text = time.trim()
        HOURS_24.matchEntire(text)?.let { match ->
            val (hour, minute) = match.destructured.let { (h, m) -> h.toInt() to m.toInt() }
            return if (hour < 24 && minute < 60) hour * 60 + minute else null
        }
        val match = HOURS_12.matchEntire(text) ?: return null
        val hour = match.groupValues[1].toInt()
        val minute = match.groupValues[2].toInt()
        if (hour !in 1..12 || minute >= 60) return null
        return (hour % 12 + if (match.groupValues[3].equals("PM", ignoreCase = true)) 12 else 0) * 60 + minute
    }

    fun mealAt(minute: Int): Meal = when {
        minute <= 10 * 60 -> Meal.BREAKFAST
        minute <= 14 * 60 -> Meal.LUNCH
        else -> Meal.HI_TEA
    }

    /** Empty when [order] itself cannot leave now. */
    fun of(order: OrderRecord, orders: List<OrderRecord>, today: String = CalendarMonth.todayKey()): List<OrderRecord> {
        val start = minuteOf(order.time) ?: return emptyList()
        if (!canLeave(order, today)) return emptyList()
        return orders.distinctBy { it.id }
            .filter { canLeave(it, today) }
            .mapNotNull { other -> minuteOf(other.time)?.let { it to other } }
            .filter { (minute, _) -> minute in start..start + WINDOW_MINUTES && mealAt(minute) == mealAt(start) }
            .sortedBy { it.first }
            .map { it.second }
    }

    private fun canLeave(order: OrderRecord, today: String) =
        order.isDelivery && !order.deletedByAdmin && order.status in STATUSES && order.otwBatchId.isBlank() &&
            order.effectiveDeliveryStage != "delivered" && order.eventDateRaw == today
}
