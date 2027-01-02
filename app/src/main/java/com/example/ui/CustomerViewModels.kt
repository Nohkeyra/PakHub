package com.example.ui

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.SavedNotes
import com.example.data.remote.CustomerOrderActionRequestDto
import com.example.data.remote.OwnOrderUpdateDto
import com.example.data.repository.AdminActionResult
import com.example.data.repository.asChange
import com.example.data.repository.writeOwnProfile
import com.example.di.AppContainer
import com.example.domain.billing.FinanceEmail
import com.example.domain.billing.FinanceOffice
import com.example.domain.booking.PetronasCompanies
import com.example.domain.booking.sameCompany
import com.example.domain.model.CustomerNotice
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.domain.model.SavedLocation
import com.example.domain.model.UserProfileRecord
import com.google.firebase.Firebase
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

enum class AccountMessage {
    SAVED, VERIFICATION_SENT, PASSWORD_WRONG, ADMIN_PROTECTED, FAILED,

    /** The finance office was sent its one request. */
    FINANCE_ASKED,

    /** The rest of the profile is saved, the finance e-mail is not; one reason each. */
    FINANCE_OWN, FINANCE_NO_COMPANY, FINANCE_DECLINED, FINANCE_TOO_MANY, FINANCE_FAILED,
}

private fun financeProblem(code: String?) = when (code) {
    "OWN_EMAIL" -> AccountMessage.FINANCE_OWN
    "NO_COMPANY" -> AccountMessage.FINANCE_NO_COMPANY
    "DECLINED" -> AccountMessage.FINANCE_DECLINED
    "TOO_MANY" -> AccountMessage.FINANCE_TOO_MANY
    else -> AccountMessage.FINANCE_FAILED
}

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

    /** Signed in with e-mail codes only: no password, no Google. */
    val usesCode: Boolean
        get() = Firebase.auth.currentUser?.providerData.orEmpty().none { it.providerId == EmailAuthProvider.PROVIDER_ID || it.providerId == GoogleAuthProvider.PROVIDER_ID }

    /** [stored] is the profile the screen was opened on; [lang] is the language of the request mail. */
    fun save(edited: UserProfileRecord, stored: UserProfileRecord?, lang: String) = launchBusy {
        val fields = mapOf<String, Any>(
            "name" to edited.name.trim(),
            "contact" to edited.contact.trim(),
            "to" to edited.company.trim(),
            // A PETRONAS code belongs to one exact company name.
            "companyCode" to PetronasCompanies.codeOf(edited.company),
            "attn" to edited.attn.trim(),
            "department" to edited.department.trim(),
            "division" to edited.department.trim(),
            "billingAddress" to edited.billingAddress.trim(),
        )
        writeOwnProfile { fields }
        // The finance office is the server's to keep: a new address, or the same one for another company, is asked there.
        val email = FinanceEmail.normalize(edited.financeOffice.email)
        val old = stored?.financeOffice ?: FinanceOffice()
        val isSame = email == old.email && (email.isBlank() || sameCompany(edited.company, old.company))
        val message = if (isSame) AccountMessage.SAVED else askFinance(email, edited.company, lang, isResend = false)
        _state.update { it.copy(message = message) }
    }

    /** "Hantar semula": the same request once more, when the office has not answered. */
    fun askFinanceAgain(office: FinanceOffice, lang: String) = launchBusy {
        val message = askFinance(office.email, office.company, lang, isResend = true)
        _state.update { it.copy(message = message) }
    }

    private suspend fun askFinance(email: String, company: String, lang: String, isResend: Boolean): AccountMessage =
        when (val result = container.bookingRepository.saveFinanceEmail(email, company, lang, isResend)) {
            is AdminActionResult.Success -> if (email.isBlank()) AccountMessage.SAVED else AccountMessage.FINANCE_ASKED
            is AdminActionResult.Failure -> financeProblem(result.code)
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
        writeOwnProfile { mapOf(field to change(it.get(field))) }
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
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
                container.noteDraftStore.save(user.uid, SavedNotes(emptyMap()))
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

    /** Cancels the order. [chargeCents] is what the customer still pays; the server tells them. */
    fun cancelAsAdmin(order: OrderRecord, chargeCents: Long?) = launchBusy(R.string.order_done_cancelled) {
        container.adminActionRepository.updateOrderStatus(order.id, OrderStatus.CANCELLED.raw, chargeCents?.let { it / 100.0 })
    }

    /** Turns a request to cancel down. The server gives the order back the status it had. */
    fun keepAsAdmin(order: OrderRecord) = launchBusy(R.string.order_done_kept) {
        container.adminActionRepository.updateOrderStatus(order.id, OrderStatus.APPROVED.raw)
    }

    /** [reasonCode] is null when the restaurant gives no reason. */
    fun reject(order: OrderRecord, reasonCode: String?) = run(R.string.order_done_rejected, "reject|${order.id}|$reasonCode") { bearer, key ->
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

    /** Brings back an order that was deleted. */
    fun restoreAsAdmin(order: OrderRecord) = run(R.string.order_done_restored, "restore|${order.id}") { bearer, key ->
        container.operationsApi.updateOrder(com.example.data.remote.AdminOrderRequestDto("restore", order.id), bearer, key)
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
