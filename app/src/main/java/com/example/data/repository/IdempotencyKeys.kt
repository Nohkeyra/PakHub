package com.example.data.repository

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * One key per change the admin asks for, kept until the server has clearly answered. A repeat
 * after "no answer" then carries the same key, so a server that reads the key can drop the
 * repeat. Pu's server reads `Idempotency-Key` on new bookings only today; on the admin routes the
 * header is ignored until the server learns it, and the app's "check the order first" message
 * is what prevents a blind repeat.
 */
class IdempotencyKeys {
    private val keys = ConcurrentHashMap<String, String>()

    fun keyFor(action: String): String = keys.getOrPut(action) { UUID.randomUUID().toString() }

    /** Runs a change with its key and keeps the key only while the outcome is unknown. */
    suspend fun <T> run(action: String, call: suspend (key: String) -> AdminActionResult<T>): AdminActionResult<T> {
        val result = call(keyFor(action)).asChange()
        if (!(result is AdminActionResult.Failure && result.kind == FailureKind.UNCERTAIN)) keys.remove(action)
        return result
    }

    companion object {
        const val HEADER = "Idempotency-Key"
    }
}
