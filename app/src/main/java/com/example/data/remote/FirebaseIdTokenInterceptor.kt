package com.example.data.remote

import okhttp3.Interceptor
import okhttp3.Response

/**
 * OkHttp interceptor ready to attach Firebase ID tokens as Bearer credentials
 * once the existing Express backend authentication header contract is confirmed.
 */
class FirebaseIdTokenInterceptor(
    private val tokenProvider: AuthTokenProvider,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val token = tokenProvider.currentIdTokenOrNull()
        val request = if (!token.isNullOrBlank()) {
            original.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            original
        }
        return chain.proceed(request)
    }
}
