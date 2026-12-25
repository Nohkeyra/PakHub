package com.example.domain.booking

import com.example.domain.billing.FinanceEmail
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

/** In the order of the form, so the first one with a problem is the first one on screen. */
enum class BookingField { EVENT_TYPE, MEALS, PAX, DATE, TIME, LOCATION, COMPANY, NAME, PHONE, EMAIL, FINANCE_EMAIL }

enum class BookingIssue {
    EVENT_TYPE_REQUIRED,
    MEAL_REQUIRED,
    PAX_REQUIRED,
    PAX_TOO_MANY,
    BUFFET_MINIMUM,
    COMPANY_REQUIRED,
    NAME_REQUIRED,
    PHONE_INVALID,
    EMAIL_INVALID,
    FINANCE_EMAIL_INVALID,
    DATE_REQUIRED,
    DATE_TOO_FAR,
    RESTRICTED_DAY_MINIMUM,
    TIME_INVALID,
    TIME_PAST,
    TIME_NOTICE,
    LOCATION_REQUIRED,
}

/**
 * Booking rules shared with the server. Sources in Pu: `src/lib/bookingPolicy.ts`,
 * `src/lib/dateUtils.ts` and `src/lib/orderContactValidation.ts`. The server checks
 * every rule again, so a difference here can only produce a rejected order.
 */
object BookingPolicy {
    const val MIN_BUFFET_PAX = 20
    const val MIN_RESTRICTED_DAY_PAX = 60
    const val ADVANCE_BOOKING_PAX = 30
    const val ADVANCE_BOOKING_HOURS = 12
    const val MAX_PAX = 5000
    const val MAX_LOCATION_DETAILS = 150
    /** The last day that has its public holidays, so the server takes bookings no further. */
    const val LAST_DATE = "2027-12-31"
    const val PRIVATE_EVENT_NAME = "Majlis Persendirian"

    private const val HOUR_MS = 3_600_000L
    private const val MINUTE_MS = 60_000L
    private val MALAYSIA: TimeZone = TimeZone.getTimeZone("Asia/Kuala_Lumpur")
    private val DATE_REGEX = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$")
    private val TIME_REGEX = Regex("^(\\d{1,2}):([0-5]\\d)$")
    private val EMAIL_REGEX = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

    fun minimumPax(style: ServingStyle): Int = if (style == ServingStyle.BUFFET) MIN_BUFFET_PAX else 1

    fun holiday(date: String): MalaysiaHoliday? = MALAYSIA_HOLIDAYS[date]

    /** Weekends and Putrajaya public holidays need [MIN_RESTRICTED_DAY_PAX]. */
    fun isRestrictedDay(date: String): Boolean {
        val millis = eventMillis(date, "12:00") ?: return false
        val weekday = malaysiaCalendar(millis).get(Calendar.DAY_OF_WEEK)
        return weekday == Calendar.SATURDAY || weekday == Calendar.SUNDAY || holiday(date) != null
    }

    fun isTooFewFor(date: String, quantity: Int): Boolean = isRestrictedDay(date) && quantity < MIN_RESTRICTED_DAY_PAX

    fun noticeHours(quantity: Int): Int = if (quantity >= ADVANCE_BOOKING_PAX) ADVANCE_BOOKING_HOURS else 0

    /** First selectable Malaysian date for this quantity. */
    fun earliestDate(quantity: Int, now: Long): String {
        val earliest = now + noticeHours(quantity) * HOUR_MS + MINUTE_MS - 1
        val calendar = malaysiaCalendar(earliest / MINUTE_MS * MINUTE_MS)
        return String.format(
            Locale.ROOT,
            "%04d-%02d-%02d",
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH) + 1,
            calendar.get(Calendar.DAY_OF_MONTH),
        )
    }

    /** Null when the date or time does not exist, for example 2026-02-31. */
    fun eventMillis(date: String, time: String): Long? {
        val (year, month, day) = DATE_REGEX.find(date)?.destructured ?: return null
        val (hour, minute) = TIME_REGEX.find(time)?.destructured ?: return null
        return try {
            GregorianCalendar(MALAYSIA).apply {
                isLenient = false
                clear()
                set(year.toInt(), month.toInt() - 1, day.toInt(), hour.toInt(), minute.toInt(), 0)
            }.timeInMillis
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    fun validateEvent(draft: BookingDraft): Map<BookingField, BookingIssue> = buildMap {
        if (draft.eventType == null) put(BookingField.EVENT_TYPE, BookingIssue.EVENT_TYPE_REQUIRED)
        if (draft.meals.isEmpty()) put(BookingField.MEALS, BookingIssue.MEAL_REQUIRED)
        val everyPax = if (draft.usesPaxByMeal) draft.meals.map(draft::paxFor) else listOf(draft.pax)
        when {
            everyPax.any { it < 1 } -> put(BookingField.PAX, BookingIssue.PAX_REQUIRED)
            everyPax.any { it > MAX_PAX } -> put(BookingField.PAX, BookingIssue.PAX_TOO_MANY)
            draft.quantity < minimumPax(draft.servingStyle) -> put(BookingField.PAX, BookingIssue.BUFFET_MINIMUM)
        }
    }

    fun validateDetails(draft: BookingDraft, now: Long): Map<BookingField, BookingIssue> = buildMap {
        if (draft.eventType == BookingEventType.OFFICE && draft.company.isBlank()) {
            put(BookingField.COMPANY, BookingIssue.COMPANY_REQUIRED)
        }
        if (draft.name.isBlank()) put(BookingField.NAME, BookingIssue.NAME_REQUIRED)
        if (draft.phone.count(Char::isDigit) < 10) put(BookingField.PHONE, BookingIssue.PHONE_INVALID)
        if (!EMAIL_REGEX.matches(draft.email.trim())) put(BookingField.EMAIL, BookingIssue.EMAIL_INVALID)
        if (draft.eventType == BookingEventType.OFFICE && FinanceEmail.isInvalid(draft.financeEmail)) {
            put(BookingField.FINANCE_EMAIL, BookingIssue.FINANCE_EMAIL_INVALID)
        }
        if (draft.date.isBlank()) {
            put(BookingField.DATE, BookingIssue.DATE_REQUIRED)
        } else {
            if (draft.date > LAST_DATE) put(BookingField.DATE, BookingIssue.DATE_TOO_FAR)
            if (isTooFewFor(draft.date, draft.quantity)) {
                put(BookingField.DATE, BookingIssue.RESTRICTED_DAY_MINIMUM)
            }
            val event = eventMillis(draft.date, draft.time)
            when {
                event == null -> put(BookingField.TIME, BookingIssue.TIME_INVALID)
                event < now -> put(BookingField.TIME, BookingIssue.TIME_PAST)
                event - now < noticeHours(draft.quantity) * HOUR_MS -> {
                    put(BookingField.TIME, BookingIssue.TIME_NOTICE)
                }
            }
        }
        // Self-pickup happens at the restaurant, so only a delivery needs an address.
        if (draft.isDelivery && draft.location.isBlank()) put(BookingField.LOCATION, BookingIssue.LOCATION_REQUIRED)
    }

    /** What the menu says when the customer picks no dish and leaves the choice to the restaurant. */
    fun emptyMenuTitle(style: ServingStyle): String = if (style == ServingStyle.BUFFET) "Bufet" else "Set Box Makanan & Minuman"

    /** True for that stand-in text, in every spelling the forms have used; it names no dish. */
    fun isEmptyMenuTitle(menu: String): Boolean =
        menu.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ") in setOf("set box makanan & minuman", "set box makanan dan minuman", "bufet")

    /** The single `menu` text printed on quotations, always with the Malay names. */
    fun menuText(draft: BookingDraft): String {
        val labels = listOf(
            "breakfast" to "Sarapan",
            "lunch" to "Tengahari",
            "hi tea" to "Hi Tea",
            MenuDish.DRINKS to "Minuman",
        )
        val sections = labels.mapNotNull { (category, label) ->
            draft.dishes.filter { it.category == category }
                .takeIf { it.isNotEmpty() }
                ?.joinToString(", ", prefix = "$label: ") { it.orderedName(english = false) }
        }.toMutableList()
        draft.dishes.filter { dish -> labels.none { it.first == dish.category } }
            .takeIf { it.isNotEmpty() }
            ?.let { other -> sections += other.joinToString(", ", prefix = "Lauk Utama: ") { it.orderedName(english = false) } }
        if (draft.customMenu.isNotBlank() && !isEmptyMenuTitle(draft.customMenu)) sections += "Menu Lain: ${draft.customMenu.trim()}"
        return if (sections.isEmpty()) emptyMenuTitle(draft.servingStyle) else sections.joinToString(" | ")
    }

    /** Dishes offered for the chosen meals; drinks follow their suitability. */
    fun dishesFor(menu: List<MenuDish>, meals: List<BookingMeal>): List<MenuDish> = menu.filter { dish ->
        dish.available && if (dish.isDrink) {
            if (dish.suitability == "lunch") {
                BookingMeal.LUNCH in meals
            } else {
                BookingMeal.BREAKFAST in meals || BookingMeal.HI_TEA in meals
            }
        } else {
            meals.any { it.menuCategory == dish.category }
        }
    }

    private fun malaysiaCalendar(millis: Long): Calendar =
        GregorianCalendar(MALAYSIA).apply { timeInMillis = millis }
}
