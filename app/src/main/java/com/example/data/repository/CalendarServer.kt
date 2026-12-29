package com.example.data.repository

import com.example.data.remote.CalendarNoteDto
import com.example.data.remote.CalendarNoteInputDto
import com.example.data.remote.OperationsApi
import com.example.data.remote.SessionCountDto
import com.example.domain.calendar.CalendarMonth

/**
 * What the calendar asks of the server. A note is replaced whole. The server refuses a change of a note
 * that is not the version the app read, with [FailureKind.CONFLICT].
 */
interface CalendarServer {
    suspend fun sessions(month: CalendarMonth): AdminActionResult<Map<String, Map<String, SessionCountDto>>>
    suspend fun notes(month: CalendarMonth): AdminActionResult<List<CalendarNoteDto>>
    suspend fun saveNote(date: String, text: String, seen: CalendarNoteDto?): AdminActionResult<Unit>
    suspend fun deleteNote(seen: CalendarNoteDto): AdminActionResult<Unit>
}

class RemoteCalendarServer(private val api: OperationsApi, private val caller: AuthedCaller) : CalendarServer {

    override suspend fun sessions(month: CalendarMonth) =
        caller.callPublic { api.calendarSessions(month.dateKey(1), month.dateKey(month.dayCount)) }.map { it.sessions }

    override suspend fun notes(month: CalendarMonth) = caller.call { api.calendarNotes(month.key, it) }.map { it.notes }

    override suspend fun saveNote(date: String, text: String, seen: CalendarNoteDto?) =
        caller.call { api.saveCalendarNote(CalendarNoteInputDto(date, text, seen?.updatedAt), it) }.map { }

    // A note from before versions has none to compare.
    override suspend fun deleteNote(seen: CalendarNoteDto) =
        caller.call { api.deleteCalendarNote(seen.id, it, seen.updatedAt.ifEmpty { null }) }.map { }

    private fun <T, R> AdminActionResult<T>.map(change: (T) -> R): AdminActionResult<R> = when (this) {
        is AdminActionResult.Success -> AdminActionResult.Success(change(value))
        is AdminActionResult.Failure -> this
    }
}
