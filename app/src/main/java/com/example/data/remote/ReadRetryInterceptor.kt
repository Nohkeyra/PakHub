package com.example.data.remote

import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import java.io.InterruptedIOException

/**
 * The client is built with `retryOnConnectionFailure(false)`, because OkHttp would otherwise send
 * a POST or PATCH a second time by itself when a connection breaks after the request went out,
 * and a WhatsApp invoice would reach the client twice. Reads lose that silent retry too, so this
 * gives a plain GET one more try after a broken connection (not after a timeout). Reserving an
 * invoice number is a GET on the server that uses a number up, so it is never repeated.
 */
class ReadRetryInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val repeatable = request.method == "GET" && !request.url.encodedPath.endsWith(RESERVES_NUMBER)
        if (!repeatable) return chain.proceed(request)
        return try {
            chain.proceed(request)
        } catch (e: IOException) {
            if (e is InterruptedIOException || chain.call().isCanceled()) throw e
            chain.proceed(request)
        }
    }

    private companion object {
        const val RESERVES_NUMBER = "/next-invoice-number"
    }
}
