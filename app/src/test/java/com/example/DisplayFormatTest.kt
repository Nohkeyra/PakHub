package com.example

import com.example.domain.model.formatMalaysiaDateTime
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
        assertEquals("06/01/2027 10:00", formatMalaysiaDateTime("2027-01-06T02:00:00.000Z"))
        assertEquals("06/01/2027 10:00", formatMalaysiaDateTime("2027-01-06T02:00:00Z"))
    }
}
