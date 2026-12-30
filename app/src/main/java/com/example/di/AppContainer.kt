package com.example.di

import android.content.Context
import com.example.core.auth.EmailCodes
import com.example.core.auth.ServerEmailCodes
import com.example.BuildConfig
import com.example.core.config.BackendConfig
import com.example.core.diagnostics.Delivery
import com.example.core.diagnostics.ReportOutbox
import com.example.core.diagnostics.SelfTest
import com.example.core.preferences.AppPreferencesRepository
import com.example.core.preferences.DataStoreAppPreferencesRepository
import com.example.data.local.BookingDraftStore
import com.example.data.local.NoteDraftStore
import com.example.data.local.PreferencesBookingDraftStore
import com.example.data.local.PreferencesNoteDraftStore
import com.example.data.remote.AuthTokenProvider
import com.example.data.remote.CalendarNoteInputAdapter
import com.example.data.remote.FirebaseIdTokenInterceptor
import com.example.data.remote.InMemoryAuthTokenProvider
import com.example.data.remote.OperationsApi
import com.example.data.remote.ReadRetryInterceptor
import com.example.data.remote.WawasanApiService
import com.example.data.repository.AdminActionResult
import com.example.data.repository.AuthedCaller
import com.example.data.repository.AdminActionRepository
import com.example.data.repository.AppUpdates
import com.example.data.repository.AuthRepository
import com.example.data.repository.BookingRepository
import com.example.data.repository.ClientDirectoryRepository
import com.example.data.repository.FirebaseWawasanAuthRepository
import com.example.data.repository.FirestoreClientDirectoryRepository
import com.example.data.repository.FirestoreOrderRepository
import com.example.data.repository.IdempotencyKeys
import com.example.data.repository.OrderMessageDrafts
import com.example.data.repository.OrderRepository
import com.example.data.repository.PdfDocumentRepository
import com.example.data.repository.RouteRepository
import com.example.data.repository.WeatherRepository
import com.example.data.repository.RemoteAdminActionRepository
import com.example.data.repository.RemoteBookingRepository
import com.example.data.repository.RemotePdfDocumentRepository
import com.example.feature.delivery.RiderService
import com.example.feature.diagnostics.guestSelfTest
import com.example.feature.diagnostics.phoneSelfTest
import com.example.push.PushManager
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Manual constructor-injection container for Phase 3 server-authorized admin operations.
 */
interface AppContainer {
    val preferencesRepository: AppPreferencesRepository
    val authTokenProvider: AuthTokenProvider
    val apiService: WawasanApiService
    val authRepository: AuthRepository
    val emailCodes: EmailCodes
    val routeRepository: RouteRepository
    val weatherRepository: WeatherRepository
    val orderRepository: OrderRepository
    val clientDirectoryRepository: ClientDirectoryRepository
    val pdfDocumentRepository: PdfDocumentRepository
    val adminActionRepository: AdminActionRepository
    val bookingRepository: BookingRepository
    val bookingDraftStore: BookingDraftStore
    val noteDraftStore: NoteDraftStore
    val operationsApi: OperationsApi
    val authedCaller: AuthedCaller
    val idempotencyKeys: IdempotencyKeys
    val messageDrafts: OrderMessageDrafts
    val appUpdates: AppUpdates

    /** Self-test reports on their way to the server. */
    val reportOutbox: ReportOutbox

    /** The real checks of "App diagnostics"; a test gives its own. */
    fun selfTestChecks(isGuest: Boolean): Map<String, suspend () -> SelfTest.Outcome>

    /** The next person on this phone must not find this account's files, notifications or deliveries. */
    suspend fun leaveDevice()
}

class DefaultAppContainer(context: Context) : AppContainer {

    private val appContext = context.applicationContext

    override val preferencesRepository: AppPreferencesRepository by lazy {
        DataStoreAppPreferencesRepository(appContext)
    }

    override val authTokenProvider: AuthTokenProvider by lazy {
        InMemoryAuthTokenProvider()
    }

    // Every type sent or received has a generated adapter; ApiAdaptersTest checks them all.
    private val moshi: Moshi by lazy { Moshi.Builder().add(CalendarNoteInputAdapter).build() }

    private val okHttpClient: OkHttpClient by lazy {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            // Never use HEADERS or BODY to prevent leaking Bearer ID tokens or PII.
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }
        OkHttpClient.Builder()
            // A change is never sent twice by OkHttp itself; see ReadRetryInterceptor.
            .retryOnConnectionFailure(false)
            .addInterceptor(ReadRetryInterceptor())
            // Short keep-alive, so fewer requests start on a connection the server already closed.
            .connectionPool(ConnectionPool(5, 30, TimeUnit.SECONDS))
            .addInterceptor(FirebaseIdTokenInterceptor(authTokenProvider))
            .addInterceptor(loggingInterceptor)
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private val retrofit: Retrofit by lazy {
        val baseUrl = BackendConfig.BACKEND_BASE_URL.let { url ->
            if (url.endsWith("/")) url else "$url/"
        }
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
    }

    override val apiService: WawasanApiService by lazy {
        retrofit.create(WawasanApiService::class.java)
    }

    // Lives as long as the app, so that turning the phone does not stop a download.
    override val appUpdates by lazy {
        // Without the interceptors of our own server: the sign-in token must never reach GitHub.
        val client = okHttpClient.newBuilder().apply { interceptors().clear() }.build()
        AppUpdates(appContext, client, moshi, CoroutineScope(SupervisorJob() + Dispatchers.Default))
    }

    override val routeRepository by lazy { RouteRepository(apiService) }

    override val weatherRepository by lazy {
        // Without the interceptors of our own server: the sign-in token must never reach the weather service.
        val client = okHttpClient.newBuilder().apply { interceptors().clear() }.build()
        WeatherRepository(client, moshi, userAgent = "PakHub/${BuildConfig.VERSION_NAME}")
    }

    override val authRepository: AuthRepository by lazy {
        FirebaseWawasanAuthRepository(
            apiService = apiService,
            tokenProvider = authTokenProvider,
        )
    }

    override val emailCodes: EmailCodes by lazy { ServerEmailCodes(apiService, authTokenProvider, moshi) }

    override val orderRepository: OrderRepository by lazy {
        FirestoreOrderRepository()
    }

    override val clientDirectoryRepository: ClientDirectoryRepository by lazy {
        FirestoreClientDirectoryRepository()
    }

    override val pdfDocumentRepository: PdfDocumentRepository by lazy {
        RemotePdfDocumentRepository(
            context = appContext,
            apiService = apiService,
            tokenProvider = authTokenProvider,
        )
    }

    override val adminActionRepository: AdminActionRepository by lazy {
        RemoteAdminActionRepository(
            context = appContext,
            apiService = apiService,
            tokenProvider = authTokenProvider,
            moshi = moshi,
            idempotencyKeys = idempotencyKeys,
        )
    }

    override val bookingRepository: BookingRepository by lazy {
        RemoteBookingRepository(
            context = appContext,
            apiService = apiService,
            tokenProvider = authTokenProvider,
            moshi = moshi,
        )
    }

    override val bookingDraftStore: BookingDraftStore by lazy {
        PreferencesBookingDraftStore(appContext, moshi)
    }

    override val noteDraftStore: NoteDraftStore by lazy { PreferencesNoteDraftStore(appContext, moshi) }

    override val operationsApi: OperationsApi by lazy { retrofit.create(OperationsApi::class.java) }

    override val authedCaller: AuthedCaller by lazy { AuthedCaller(authTokenProvider, moshi) }

    override val idempotencyKeys: IdempotencyKeys by lazy { IdempotencyKeys() }

    override val messageDrafts = OrderMessageDrafts()

    override val reportOutbox: ReportOutbox by lazy {
        ReportOutbox(
            appContext.getSharedPreferences("wawasan_reports", Context.MODE_PRIVATE),
            moshi,
            currentUid = { runCatching { Firebase.auth.currentUser?.uid }.getOrNull() },
        ) { report ->
            when (val sent = authedCaller.call { operationsApi.sendReport(report, it) }) {
                is AdminActionResult.Success -> Delivery.DELIVERED
                // Only a report the server will never take is given up.
                is AdminActionResult.Failure ->
                    if (sent.httpCode == 400 || sent.httpCode == 413) Delivery.REJECTED else Delivery.PENDING
            }
        }
    }

    override fun selfTestChecks(isGuest: Boolean) =
        if (isGuest) guestSelfTest(appContext, this) else phoneSelfTest(appContext, this)

    override suspend fun leaveDevice() {
        withContext(Dispatchers.IO) { File(appContext.cacheDir, "pdfs").deleteRecursively() }
        RiderService.stop(appContext)
        withTimeoutOrNull(LEAVE_TIMEOUT_MS) { PushManager.turnOff(appContext) }
    }

    private companion object {
        const val LEAVE_TIMEOUT_MS = 5_000L
    }
}
