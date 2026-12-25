package com.example.domain.calendar

import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

/** One month as shown on screen. Dates are yyyy-MM-dd keys, so no time zone can shift them. */
data class CalendarMonth(val year: Int, val month: Int) {

    val key: String get() = String.format(Locale.ROOT, "%04d-%02d", year, month)

    val dayCount: Int get() = firstDay().getActualMaximum(Calendar.DAY_OF_MONTH)

    fun dateKey(day: Int): String = String.format(Locale.ROOT, "%s-%02d", key, day)

    /** Rows of seven days starting on Monday; null fills the days outside this month. */
    fun weeks(): List<List<Int?>> {
        val leading = (firstDay().get(Calendar.DAY_OF_WEEK) + 5) % 7
        val cells = List<Int?>(leading) { null } + (1..dayCount)
        return cells.chunked(7).map { week -> week + List(7 - week.size) { null } }
    }

    fun plus(months: Int): CalendarMonth {
        val index = year * 12 + (month - 1) + months
        return CalendarMonth(index.floorDiv(12), index.mod(12) + 1)
    }

    private fun firstDay(): Calendar = GregorianCalendar(UTC).apply {
        clear()
        set(year, month - 1, 1)
    }

    companion object {
        private val UTC = TimeZone.getTimeZone("UTC")

        fun todayKey(now: Long = System.currentTimeMillis()): String {
            val calendar = GregorianCalendar(TimeZone.getTimeZone("Asia/Kuala_Lumpur")).apply { timeInMillis = now }
            return CalendarMonth(calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH) + 1)
                .dateKey(calendar.get(Calendar.DAY_OF_MONTH))
        }

        fun dayAfter(dateKey: String): String {
            val month = of(dateKey)
            val day = dateKey.substring(8, 10).toInt()
            return if (day < month.dayCount) month.dateKey(day + 1) else month.plus(1).dateKey(1)
        }

        fun of(dateKey: String): CalendarMonth =
            CalendarMonth(dateKey.substring(0, 4).toInt(), dateKey.substring(5, 7).toInt())
    }
}
