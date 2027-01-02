package com.example.calendar

import com.example.domain.calendar.MealBooking
import com.example.domain.calendar.mealBookings
import com.example.domain.model.OrderRecord
import org.junit.Assert.assertEquals
import org.junit.Test

/** The server tells only whether a meal is taken. The figures of a day come from the admin's own orders. */
class DayBookingTest {
    @Test
    fun `the pax of each meal is counted from the orders of the day`() {
        val lunch = OrderRecord(id = "a", quantity = 60, meals = listOf("lunch"))
        val both = OrderRecord(id = "b", quantity = 50, meals = listOf("breakfast", "lunch"), paxByMeal = mapOf("breakfast" to 20))
        assertEquals(
            mapOf("lunch" to MealBooking(2, 110), "breakfast" to MealBooking(1, 20)),
            mealBookings(listOf(lunch, both)),
        )
    }
}
