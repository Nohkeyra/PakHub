package com.example.calendar

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.NoteDraft
import com.example.data.local.NoteDraftStore
import com.example.data.local.PreferencesNoteDraftStore
import com.example.data.local.SavedNotes
import com.example.data.remote.CalendarNoteDto
import com.example.data.remote.CalendarNoteInputAdapter
import com.example.data.remote.CalendarNoteInputDto
import com.example.data.repository.AdminActionResult
import com.example.data.repository.CalendarServer
import com.example.data.repository.FailureKind
import com.example.data.repository.failureOf
import com.example.domain.calendar.CalendarMonth
import com.example.ui.CalendarViewModel
import com.example.ui.NoteChange
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** Notes when things go wrong: no network, the app closed, two phones at once, a server that answers late. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class CalendarNotesTest {

    private val dispatcher = StandardTestDispatcher()
    private val server = Server()
    private val phone = Drafts()
    private val otherPhone = Drafts()
    private var clock = 1_000_000L

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    /** Opens the calendar. Calling it again with the same [drafts] is the app closed and opened again. */
    private fun open(drafts: NoteDraftStore = phone, uid: String = "a") =
        CalendarViewModel(uid, isAdmin = true, server, drafts, now = { clock }).also { settle(); it.select(DATE) }

    private fun settle() = dispatcher.scheduler.runCurrent()

    private fun CalendarViewModel.write(text: String) = apply { edit(text); save(); settle() }

    private val CalendarViewModel.shown get() = state.value.let { it.drafts[DATE]?.text ?: it.notes?.firstOrNull { note -> note.date == DATE }?.note }

    private val CalendarViewModel.failure get() = state.value.failures[DATE]?.kind

    // The usual case

    @Test
    fun `a saved note is on the server and leaves no draft`() {
        val calendar = open().write("Meja")
        assertEquals("Meja", server.note)
        assertEquals(NoteChange.SAVED, calendar.state.value.done?.change)
        assertTrue(phone.saved.drafts.isEmpty())
        assertEquals("Meja", open().shown)
    }

    @Test
    fun `a customer has no notes here, so none are asked for`() {
        server.note = "Nota pejabat"
        val calendar = CalendarViewModel("u", isAdmin = false, server, phone, now = { clock }).also { settle() }
        assertEquals(0, server.requests)
        assertNull(calendar.state.value.notes)
        // Coming back a moment later asks nothing again.
        calendar.refresh()
        settle()
        assertEquals(1, server.sessionRequests)
    }

    // No network

    @Test
    fun `without a network the text stays and can be saved later`() {
        val calendar = open()
        server.isDown = true
        calendar.write("Meja")
        assertEquals(FailureKind.OFFLINE, calendar.failure)
        assertNull(calendar.state.value.done)
        assertEquals("Meja", calendar.shown)
        server.isDown = false
        calendar.save()
        settle()
        assertEquals("Meja", server.note)
        assertNull(calendar.failure)
    }

    @Test
    fun `typing before the notes were ever read does not replace an unseen note`() {
        server.note = "Nota pejabat"
        server.isDown = true
        val calendar = open()
        assertNull(calendar.state.value.notes)
        calendar.edit("Meja")
        server.isDown = false
        calendar.save()
        settle()
        assertEquals("Nota pejabat", server.note)
        assertEquals("Nota pejabat", calendar.state.value.conflict?.theirs)
    }

    // The app closed

    @Test
    fun `what was typed is there after the app was closed`() {
        open().edit("Meja belum simpan")
        val calendar = open()
        assertEquals("Meja belum simpan", calendar.shown)
        assertNull(server.note)
        assertEquals(DATE, calendar.state.value.drafts.keys.single())
    }

    @Test
    fun `the app closed while saving, and the note had arrived`() {
        server.holdsAnswers = CompletableDeferred()
        open().write("Meja")
        assertEquals("Meja", server.note)
        // The first app never hears the answer.
        server.holdsAnswers = null
        val calendar = open()
        assertTrue(calendar.state.value.drafts.isEmpty())
        assertEquals("Meja", calendar.shown)
    }

    @Test
    fun `another date does not take the text away`() {
        val calendar = open()
        calendar.edit("Meja")
        calendar.select(OTHER)
        assertNull(calendar.state.value.drafts[OTHER])
        calendar.changeMonth(1)
        settle()
        calendar.changeMonth(-1)
        settle()
        calendar.select(DATE)
        assertEquals("Meja", calendar.shown)
    }

    @Test
    fun `the phone keeps drafts apart for each person`() {
        val store = PreferencesNoteDraftStore(ApplicationProvider.getApplicationContext(), Moshi.Builder().build())
        val mine = SavedNotes(mapOf(DATE to NoteDraft("Meja \"besar\"\n2", null)))
        store.save("a", mine)
        assertEquals(mine, store.load("a"))
        assertTrue(store.load("b").drafts.isEmpty())
        store.save("a", SavedNotes(emptyMap()))
        assertTrue(store.load("a").drafts.isEmpty())
    }

    // Two phones

    @Test
    fun `two phones, and the second one is asked before it replaces`() {
        val first = open()
        val second = open(otherPhone, "b")
        first.write("Dari telefon satu")
        second.write("Dari telefon dua")
        assertEquals("Dari telefon satu", server.note)
        val conflict = second.state.value.conflict!!
        assertEquals("Dari telefon satu" to "Dari telefon dua", conflict.theirs to conflict.mine)

        // Closing the question loses nothing.
        second.closeConflict()
        assertEquals("Dari telefon dua", second.shown)

        second.replaceTheirs(conflict)
        settle()
        assertEquals("Dari telefon dua", server.note)
        assertNull(second.state.value.conflict)
    }

    @Test
    fun `the question comes again when the note changes during the question`() {
        val first = open()
        val second = open(otherPhone, "b")
        first.write("Satu")
        second.write("Dua")
        val conflict = second.state.value.conflict!!
        first.write("Satu, diubah")
        second.replaceTheirs(conflict)
        settle()
        assertEquals("Satu, diubah", server.note)
        assertEquals("Satu, diubah", second.state.value.conflict?.theirs)
    }

    @Test
    fun `the newest note can stay`() {
        val first = open()
        val second = open(otherPhone, "b")
        first.write("Satu")
        second.write("Dua")
        second.keepTheirs(second.state.value.conflict!!)
        assertEquals("Satu", server.note)
        assertEquals("Satu", second.shown)
        assertTrue(otherPhone.saved.drafts.isEmpty())
    }

    @Test
    fun `the question also comes after the app was closed`() {
        server.note = "Lama"
        open().edit("Lama dan baru")
        server.note = "Ditukar di web"
        val calendar = open()
        assertEquals("Lama dan baru", calendar.shown)
        calendar.save()
        settle()
        assertEquals("Ditukar di web", server.note)
        assertNotNull(calendar.state.value.conflict)
    }

    @Test
    fun `a note that changed meanwhile is not deleted unread`() {
        server.note = "Lama"
        val calendar = open()
        val read = calendar.state.value.notes!!.single()
        server.note = "Baru dan penting"
        calendar.delete(read)
        settle()
        assertEquals("Baru dan penting", server.note)
        assertEquals("Baru dan penting", calendar.shown)
        assertEquals(FailureKind.CONFLICT, calendar.failure)
        calendar.delete(calendar.state.value.notes!!.single())
        settle()
        assertNull(server.note)
        assertEquals(NoteChange.DELETED, calendar.state.value.done?.change)
    }

    @Test
    fun `coming back shows what the other phone wrote, without asking the server all the time`() {
        val calendar = open()
        server.note = "Dari web"
        val before = server.requests
        calendar.refresh()
        settle()
        assertEquals(before, server.requests)
        clock += 3 * 60_000
        calendar.refresh()
        settle()
        assertEquals("Dari web", calendar.shown)
    }

    // A server that answers late or not at all

    @Test
    fun `saved, but the answer was lost`() {
        val calendar = open()
        server.losesAnswers = true
        calendar.write("Meja")
        assertEquals("Meja", server.note)
        assertEquals(NoteChange.SAVED, calendar.state.value.done?.change)
        assertNull(calendar.failure)
        assertEquals(1, server.writes)
    }

    @Test
    fun `not saved and no answer, so it does not say saved`() {
        val calendar = open()
        server.losesRequests = true
        calendar.write("Meja")
        assertNull(calendar.state.value.done)
        assertEquals(FailureKind.UNCERTAIN, calendar.failure)
        assertEquals("Meja", calendar.shown)
        server.losesRequests = false
        // It arrives after all, long after the phone gave up. Saving again finds it and writes nothing.
        server.note = "Meja"
        calendar.save()
        settle()
        assertEquals(0, server.writes)
        assertEquals(NoteChange.SAVED, calendar.state.value.done?.change)
    }

    @Test
    fun `deleted, but the answer was lost`() {
        server.note = "Lama"
        val calendar = open()
        server.losesAnswers = true
        calendar.delete(calendar.state.value.notes!!.single())
        settle()
        assertNull(server.note)
        assertEquals(NoteChange.DELETED, calendar.state.value.done?.change)
    }

    @Test
    fun `words typed while saving are kept`() {
        val calendar = open()
        val gate = CompletableDeferred<Unit>()
        server.holdsAnswers = gate
        calendar.write("Meja")
        calendar.edit("Meja dan kerusi")
        gate.complete(Unit)
        settle()
        assertEquals("Meja", server.note)
        assertEquals("Meja dan kerusi", calendar.shown)
        // The first part is known to be the own one, so nothing is asked.
        server.holdsAnswers = null
        calendar.save()
        settle()
        assertNull(calendar.state.value.conflict)
        assertEquals("Meja dan kerusi", server.note)
    }

    @Test
    fun `an old list that arrives late does not hide the saved note`() {
        server.note = "Lama"
        val calendar = open()
        val gate = CompletableDeferred<Unit>()
        server.holdsNextList = gate
        calendar.load()
        settle()
        calendar.write("Baru")
        assertEquals("Baru", server.note)
        gate.complete(Unit)
        settle()
        assertEquals("Baru", calendar.shown)
        assertTrue(!calendar.state.value.isLoading)
    }

    @Test
    fun `a note that arrives between the reading and the writing is not written over`() {
        val calendar = open()
        server.arrivesBeforeWrite = "Pintu belakang"
        calendar.write("Meja")
        assertEquals("Pintu belakang", server.note)
        assertEquals("Pintu belakang", calendar.state.value.conflict?.theirs)
        assertEquals("Meja", calendar.state.value.conflict?.mine)
    }

    @Test
    fun `a first note says that it expects none`() {
        val moshi = Moshi.Builder().add(CalendarNoteInputAdapter).build()
        val json = moshi.adapter(CalendarNoteInputDto::class.java).toJson(CalendarNoteInputDto(DATE, "Meja", null))
        assertEquals("""{"date":"$DATE","note":"Meja","expectedUpdatedAt":null}""", json)
    }

    @Test
    fun `pressing twice sends once`() {
        val calendar = open()
        calendar.edit("Meja")
        calendar.save()
        calendar.save()
        settle()
        assertEquals(1, server.writes)
    }

    private class Drafts : NoteDraftStore {
        var saved = SavedNotes(emptyMap())
        override fun load(uid: String) = saved
        override fun save(uid: String, notes: SavedNotes) { saved = notes }
    }

    /** One note, as Pu's server keeps it: replaced whole, and only over the version the app read. */
    private class Server : CalendarServer {
        var note: String? = null
            set(value) { field = value; version++ }
        private var version = 0
        /** Another phone's note, which arrives after this one has read and before it writes. */
        var arrivesBeforeWrite: String? = null
        var requests = 0
        var sessionRequests = 0
        var writes = 0
        var isDown = false
        var losesAnswers = false
        var losesRequests = false
        var holdsAnswers: CompletableDeferred<Unit>? = null
        var holdsNextList: CompletableDeferred<Unit>? = null

        override suspend fun sessions(month: CalendarMonth): AdminActionResult<Map<String, Map<String, com.example.data.remote.SessionCountDto>>> {
            sessionRequests++
            return AdminActionResult.Success(emptyMap())
        }

        override suspend fun notes(month: CalendarMonth): AdminActionResult<List<CalendarNoteDto>> {
            requests++
            if (isDown) return failureOf(UnknownHostException("x"))
            val list = note?.takeIf { CalendarMonth.of(DATE) == month }?.let { listOf(CalendarNoteDto("admin_$DATE", DATE, "Admin", it, "v$version")) }.orEmpty()
            holdsNextList?.let { holdsNextList = null; it.await() }
            return AdminActionResult.Success(list)
        }

        override suspend fun saveNote(date: String, text: String, seen: CalendarNoteDto?) = write(text, seen?.updatedAt)

        override suspend fun deleteNote(seen: CalendarNoteDto) = write(null, seen.updatedAt)

        private suspend fun write(text: String?, expected: String?): AdminActionResult<Unit> {
            if (isDown) return failureOf(UnknownHostException("x"))
            if (losesRequests) return failureOf(SocketTimeoutException("timeout"))
            arrivesBeforeWrite?.let { arrivesBeforeWrite = null; note = it }
            if (expected != note?.let { "v$version" }) {
                return AdminActionResult.Failure("changed", httpCode = 409, kind = FailureKind.CONFLICT)
            }
            writes++
            note = text
            holdsAnswers?.await()
            return if (losesAnswers) failureOf(SocketTimeoutException("timeout")) else AdminActionResult.Success(Unit)
        }
    }

    private companion object {
        val OTHER = CalendarMonth.of(CalendarMonth.todayKey()).dateKey(16)

        /** In this month, which is the one the calendar opens on. */
        val DATE = CalendarMonth.of(CalendarMonth.todayKey()).dateKey(15)
    }
}
