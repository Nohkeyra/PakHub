package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.designsystem.DONE_MILLIS
import com.example.data.local.NoteDraft
import com.example.data.local.NoteDraftStore
import com.example.data.local.SavedNotes
import com.example.data.remote.CalendarNoteDto
import com.example.data.remote.SessionCountDto
import com.example.data.repository.AdminActionResult
import com.example.data.repository.CalendarServer
import com.example.data.repository.FailureKind
import com.example.data.repository.asChange
import com.example.domain.calendar.CalendarMonth
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CalendarUiState(
    val month: CalendarMonth = CalendarMonth.of(CalendarMonth.todayKey()),
    val selectedDate: String = CalendarMonth.todayKey(),
    val sessions: Map<String, Map<String, SessionCountDto>> = emptyMap(),
    /** Null until the server has answered. */
    val notes: List<CalendarNoteDto>? = null,
    val isLoading: Boolean = false,
    val error: AdminActionResult.Failure? = null,
    /** The notes of the month could not be read. */
    val notesError: AdminActionResult.Failure? = null,
    /** What was typed and is not known to be on the server, by date. */
    val drafts: Map<String, NoteDraft> = emptyMap(),
    /** The date whose note is being saved or deleted. */
    val busyDate: String? = null,
    /** Set for a moment after the server has confirmed the change. */
    val done: NoteDone? = null,
    /** Why the last change of a date did not succeed. It stays until that date is tried again. */
    val failures: Map<String, AdminActionResult.Failure> = emptyMap(),
    val conflict: NoteConflict? = null,
)

enum class NoteChange { SAVED, DELETED }

data class NoteDone(val date: String, val change: NoteChange)

/** Someone else changed the note while [mine] was being written. The person decides which one stays. */
data class NoteConflict(val date: String, val theirs: String, val mine: String)

/**
 * The server replaces a note whole and keeps no older one. So nothing is written over a note this
 * person has not seen, and what they typed stays on the phone until the server is known to have it.
 * The note is read just before writing, and the server refuses the write if it changed in between.
 */
class CalendarViewModel(
    private val uid: String,
    /** Notes are kept for the restaurant. Customers are not shown any, as in Pu. */
    private val isAdmin: Boolean,
    private val server: CalendarServer,
    private val draftStore: NoteDraftStore,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    /** The server keeps one note per person and day; all admins share theirs. */
    private val owner = if (isAdmin) "admin" else uid

    private val _state = MutableStateFlow(CalendarUiState(drafts = draftStore.load(uid).drafts))
    val state: StateFlow<CalendarUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var loadedAt = 0L

    /** Rises with every newer list, so that an answer which comes late does not bring back an older one. */
    private var listVersion = 0

    init {
        load()
    }

    fun ownNoteId(date: String) = "${owner}_$date"

    fun changeMonth(offset: Int) {
        val month = _state.value.month.plus(offset)
        val today = CalendarMonth.todayKey()
        _state.update {
            it.copy(
                month = month,
                selectedDate = if (CalendarMonth.of(today) == month) today else month.dateKey(1),
                sessions = emptyMap(),
                notes = null,
                notesError = null,
            )
        }
        load()
    }

    fun select(date: String) = _state.update { it.copy(selectedDate = date) }

    /** Back on the page. The server allows few requests, so a list that is still fresh is not asked for again. */
    fun refresh() {
        if (loadJob?.isActive != true && now() - loadedAt > FRESH_MILLIS) load()
    }

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val month = _state.value.month
            val version = listVersion
            _state.update { it.copy(isLoading = true, error = null, notesError = null) }
            val sessions = server.sessions(month)
            val notes = if (isAdmin) server.notes(month) else null
            if (notes is AdminActionResult.Success && version == listVersion) showNotes(month, notes.value)
            if ((notes ?: sessions) is AdminActionResult.Success) loadedAt = now()
            _state.update {
                it.copy(
                    isLoading = false,
                    sessions = (sessions as? AdminActionResult.Success)?.value ?: it.sessions,
                    error = sessions as? AdminActionResult.Failure,
                    notesError = notes as? AdminActionResult.Failure,
                )
            }
        }
    }

    fun edit(text: String) {
        val date = _state.value.selectedDate
        val own = ownText(date)
        val base = _state.value.drafts[date].let { if (it != null) it.base else own }
        setDraft(date, NoteDraft(text, base).takeUnless { text.trim() == own?.trim() })
    }

    /** Takes back what was typed. */
    fun discard() = _state.value.selectedDate.let { date ->
        setDraft(date, null)
        _state.update { it.copy(failures = it.failures - date) }
    }

    fun save() {
        val date = _state.value.selectedDate
        val draft = _state.value.drafts[date] ?: return
        val text = draft.text.trim()
        if (text.isEmpty()) return
        change(date) {
            val seen = when (val newest = newest(date)) {
                is AdminActionResult.Failure -> return@change failed(date, newest)
                is AdminActionResult.Success -> newest.value.firstOrNull { it.id == ownNoteId(date) }
            }
            val theirs = seen?.note?.trim()
            // An earlier try whose answer was lost.
            if (theirs == text) return@change saved(date, text)
            if (theirs != null && theirs != draft.base?.trim()) return@change ask(date, theirs, text)
            val result = server.saveNote(date, text, seen)
            // It changed between the reading and the writing.
            if (result is AdminActionResult.Failure && result.kind == FailureKind.CONFLICT) {
                val now = (newest(date) as? AdminActionResult.Success)?.value?.textOf(ownNoteId(date))
                return@change when (now) {
                    null -> failed(date, result)
                    text -> saved(date, text)
                    else -> ask(date, now, text)
                }
            }
            val isSaved = result is AdminActionResult.Success || result.mayBeDone && isOnServer(date) { it.textOf(ownNoteId(date)) == text }
            if (isSaved) saved(date, text) else failed(date, result as AdminActionResult.Failure)
        }
    }

    /** [note] as the person read it before confirming. */
    fun delete(note: CalendarNoteDto) = change(note.date) {
        val seen = when (val newest = newest(note.date)) {
            is AdminActionResult.Failure -> return@change failed(note.date, newest)
            is AdminActionResult.Success -> newest.value.firstOrNull { it.id == note.id } ?: return@change deleted(note)
        }
        if (seen.note.trim() != note.note.trim()) {
            return@change failed(note.date, AdminActionResult.Failure("changed", kind = FailureKind.CONFLICT))
        }
        val result = server.deleteNote(seen)
        val isGone = result is AdminActionResult.Success ||
            (result as AdminActionResult.Failure).kind == FailureKind.NOT_FOUND ||
            result.mayBeDone && isOnServer(note.date) { it.textOf(note.id) == null }
        if (isGone) deleted(note) else failed(note.date, result as AdminActionResult.Failure)
    }

    /** The own words replace the ones just shown. If they changed again meanwhile, the question comes again. */
    fun replaceTheirs(conflict: NoteConflict) {
        _state.update { it.copy(conflict = null, selectedDate = conflict.date) }
        setDraft(conflict.date, NoteDraft(conflict.mine, conflict.theirs))
        save()
    }

    fun keepTheirs(conflict: NoteConflict) {
        _state.update { it.copy(conflict = null) }
        setDraft(conflict.date, null)
    }

    /** Neither: what was typed stays a draft. */
    fun closeConflict() = _state.update { it.copy(conflict = null) }

    private fun ask(date: String, theirs: String, mine: String) =
        _state.update { it.copy(conflict = NoteConflict(date, theirs, mine)) }

    private fun change(date: String, work: suspend () -> Unit) {
        if (_state.value.busyDate != null) return
        _state.update { it.copy(busyDate = date, done = null, failures = it.failures - date) }
        viewModelScope.launch {
            work()
            _state.update { it.copy(busyDate = null) }
            if (_state.value.done != null) {
                delay(DONE_MILLIS)
                _state.update { if (it.busyDate == null) it.copy(done = null) else it }
            }
        }
    }

    private suspend fun newest(date: String): AdminActionResult<List<CalendarNoteDto>> {
        val month = CalendarMonth.of(date)
        return server.notes(month).also { if (it is AdminActionResult.Success) showNotes(month, it.value) }
    }

    private suspend fun isOnServer(date: String, check: (List<CalendarNoteDto>) -> Boolean): Boolean =
        (newest(date) as? AdminActionResult.Success)?.let { check(it.value) } == true

    private fun saved(date: String, text: String) {
        val id = ownNoteId(date)
        changeList(date) { notes -> notes.filter { it.id != id } + CalendarNoteDto(id, date, note = text) }
        val draft = _state.value.drafts[date]
        // Words typed while the note was on its way are still to be saved, on top of this one.
        if (draft != null) setDraft(date, draft.copy(base = text).takeUnless { it.text.trim() == text })
        _state.update { it.copy(done = NoteDone(date, NoteChange.SAVED)) }
    }

    private fun deleted(note: CalendarNoteDto) {
        changeList(note.date) { notes -> notes.filter { it.id != note.id } }
        _state.update { it.copy(done = NoteDone(note.date, NoteChange.DELETED)) }
    }

    private fun failed(date: String, failure: AdminActionResult.Failure) =
        _state.update { it.copy(failures = it.failures + (date to failure.asChange())) }

    private fun changeList(date: String, change: (List<CalendarNoteDto>) -> List<CalendarNoteDto>) {
        val state = _state.value
        if (state.month == CalendarMonth.of(date)) showNotes(state.month, change(state.notes.orEmpty()))
    }

    private fun showNotes(month: CalendarMonth, notes: List<CalendarNoteDto>) {
        // A draft that is on the server after all is not a draft any more.
        _state.value.drafts.filter { (date, draft) -> CalendarMonth.of(date) == month && notes.textOf(ownNoteId(date)) == draft.text.trim() }
            .keys.forEach { setDraft(it, null) }
        if (_state.value.month != month) return
        listVersion++
        _state.update { it.copy(notes = notes, notesError = null) }
    }

    private fun setDraft(date: String, draft: NoteDraft?) {
        val isEmpty = draft == null || draft.text.isBlank() && draft.base.isNullOrBlank()
        _state.update { it.copy(drafts = if (isEmpty) it.drafts - date else it.drafts + (date to draft!!)) }
        draftStore.save(uid, SavedNotes(_state.value.drafts))
    }

    /** Null while the notes of the month are not known, empty when there is none. */
    private fun ownText(date: String): String? = _state.value.notes?.let { it.textOf(ownNoteId(date)).orEmpty() }

    private fun List<CalendarNoteDto>.textOf(id: String): String? = firstOrNull { it.id == id }?.note?.trim()

    /** No answer, or a server that broke off: the change may have been made all the same. */
    private val AdminActionResult<*>.mayBeDone: Boolean
        get() = this is AdminActionResult.Failure && httpCode != 429 && (kind == FailureKind.NO_ANSWER || kind == FailureKind.SERVER)

    private companion object {
        const val FRESH_MILLIS = 2 * 60_000L
    }
}
