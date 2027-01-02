package com.example.domain.calendar

import com.example.domain.model.OrderRecord

data class MealBooking(val count: Int, val pax: Int)

/** Bookings and pax of each meal. Counted from the admin's own orders, because the server tells only whether a meal is taken. */
fun mealBookings(orders: List<OrderRecord>): Map<String, MealBooking> =
    orders.flatMap { order -> order.meals.distinct().map { it to (order.paxByMeal[it] ?: order.quantity) } }
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, pax) -> MealBooking(pax.size, pax.sum()) }
