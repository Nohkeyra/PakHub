package com.example.domain.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

enum class OrderPeriod { TODAY, THIS_WEEK, LATER, PAST, NO_DATE }

/** The nearest event first, and the past from the latest back. A week ends on Sunday. */
fun groupByPeriod(orders: List<OrderRecord>, today: String): List<Pair<OrderPeriod, List<OrderRecord>>> {
    val sunday = endOfWeek(today)
    val groups = orders.groupBy { order ->
        val date = order.eventDateKey
        when {
            date.isBlank() -> OrderPeriod.NO_DATE
            date == today -> OrderPeriod.TODAY
            date < today -> OrderPeriod.PAST
            date <= sunday -> OrderPeriod.THIS_WEEK
            else -> OrderPeriod.LATER
        }
    }
    val byTime = compareBy<OrderRecord>({ it.eventDateKey }, { it.time.ifBlank { "99" } })
    return OrderPeriod.entries.mapNotNull { period ->
        val group = groups[period] ?: return@mapNotNull null
        period to when (period) {
            OrderPeriod.PAST -> group.sortedWith(byTime.reversed())
            OrderPeriod.NO_DATE -> group
            else -> group.sortedWith(byTime)
        }
    }
}

private fun endOfWeek(dateKey: String): String {
    val utc = TimeZone.getTimeZone("UTC")
    val format = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { timeZone = utc }
    val calendar = GregorianCalendar(utc).apply { time = format.parse(dateKey) ?: return dateKey }
    calendar.add(Calendar.DAY_OF_MONTH, (8 - calendar.get(Calendar.DAY_OF_WEEK)) % 7)
    return format.format(calendar.time)
}

/** The latest past orders to repeat, each menu once. */
fun ordersToRepeat(orders: List<OrderRecord>, today: String): List<OrderRecord> =
    orders.filter { !it.isStopped && !it.deletedByUser && it.eventDateKey.isNotBlank() && it.eventDateKey < today }
        .sortedByDescending { it.eventDateKey }
        .distinctBy { it.menu.trim().lowercase(Locale.ROOT) }
        .take(3)
