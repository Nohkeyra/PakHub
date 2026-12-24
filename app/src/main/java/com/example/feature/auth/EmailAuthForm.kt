package com.example.feature.auth

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.auth.EmailAuthHelper
import com.example.core.auth.EmailAuthInput
import com.example.core.auth.EmailAuthMode
import com.example.core.auth.EmailAuthResult
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.SoftButton
import com.example.core.designsystem.WawasanField
import com.example.core.designsystem.announced
import com.example.core.designsystem.flushStart
import com.example.ui.theme.WawasanTheme
import kotlinx.coroutines.launch

@Composable
fun EmailAuthForm(
    onSubmit: suspend (EmailAuthInput) -> EmailAuthResult,
    onSignedIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var mode by rememberSaveable { mutableStateOf(EmailAuthMode.SIGN_IN) }
    var email by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    // Not saveable: a password must not be written to the saved instance state.
    var password by remember { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<Int?>(null) }
    var isError by remember { mutableStateOf(false) }

    fun show(@StringRes text: Int?, error: Boolean) {
        message = text
        isError = error
    }

    fun switchTo(next: EmailAuthMode) {
        mode = next
        show(null, error = false)
    }

    fun submit() {
        val problem = when {
            !email.contains('@') -> R.string.booking_issue_email
            mode == EmailAuthMode.RESET -> null
            mode == EmailAuthMode.REGISTER && name.isBlank() -> R.string.booking_issue_name
            mode == EmailAuthMode.REGISTER && phone.count(Char::isDigit) < 10 -> R.string.booking_issue_phone
            password.length < EmailAuthHelper.MIN_PASSWORD_LENGTH -> R.string.email_auth_weak_password
            else -> null
        }
        if (problem != null) {
            show(problem, error = true)
            return
        }
        isBusy = true
        show(null, error = false)
        scope.launch {
            val submitted = mode
            val result = onSubmit(EmailAuthInput(submitted, email, password, name, phone))
            isBusy = false
            when {
                result != EmailAuthResult.SUCCESS -> show(result.messageRes(), error = true)
                submitted == EmailAuthMode.RESET -> {
                    switchTo(EmailAuthMode.SIGN_IN)
                    show(R.string.email_auth_reset_sent, error = false)
                }
                else -> onSignedIn()
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (mode == EmailAuthMode.REGISTER) {
            AuthField(
                name, { name = it }, R.string.booking_name, "email_auth_name", ContentType.PersonFullName,
                KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            )
            AuthField(
                phone, { phone = it }, R.string.booking_phone, "email_auth_phone", ContentType.PhoneNumber,
                KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
            )
        }
        AuthField(
            email, { email = it }, R.string.email_auth_email, "email_auth_email", ContentType.EmailAddress,
            KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
        )
        if (mode != EmailAuthMode.RESET) {
            AuthField(
                password, { password = it }, R.string.email_auth_password, "email_auth_password",
                if (mode == EmailAuthMode.REGISTER) ContentType.NewPassword else ContentType.Password,
                KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                isPassword = true,
            )
        }
        message?.let {
            if (isError) {
                ErrorNotice(stringResource(it), Modifier.testTag("email_auth_message"))
            } else {
                Text(
                    stringResource(it),
                    style = MaterialTheme.typography.bodyMedium,
                    color = WawasanTheme.colors.statusSuccess,
                    modifier = Modifier.testTag("email_auth_message").announced(),
                )
            }
        }
        SoftButton(
            onClick = ::submit,
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("email_auth_submit"),
        ) {
            if (isBusy) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Text(
                    stringResource(
                        when (mode) {
                            EmailAuthMode.SIGN_IN -> R.string.email_auth_sign_in
                            EmailAuthMode.REGISTER -> R.string.email_auth_register
                            EmailAuthMode.RESET -> R.string.email_auth_reset
                        },
                    ),
                )
            }
        }
        if (mode == EmailAuthMode.SIGN_IN) {
            TextButton(modifier = Modifier.flushStart(), onClick = { switchTo(EmailAuthMode.RESET) }, enabled = !isBusy) {
                Text(stringResource(R.string.email_auth_forgot))
            }
            TextButton(modifier = Modifier.flushStart(), onClick = { switchTo(EmailAuthMode.REGISTER) }, enabled = !isBusy) {
                Text(stringResource(R.string.email_auth_no_account))
            }
        } else {
            TextButton(modifier = Modifier.flushStart(), onClick = { switchTo(EmailAuthMode.SIGN_IN) }, enabled = !isBusy) {
                Text(stringResource(R.string.email_auth_back))
            }
        }
    }
}

@StringRes
private fun EmailAuthResult.messageRes(): Int = when (this) {
    EmailAuthResult.WRONG_CREDENTIALS -> R.string.email_auth_wrong
    EmailAuthResult.EMAIL_IN_USE -> R.string.email_auth_in_use
    EmailAuthResult.WEAK_PASSWORD -> R.string.email_auth_weak_password
    EmailAuthResult.TOO_MANY_TRIES -> R.string.email_auth_too_many
    EmailAuthResult.OFFLINE -> R.string.email_auth_offline
    EmailAuthResult.SUCCESS, EmailAuthResult.FAILED -> R.string.email_auth_failed
}

@Composable
private fun AuthField(
    value: String,
    onValueChange: (String) -> Unit,
    @StringRes label: Int,
    tag: String,
    autofill: ContentType,
    keyboardOptions: KeyboardOptions,
    isPassword: Boolean = false,
) {
    var isVisible by remember { mutableStateOf(false) }
    WawasanField(
        value = value,
        onValueChange = onValueChange,
        label = stringResource(label),
        keyboardOptions = keyboardOptions,
        visualTransformation = if (isPassword && !isVisible) PasswordVisualTransformation() else VisualTransformation.None,
        trailingIcon = if (isPassword) {
            {
                IconButton(onClick = { isVisible = !isVisible }) {
                    Icon(
                        if (isVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        stringResource(if (isVisible) R.string.email_auth_hide else R.string.email_auth_show),
                    )
                }
            }
        } else {
            null
        },
        modifier = Modifier.fillMaxWidth().testTag(tag).semantics { contentType = autofill },
    )
}
