package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.localization.LocalizedContent
import com.example.domain.model.AuthUiState
import com.example.feature.auth.AuthScreen
import com.example.navigation.WawasanAppShell
import com.example.domain.model.LiveDataState
import com.example.ui.BookingViewModel
import com.example.ui.AppViewModel
import com.example.ui.WorkspaceViewModel
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.RestoranWawasanTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        val container = (application as WawasanApplication).appContainer

        setContent {
            val appViewModel: AppViewModel = viewModel(
                factory = AppViewModel.Factory(
                    preferencesRepository = container.preferencesRepository,
                    authRepository = container.authRepository,
                    firebaseGateway = container.firebaseGateway,
                ),
            )
            val uiPrefs by appViewModel.uiPreferences.collectAsStateWithLifecycle()
            val authState by appViewModel.authState.collectAsStateWithLifecycle()
            val backendHealth by appViewModel.backendHealth.collectAsStateWithLifecycle()
            val isSigningOut by appViewModel.isSigningOut.collectAsStateWithLifecycle()
            val signOutAllError by appViewModel.signOutAllError.collectAsStateWithLifecycle()

            val context = LocalContext.current
            val credentialManager = remember(context) { CredentialManager.create(context) }

            SideEffect {
                val style = if (uiPrefs.themeMode == AppThemeMode.DARK) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            LocalizedContent(language = uiPrefs.language) {
                RestoranWawasanTheme(themeMode = uiPrefs.themeMode) {
                    when (val state = authState) {
                        is AuthUiState.Unauthenticated -> {
                            AuthScreen(
                                themeMode = uiPrefs.themeMode,
                                language = uiPrefs.language,
                                onToggleTheme = appViewModel::toggleThemeMode,
                                onToggleLanguage = appViewModel::toggleLanguage,
                                onSignedIn = appViewModel::verifySessionWithBackend,
                            )
                        }
                        is AuthUiState.Authenticated -> {
                            val uid = state.session.uid
                            key(uid) {
                                val workspaceViewModel: WorkspaceViewModel = viewModel(
                                    key = "workspace_$uid",
                                    factory = WorkspaceViewModel.Factory(
                                        orderRepository = container.orderRepository,
                                        clientDirectoryRepository = container.clientDirectoryRepository,
                                        pdfDocumentRepository = container.pdfDocumentRepository,
                                        adminActionRepository = container.adminActionRepository,
                                        bookingRepository = container.bookingRepository,
                                    ),
                                )
                                val bookingViewModel: BookingViewModel = viewModel(
                                    key = "booking_$uid",
                                    factory = BookingViewModel.Factory(
                                        uid = uid,
                                        repository = container.bookingRepository,
                                        draftStore = container.bookingDraftStore,
                                    ),
                                )
                                val bookingState by bookingViewModel.state.collectAsStateWithLifecycle()
                                val ordersState by workspaceViewModel.ordersState.collectAsStateWithLifecycle()
                                val dashboardSummary by workspaceViewModel.dashboardSummary.collectAsStateWithLifecycle()
                                val presetsState by workspaceViewModel.presetsState.collectAsStateWithLifecycle()
                                val profileState by workspaceViewModel.profileState.collectAsStateWithLifecycle()
                                val pdfViewerState by workspaceViewModel.pdfViewerState.collectAsStateWithLifecycle()
                                val emailPreviewState by workspaceViewModel.emailPreviewState.collectAsStateWithLifecycle()
                                val paymentAdviceState by workspaceViewModel.paymentAdviceState.collectAsStateWithLifecycle()
                                val reviewingAdviceId by workspaceViewModel.reviewingAdviceId.collectAsStateWithLifecycle()
                                val unreviewedAdviceCount by workspaceViewModel.unreviewedAdviceCount.collectAsStateWithLifecycle()
                                val isActionRunning by workspaceViewModel.isActionRunning.collectAsStateWithLifecycle()
                                val actionFeedback by workspaceViewModel.actionFeedback.collectAsStateWithLifecycle()

                                val msgStatusUpdated = androidx.compose.ui.res.stringResource(R.string.admin_feedback_status_updated)
                                val msgPaid = androidx.compose.ui.res.stringResource(R.string.admin_feedback_payment_paid)
                                val msgUnpaid = androidx.compose.ui.res.stringResource(R.string.admin_feedback_payment_unpaid)
                                val msgDeliveryUpdated = androidx.compose.ui.res.stringResource(R.string.admin_feedback_delivery_updated)
                                val msgEmailQueued = androidx.compose.ui.res.stringResource(R.string.admin_feedback_email_queued)
                                val msgWhatsappSent = androidx.compose.ui.res.stringResource(R.string.admin_feedback_whatsapp_sent)
                                val msgAdviceReviewed = androidx.compose.ui.res.stringResource(R.string.advice_feedback_reviewed)

                                val msgCancelSent = androidx.compose.ui.res.stringResource(R.string.customer_feedback_cancel_sent)
                                val msgReminded = androidx.compose.ui.res.stringResource(R.string.customer_feedback_reminded)

                                LaunchedEffect(uid, profileState) {
                                    // Wait for the profile: its name comes before the account name.
                                    if (profileState is LiveDataState.Loading) return@LaunchedEffect
                                    bookingViewModel.prefill(
                                        profile = (profileState as? LiveDataState.Ready)?.data,
                                        accountName = state.session.displayName,
                                        accountEmail = state.session.email,
                                    )
                                }

                                LaunchedEffect(uid) {
                                    appViewModel.verifySessionWithBackend()
                                    appViewModel.checkBackendHealth()
                                }

                                // Bind Firestore listeners only AFTER backend role verification settles
                                // (ensures `claimsUpdated` token refresh completes before admin query).
                                LaunchedEffect(uid, state.session.adminState) {
                                    workspaceViewModel.bindSession(
                                        uid = uid,
                                        adminState = state.session.adminState,
                                    )
                                }

                                WawasanAppShell(
                                    session = state.session,
                                    backendHealth = backendHealth,
                                    ordersState = ordersState,
                                    dashboardSummary = dashboardSummary,
                                    presetsState = presetsState,
                                    profileState = profileState,
                                    bookingState = bookingState,
                                    bookingActions = bookingViewModel,
                                    pdfViewerState = pdfViewerState,
                                    emailPreviewState = emailPreviewState,
                                    paymentAdviceState = paymentAdviceState,
                                    reviewingAdviceId = reviewingAdviceId,
                                    unreviewedAdviceCount = unreviewedAdviceCount,
                                    isActionRunning = isActionRunning,
                                    actionFeedback = actionFeedback,
                                    isSigningOut = isSigningOut,
                                    signOutAllError = signOutAllError,
                                    themeMode = uiPrefs.themeMode,
                                    language = uiPrefs.language,
                                    environment = appViewModel.environment,
                                    onSelectTheme = appViewModel::setThemeMode,
                                    onToggleTheme = appViewModel::toggleThemeMode,
                                    onSelectLanguage = appViewModel::setLanguage,
                                    onToggleLanguage = appViewModel::toggleLanguage,
                                    onRetryVerifyRole = appViewModel::verifySessionWithBackend,
                                    onCheckBackendHealth = appViewModel::checkBackendHealth,
                                    onRetryFirestoreSync = {
                                        workspaceViewModel.restartListeners(uid, state.session.adminState)
                                    },
                                    onRefreshPaymentAdvice = workspaceViewModel::loadPaymentAdvice,
                                    onMarkPaymentAdviceReviewed = { id ->
                                        workspaceViewModel.markPaymentAdviceReviewed(id, msgAdviceReviewed)
                                    },
                                    onOpenOfficialPdf = workspaceViewModel::openOfficialPdf,
                                    onSwitchPdfLanguage = workspaceViewModel::switchPdfLanguage,
                                    onRetryPdfDownload = workspaceViewModel::retryPdfDownload,
                                    onClosePdfViewer = workspaceViewModel::closePdfViewer,
                                    onUpdateOrderStatus = { order, target ->
                                        workspaceViewModel.updateOrderStatus(order, target, msgStatusUpdated)
                                    },
                                    onTogglePaymentStatus = { order, markPaid ->
                                        workspaceViewModel.updatePaymentStatus(
                                            order = order,
                                            markPaid = markPaid,
                                            successLabel = if (markPaid) msgPaid else msgUnpaid,
                                        )
                                    },
                                    onUpdateDeliveryStage = { order, stage ->
                                        workspaceViewModel.updateDeliveryStage(order, stage, msgDeliveryUpdated)
                                    },
                                    onOpenEmailComposer = workspaceViewModel::openInvoiceEmailComposer,
                                    onPrepareEmailPreview = workspaceViewModel::createInvoiceEmailPreview,
                                    onInspectEmailPreviewPdf = workspaceViewModel::inspectEmailPreviewPdf,
                                    onConfirmSendEmail = { order, preview ->
                                        workspaceViewModel.confirmSendInvoiceEmail(order, preview, msgEmailQueued)
                                    },
                                    onDismissEmailPreview = workspaceViewModel::dismissEmailPreview,
                                    onSendWhatsapp = { order, phone, lang ->
                                        workspaceViewModel.sendInvoiceWhatsapp(order, phone, lang, msgWhatsappSent)
                                    },
                                    onRequestCancellation = { order ->
                                        workspaceViewModel.requestCancellation(order, msgCancelSent)
                                    },
                                    onRemindRestaurant = { order ->
                                        workspaceViewModel.remindRestaurant(order, msgReminded)
                                    },
                                    onDismissFeedback = workspaceViewModel::dismissFeedback,
                                    onSignOutCurrentDevice = {
                                        appViewModel.signOutCurrentDevice(credentialManager)
                                    },
                                    onSignOutAllDevices = {
                                        appViewModel.signOutAllDevices(credentialManager)
                                    },
                                    onDismissSignOutAllError = appViewModel::dismissSignOutAllError,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
