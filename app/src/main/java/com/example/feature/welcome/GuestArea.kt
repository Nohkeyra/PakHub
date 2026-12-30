package com.example.feature.welcome

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.localization.AppLanguage
import com.example.core.preferences.UiPreferences
import com.example.di.AppContainer
import com.example.feature.auth.AuthScreen
import com.example.feature.booking.BookingScreen
import com.example.feature.diagnostics.SelfTestScreen
import com.example.feature.help.HelpScreen
import com.example.feature.settings.SettingsScreen
import com.example.ui.BookingViewModel

private enum class GuestPage { WELCOME, BOOKING, SIGN_IN, SETTINGS, HELP, SELF_TEST }

/** Everything that works without an account. A booking made here continues after signing in. */
@Composable
fun GuestArea(
    container: AppContainer,
    preferences: UiPreferences,
    onChangePreferences: ((UiPreferences) -> UiPreferences) -> Unit,
    onToggleLanguage: () -> Unit,
    onSignedIn: () -> Unit,
    isBookingRequested: Boolean = false,
    onRequestedBookingOpened: () -> Unit = {},
    /** True while a finished booking waits for the sign-in, so it opens again afterwards. */
    onBookingWaits: (Boolean) -> Unit = {},
) {
    var page by rememberSaveable { mutableStateOf(GuestPage.WELCOME) }
    var isSending by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(isSending) { onBookingWaits(isSending) }
    LaunchedEffect(isBookingRequested) {
        if (isBookingRequested) {
            page = GuestPage.BOOKING
            onRequestedBookingOpened()
        }
    }
    // Declared first: the booking steps add their own back handler, which then wins.
    val goBack = {
        page = when {
            page == GuestPage.HELP || page == GuestPage.SELF_TEST -> GuestPage.SETTINGS
            page == GuestPage.SIGN_IN && isSending -> GuestPage.BOOKING
            else -> GuestPage.WELCOME
        }
        isSending = false
    }
    BackHandler(enabled = page != GuestPage.WELCOME, onBack = goBack)

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (page) {
            GuestPage.WELCOME -> WelcomeScreen(
                onToggleLanguage = onToggleLanguage,
                onSettings = { page = GuestPage.SETTINGS },
                onBook = { page = GuestPage.BOOKING },
                onSignIn = { page = GuestPage.SIGN_IN },
            )
            GuestPage.SETTINGS -> Box(Modifier.safeDrawingPadding()) {
                val update by container.appUpdates.state.collectAsStateWithLifecycle()
                SettingsScreen(
                    preferences, onChangePreferences, goBack,
                    onHelp = { page = GuestPage.HELP }, update = update, onCheckUpdate = container.appUpdates::check,
                    onSelfTest = { page = GuestPage.SELF_TEST },
                )
            }
            GuestPage.SELF_TEST -> Box(Modifier.safeDrawingPadding()) { SelfTestScreen(container, uid = null, goBack) }
            GuestPage.HELP -> Box(Modifier.safeDrawingPadding()) { HelpScreen(goBack) }
            GuestPage.BOOKING -> {
                val model: BookingViewModel = viewModel(
                    key = "booking_${BookingViewModel.GUEST_UID}",
                    factory = BookingViewModel.Factory(
                        BookingViewModel.GUEST_UID,
                        container.bookingRepository,
                        container.bookingDraftStore,
                    ),
                )
                val state by model.state.collectAsStateWithLifecycle()
                LaunchedEffect(state.needsSignIn) {
                    if (state.needsSignIn) {
                        model.signInOpened()
                        isSending = true
                        page = GuestPage.SIGN_IN
                    }
                }
                Box(Modifier.safeDrawingPadding()) {
                    BookingScreen(state, model, preferences.language, onViewOrders = { page = GuestPage.SIGN_IN }, isGuest = true)
                }
            }
            GuestPage.SIGN_IN -> AuthScreen(
                emailCodes = container.emailCodes,
                lang = if (preferences.language == AppLanguage.ENGLISH) "en" else "bm",
                onToggleLanguage = onToggleLanguage,
                onSignedIn = onSignedIn,
                isSending = isSending,
            )
        }
    }
}
