package com.example.data.repository

import com.example.data.remote.AuthTokenProvider
import com.example.data.remote.GenericApiErrorDto
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import retrofit2.Response

/** Adds the signed-in user's token to a request and turns every outcome into a result. */
class AuthedCaller(private val tokenProvider: AuthTokenProvider, moshi: Moshi) {

    private val errorAdapter = moshi.adapter(GenericApiErrorDto::class.java)

    suspend fun <T : Any> call(
        forceRefresh: Boolean = false,
        request: suspend (bearer: String) -> Response<T>,
    ): AdminActionResult<T> = withContext(Dispatchers.IO) {
        try {
            val token = Firebase.auth.currentUser?.getIdToken(forceRefresh)?.await()?.token
                ?: return@withContext AdminActionResult.Failure("Sign in first.", 401)
            // The interceptor sends the cached token, so it must be this one.
            tokenProvider.updateToken(token)
            resultOf(request("Bearer $token"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AdminActionResult.Failure(e.localizedMessage ?: "Network error")
        }
    }

    suspend fun <T : Any> callPublic(request: suspend () -> Response<T>): AdminActionResult<T> =
        withContext(Dispatchers.IO) {
            try {
                resultOf(request())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AdminActionResult.Failure(e.localizedMessage ?: "Network error")
            }
        }

    private fun <T : Any> resultOf(response: Response<T>): AdminActionResult<T> {
        val body = response.body()
        if (response.isSuccessful && body != null) return AdminActionResult.Success(body)
        val raw = runCatching { response.errorBody()?.string() }.getOrNull().orEmpty()
        val error = runCatching { errorAdapter.fromJson(raw) }.getOrNull()
        val message = error?.error?.takeIf { it.isNotBlank() }
            ?: error?.code?.takeIf { it.isNotBlank() }
            ?: "HTTP ${response.code()}"
        return AdminActionResult.Failure(message, response.code())
    }
}
