package com.example.data.remote

import com.example.data.repository.RouteResponseDto
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

/**
 * Retrofit contract for audited endpoints on the existing Express backend
 * (`https://restoran-wawasan-bio.onrender.com`).
 *
 * Every route and response shape below was verified directly from `server.ts`,
 * `server/routes/authRoutes.ts`, `invoiceRoutes.ts`, `orderRoutes.ts`,
 * `paymentAdviceRoutes.ts`, and `riderRoutes.ts`.
 * Tokens are ALWAYS passed via Authorization header — never in query strings.
 */
interface WawasanApiService {

    @GET("api/health")
    suspend fun checkHealth(): Response<HealthResponseDto>

    @GET("api/admin/verify")
    suspend fun verifyAdmin(
        @Header("Authorization") bearerAuthorization: String,
    ): Response<AdminVerifyResponseDto>

    @POST("api/admin/logout")
    suspend fun logoutAdminSession(
        @Header("Authorization") bearerAuthorization: String,
    ): Response<SimpleAuthResponseDto>

    @POST("api/admin/logout-all")
    suspend fun logoutAllAdminDevices(
        @Header("Authorization") bearerAuthorization: String,
    ): Response<SimpleAuthResponseDto>

    // --- Sign-in with a code by e-mail, for customers ---

    @POST("api/auth/email-code")
    suspend fun sendEmailCode(@Body body: EmailCodeSendDto): Response<EmailCodeSentDto>

    @POST("api/auth/email-code/verify")
    suspend fun checkEmailCode(@Body body: EmailCodeCheckDto): Response<EmailCodeAcceptedDto>

    /**
     * Authoritative backend-rendered PDF (single invoice, consolidated batch, or quotation).
     */
    @Streaming
    @GET("api/invoice/{orderId}/pdf")
    suspend fun downloadOrderPdf(
        @Path("orderId") orderId: String,
        @Query("docType") docType: String,
        @Query("lang") lang: String,
        @Header("Authorization") bearerAuthorization: String,
    ): Response<ResponseBody>

    // --- Customer booking ---

    @GET("api/menu")
    suspend fun getMenu(): Response<MenuResponseDto>

    @GET("api/locations/search")
    suspend fun searchLocations(@Query("q") query: String): Response<LocationSearchResponseDto>

    /** Points are "latitude,longitude". */
    @GET("api/locations/route")
    suspend fun route(@Query("from") from: String, @Query("to") to: String): Response<RouteResponseDto>

    @GET("api/locations/reverse")
    suspend fun reverseLocation(
        @Query("lat") latitude: Double,
        @Query("lon") longitude: Double,
    ): Response<ReverseLocationDto>

    @POST("api/orders")
    suspend fun createOrder(
        @Body body: CreateOrderRequestDto,
        @Header("Authorization") bearerAuthorization: String,
    ): Response<CreateOrderResponseDto>

    @POST("api/orders/{orderId}/send-preliminary-invoice")
    suspend fun sendQuotation(
        @Path("orderId") orderId: String,
        @Body body: SendQuotationRequestDto,
        @Header("Authorization") bearerAuthorization: String,
    ): Response<SendQuotationResponseDto>

    @POST("api/orders/cancel")
    suspend fun cancelOwnOrder(
        @Body body: CustomerOrderActionRequestDto,
        @Header("Authorization") bearerAuthorization: String,
    ): Response<CustomerOrderActionResponseDto>

    @POST("api/orders/poke")
    suspend fun pokeOwnOrder(
        @Body body: CustomerOrderActionRequestDto,
        @Header("Authorization") bearerAuthorization: String,
    ): Response<CustomerOrderActionResponseDto>

    /** Keeps the finance office of the signed-in customer and mails it one request to accept. */
    @POST("api/finance-email")
    suspend fun saveFinanceEmail(
        @Body body: FinanceEmailRequestDto,
        @Header("Authorization") bearerAuthorization: String,
    ): Response<FinanceEmailResponseDto>

    // --- Phase 3: Server-Authorized Admin Actions ---

    @PATCH("api/admin/orders/{orderId}/status")
    suspend fun updateOrderStatus(
        @Path("orderId") orderId: String,
        @Body body: UpdateOrderStatusRequestDto,
        @Header("Authorization") bearerAuthorization: String,
        @Header("Idempotency-Key") idempotencyKey: String?,
    ): Response<UpdateOrderStatusResponseDto>

    @PATCH("api/admin/orders/{orderId}/payment")
    suspend fun updateOrderPaymentStatus(
        @Path("orderId") orderId: String,
        @Body body: UpdatePaymentStatusRequestDto,
        @Header("Authorization") bearerAuthorization: String,
        @Header("Idempotency-Key") idempotencyKey: String?,
    ): Response<UpdatePaymentStatusResponseDto>

    @PATCH("api/admin/orders/{orderId}/delivery-stage")
    suspend fun updateDeliveryStage(
        @Path("orderId") orderId: String,
        @Body body: UpdateDeliveryStageRequestDto,
        @Header("Authorization") bearerAuthorization: String,
        @Header("Idempotency-Key") idempotencyKey: String?,
    ): Response<UpdateDeliveryStageResponseDto>

    @POST("api/admin/invoice-email-preview")
    suspend fun createInvoiceEmailPreview(
        @Body body: InvoiceEmailPreviewRequestDto,
        @Header("Authorization") bearerAuthorization: String,
    ): Response<InvoiceEmailPreviewResponseDto>

    @Streaming
    @GET("api/admin/invoice-email-preview/{previewId}/pdf")
    suspend fun downloadInvoiceEmailPreviewPdf(
        @Path("previewId") previewId: String,
        @Header("Authorization") bearerAuthorization: String,
    ): Response<ResponseBody>

    @POST("api/send-invoice")
    suspend fun queueInvoiceEmail(
        @Body body: SendInvoiceRequestDto,
        @Header("Authorization") bearerAuthorization: String,
        @Header("Idempotency-Key") idempotencyKey: String?,
    ): Response<SendInvoiceResponseDto>

    @POST("api/send-invoice-whatsapp")
    suspend fun sendInvoiceWhatsapp(
        @Body body: SendInvoiceWhatsappRequestDto,
        @Header("Authorization") bearerAuthorization: String,
    ): Response<SendInvoiceWhatsappResponseDto>

    @GET("api/payments/advice")
    suspend fun getPaymentAdviceInbox(
        @Header("Authorization") bearerAuthorization: String,
    ): Response<PaymentAdviceListResponseDto>

    @POST("api/payments/advice/{id}/review")
    suspend fun markPaymentAdviceReviewed(
        @Path("id") id: String,
        @Header("Authorization") bearerAuthorization: String,
    ): Response<PaymentAdviceReviewResponseDto>

    @DELETE("api/payments/advice/{id}")
    suspend fun deletePaymentAdvice(
        @Path("id") id: String,
        @Header("Authorization") bearerAuthorization: String,
    ): Response<PaymentAdviceReviewResponseDto>
}
