package com.example.feature.auth

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.auth.EmailCodeCheck
import com.example.core.auth.EmailCodeProblem
import com.example.core.auth.EmailCodeRequest
import com.example.core.auth.EmailCodeSending
import com.example.core.auth.EmailCodes
import com.example.core.designsystem.BusyMark
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.SoftButton
import com.example.core.designsystem.WawasanField
import com.example.core.designsystem.announced
import com.example.core.designsystem.flushStart
import com.example.ui.theme.WawasanTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val CODE_LENGTH = 6

private val RequestSaver = listSaver<EmailCodeRequest?, Any>(
    save = { request -> request?.let { listOf(it.requestId, it.email, it.resendAfterSeconds) }.orEmpty() },
    restore = { saved -> if (saved.isEmpty()) null else EmailCodeRequest(saved[0] as String, saved[1] as String, saved[2] as Int) },
)

/**
 * E-mail, then a six-digit code: no password. The same steps and words as `EmailCodeForm` of Pu.
 * With [fixedEmail] the address belongs to the account being verified, and the code goes out at once.
 */
@Composable
fun EmailCodeForm(
    codes: EmailCodes,
    lang: String,
    onSignedIn: () -> Unit,
    modifier: Modifier = Modifier,
    fixedEmail: String? = null,
) {
    val scope = rememberCoroutineScope()
    var email by rememberSaveable { mutableStateOf(fixedEmail.orEmpty()) }
    // Saved, so a phone that stops the app while the mail is open still accepts the code.
    var request by rememberSaveable(stateSaver = RequestSaver) { mutableStateOf<EmailCodeRequest?>(null) }
    // Not saveable: a code must not be written to the saved instance state.
    var code by remember { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<EmailCodeCheck.Failed?>(null) }
    // The first complete code goes out by itself; after a wrong one the person decides.
    var autoSentFor by rememberSaveable { mutableStateOf("") }
    var secondsLeft by remember { mutableIntStateOf(0) }
    val codeField = remember { FocusRequester() }

    fun send() {
        if (isBusy) return
        val address = request?.email ?: email
        if (!address.contains('@')) {
            problem = EmailCodeCheck.Failed(EmailCodeProblem.BAD_EMAIL)
            return
        }
        isBusy = true
        problem = null
        scope.launch {
            when (val result = codes.send(address, lang)) {
                is EmailCodeSending.Sent -> {
                    code = ""
                    request = result.request
                }
                is EmailCodeSending.Failed -> problem = EmailCodeCheck.Failed(result.problem)
            }
            isBusy = false
        }
    }

    fun check() {
        val sent = request ?: return
        if (isBusy) return
        if (code.length != CODE_LENGTH) {
            problem = EmailCodeCheck.Failed(EmailCodeProblem.WRONG)
            return
        }
        isBusy = true
        problem = null
        scope.launch {
            val result = codes.check(sent, code)
            isBusy = false
            when (result) {
                EmailCodeCheck.SignedIn -> onSignedIn()
                is EmailCodeCheck.Failed -> problem = result
            }
        }
    }

    LaunchedEffect(fixedEmail) { if (fixedEmail != null && request == null) send() }
    LaunchedEffect(request?.requestId) {
        val sent = request ?: return@LaunchedEffect
        codeField.requestFocus()
        secondsLeft = sent.resendAfterSeconds
        while (secondsLeft > 0) {
            delay(1_000)
            secondsLeft--
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val sent = request
        if (sent == null) {
            if (fixedEmail == null) {
                WawasanField(
                    value = email,
                    onValueChange = { email = it; problem = null },
                    label = stringResource(R.string.email_auth_email),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth().testTag("email_code_email").semantics { contentType = ContentType.EmailAddress },
                )
            }
        } else {
            Text(
                stringResource(R.string.email_code_sent_to, sent.email),
                style = MaterialTheme.typography.bodyMedium,
                color = WawasanTheme.colors.textMuted,
                modifier = Modifier.announced(),
            )
            WawasanField(
                value = code,
                onValueChange = { typed ->
                    code = typed.filter(Char::isDigit).take(CODE_LENGTH)
                    problem = null
                    if (code.length == CODE_LENGTH && autoSentFor != sent.requestId) {
                        autoSentFor = sent.requestId
                        check()
                    }
                },
                label = stringResource(R.string.email_code_label),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                textStyle = MaterialTheme.typography.titleLarge,
                modifier = Modifier.fillMaxWidth().focusRequester(codeField).testTag("email_code_code"),
            )
        }
        problem?.let { ErrorNotice(wordsFor(it), Modifier.testTag("email_code_message")) }
        SoftButton(
            onClick = { if (request == null) send() else check() },
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("email_code_submit"),
        ) {
            val action = stringResource(
                when {
                    sent == null -> R.string.email_code_send
                    fixedEmail != null -> R.string.email_code_verify
                    else -> R.string.email_code_sign_in
                },
            )
            if (isBusy) BusyMark(action) else Text(action)
        }
        if (sent != null) {
            if (problem == null) {
                Text(
                    stringResource(R.string.email_code_spam),
                    style = MaterialTheme.typography.bodySmall,
                    color = WawasanTheme.colors.textMuted,
                )
            }
            TextButton(modifier = Modifier.flushStart().testTag("email_code_resend"), onClick = ::send, enabled = !isBusy && secondsLeft == 0) {
                val again = stringResource(R.string.email_code_resend)
                Text(if (secondsLeft > 0) "$again ($secondsLeft)" else again)
            }
            if (fixedEmail == null) {
                TextButton(modifier = Modifier.flushStart(), onClick = { request = null; code = ""; problem = null }, enabled = !isBusy) {
                    Text(stringResource(R.string.email_code_change_email))
                }
            }
        }
    }
}

/** Asks someone who is signed in to prove the address of that account with a code. */
@Composable
fun EmailCodeDialog(
    codes: EmailCodes,
    email: String,
    lang: String,
    onVerified: () -> Unit,
    onClose: () -> Unit,
    onSendLink: (() -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.email_code_verify_title)) },
        text = { EmailCodeForm(codes, lang, onSignedIn = onVerified, fixedEmail = email) },
        confirmButton = {
            if (onSendLink != null) {
                TextButton(onClick = onSendLink, modifier = Modifier.testTag("email_code_link")) {
                    Text(stringResource(R.string.email_code_link_instead))
                }
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.booking_picker_cancel)) } },
    )
}

@Composable
private fun wordsFor(failure: EmailCodeCheck.Failed): String {
    val tries = failure.triesLeft
    if (failure.problem == EmailCodeProblem.WRONG && tries != null) {
        val left = if (tries == 1) stringResource(R.string.email_code_last_try) else stringResource(R.string.email_code_tries_left, tries)
        return "${stringResource(R.string.email_code_wrong)} $left"
    }
    return stringResource(failure.problem.messageRes())
}

@StringRes
private fun EmailCodeProblem.messageRes(): Int = when (this) {
    EmailCodeProblem.BAD_EMAIL -> R.string.email_code_bad_email
    // Without a number of tries the code never went out: it was not complete.
    EmailCodeProblem.WRONG -> R.string.email_code_six_digits
    EmailCodeProblem.EXPIRED -> R.string.email_code_expired
    EmailCodeProblem.TOO_MANY -> R.string.email_code_too_many
    EmailCodeProblem.USE_PASSWORD -> R.string.email_code_use_password
    EmailCodeProblem.BLOCKED -> R.string.email_code_blocked
    EmailCodeProblem.OFFLINE -> R.string.email_auth_offline
    EmailCodeProblem.UNAVAILABLE -> R.string.email_code_unavailable
}
