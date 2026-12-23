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
import com.example.di.AppContainer
import com.example.feature.auth.AuthScreen
import com.example.feature.booking.BookingScreen
import com.example.ui.BookingViewModel
import com.example.ui.theme.AppThemeMode

private enum class GuestPage { WELCOME, BOOKING, SIGN_IN }

/** Everything that works without an account. A booking made here continues after signing in. */
@Composable
fun GuestArea(
    container: AppContainer,
    themeMode: AppThemeMode,
    language: AppLanguage,
    onToggleTheme: () -> Unit,
    onToggleLanguage: () -> Unit,
    onSignedIn: () -> Unit,
    isBookingRequested: Boolean = false,
    onRequestedBookingOpened: () -> Unit = {},
) {
    var page by rememberSaveable { mutableStateOf(GuestPage.WELCOME) }
    LaunchedEffect(isBookingRequested) {
        if (isBookingRequested) {
            page = GuestPage.BOOKING
            onRequestedBookingOpened()
        }
    }
    // Declared first: the booking steps add their own back handler, which then wins.
    BackHandler(enabled = page != GuestPage.WELCOME) { page = GuestPage.WELCOME }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (page) {
            GuestPage.WELCOME -> Box {
                WelcomeScreen(
                    themeMode = themeMode,
                    language = language,
                    onToggleTheme = onToggleTheme,
                    onToggleLanguage = onToggleLanguage,
                    onBook = { page = GuestPage.BOOKING },
                    onSignIn = { page = GuestPage.SIGN_IN },
                )
            }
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
                        page = GuestPage.SIGN_IN
                    }
                }
                Box(Modifier.safeDrawingPadding()) {
                    BookingScreen(state, model, language, onViewOrders = { page = GuestPage.SIGN_IN })
                }
            }
            GuestPage.SIGN_IN -> AuthScreen(
                themeMode = themeMode,
                language = language,
                onToggleTheme = onToggleTheme,
                onToggleLanguage = onToggleLanguage,
                onSignedIn = onSignedIn,
            )
        }
    }
}
