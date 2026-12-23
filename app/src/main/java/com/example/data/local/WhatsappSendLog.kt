package com.example.data.local

import android.content.Context

/**
 * Remembers WhatsApp invoice sends on this phone. The server keeps no record of them and does not
 * drop a repeat, so the app warns before an invoice goes out a second time: after a send that
 * worked, and after one that got no answer and may have reached the client.
 */
object WhatsappSendLog {

    enum class State { SENT, UNCERTAIN }

    data class Mark(val state: State, val atMillis: Long)

    /** Marks a send as started. If the app is stopped before the answer, it reads as uncertain. */
    fun starting(context: Context, orderId: String): Mark? {
        val previous = lastFor(context, orderId)
        write(context, orderId, SENDING, System.currentTimeMillis())
        return previous
    }

    /** [sent] true: the server confirmed. Null: no answer. False: clearly not sent. */
    fun finished(context: Context, orderId: String, sent: Boolean?, previous: Mark?) {
        when (sent) {
            true -> write(context, orderId, State.SENT.name, System.currentTimeMillis())
            null -> write(context, orderId, State.UNCERTAIN.name, System.currentTimeMillis())
            false -> if (previous == null) {
                preferences(context).edit().remove(orderId).apply()
            } else {
                write(context, orderId, previous.state.name, previous.atMillis)
            }
        }
    }

    fun lastFor(context: Context, orderId: String): Mark? {
        val raw = preferences(context).getString(orderId, null) ?: return null
        val state = raw.substringBefore('|')
        val at = raw.substringAfter('|').toLongOrNull() ?: return null
        if (System.currentTimeMillis() - at > KEEP_MS) return null
        return when (state) {
            State.SENT.name -> Mark(State.SENT, at)
            State.UNCERTAIN.name, SENDING -> Mark(State.UNCERTAIN, at)
            else -> null
        }
    }

    private fun write(context: Context, orderId: String, state: String, at: Long) {
        preferences(context).edit().putString(orderId, "$state|$at").apply()
    }

    private fun preferences(context: Context) =
        context.applicationContext.getSharedPreferences("whatsapp_sends", Context.MODE_PRIVATE)

    private const val SENDING = "SENDING"
    private const val KEEP_MS = 7L * 24 * 60 * 60 * 1000
}
