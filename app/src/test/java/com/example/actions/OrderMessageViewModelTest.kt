package com.example.actions

import com.example.R
import com.example.core.designsystem.failureTextRes
import com.example.data.remote.MessageRecipientDto
import com.example.data.remote.NewOrderMessageDto
import com.example.data.remote.OrderMessageDto
import com.example.data.remote.OrderMessagesDto
import com.example.data.remote.SentOrderMessageDto
import com.example.data.repository.AdminActionResult
import com.example.data.repository.OrderMessageDrafts
import com.example.data.repository.failureOf
import com.example.ui.OrderMessageViewModel
import java.net.SocketTimeoutException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** A message to a customer: nothing is lost, and nothing reaches the customer twice. */
@OptIn(ExperimentalCoroutinesApi::class)
class OrderMessageViewModelTest {

    private val drafts = OrderMessageDrafts()
    private val posted = mutableListOf<NewOrderMessageDto>()
    private var answer: suspend (NewOrderMessageDto) -> AdminActionResult<SentOrderMessageDto> = { accepted(it) }

    private fun accepted(message: NewOrderMessageDto) =
        AdminActionResult.Success(SentOrderMessageDto(OrderMessageDto("o1_${message.idempotencyKey}", message.text, "", "sent")))

    private fun page(orderId: String = "o1") = OrderMessageViewModel(
        orderId, drafts,
        fetch = { AdminActionResult.Success(OrderMessagesDto(MessageRecipientDto("Ahmad", "", hasAppAccount = true))) },
        post = { posted += it; answer(it) },
    )

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `after no answer the same words go out with the same key, also when the page was left`() {
        val first = page()
        first.write("Esok pukul 10")
        first.check()
        answer = { failureOf(SocketTimeoutException("timeout")) }
        first.send()
        assertTrue(first.state.value.isUncertain)
        answer = { AdminActionResult.Failure("HTTP 502", 502) }
        first.send()
        assertTrue("the server may have stopped after sending", first.state.value.isUncertain)

        val second = page()
        assertEquals("Esok pukul 10", second.state.value.text)
        answer = { accepted(it) }
        second.check()
        second.send()
        assertEquals(1, posted.map { it.idempotencyKey }.toSet().size)
        assertEquals(3, posted.size)
        assertEquals("", second.state.value.text)
        assertEquals("sent", second.state.value.sent?.notification)

        second.write("Esok pukul 10")
        second.send()
        assertNotEquals("written once more it is another message", posted[2].idempotencyKey, posted[3].idempotencyKey)
        assertEquals(2, second.state.value.messages.size)
    }

    @Test
    fun `two presses send once`() {
        val model = page()
        val waiting = CompletableDeferred<Unit>()
        answer = { waiting.await(); accepted(it) }
        model.write("Esok pukul 10")
        model.send()
        model.send()
        waiting.complete(Unit)
        assertEquals(1, posted.size)
        assertFalse(model.state.value.isSending)
    }

    @Test
    fun `the words stay as they were typed, up to the limit of the server`() {
        val model = page()
        model.write("   ")
        model.check()
        assertFalse("only spaces is nothing to send", model.state.value.isChecking)
        model.write(" *Terima kasih*\n <b>Noh</b> ")
        assertEquals(" *Terima kasih*\n <b>Noh</b> ", model.state.value.text)
        model.write("a".repeat(499) + "😀")
        assertEquals("a picture is not cut in half", 499, model.state.value.text.length)
        assertEquals("", page("o2").state.value.text)
    }

    @Test
    fun `a refusal says why, and an order without an account offers another way`() {
        val model = page()
        model.write("Esok pukul 10")
        model.check()
        answer = { AdminActionResult.Failure("Too many", 429, code = "TOO_MANY_MESSAGES") }
        model.send()
        assertFalse(model.state.value.isUncertain)
        assertEquals(R.string.message_too_many, failureTextRes(model.state.value.sendFailure!!))
        answer = { AdminActionResult.Failure("No account", 409, code = "NO_APP_ACCOUNT") }
        model.send()
        assertEquals(false, model.state.value.recipient?.hasAppAccount)
        assertFalse(model.state.value.isChecking)
        assertNull(model.state.value.sendFailure)
        assertEquals("the words can still be copied to WhatsApp", "Esok pukul 10", model.state.value.text)
    }
}
