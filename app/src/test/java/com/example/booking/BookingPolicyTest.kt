package com.example.booking

import com.example.data.remote.CreateOrderRequestDto
import com.example.domain.booking.BookingDraft
import com.example.domain.booking.BookingEventType
import com.example.domain.booking.BookingField
import com.example.domain.booking.BookingIssue
import com.example.domain.booking.BookingMeal
import com.example.domain.booking.BookingPolicy
import com.example.domain.booking.MenuDish
import com.example.domain.booking.ServingStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookingPolicyTest {

    // Wednesday 23 December 2026, noon in Malaysia.
    private val event = BookingPolicy.eventMillis("2026-12-23", "12:00")!!
    private val draft = BookingDraft(
        eventType = BookingEventType.PRIVATE,
        meals = listOf(BookingMeal.LUNCH),
        name = "Ali",
        phone = "012-345 6789",
        email = "ali@example.com",
        date = "2026-12-23",
        location = "Putrajaya",
    )

    /** The file holds the answers of Pu's own TypeScript for every day of 2026 and 2027. */
    @Test
    fun `restricted days and earliest dates match Pu`() {
        val lines = javaClass.getResourceAsStream("/booking_policy_from_pu.csv")!!.bufferedReader().readLines()
        assertEquals(754, lines.size)
        lines.map { it.split(",") }.forEach { row ->
            if (row[0] == "restricted") {
                assertEquals(row[1], row[2].toBoolean(), BookingPolicy.isRestrictedDay(row[1]))
            } else {
                assertEquals(row.toString(), row[3], BookingPolicy.earliestDate(row[2].toInt(), row[1].toLong()))
            }
        }
    }

    @Test
    fun `impossible dates and times are refused`() {
        assertNull(BookingPolicy.eventMillis("2026-02-31", "12:00"))
        assertNull(BookingPolicy.eventMillis("2026-12-23", "24:00"))
        assertNull(BookingPolicy.eventMillis("", "12:00"))
    }

    @Test
    fun `event time is Malaysian time on any phone`() {
        assertEquals(java.time.Instant.parse("2026-12-23T04:00:00Z").toEpochMilli(), event)
    }

    @Test
    fun `thirty pax needs twelve hours and twenty nine does not`() {
        val twelveHours = 12 * 3_600_000L
        val thirty = draft.copy(pax = 30)
        assertNull(BookingPolicy.validateDetails(thirty, event - twelveHours)[BookingField.TIME])
        assertEquals(
            BookingIssue.TIME_NOTICE,
            BookingPolicy.validateDetails(thirty, event - twelveHours + 1)[BookingField.TIME],
        )
        assertNull(BookingPolicy.validateDetails(draft.copy(pax = 29), event - 1)[BookingField.TIME])
        assertEquals(
            BookingIssue.TIME_PAST,
            BookingPolicy.validateDetails(draft.copy(pax = 29), event + 1)[BookingField.TIME],
        )
    }

    @Test
    fun `weekend needs sixty pax and buffet needs twenty`() {
        val saturday = draft.copy(date = "2026-12-26", pax = 59)
        assertEquals(
            BookingIssue.RESTRICTED_DAY_MINIMUM,
            BookingPolicy.validateDetails(saturday, event)[BookingField.DATE],
        )
        assertNull(BookingPolicy.validateDetails(saturday.copy(pax = 60), event)[BookingField.DATE])
        val buffet = draft.copy(servingStyle = ServingStyle.BUFFET, pax = 19)
        assertEquals(BookingIssue.BUFFET_MINIMUM, BookingPolicy.validateEvent(buffet)[BookingField.PAX])
        assertTrue(BookingPolicy.validateEvent(buffet.copy(pax = 20)).isEmpty())
    }

    @Test
    fun `pax per meal sends every meal and the largest quantity`() {
        val mixed = draft.copy(
            meals = listOf(BookingMeal.BREAKFAST, BookingMeal.LUNCH),
            paxByMeal = mapOf(BookingMeal.BREAKFAST to 40, BookingMeal.LUNCH to 75),
        )
        val request = CreateOrderRequestDto.from(mixed, "uid", "bm", "key")
        assertEquals(75, request.quantity)
        assertEquals(mapOf("breakfast" to 40, "lunch" to 75), request.paxByMeal)
        val same = mixed.copy(paxByMeal = mapOf(BookingMeal.BREAKFAST to 40, BookingMeal.LUNCH to 40))
        assertNull(CreateOrderRequestDto.from(same, "uid", "bm", "key").paxByMeal)
    }

    @Test
    fun `private event never carries company details`() {
        val request = CreateOrderRequestDto.from(
            draft.copy(company = "Old Sdn Bhd", department = "HR", billingAddress = "KL"), "uid", "bm", "key",
        )
        assertEquals("Majlis Persendirian", request.to)
        assertEquals("", request.department + request.billingAddress)
    }

    @Test
    fun `menu text keeps the section order used on quotations`() {
        val dishes = listOf(
            MenuDish("t", nameBm = "Teh O", category = "drinks"),
            MenuDish("a", nameBm = "Ayam Masak Merah", category = "lunch"),
            MenuDish("n", nameBm = "Nasi Lemak", category = "breakfast"),
        )
        assertEquals(
            "Sarapan: Nasi Lemak | Tengahari: Ayam Masak Merah | Minuman: Teh O | Menu Lain: Kuih",
            BookingPolicy.menuText(draft.copy(dishes = dishes, customMenu = "Kuih")),
        )
        assertEquals("Set Box Makanan & Minuman", BookingPolicy.menuText(draft))
    }
}
