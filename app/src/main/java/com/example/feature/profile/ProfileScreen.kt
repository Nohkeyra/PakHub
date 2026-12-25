package com.example.feature.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.WawasanField
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.announced
import com.example.core.designsystem.flushStart
import com.example.domain.billing.FinanceEmail
import com.example.domain.billing.FinanceOffice
import com.example.domain.booking.BookingIssue
import com.example.domain.booking.sameCompany
import com.example.domain.model.AuthenticatedSession
import com.example.domain.model.UserProfileRecord
import com.example.feature.booking.BookingTextField
import com.example.feature.booking.CompanyField
import com.example.feature.booking.FinanceEmailField
import com.example.feature.more.BusyButton
import com.example.feature.more.ToolMessage
import com.example.feature.more.ToolScreen
import com.example.ui.AccountMessage
import com.example.ui.AccountUiState

@Composable
fun ProfileScreen(
    session: AuthenticatedSession,
    stored: UserProfileRecord?,
    /** Saving before the profile is read would write empty fields over it. */
    isLoaded: Boolean,
    state: AccountUiState,
    usesPassword: Boolean,
    canDelete: Boolean,
    onSave: (UserProfileRecord) -> Unit,
    onVerify: () -> Unit,
    onDelete: (password: String) -> Unit,
    onBack: () -> Unit,
    savedLocations: SavedLocationActions? = null,
    onAskFinanceAgain: (FinanceOffice) -> Unit = {},
) {
    val fields = (stored ?: UserProfileRecord(uid = session.uid, name = session.displayName, email = session.email))
        .copy(savedLocations = emptyList(), muted = emptySet())
    // Only what was typed is kept, so neither turning the phone nor news from the server takes it away.
    var typed by rememberSaveable(stateSaver = ProfileTyping.Saver) { mutableStateOf(ProfileTyping()) }
    val edited = typed.over(fields)
    LaunchedEffect(fields) { if (!typed.changes(fields)) typed = ProfileTyping() }
    // Said only after the field is left, not at the first letter.
    var isTypingFinanceEmail by remember { mutableStateOf(false) }
    val office = edited.financeOffice
    val isFinanceEmailWrong = FinanceEmail.isInvalid(office.email)
    var isDeleting by rememberSaveable { mutableStateOf(false) }

    ToolScreen(
        title = stringResource(R.string.profile_title),
        subtitle = session.email,
        onBack = onBack,
        bottomBar = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.message?.let { message ->
                    val text = stringResource(
                        when (message) {
                            AccountMessage.SAVED -> R.string.profile_saved
                            AccountMessage.VERIFICATION_SENT -> R.string.profile_verification_sent
                            AccountMessage.PASSWORD_WRONG -> R.string.profile_wrong_password
                            AccountMessage.ADMIN_PROTECTED -> R.string.profile_admin_protected
                            AccountMessage.FAILED -> R.string.profile_failed
                            AccountMessage.FINANCE_ASKED -> R.string.finance_asked
                            AccountMessage.FINANCE_OWN -> R.string.finance_problem_own
                            AccountMessage.FINANCE_NO_COMPANY -> R.string.finance_problem_company
                            AccountMessage.FINANCE_DECLINED -> R.string.finance_problem_declined
                            AccountMessage.FINANCE_TOO_MANY -> R.string.finance_problem_many
                            AccountMessage.FINANCE_FAILED -> R.string.finance_problem_unavailable
                        },
                    )
                    if (message in GOOD_NEWS) {
                        ToolMessage(text, Modifier.announced())
                    } else {
                        ErrorNotice(text)
                    }
                }
                BusyButton(
                    text = stringResource(R.string.profile_save),
                    enabled = isLoaded && edited.name.isNotBlank() && !isFinanceEmailWrong && (stored == null || typed.changes(fields)),
                    isBusy = state.isBusy,
                    onClick = { onSave(edited) },
                    modifier = Modifier.testTag("profile_save"),
                )
            }
        },
    ) {
        if (!session.emailVerified) {
            item {
                WawasanSurfaceCard {
                    ToolMessage(stringResource(R.string.profile_unverified))
                    TextButton(modifier = Modifier.flushStart().testTag("profile_verify"), onClick = onVerify, enabled = !state.isBusy) {
                        Text(stringResource(R.string.profile_send_verification))
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BookingTextField(edited.name, { typed = typed.copy(name = it) }, stringResource(R.string.booking_name))
                BookingTextField(
                    edited.contact, { typed = typed.copy(contact = it) }, stringResource(R.string.booking_phone),
                    maxLength = 64,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                )
                CompanyField(edited.company, { typed = typed.copy(company = it) })
                BookingTextField(edited.department, { typed = typed.copy(department = it) }, stringResource(R.string.booking_department))
                BookingTextField(edited.attn, { typed = typed.copy(attn = it) }, stringResource(R.string.booking_attn))
                BookingTextField(
                    edited.billingAddress, { typed = typed.copy(billingAddress = it) },
                    stringResource(R.string.booking_billing_address), maxLength = 1000, minLines = 3,
                )
                FinanceEmailField(
                    office.email, office.answer,
                    onValueChange = { typed = typed.copy(financeEmail = it) },
                    issue = BookingIssue.FINANCE_EMAIL_INVALID.takeIf { isFinanceEmailWrong && !isTypingFinanceEmail },
                    modifier = Modifier.testTag("profile_finance_email").onFocusChanged { isTypingFinanceEmail = it.hasFocus },
                )
                if (office == fields.financeOffice && office.canAskAgain(System.currentTimeMillis())) {
                    TextButton(
                        modifier = Modifier.flushStart().testTag("profile_finance_again"),
                        onClick = { onAskFinanceAgain(office) },
                        enabled = !state.isBusy,
                    ) { Text(stringResource(R.string.finance_again)) }
                }
            }
        }
        if (savedLocations != null) item { SavedLocationsSection(savedLocations) }
        if (canDelete) {
            item {
                TextButton(modifier = Modifier.flushStart(), onClick = { isDeleting = true }) {
                    Text(stringResource(R.string.profile_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (isDeleting) {
        var password by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { isDeleting = false },
            title = { Text(stringResource(R.string.profile_delete_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.profile_delete_body))
                    if (usesPassword) {
                        WawasanField(
                            value = password,
                            onValueChange = { password = it },
                            label = stringResource(R.string.email_auth_password),
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !usesPassword || password.isNotEmpty(),
                    onClick = { isDeleting = false; onDelete(password) },
                ) { Text(stringResource(R.string.profile_delete_confirm), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { isDeleting = false }) { Text(stringResource(R.string.booking_picker_cancel)) }
            },
        )
    }
}

private val GOOD_NEWS = setOf(AccountMessage.SAVED, AccountMessage.VERIFICATION_SENT, AccountMessage.FINANCE_ASKED)

/** What the customer typed over the stored profile; null where nothing was. */
private data class ProfileTyping(
    val name: String? = null,
    val contact: String? = null,
    val company: String? = null,
    val department: String? = null,
    val billingAddress: String? = null,
    val attn: String? = null,
    val financeEmail: String? = null,
) {
    fun over(stored: UserProfileRecord) = stored.copy(
        name = name ?: stored.name,
        contact = contact ?: stored.contact,
        company = company ?: stored.company,
        department = department ?: stored.department,
        billingAddress = billingAddress ?: stored.billingAddress,
        attn = attn ?: stored.attn,
        // The answer belongs to the saved address and company: typing another one takes the mark away.
        financeOffice = stored.financeOffice.let { kept ->
            val email = financeEmail ?: kept.email
            when {
                FinanceEmail.normalize(email) != kept.email -> FinanceOffice(company ?: stored.company, email)
                kept.email.isNotBlank() && company != null && !sameCompany(company, kept.company) -> FinanceOffice(company, email)
                else -> kept.copy(email = email)
            }
        },
    )

    /** The server keeps the texts without the spaces around them. */
    fun changes(stored: UserProfileRecord) = listOf(
        name to stored.name, contact to stored.contact, company to stored.company,
        department to stored.department, billingAddress to stored.billingAddress, attn to stored.attn,
        financeEmail to stored.financeOffice.email,
    ).any { (typed, kept) -> typed != null && typed.trim() != kept.trim() }

    companion object {
        val Saver = listSaver<ProfileTyping, String?>(
            save = { listOf(it.name, it.contact, it.company, it.department, it.billingAddress, it.attn, it.financeEmail) },
            restore = { ProfileTyping(it[0], it[1], it[2], it[3], it[4], it[5], it[6]) },
        )
    }
}
