package com.example.diagnostics

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.diagnostics.Delivery
import com.example.core.diagnostics.ReportOutbox
import com.example.core.diagnostics.SelfTest
import com.example.data.remote.CheckResultDto
import com.example.data.remote.DiagnosticReportDto
import com.example.di.DefaultAppContainer
import com.example.feature.diagnostics.addressHash
import com.example.feature.diagnostics.guestSelfTest
import com.example.feature.diagnostics.pushOutcome
import com.google.firebase.firestore.FirebaseFirestoreException
import com.squareup.moshi.Moshi
import java.io.IOException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class SelfTestTest {

    private val preferences = ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences("test_reports", Context.MODE_PRIVATE)
    private val report = DiagnosticReportDto(
        "11111111-2222-3333-4444-555555555555", "pakhub", "1.0", "android", "Google Pixel 7", "Android 16",
        "2026-12-30T12:00:00.000Z", emptyList(),
    )

    private fun outbox(uid: String? = "u", post: suspend (DiagnosticReportDto) -> Delivery) =
        ReportOutbox(preferences, Moshi.Builder().build(), { uid }, post)

    @Test
    fun `a check that breaks or hangs does not stop the others`() = runBlocking {
        val checks: Map<String, suspend () -> SelfTest.Outcome> = SelfTest.IDS.associateWith { id ->
            val check: suspend () -> SelfTest.Outcome = {
                when (id) {
                    "menu" -> throw IOException("for ahmad@example.com")
                    "location" -> awaitCancellation()
                    else -> SelfTest.pass
                }
            }
            check
        }
        val results = SelfTest.run(checks, timeoutMs = 50)
        assertEquals(SelfTest.IDS, results.map { it.id })
        // A code, never the message of the error.
        assertEquals("offline", results.single { it.id == "menu" }.error)
        assertEquals("timeout", results.single { it.id == "location" }.error)
        assertEquals(9, results.count { it.status == SelfTest.PASS })
    }

    @Test
    fun `a guest gets the checks without an account, and the rest is named, never failed`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Context>()
        // The real map, of which only what needs no network is run here.
        val checks = guestSelfTest(app, DefaultAppContainer(app))
        assertTrue(checks.keys.containsAll(SelfTest.GUEST_IDS))
        (SelfTest.ACCOUNT_IDS).forEach { assertEquals(SelfTest.notTested("needs-sign-in"), checks.getValue(it).invoke()) }
        val notifications = checks.getValue("notifications").invoke().status
        assertTrue(notifications, notifications == SelfTest.PASS || notifications == SelfTest.NOT_TESTED)

        val results = SelfTest.GUEST_IDS.map {
            if (it in SelfTest.ACCOUNT_IDS) CheckResultDto(it, SelfTest.NOT_TESTED, "needs-sign-in") else CheckResultDto(it, SelfTest.PASS)
        }
        assertEquals(SelfTest.Row(SelfTest.ACCOUNT_IDS, SelfTest.NOT_TESTED, "needs-sign-in"), SelfTest.rows(results).last())
        assertEquals(10, SelfTest.rows(results).size)
    }

    @Test
    fun `the list of someone signed in stays as the server knows it`() {
        val known = listOf(
            "network", "backend", "authentication", "session", "firebase", "firestore",
            "notifications", "location", "menu", "storage", "version",
        )
        assertEquals(known, SelfTest.IDS)
        assertEquals(known.map { listOf(it) }, SelfTest.rows(known.map { CheckResultDto(it, SelfTest.PASS) }).map { it.ids })
    }

    @Test
    fun `notifications that go to another app or phone do not pass`() {
        assertEquals(SelfTest.warning("other-device"), pushOutcome("other"))
        assertEquals(SelfTest.pass, pushOutcome("ok"))
        // The same hash the server makes of the saved address.
        assertEquals("2d711642b726b04401627ca9fbac32f5c8530fb1903cc4db02258717921a4881", addressHash("x"))
    }

    @Test
    fun `a database that cannot be reached reads as offline`() {
        val error = FirebaseFirestoreException("x", FirebaseFirestoreException.Code.UNAVAILABLE)
        assertEquals("offline", SelfTest.errorCode(error))
    }

    @Test
    fun `a report is tried again under the same id until the server has it`() = runBlocking {
        val tried = mutableListOf<String>()
        val outbox = outbox {
            tried += it.reportId
            if (tried.size < 3) Delivery.PENDING else Delivery.DELIVERED
        }
        outbox.add("u", report)
        assertEquals(Delivery.DELIVERED, outbox.flush(listOf(0L, 0L)))
        assertEquals(List(3) { report.reportId }, tried)
        assertTrue(outbox.waiting().isEmpty())
    }

    @Test
    fun `a report that could not go out stays for the next start of the app`() = runBlocking {
        outbox { Delivery.PENDING }.apply {
            add("u", report)
            add("u", report)
            assertEquals(Delivery.PENDING, flush())
        }
        assertEquals(1, outbox { Delivery.DELIVERED }.waiting().size)
        // Never under another account.
        assertNull(outbox("someone-else") { Delivery.DELIVERED }.flush())
        assertEquals(1, outbox { Delivery.DELIVERED }.waiting().size)
        assertEquals(Delivery.REJECTED, outbox { Delivery.REJECTED }.flush())
        assertTrue(outbox { Delivery.DELIVERED }.waiting().isEmpty())
    }
}
