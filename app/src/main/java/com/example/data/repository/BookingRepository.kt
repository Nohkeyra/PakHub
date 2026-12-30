package com.example.data.repository

import android.content.Context
import com.example.data.remote.AuthTokenProvider
import com.example.data.remote.CreateOrderRequestDto
import com.example.data.remote.CustomerOrderActionRequestDto
import com.example.data.remote.FinanceEmailRequestDto
import com.example.data.remote.GenericApiErrorDto
import com.example.data.remote.LocationSuggestionDto
import com.example.data.remote.SendQuotationRequestDto
import com.example.data.remote.WawasanApiService
import com.example.domain.booking.DishPcs
import com.example.domain.booking.MenuDish
import com.example.domain.booking.billingAddressToKeep
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import retrofit2.Response
import java.io.IOException

data class MenuLoad(val dishes: List<MenuDish>, val isFallback: Boolean)

sealed interface SubmitOrderResult {
    data class Success(val orderId: String, val reference: String) : SubmitOrderResult

    /** The server may have saved the order. Only the same request with the same key may be sent again. */
    data class Unconfirmed(val detail: String) : SubmitOrderResult

    /** The server answered and did not save the order. */
    data class Rejected(
        val message: String,
        val httpCode: Int,
        val needsVerifiedEmail: Boolean = false,
    ) : SubmitOrderResult
}

interface BookingRepository {
    suspend fun loadBundledMenu(): List<MenuDish>
    suspend fun loadMenu(): MenuLoad
    suspend fun submitOrder(request: CreateOrderRequestDto): SubmitOrderResult

    /** Returns the address the quotation went to, or null when it was not sent. */
    suspend fun sendQuotation(orderId: String, email: String, name: String, lang: String): String?
    /** Null when the server did not answer. */
    suspend fun searchLocations(query: String): List<LocationSuggestionDto>?

    /** The address of a point picked on the map, or null when it could not be found. */
    suspend fun addressAt(latitude: Double, longitude: Double): String?
    suspend fun sendVerificationEmail(): Boolean
    /** Keeps the billing address of a sent order in the profile. Best effort: the order itself is already in. */
    suspend fun rememberBillingAddress(company: String, address: String)

    /** The server keeps the address in the profile and asks that office once; blank takes it off. */
    suspend fun saveFinanceEmail(email: String, company: String, lang: String, isResend: Boolean = false): AdminActionResult<Unit>
    suspend fun requestCancellation(orderId: String): AdminActionResult<Unit>
    suspend fun remindRestaurant(orderId: String): AdminActionResult<Unit>
}

/** The signed-in person's Firebase ID token, or null when nobody is signed in. */
private suspend fun firebaseIdToken(forceRefresh: Boolean): String? {
    val user = Firebase.auth.currentUser ?: return null
    return user.getIdToken(forceRefresh).await().token ?: throw IOException("Missing Firebase ID token")
}

class RemoteBookingRepository(
    context: Context,
    private val apiService: WawasanApiService,
    private val tokenProvider: AuthTokenProvider,
    private val moshi: Moshi,
    /** Who is signed in on this phone. OrderFlowTest names its own, against a local copy of the server. */
    private val signedInToken: suspend (forceRefresh: Boolean) -> String? = ::firebaseIdToken,
) : BookingRepository {

    private val appContext = context.applicationContext

    override suspend fun loadBundledMenu(): List<MenuDish> = withContext(Dispatchers.IO) {
        val type = Types.newParameterizedType(List::class.java, MenuDish::class.java)
        val json = appContext.assets.open("default_menu.json").bufferedReader().use { it.readText() }
        moshi.adapter<List<MenuDish>>(type).fromJson(json).orEmpty()
    }

    override suspend fun loadMenu(): MenuLoad = withContext(Dispatchers.IO) {
        try {
            val body = apiService.getMenu().body()
            if (body != null && body.items.isNotEmpty()) {
                return@withContext MenuLoad(DishPcs.mark(body.items, loadBundledMenu()), isFallback = body.isDefault)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Fall through to the menu shipped with the app.
        }
        MenuLoad(loadBundledMenu(), isFallback = true)
    }

    override suspend fun submitOrder(request: CreateOrderRequestDto): SubmitOrderResult =
        withContext(Dispatchers.IO) {
            val bearer = try {
                // Forced refresh: the server reads the verified-email claim from this token.
                bearerToken(forceRefresh = true)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // No token yet, so the order itself was never sent.
                return@withContext SubmitOrderResult.Rejected("", NOT_SENT)
            } ?: return@withContext SubmitOrderResult.Rejected("", 401)
            try {
                val response = apiService.createOrder(request, bearer)
                val body = response.body()
                val orderId = body?.id
                when {
                    response.isSuccessful && !orderId.isNullOrBlank() -> SubmitOrderResult.Success(
                        orderId = orderId,
                        reference = body?.invoiceNo?.takeIf { it.isNotBlank() } ?: orderId,
                    )
                    response.isSuccessful || response.code() >= 500 -> {
                        SubmitOrderResult.Unconfirmed("HTTP ${response.code()}")
                    }
                    else -> {
                        val error = parseError(response)
                        SubmitOrderResult.Rejected(
                            message = errorMessage(error),
                            httpCode = response.code(),
                            needsVerifiedEmail = error?.code == "EMAIL_VERIFICATION_REQUIRED",
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e.neverLeft()) SubmitOrderResult.Rejected("", NOT_SENT) else SubmitOrderResult.Unconfirmed(e.localizedMessage.orEmpty())
            }
        }

    override suspend fun sendQuotation(orderId: String, email: String, name: String, lang: String): String? =
        withContext(Dispatchers.IO) {
            try {
                val bearer = bearerToken() ?: return@withContext null
                val response = apiService.sendQuotation(orderId, SendQuotationRequestDto(email, name, lang), bearer)
                if (response.isSuccessful) response.body()?.sentTo.orEmpty() else null
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }

    override suspend fun searchLocations(query: String): List<LocationSuggestionDto>? =
        withContext(Dispatchers.IO) {
            try {
                apiService.searchLocations(query).body()?.suggestions
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }

    override suspend fun addressAt(latitude: Double, longitude: Double): String? = withContext(Dispatchers.IO) {
        try {
            apiService.reverseLocation(latitude, longitude).body()?.displayName?.takeIf { it.isNotBlank() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun sendVerificationEmail(): Boolean = try {
        Firebase.auth.currentUser?.sendEmailVerification()?.await()
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    override suspend fun rememberBillingAddress(company: String, address: String) {
        if (address.isBlank()) return
        try {
            writeOwnProfile { stored ->
                billingAddressToKeep(company, address, stored.getString("to").orEmpty(), stored.getString("billingAddress").orEmpty())
                    ?.takeIf { stored.exists() }
                    ?.let { mapOf("billingAddress" to it) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The customer types it once more next time.
        }
    }

    override suspend fun requestCancellation(orderId: String): AdminActionResult<Unit> =
        customerAction { bearer -> apiService.cancelOwnOrder(CustomerOrderActionRequestDto(orderId), bearer) }

    override suspend fun remindRestaurant(orderId: String): AdminActionResult<Unit> =
        customerAction { bearer -> apiService.pokeOwnOrder(CustomerOrderActionRequestDto(orderId), bearer) }

    override suspend fun saveFinanceEmail(email: String, company: String, lang: String, isResend: Boolean): AdminActionResult<Unit> =
        customerAction { bearer -> apiService.saveFinanceEmail(FinanceEmailRequestDto(email.trim(), company.trim(), lang, isResend), bearer) }

    private suspend fun customerAction(call: suspend (String) -> Response<*>): AdminActionResult<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val bearer = bearerToken()
                    ?: return@withContext AdminActionResult.Failure("Authentication required.", 401)
                val response = call(bearer)
                if (response.isSuccessful) {
                    AdminActionResult.Success(Unit)
                } else {
                    val error = parseError(response)
                    AdminActionResult.Failure(errorMessage(error), response.code(), code = error?.code)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failureOf(e)
            }
        }

    private suspend fun bearerToken(forceRefresh: Boolean = false): String? {
        val token = signedInToken(forceRefresh) ?: return null
        // The interceptor sends the cached token, so it must be the fresh one.
        tokenProvider.updateToken(token)
        return "Bearer $token"
    }

    private fun parseError(response: Response<*>): GenericApiErrorDto? {
        val raw = runCatching { response.errorBody()?.string() }.getOrNull().orEmpty()
        return runCatching { moshi.adapter(GenericApiErrorDto::class.java).fromJson(raw) }.getOrNull()
    }

    /** Blank when the server gave no reason; the screen then says the booking was not sent. */
    private fun errorMessage(error: GenericApiErrorDto?): String =
        error?.error?.takeIf { it.isNotBlank() }.orEmpty()

    private companion object {
        /** In place of a server's answer, when the phone never reached it. */
        const val NOT_SENT = 0
    }
}
