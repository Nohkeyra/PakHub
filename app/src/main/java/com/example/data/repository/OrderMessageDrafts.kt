package com.example.data.repository

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Words to a customer that are not sent yet, per order, while the app runs: leaving the page loses nothing.
 * The key stays with the words, so sending them again after a lost answer cannot reach the customer twice.
 */
class OrderMessageDrafts {
    class Draft(val text: String, val key: String = UUID.randomUUID().toString())

    private val drafts = ConcurrentHashMap<String, Draft>()

    fun of(orderId: String): Draft = drafts.getOrPut(orderId) { Draft("") }

    fun write(orderId: String, text: String) {
        if (text != of(orderId).text) drafts[orderId] = Draft(text)
    }

    /** The words went out: the same words written once more are another message. */
    fun clear(orderId: String) {
        drafts.remove(orderId)
    }
}
