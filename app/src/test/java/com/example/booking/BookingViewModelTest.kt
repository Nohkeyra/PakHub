package com.example.booking

import com.example.R
import com.example.data.local.BookingDraftStore
import com.example.data.local.SavedBooking
import com.example.data.remote.CreateOrderRequestDto
import com.example.data.remote.LocationSuggestionDto
import com.example.data.repository.AdminActionResult
import com.example.data.repository.BookingRepository
import com.example.data.repository.MenuLoad
import com.example.data.repository.SubmitOrderResult
import com.example.domain.booking.BookingEventType
import com.example.domain.booking.BookingField
import com.example.domain.booking.BookingMeal
import com.example.domain.booking.BookingPolicy
import com.example.domain.booking.MenuDish
import com.example.ui.BookingUiState
import com.example.ui.BookingViewModel
import com.example.ui.QuotationEmailStatus
import com.example.domain.model.UserProfileRecord
import com.example.domain.booking.withCompany
import com.example.domain.billing.FinanceAnswer
import com.example.domain.billing.FinanceOffice
import com.example.ui.SubmitError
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

@OptIn(ExperimentalCoroutinesApi::class)
class BookingViewModelTest {

    private val nasi = MenuDish("nasi", nameBm = "Nasi Lemak", category = "breakfast")
    private val ayam = MenuDish("ayam", nameBm = "Ayam", category = "lunch")
    private val repository = FakeRepository(listOf(nasi, ayam))
    private val store = FakeStore()
    private var keys = 0

    private fun viewModel(uid: String = "uid") = BookingViewModel(
        uid = uid,
        repository = repository,
        draftStore = store,
        now = { BookingPolicy.eventMillis("2026-12-22", "12:00")!! },
        newKey = { "key-${++keys}" },
    )

    private fun BookingViewModel.fill() = edit {
        it.copy(
            eventType = BookingEventType.PRIVATE,
            meals = listOf(BookingMeal.LUNCH),
            name = "Ali",
            phone = "0123456789",
            email = "ali@example.com",
            date = "2026-12-24",
            location = "Putrajaya",
        )
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `next stays on the step until its fields are right`() {
        val model = viewModel()
        model.next()
        assertEquals(1, model.state.value.step)
        assertEquals(2, model.state.value.issues.size)
        model.fill()
        assertTrue(model.state.value.issues.isEmpty())
        model.next()
        assertEquals(BookingUiState.MENU_STEP, model.state.value.step)
    }

    @Test
    fun `an unanswered order is repeated with the same request and key`() {
        val model = viewModel()
        model.fill()
        repository.answers += SubmitOrderResult.Unconfirmed("timeout")
        model.submit("bm")
        assertTrue(model.state.value.hasUnconfirmedRequest)

        model.edit { it.copy(name = "Someone else") }
        assertEquals("Ali", model.state.value.draft.name)

        // The app was closed and opened again.
        val reopened = viewModel()
        assertTrue(reopened.state.value.hasUnconfirmedRequest)
        repository.answers += SubmitOrderResult.Success("order1", "QT0001")
        reopened.submit("en")

        assertEquals(2, repository.sent.size)
        assertEquals(repository.sent[0], repository.sent[1])
        assertEquals("QT0001", reopened.state.value.confirmation?.reference)
        assertEquals(QuotationEmailStatus.SENT, reopened.state.value.confirmation?.emailStatus)
        assertNull(store.saved["uid"])
    }

    @Test
    fun `a rejected order can be edited and sent again`() {
        val model = viewModel()
        model.fill()
        repository.answers += SubmitOrderResult.Rejected("Too late", 400)
        model.submit("bm")
        assertEquals(SubmitError(R.string.booking_error_refused), model.state.value.submitError)
        assertFalse(model.state.value.hasUnconfirmedRequest)
        model.edit { it.copy(name = "Abu") }
        assertEquals("Abu", model.state.value.draft.name)
    }

    @Test
    fun `a refusal is said in the customer's language`() {
        fun said(message: String, lang: String, code: Int = 400) =
            BookingViewModel.submitErrorOf(SubmitOrderResult.Rejected(message, code), lang)
        val malay = "Minimum tempahan bufet ialah 20 pax."
        val english = "Minimum buffet order is 20 pax."
        assertEquals(malay, said(malay, "bm").said)
        assertEquals(english, said(english, "en").said)
        assertNull(said(english, "bm").said)
        assertNull(said(malay, "en").said)
        assertEquals(SubmitError(R.string.booking_error_too_many), said("Too many order submissions.", "bm", 429))
        assertEquals(SubmitError(R.string.error_signed_out), said("Customer verification failed.", "bm", 401))
    }

    @Test
    fun `next counts every time it is held up, so the form shows the problem again`() {
        val model = viewModel()
        model.next()
        model.next()
        assertEquals(2, model.state.value.problemCount)
        assertEquals(BookingField.EVENT_TYPE, model.state.value.issues.keys.min())
    }

    @Test
    fun `a sent office order leaves its billing address in the profile and asks its finance office`() {
        val model = viewModel()
        model.fill()
        model.edit { it.copy(eventType = BookingEventType.OFFICE, company = "Contoh Sdn Bhd", billingAddress = "KL", financeEmail = " Kewangan@Example.com ") }
        repository.answers += SubmitOrderResult.Success("order1", "QT0001")
        model.submit("bm")
        assertEquals(listOf("Contoh Sdn Bhd" to "KL"), repository.remembered)
        assertEquals(listOf("kewangan@example.com" to "Contoh Sdn Bhd"), repository.asked)
    }

    @Test
    fun `a saved finance office is shown, never asked again, and only for its own company`() {
        val office = FinanceOffice("Contoh Sdn Bhd", "kewangan@example.com", FinanceAnswer.ACCEPTED)
        val model = viewModel()
        model.prefill(UserProfileRecord("uid", company = "Contoh Sdn Bhd", financeOffice = office), "", "")
        model.edit { it.copy(eventType = BookingEventType.OFFICE, financeEmail = "lain@example.com") }
        assertEquals("kewangan@example.com", model.state.value.invoiceTo())
        assertEquals("", model.state.value.financeEmailToAsk())
        model.edit { it.withCompany("Lain Sdn Bhd") }
        assertEquals("", model.state.value.invoiceTo())
        assertEquals("", model.state.value.financeEmailToAsk())

        model.prefill(UserProfileRecord("uid", company = "Contoh Sdn Bhd", financeOffice = office.copy(answer = FinanceAnswer.WAITING)), "", "")
        model.edit { it.withCompany("Contoh Sdn Bhd") }
        assertEquals("no invoice goes there before the office accepts", "", model.state.value.invoiceTo())
    }

    @Test
    fun `a rate limit does not release an unconfirmed order`() {
        val model = viewModel()
        model.fill()
        repository.answers += SubmitOrderResult.Unconfirmed("timeout")
        model.submit("bm")
        repository.answers += SubmitOrderResult.Rejected("Too many requests", 429)
        model.submit("bm")
        assertTrue(model.state.value.hasUnconfirmedRequest)
    }

    @Test
    fun `an order that never left can be edited, but does not release an unconfirmed one`() {
        val model = viewModel()
        model.fill()
        repository.answers += SubmitOrderResult.Rejected("", 0)
        model.submit("bm")
        assertEquals(SubmitError(R.string.booking_submit_failed), model.state.value.submitError)
        assertFalse(model.state.value.hasUnconfirmedRequest)
        repository.answers += SubmitOrderResult.Unconfirmed("timeout")
        model.submit("bm")
        repository.answers += SubmitOrderResult.Rejected("", 0)
        model.submit("bm")
        assertTrue(model.state.value.hasUnconfirmedRequest)
        assertEquals(SubmitError(R.string.booking_submit_failed), model.state.value.submitError)
    }

    @Test
    fun `a new booking uses a new key`() {
        val model = viewModel()
        model.fill()
        repository.answers += SubmitOrderResult.Success("order1", "QT0001")
        model.submit("bm")
        model.startNew()
        model.fill()
        repository.answers += SubmitOrderResult.Success("order2", "QT0002")
        model.submit("bm")
        assertNotEquals(repository.sent[0].idempotencyKey, repository.sent[1].idempotencyKey)
    }

    @Test
    fun `removing a meal removes its dishes`() {
        val model = viewModel()
        model.edit { it.copy(meals = listOf(BookingMeal.LUNCH, BookingMeal.BREAKFAST)) }
        model.toggleDish(nasi)
        model.toggleDish(ayam)
        model.edit { it.copy(meals = it.meals - BookingMeal.BREAKFAST) }
        assertEquals(listOf(ayam), model.state.value.draft.dishes)
    }

    @Test
    fun `a guest booking waits for sign-in and continues in the account`() {
        val guest = viewModel(BookingViewModel.GUEST_UID)
        guest.fill()
        guest.submit("bm")
        assertTrue(guest.state.value.needsSignIn)
        assertTrue(repository.sent.isEmpty())

        val member = viewModel()
        assertEquals("Ali", member.state.value.draft.name)
        assertNull(store.saved[BookingViewModel.GUEST_UID])
    }

    @Test
    fun `a proven address clears the refusal and the same booking can be sent again`() {
        val model = viewModel()
        model.fill()
        repository.answers += SubmitOrderResult.Rejected("Sahkan e-mel", 403, needsVerifiedEmail = true)
        model.submit("bm")
        assertTrue(model.state.value.needsVerifiedEmail)
        model.emailVerified()
        assertNull(model.state.value.submitError)
        assertTrue(!model.state.value.needsVerifiedEmail)
        repository.answers += SubmitOrderResult.Success("order1", "QT0001")
        model.submit("bm")
        assertEquals("QT0001", model.state.value.confirmation?.reference)
    }

    private class FakeStore : BookingDraftStore {
        val saved = mutableMapOf<String, SavedBooking>()
        override fun load(uid: String) = saved[uid]
        override fun save(uid: String, booking: SavedBooking) { saved[uid] = booking }
        override fun clear(uid: String) { saved.remove(uid) }
    }

    private class FakeRepository(private val menu: List<MenuDish>) : BookingRepository {
        val answers = ArrayDeque<SubmitOrderResult>()
        val sent = mutableListOf<CreateOrderRequestDto>()
        val remembered = mutableListOf<Pair<String, String>>()
        val asked = mutableListOf<Pair<String, String>>()
        override suspend fun rememberBillingAddress(company: String, address: String) { remembered += company to address }
        override suspend fun saveFinanceEmail(email: String, company: String, lang: String, isResend: Boolean): AdminActionResult<Unit> {
            asked += email to company
            return AdminActionResult.Success(Unit)
        }
        override suspend fun loadBundledMenu() = menu
        override suspend fun loadMenu() = MenuLoad(menu, isFallback = false)
        override suspend fun submitOrder(request: CreateOrderRequestDto): SubmitOrderResult {
            sent += request
            return answers.removeFirst()
        }
        override suspend fun sendQuotation(orderId: String, email: String, name: String, lang: String) = email
        override suspend fun searchLocations(query: String) = emptyList<LocationSuggestionDto>()
        override suspend fun addressAt(latitude: Double, longitude: Double): String? = null
        override suspend fun sendVerificationEmail() = true
        override suspend fun requestCancellation(orderId: String) = AdminActionResult.Success(Unit)
        override suspend fun remindRestaurant(orderId: String) = AdminActionResult.Success(Unit)
    }
}
