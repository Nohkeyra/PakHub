package com.example.ui

import com.example.domain.model.SavedLocation
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.BookingDraftStore
import com.example.data.local.SavedBooking
import com.example.data.remote.CreateOrderRequestDto
import com.example.data.remote.LocationSuggestionDto
import com.example.data.repository.BookingRepository
import com.example.data.repository.SubmitOrderResult
import com.example.domain.booking.BookingDraft
import com.example.domain.booking.BookingField
import com.example.domain.booking.BookingIssue
import com.example.domain.booking.BookingPolicy
import com.example.domain.booking.MenuDish
import com.example.domain.model.UserProfileRecord
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class QuotationEmailStatus { SENDING, SENT, FAILED }

data class BookingConfirmation(
    val orderId: String,
    val reference: String,
    val emailStatus: QuotationEmailStatus = QuotationEmailStatus.SENDING,
    val emailedTo: String = "",
)

data class BookingUiState(
    val step: Int = FIRST_STEP,
    val draft: BookingDraft = BookingDraft(),
    val issues: Map<BookingField, BookingIssue> = emptyMap(),
    val menu: List<MenuDish> = emptyList(),
    val isMenuLoading: Boolean = true,
    val isMenuFallback: Boolean = false,
    val locationSuggestions: List<LocationSuggestionDto> = emptyList(),
    /** The pin on the map is kept, but no address was found for it. */
    val isAddressMissing: Boolean = false,
    val isSubmitting: Boolean = false,
    val hasUnconfirmedRequest: Boolean = false,
    /** Null: no error. Blank: an error without a server message. */
    val submitError: String? = null,
    /** A guest pressed send; the draft waits until someone has signed in. */
    val needsSignIn: Boolean = false,
    val needsVerifiedEmail: Boolean = false,
    val verificationSent: Boolean = false,
    val verificationFailed: Boolean = false,
    val confirmation: BookingConfirmation? = null,
) {
    companion object {
        const val FIRST_STEP = 1
        const val MENU_STEP = 2
        const val DETAILS_STEP = 3
        const val REVIEW_STEP = 4
    }
}

interface BookingActions {
    fun edit(change: (BookingDraft) -> BookingDraft)
    fun toggleDish(dish: MenuDish)
    fun searchLocation(text: String)
    fun pickLocation(suggestion: LocationSuggestionDto)
    fun pickSavedLocation(location: SavedLocation)
    fun next()
    fun back()
    fun goTo(step: Int)
    fun retryMenu()
    fun submit(lang: String)
    fun discardUnconfirmed()
    fun startNew()
    fun pickOnMap(latitude: Double, longitude: Double)
    fun sendVerificationEmail()
    fun emailVerified()
}

class BookingViewModel(
    private val uid: String,
    private val repository: BookingRepository,
    private val draftStore: BookingDraftStore,
    private val now: () -> Long = System::currentTimeMillis,
    private val newKey: () -> String = { UUID.randomUUID().toString() },
) : ViewModel(), BookingActions {

    private val _state = MutableStateFlow(BookingUiState())
    val state: StateFlow<BookingUiState> = _state.asStateFlow()

    private var idempotencyKey = newKey()
    private var unconfirmedRequest: CreateOrderRequestDto? = null
    private var searchJob: Job? = null

    init {
        // A guest's draft moves to the account that signs in, unless an order there is unconfirmed.
        val guestDraft = if (uid == GUEST_UID) null else draftStore.load(GUEST_UID)
        if (guestDraft != null && draftStore.load(uid)?.unconfirmedRequest == null) {
            draftStore.save(uid, guestDraft)
            draftStore.clear(GUEST_UID)
        }
        draftStore.load(uid)?.let { saved ->
            idempotencyKey = saved.idempotencyKey
            unconfirmedRequest = saved.unconfirmedRequest
            _state.update {
                it.copy(
                    step = saved.step.coerceIn(BookingUiState.FIRST_STEP, BookingUiState.REVIEW_STEP),
                    draft = saved.draft,
                    hasUnconfirmedRequest = saved.unconfirmedRequest != null,
                )
            }
        }
        retryMenu()
    }

    /** Fills only empty fields, so a profile that arrives late never overwrites typing. */
    fun prefill(profile: UserProfileRecord?, accountName: String, accountEmail: String) {
        if (unconfirmedRequest != null) return
        _state.update { current ->
            val draft = current.draft
            current.copy(
                draft = draft.copy(
                    name = draft.name.ifBlank { profile?.name.orEmpty().ifBlank { accountName } },
                    email = draft.email.ifBlank { profile?.email.orEmpty().ifBlank { accountEmail } },
                    phone = draft.phone.ifBlank { profile?.contact.orEmpty() },
                    company = draft.company.ifBlank { profile?.company.orEmpty() },
                    department = draft.department.ifBlank { profile?.department.orEmpty() },
                    billingAddress = draft.billingAddress.ifBlank { profile?.billingAddress.orEmpty() },
                ),
            )
        }
    }

    override fun edit(change: (BookingDraft) -> BookingDraft) {
        if (isLocked()) return
        _state.update { current ->
            val draft = normalize(change(current.draft))
            // Errors already on screen clear as soon as they are fixed; new ones wait for "next".
            val stillWrong = if (current.issues.isEmpty()) emptyMap() else issuesFor(current.step, draft)
            current.copy(
                draft = draft,
                issues = current.issues.keys.mapNotNull { key -> stillWrong[key]?.let { key to it } }.toMap(),
                submitError = null,
            )
        }
        persist()
    }

    override fun toggleDish(dish: MenuDish) = edit { draft ->
        val selected = draft.dishes.any { it.id == dish.id }
        draft.copy(dishes = if (selected) draft.dishes.filter { it.id != dish.id } else draft.dishes + dish)
    }

    override fun searchLocation(text: String) {
        edit { it.copy(location = text, latitude = null, longitude = null) }
        searchJob?.cancel()
        _state.update { it.copy(locationSuggestions = emptyList(), isAddressMissing = false) }
        if (text.trim().length < MIN_SEARCH_LENGTH) return
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            val found = repository.searchLocations(text.trim())
            _state.update { it.copy(locationSuggestions = found) }
        }
    }

    override fun pickLocation(suggestion: LocationSuggestionDto) {
        searchJob?.cancel()
        edit {
            it.copy(location = suggestion.displayName, latitude = suggestion.lat, longitude = suggestion.lng)
        }
        _state.update { it.copy(locationSuggestions = emptyList(), isAddressMissing = false) }
    }

    override fun pickSavedLocation(location: SavedLocation) {
        searchJob?.cancel()
        edit {
            it.copy(
                location = location.address,
                locationDetails = location.details,
                latitude = location.latitude,
                longitude = location.longitude,
            )
        }
        _state.update { it.copy(locationSuggestions = emptyList(), isAddressMissing = false) }
    }

    override fun next() {
        val current = _state.value
        val issues = issuesFor(current.step, current.draft)
        if (issues.isNotEmpty()) {
            _state.update { it.copy(issues = issues) }
            return
        }
        if (current.step == BookingUiState.MENU_STEP &&
            current.draft.dishes.isEmpty() && current.draft.customMenu.isBlank()
        ) {
            edit { it.copy(customMenu = BookingPolicy.DEFAULT_CUSTOM_MENU) }
        }
        goTo(current.step + 1)
    }

    override fun back() = goTo(_state.value.step - 1)

    override fun goTo(step: Int) {
        if (isLocked()) return
        searchJob?.cancel()
        _state.update {
            it.copy(
                step = step.coerceIn(BookingUiState.FIRST_STEP, BookingUiState.REVIEW_STEP),
                issues = emptyMap(),
                submitError = null,
                locationSuggestions = emptyList(),
            )
        }
        persist()
    }

    override fun retryMenu() {
        viewModelScope.launch {
            // The shipped menu shows at once; the live one replaces it when the server answers.
            if (_state.value.menu.isEmpty()) {
                val bundled = repository.loadBundledMenu()
                _state.update { it.copy(menu = bundled) }
            }
            _state.update { it.copy(isMenuLoading = true) }
            val loaded = repository.loadMenu()
            _state.update {
                it.copy(menu = loaded.dishes, isMenuFallback = loaded.isFallback, isMenuLoading = false)
            }
        }
    }

    override fun submit(lang: String) {
        val current = _state.value
        if (current.isSubmitting || current.confirmation != null) return
        if (unconfirmedRequest == null) {
            for (step in listOf(BookingUiState.FIRST_STEP, BookingUiState.DETAILS_STEP)) {
                val issues = issuesFor(step, current.draft)
                if (issues.isNotEmpty()) {
                    goTo(step)
                    _state.update { it.copy(issues = issues) }
                    return
                }
            }
        }
        if (uid == GUEST_UID) {
            _state.update { it.copy(needsSignIn = true) }
            return
        }
        val request = unconfirmedRequest
            ?: CreateOrderRequestDto.from(current.draft, uid, lang, idempotencyKey)
        // Saved before sending: if Android stops the app now, the same request can still be repeated.
        unconfirmedRequest = request
        persist()
        _state.update { it.copy(isSubmitting = true, submitError = null, needsVerifiedEmail = false) }
        viewModelScope.launch {
            when (val result = repository.submitOrder(request)) {
                is SubmitOrderResult.Success -> onOrderSaved(request, result)
                is SubmitOrderResult.Unconfirmed -> _state.update {
                    it.copy(isSubmitting = false, hasUnconfirmedRequest = true)
                }
                is SubmitOrderResult.Rejected -> onRejected(result, wasUnconfirmed = current.hasUnconfirmedRequest)
            }
        }
    }

    override fun discardUnconfirmed() {
        if (_state.value.isSubmitting) return
        unconfirmedRequest = null
        idempotencyKey = newKey()
        _state.update { it.copy(hasUnconfirmedRequest = false, submitError = null) }
        persist()
    }

    /** Opens the form with another draft, such as an old order or a date from the calendar. */
    fun startFrom(change: (BookingDraft) -> BookingDraft) {
        if (_state.value.confirmation != null) startNew()
        if (isLocked()) return
        idempotencyKey = newKey()
        edit(change)
        goTo(BookingUiState.FIRST_STEP)
    }

    fun signInOpened() = _state.update { it.copy(needsSignIn = false) }

    override fun sendVerificationEmail() {
        viewModelScope.launch {
            val sent = repository.sendVerificationEmail()
            _state.update { it.copy(verificationSent = sent, verificationFailed = !sent) }
        }
    }

    /** The address is proven: what the server refused can be sent again. */
    override fun emailVerified() = _state.update { it.copy(needsVerifiedEmail = false, verificationSent = false, submitError = null) }

    override fun pickOnMap(latitude: Double, longitude: Double) {
        searchJob?.cancel()
        edit { it.copy(latitude = latitude, longitude = longitude) }
        _state.update { it.copy(isAddressMissing = false) }
        searchJob = viewModelScope.launch {
            val address = repository.addressAt(latitude, longitude)
            if (address != null) edit { it.copy(location = address) }
            _state.update { it.copy(isAddressMissing = address == null) }
        }
    }

    override fun startNew() {
        val previous = _state.value
        idempotencyKey = newKey()
        unconfirmedRequest = null
        draftStore.clear(uid)
        _state.value = BookingUiState(
            draft = BookingDraft(
                name = previous.draft.name,
                email = previous.draft.email,
                phone = previous.draft.phone,
                company = previous.draft.company,
                department = previous.draft.department,
                billingAddress = previous.draft.billingAddress,
            ),
            menu = previous.menu,
            isMenuLoading = previous.isMenuLoading,
            isMenuFallback = previous.isMenuFallback,
        )
    }

    private suspend fun onOrderSaved(request: CreateOrderRequestDto, result: SubmitOrderResult.Success) {
        unconfirmedRequest = null
        draftStore.clear(uid)
        _state.update {
            it.copy(
                isSubmitting = false,
                hasUnconfirmedRequest = false,
                confirmation = BookingConfirmation(result.orderId, result.reference),
            )
        }
        val sentTo = repository.sendQuotation(result.orderId, request.email, request.name, request.lang)
        _state.update { current ->
            // The customer may already have started another order.
            val confirmation = current.confirmation?.takeIf { it.orderId == result.orderId }
                ?: return@update current
            current.copy(
                confirmation = confirmation.copy(
                    emailStatus = if (sentTo != null) QuotationEmailStatus.SENT else QuotationEmailStatus.FAILED,
                    emailedTo = sentTo.orEmpty(),
                ),
            )
        }
    }

    private fun onRejected(result: SubmitOrderResult.Rejected, wasUnconfirmed: Boolean) {
        // The server looks the key up before it checks the fields, so 400 proves nothing was saved.
        // Any other refusal says nothing about an earlier attempt that is still unconfirmed.
        val keepRequest = wasUnconfirmed && result.httpCode != HTTP_BAD_REQUEST
        if (!keepRequest) unconfirmedRequest = null
        _state.update {
            it.copy(
                isSubmitting = false,
                hasUnconfirmedRequest = keepRequest,
                submitError = result.message,
                needsVerifiedEmail = result.needsVerifiedEmail,
                verificationSent = false,
                verificationFailed = false,
            )
        }
        persist()
    }

    private fun isLocked(): Boolean = with(_state.value) {
        isSubmitting || hasUnconfirmedRequest || confirmation != null
    }

    private fun issuesFor(step: Int, draft: BookingDraft): Map<BookingField, BookingIssue> = when (step) {
        BookingUiState.FIRST_STEP -> BookingPolicy.validateEvent(draft)
        BookingUiState.DETAILS_STEP -> BookingPolicy.validateDetails(draft, now())
        else -> emptyMap()
    }

    private fun normalize(draft: BookingDraft): BookingDraft {
        val meals = draft.meals.distinct().sorted()
        return draft.copy(
            meals = meals,
            // Dishes of a meal that is no longer ordered would otherwise be sent unseen.
            dishes = if (meals.isEmpty()) {
                draft.dishes
            } else {
                draft.dishes.filter { dish -> BookingPolicy.dishesFor(listOf(dish), meals).isNotEmpty() }
            },
            paxByMeal = draft.paxByMeal?.takeIf { meals.size > 1 }
                ?.let { pax -> meals.associateWith { pax[it] ?: draft.pax } },
        )
    }

    private fun persist() {
        val current = _state.value
        draftStore.save(uid, SavedBooking(current.step, current.draft, idempotencyKey, unconfirmedRequest))
    }

    class Factory(
        private val uid: String,
        private val repository: BookingRepository,
        private val draftStore: BookingDraftStore,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            BookingViewModel(uid, repository, draftStore) as T
    }

    companion object {
        const val GUEST_UID = "guest"
        private const val MIN_SEARCH_LENGTH = 3
        private const val SEARCH_DEBOUNCE_MS = 700L
        private const val HTTP_BAD_REQUEST = 400
    }
}
