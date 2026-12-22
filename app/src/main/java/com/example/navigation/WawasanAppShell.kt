package com.example.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.designsystem.WawasanBrandEmblem
import com.example.core.localization.AppLanguage
import com.example.data.remote.InvoiceEmailPreviewPayloadDto
import com.example.domain.model.AdminVerificationState
import com.example.domain.model.AuthenticatedSession
import com.example.domain.model.BackendHealthState
import com.example.domain.model.CompanyPresetRecord
import com.example.domain.model.DashboardSummary
import com.example.domain.model.LiveDataState
import com.example.domain.model.OfficialPdfType
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.domain.model.PaymentAdviceItem
import com.example.domain.model.PdfViewerUiState
import com.example.domain.model.UserProfileRecord
import com.example.feature.advice.PaymentAdviceScreen
import com.example.feature.booking.BookingScreen
import com.example.feature.clients.ClientsScreen
import com.example.feature.dashboard.DashboardScreen
import com.example.feature.documents.AdminEmailPreviewDialog
import com.example.feature.documents.DocumentsScreen
import com.example.feature.documents.OfficialPdfViewerOverlay
import com.example.feature.settings.SettingsScreen
import com.example.ui.AdminFeedbackMessage
import com.example.ui.BookingActions
import com.example.ui.BookingUiState
import com.example.ui.EnvironmentSnapshot
import com.example.ui.InvoiceEmailPreviewUiState
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.WawasanTheme

@Composable
fun WawasanAppShell(
    session: AuthenticatedSession,
    backendHealth: BackendHealthState,
    ordersState: LiveDataState<List<OrderRecord>>,
    dashboardSummary: DashboardSummary,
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
    themeMode: AppThemeMode,
    language: AppLanguage,
    environment: EnvironmentSnapshot,
    onSelectTheme: (AppThemeMode) -> Unit,
    onToggleTheme: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleLanguage: () -> Unit,
    onRetryVerifyRole: () -> Unit,
    onCheckBackendHealth: () -> Unit,
    onRetryFirestoreSync: () -> Unit,
    onRefreshPaymentAdvice: () -> Unit,
    onMarkPaymentAdviceReviewed: (String) -> Unit,
    onOpenOfficialPdf: (OrderRecord, OfficialPdfType, String) -> Unit,
    onSwitchPdfLanguage: (String) -> Unit,
    onRetryPdfDownload: () -> Unit,
    onClosePdfViewer: () -> Unit,
    onUpdateOrderStatus: (OrderRecord, OrderStatus) -> Unit,
    onTogglePaymentStatus: (OrderRecord, Boolean) -> Unit,
    onUpdateDeliveryStage: (OrderRecord, String) -> Unit,
    onOpenEmailComposer: (OrderRecord) -> Unit,
    onPrepareEmailPreview: (OrderRecord, String, String, String) -> Unit,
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
    val isAdmin = session.adminState is AdminVerificationState.AdminVerified
    val snackbarHostState = remember { SnackbarHostState() }
    val defaultPdfLang = if (language == AppLanguage.ENGLISH) "en" else "bm"

    LaunchedEffect(actionFeedback?.id) {
        val feedback = actionFeedback ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(feedback.text)
        onDismissFeedback()
    }

    val navigateToTopLevel: (WawasanDestination) -> Unit = { destination ->
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        val isError = actionFeedback?.isError == true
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
                        HorizontalDivider(color = WawasanTheme.colors.border)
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
                                    modifier = Modifier.testTag(item.testTag),
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(id = item.labelResId),
                                        )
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
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primary,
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
                            header = {
                                WawasanBrandEmblem(
                                    size = 44.dp,
                                    modifier = Modifier.padding(top = 12.dp, bottom = 12.dp),
                                )
                            },
                        ) {
                            topLevelNavItems.forEach { item ->
                                val selected = currentRoute == item.destination.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTopLevel(item.destination) },
                                    modifier = Modifier.testTag(item.testTag),
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(id = item.labelResId),
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(id = item.labelResId),
                                            maxLines = 1,
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primary,
                                        unselectedIconColor = WawasanTheme.colors.textMuted,
                                        unselectedTextColor = WawasanTheme.colors.textMuted,
                                    ),
                                )
                            }
                        }
                        VerticalDivider(color = WawasanTheme.colors.border)
                    }

                    NavHost(
                        navController = navController,
                        startDestination = WawasanDestination.Dashboard.route,
                        modifier = Modifier.weight(1f),
                        enterTransition = { fadeIn(animationSpec = tween(220)) },
                        exitTransition = { fadeOut(animationSpec = tween(180)) },
                        popEnterTransition = { EnterTransition.None + fadeIn(tween(200)) },
                        popExitTransition = { ExitTransition.None + fadeOut(tween(180)) },
                    ) {
                        composable(WawasanDestination.Dashboard.route) {
                            DashboardScreen(
                                session = session,
                                backendHealth = backendHealth,
                                ordersState = ordersState,
                                summary = dashboardSummary,
                                unreviewedAdviceCount = unreviewedAdviceCount,
                                themeMode = themeMode,
                                language = language,
                                onToggleTheme = onToggleTheme,
                                onToggleLanguage = onToggleLanguage,
                                onRetryVerifyRole = onRetryVerifyRole,
                                onCheckBackendHealth = onCheckBackendHealth,
                                onOpenOfficialPdf = onOpenOfficialPdf,
                                onNavigateDocuments = { navigateToTopLevel(WawasanDestination.Documents) },
                                onNavigateClients = { navigateToTopLevel(WawasanDestination.Clients) },
                                onNavigatePaymentAdvice = {
                                    navController.navigate(WawasanDestination.PaymentAdvice.route) {
                                        launchSingleTop = true
                                    }
                                },
                                onNavigateSettings = { navigateToTopLevel(WawasanDestination.Settings) },
                            )
                        }
                        composable(WawasanDestination.PaymentAdvice.route) {
                            PaymentAdviceScreen(
                                adviceState = paymentAdviceState,
                                ordersState = ordersState,
                                reviewingId = reviewingAdviceId,
                                language = language,
                                onRefresh = onRefreshPaymentAdvice,
                                onMarkReviewed = onMarkPaymentAdviceReviewed,
                                onOpenMatchedOrderPdf = onOpenOfficialPdf,
                                onBack = { navController.popBackStack() },
                            )
                        }
                        composable(WawasanDestination.Booking.route) {
                            BookingScreen(
                                state = bookingState,
                                actions = bookingActions,
                                language = language,
                                onViewOrders = { navigateToTopLevel(WawasanDestination.Documents) },
                            )
                        }
                        composable(WawasanDestination.Documents.route) {
                            DocumentsScreen(
                                isAdmin = isAdmin,
                                isActionRunning = isActionRunning,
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
                                onRetrySync = onRetryFirestoreSync,
                            )
                        }
                        composable(WawasanDestination.Clients.route) {
                            ClientsScreen(
                                isAdmin = isAdmin,
                                presetsState = presetsState,
                                profileState = profileState,
                                ordersState = ordersState,
                                onRetrySync = onRetryFirestoreSync,
                            )
                        }
                        composable(WawasanDestination.Settings.route) {
                            SettingsScreen(
                                session = session,
                                isSigningOut = isSigningOut,
                                signOutAllError = signOutAllError,
                                themeMode = themeMode,
                                language = language,
                                environment = environment,
                                onSelectTheme = onSelectTheme,
                                onSelectLanguage = onSelectLanguage,
                                onReverifyRole = onRetryVerifyRole,
                                onSignOutCurrentDevice = onSignOutCurrentDevice,
                                onSignOutAllDevices = onSignOutAllDevices,
                                onDismissSignOutAllError = onDismissSignOutAllError,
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
