package com.example.orderflow

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.auth.EmailCodeSending
import com.example.core.auth.ServerEmailCodes
import com.example.core.time.isoNow
import com.example.data.remote.CalendarNoteInputAdapter
import com.example.data.remote.CreateOrderRequestDto
import com.example.data.remote.EmailCodeCheckDto
import com.example.data.remote.FirebaseIdTokenInterceptor
import com.example.data.remote.InMemoryAuthTokenProvider
import com.example.data.remote.NewOrderMessageDto
import com.example.data.remote.OperationsApi
import com.example.data.remote.ReadRetryInterceptor
import com.example.data.remote.WawasanApiService
import com.example.data.repository.AdminActionResult
import com.example.data.repository.PdfDownloadResult
import com.example.data.repository.RemoteAdminActionRepository
import com.example.data.repository.RemoteBookingRepository
import com.example.data.repository.RemotePdfDocumentRepository
import com.example.data.repository.SubmitOrderResult
import com.example.domain.billing.InvoiceRecipients
import com.example.domain.billing.OrderPricing
import com.example.domain.booking.BookingDraft
import com.example.domain.booking.BookingEventType
import com.example.domain.booking.BookingMeal
import com.example.domain.booking.BookingPolicy
import com.example.domain.booking.DeliveryMethod
import com.example.domain.model.OfficialPdfType
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.feature.billing.PricingInput
import com.example.ui.billingRequest
import com.squareup.moshi.Moshi
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.net.URI
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.util.Base64
import java.util.concurrent.TimeUnit

/**
 * The life of an order, from the app's own code to the real Pu server on the Firebase emulators,
 * like Pu's `e2e-real/money-path.spec.ts`. Every order, number and e-mail here stays on this
 * machine. `tools/order_flow.sh` starts the copy and runs this; everywhere else it is skipped.
 *
 * Not covered: the screens themselves, Google sign-in, the live order list, push notifications,
 * widgets, the rider's GPS, the real mail server and Google Calendar.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class OrderFlowTest {
    private val server: String? = System.getenv("ORDER_FLOW_SERVER")
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val moshi = Moshi.Builder().add(CalendarNoteInputAdapter).build()
    private val plain = OkHttpClient.Builder().readTimeout(60, TimeUnit.SECONDS).build()
    private val run = System.currentTimeMillis().toString(36)

    @Before
    fun onlyOnACopy() {
        assumeTrue("needs the copy of the server that tools/order_flow.sh starts", !server.isNullOrBlank())
        check(URI(server!!).host == "127.0.0.1") { "The order test never runs against anything but this machine." }
    }

    /** One person's phone: the app's own calls, signed in with [token]. */
    private inner class Phone(val token: String) {
        val tokens = InMemoryAuthTokenProvider().apply { updateToken(token) }
        private val retrofit = Retrofit.Builder()
            .baseUrl("$server/")
            .client(
                plain.newBuilder()
                    .retryOnConnectionFailure(false)
                    .addInterceptor(ReadRetryInterceptor())
                    .addInterceptor(FirebaseIdTokenInterceptor(tokens))
                    .build(),
            )
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
        val api: WawasanApiService = retrofit.create(WawasanApiService::class.java)
        val operations: OperationsApi = retrofit.create(OperationsApi::class.java)
        val booking = RemoteBookingRepository(context, api, tokens, moshi) { token.ifBlank { null } }
        val pdfs = RemotePdfDocumentRepository(context, api, tokens)
        val actions = RemoteAdminActionRepository(context, api, tokens, moshi)
        val bearer = "Bearer $token"
        val uid: String get() = JSONObject(String(Base64.getUrlDecoder().decode(token.split('.')[1]))).getString("user_id")
    }

    @Test
    fun `a customer books and the restaurant approves, bills, mails, delivers and is paid`() = runBlocking<Unit> {
        // 1. A new customer signs in with a code by e-mail, as the app does.
        val email = "pelanggan.$run@wawasan-e2e.test"
        val guest = Phone("")
        val sent = ServerEmailCodes(guest.api, guest.tokens, moshi).send(email, "bm")
        assertTrue("code not sent: $sent", sent is EmailCodeSending.Sent)
        val code = waitFor("the sign-in code") {
            mailsTo(email).firstNotNullOfOrNull { Regex("(?m)^Subject: (\\d{6}) ").find(it)?.groupValues?.get(1) }
        }
        val accepted = guest.api.checkEmailCode(EmailCodeCheckDto((sent as EmailCodeSending.Sent).request.requestId, email, code))
        val customToken = accepted.body()?.customToken.orEmpty()
        assertTrue("code refused: HTTP ${accepted.code()}", customToken.isNotBlank())
        val customer = Phone(
            identity("accounts:signInWithCustomToken", JSONObject().put("token", customToken).put("returnSecureToken", true))
                .getString("idToken"),
        )
        val stranger = Phone(passwordUser("orang.lain.$run@wawasan-e2e.test"))
        val admin = Phone(passwordUser(ADMIN_EMAIL))
        assertEquals("the admin is not recognised", true, admin.api.verifyAdmin(admin.bearer).body()?.admin)

        // 2. The finance office is named and asked.
        val company = "Syarikat Ujian Sdn Bhd"
        val finance = "kewangan.$run@wawasan-e2e.test"
        success("finance office", customer.booking.saveFinanceEmail(finance, company, "bm"))
        waitFor("the request to the finance office") { mailsTo(finance).firstOrNull() }

        // 3. The customer books, from the same draft the booking screens build.
        val menu = customer.booking.loadMenu().dishes
        val dish = menu.first { it.category == BookingMeal.LUNCH.menuCategory && it.available }
        val draft = BookingDraft(
            eventType = BookingEventType.OFFICE,
            meals = listOf(BookingMeal.LUNCH),
            pax = 60,
            dishes = listOf(dish),
            company = company,
            name = "Pelanggan Ujian",
            phone = "0123456789",
            email = email,
            date = upcomingWeekday(),
            time = "12:00",
            location = "Dewan Ujian, Presint 2, Putrajaya",
            delivery = DeliveryMethod.DELIVERY,
        )
        assertEquals("the booking screens would refuse this", emptyMap<Any, Any>(), BookingPolicy.validateEvent(draft))
        assertEquals("the booking screens would refuse this", emptyMap<Any, Any>(), BookingPolicy.validateDetails(draft, System.currentTimeMillis()))
        val request = CreateOrderRequestDto.from(draft, customer.uid, "bm", "flow-$run-1")
        val booked = customer.booking.submitOrder(request)
        assertTrue("order not saved: $booked", booked is SubmitOrderResult.Success)
        val orderId = (booked as SubmitOrderResult.Success).orderId
        assertTrue("no quotation number: ${booked.reference}", booked.reference.startsWith("QT "))
        assertEquals("a retry made a second order", booked, customer.booking.submitOrder(request))

        val stored = order(orderId)
        assertEquals("pending", stored.text("status"))
        assertEquals(customer.uid, stored.text("userId"))
        assertEquals("60", stored.text("quantity"))
        assertEquals(draft.date, stored.text("eventDate"))
        assertEquals(company, stored.text("to"))
        assertTrue("the dish was lost: $stored", stored.toString().contains(dish.nameBm))

        // The app reads its order list straight from Firestore, so the rules must let the owner see it.
        assertEquals("the customer cannot see their own order", listOf(orderId), ownOrderIds(customer))
        assertEquals("another customer can read the order", 403, firestoreCode(stranger.bearer, "orders/$orderId"))

        // A past date is refused with the server's own words, and nothing is saved.
        val past = customer.booking.submitOrder(
            CreateOrderRequestDto.from(draft.copy(date = "2020-01-06"), customer.uid, "bm", "flow-$run-past"),
        )
        assertTrue("a past date was accepted: $past", past is SubmitOrderResult.Rejected && past.httpCode == 400 && past.message.isNotBlank())

        // 4. The quotation: mailed to the customer, and downloadable.
        assertEquals(email, customer.booking.sendQuotation(orderId, email, draft.name, "bm"))
        waitFor("the quotation e-mail") { mailsTo(email).firstOrNull { it.contains(".pdf") } }
        pdf("quotation", customer.pdfs.downloadOfficialPdf(orderId, OfficialPdfType.QUOTATION, "bm", booked.reference))

        // 5. Only the restaurant may approve.
        val notAdmin = customer.actions.updateOrderStatus(orderId, "approved")
        assertTrue("a customer changed the status: $notAdmin", notAdmin is AdminActionResult.Failure && notAdmin.httpCode in listOf(401, 403))
        success("approve", admin.actions.updateOrderStatus(orderId, "approved"))
        assertEquals("approved", order(orderId).text("status"))

        // 6. The admin prices it with the app's own sum, and the server must agree to the sen.
        val approved = order(orderId)
        val record = OrderRecord(
            id = orderId,
            to = approved.text("to"),
            name = approved.text("name"),
            email = approved.text("email"),
            quantity = approved.text("quantity").toInt(),
            meals = listOf("lunch"),
            preparationType = approved.text("preparationType"),
            isDelivery = true,
            status = OrderStatus.APPROVED,
        )
        val quote = OrderPricing.quote(record, mapOf("lunch" to 1_250L), deliveryCents = 3_000L, serviceRateHundredths = null)!!
        assertEquals(78_000L, quote.totalCents)
        val billed = admin.operations.updateOrder(
            billingRequest(record, PricingInput(quote, consolidated = false, rememberForClient = false, seenTotal = 0.0), isoNow()),
            admin.bearer,
            "flow-$run-bill",
        )
        assertTrue("billing refused: HTTP ${billed.code()} ${billed.errorBody()?.string()}", billed.isSuccessful)
        val invoiceNo = billed.body()?.invoiceNo.orEmpty()
        assertTrue("no RW number: $invoiceNo", invoiceNo.startsWith("RW"))
        assertEquals("billed", order(orderId).text("status"))
        assertEquals("780", order(orderId).text("totalAmount"))

        // 7. The invoice: the customer downloads it, a stranger cannot.
        pdf("invoice", customer.pdfs.downloadOfficialPdf(orderId, OfficialPdfType.INVOICE, "bm", invoiceNo))
        val theirs = stranger.pdfs.downloadOfficialPdf(orderId, OfficialPdfType.INVOICE, "bm", invoiceNo)
        assertTrue("a stranger downloaded the invoice", theirs is PdfDownloadResult.Failure)

        // 8. The invoice e-mail goes out by itself, and again when the admin sends it from the app.
        fun invoices() = mailsTo(email).filter { Regex("(?m)^Subject: .*$invoiceNo").containsMatchIn(it) && it.contains(".pdf") }
        waitFor("the invoice e-mail") { invoices().takeIf { it.isNotEmpty() } }
        val preview = success(
            "e-mail preview",
            admin.actions.createInvoiceEmailPreview(orderId, InvoiceRecipients(email), "bm", "standard"),
        )
        pdf("e-mail preview", admin.actions.downloadEmailPreviewPdf(orderId, preview.id, preview.filename, "bm"))
        success("send invoice", admin.actions.queueInvoiceEmail(preview.id))
        waitFor("the invoice sent by the admin", seconds = 150) { invoices().takeIf { it.size >= 2 } }
        val whatsapp = success("WhatsApp", admin.actions.sendInvoiceWhatsapp(orderId, "0123456789", "bm"))
        assertTrue(whatsapp, whatsapp.startsWith("https://wa.me/"))

        // 9. On the way, delivered, and a message to the customer that their inbox shows.
        success("on the way", admin.actions.updateDeliveryStage(orderId, "on_the_way"))
        success("delivered", admin.actions.updateDeliveryStage(orderId, "delivered"))
        assertEquals("delivered", order(orderId).text("deliveryStage"))
        val note = "Mesej ujian $run"
        val told = admin.operations.sendOrderMessage(orderId, NewOrderMessageDto(note, "flow-$run-msg"), admin.bearer)
        assertTrue("message not sent: HTTP ${told.code()}", told.isSuccessful)
        val inbox = customer.operations.inbox("bm", customer.bearer).body()
        assertTrue("the inbox does not show the message: $inbox", inbox?.messages.orEmpty().any { it.toString().contains(note) })

        // 10. The bank's payment advice marks it paid, and the admin can take that back and set it again.
        advice(invoiceNo, "780.00")
        assertEquals("paid", order(orderId).text("paymentStatus"))
        val adviceInbox = success("payment advice list", admin.actions.getPaymentAdviceInbox())
        val item = adviceInbox.first { orderId in it.matchedOrderIds }
        success("mark reviewed", admin.actions.markPaymentAdviceReviewed(item.id))
        assertEquals("unpaid", success("unpaid", admin.actions.updatePaymentStatus(orderId, paid = false)))
        assertEquals("paid", success("paid", admin.actions.updatePaymentStatus(orderId, paid = true)))
        assertEquals("paid", order(orderId).text("paymentStatus"))

        // 11. A second booking that the customer asks to cancel and the admin cancels.
        val second = customer.booking.submitOrder(CreateOrderRequestDto.from(draft, customer.uid, "bm", "flow-$run-2"))
        val secondId = (second as SubmitOrderResult.Success).orderId
        success("ask to cancel", customer.booking.requestCancellation(secondId))
        assertEquals("cancel_requested", order(secondId).text("status"))
        success("cancel", admin.actions.updateOrderStatus(secondId, "cancelled"))
        assertEquals("cancelled", order(secondId).text("status"))
    }

    private fun <T> success(step: String, result: AdminActionResult<T>): T {
        if (result !is AdminActionResult.Success) fail("$step: $result")
        return (result as AdminActionResult.Success).value
    }

    private fun pdf(step: String, result: PdfDownloadResult) {
        assertTrue("$step PDF: $result", result is PdfDownloadResult.Success)
    }

    private fun <T : Any> waitFor(what: String, seconds: Int = 60, look: () -> T?): T {
        val end = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds.toLong())
        while (System.nanoTime() < end) {
            look()?.let { return it }
            Thread.sleep(500)
        }
        throw AssertionError("Still no $what after $seconds seconds")
    }

    /** The weekday at least nine days ahead in Malaysia, clear of the notice rule. 60 pax also passes a holiday. */
    private fun upcomingWeekday(): String {
        var day = LocalDate.now(ZoneId.of("Asia/Kuala_Lumpur")).plusDays(9)
        while (day.dayOfWeek == DayOfWeek.SATURDAY || day.dayOfWeek == DayOfWeek.SUNDAY) day = day.plusDays(1)
        return day.toString()
    }

    private fun send(request: Request): Pair<Int, String> =
        plain.newCall(request).execute().use { it.code to it.body?.string().orEmpty() }

    private fun post(url: String, body: JSONObject, vararg headers: Pair<String, String>): Pair<Int, String> {
        val builder = Request.Builder().url(url).post(body.toString().toRequestBody("application/json".toMediaType()))
        headers.forEach { (name, value) -> builder.header(name, value) }
        return send(builder.build())
    }

    private fun identity(path: String, body: JSONObject, vararg headers: Pair<String, String>): JSONObject {
        val (code, text) = post("$AUTH/identitytoolkit.googleapis.com/v1/$path?key=demo-key", body, *headers)
        check(code == 200) { "Auth emulator $path: HTTP $code $text" }
        return JSONObject(text)
    }

    /** An account with a verified address on the Auth emulator, signed in. */
    private fun passwordUser(email: String): String {
        val login = JSONObject().put("email", email).put("password", "e2e-Passw0rd!").put("returnSecureToken", true)
        val (created, text) = post("$AUTH/identitytoolkit.googleapis.com/v1/accounts:signUp?key=demo-key", login)
        val uid = if (created == 200) JSONObject(text).getString("localId") else identity("accounts:signInWithPassword", login).getString("localId")
        identity(
            "projects/demo-wawasan/accounts:update",
            JSONObject().put("localId", uid).put("emailVerified", true),
            "Authorization" to "Bearer owner",
        )
        return identity("accounts:signInWithPassword", login).getString("idToken")
    }

    private fun mailsTo(email: String): List<String> {
        val all = JSONArray(send(Request.Builder().url(MAIL_SINK).build()).second)
        return (0 until all.length()).map { all.getJSONObject(it) }
            .filter { mail -> val to = mail.getJSONArray("to"); (0 until to.length()).any { to.getString(it) == email } }
            .map { it.getString("raw") }
    }

    /** The stored order, read past the rules as only the emulator allows. */
    private fun order(id: String): JSONObject {
        val (code, text) = send(Request.Builder().url("$FIRESTORE/orders/$id").header("Authorization", "Bearer owner").build())
        check(code == 200) { "read order $id: HTTP $code" }
        return JSONObject(text).getJSONObject("fields")
    }

    private fun JSONObject.text(field: String): String {
        val value = optJSONObject(field) ?: return ""
        return value.keys().asSequence().firstOrNull()?.let { value.get(it).toString() }.orEmpty()
    }

    private fun firestoreCode(bearer: String, path: String): Int =
        send(Request.Builder().url("$FIRESTORE/$path").header("Authorization", bearer).build()).first

    /** The same question the app's order list asks: the orders whose owner is this person. */
    private fun ownOrderIds(phone: Phone): List<String> {
        val query = JSONObject(
            """{"structuredQuery":{"from":[{"collectionId":"orders"}],"where":{"fieldFilter":{"field":{"fieldPath":"userId"},"op":"EQUAL","value":{"stringValue":"${phone.uid}"}}}}}""",
        )
        val (code, text) = post("$FIRESTORE:runQuery", query, "Authorization" to phone.bearer)
        check(code == 200) { "the rules refused the order list: HTTP $code $text" }
        val rows = JSONArray(text)
        return (0 until rows.length()).mapNotNull { rows.getJSONObject(it).optJSONObject("document")?.getString("name")?.substringAfterLast('/') }
    }

    private fun advice(invoiceNo: String, amount: String) {
        val data = JSONObject()
            .put("messageId", "flow-$run-advice")
            .put("subject", "Payment Advice $invoiceNo")
            .put("from", "Akaun Bayaran <payments@bank-e2e.test>")
            .put("text", "Please find payment advice for invoice $invoiceNo. Amount paid: RM $amount. Thank you.")
            .put("receivedAt", isoNow())
        val (code, text) = post("$server/api/payments/inbound-advice", data, "x-payment-webhook-secret" to ADVICE_SECRET)
        check(code == 200 && JSONObject(text).getString("status") == "matched") { "payment advice: HTTP $code $text" }
    }

    private companion object {
        // The same throwaway values as tools/order_flow.sh; they exist only inside the test.
        const val ADMIN_EMAIL = "admin@wawasan-e2e.test"
        const val ADVICE_SECRET = "e2e-only-payment-webhook-secret-0123456789"
        const val AUTH = "http://127.0.0.1:9099"
        const val FIRESTORE = "http://127.0.0.1:8080/v1/projects/demo-wawasan/databases/(default)/documents"
        const val MAIL_SINK = "http://127.0.0.1:3126"
    }
}
