package com.example.data.local

import android.content.Context
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi

/**
 * What was typed for one date and is not known to be on the server.
 * [base] is the note as it stood when the typing began: empty for none, null when it was not known.
 */
@JsonClass(generateAdapter = true)
data class NoteDraft(val text: String, val base: String?)

/** The drafts of one person, by date. */
@JsonClass(generateAdapter = true)
data class SavedNotes(val drafts: Map<String, NoteDraft>)

interface NoteDraftStore {
    fun load(uid: String): SavedNotes
    fun save(uid: String, notes: SavedNotes)
}

class PreferencesNoteDraftStore(context: Context, moshi: Moshi) : NoteDraftStore {

    private val preferences = context.applicationContext.getSharedPreferences("wawasan_note_drafts", Context.MODE_PRIVATE)
    private val adapter = moshi.adapter(SavedNotes::class.java)

    override fun load(uid: String): SavedNotes =
        preferences.getString(uid, null)?.let { json -> runCatching { adapter.fromJson(json) }.getOrNull() } ?: SavedNotes(emptyMap())

    override fun save(uid: String, notes: SavedNotes) {
        preferences.edit().apply { if (notes.drafts.isEmpty()) remove(uid) else putString(uid, adapter.toJson(notes)) }.apply()
    }
}
