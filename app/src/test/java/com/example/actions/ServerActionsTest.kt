package com.example.actions

import android.content.Context
import android.content.Intent
import com.example.MainActivity
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.core.designsystem.failureTextRes
import com.example.data.local.WhatsappSendLog
import com.example.data.repository.AdminActionResult
import com.example.data.repository.FailureKind
import com.example.data.repository.IdempotencyKeys
import com.example.data.repository.asChange
import com.example.data.repository.failureOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** Changes on the server: what the admin is told when an answer is missing, and that nothing repeats blindly. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ServerActionsTest {

    @Test
    fun `the admin order list has no limit`() {
        // A limit without an order returns documents by id, so new orders could silently drop out (health check H1).
        val source = File("src/main/java/com/example/data/repository/OrderRepository.kt").readText()
        val adminQuery = source.substringAfter("if (isAdmin) {").substringBefore("} else {")
        assertFalse(adminQuery, adminQuery.contains(".limit("))
    }

    @Test
    fun `failures are sorted by what the admin can do`() {
        assertEquals(FailureKind.OFFLINE, failureOf(UnknownHostException("x")).kind)
        assertEquals(FailureKind.OFFLINE, failureOf(SocketTimeoutException("connect timed out")).kind)
        assertEquals(FailureKind.NO_ANSWER, failureOf(SocketTimeoutException("timeout")).kind)
        assertEquals(FailureKind.NO_ANSWER, failureOf(IOException("unexpected end of stream")).kind)
        assertEquals(FailureKind.SIGNED_OUT, AdminActionResult.Failure("x", 401).kind)
        assertEquals(FailureKind.CONFLICT, AdminActionResult.Failure("x", 409).kind)
        assertEquals(FailureKind.REJECTED, AdminActionResult.Failure("x", 400).kind)
        assertEquals(FailureKind.SERVER, AdminActionResult.Failure("x", 503).kind)
    }

    @Test
    fun `no answer to a change means it may already be done`() {
        val change = failureOf(SocketTimeoutException("timeout")).asChange()
        assertEquals(FailureKind.UNCERTAIN, change.kind)
        assertEquals(R.string.error_uncertain, failureTextRes(change))
        // Nothing left the phone, so the admin can simply try again.
        assertEquals(R.string.error_offline, failureTextRes(failureOf(UnknownHostException("x")).asChange()))
    }

    @Test
    fun `screens never show the server's own words`() {
        assertEquals(R.string.error_server, failureTextRes(AdminActionResult.Failure("HTTP 500", 500)))
        assertEquals(
            R.string.error_payment_needs_invoice,
            failureTextRes(AdminActionResult.Failure("Only invoiced orders can be marked paid or unpaid.", 409)),
        )
        assertEquals(R.string.error_step_not_allowed, failureTextRes(AdminActionResult.Failure("ORDER_NOT_ELIGIBLE", 409)))
        val context = ApplicationProvider.getApplicationContext<Context>()
        listOf(R.string.error_offline, R.string.error_uncertain, R.string.error_server).forEach {
            assertFalse(context.getString(it).contains("HTTP"))
        }
    }

    @Test
    fun `a change repeated after no answer keeps its key`() = runTest {
        val keys = IdempotencyKeys()
        val sent = mutableListOf<String>()
        keys.run("whatsapp|o1") { key -> sent += key; failureOf(SocketTimeoutException("timeout")) }
        keys.run("whatsapp|o1") { key -> sent += key; AdminActionResult.Success(Unit) }
        keys.run("whatsapp|o1") { key -> sent += key; AdminActionResult.Success(Unit) }
        assertEquals(sent[0], sent[1])
        assertNotEquals(sent[1], sent[2])
    }

    @Test
    fun `a refused change gets a new key next time`() = runTest {
        val keys = IdempotencyKeys()
        val sent = mutableListOf<String>()
        keys.run("status|o1") { key -> sent += key; AdminActionResult.Failure("x", 400) }
        keys.run("status|o1") { key -> sent += key; AdminActionResult.Success(Unit) }
        assertNotEquals(sent[0], sent[1])
    }

    @Test
    fun `a WhatsApp send is remembered so the next one asks first`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertNull(WhatsappSendLog.lastFor(context, "o1"))

        // Stopped before the answer: the client may have it.
        WhatsappSendLog.starting(context, "o1")
        assertEquals(WhatsappSendLog.State.UNCERTAIN, WhatsappSendLog.lastFor(context, "o1")?.state)

        WhatsappSendLog.finished(context, "o1", sent = true, previous = null)
        assertEquals(WhatsappSendLog.State.SENT, WhatsappSendLog.lastFor(context, "o1")?.state)

        // A send that clearly failed keeps the earlier mark.
        val previous = WhatsappSendLog.starting(context, "o1")
        WhatsappSendLog.finished(context, "o1", sent = false, previous = previous)
        assertEquals(WhatsappSendLog.State.SENT, WhatsappSendLog.lastFor(context, "o1")?.state)

        WhatsappSendLog.starting(context, "o2")
        WhatsappSendLog.finished(context, "o2", sent = false, previous = null)
        assertNull(WhatsappSendLog.lastFor(context, "o2"))
    }

    @Test
    fun `only an order id shaped like one opens an order`() {
        fun open(id: String) = MainActivity.orderIdFrom(Intent().putExtra(MainActivity.EXTRA_ORDER_ID, id))
        assertEquals("aB3_x-9", open("aB3_x-9"))
        assertNull(open("../users/abc"))
        assertNull(open(""))
    }
}
