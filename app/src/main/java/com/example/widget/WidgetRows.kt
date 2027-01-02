package com.example.widget

import android.content.Context
import com.example.R
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.domain.model.isRemovedByRestaurant
import com.example.feature.billing.mealLabel
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

/** The home screen widgets of Pu, under the same names. The last two are for the restaurant only. */
enum class WidgetKind { UPCOMING, RESPOND, SET_PRICE }

private const val MAX_ROWS = 20

private val FINISHED = setOf(
    OrderStatus.CANCELLED, OrderStatus.REJECTED, OrderStatus.CANCEL_REQUESTED, OrderStatus.DELIVERED, OrderStatus.COMPLETED,
)

/** Orders still to come: every order for an admin, the customer's own orders otherwise. */
fun upcomingOrders(orders: List<OrderRecord>, today: String): List<OrderRecord> = orders
    .filter { it.eventDateKey >= today && it.status !in FINISHED && !it.isRemovedByRestaurant && it.effectiveDeliveryStage != "delivered" }
    .sortedWith(compareBy({ it.eventDateKey }, { it.time }, { it.id }))

/** Same as `/api/widget/pending-orders` in Pu: a passed date still waits for an answer, no date goes last. */
fun ordersToAnswer(orders: List<OrderRecord>): List<OrderRecord> = orders
    .filter { it.status == OrderStatus.PENDING }
    .sortedWith(compareBy({ it.eventDateKey.isBlank() }, { it.eventDateKey }, { it.time }, { it.id }))

/** Same as `/api/widget/unpriced-orders` in Pu: open orders without a price, the oldest date first. */
fun ordersToPrice(orders: List<OrderRecord>): List<OrderRecord> = orders
    .filter { it.status == OrderStatus.PENDING || it.status == OrderStatus.APPROVED }
    .filterNot { it.prices.isNotEmpty() && (it.totalAmount ?: 0.0) > 0.0 }
    .sortedWith(compareBy({ it.eventDateKey }, { it.time }, { it.id }))

/** One order as drawn: two short lines on the left, two longer ones beside them. */
data class WidgetRow(
    val orderId: String,
    val top: String,
    val bottom: String,
    val title: String,
    val detail: String,
    val isLate: Boolean,
    /** Its date stands on the row above. */
    val isSameDay: Boolean,
)

data class WidgetList(val rows: List<WidgetRow>, val total: Int)

/**
 * [context] gives the language. With [isPrivate] nothing on the home screen tells who the client is.
 * With [isNarrow] the pax comes first, so it survives when the line is cut.
 */
fun widgetList(
    context: Context,
    kind: WidgetKind,
    orders: List<OrderRecord>,
    today: String,
    isPrivate: Boolean,
    look: WidgetLook = WidgetLook.default(kind),
    isNarrow: Boolean = false,
): WidgetList {
    val shown = when (kind) {
        WidgetKind.UPCOMING -> upcomingOrders(orders, today)
        WidgetKind.RESPOND -> ordersToAnswer(orders)
        WidgetKind.SET_PRICE -> ordersToPrice(orders)
    }
    val rows = shown.take(MAX_ROWS).mapIndexed { index, order ->
        val date = order.eventDateKey
        val isSameDay = index > 0 && date.isNotBlank() && shown[index - 1].eventDateKey == date
        row(context, kind, order, today, isPrivate, look, isNarrow, isSameDay)
    }
    return WidgetList(rows, shown.size)
}

private fun row(
    context: Context,
    kind: WidgetKind,
    order: OrderRecord,
    today: String,
    isPrivate: Boolean,
    look: WidgetLook,
    isNarrow: Boolean,
    isSameDay: Boolean,
): WidgetRow {
    val date = order.eventDateKey
    val isLate = date.isNotBlank() && date < today
    val meals = order.meals.map { context.getString(mealLabel(it)) }.distinct().joinToString(" + ")
    val pax = if (order.quantity > 0) "${order.quantity} pax" else ""
    val mealAndPax = if (isNarrow) line(pax, meals) else line(meals, pax)
    val anyOrder = context.getString(R.string.widget_order)
    val late = if (isLate) context.getString(R.string.widget_late) else ""
    val dayMonth = part(date, 8).ifEmpty { "–" }.let { day -> if (date.isBlank()) day else "$day ${month(context, date)}" }
    return when (kind) {
        WidgetKind.UPCOMING, WidgetKind.RESPOND -> WidgetRow(
            orderId = order.id,
            top = when {
                isSameDay -> ""
                !look.showTime -> part(date, 8).ifEmpty { "–" }
                // A date in another month carries its month, so it never reads as this month.
                date.isNotBlank() && date.take(7) == today.take(7) -> "${weekday(context, date)} ${part(date, 8)}"
                else -> dayMonth
            },
            bottom = when {
                look.showTime -> order.time
                isSameDay || date.isBlank() -> ""
                else -> month(context, date)
            },
            title = mealAndPax.ifEmpty { anyOrder },
            detail = line(late, secondLine(order, if (isPrivate) SecondLine.MENU else look.secondLine)),
            isLate = isLate,
            isSameDay = isSameDay,
        )
        WidgetKind.SET_PRICE -> WidgetRow(
            orderId = order.id,
            top = dayMonth,
            bottom = if (date.isBlank()) "" else weekday(context, date),
            title = if (isPrivate) line(anyOrder, meals) else order.displayClientTitle,
            detail = if (isNarrow) line(late, pax) else line(pax, late),
            isLate = isLate,
            isSameDay = isSameDay,
        )
    }
}

private fun secondLine(order: OrderRecord, choice: SecondLine): String = when (choice) {
    SecondLine.PLACE -> place(order)
    SecondLine.MENU -> ""
    SecondLine.COMPANY -> order.displayClientTitle
}.ifEmpty { menuBrief(order.dishNames) }

private fun line(first: String, second: String) = listOf(first, second).filter { it.isNotBlank() }.joinToString(" · ")

/** The number that starts at [from] in yyyy-MM-dd, without a leading zero. */
private fun part(date: String, from: Int): String = date.drop(from).take(2).trimStart('0')

private fun month(context: Context, date: String): String =
    context.resources.getStringArray(R.array.widget_months).getOrElse(date.substring(5, 7).toInt() - 1) { "" }

private fun weekday(context: Context, date: String): String {
    val calendar = GregorianCalendar(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(date.take(4).toInt(), date.substring(5, 7).toInt() - 1, date.substring(8, 10).toInt())
    }
    return context.resources.getStringArray(R.array.widget_days)[calendar.get(Calendar.DAY_OF_WEEK) - 1]
}

private val NO_PLACE = setOf("-", "n/a", "lokasi belum dinyatakan")

/** The room the customer typed, else the first part of the address. */
internal fun place(order: OrderRecord): String = order.locationDetails.trim().ifEmpty {
    order.location.substringBefore(',').trim().takeUnless { it.lowercase(Locale.ROOT) in NO_PLACE }.orEmpty()
}

/** The first two dishes, then "…" when there are more. */
internal fun menuBrief(menu: String): String {
    val dishes = menu.split(',', '\n', ';').map { it.trim() }.filter { it.isNotEmpty() }
    return dishes.take(2).joinToString(", ") + if (dishes.size > 2) "…" else ""
}
