package com.example.background

import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Calendar
import java.util.TimeZone

class BackgroundWorkLogicTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `upcomingTomorrow picks only active unreminded orders for tomorrow`() {
        val tomorrow = "2026-12-27"
        val orders = listOf(
            OrderRecord(id = "a1", eventDateRaw = tomorrow, status = OrderStatus.APPROVED),
            OrderRecord(id = "a2", eventDateRaw = tomorrow, status = OrderStatus.BILLED),
            OrderRecord(id = "a3", eventDateRaw = tomorrow, status = OrderStatus.PENDING),
            OrderRecord(id = "done", eventDateRaw = tomorrow, status = OrderStatus.COMPLETED),
            OrderRecord(id = "cancel", eventDateRaw = tomorrow, status = OrderStatus.CANCELLED),
            OrderRecord(id = "reject", eventDateRaw = tomorrow, status = OrderStatus.REJECTED),
            OrderRecord(id = "today", eventDateRaw = "2026-12-26", status = OrderStatus.APPROVED),
            OrderRecord(id = "already", eventDateRaw = tomorrow, status = OrderStatus.APPROVED),
        )

        val due = EventReminderWorker.upcomingTomorrow(
            orders = orders,
            tomorrowDateKey = tomorrow,
            alreadyReminded = setOf("already:$tomorrow"),
        )

        assertEquals(listOf("a1", "a2", "a3"), due.map { it.id })
    }

    @Test
    fun `tomorrowMalaysiaDateKey rolls over using Asia Kuala Lumpur timezone`() {
        val zone = TimeZone.getTimeZone("Asia/Kuala_Lumpur")
        val cal = Calendar.getInstance(zone).apply {
            set(2026, Calendar.DECEMBER, 31, 23, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }

        assertEquals("2027-01-01", EventReminderWorker.tomorrowMalaysiaDateKey(cal.timeInMillis))
    }

    @Test
    fun `pruneStaleFiles deletes only old files outside excluded directories`() {
        val root = tempFolder.newFolder("cache")
        val now = 1_800_000_000_000L
        val sevenDays = 7L * 24L * 60L * 60L * 1000L
        val cutoff = now - sevenDays

        val stalePdf = File(root, "old_invoice.pdf").apply {
            writeText("old")
            setLastModified(cutoff - 60_000L)
        }
        val freshPdf = File(root, "fresh_invoice.pdf").apply {
            writeText("fresh")
            setLastModified(cutoff + 60_000L)
        }
        val imageCache = File(root, CacheHygieneWorker.IMAGE_CACHE_DIR).apply { mkdirs() }
        val protectedThumb = File(imageCache, "dish.webp").apply {
            writeText("img")
            setLastModified(cutoff - 86_400_000L)
        }
        val staleNestedDir = File(root, "nested").apply { mkdirs() }
        val staleNestedFile = File(staleNestedDir, "leftover.tmp").apply {
            writeText("tmp")
            setLastModified(cutoff - 10_000L)
        }

        val removed = CacheHygieneWorker.pruneStaleFiles(
            root = root,
            excludedPaths = setOf(imageCache.canonicalPath),
            cutoffMillis = cutoff,
        )

        assertEquals(2, removed)
        assertFalse(stalePdf.exists())
        assertFalse(staleNestedFile.exists())
        assertFalse(staleNestedDir.exists())
        assertTrue(freshPdf.exists())
        assertTrue(protectedThumb.exists())
    }
}
