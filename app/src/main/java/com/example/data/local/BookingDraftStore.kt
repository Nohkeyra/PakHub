package com.example.data.local

import android.content.Context
import com.example.data.remote.CreateOrderRequestDto
import com.example.domain.booking.BookingDraft
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi

/**
 * [unconfirmedRequest] is a request whose answer never arrived. It is kept exactly as sent,
 * so sending it again with the same key cannot create a second order.
 */
@JsonClass(generateAdapter = true)
data class SavedBooking(
    val step: Int,
    val draft: BookingDraft,
    val idempotencyKey: String,
    val unconfirmedRequest: CreateOrderRequestDto? = null,
)

interface BookingDraftStore {
    fun load(uid: String): SavedBooking?
    fun save(uid: String, booking: SavedBooking)
    fun clear(uid: String)
}

class PreferencesBookingDraftStore(context: Context, moshi: Moshi) : BookingDraftStore {

    private val preferences =
        context.applicationContext.getSharedPreferences("wawasan_booking_draft", Context.MODE_PRIVATE)
    private val adapter = moshi.adapter(SavedBooking::class.java)

    override fun load(uid: String): SavedBooking? =
        preferences.getString(uid, null)?.let { json -> runCatching { adapter.fromJson(json) }.getOrNull() }

    override fun save(uid: String, booking: SavedBooking) {
        preferences.edit().putString(uid, adapter.toJson(booking)).apply()
    }

    override fun clear(uid: String) {
        preferences.edit().remove(uid).apply()
    }
}
