package com.example.data.repository

import com.example.data.remote.CalendarNoteDto
import com.example.data.remote.CalendarNoteInputDto
import com.example.data.remote.OperationsApi
import com.example.data.remote.SessionCountDto
import com.example.domain.calendar.CalendarMonth

/** What the calendar asks of the server. A note is replaced whole, and the last one to arrive wins. */
interface CalendarServer {
    suspend fun sessions(month: CalendarMonth): AdminActionResult<Map<String, Map<String, SessionCountDto>>>
    suspend fun notes(month: CalendarMonth): AdminActionResult<List<CalendarNoteDto>>
    suspend fun saveNote(date: String, text: String): AdminActionResult<Unit>
    suspend fun deleteNote(id: String): AdminActionResult<Unit>
}

class RemoteCalendarServer(private val api: OperationsApi, private val caller: AuthedCaller) : CalendarServer {

    override suspend fun sessions(month: CalendarMonth) =
        caller.callPublic { api.calendarSessions(month.dateKey(1), month.dateKey(month.dayCount)) }.map { it.sessions }

    override suspend fun notes(month: CalendarMonth) = caller.call { api.calendarNotes(month.key, it) }.map { it.notes }

    override suspend fun saveNote(date: String, text: String) =
        caller.call { api.saveCalendarNote(CalendarNoteInputDto(date, text), it) }.map { }

    override suspend fun deleteNote(id: String) = caller.call { api.deleteCalendarNote(id, it) }.map { }

    private fun <T, R> AdminActionResult<T>.map(change: (T) -> R): AdminActionResult<R> = when (this) {
        is AdminActionResult.Success -> AdminActionResult.Success(change(value))
        is AdminActionResult.Failure -> this
    }
}
