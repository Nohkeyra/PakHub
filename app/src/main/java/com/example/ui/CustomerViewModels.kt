package com.example.ui

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.core.designsystem.DONE_MILLIS
import com.example.core.time.isoNow
import com.example.data.remote.CalendarNoteDto
import com.example.data.remote.CalendarNoteInputDto
import com.example.data.remote.CustomerOrderActionRequestDto
import com.example.data.remote.OwnOrderUpdateDto
import com.example.data.remote.SessionCountDto
import com.example.data.repository.AdminActionResult
import com.example.data.repository.asChange
import com.example.di.AppContainer
import com.example.domain.calendar.CalendarMonth
import com.example.domain.model.CustomerNotice
import com.example.domain.model.OrderRecord
import com.example.domain.model.SavedLocation
import com.example.domain.model.UserProfileRecord
import com.google.firebase.Firebase
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class CalendarUiState(
    val month: CalendarMonth = CalendarMonth.of(CalendarMonth.todayKey()),
    val selectedDate: String = CalendarMonth.todayKey(),
    val sessions: Map<String, Map<String, SessionCountDto>> = emptyMap(),
    /** Null until the server has answered. Saving over an unknown note would lose it. */
    val notes: List<CalendarNoteDto>? = null,
    val isLoading: Boolean = false,
    val error: AdminActionResult.Failure? = null,
    val isNoteBusy: Boolean = false,
    /** Set for a moment after the server has confirmed the change. */
    val noteDone: NoteChange? = null,
    val noteError: AdminActionResult.Failure? = null,
)

enum class NoteChange { SAVED, DELETED }

class CalendarViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(CalendarUiState())
    val state: StateFlow<CalendarUiState> = _state.asStateFlow()
    private var loadJob: Job? = null

    init {
        load()
    }

    fun changeMonth(offset: Int) {
        val month = _state.value.month.plus(offset)
        val today = CalendarMonth.todayKey()
        _state.update {
            it.copy(
                month = month,
                selectedDate = if (CalendarMonth.of(today) == month) today else month.dateKey(1),
                sessions = emptyMap(),
                notes = null,
                noteError = null,
            )
        }
        load()
    }

    fun select(date: String) = _state.update { it.copy(selectedDate = date, noteError = null) }

    fun saveNote(text: String) {
        val date = _state.value.selectedDate
        change(NoteChange.SAVED) { container.operationsApi.saveCalendarNote(CalendarNoteInputDto(date, text.trim()), it) }
    }

    fun deleteNote(id: String) = change(NoteChange.DELETED) { container.operationsApi.deleteCalendarNote(id, it) }

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val month = _state.value.month
            _state.update { it.copy(isLoading = true, error = null, noteError = null) }
            val sessions = container.authedCaller.callPublic {
                container.operationsApi.calendarSessions(month.dateKey(1), month.dateKey(month.dayCount))
            }
            val notes = loadNotes(month)
            _state.update {
                it.copy(
                    isLoading = false,
                    sessions = (sessions as? AdminActionResult.Success)?.value?.sessions ?: it.sessions,
                    notes = (notes as? AdminActionResult.Success)?.value?.notes ?: it.notes,
                    error = sessions as? AdminActionResult.Failure,
                    noteError = notes as? AdminActionResult.Failure,
                )
            }
        }
    }

    private suspend fun loadNotes(month: CalendarMonth) =
        container.authedCaller.call { container.operationsApi.calendarNotes(month.key, it) }

    private fun change(change: NoteChange, request: suspend (String) -> retrofit2.Response<com.example.data.remote.SuccessDto>) {
        if (_state.value.isNoteBusy) return
        _state.update { it.copy(isNoteBusy = true, noteDone = null, noteError = null) }
        viewModelScope.launch {
            val month = _state.value.month
            val result = container.authedCaller.call(request = request)
            if (result is AdminActionResult.Failure) {
                _state.update { it.copy(isNoteBusy = false, noteError = result.asChange()) }
                return@launch
            }
            val notes = loadNotes(month)
            _state.update {
                val isSameMonth = it.month == month
                it.copy(
                    isNoteBusy = false,
                    noteDone = change,
                    // Without the new list the old one is no longer true.
                    notes = if (isSameMonth) (notes as? AdminActionResult.Success)?.value?.notes else it.notes,
                    noteError = if (isSameMonth) notes as? AdminActionResult.Failure else it.noteError,
                )
            }
            delay(DONE_MILLIS)
            _state.update { it.copy(noteDone = null) }
        }
    }
}

enum class AccountMessage { SAVED, VERIFICATION_SENT, PASSWORD_WRONG, ADMIN_PROTECTED, FAILED }

enum class LocationMessage { SAVED, REMOVED, FAILED }

data class AccountUiState(
    val isBusy: Boolean = false,
    val message: AccountMessage? = null,
    val detail: String = "",
    val isDeleted: Boolean = false,
    /** Said once, on the page where the address was changed. */
    val locationMessage: LocationMessage? = null,
)

class AccountViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(AccountUiState())
    val state: StateFlow<AccountUiState> = _state.asStateFlow()

    val usesPassword: Boolean
        get() = Firebase.auth.currentUser?.providerData?.any { it.providerId == EmailAuthProvider.PROVIDER_ID } == true

    fun save(stored: UserProfileRecord?, edited: UserProfileRecord) = launchBusy {
        val fields = mapOf<String, Any>(
            "name" to edited.name.trim(),
            "contact" to edited.contact.trim(),
            "to" to edited.company.trim(),
            "department" to edited.department.trim(),
            "division" to edited.department.trim(),
            "billingAddress" to edited.billingAddress.trim(),
        )
        // A PETRONAS code belongs to one exact company name.
        val code = if (stored != null && stored.company.trim() != edited.company.trim()) mapOf("companyCode" to "") else emptyMap()
        writeProfile { fields + code }
        _state.update { it.copy(message = AccountMessage.SAVED) }
    }

    fun saveLocation(location: SavedLocation) = changeLocations(LocationMessage.SAVED) {
        SavedLocation.put(it, location, newId = "loc_${System.currentTimeMillis()}")
    }

    fun removeLocation(location: SavedLocation) = changeLocations(LocationMessage.REMOVED) {
        SavedLocation.remove(it, location.id)
    }

    fun locationMessageShown() = _state.update { it.copy(locationMessage = null) }

    private fun changeLocations(done: LocationMessage, change: (Any?) -> List<Any?>) {
        viewModelScope.launch {
            val isSaved = changeProfile("savedLocations") { change(it) }
            _state.update { it.copy(locationMessage = if (isSaved) done else LocationMessage.FAILED) }
        }
    }

    suspend fun setNotice(notice: CustomerNotice, isOn: Boolean): Boolean = changeProfile(notice.field) { isOn }

    private suspend fun changeProfile(field: String, change: (stored: Any?) -> Any): Boolean = try {
        writeProfile { mapOf(field to change(it.get(field))) }
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    /**
     * A transaction, so an address added on the web at the same time is not lost. It also fails
     * without a connection, where a plain write would wait for one with the button turning.
     */
    private suspend fun writeProfile(change: (stored: DocumentSnapshot) -> Map<String, Any>) {
        val user = checkNotNull(Firebase.auth.currentUser)
        val document = Firebase.firestore.collection("users").document(user.uid)
        Firebase.firestore.runTransaction { transaction ->
            val stored = transaction.get(document)
            val changed = change(stored) + mapOf("updatedAt" to isoNow())
            if (stored.exists()) {
                transaction.update(document, changed)
            } else {
                val owner = mapOf("uid" to user.uid, "name" to user.displayName.orEmpty(), "email" to user.email.orEmpty())
                transaction.set(document, owner + changed)
            }
        }.await()
    }

    fun sendVerification() = launchBusy {
        Firebase.auth.currentUser?.sendEmailVerification()?.await()
        _state.update { it.copy(message = AccountMessage.VERIFICATION_SENT) }
    }

    /**
     * The server deletes an account only within five minutes of signing in. [reauthenticate] is
     * for accounts without a password; it must sign the same person in again.
     */
    fun deleteAccount(password: String, reauthenticate: suspend () -> Boolean) = launchBusy {
        val user = Firebase.auth.currentUser ?: return@launchBusy
        if (usesPassword) {
            try {
                user.reauthenticate(EmailAuthProvider.getCredential(user.email.orEmpty(), password)).await()
            } catch (e: com.google.firebase.auth.FirebaseAuthInvalidCredentialsException) {
                _state.update { it.copy(message = AccountMessage.PASSWORD_WRONG) }
                return@launchBusy
            }
        } else if (!reauthenticate() || Firebase.auth.currentUser?.uid != user.uid) {
            _state.update { it.copy(message = AccountMessage.FAILED) }
            return@launchBusy
        }
        when (val result = container.authedCaller.call(forceRefresh = true) { container.operationsApi.deleteAccount(it) }) {
            is AdminActionResult.Success -> {
                container.bookingDraftStore.clear(user.uid)
                container.leaveDevice()
                Firebase.auth.signOut()
                _state.update { it.copy(isDeleted = true) }
            }
            is AdminActionResult.Failure -> _state.update {
                it.copy(
                    message = if (result.message.startsWith("Administrator")) {
                        AccountMessage.ADMIN_PROTECTED
                    } else {
                        AccountMessage.FAILED
                    },
                    detail = result.message,
                )
            }
        }
    }

    fun clearMessage() = _state.update { it.copy(message = null, detail = "") }

    private fun launchBusy(work: suspend () -> Unit) {
        if (_state.value.isBusy) return
        _state.update { it.copy(isBusy = true, message = null, detail = "") }
        viewModelScope.launch {
            try {
                work()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(message = AccountMessage.FAILED, detail = e.localizedMessage.orEmpty()) }
            } finally {
                _state.update { it.copy(isBusy = false) }
            }
        }
    }
}

/** How a change to an order ended: the words for what is done, or what went wrong. */
class OrderOutcome(@StringRes val done: Int, val failure: AdminActionResult.Failure? = null)

/** Changes to one order that do not touch its price. */
class OrderActionViewModel(private val container: AppContainer) : ViewModel() {

    private val _outcome = MutableStateFlow<OrderOutcome?>(null)
    val outcome: StateFlow<OrderOutcome?> = _outcome.asStateFlow()
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    fun updateOwn(order: OrderRecord, time: String, notes: String) = run(R.string.order_done_updated) {
        // An unchanged time is left out, or the booking deadline would apply again.
        val newTime = time.takeIf { it != order.time }
        container.operationsApi.updateOwnOrder(OwnOrderUpdateDto(order.id, notes, newTime), it)
    }

    fun hideOwn(order: OrderRecord) = run(R.string.order_done_hidden) {
        container.operationsApi.hideOwnOrder(CustomerOrderActionRequestDto(order.id), it)
    }

    fun reject(order: OrderRecord, reasonCode: String) = run(R.string.order_done_rejected, "reject|${order.id}|$reasonCode") { bearer, key ->
        container.operationsApi.updateOrder(
            com.example.data.remote.AdminOrderRequestDto(
                "update",
                order.id,
                com.example.data.remote.AdminOrderDataDto(status = "rejected", rejectionReasonCode = reasonCode),
            ),
            bearer,
            key,
        )
    }

    fun deleteAsAdmin(order: OrderRecord) = run(R.string.order_done_deleted, "delete|${order.id}") { bearer, key ->
        container.operationsApi.updateOrder(com.example.data.remote.AdminOrderRequestDto("delete", order.id), bearer, key)
    }

    fun outcomeShown() {
        _outcome.value = null
    }

    private fun <T : Any> run(@StringRes done: Int, request: suspend (String) -> retrofit2.Response<T>) =
        launchBusy(done) { container.authedCaller.call(request = request).asChange() }

    /** An admin change, sent with the same idempotency key until the server clearly answers. */
    private fun <T : Any> run(@StringRes done: Int, action: String, request: suspend (bearer: String, key: String) -> retrofit2.Response<T>) =
        launchBusy(done) {
            container.idempotencyKeys.run(action) { key -> container.authedCaller.call { bearer -> request(bearer, key) } }
        }

    private fun launchBusy(@StringRes done: Int, work: suspend () -> AdminActionResult<*>) {
        _isRunning.value = true
        viewModelScope.launch {
            try {
                _outcome.value = OrderOutcome(done, work() as? AdminActionResult.Failure)
            } finally {
                _isRunning.value = false
            }
        }
    }
}
