package com.example

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.graphics.Point
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.localization.LocalizedContent
import com.example.domain.calendar.CalendarMonth
import com.example.domain.model.AdminVerificationState
import com.example.domain.model.AuthUiState
import com.example.domain.model.LiveDataState
import com.example.feature.lock.AppLock
import com.example.feature.lock.LockScreen
import com.example.feature.opener.Opener
import com.example.feature.opener.isOpenerDue
import com.example.feature.update.UpdateGate
import com.example.feature.welcome.GuestArea
import com.example.navigation.AppPlace
import com.example.navigation.AppShortcuts
import com.example.navigation.WawasanAppShell
import com.example.push.PushManager
import com.example.ui.AppViewModel
import com.example.ui.BookingViewModel
import com.example.ui.WorkspaceViewModel
import com.example.ui.theme.RestoranWawasanTheme
import com.example.widget.OrderWidgets
import com.example.widget.WidgetLooks
import com.example.widget.WidgetPadding
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var requestedOrderId by mutableStateOf<String?>(null)
    private var requestedPlace by mutableStateOf<AppPlace?>(null)

    /** A guest finished a booking and is signing in to send it. */
    private var isBookingWaiting by mutableStateOf(false)

    private var isPictureReady = false

    /** Android's opening picture stays until ours can take its place, but never longer than [PICTURE_WAIT_MS]. */
    private fun keepOpeningPicture() {
        val view = findViewById<View>(android.R.id.content)
        val from = SystemClock.uptimeMillis()
        view.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (!isPictureReady && SystemClock.uptimeMillis() - from < PICTURE_WAIT_MS) return false
                view.viewTreeObserver.removeOnPreDrawListener(this)
                return true
            }
        })
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readRequest(intent)
    }

    private fun readRequest(intent: Intent) {
        requestedOrderId = orderIdFrom(intent)
        // The server's own alert arrives with its action beside the message when the app was closed.
        requestedPlace = AppPlace.of(intent.getStringExtra(EXTRA_PLACE))
            ?: AppPlace.HEALTH.takeIf { intent.getStringExtra("action") == "diagnostics" }
        saveWidgetPosition(intent)
    }

    /** A tap on a widget's header says where that widget lies, so its frosted glass shows the right part of the wallpaper. */
    private fun saveWidgetPosition(intent: Intent) {
        val header = intent.sourceBounds ?: return
        val id = intent.getIntExtra(EXTRA_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (WidgetLooks.kindOf(this, id) == null) return
        val padding = (WidgetPadding * resources.displayMetrics.density).roundToInt()
        WidgetLooks.savePosition(this, id, Point(header.left - padding, header.top - padding))
        lifecycleScope.launch { OrderWidgets.redraw(applicationContext) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) readRequest(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        val container = (application as WawasanApplication).appContainer

        val isNewStart = savedInstanceState == null
        keepOpeningPicture()
        setContent {
            val appViewModel: AppViewModel = viewModel(
                factory = AppViewModel.Factory(
                    preferencesRepository = container.preferencesRepository,
                    authRepository = container.authRepository,
                ),
            )
            var isUnlocked by remember { mutableStateOf(!AppLock.isEnabled(this)) }
            var stoppedAt by remember { mutableLongStateOf(0L) }
            val lockTitle = stringResource(R.string.lock_title)
            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { AppLock.hideFromRecents(this@MainActivity) }
            LifecycleEventEffect(Lifecycle.Event.ON_STOP) { stoppedAt = SystemClock.elapsedRealtime() }
            LifecycleEventEffect(Lifecycle.Event.ON_START) {
                val wasAway = stoppedAt > 0 && SystemClock.elapsedRealtime() - stoppedAt > AppLock.RELOCK_AFTER_MS
                if (wasAway && AppLock.isEnabled(this@MainActivity)) isUnlocked = false
            }
            val storedPrefs by appViewModel.uiPreferences.collectAsStateWithLifecycle()
            val uiPrefs = storedPrefs ?: return@setContent
            val today = remember { CalendarMonth.todayKey() }
            val isOpenerDue = remember { isOpenerDue(this, intent, isNewStart, uiPrefs.openerDay, today) }
            val authState by appViewModel.authState.collectAsStateWithLifecycle()
            val backendHealth by appViewModel.backendHealth.collectAsStateWithLifecycle()
            val isSigningOut by appViewModel.isSigningOut.collectAsStateWithLifecycle()
            val signOutAllError by appViewModel.signOutAllError.collectAsStateWithLifecycle()

            val context = LocalContext.current
            val credentialManager = remember(context) { CredentialManager.create(context) }

            val isDark = uiPrefs.themeMode.isDark(LocalConfiguration.current)
            SideEffect {
                val style = if (isDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            LaunchedEffect(uiPrefs.keepsScreenOn) {
                val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                if (uiPrefs.keepsScreenOn) window.addFlags(flag) else window.clearFlags(flag)
            }
            LaunchedEffect(uiPrefs.isFullScreen) {
                val bars = WindowCompat.getInsetsController(window, window.decorView)
                bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                val clock = WindowInsetsCompat.Type.statusBars()
                if (uiPrefs.isFullScreen) bars.hide(clock) else bars.show(clock)
            }

            // Also on sign-out, so the home screen does not keep the orders of the last account.
            val signedInUid = (authState as? AuthUiState.Authenticated)?.session?.uid
            LaunchedEffect(uiPrefs.themeMode, uiPrefs.language, signedInUid) { OrderWidgets.redraw(applicationContext) }
            LaunchedEffect(signedInUid, isBookingWaiting) {
                if (signedInUid != null && isBookingWaiting) {
                    isBookingWaiting = false
                    requestedPlace = AppPlace.BOOKING
                }
            }
            val adminState = (authState as? AuthUiState.Authenticated)?.session?.adminState
            LaunchedEffect(uiPrefs.language, signedInUid, adminState) {
                val places = when {
                    signedInUid == null -> AppPlace.forGuest
                    adminState is AdminVerificationState.AdminVerified -> AppPlace.forAdmin
                    adminState is AdminVerificationState.NotAdmin -> AppPlace.forCustomer
                    // Not known yet, or no connection: what stood there last time stays.
                    else -> return@LaunchedEffect
                }
                AppShortcuts.show(applicationContext, places, uiPrefs.language)
            }
            LaunchedEffect(signedInUid, adminState) {
                val isKnown = adminState is AdminVerificationState.NotAdmin || adminState is AdminVerificationState.AdminVerified
                if (signedInUid != null && isKnown) PushManager.nameDevice(applicationContext)
            }

            LocalizedContent(uiPrefs.language, uiPrefs.textSize.scale) {
                RestoranWawasanTheme(uiPrefs.themeMode, appViewModel::toggleThemeMode, uiPrefs.vibrates) {
                    Opener(
                        isDue = isOpenerDue,
                        onReady = { isPictureReady = true },
                        onSeen = { appViewModel.changePreferences { it.copy(openerDay = today) } },
                        hasSound = uiPrefs.hasOpenerSound,
                    ) { isInView ->
                        if (!isUnlocked) {
                            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                                // The phone asks for the finger only once the lock can be seen.
                                if (isInView) LockScreen(onUnlock = { AppLock.ask(this@MainActivity, lockTitle) { isUnlocked = true } })
                            }
                            return@Opener
                        }
                        UpdateGate(container.appUpdates, uiPrefs.language) {
                            when (val state = authState) {
                                is AuthUiState.Unauthenticated -> {
                                    GuestArea(
                                        container = container,
                                        preferences = uiPrefs,
                                        onChangePreferences = appViewModel::changePreferences,
                                        onToggleLanguage = appViewModel::toggleLanguage,
                                        onSignedIn = appViewModel::verifySessionWithBackend,
                                        isBookingRequested = requestedPlace == AppPlace.BOOKING,
                                        onRequestedBookingOpened = { requestedPlace = null },
                                        onBookingWaits = { isBookingWaiting = it },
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
                                        val deletedOrders by workspaceViewModel.deletedOrders.collectAsStateWithLifecycle()
                                        val presetsState by workspaceViewModel.presetsState.collectAsStateWithLifecycle()
                                        val profileState by workspaceViewModel.profileState.collectAsStateWithLifecycle()
                                        val pdfViewerState by workspaceViewModel.pdfViewerState.collectAsStateWithLifecycle()
                                        val emailPreviewState by workspaceViewModel.emailPreviewState.collectAsStateWithLifecycle()
                                        val paymentAdviceState by workspaceViewModel.paymentAdviceState.collectAsStateWithLifecycle()
                                        val reviewingAdviceId by workspaceViewModel.reviewingAdviceId.collectAsStateWithLifecycle()
                                        val unreviewedAdviceCount by workspaceViewModel.unreviewedAdviceCount.collectAsStateWithLifecycle()
                                        val isActionRunning by workspaceViewModel.isActionRunning.collectAsStateWithLifecycle()
                                        val actionFeedback by workspaceViewModel.actionFeedback.collectAsStateWithLifecycle()
                                        val whatsappLink by workspaceViewModel.whatsappLink.collectAsStateWithLifecycle()
                                        val msgWhatsappMissing = androidx.compose.ui.res.stringResource(R.string.admin_whatsapp_missing)
                                        LaunchedEffect(whatsappLink) {
                                            val link = whatsappLink ?: return@LaunchedEffect
                                            val opened = try {
                                                startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(link)))
                                                true
                                            } catch (_: android.content.ActivityNotFoundException) {
                                                false
                                            }
                                            workspaceViewModel.whatsappLinkHandled(opened, msgWhatsappMissing)
                                        }

                                        val msgStatusUpdated = androidx.compose.ui.res.stringResource(R.string.admin_feedback_status_updated)
                                        val msgPaid = androidx.compose.ui.res.stringResource(R.string.admin_feedback_payment_paid)
                                        val msgUnpaid = androidx.compose.ui.res.stringResource(R.string.admin_feedback_payment_unpaid)
                                        val msgDeliveryUpdated = androidx.compose.ui.res.stringResource(R.string.admin_feedback_delivery_updated)
                                        val msgEmailQueued = androidx.compose.ui.res.stringResource(R.string.admin_feedback_email_queued)
                                        val msgWhatsappSent = androidx.compose.ui.res.stringResource(R.string.admin_feedback_whatsapp_sent)
                                        val msgAdviceReviewed = androidx.compose.ui.res.stringResource(R.string.advice_feedback_reviewed)
                                        val msgAdviceDeleted = androidx.compose.ui.res.stringResource(R.string.advice_feedback_deleted)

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
                                            requestedOrderId = requestedOrderId,
                                            onRequestedOrderOpened = { requestedOrderId = null },
                                            requestedPlace = requestedPlace,
                                            onRequestedPlaceOpened = { requestedPlace = null },
                                            container = container,
                                            onBookFrom = bookingViewModel::startFrom,
                                            session = state.session,
                                            backendHealth = backendHealth,
                                            ordersState = ordersState,
                                            deletedOrders = deletedOrders,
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
                                            preferences = uiPrefs,
                                            onChangePreferences = appViewModel::changePreferences,
                                            onRetryVerifyRole = appViewModel::verifySessionWithBackend,
                                            onCheckBackendHealth = appViewModel::checkBackendHealth,
                                            onRetryFirestoreSync = {
                                                workspaceViewModel.restartListeners(uid, state.session.adminState)
                                            },
                                            onRefreshPaymentAdvice = workspaceViewModel::loadPaymentAdvice,
                                            onMarkPaymentAdviceReviewed = { id ->
                                                workspaceViewModel.markPaymentAdviceReviewed(id, msgAdviceReviewed)
                                            },
                                            onDeletePaymentAdvice = { id ->
                                                workspaceViewModel.deletePaymentAdvice(id, msgAdviceDeleted)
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
                                            onOpenPaymentReminder = workspaceViewModel::openPaymentReminder,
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
                                                appViewModel.signOutCurrentDevice(credentialManager) { container.leaveDevice() }
                                            },
                                            onSignOutAllDevices = {
                                                appViewModel.signOutAllDevices(credentialManager) { container.leaveDevice() }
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
    }

    companion object {
        /** Same key as the data of the server's push messages, which Android passes on when one is tapped. */
        const val EXTRA_ORDER_ID = "orderId"
        const val EXTRA_PLACE = "place"
        const val EXTRA_WIDGET_ID = "widget_id"
        private const val PICTURE_WAIT_MS = 1_000L

        /** Any app can start this exported activity, so only an id shaped like a Firestore order id is used. */
        private val ORDER_ID = Regex("^[A-Za-z0-9_-]{1,100}$")
        private val APP_LINK_HOSTS = setOf(
            "restoran-wawasan.web.app",
            "restoran-wawasan.firebaseapp.com",
            "restoran-wawasan-bio.onrender.com",
            "wawasanhub.vercel.app",
            "pu-tau.vercel.app",
        )

        fun orderIdFrom(intent: Intent?): String? {
            intent ?: return null
            intent.getStringExtra(EXTRA_ORDER_ID)?.takeIf { ORDER_ID.matches(it) }?.let { return it }
            return orderIdFromUri(intent.data)
        }

        fun orderIdFromUri(uri: Uri?): String? {
            if (uri == null || uri.scheme?.lowercase() != "https") return null
            val host = uri.host?.lowercase() ?: return null
            if (host !in APP_LINK_HOSTS) return null
            uri.getQueryParameter(EXTRA_ORDER_ID)?.takeIf { ORDER_ID.matches(it) }?.let { return it }
            val segments = uri.pathSegments.orEmpty()
            val candidate = when {
                segments.size >= 2 && (segments[0] == "orders" || segments[0] == "order") -> segments[1]
                else -> null
            }
            return candidate?.takeIf { ORDER_ID.matches(it) }
        }
    }
}
