package com.example.core.diagnostics

import com.example.data.remote.CheckResultDto
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.FirebaseFirestoreException
import java.io.IOException
import java.io.InterruptedIOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

/** How "App diagnostics" runs: every check by itself, none able to stop the others. The same as in Pu. */
object SelfTest {
    val IDS = listOf(
        "network", "backend", "authentication", "session", "firebase", "firestore",
        "notifications", "location", "menu", "storage", "version",
    )
    /** These ask about an account, so without one they are not run. */
    val ACCOUNT_IDS = listOf("authentication", "session", "firestore")

    /** A guest's list: one check more, for whoever cannot get in, and the three that need an account last. */
    val GUEST_IDS = listOf(
        "network", "backend", "signin_service", "firebase", "notifications", "location", "menu", "storage", "version",
    ) + ACCOUNT_IDS

    /** What a check says that cannot run without an account. */
    const val NEEDS_SIGN_IN = "needs-sign-in"
    const val PASS = "pass"
    const val FAIL = "fail"
    const val WARNING = "warning"
    const val NOT_TESTED = "not_tested"

    data class Outcome(val status: String, val error: String = "")

    val pass = Outcome(PASS)
    fun fail(error: String) = Outcome(FAIL, error)
    fun warning(error: String) = Outcome(WARNING, error)
    fun notTested(error: String) = Outcome(NOT_TESTED, error)

    suspend fun run(
        checks: Map<String, suspend () -> Outcome>,
        ids: List<String> = IDS,
        timeoutMs: Long = TIMEOUT_MS,
        onResult: (CheckResultDto) -> Unit = {},
    ): List<CheckResultDto> = coroutineScope {
        ids.map { id ->
            async {
                val outcome = try {
                    withTimeoutOrNull(timeoutMs) { checks.getValue(id).invoke() } ?: fail("timeout")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    fail(errorCode(e))
                }
                CheckResultDto(id, outcome.status, outcome.error).also(onResult)
            }
        }.awaitAll()
    }

    /** One row for each check, and one row together for what only needs a sign-in. */
    fun rows(results: List<CheckResultDto>): List<Row> {
        val (locked, others) = results.partition { it.error == NEEDS_SIGN_IN }
        val rows = others.map { Row(listOf(it.id), it.status, it.error) }
        return if (locked.isEmpty()) rows else rows + Row(locked.map { it.id }, NOT_TESTED, NEEDS_SIGN_IN)
    }

    data class Row(val ids: List<String>, val status: String, val error: String)

    /** A short code, never the message: a message can carry an address or a name. */
    fun errorCode(error: Throwable): String = when (error) {
        is FirebaseFirestoreException -> if (error.code == FirebaseFirestoreException.Code.UNAVAILABLE) {
            "offline"
        } else {
            error.code.name.lowercase().replace('_', '-')
        }
        is FirebaseAuthException -> error.errorCode.lowercase()
        is FirebaseNetworkException -> "offline"
        is InterruptedIOException -> "timeout"
        is IOException -> "offline"
        else -> error.javaClass.simpleName
    }

    private const val TIMEOUT_MS = 20_000L
}
