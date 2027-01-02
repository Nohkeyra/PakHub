package com.example.actions

import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Looper
import com.example.data.remote.InvoiceEmailPreviewPayloadDto
import com.example.data.repository.AdminActionRepository
import com.example.data.repository.isPdf
import com.example.domain.model.AdminVerificationState
import com.example.domain.model.roleFromClaims
import com.example.domain.billing.InvoiceRecipients
import com.example.domain.model.OrderRecord
import com.example.feature.documents.PickedPdf
import com.example.feature.documents.addPdfs
import com.example.feature.documents.invoiceEmailProblem
import com.example.ui.InvoiceEmailPreviewUiState
import com.example.ui.WorkspaceViewModel
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf
import java.lang.reflect.Proxy
import com.example.MainActivity
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.core.designsystem.failureTextRes
import com.example.data.repository.AdminActionResult
import com.example.data.repository.CollectorSubmission
import com.example.data.repository.FailureKind
import com.example.data.repository.IdempotencyKeys
import com.example.data.repository.SupportingPdf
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
        // The first try broke after it was sent; only the second one found no connection.
        val again = UnknownHostException("x").apply { addSuppressed(IOException("unexpected end of stream")) }
        assertEquals(FailureKind.NO_ANSWER, failureOf(again).kind)
        assertEquals(FailureKind.SIGNED_OUT, AdminActionResult.Failure("x", 401).kind)
        assertEquals(FailureKind.CONFLICT, AdminActionResult.Failure("x", 409).kind)
        assertEquals(FailureKind.REJECTED, AdminActionResult.Failure("x", 400).kind)
        assertEquals(FailureKind.SERVER, AdminActionResult.Failure("x", 503).kind)
    }

    @Test
    fun `real connections that break or wait are told apart`() {
        val client = OkHttpClient.Builder().retryOnConnectionFailure(false).readTimeout(300, TimeUnit.MILLISECONDS).build()
        fun post(port: Int) = client.newCall(Request.Builder().url("http://127.0.0.1:$port/").post("{}".toRequestBody()).build())
        fun kindOf(port: Int) = failureOf(runCatching { post(port).execute() }.exceptionOrNull() as Exception).kind
        fun server(answer: (Socket) -> Unit) = ServerSocket(0).also { server ->
            thread(isDaemon = true) { runCatching { while (true) server.accept().let { answer(it) } } }
        }
        // Read by the server, but the answer comes after the phone gave up.
        server { it.getInputStream().read(); Thread.sleep(800); it.close() }.use { assertEquals(FailureKind.NO_ANSWER, kindOf(it.localPort)) }
        // Read by the server, then the line breaks.
        server { it.getInputStream().read(); it.close() }.use { assertEquals(FailureKind.NO_ANSWER, kindOf(it.localPort)) }
        // Nobody there, so nothing was sent.
        val closed = ServerSocket(0).let { server -> server.localPort.also { server.close() } }
        assertEquals(FailureKind.OFFLINE, kindOf(closed))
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
        // A refusal that the server names is said in the app's own language, also when the kind alone says something else.
        assertEquals(R.string.customer_cancel_too_late, failureTextRes(AdminActionResult.Failure("Too late", 409, code = "CANCEL_TOO_LATE")))
        assertEquals(R.string.error_reminded_already, failureTextRes(AdminActionResult.Failure("Sudah", 429, code = "REMINDED_ALREADY")))
        assertEquals(R.string.error_price_changed, failureTextRes(AdminActionResult.Failure("Changed", 409, code = "PRICE_CHANGED")))
        assertEquals(R.string.error_invoice_unpaid, failureTextRes(AdminActionResult.Failure("Not paid", 409, code = "INVOICE_UNPAID")))
        val context = ApplicationProvider.getApplicationContext<Context>()
        listOf(R.string.error_offline, R.string.error_uncertain, R.string.error_server).forEach {
            assertFalse(context.getString(it).contains("HTTP"))
        }
    }

    @Test
    fun `a change repeated after no answer keeps its key`() = runTest {
        val keys = IdempotencyKeys()
        val sent = mutableListOf<String>()
        keys.run("payment|o1|true") { key -> sent += key; failureOf(SocketTimeoutException("timeout")) }
        keys.run("payment|o1|true") { key -> sent += key; AdminActionResult.Success(Unit) }
        keys.run("payment|o1|true") { key -> sent += key; AdminActionResult.Success(Unit) }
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
    fun `only an order id shaped like one opens an order`() {
        fun open(id: String) = MainActivity.orderIdFrom(Intent().putExtra(MainActivity.EXTRA_ORDER_ID, id))
        assertEquals("aB3_x-9", open("aB3_x-9"))
        assertNull(open("../users/abc"))
        assertNull(open(""))
    }

    @Test
    fun `only verified https app link hosts open valid order ids`() {
        fun fromUrl(url: String) = MainActivity.orderIdFrom(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        assertEquals("ord_42-A", fromUrl("https://restoran-wawasan.web.app/orders/ord_42-A"))
        assertEquals("ord_99", fromUrl("https://restoran-wawasan.firebaseapp.com/order/ord_99"))
        assertEquals("ord_7", fromUrl("https://restoran-wawasan-bio.onrender.com/orders/ord_7"))
        assertEquals("ord_8", fromUrl("https://wawasanhub.vercel.app/orders/ord_8"))
        assertEquals("ord_9", fromUrl("https://pu-tau.vercel.app/orders/ord_9"))
        assertEquals("abc_123", fromUrl("https://restoran-wawasan.web.app/?orderId=abc_123"))
        assertNull(fromUrl("http://restoran-wawasan.web.app/orders/ord_42"))
        assertNull(fromUrl("https://evil.example/orders/ord_42"))
        assertNull(fromUrl("https://restoran-wawasan.web.app/orders/bad%20id"))
        assertNull(fromUrl("https://restoran-wawasan.web.app/menu"))
    }

    @Test
    fun `a server that cannot answer does not shut a customer out`() {
        assertEquals(AdminVerificationState.NotAdmin, roleFromClaims(emptyMap()))
        assertEquals(AdminVerificationState.NotAdmin, roleFromClaims(mapOf("admin" to "true")))
        assertEquals(AdminVerificationState.AdminVerified(claimsRefreshed = false), roleFromClaims(mapOf("admin" to true)))
        assertEquals(AdminVerificationState.BackendUnreachable, roleFromClaims(null))
    }

    @Test
    fun `a confirmed admin stays one until the server says otherwise`() {
        val admin = AdminVerificationState.AdminVerified(claimsRefreshed = false)
        assertEquals(admin, admin.followedBy(AdminVerificationState.Verifying))
        assertEquals(admin, admin.followedBy(AdminVerificationState.BackendUnreachable))
        assertEquals(AdminVerificationState.NotAdmin, admin.followedBy(AdminVerificationState.NotAdmin))
        val other = AdminVerificationState.NotAdmin
        assertEquals(AdminVerificationState.BackendUnreachable, other.followedBy(AdminVerificationState.BackendUnreachable))
        assertEquals(AdminVerificationState.Verifying, AdminVerificationState.Idle.followedBy(AdminVerificationState.Verifying))
    }

    @Test
    fun `an e-mail preview closed while it is made stays closed`() {
        val answer = CompletableDeferred<AdminActionResult<InvoiceEmailPreviewPayloadDto>>()
        val actions = object : AdminActionRepository by unused() {
            override suspend fun createInvoiceEmailPreview(
                orderId: String, recipients: InvoiceRecipients, lang: String, submissionMode: String, collector: CollectorSubmission,
            ) =
                answer.await()
        }
        val model = WorkspaceViewModel(unused(), unused(), unused(), actions, unused())
        model.createInvoiceEmailPreview(OrderRecord(id = "a"), InvoiceRecipients("ahmad@example.com"), "bm", "standard")
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(model.emailPreviewState.value is InvoiceEmailPreviewUiState.LoadingPreview)
        model.dismissEmailPreview()
        answer.complete(AdminActionResult.Success(InvoiceEmailPreviewPayloadDto("p", "ahmad@example.com", "s", "t", "f.pdf")))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(InvoiceEmailPreviewUiState.Idle, model.emailPreviewState.value)
    }

    @Test
    fun `only a real PDF is kept, and only a real e-mail problem is shown`() {
        assertTrue("%PDF-1.7 ...".toByteArray().isPdf())
        listOf("", "%PDF-", "<html>error</html>").forEach { assertFalse(it, it.toByteArray().isPdf()) }
        listOf("", "queued", "delivered", "skipped_no_email", "baru").forEach { assertNull(it, invoiceEmailProblem(it)) }
        listOf("failed", "uncertain", "revised").forEach { assertNotNull(it, invoiceEmailProblem(it)) }
    }

    @Test
    fun `papers for the collector stay within the limits of the server`() {
        fun pdf(name: String, size: Int = 10) = SupportingPdf(name, ByteArray(size))
        fun picked(name: String, size: Int = 10) = PickedPdf(name, pdf(name, size))
        val (two, none) = addPdfs(listOf(pdf("a.pdf")), listOf(picked("b.pdf")))
        assertEquals(listOf("a.pdf", "b.pdf"), two.map { it.name })
        assertEquals(emptyList<String>(), none)
        val (readable, unreadable) = addPdfs(emptyList(), listOf(PickedPdf("gambar.jpg", null), picked("c.pdf")))
        assertEquals(listOf("c.pdf"), readable.map { it.name })
        assertEquals(listOf("gambar.jpg"), unreadable)
        val (ten, tooMany) = addPdfs(emptyList(), List(12) { picked("$it.pdf") })
        assertEquals(10, ten.size)
        assertEquals(listOf("10.pdf", "11.pdf"), tooMany)
        assertEquals(1, addPdfs(emptyList(), List(2) { picked("$it.pdf", 11 * 1024 * 1024) }).first.size)
    }

    /** Fails the test when it is asked for anything. */
    private inline fun <reified T : Any> unused(): T = Proxy.newProxyInstance(
        T::class.java.classLoader, arrayOf(T::class.java),
    ) { _, method, _ -> error("Not expected: ${method.name}") } as T
}
