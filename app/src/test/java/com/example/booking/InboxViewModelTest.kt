package com.example.booking

import com.example.data.remote.InboxDto
import com.example.data.remote.InboxMessageDto
import com.example.data.repository.AdminActionResult
import com.example.ui.InboxViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class InboxViewModelTest {

    private val news = InboxDto(listOf(InboxMessageDto("m1", "o1", "Diluluskan", unread = true)), unread = 1)
    private var answer: AdminActionResult<InboxDto> = AdminActionResult.Success(news)
    private val calls = mutableListOf<String>()
    private val model by lazy {
        InboxViewModel(fetch = { calls += it; answer }, sendRead = { calls += "read"; AdminActionResult.Success(Unit) })
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `looking at the first page counts the news, opening the list reads it`() {
        model.load("bm")
        assertEquals(1, model.state.value.unread)
        model.open("bm")
        assertEquals(0, model.state.value.unread)
        assertTrue("what was new keeps its mark", model.state.value.messages!!.single().unread)
        assertEquals(listOf("bm", "bm", "read"), calls)
    }

    @Test
    fun `without an answer the known messages stay and nothing is marked as read`() {
        answer = AdminActionResult.Failure("", 500)
        model.open("en")
        assertNull(model.state.value.messages)
        assertEquals(listOf("en"), calls)
        answer = AdminActionResult.Success(InboxDto())
        model.open("en")
        assertNull(model.state.value.failure)
        answer = AdminActionResult.Failure("", 500)
        model.open("en")
        assertEquals(emptyList<InboxMessageDto>(), model.state.value.messages)
        assertEquals(listOf("en", "en", "en"), calls)
    }
}
