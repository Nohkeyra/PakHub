package com.example.feature.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.core.auth.EmailAuthHelper
import com.example.core.auth.EmailCodes
import com.example.core.auth.GoogleCredentialHelper
import com.example.core.auth.GoogleSignInOutcome
import com.example.core.designsystem.BusyMark
import com.example.core.designsystem.Button
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.LanguageSwitch
import com.example.core.designsystem.ThemeSwitch
import com.example.core.designsystem.WawasanBrandEmblem
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.WawasanTag
import com.example.ui.theme.WawasanTheme
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
    emailCodes: EmailCodes,
    lang: String,
    onToggleLanguage: () -> Unit,
    onSignedIn: () -> Unit,
    modifier: Modifier = Modifier,
    /** A finished booking waits for this sign-in. */
    isSending: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var usesPassword by rememberSaveable { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val genericErrorText = stringResource(id = R.string.auth_error_generic)

    // Attempt silent sign-in once for previously authorized accounts on this device.
    LaunchedEffect(Unit) {
        val signedIn = GoogleCredentialHelper.attemptAutoSignIn(context, credentialManager)
        if (signedIn) {
            onSignedIn()
        }
    }

    val backgroundGlow = Brush.radialGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            MaterialTheme.colorScheme.background,
        ),
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .background(backgroundGlow)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(
            modifier = Modifier.align(Alignment.TopEnd).padding(24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LanguageSwitch(onToggleLanguage)
            ThemeSwitch()
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 48.dp)
                .testTag("auth_screen"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            WawasanBrandEmblem(size = 156.dp)

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(id = R.string.app_name),
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                WawasanTag(stringResource(id = R.string.brand_tagline), isMarked = true)
            }

            WawasanSurfaceCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = stringResource(id = if (isSending) R.string.auth_send_heading else R.string.auth_screen_heading),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(id = if (isSending) R.string.auth_send_subtitle else R.string.auth_screen_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = WawasanTheme.colors.textMuted,
                        textAlign = TextAlign.Center,
                    )

                    AnimatedVisibility(visible = errorMessage != null) {
                        ErrorNotice(errorMessage.orEmpty())
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = {
                            if (isLoading) return@Button
                            isLoading = true
                            errorMessage = null
                            scope.launch {
                                when (
                                    val outcome = GoogleCredentialHelper.signInWithGoogleInteractive(
                                        context = context,
                                        credentialManager = credentialManager,
                                    )
                                ) {
                                    is GoogleSignInOutcome.Success -> {
                                        isLoading = false
                                        onSignedIn()
                                    }
                                    is GoogleSignInOutcome.Cancelled -> {
                                        isLoading = false
                                    }
                                    is GoogleSignInOutcome.Failure -> {
                                        isLoading = false
                                        errorMessage = genericErrorText
                                    }
                                }
                            }
                        },
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("google_sign_in_button"),
                    ) {
                        if (isLoading) {
                            BusyMark()
                            Spacer(modifier = Modifier.size(12.dp))
                            Text(
                                text = stringResource(id = R.string.auth_signing_in),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.size(12.dp))
                            Text(
                                text = stringResource(id = R.string.auth_google_button),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }

                    HorizontalDivider(color = WawasanTheme.colors.border)

                    // Google first, then a code by e-mail; the password is the way back for older accounts.
                    if (usesPassword) {
                        EmailAuthForm(onSubmit = EmailAuthHelper::submit, onSignedIn = onSignedIn)
                    } else {
                        EmailCodeForm(codes = emailCodes, lang = lang, onSignedIn = onSignedIn)
                    }
                    TextButton(
                        modifier = Modifier.testTag("auth_other_way"),
                        onClick = { usesPassword = !usesPassword },
                    ) {
                        Text(stringResource(if (usesPassword) R.string.auth_use_code else R.string.auth_use_password))
                    }
                }
            }
        }
    }
}
