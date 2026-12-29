package com.example

import com.example.core.time.formatMoment
import com.example.core.time.formatTime
import com.example.domain.model.formatMalaysiaDate
import com.example.domain.model.formatMyr
import org.junit.Assert.assertEquals
import org.junit.Test

class DisplayFormatTest {

    @Test
    fun `money looks the same everywhere`() {
        assertEquals("RM 1,601.00", formatMyr(1601.0))
        assertEquals("RM 900.50", formatMyr(900.5))
        assertEquals("RM 0.29", formatMyr(0.29))
    }

    @Test
    fun `server times show Malaysian time with and without milliseconds`() {
        assertEquals("06 Jan 27 · 10:00 AM", formatMoment("2027-01-06T02:00:00.000Z", english = false))
        assertEquals("06 Jan 27 · 10:00 AM", formatMoment("2027-01-06T02:00:00Z", english = true))
        // Past midnight in Malaysia while it is still the day before in UTC.
        assertEquals("01 Jan 27 · 12:30 AM", formatMoment("2026-12-31T16:30:00.000Z", english = false))
        assertEquals("—", formatMoment("", english = false))
        assertEquals("semalam", formatMoment("semalam", english = false))
    }

    @Test
    fun `a day has one form, however it was stored, in the language of the screen`() {
        assertEquals("25 Dis 26", formatMalaysiaDate("2026-12-25", null, english = false))
        assertEquals("25 Dec 26", formatMalaysiaDate("25/12/2026", null, english = true))
        assertEquals("01 Jan 27", formatMalaysiaDate("", 1_798_734_600_000L, english = false))
        assertEquals("—", formatMalaysiaDate("", null, english = false))
    }

    @Test
    fun `a time has one form, and words stay as they were written`() {
        assertEquals("12:30 PM", formatTime("12:30"))
        assertEquals("12:05 AM", formatTime("00:05"))
        assertEquals("8:30 AM", formatTime("08:30"))
        assertEquals("01:00 PM", formatTime("01:00 PM"))
        assertEquals("petang", formatTime("petang"))
        assertEquals("", formatTime(""))
    }
}
