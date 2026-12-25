package com.example.core.auth

import android.util.Log
import com.example.data.remote.AuthTokenProvider
import com.example.data.remote.EmailCodeCheckDto
import com.example.data.remote.EmailCodeErrorDto
import com.example.data.remote.EmailCodeSendDto
import com.example.data.remote.WawasanApiService
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.auth
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import retrofit2.Response
import java.io.IOException

/** The code that was sent: it only works together with [requestId], on the phone that asked for it. */
data class EmailCodeRequest(val requestId: String, val email: String, val resendAfterSeconds: Int)

enum class EmailCodeProblem { BAD_EMAIL, WRONG, EXPIRED, TOO_MANY, USE_PASSWORD, BLOCKED, OFFLINE, UNAVAILABLE }

sealed interface EmailCodeSending {
    data class Sent(val request: EmailCodeRequest) : EmailCodeSending
    data class Failed(val problem: EmailCodeProblem) : EmailCodeSending
}

sealed interface EmailCodeCheck {
    data object SignedIn : EmailCodeCheck
    data class Failed(val problem: EmailCodeProblem, val triesLeft: Int? = null) : EmailCodeCheck
}

/** Sign-in with a six-digit code by e-mail. The server makes, sends and checks the code. */
interface EmailCodes {
    suspend fun send(email: String, lang: String): EmailCodeSending
    suspend fun check(request: EmailCodeRequest, code: String): EmailCodeCheck
}

class ServerEmailCodes(
    private val apiService: WawasanApiService,
    private val tokenProvider: AuthTokenProvider,
    private val moshi: Moshi,
) : EmailCodes {

    override suspend fun send(email: String, lang: String): EmailCodeSending = try {
        val address = email.trim().lowercase()
        val response = apiService.sendEmailCode(EmailCodeSendDto(address, lang))
        val sent = response.body()
        if (response.isSuccessful && !sent?.requestId.isNullOrBlank()) {
            EmailCodeSending.Sent(EmailCodeRequest(sent!!.requestId, address, sent.resendAfterSeconds))
        } else {
            EmailCodeSending.Failed(problemOf(response, errorOf(response)))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        EmailCodeSending.Failed(problemOf(e))
    }

    // The code works once. Leaving the page while the server answers must not lose the sign-in.
    override suspend fun check(request: EmailCodeRequest, code: String): EmailCodeCheck = withContext(NonCancellable) {
        try {
            // Someone signed in to an unverified account keeps it: the server sees who asks.
            Firebase.auth.currentUser?.let { tokenProvider.updateToken(it.getIdToken(false).await().token) }
            val response = apiService.checkEmailCode(EmailCodeCheckDto(request.requestId, request.email, code))
            val token = response.body()?.customToken
            if (response.isSuccessful && !token.isNullOrBlank()) {
                Firebase.auth.signInWithCustomToken(token).await()
                EmailCodeCheck.SignedIn
            } else {
                val error = errorOf(response)
                EmailCodeCheck.Failed(problemOf(response, error), error?.attemptsLeft)
            }
        } catch (e: Exception) {
            EmailCodeCheck.Failed(problemOf(e))
        }
    }

    private fun errorOf(response: Response<*>): EmailCodeErrorDto? {
        val raw = runCatching { response.errorBody()?.string() }.getOrNull().orEmpty()
        return runCatching { moshi.adapter(EmailCodeErrorDto::class.java).fromJson(raw) }.getOrNull()
    }

    private fun problemOf(response: Response<*>, error: EmailCodeErrorDto?): EmailCodeProblem = when (error?.code) {
        "INVALID_EMAIL" -> EmailCodeProblem.BAD_EMAIL
        "CODE_INVALID" -> EmailCodeProblem.WRONG
        "CODE_EXPIRED" -> EmailCodeProblem.EXPIRED
        "USE_PASSWORD" -> EmailCodeProblem.USE_PASSWORD
        "ACCOUNT_BLOCKED" -> EmailCodeProblem.BLOCKED
        // Also a server that does not know this route yet: Google and the password still work.
        else -> if (response.code() == 429) EmailCodeProblem.TOO_MANY else EmailCodeProblem.UNAVAILABLE
    }

    private fun problemOf(e: Exception): EmailCodeProblem {
        if (e is IOException || e is FirebaseNetworkException) return EmailCodeProblem.OFFLINE
        Log.w(TAG, "Email code sign-in failed: ${e.javaClass.simpleName}")
        return EmailCodeProblem.UNAVAILABLE
    }

    private companion object {
        const val TAG = "WawasanAuth"
    }
}
