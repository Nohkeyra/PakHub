package com.example.data.remote

import java.util.concurrent.atomic.AtomicReference

/**
 * Thread-safe provider supplying the latest Firebase ID token to OkHttp.
 * Call sites that require a guaranteed fresh token (e.g., `/api/admin/verify`)
 * should still pass the freshly fetched Bearer header explicitly.
 */
interface AuthTokenProvider {
    fun currentIdTokenOrNull(): String?
    fun updateToken(token: String?)
}

class InMemoryAuthTokenProvider : AuthTokenProvider {
    private val cachedToken = AtomicReference<String?>(null)

    override fun currentIdTokenOrNull(): String? = cachedToken.get()

    override fun updateToken(token: String?) {
        cachedToken.set(token?.takeIf { it.isNotBlank() })
    }
}
