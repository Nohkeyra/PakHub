package com.example.data.remote

import com.example.domain.booking.MenuDish
import com.example.domain.booking.UploadedPicture
import com.squareup.moshi.FromJson
import com.squareup.moshi.JsonClass
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import com.squareup.moshi.ToJson
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** Endpoints of the Pu server for billing, menu, calendar, delivery, push and diagnostics. */
interface OperationsApi {

    // Billing
    @POST("api/admin/orders")
    suspend fun updateOrder(
        @Body body: AdminOrderRequestDto,
        @Header(AUTH) bearer: String,
        @Header("Idempotency-Key") idempotencyKey: String?,
    ): Response<OrderUpdateResponseDto>

    @GET("api/admin/billing-settings")
    suspend fun billingSettings(@Header(AUTH) bearer: String): Response<BillingSettingsDto>

    @PUT("api/admin/billing-settings/client")
    suspend fun setClientBilling(@Body body: ClientBillingDto, @Header(AUTH) bearer: String): Response<BillingSettingsDto>

    @GET("api/admin/next-invoice-number")
    suspend fun reserveInvoiceNumber(@Header(AUTH) bearer: String): Response<InvoiceNumberDto>

    @POST("api/admin/consolidated-invoice/preview")
    suspend fun previewConsolidated(@Body body: ConsolidatedRequestDto, @Header(AUTH) bearer: String): Response<ResponseBody>

    @POST("api/admin/commit-consolidated-invoice")
    suspend fun commitConsolidated(
        @Body body: ConsolidatedRequestDto,
        @Header(AUTH) bearer: String,
        @Header("Idempotency-Key") idempotencyKey: String?,
    ): Response<ConsolidatedSavedDto>

    @GET("api/admin/invoice/{id}/revisions")
    suspend fun invoiceRevisions(@Path("id") id: String, @Header(AUTH) bearer: String): Response<InvoiceRevisionsDto>

    @GET("api/admin/invoice/{id}/revisions/{revisionId}/pdf")
    suspend fun invoiceRevisionPdf(
        @Path("id") id: String,
        @Path("revisionId") revisionId: String,
        @Header(AUTH) bearer: String,
    ): Response<ResponseBody>

    // Menu
    @POST("api/admin/menu")
    suspend fun addDish(@Body body: DishInputDto, @Header(AUTH) bearer: String): Response<SuccessDto>

    @PUT("api/admin/menu/{id}")
    suspend fun updateDish(@Path("id") id: String, @Body body: DishInputDto, @Header(AUTH) bearer: String): Response<SuccessDto>

    /** The server cuts the dish out of its blue ground, keeps it and answers with its address. */
    @POST("api/admin/menu/pictures")
    suspend fun addDishPicture(@Body body: DishPhotoDto, @Header(AUTH) bearer: String): Response<DishPictureDto>

    @PATCH("api/admin/menu/{id}/toggle")
    suspend fun setDishAvailable(
        @Path("id") id: String,
        @Body body: DishAvailabilityDto,
        @Header(AUTH) bearer: String,
    ): Response<SuccessDto>

    @DELETE("api/admin/menu/{id}")
    suspend fun deleteDish(@Path("id") id: String, @Header(AUTH) bearer: String): Response<SuccessDto>

    // Calendar
    @GET("api/calendar-sessions")
    suspend fun calendarSessions(@Query("from") from: String, @Query("to") to: String): Response<CalendarSessionsDto>

    @GET("api/calendar-notes")
    suspend fun calendarNotes(@Query("month") month: String, @Header(AUTH) bearer: String): Response<CalendarNotesDto>

    @POST("api/calendar-notes")
    suspend fun saveCalendarNote(@Body body: CalendarNoteInputDto, @Header(AUTH) bearer: String): Response<SuccessDto>

    @DELETE("api/calendar-notes/{id}")
    suspend fun deleteCalendarNote(
        @Path("id") id: String,
        @Header(AUTH) bearer: String,
        @Header("If-Match") expectedUpdatedAt: String?,
    ): Response<SuccessDto>

    // Customer orders and account
    @POST("api/orders/update")
    suspend fun updateOwnOrder(@Body body: OwnOrderUpdateDto, @Header(AUTH) bearer: String): Response<SuccessDto>

    @POST("api/orders/delete")
    suspend fun hideOwnOrder(@Body body: CustomerOrderActionRequestDto, @Header(AUTH) bearer: String): Response<SuccessDto>

    @POST("api/user/delete-account")
    suspend fun deleteAccount(@Header(AUTH) bearer: String): Response<SuccessDto>

    // The customer's inbox, the same as in Pu
    @GET("api/inbox")
    suspend fun inbox(@Query("lang") lang: String, @Header(AUTH) bearer: String): Response<InboxDto>

    @POST("api/inbox/read")
    suspend fun markInboxRead(@Header(AUTH) bearer: String): Response<SuccessDto>

    // The restaurant's own words to the customer of one order, the same as in Pu
    @GET("api/admin/orders/{id}/messages")
    suspend fun orderMessages(@Path("id") id: String, @Header(AUTH) bearer: String): Response<OrderMessagesDto>

    /** The customer is taken from the order by the server. The same key never reaches the customer twice. */
    @POST("api/admin/orders/{id}/messages")
    suspend fun sendOrderMessage(
        @Path("id") id: String,
        @Body body: NewOrderMessageDto,
        @Header(AUTH) bearer: String,
    ): Response<SentOrderMessageDto>

    // Push
    @POST("api/user/fcm-token")
    suspend fun savePushToken(@Body body: PushTokenDto, @Header(AUTH) bearer: String): Response<PushTokenResponseDto>

    @POST("api/admin/subscribe-to-topic")
    suspend fun subscribeToTopic(@Body body: PushTopicDto, @Header(AUTH) bearer: String): Response<SuccessDto>

    // Delivery
    @POST("api/orders/{id}/rider-session")
    suspend fun startRiderSession(@Path("id") id: String, @Header(AUTH) bearer: String): Response<RiderSessionResponseDto>

    @POST("api/orders/{id}/rider-session/extend")
    suspend fun extendRiderSession(
        @Path("id") id: String,
        @Body body: RiderExtendDto,
        @Header(AUTH) bearer: String,
    ): Response<RiderSessionResponseDto>

    /** Every delivery of the same meal in the next hour leaves together; the server closes them after an hour. */
    @POST("api/admin/orders/{id}/otw")
    suspend fun startOtw(@Path("id") id: String, @Header(AUTH) bearer: String): Response<OtwBatchDto>

    @POST("api/orders/{id}/rider-location")
    suspend fun sendRiderLocation(
        @Path("id") id: String,
        @Body body: RiderFixDto,
        @Header(AUTH) bearer: String,
    ): Response<RiderLocationResponseDto>

    @GET("api/orders/{id}/rider-location")
    suspend fun riderLocation(@Path("id") id: String, @Header(AUTH) bearer: String): Response<RiderLocationResponseDto>

    // Diagnostics
    @GET("api/diagnostics/{type}")
    suspend fun diagnostic(@Path("type") type: String, @Header(AUTH) bearer: String): Response<DiagnosticDto>

    /** One pass or fail for each thing the business depends on; the words come from the server, the same as in Pu. */
    @GET("api/diagnostics/health")
    suspend fun health(@Header(AUTH) bearer: String): Response<HealthDto>

    @GET("api/diagnostics/client-errors")
    suspend fun appErrors(@Header(AUTH) bearer: String): Response<AppErrorsDto>

    /** Open to every install, so that a crash before sign-in is heard too. */
    @POST("api/client-errors")
    suspend fun reportAppError(@Body body: AppErrorReportDto): Response<SuccessDto>

    /** To the signed-in admin's own address only. */
    @POST("api/diagnostics/email")
    suspend fun testEmail(@Header(AUTH) bearer: String): Response<TestEmailDto>

    @POST("api/admin/send-test-push")
    suspend fun testPush(@Body body: TestPushDto, @Header(AUTH) bearer: String): Response<SuccessDto>

    @GET("readyz")
    suspend fun ready(): Response<ResponseBody>

    // The self-test anyone signed in can run, and its reports
    @GET("api/diagnostics/self")
    suspend fun selfCheck(
        @Header(AUTH) bearer: String,
        /** A hash of this phone's notification address, to tell it from another one's. */
        @Query("device") device: String?,
    ): Response<SelfCheckDto>

    @POST("api/diagnostics/reports")
    suspend fun sendReport(@Body body: DiagnosticReportDto, @Header(AUTH) bearer: String): Response<ReportReceivedDto>

    @GET("api/diagnostics/reports")
    suspend fun reports(@Header(AUTH) bearer: String): Response<DiagnosticReportsDto>

    @GET("api/diagnostics/booking-jobs/failed")
    suspend fun failedJobs(@Header(AUTH) bearer: String): Response<FailedJobsDto>

    @POST("api/diagnostics/booking-jobs/{id}/retry")
    suspend fun retryJob(@Path("id") id: String, @Body body: JobRetryDto, @Header(AUTH) bearer: String): Response<JobRetryResponseDto>

    // Prices refused because the order had changed
    @GET("api/admin/conflicts")
    suspend fun priceConflicts(@Header(AUTH) bearer: String): Response<PriceConflictsDto>

    @POST("api/admin/conflicts/{id}/dismiss")
    suspend fun dismissPriceConflict(@Path("id") id: String, @Header(AUTH) bearer: String): Response<SuccessDto>

    /** Gives every dish whose picture is missing a standard one. */
    @POST("api/admin/menu/repair-images")
    suspend fun repairDishPictures(@Header(AUTH) bearer: String): Response<PictureRepairDto>

    companion object {
        const val AUTH = "Authorization"
    }
}

@JsonClass(generateAdapter = true)
data class SuccessDto(val success: Boolean = false)

/** Newest first, in the language that was asked for. */
@JsonClass(generateAdapter = true)
data class InboxDto(val messages: List<InboxMessageDto> = emptyList(), val unread: Int = 0)

@JsonClass(generateAdapter = true)
data class InboxMessageDto(
    val id: String,
    val orderId: String = "",
    val title: String = "",
    val body: String = "",
    /** ISO time, UTC. */
    val at: String = "",
    val unread: Boolean = false,
    /** The step of the order, or [RESTAURANT] for words that the restaurant wrote itself. */
    val status: String = "",
    val orderNo: String = "",
) {
    val isFromRestaurant get() = status == RESTAURANT

    companion object {
        const val RESTAURANT = "message"
    }
}

/** The messages already sent about one order, newest first. */
@JsonClass(generateAdapter = true)
data class OrderMessagesDto(val recipient: MessageRecipientDto, val messages: List<OrderMessageDto> = emptyList())

@JsonClass(generateAdapter = true)
data class MessageRecipientDto(val name: String = "", val company: String = "", val hasAppAccount: Boolean = false)

@JsonClass(generateAdapter = true)
data class OrderMessageDto(
    val id: String,
    val text: String = "",
    /** ISO time, UTC. */
    val at: String = "",
    /** `sent` to the phone, `saved` in the inbox only, or `unknown`. */
    val notification: String = "",
)

@JsonClass(generateAdapter = true)
data class NewOrderMessageDto(val text: String, val idempotencyKey: String)

@JsonClass(generateAdapter = true)
data class SentOrderMessageDto(val message: OrderMessageDto)

@JsonClass(generateAdapter = true)
data class AdminOrderRequestDto(
    val action: String,
    val orderId: String,
    val data: AdminOrderDataDto? = null,
    /** With prices only: the total the admin saw, so that the server refuses to replace a newer one. */
    val expectedTotalAmount: Double? = null,
)

/** Absent fields are left out of the request, so the server keeps their stored value. */
@JsonClass(generateAdapter = true)
data class AdminOrderDataDto(
    val status: String,
    val prices: Map<String, Double>? = null,
    val deliveryCharge: Double? = null,
    val serviceChargeRate: Double? = null,
    val serviceChargeAmount: Double? = null,
    val totalAmount: Double? = null,
    val billingMode: String? = null,
    val approvedAt: String? = null,
    val billedAt: String? = null,
    val rejectionReasonCode: String? = null,
)

@JsonClass(generateAdapter = true)
data class OrderUpdateResponseDto(val success: Boolean = false, val invoiceNo: String? = null)

@JsonClass(generateAdapter = true)
data class BillingSettingsDto(val consolidatedClients: List<String> = emptyList())

@JsonClass(generateAdapter = true)
data class ClientBillingDto(val client: String, val mode: String)

@JsonClass(generateAdapter = true)
data class InvoiceNumberDto(val nextInvoiceNo: String? = null)

@JsonClass(generateAdapter = true)
data class ConsolidatedRequestDto(
    val orderIds: List<String>,
    val invoiceNo: String,
    val includeNotes: Boolean,
    val lang: String,
    val billingAddress: String,
)

@JsonClass(generateAdapter = true)
data class ConsolidatedPageDto(val invoiceNo: String = "")

@JsonClass(generateAdapter = true)
data class ConsolidatedSavedDto(val invoiceNo: String = "", val pages: List<ConsolidatedPageDto> = emptyList())

@JsonClass(generateAdapter = true)
data class DishInputDto(
    val nameEn: String,
    val nameBm: String,
    val descEn: String,
    val descBm: String,
    val price: Double,
    val category: String,
    val suitability: String?,
    val available: Boolean,
    /** Only an uploaded picture that is new or changed; without one the server keeps what the dish has. */
    val image: String? = null,
) {
    companion object {
        /** [opened] is the dish as its form opened: a picture left alone is not sent, so it undoes nobody else's change. */
        fun from(dish: MenuDish, opened: MenuDish? = null) = DishInputDto(
            nameEn = dish.nameEn.trim(),
            nameBm = dish.nameBm.trim(),
            descEn = dish.descEn.trim(),
            descBm = dish.descBm.trim(),
            price = dish.price,
            category = dish.category,
            suitability = dish.suitability,
            available = dish.available,
            image = pictureOf(dish)?.takeIf { it != opened?.let(::pictureOf) },
        )

        private fun pictureOf(dish: MenuDish) = UploadedPicture.read(dish.image)?.copy(pours = dish.isDrink)?.path
    }
}

/** [photo] is the file in base64. */
@JsonClass(generateAdapter = true)
data class DishPhotoDto(val photo: String)

@JsonClass(generateAdapter = true)
data class DishPictureDto(val image: String = "")

@JsonClass(generateAdapter = true)
data class DishAvailabilityDto(val available: Boolean)

@JsonClass(generateAdapter = true)
data class SessionCountDto(val count: Int = 0, val pax: Int = 0)

@JsonClass(generateAdapter = true)
data class CalendarSessionsDto(val sessions: Map<String, Map<String, SessionCountDto>> = emptyMap())

@JsonClass(generateAdapter = true)
data class CalendarNoteDto(val id: String, val date: String, val userName: String = "", val note: String = "", val updatedAt: String = "")

@JsonClass(generateAdapter = true)
data class CalendarNotesDto(val notes: List<CalendarNoteDto> = emptyList())

/** [expectedUpdatedAt] is the version that was read before writing, null where there was no note yet. */
data class CalendarNoteInputDto(val date: String, val note: String, val expectedUpdatedAt: String?)

/** Moshi leaves a null out, and the server takes a missing version as "write over anything". So the null is written. */
object CalendarNoteInputAdapter {
    @ToJson
    fun write(writer: JsonWriter, input: CalendarNoteInputDto) {
        val before = writer.serializeNulls
        writer.serializeNulls = true
        writer.beginObject()
        writer.name("date").value(input.date)
        writer.name("note").value(input.note)
        writer.name("expectedUpdatedAt").value(input.expectedUpdatedAt)
        writer.endObject()
        writer.serializeNulls = before
    }

    /** Moshi asks for both ways. The app only sends this. */
    @FromJson
    fun read(reader: JsonReader): CalendarNoteInputDto = error("A note to save is never received")
}

@JsonClass(generateAdapter = true)
data class OwnOrderUpdateDto(val orderId: String, val notes: String, val time: String?)

@JsonClass(generateAdapter = true)
data class PushTokenDto(val fcmToken: String, val app: String = PAKHUB)

/** How this app names itself to the server, and how a server that knows it answers. */
const val PAKHUB = "pakhub"

@JsonClass(generateAdapter = true)
data class PushTokenResponseDto(val app: String? = null)

@JsonClass(generateAdapter = true)
data class PushTopicDto(val token: String, val topic: String)

@JsonClass(generateAdapter = true)
data class RiderSessionDto(
    val id: String,
    val active: Boolean = false,
    val expiresAt: String = "",
    val lastSequence: Long = 0,
)

@JsonClass(generateAdapter = true)
data class RiderSessionResponseDto(val session: RiderSessionDto? = null)

@JsonClass(generateAdapter = true)
data class InvoiceRevisionDto(val id: String, val issuedAt: String = "", val totalCents: Long = 0)

@JsonClass(generateAdapter = true)
data class InvoiceRevisionsDto(val revisions: List<InvoiceRevisionDto>)

@JsonClass(generateAdapter = true)
data class RiderExtendDto(val sessionId: String)

@JsonClass(generateAdapter = true)
data class OtwBatchDto(val batchId: String = "", val orderIds: List<String> = emptyList(), val autoCloseAt: String = "")

@JsonClass(generateAdapter = true)
data class RiderFixDto(
    val sessionId: String,
    val sequence: Long,
    val active: Boolean,
    val source: String = "gps",
    val lat: Double? = null,
    val lng: Double? = null,
    val accuracy: Double? = null,
    val speed: Double? = null,
    val heading: Double? = null,
    val capturedAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class RiderLocationDto(val lat: Double, val lng: Double, val heading: Double = 0.0, val updatedAt: String = "")

@JsonClass(generateAdapter = true)
data class RiderLocationResponseDto(
    val riderLocation: RiderLocationDto? = null,
    val session: RiderSessionDto? = null,
    val deliveryStage: String? = null,
    val otwBatchId: String? = null,
    val live: Boolean = false,
    val code: String? = null,
)

@JsonClass(generateAdapter = true)
data class QueueCountDto(val count: Int = 0, val truncated: Boolean = false)

@JsonClass(generateAdapter = true)
data class DiagnosticDto(
    val status: String = "",
    val message: String? = null,
    val queues: Map<String, Map<String, QueueCountDto>>? = null,
)

@JsonClass(generateAdapter = true)
data class WordsDto(val en: String = "", val bm: String = "") {
    fun pick(english: Boolean): String = if (english) en else bm
}

@JsonClass(generateAdapter = true)
data class HealthRowDto(val id: String, val ok: Boolean = false, val name: WordsDto = WordsDto(), val help: WordsDto? = null)

@JsonClass(generateAdapter = true)
data class HealthDto(val checks: List<HealthRowDto> = emptyList())

@JsonClass(generateAdapter = true)
data class AppErrorDto(
    val key: String,
    val app: String = "",
    val version: String = "",
    val device: String = "",
    val screen: String = "",
    val message: String = "",
    val count: Int = 1,
    val lastSeen: String = "",
)

@JsonClass(generateAdapter = true)
data class AppErrorsDto(val errors: List<AppErrorDto> = emptyList())

@JsonClass(generateAdapter = true)
data class AppErrorReportDto(
    val app: String,
    val version: String,
    val device: String,
    val screen: String,
    val message: String,
    val stack: String,
)

@JsonClass(generateAdapter = true)
data class TestEmailDto(val to: String = "")

@JsonClass(generateAdapter = true)
data class TestPushDto(val target: String, val token: String, val title: String, val body: String)

@JsonClass(generateAdapter = true)
data class FailedJobDto(val id: String, val orderId: String = "", val kind: String = "", val attempts: Int = 0)

@JsonClass(generateAdapter = true)
data class FailedJobsDto(val jobs: List<FailedJobDto> = emptyList())

@JsonClass(generateAdapter = true)
data class JobRetryDto(val reason: String, val reconciled: Boolean = true)

@JsonClass(generateAdapter = true)
data class JobRetryResponseDto(val status: String = "")

@JsonClass(generateAdapter = true)
data class PriceConflictDto(
    val id: String,
    val orderId: String = "",
    val invoiceNo: String? = null,
    val customerName: String? = null,
    val submittedPrices: Map<String, Double>? = null,
    val createdAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class PriceConflictsDto(val conflicts: List<PriceConflictDto> = emptyList())

@JsonClass(generateAdapter = true)
data class PictureRepairDto(val success: Boolean = false, val repairedCount: Int = 0)
