package com.example.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.core.auth.GoogleCredentialHelper
import com.example.core.auth.GoogleSignInOutcome
import com.example.core.designsystem.Button
import com.example.core.designsystem.DONE_MILLIS
import com.example.core.designsystem.SoftButton
import com.example.core.designsystem.WawasanBrandEmblem
import com.example.core.designsystem.WawasanMotion
import com.example.core.designsystem.failureTextRes
import com.example.core.diagnostics.CrashLog
import com.example.core.localization.AppLanguage
import com.example.core.preferences.UiPreferences
import com.example.data.remote.InvoiceEmailPreviewPayloadDto
import com.example.data.repository.CollectorSubmission
import com.example.data.repository.MapPoint
import com.example.data.repository.RemoteCalendarServer
import com.example.di.AppContainer
import com.example.domain.billing.InvoiceRecipients
import com.example.domain.booking.BookingDraft
import com.example.domain.booking.Reorder
import com.example.domain.delivery.arrivesAt
import com.example.domain.model.AdminVerificationState
import com.example.domain.model.AuthenticatedSession
import com.example.domain.model.BackendHealthState
import com.example.domain.model.CompanyPresetRecord
import com.example.domain.model.DocumentFilter
import com.example.domain.model.LiveDataState
import com.example.domain.model.OfficialPdfType
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.domain.model.PaymentAdviceItem
import com.example.domain.model.PdfViewerUiState
import com.example.domain.model.UserProfileRecord
import com.example.feature.advice.PaymentAdviceScreen
import com.example.feature.auth.EmailCodeDialog
import com.example.feature.billing.ConsolidatedScreen
import com.example.feature.billing.PricingScreen
import com.example.feature.booking.BookingScreen
import com.example.feature.calendar.CalendarScreen
import com.example.feature.calendar.NoteActions
import com.example.feature.clients.ClientsScreen
import com.example.feature.conflicts.ConflictsScreen
import com.example.feature.deleted.DeletedOrdersScreen
import com.example.feature.dashboard.DashboardScreen
import com.example.feature.debts.DebtsScreen
import com.example.feature.delivery.TrackingScreen
import com.example.feature.diagnostics.SelfTestScreen
import com.example.feature.documents.AdminEmailPreviewDialog
import com.example.feature.documents.DocumentsScreen
import com.example.feature.documents.OfficialPdfViewerOverlay
import com.example.feature.documents.OrderExtraActions
import com.example.feature.documents.OrderMessageActions
import com.example.feature.documents.OrderMessageScreen
import com.example.feature.documents.OrderPage
import com.example.feature.documents.RevisionsScreen
import com.example.feature.help.HelpScreen
import com.example.feature.home.CustomerHomeScreen
import com.example.feature.inbox.InboxBell
import com.example.feature.inbox.InboxScreen
import com.example.feature.kitchen.KitchenScreen
import com.example.feature.menuadmin.DishPhoto
import com.example.feature.menuadmin.MenuAdminScreen
import com.example.feature.more.DiagnosticsScreen
import com.example.feature.more.MoreMenu
import com.example.feature.more.MoreScreen
import com.example.feature.more.shareOrdersCsv
import com.example.feature.profile.ProfileScreen
import com.example.feature.profile.SavedLocationActions
import com.example.feature.settings.AccountSettings
import com.example.feature.settings.SettingsScreen
import com.example.ui.AccountViewModel
import com.example.ui.AdminFeedbackMessage
import com.example.ui.BookingActions
import com.example.ui.BookingUiState
import com.example.ui.CalendarViewModel
import com.example.ui.ConflictsViewModel
import com.example.ui.ConsolidatedViewModel
import com.example.ui.InboxViewModel
import com.example.ui.InvoiceEmailPreviewUiState
import com.example.ui.LocationMessage
import com.example.ui.MenuAdminViewModel
import com.example.ui.OrderActionViewModel
import com.example.ui.OrderMessageViewModel
import com.example.ui.PricingViewModel
import com.example.ui.RevisionsViewModel
import com.example.ui.theme.WawasanTheme
import com.example.widget.OrderWidgets
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun WawasanAppShell(
    container: AppContainer,
    onBookFrom: ((BookingDraft) -> BookingDraft) -> Unit,
    requestedOrderId: String?,
    onRequestedOrderOpened: () -> Unit,
    requestedPlace: AppPlace?,
    onRequestedPlaceOpened: () -> Unit,
    session: AuthenticatedSession,
    backendHealth: BackendHealthState,
    ordersState: LiveDataState<List<OrderRecord>>,
    /** What the admin deleted, to bring back. */
    deletedOrders: List<OrderRecord>,
    presetsState: LiveDataState<List<CompanyPresetRecord>>,
    profileState: LiveDataState<UserProfileRecord?>,
    bookingState: BookingUiState,
    bookingActions: BookingActions,
    pdfViewerState: PdfViewerUiState,
    emailPreviewState: InvoiceEmailPreviewUiState,
    paymentAdviceState: LiveDataState<List<PaymentAdviceItem>>,
    reviewingAdviceId: String?,
    unreviewedAdviceCount: Int,
    isActionRunning: Boolean,
    actionFeedback: AdminFeedbackMessage?,
    isSigningOut: Boolean,
    signOutAllError: Boolean,
    preferences: UiPreferences,
    onChangePreferences: ((UiPreferences) -> UiPreferences) -> Unit,
    onRetryVerifyRole: () -> Unit,
    onCheckBackendHealth: () -> Unit,
    onRetryFirestoreSync: () -> Unit,
    onRefreshPaymentAdvice: () -> Unit,
    onMarkPaymentAdviceReviewed: (String) -> Unit,
    onDeletePaymentAdvice: (String) -> Unit = {},
    onOpenOfficialPdf: (OrderRecord, OfficialPdfType, String) -> Unit,
    onSwitchPdfLanguage: (String) -> Unit,
    onRetryPdfDownload: () -> Unit,
    onClosePdfViewer: () -> Unit,
    onUpdateOrderStatus: (OrderRecord, OrderStatus) -> Unit,
    onTogglePaymentStatus: (OrderRecord, Boolean) -> Unit,
    onUpdateDeliveryStage: (OrderRecord, String) -> Unit,
    onOpenEmailComposer: (OrderRecord) -> Unit,
    onOpenPaymentReminder: (OrderRecord, lang: String) -> Unit,
    onPrepareEmailPreview: (OrderRecord, InvoiceRecipients, String, String, CollectorSubmission) -> Unit,
    onInspectEmailPreviewPdf: (OrderRecord, InvoiceEmailPreviewPayloadDto, String) -> Unit,
    onConfirmSendEmail: (OrderRecord, InvoiceEmailPreviewPayloadDto) -> Unit,
    onDismissEmailPreview: () -> Unit,
    onSendWhatsapp: (OrderRecord, String, String) -> Unit,
    onRequestCancellation: (OrderRecord) -> Unit,
    onRemindRestaurant: (OrderRecord) -> Unit,
    onDismissFeedback: () -> Unit,
    onSignOutCurrentDevice: () -> Unit,
    onSignOutAllDevices: () -> Unit,
    onDismissSignOutAllError: () -> Unit,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    // A crash report says which screen it was on.
    SideEffect { CrashLog.screen = currentRoute.orEmpty() }
    val isAdmin = session.adminState is AdminVerificationState.AdminVerified

    // Do not compose either role workspace until the backend classifies this identity.
    if (session.adminState !is AdminVerificationState.AdminVerified &&
        session.adminState !is AdminVerificationState.NotAdmin
    ) {
        Box(Modifier.fillMaxSize().testTag("role_verification_gate"), contentAlignment = Alignment.Center) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                val failed = session.adminState is AdminVerificationState.BackendUnreachable
                Text(
                    text = stringResource(if (failed) R.string.role_gate_failed else R.string.role_gate_checking),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
                if (failed) {
                    Button(onClick = onRetryVerifyRole) { Text(stringResource(R.string.action_retry)) }
                    SoftButton(onClick = onSignOutCurrentDevice, enabled = !isSigningOut) {
                        Text(stringResource(R.string.auth_sign_out))
                    }
                }
            }
        }
        return
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()
    val language = preferences.language
    val english = language == AppLanguage.ENGLISH
    val orders = (ordersState as? LiveDataState.Ready)?.data.orEmpty()
    val waiting = if (isAdmin) orders.count { it.isWaiting && !it.deletedByAdmin } else 0
    val waitingText = if (waiting > 0) pluralStringResource(R.plurals.nav_waiting, waiting, waiting) else null
    val account: AccountViewModel = viewModel(key = "account_${session.uid}") { AccountViewModel(container) }
    val accountState by account.state.collectAsStateWithLifecycle()
    val savedLocations = (profileState as? LiveDataState.Ready)?.let {
        SavedLocationActions(it.data?.savedLocations.orEmpty(), account::saveLocation, account::removeLocation)
    }
    val locationText = accountState.locationMessage?.let {
        stringResource(
            when (it) {
                LocationMessage.SAVED -> R.string.location_message_saved
                LocationMessage.REMOVED -> R.string.location_message_removed
                LocationMessage.FAILED -> R.string.location_message_failed
            },
        )
    }
    val conflicts: ConflictsViewModel = viewModel(key = "conflicts_${session.uid}") { ConflictsViewModel(container) }
    val conflictsState by conflicts.state.collectAsStateWithLifecycle()
    val inbox: InboxViewModel = viewModel(key = "inbox_${session.uid}") {
        InboxViewModel(
            fetch = { lang -> container.authedCaller.call { container.operationsApi.inbox(lang, it) } },
            sendRead = { container.authedCaller.call { container.operationsApi.markInboxRead(it) } },
        )
    }
    val inboxState by inbox.state.collectAsStateWithLifecycle()
    var openOrderId by rememberSaveable { mutableStateOf<String?>(null) }
    var openFilter by rememberSaveable { mutableStateOf<DocumentFilter?>(null) }
    val orderActions: OrderActionViewModel = viewModel(key = "orders_${session.uid}") { OrderActionViewModel(container) }
    val orderOutcome by orderActions.outcome.collectAsStateWithLifecycle()
    val isOrderActionRunning by orderActions.isRunning.collectAsStateWithLifecycle()

    LaunchedEffect(orderOutcome) {
        orderOutcome?.let {
            val text = context.getString(it.failure?.let(::failureTextRes) ?: it.done)
            snackbarHostState.showSnackbar(ShownMessage(text, isError = it.failure != null))
            orderActions.outcomeShown()
        }
    }
    LaunchedEffect(locationText) {
        locationText?.let {
            snackbarHostState.showSnackbar(ShownMessage(it, accountState.locationMessage == LocationMessage.FAILED))
            account.locationMessageShown()
        }
    }
    LaunchedEffect(session.uid, isAdmin, ordersState) {
        // Clear the previous role's widget cache before exposing the new workspace state.
        OrderWidgets.activateSession(context, session.uid, isAdmin)
        if (ordersState is LiveDataState.Ready) {
            OrderWidgets.show(context, session.uid, ordersState.data, isAdmin)
        }
        if (isAdmin) OrderWidgets.offerAdminWidgets(context)
    }

    val defaultPdfLang = if (language == AppLanguage.ENGLISH) "en" else "bm"

    LaunchedEffect(actionFeedback?.id) {
        val feedback = actionFeedback ?: return@LaunchedEffect
        val text = feedback.failure?.let { context.getString(failureTextRes(it)) } ?: feedback.text
        snackbarHostState.showSnackbar(ShownMessage(text, feedback.isError))
        onDismissFeedback()
    }

    val navigateToTopLevel: (WawasanDestination) -> Unit = { destination ->
        val isOnTab = topLevelNavItems.any { it.destination.route == navController.currentDestination?.route }
        if (!isOnTab && navController.previousBackStackEntry?.destination?.route == destination.route) {
            // A page opened from this tab: its tab leads back. Restoring would only open the page again.
            navController.popBackStack()
        } else {
            navController.navigate(destination.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val openOrder: (OrderRecord) -> Unit = { order ->
        openOrderId = order.id
        navigateToTopLevel(WawasanDestination.Documents)
    }
    // A widget row or a notification asked for one order.
    LaunchedEffect(requestedOrderId) {
        if (requestedOrderId != null) {
            openOrderId = requestedOrderId
            navigateToTopLevel(WawasanDestination.Documents)
            onRequestedOrderOpened()
        }
    }
    // The button of a widget, or a long press on the app's icon.
    LaunchedEffect(requestedPlace) {
        when (requestedPlace) {
            null -> return@LaunchedEffect
            AppPlace.BOOKING -> navigateToTopLevel(WawasanDestination.Booking)
            AppPlace.CALENDAR -> navigateToTopLevel(WawasanDestination.Calendar)
            AppPlace.DOCUMENTS -> navigateToTopLevel(WawasanDestination.Documents)
            AppPlace.HEALTH -> navController.navigate(WawasanDestination.Diagnostics.route) { launchSingleTop = true }
            AppPlace.WAITING -> {
                openFilter = DocumentFilter.PENDING
                navigateToTopLevel(WawasanDestination.Documents)
            }
            AppPlace.INBOX -> if (navController.currentDestination?.route == WawasanDestination.Inbox.route) {
                inbox.open(defaultPdfLang)
            } else {
                navController.navigate(WawasanDestination.Inbox.route)
            }
        }
        onRequestedPlaceOpened()
    }
    val bookFrom: ((BookingDraft) -> BookingDraft) -> Unit = { change ->
        onBookFrom(change)
        navigateToTopLevel(WawasanDestination.Booking)
    }
    val reorder: (OrderRecord) -> Unit = { order ->
        val menu = bookingState.menu
        bookFrom { Reorder.draftFrom(order, menu) }
    }
    val openTracking: (OrderRecord) -> Unit = {
        navController.navigate("${WawasanDestination.ROUTE_TRACKING}/${it.id}") { launchSingleTop = true }
    }
    val openTool: (WawasanDestination) -> Unit = { navController.navigate(it.route) { launchSingleTop = true } }
    val goBack: () -> Unit = { navController.popBackStack() }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            val useNavigationRail = maxWidth >= 600.dp
            // A phone on its side is as low as 320 dp: the five pages come before the emblem.
            val hasRoomForEmblem = maxHeight >= 480.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        val isError = (data.visuals as? ShownMessage)?.isError == true
                        Snackbar(
                            snackbarData = data,
                            containerColor = if (isError) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                WawasanTheme.colors.surfaceElevated
                            },
                            contentColor = if (isError) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            tonalElevation = 0.dp,
                        ) {
                            topLevelNavItems.forEach { item ->
                                val selected = currentRoute == item.destination.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTopLevel(item.destination) },
                                    modifier = Modifier.testTag(item.testTag).semantics {
                                        if (waitingText != null && item.destination == WawasanDestination.Documents) stateDescription = waitingText
                                    },
                                    icon = {
                                        NavIcon(item, selected, waiting)
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(id = item.labelResId),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = WawasanTheme.colors.onAccentFill,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = WawasanTheme.colors.accentFill,
                                        unselectedIconColor = WawasanTheme.colors.textMuted,
                                        unselectedTextColor = WawasanTheme.colors.textMuted,
                                    ),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets(0, 0, 0, 0)),
                            header = if (hasRoomForEmblem) {
                                {
                                    WawasanBrandEmblem(
                                        size = 44.dp,
                                        modifier = Modifier.padding(top = 12.dp, bottom = 12.dp),
                                    )
                                }
                            } else {
                                null
                            },
                        ) {
                            Column(
                                modifier = Modifier.verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                topLevelNavItems.forEach { item ->
                                    val selected = currentRoute == item.destination.route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateToTopLevel(item.destination) },
                                        modifier = Modifier.testTag(item.testTag).semantics {
                                            if (waitingText != null && item.destination == WawasanDestination.Documents) stateDescription = waitingText
                                        },
                                        icon = {
                                            NavIcon(item, selected, waiting)
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(id = item.labelResId),
                                                maxLines = 1,
                                                style = MaterialTheme.typography.labelMedium,
                                            )
                                        },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = WawasanTheme.colors.onAccentFill,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = WawasanTheme.colors.accentFill,
                                            unselectedIconColor = WawasanTheme.colors.textMuted,
                                            unselectedTextColor = WawasanTheme.colors.textMuted,
                                        ),
                                    )
                                }
                            }
                        }
                        VerticalDivider(color = WawasanTheme.colors.border)
                    }

                    NavHost(
                        navController = navController,
                        startDestination = WawasanDestination.Dashboard.route,
                        modifier = Modifier.weight(1f),
                        enterTransition = { if (isTabChange()) tabIn() else toolIn(1) },
                        exitTransition = { if (isTabChange()) tabOut() else toolOut(-1) },
                        popEnterTransition = { if (isTabChange()) tabIn() else toolIn(-1) },
                        popExitTransition = { if (isTabChange()) tabOut() else toolOut(1) },
                    ) {
                        composable(WawasanDestination.Dashboard.route) {
                            if (!isAdmin) {
                                val lang = if (english) "en" else "bm"
                                LifecycleResumeEffect(inbox, lang) {
                                    inbox.load(lang)
                                    onPauseOrDispose { }
                                }
                                CustomerHomeScreen(
                                    name = session.displayName,
                                    ordersState = ordersState,
                                    onBook = { navigateToTopLevel(WawasanDestination.Booking) },
                                    onOpenOrder = openOrder,
                                    onTrack = openTracking,
                                    onViewOrders = { navigateToTopLevel(WawasanDestination.Documents) },
                                    onRetry = onRetryFirestoreSync,
                                    menu = bookingState.menu,
                                    english = english,
                                    onPickDish = { dish -> bookFrom { it.with(dish) } },
                                    onReorder = reorder,
                                    inboxBell = { InboxBell(inboxState.unread) { openTool(WawasanDestination.Inbox) } },
                                )
                                return@composable
                            }
                            LaunchedEffect(Unit) { conflicts.load() }
                            DashboardScreen(
                                ordersState = ordersState,
                                backendHealth = backendHealth,
                                unreviewedAdviceCount = unreviewedAdviceCount,
                                english = english,
                                onOpenOrder = openOrder,
                                onShowOrders = {
                                    openFilter = it
                                    navigateToTopLevel(WawasanDestination.Documents)
                                },
                                onPaymentAdvice = { openTool(WawasanDestination.PaymentAdvice) },
                                onCalendar = { navigateToTopLevel(WawasanDestination.Calendar) },
                                onCheckBackendHealth = onCheckBackendHealth,
                                onRetry = onRetryFirestoreSync,
                                conflictCount = conflictsState.conflicts.size,
                                onConflicts = { openTool(WawasanDestination.Conflicts) },
                                onKitchen = { openTool(WawasanDestination.Kitchen) },
                                onDebts = { openTool(WawasanDestination.Debts) },
                            )
                        }
                        composable(WawasanDestination.Kitchen.route) {
                            if (isAdmin) KitchenScreen(ordersState, english, openOrder, onRetryFirestoreSync, goBack) else LaunchedEffect(Unit) { goBack() }
                        }
                        composable(WawasanDestination.Debts.route) {
                            if (isAdmin) DebtsScreen(ordersState, openOrder, onRetryFirestoreSync, goBack) else LaunchedEffect(Unit) { goBack() }
                        }
                        composable(WawasanDestination.Inbox.route) {
                            val lang = if (english) "en" else "bm"
                            LaunchedEffect(lang) { inbox.open(lang) }
                            InboxScreen(inboxState, orders, openOrder, onRetry = { inbox.open(lang) }, onBack = goBack)
                        }
                        composable(WawasanDestination.Conflicts.route) {
                            if (!isAdmin) {
                                LaunchedEffect(Unit) {
                                    navController.navigate(WawasanDestination.Dashboard.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
                                        launchSingleTop = true
                                    }
                                }
                            } else {
                            ConflictsScreen(conflictsState, orders, openOrder, conflicts::dismiss, goBack)
                        
                            }
                        }
                        composable(WawasanDestination.DeletedOrders.route) {
                            if (isAdmin) {
                                DeletedOrdersScreen(deletedOrders, english, isOrderActionRunning, orderActions::restoreAsAdmin, goBack)
                            } else {
                                LaunchedEffect(Unit) { goBack() }
                            }
                        }
                        composable(WawasanDestination.PaymentAdvice.route) {
                            if (!isAdmin) {
                                LaunchedEffect(Unit) {
                                    navController.navigate(WawasanDestination.Dashboard.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
                                        launchSingleTop = true
                                    }
                                }
                            } else {
                            PaymentAdviceScreen(
                                adviceState = paymentAdviceState,
                                ordersState = ordersState,
                                reviewingId = reviewingAdviceId,
                                language = language,
                                onRefresh = onRefreshPaymentAdvice,
                                onMarkReviewed = onMarkPaymentAdviceReviewed,
                                onDelete = onDeletePaymentAdvice,
                                onOpenMatchedOrderPdf = onOpenOfficialPdf,
                                onBack = { navController.popBackStack() },
                            )
                        
                            }
                        }
                        composable(WawasanDestination.Booking.route) {
                            BookingScreen(
                                state = bookingState,
                                actions = bookingActions,
                                language = language,
                                onViewOrders = { navigateToTopLevel(WawasanDestination.Documents) },
                                savedLocations = savedLocations,
                                emailCodes = container.emailCodes,
                                accountEmail = session.email,
                            )
                        }
                        composable(WawasanDestination.Documents.route) {
                            DocumentsScreen(
                                isAdmin = isAdmin,
                                isActionRunning = isActionRunning || isOrderActionRunning,
                                actionFeedback = actionFeedback,
                                ordersState = ordersState,
                                language = language,
                                onOpenOfficialPdf = onOpenOfficialPdf,
                                onUpdateOrderStatus = onUpdateOrderStatus,
                                onTogglePaymentStatus = onTogglePaymentStatus,
                                onUpdateDeliveryStage = onUpdateDeliveryStage,
                                onOpenEmailComposer = onOpenEmailComposer,
                                onSendWhatsapp = onSendWhatsapp,
                                onRequestCancellation = onRequestCancellation,
                                onRemindRestaurant = onRemindRestaurant,
                                extras = OrderExtraActions(
                                    onPrice = {
                                        navController.navigate("${WawasanDestination.ROUTE_PRICING}/${it.id}") {
                                            launchSingleTop = true
                                        }
                                    },
                                    onReorder = reorder,
                                    onTrack = openTracking,
                                    onRevisions = {
                                        navController.navigate("${WawasanDestination.ROUTE_REVISIONS}/${it.id}") {
                                            launchSingleTop = true
                                        }
                                    },
                                    onRemindPayment = { onOpenPaymentReminder(it, defaultPdfLang) },
                                    onMessage = {
                                        navController.navigate("${WawasanDestination.ROUTE_MESSAGE}/${it.id}") {
                                            launchSingleTop = true
                                        }
                                    },
                                    onEditOwn = orderActions::updateOwn,
                                    onHideOwn = orderActions::hideOwn,
                                    onReject = orderActions::reject,
                                    onCancelAsAdmin = orderActions::cancelAsAdmin,
                                    onKeepAsAdmin = orderActions::keepAsAdmin,
                                    onDeleteAsAdmin = orderActions::deleteAsAdmin,
                                    weather = { order ->
                                        order.arrivesAt?.takeIf(container.weatherRepository::knows)?.let { time ->
                                            val latitude = order.latitude
                                            val longitude = order.longitude
                                            val place = if (latitude != null && longitude != null) {
                                                MapPoint(latitude, longitude)
                                            } else {
                                                container.routeRepository.find(order.location)
                                            }
                                            place?.let { container.weatherRepository.at(it, time) }
                                        }
                                    },
                                ),
                                openOrderId = openOrderId,
                                onOrderOpened = { openOrderId = null },
                                openFilter = openFilter,
                                onFilterOpened = { openFilter = null },
                                onRetrySync = onRetryFirestoreSync,
                            )
                        }
                        composable(WawasanDestination.Calendar.route) {
                            val model: CalendarViewModel = viewModel(key = "calendar_${session.uid}_$isAdmin") {
                                CalendarViewModel(
                                    session.uid, isAdmin, RemoteCalendarServer(container.operationsApi, container.authedCaller), container.noteDraftStore,
                                )
                            }
                            val state by model.state.collectAsStateWithLifecycle()
                            LifecycleResumeEffect(model) {
                                model.refresh()
                                onPauseOrDispose { }
                            }
                            CalendarScreen(
                                isAdmin = isAdmin,
                                state = state,
                                orders = orders,
                                ownNoteId = model.ownNoteId(state.selectedDate),
                                english = english,
                                onChangeMonth = model::changeMonth,
                                onSelect = model::select,
                                noteActions = NoteActions(
                                    edit = model::edit,
                                    save = model::save,
                                    discard = model::discard,
                                    delete = model::delete,
                                    replaceTheirs = model::replaceTheirs,
                                    keepTheirs = model::keepTheirs,
                                    closeConflict = model::closeConflict,
                                ),
                                onBook = { date -> bookFrom { it.copy(date = date) } },
                                onOpenOrder = openOrder,
                                onRetry = model::load,
                            )
                        }
                        composable("${WawasanDestination.ROUTE_PRICING}/{${WawasanDestination.ARG_ORDER_ID}}") { entry ->
                            if (!isAdmin) {
                                LaunchedEffect(Unit) {
                                    navController.navigate(WawasanDestination.Dashboard.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
                                        launchSingleTop = true
                                    }
                                }
                            } else {
                            OrderPage(
                                id = entry.arguments?.getString(WawasanDestination.ARG_ORDER_ID),
                                orders = ordersState,
                                title = stringResource(R.string.pricing_title),
                                onRetry = onRetryFirestoreSync,
                                onBack = goBack,
                            ) { order ->
                                val model: PricingViewModel = viewModel { PricingViewModel(container) }
                                val state by model.state.collectAsStateWithLifecycle()
                                val savedText = when (val number = state.savedInvoiceNo) {
                                    null, "" -> stringResource(R.string.pricing_saved)
                                    else -> stringResource(R.string.pricing_saved_invoice, number)
                                }
                                LaunchedEffect(state.savedInvoiceNo) {
                                    if (state.savedInvoiceNo != null) {
                                        scope.launch { snackbarHostState.showSnackbar(savedText) }
                                        delay(DONE_MILLIS)
                                        goBack()
                                    }
                                }
                                PricingScreen(
                                    order, state, onSubmit = { model.submit(order, it) }, onBack = goBack,
                                    orders = orders, menu = bookingState.menu,
                                )
                            }
                        
                            }
                        }
                        composable("${WawasanDestination.ROUTE_TRACKING}/{${WawasanDestination.ARG_ORDER_ID}}") { entry ->
                            OrderPage(
                                id = entry.arguments?.getString(WawasanDestination.ARG_ORDER_ID),
                                orders = ordersState,
                                title = stringResource(R.string.tracking_title),
                                onRetry = onRetryFirestoreSync,
                                onBack = goBack,
                            ) { order ->
                                TrackingScreen(
                                    order = order,
                                    orders = orders,
                                    isAdmin = isAdmin,
                                    container = container,
                                    onDelivered = { onUpdateDeliveryStage(order, "delivered") },
                                    onBack = goBack,
                                )
                            }
                        }
                        composable("${WawasanDestination.ROUTE_REVISIONS}/{${WawasanDestination.ARG_ORDER_ID}}") { entry ->
                            if (!isAdmin) {
                                LaunchedEffect(Unit) {
                                    navController.navigate(WawasanDestination.Dashboard.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
                                        launchSingleTop = true
                                    }
                                }
                            } else {
                            OrderPage(
                                id = entry.arguments?.getString(WawasanDestination.ARG_ORDER_ID),
                                orders = ordersState,
                                title = stringResource(R.string.revisions_title),
                                onRetry = onRetryFirestoreSync,
                                onBack = goBack,
                            ) { order ->
                                if (!isAdmin) return@OrderPage
                                val pdfFolder = File(LocalContext.current.cacheDir, "pdfs")
                                val model: RevisionsViewModel = viewModel { RevisionsViewModel(order, container, pdfFolder) }
                                val state by model.state.collectAsStateWithLifecycle()
                                RevisionsScreen(
                                    invoiceNo = order.issuedInvoiceNumber,
                                    state = state,
                                    onOpen = model::open,
                                    onRetry = model::load,
                                    onBack = goBack,
                                )
                                OfficialPdfViewerOverlay(
                                    state = state.pdf,
                                    onSwitchLanguage = null,
                                    onRetry = model::retryPdf,
                                    onClose = model::closePdf,
                                )
                            }
                        
                            }
                        }
                        composable("${WawasanDestination.ROUTE_MESSAGE}/{${WawasanDestination.ARG_ORDER_ID}}") { entry ->
                            if (!isAdmin) {
                                LaunchedEffect(Unit) {
                                    navController.navigate(WawasanDestination.Dashboard.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
                                        launchSingleTop = true
                                    }
                                }
                            } else {
                            OrderPage(
                                id = entry.arguments?.getString(WawasanDestination.ARG_ORDER_ID),
                                orders = ordersState,
                                title = stringResource(R.string.message_title),
                                onRetry = onRetryFirestoreSync,
                                onBack = goBack,
                            ) { order ->
                                if (!isAdmin) return@OrderPage
                                val model: OrderMessageViewModel = viewModel {
                                    OrderMessageViewModel(
                                        orderId = order.id,
                                        drafts = container.messageDrafts,
                                        fetch = { container.authedCaller.call { container.operationsApi.orderMessages(order.id, it) } },
                                        post = { body ->
                                            container.authedCaller.call { container.operationsApi.sendOrderMessage(order.id, body, it) }
                                        },
                                    )
                                }
                                val state by model.state.collectAsStateWithLifecycle()
                                OrderMessageScreen(
                                    order = order,
                                    state = state,
                                    actions = OrderMessageActions(model::write, model::check, model::edit, model::send, model::another, model::load),
                                    onBack = goBack,
                                )
                            }
                        
                            }
                        }
                        composable(WawasanDestination.Consolidated.route) {
                            if (!isAdmin) {
                                LaunchedEffect(Unit) {
                                    navController.navigate(WawasanDestination.Dashboard.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
                                        launchSingleTop = true
                                    }
                                }
                            } else {
                            val model: ConsolidatedViewModel = viewModel {
                                ConsolidatedViewModel(container, File(context.cacheDir, "pdfs"))
                            }
                            val state by model.state.collectAsStateWithLifecycle()
                            ConsolidatedScreen(
                                orders = orders,
                                state = state,
                                onPreview = model::preview,
                                onIssue = model::issue,
                                onSelectionChanged = model::clearPreview,
                                onBack = goBack,
                            )
                            OfficialPdfViewerOverlay(
                                state = state.pdf,
                                onSwitchLanguage = model::previewIn,
                                onRetry = model::closePdf,
                                onClose = model::closePdf,
                            )
                        
                            }
                        }
                        composable(WawasanDestination.MenuAdmin.route) {
                            if (!isAdmin) {
                                LaunchedEffect(Unit) {
                                    navController.navigate(WawasanDestination.Dashboard.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
                                        launchSingleTop = true
                                    }
                                }
                            } else {
                            val model: MenuAdminViewModel = viewModel { MenuAdminViewModel(container, createSavedStateHandle()) }
                            val state by model.state.collectAsStateWithLifecycle()
                            val photos = LocalContext.current.applicationContext
                            MenuAdminScreen(
                                state = state,
                                english = english,
                                onSetAvailable = model::setAvailable,
                                onEdit = model::edit,
                                onSave = model::save,
                                onDelete = model::delete,
                                onRepairPictures = model::repairPictures,
                                onRetry = model::reload,
                                onBack = goBack,
                                onPicture = { uri -> model.uploadPicture { DishPhoto.read(photos, uri) } },
                                onPictureTaken = model::pictureTaken,
                            )
                        
                            }
                        }
                        composable(WawasanDestination.Help.route) { HelpScreen(goBack) }
                        composable(WawasanDestination.Diagnostics.route) {
                            if (!isAdmin) {
                                LaunchedEffect(Unit) {
                                    navController.navigate(WawasanDestination.Dashboard.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
                                        launchSingleTop = true
                                    }
                                }
                            } else { DiagnosticsScreen(container, english, goBack) 
                            }
                        }
                        composable(WawasanDestination.Profile.route) {
                            if (isAdmin) {
                                LaunchedEffect(Unit) {
                                    navController.navigate(WawasanDestination.Dashboard.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
                                        launchSingleTop = true
                                    }
                                }
                            } else {
                            val model = account
                            var codeFor by remember { mutableStateOf<CodeUse?>(null) }
                            codeFor?.let { use ->
                                EmailCodeDialog(
                                    codes = container.emailCodes,
                                    email = session.email,
                                    lang = if (english) "en" else "bm",
                                    onVerified = {
                                        codeFor = null
                                        // The code was a fresh sign-in, which is what the server asks for.
                                        if (use == CodeUse.DELETE) model.deleteAccount("") { true }
                                    },
                                    onClose = { codeFor = null },
                                    onSendLink = { codeFor = null; model.sendVerification() }.takeIf { use == CodeUse.VERIFY },
                                )
                            }
                            ProfileScreen(
                                session = session,
                                stored = (profileState as? LiveDataState.Ready)?.data,
                                isLoaded = profileState is LiveDataState.Ready,
                                state = accountState,
                                usesPassword = model.usesPassword,
                                canDelete = session.adminState is AdminVerificationState.NotAdmin,
                                onSave = { model.save(it, (profileState as? LiveDataState.Ready)?.data, defaultPdfLang) },
                                onAskFinanceAgain = { model.askFinanceAgain(it, defaultPdfLang) },
                                onVerify = { codeFor = CodeUse.VERIFY },
                                onDelete = { password ->
                                    if (model.usesCode) {
                                        codeFor = CodeUse.DELETE
                                    } else {
                                        model.deleteAccount(password) {
                                            GoogleCredentialHelper.signInWithGoogleInteractive(context, credentialManager) ==
                                                GoogleSignInOutcome.Success
                                        }
                                    }
                                },
                                onBack = goBack,
                                savedLocations = savedLocations,
                            )
                        
                            }
                        }
                        composable(WawasanDestination.Clients.route) {
                            if (!isAdmin) {
                                LaunchedEffect(Unit) {
                                    navController.navigate(WawasanDestination.Dashboard.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
                                        launchSingleTop = true
                                    }
                                }
                            } else {
                            ClientsScreen(
                                onBack = goBack,
                                isAdmin = isAdmin,
                                presetsState = presetsState,
                                profileState = profileState,
                                ordersState = ordersState,
                                onRetrySync = onRetryFirestoreSync,
                            )
                        
                            }
                        }
                        composable(WawasanDestination.Settings.route) {
                            val profile = profileState as? LiveDataState.Ready
                            val update by container.appUpdates.state.collectAsStateWithLifecycle()
                            SettingsScreen(
                                preferences = preferences,
                                onChange = onChangePreferences,
                                onBack = goBack,
                                update = update,
                                onCheckUpdate = container.appUpdates::check,
                                account = AccountSettings(
                                    isAdmin = isAdmin,
                                    muted = if (isAdmin || profile == null) null else profile.data?.muted.orEmpty(),
                                    onNotice = account::setNotice,
                                ),
                                onSelfTest = { openTool(WawasanDestination.SelfTest) },
                            )
                        }
                        composable(WawasanDestination.SelfTest.route) { SelfTestScreen(container, session.uid, goBack) }
                        composable(WawasanDestination.More.route) {
                            MoreScreen(
                                session = session,
                                isSigningOut = isSigningOut,
                                signOutAllError = signOutAllError,
                                onReverifyRole = onRetryVerifyRole,
                                onSignOutCurrentDevice = onSignOutCurrentDevice,
                                onSignOutAllDevices = onSignOutAllDevices,
                                onDismissSignOutAllError = onDismissSignOutAllError,
                                menu = {
                                    MoreMenu(
                                        isAdmin = isAdmin,
                                        onProfile = { openTool(WawasanDestination.Profile) },
                                        onConsolidated = { openTool(WawasanDestination.Consolidated) },
                                        onPaymentAdvice = { openTool(WawasanDestination.PaymentAdvice) },
                                        onClients = { openTool(WawasanDestination.Clients) },
                                        onMenuAdmin = { openTool(WawasanDestination.MenuAdmin) },
                                        onDeletedOrders = { openTool(WawasanDestination.DeletedOrders) },
                                        onExport = { scope.launch { shareOrdersCsv(context, orders) } },
                                        onDiagnostics = { openTool(WawasanDestination.Diagnostics) },
                                        onSettings = { openTool(WawasanDestination.Settings) },
                                        onHelp = { openTool(WawasanDestination.Help) },
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }

        // 2-step official invoice email preview/send dialog
        AdminEmailPreviewDialog(
            state = emailPreviewState,
            defaultLang = defaultPdfLang,
            onPreparePreview = onPrepareEmailPreview,
            onInspectPdf = onInspectEmailPreviewPdf,
            onConfirmSend = onConfirmSendEmail,
            onDismiss = onDismissEmailPreview,
        )

        // Full-screen native PdfRenderer overlay above navigation shell and dialogs
        OfficialPdfViewerOverlay(
            state = pdfViewerState,
            onSwitchLanguage = onSwitchPdfLanguage,
            onRetry = onRetryPdfDownload,
            onClose = onClosePdfViewer,
        )
    }
}

/** The number on "Documents" is what waits for the restaurant, as on the admin's first page. */
@Composable
private fun NavIcon(item: TopLevelNavItem, selected: Boolean, waiting: Int) {
    val count = if (item.destination == WawasanDestination.Documents) waiting else 0
    BadgedBox(
        badge = {
            if (count > 0) {
                Badge(Modifier.testTag("nav_waiting")) {
                    Text(if (count > 99) "99+" else count.toString())
                }
            }
        },
    ) {
        Icon(
            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
            contentDescription = stringResource(id = item.labelResId),
        )
    }
}

private val tabRoutes = topLevelNavItems.map { it.destination.route }.toSet()

/** Tabs are neighbours and only fade; a tool opens above its tab and slides. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabChange(): Boolean =
    initialState.destination.route in tabRoutes && targetState.destination.route in tabRoutes

private fun tabIn() = fadeIn(tween(WawasanMotion.QUICK, delayMillis = WawasanMotion.INSTANT)) +
    scaleIn(tween(WawasanMotion.STANDARD, delayMillis = WawasanMotion.INSTANT, easing = WawasanMotion.Emphasized), initialScale = 0.96f)

private fun tabOut() = fadeOut(tween(WawasanMotion.INSTANT))

private fun toolIn(direction: Int) = fadeIn(tween(WawasanMotion.QUICK)) +
    slideInHorizontally(tween(WawasanMotion.STANDARD, easing = WawasanMotion.Emphasized)) { direction * it / 6 }

private fun toolOut(direction: Int) = fadeOut(tween(WawasanMotion.QUICK)) +
    slideOutHorizontally(tween(WawasanMotion.STANDARD, easing = WawasanMotion.Emphasized)) { direction * it / 10 }

/** A line at the bottom of the screen that carries its own colour. */
private class ShownMessage(override val message: String, val isError: Boolean) : SnackbarVisuals {
    override val actionLabel: String? = null
    override val withDismissAction = false
    override val duration = SnackbarDuration.Short
}

/** Why the profile asks for a code by e-mail. */
private enum class CodeUse { VERIFY, DELETE }
