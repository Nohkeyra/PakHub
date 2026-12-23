package com.example.data.repository

import com.google.firebase.FirebaseNetworkException
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException

/** Why a server call failed, in terms the person using the app can act on. */
enum class FailureKind {
    /** The phone never reached the server, so nothing was sent. */
    OFFLINE,

    /** A read got no answer in time. Repeating it is harmless. */
    NO_ANSWER,

    /**
     * A change got no answer in time. The server may have done it already, so the person checks
     * the order before pressing again. Set with [AdminActionResult.Failure.asChange].
     */
    UNCERTAIN,
    SIGNED_OUT,

    /** The order moved on since the screen was drawn (409, 410). */
    CONFLICT,
    NOT_FOUND,

    /** The server refused the request as it was sent (other 4xx). */
    REJECTED,

    /** The server itself failed (5xx), or answered with something unreadable. */
    SERVER,
    ;

    companion object {
        fun forHttp(code: Int?): FailureKind = when (code) {
            null -> NO_ANSWER
            401, 403 -> SIGNED_OUT
            404 -> NOT_FOUND
            409, 410, 412 -> CONFLICT
            in 400..499 -> if (code == 429) SERVER else REJECTED
            else -> SERVER
        }
    }
}

/**
 * Turns an exception from a call into a failure. A timeout while connecting means nothing was
 * sent; any other break after connecting may have reached the server.
 */
fun failureOf(e: Exception): AdminActionResult.Failure {
    val kind = when (e) {
        is UnknownHostException, is ConnectException, is NoRouteToHostException,
        is SSLHandshakeException, is FirebaseNetworkException,
        -> FailureKind.OFFLINE
        is SocketTimeoutException ->
            if (e.message.orEmpty().contains("connect", ignoreCase = true)) FailureKind.OFFLINE else FailureKind.NO_ANSWER
        is IOException -> FailureKind.NO_ANSWER
        // An unreadable answer still came from the server, which may have done the work.
        else -> FailureKind.NO_ANSWER
    }
    return AdminActionResult.Failure(e.javaClass.simpleName + ": " + e.message.orEmpty(), kind = kind)
}

/** For a call that changes something: no answer means it may already be done. */
fun AdminActionResult.Failure.asChange(): AdminActionResult.Failure =
    if (kind == FailureKind.NO_ANSWER) copy(kind = FailureKind.UNCERTAIN) else this

/** [asChange] for any result. */
fun <T> AdminActionResult<T>.asChange(): AdminActionResult<T> =
    if (this is AdminActionResult.Failure) asChange() else this
