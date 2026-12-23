package com.example.feature.documents

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.platform.LocalContext
import android.content.Context
import com.example.domain.calendar.CalendarMonth
import com.example.domain.model.groupByPeriod
import com.example.domain.model.OrderPeriod
import com.example.core.designsystem.SwipeActions
import com.example.core.designsystem.SwipeAction
import com.example.core.designsystem.ThemeSwitch
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.RequestQuote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import com.example.core.designsystem.Button
import com.example.feature.billing.mealLabel
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.example.core.designsystem.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.ActionLabel
import com.example.core.designsystem.ActionStep
import com.example.core.designsystem.DONE_MILLIS
import com.example.core.designsystem.doneButtonColors
import com.example.core.designsystem.seenThrough
import com.example.core.designsystem.SkeletonCards
import com.example.ui.AdminFeedbackMessage
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import com.example.core.designsystem.flushEnd
import com.example.core.designsystem.WawasanStatusBadge
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.localization.AppLanguage
import com.example.domain.model.DocumentFilter
import com.example.domain.model.LiveDataState
import com.example.domain.model.OfficialPdfType
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.WawasanTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentsScreen(
    isAdmin: Boolean,
    isActionRunning: Boolean,
    actionFeedback: AdminFeedbackMessage?,
    ordersState: LiveDataState<List<OrderRecord>>,
    language: AppLanguage,
    onOpenOfficialPdf: (OrderRecord, OfficialPdfType, String) -> Unit,
    onUpdateOrderStatus: (OrderRecord, OrderStatus) -> Unit,
    onTogglePaymentStatus: (OrderRecord, Boolean) -> Unit,
    onUpdateDeliveryStage: (OrderRecord, String) -> Unit,
    onOpenEmailComposer: (OrderRecord) -> Unit,
    onSendWhatsapp: (OrderRecord, String, String) -> Unit,
    onRequestCancellation: (OrderRecord) -> Unit,
    onRemindRestaurant: (OrderRecord) -> Unit,
    extras: OrderExtraActions,
    openOrderId: String?,
    onOrderOpened: () -> Unit,
    openFilter: DocumentFilter?,
    onFilterOpened: () -> Unit,
    onRetrySync: () -> Unit,
    modifier: Modifier = Modifier,
    today: String = CalendarMonth.todayKey(),
) {
    var selectedFilter by rememberSaveable { mutableStateOf(DocumentFilter.ALL) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var whatsappOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var pendingConfirm by remember { mutableStateOf<PendingAdminConfirm?>(null) }
    var rejectOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var cancelOrder by remember { mutableStateOf<OrderRecord?>(null) }

    // The button that was pressed stays until the server has answered.
    var sent by remember { mutableStateOf<SentAction?>(null) }
    val answer = actionFeedback?.takeIf { feedback -> sent.let { it != null && it.after != feedback.id } }
    val progress = ActionProgress(
        button = sent?.name,
        step = if (answer == null) ActionStep.BUSY else if (answer.isError) ActionStep.READY else ActionStep.DONE,
    )
    fun send(name: String, action: () -> Unit) {
        sent = SentAction(name, actionFeedback?.id)
        action()
    }
    LaunchedEffect(sent, answer?.id) {
        if (sent == null || answer == null) return@LaunchedEffect
        if (!answer.isError) delay(DONE_MILLIS)
        sent = null
        pendingConfirm = null
        selectedOrder = null
    }

    // Another screen asked to open one order.
    LaunchedEffect(openOrderId, ordersState) {
        val target = (ordersState as? LiveDataState.Ready)?.data?.firstOrNull { it.id == openOrderId }
        if (target != null) {
            selectedOrder = target
            onOrderOpened()
        }
    }

    LaunchedEffect(openFilter) {
        if (openFilter != null) {
            selectedFilter = openFilter
            searchQuery = ""
            onFilterOpened()
        }
    }

    val defaultPdfLang = if (language == AppLanguage.ENGLISH) "en" else "bm"

    val filteredOrders = remember(ordersState, selectedFilter, searchQuery) {
        val all = (ordersState as? LiveDataState.Ready)?.data.orEmpty()
        val query = searchQuery.trim().lowercase()
        all.filter { order ->
            val matchesFilter = when (selectedFilter) {
                DocumentFilter.ALL -> true
                DocumentFilter.INVOICES -> order.hasIssuedInvoice
                DocumentFilter.QUOTATIONS -> !order.hasIssuedInvoice || order.quoteNo.isNotBlank()
                DocumentFilter.PENDING -> order.isWaiting
                DocumentFilter.UNPAID -> order.isUnpaidInvoice
            }
            if (!matchesFilter) return@filter false
            if (query.isBlank()) return@filter true
            order.displayClientTitle.lowercase().contains(query) ||
                order.name.lowercase().contains(query) ||
                order.issuedInvoiceNumber.lowercase().contains(query) ||
                order.storedInvoiceNumber.lowercase().contains(query) ||
                order.quoteNo.lowercase().contains(query) ||
                order.companyCode.lowercase().contains(query) ||
                order.id.lowercase().contains(query)
        }
    }

    val periods = remember(filteredOrders, today) { groupByPeriod(filteredOrders, today) }
    val hints = LocalContext.current.let { remember(it) { it.getSharedPreferences("wawasan_hints", Context.MODE_PRIVATE) } }
    var knowsSwipe by remember { mutableStateOf(hints.getBoolean("swipe", false)) }
    val swiped = {
        knowsSwipe = true
        hints.edit().putBoolean("swipe", true).apply()
    }

    val counts = remember(ordersState) {
        val all = (ordersState as? LiveDataState.Ready)?.data.orEmpty()
        mapOf(
            DocumentFilter.ALL to all.size,
            DocumentFilter.INVOICES to all.count { it.hasIssuedInvoice },
            DocumentFilter.QUOTATIONS to all.count { !it.hasIssuedInvoice || it.quoteNo.isNotBlank() },
            DocumentFilter.PENDING to all.count { it.isWaiting },
            DocumentFilter.UNPAID to all.count { it.isUnpaidInvoice },
        )
    }

    val density = LocalDensity.current
    val listState = rememberLazyListState()
    val bar = remember(listState, density) { DocumentsBarState(listState, density) }
    val behindBar = rememberGraphicsLayer()
    // Only a new choice moves the list; coming back from an invoice keeps its place.
    val choice = "$selectedFilter $searchQuery"
    var shownChoice by rememberSaveable { mutableStateOf(choice) }
    LaunchedEffect(choice) {
        if (choice != shownChoice) bar.showFirstResult()
        shownChoice = choice
    }

    Box(modifier = modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize().seenThrough(behindBar), contentAlignment = Alignment.TopCenter) { LazyColumn(
            state = bar.list,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("documents_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(id = R.string.documents_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    ThemeSwitch()
                }
            }

            // The search bar lies over this row.
            item(key = "bar") { Spacer(Modifier.height(with(LocalDensity.current) { bar.rowHeight.toDp() })) }

            when (ordersState) {
                LiveDataState.Loading -> item { SkeletonCards(4) }

                is LiveDataState.Error -> {
                    item {
                        WawasanSurfaceCard {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                    Text(
                                        text = stringResource(
                                            id = if (ordersState.permissionDenied) {
                                                R.string.documents_error_permission
                                            } else {
                                                R.string.documents_error_generic
                                            },
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                TextButton(
                                    onClick = onRetrySync,
                                    modifier = Modifier.testTag("documents_retry_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(text = stringResource(id = R.string.action_retry))
                                }
                            }
                        }
                    }
                }

                is LiveDataState.Ready -> {
                    if (filteredOrders.isEmpty()) {
                        item {
                            WawasanSurfaceCard {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Description,
                                        contentDescription = null,
                                        tint = WawasanTheme.colors.textMuted,
                                        modifier = Modifier.size(36.dp),
                                    )
                                    Text(
                                        text = stringResource(id = R.string.documents_empty_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = stringResource(id = R.string.documents_empty_body),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WawasanTheme.colors.textMuted,
                                    )
                                }
                            }
                        }
                    } else {
                        if (isAdmin && !knowsSwipe && filteredOrders.any { it.canTogglePayment }) {
                            item(key = "swipe_hint") {
                                Text(
                                    text = stringResource(R.string.documents_swipe_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WawasanTheme.colors.textMuted,
                                    modifier = Modifier.animateItem(),
                                )
                            }
                        }
                        periods.forEach { (period, orders) ->
                            item(key = period.name) {
                                Text(
                                    text = stringResource(period.labelResId()),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.animateItem().padding(top = 8.dp).semantics { heading() },
                                )
                            }
                            items(orders, key = { it.id }) { order ->
                                SwipeActions(
                                    toRight = if (isAdmin && order.canEmailIssuedInvoice) {
                                        SwipeAction(Icons.Outlined.Chat, "WhatsApp") {
                                            swiped()
                                            if (!isActionRunning) whatsappOrder = order
                                        }
                                    } else {
                                        null
                                    },
                                    toLeft = if (isAdmin && order.canTogglePayment) {
                                        SwipeAction(
                                            Icons.Outlined.Payments,
                                            stringResource(
                                                if (order.isPaid) R.string.documents_badge_unpaid else R.string.documents_badge_paid,
                                            ),
                                        ) {
                                            swiped()
                                            if (!isActionRunning) {
                                                pendingConfirm = PendingAdminConfirm.PaymentToggle(order, !order.isPaid)
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                    modifier = Modifier.animateItem(),
                                ) {
                                    OrderDocumentCard(
                                        order = order,
                                        onClick = { selectedOrder = order },
                                        onQuickPdf = { docType ->
                                            onOpenOfficialPdf(order, docType, defaultPdfLang)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } }
        DocumentsBar(
            state = bar,
            behind = behindBar,
            query = searchQuery,
            onQuery = { searchQuery = it },
            filter = selectedFilter,
            onFilter = { selectedFilter = it },
            counts = counts.takeIf { ordersState is LiveDataState.Ready },
        )
    }

    rejectOrder?.let { order ->
        RejectOrderDialog(onReject = { code -> extras.onReject(order, code) }, onDismiss = { rejectOrder = null })
    }

    cancelOrder?.let { order ->
        AlertDialog(
            onDismissRequest = { cancelOrder = null },
            title = { Text(stringResource(R.string.customer_cancel_title)) },
            text = { Text(stringResource(R.string.customer_cancel_body, order.documentReferenceLabel)) },
            confirmButton = {
                TextButton(onClick = { cancelOrder = null; onRequestCancellation(order) }) {
                    Text(stringResource(R.string.customer_action_cancel))
                }
            },
            dismissButton = {
                TextButton(onClick = { cancelOrder = null }) { Text(stringResource(R.string.customer_cancel_keep)) }
            },
        )
    }

    // The live order, so a change made elsewhere shows while the sheet is open.
    val orderForSheet = selectedOrder?.let { opened -> (ordersState as? LiveDataState.Ready)?.data?.firstOrNull { it.id == opened.id } ?: opened }
    if (orderForSheet != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                sent = null
                selectedOrder = null
            },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            OrderDetailSheetContent(
                order = orderForSheet,
                isAdmin = isAdmin,
                extras = extras,
                onDone = { selectedOrder = null },
                isActionRunning = isActionRunning,
                onRequestCancellation = {
                    selectedOrder = null
                    cancelOrder = orderForSheet
                },
                onRemindRestaurant = {
                    selectedOrder = null
                    onRemindRestaurant(orderForSheet)
                },
                onOpenInvoicePdf = {
                    selectedOrder = null
                    onOpenOfficialPdf(orderForSheet, OfficialPdfType.INVOICE, defaultPdfLang)
                },
                onOpenQuotationPdf = {
                    selectedOrder = null
                    onOpenOfficialPdf(orderForSheet, OfficialPdfType.QUOTATION, defaultPdfLang)
                },
                onRequestStatusChange = { target ->
                    selectedOrder = null
                    if (target == OrderStatus.REJECTED) {
                        rejectOrder = orderForSheet
                    } else {
                        pendingConfirm = PendingAdminConfirm.StatusChange(orderForSheet, target)
                    }
                },
                onRequestPaymentToggle = { markPaid ->
                    selectedOrder = null
                    pendingConfirm = PendingAdminConfirm.PaymentToggle(orderForSheet, markPaid)
                },
                onUpdateDeliveryStage = { stage -> send(stage) { onUpdateDeliveryStage(orderForSheet, stage) } },
                progress = progress,
                onOpenEmailComposer = {
                    selectedOrder = null
                    onOpenEmailComposer(orderForSheet)
                },
                onOpenWhatsappDialog = {
                    selectedOrder = null
                    whatsappOrder = orderForSheet
                },
                onDismiss = {
                    sent = null
                    selectedOrder = null
                },
            )
        }
    }

    val confirm = pendingConfirm
    if (confirm != null) {
        val step = progress.of(CONFIRMED)
        val dismiss = {
            sent = null
            pendingConfirm = null
        }
        AlertDialog(
            onDismissRequest = dismiss,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(text = stringResource(id = R.string.admin_confirm_title)) },
            text = {
                Text(
                    text = when (confirm) {
                        is PendingAdminConfirm.StatusChange -> stringResource(
                            id = R.string.admin_confirm_status_body,
                            confirm.order.documentReferenceLabel,
                            stringResource(id = confirm.target.labelResId()),
                        )
                        is PendingAdminConfirm.PaymentToggle -> stringResource(
                            id = if (confirm.markPaid) {
                                R.string.admin_confirm_paid_body
                            } else {
                                R.string.admin_confirm_unpaid_body
                            },
                            confirm.order.issuedInvoiceNumber.ifBlank { confirm.order.documentReferenceLabel },
                        )
                    },
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        send(CONFIRMED) {
                            when (confirm) {
                                is PendingAdminConfirm.StatusChange -> onUpdateOrderStatus(confirm.order, confirm.target)
                                is PendingAdminConfirm.PaymentToggle -> onTogglePaymentStatus(confirm.order, confirm.markPaid)
                            }
                        }
                    },
                    enabled = step == ActionStep.READY && !isActionRunning,
                    colors = doneButtonColors(step),
                    modifier = Modifier.testTag("admin_confirm_dialog_ok"),
                ) {
                    ActionLabel(
                        step = step,
                        text = stringResource(R.string.action_confirm),
                        doneText = stringResource(
                            when (confirm) {
                                is PendingAdminConfirm.StatusChange -> confirm.target.labelResId()
                                is PendingAdminConfirm.PaymentToggle ->
                                    if (confirm.markPaid) R.string.documents_badge_paid else R.string.documents_badge_unpaid
                            },
                        ),
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = dismiss, enabled = step != ActionStep.DONE) {
                    Text(text = stringResource(id = R.string.action_cancel))
                }
            },
        )
    }

    val waOrder = whatsappOrder
    if (waOrder != null) {
        AdminWhatsappDialog(
            order = waOrder,
            defaultLang = defaultPdfLang,
            onSend = { phone, lang ->
                whatsappOrder = null
                onSendWhatsapp(waOrder, phone, lang)
            },
            onDismiss = { whatsappOrder = null },
        )
    }
}

private fun OrderPeriod.labelResId(): Int = when (this) {
    OrderPeriod.TODAY -> R.string.period_today
    OrderPeriod.THIS_WEEK -> R.string.period_this_week
    OrderPeriod.LATER -> R.string.period_later
    OrderPeriod.PAST -> R.string.period_past
    OrderPeriod.NO_DATE -> R.string.period_no_date
}

/** One press that waits for its answer. [after] is the message that was already there, so not the answer. */
private data class SentAction(val name: String, val after: Long?)

/** What the pressed button shows. A value, so Compose sees that it has changed. */
private data class ActionProgress(val button: String?, val step: ActionStep) {
    fun of(name: String): ActionStep = if (name == button) step else ActionStep.READY
}

private const val CONFIRMED = "confirmed"

private sealed interface PendingAdminConfirm {
    data class StatusChange(val order: OrderRecord, val target: OrderStatus) : PendingAdminConfirm
    data class PaymentToggle(val order: OrderRecord, val markPaid: Boolean) : PendingAdminConfirm
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OrderDocumentCard(
    order: OrderRecord,
    onClick: () -> Unit,
    onQuickPdf: ((OfficialPdfType) -> Unit)? = null,
    modifier: Modifier = Modifier,
    footer: (@Composable () -> Unit)? = null,
) {
    WawasanSurfaceCard(
        onClick = onClick,
        modifier = modifier.testTag("order_card_${order.id}"),
        isLive = order.isOnTheWay,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = order.documentReferenceLabel,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = if (order.hasIssuedInvoice) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        WawasanTheme.colors.textMuted
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if ((order.totalAmount ?: 0.0) > 0.0) Text(
                    text = order.displayTotalMyr,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = order.displayClientTitle,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val pax = if (order.quantity > 0) " · " + stringResource(id = R.string.documents_detail_pax_format, order.quantity) else ""
                    Text(
                        text = order.displayEventDate + pax,
                        style = MaterialTheme.typography.bodySmall,
                        color = WawasanTheme.colors.textMuted,
                    )
                    // The tracker in the footer already says where the order is.
                    if (footer == null || order.hasIssuedInvoice) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (footer == null) {
                                WawasanStatusBadge(
                                    text = stringResource(id = order.status.labelResId()),
                                    highlighted = order.status.isPositiveHighlight(),
                                )
                            }
                            if (order.hasIssuedInvoice) {
                                WawasanStatusBadge(
                                    text = stringResource(
                                        id = if (order.isPaid) R.string.documents_badge_paid else R.string.documents_badge_unpaid,
                                    ),
                                    highlighted = order.isPaid,
                                )
                            }
                            if (order.invoiceBatchNo.isNotBlank()) {
                                WawasanStatusBadge(text = stringResource(id = R.string.documents_badge_batch))
                            }
                        }
                    }
                }
                if (onQuickPdf != null) {
                    val docType = if (order.hasIssuedInvoice) {
                        OfficialPdfType.INVOICE
                    } else {
                        OfficialPdfType.QUOTATION
                    }
                    Surface(
                        onClick = { onQuickPdf(docType) },
                        shape = CircleShape,
                        color = WawasanTheme.colors.accentSoft,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier.testTag("order_pdf_button_${order.id}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PictureAsPdf,
                                contentDescription = stringResource(
                                    id = if (docType == OfficialPdfType.INVOICE) {
                                        R.string.documents_action_view_invoice
                                    } else {
                                        R.string.documents_action_view_quotation
                                    },
                                ),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "PDF",
                                style = MaterialTheme.typography.labelMedium,
                                color = WawasanTheme.colors.accentSoftContent,
                            )
                        }
                    }
                }
            }
        }
        footer?.invoke()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderDetailSheetContent(
    order: OrderRecord,
    isAdmin: Boolean,
    extras: OrderExtraActions,
    onDone: () -> Unit,
    isActionRunning: Boolean,
    onRequestCancellation: () -> Unit,
    onRemindRestaurant: () -> Unit,
    onOpenInvoicePdf: () -> Unit,
    onOpenQuotationPdf: () -> Unit,
    onRequestStatusChange: (OrderStatus) -> Unit,
    onRequestPaymentToggle: (Boolean) -> Unit,
    onUpdateDeliveryStage: (String) -> Unit,
    progress: ActionProgress,
    onOpenEmailComposer: () -> Unit,
    onOpenWhatsappDialog: () -> Unit,
    onDismiss: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = order.displayClientTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = order.documentReferenceLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            WawasanStatusBadge(
                text = stringResource(id = order.status.labelResId()),
                highlighted = order.status.isPositiveHighlight(),
            )
        }

        HorizontalDivider(color = WawasanTheme.colors.border)

        DetailLine(stringResource(id = R.string.documents_detail_total), order.displayTotalMyr, mono = true)
        DetailLine(stringResource(id = R.string.documents_detail_event_date), order.displayEventDate)
        // The number under the customer's name is not repeated here.
        if (order.issuedInvoiceNumber.isNotBlank() && order.issuedInvoiceNumber != order.documentReferenceLabel) {
            DetailLine(stringResource(id = R.string.documents_detail_invoice_no), order.issuedInvoiceNumber, mono = true)
        }
        if (order.quoteNo.isNotBlank() && order.quoteNo != order.documentReferenceLabel) {
            DetailLine(stringResource(id = R.string.documents_detail_quote_no), order.quoteNo, mono = true)
        }
        val emailProblem = invoiceEmailProblem(order.invoiceDeliveryStatus)
        if (isAdmin && emailProblem != null) {
            Column(Modifier.testTag("order_email_problem")) {
                Text(stringResource(emailProblem.first), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                Text(stringResource(emailProblem.second), style = MaterialTheme.typography.bodySmall, color = WawasanTheme.colors.textMuted)
            }
        }
        if (order.hasValidPetronasCodeFormat) {
            DetailLine(stringResource(id = R.string.documents_detail_code), order.companyCode, mono = true)
        }
        if (order.name.isNotBlank()) {
            DetailLine(stringResource(id = R.string.documents_detail_contact), order.name)
        }
        if (order.email.isNotBlank()) {
            DetailLine(stringResource(id = R.string.documents_detail_email), order.email)
        }
        if (order.contact.isNotBlank()) {
            DetailLine(stringResource(id = R.string.documents_detail_phone), order.contact, mono = true)
        }
        if (order.location.isNotBlank()) {
            DetailLine(stringResource(id = R.string.documents_detail_location), order.location)
        }
        if (order.billingAddress.isNotBlank()) {
            DetailLine(stringResource(id = R.string.documents_detail_billing_address), order.billingAddress)
        }
        if (order.menu.isNotBlank() || order.meals.isNotEmpty()) {
            val summary = listOfNotNull(
                order.menu.takeIf { it.isNotBlank() },
                order.meals.map { stringResource(mealLabel(it)) }.takeIf { it.isNotEmpty() }?.joinToString(", "),
                order.quantity.takeIf { it > 0 }?.let { "$it pax" },
            ).joinToString(" · ")
            DetailLine(stringResource(id = R.string.documents_detail_menu), summary)
        }
        if (order.notes.isNotBlank()) {
            DetailLine(stringResource(id = R.string.documents_detail_notes), order.notes)
        }

        HorizontalDivider(color = WawasanTheme.colors.border)

        if (!order.hasIssuedInvoice && !isAdmin) {
            Text(
                text = stringResource(id = R.string.documents_invoice_not_issued_hint),
                style = MaterialTheme.typography.bodySmall,
                color = WawasanTheme.colors.textMuted,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (order.hasIssuedInvoice) {
                Button(
                    onClick = onOpenInvoicePdf,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.weight(1f).testTag("sheet_open_invoice_pdf_button"),
                ) {
                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(text = stringResource(id = R.string.documents_pdf_invoice))
                }
            }
            OutlinedButton(
                onClick = onOpenQuotationPdf,
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.weight(1f).testTag("sheet_open_quotation_pdf_button"),
            ) {
                Icon(Icons.Outlined.RequestQuote, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(8.dp))
                Text(text = stringResource(id = R.string.documents_pdf_quotation))
            }
        }

        OrderExtraButtons(order, isAdmin, extras, onDone)

        if (!isAdmin && order.canRequestCancellation) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (order.status == OrderStatus.PENDING) {
                    OutlinedButton(onClick = onRemindRestaurant, enabled = !isActionRunning) {
                        Text(stringResource(R.string.customer_action_remind))
                    }
                }
                TextButton(onClick = onRequestCancellation, enabled = !isActionRunning) {
                    Text(
                        text = stringResource(R.string.customer_action_cancel),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        if (isAdmin) {
            HorizontalDivider(color = WawasanTheme.colors.border)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.AdminPanelSettings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(id = R.string.admin_section_actions),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            // Payment Status & Official Delivery (Email / WhatsApp) for issued invoices
            if (order.canTogglePayment || order.canEmailIssuedInvoice || order.canUpdateDeliveryStage) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (order.canTogglePayment) {
                        val targetPaid = !order.isPaid
                        OutlinedButton(
                            onClick = { onRequestPaymentToggle(targetPaid) },
                            enabled = !isActionRunning,
                            modifier = Modifier.testTag("admin_toggle_payment_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Payments,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = stringResource(
                                    id = if (targetPaid) R.string.admin_action_mark_paid else R.string.admin_action_mark_unpaid,
                                ),
                            )
                        }
                    }
                    if (order.canEmailIssuedInvoice) {
                        OutlinedButton(
                            onClick = onOpenEmailComposer,
                            enabled = !isActionRunning,
                            modifier = Modifier.testTag("admin_email_invoice_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Email,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(text = stringResource(id = R.string.admin_action_email_invoice))
                        }
                        OutlinedButton(
                            onClick = onOpenWhatsappDialog,
                            enabled = !isActionRunning,
                            modifier = Modifier.testTag("admin_whatsapp_invoice_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Chat,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(text = stringResource(id = R.string.admin_action_whatsapp))
                        }
                    }
                    // Delivery stage is separate from billing status.
                    if (order.canUpdateDeliveryStage) {
                        if (order.effectiveDeliveryStage != "on_the_way") {
                            OutlinedButton(
                                onClick = { onUpdateDeliveryStage("on_the_way") },
                                enabled = !isActionRunning && progress.of("on_the_way") == ActionStep.READY,
                                colors = doneButtonColors(progress.of("on_the_way"), isOutlined = true),
                                modifier = Modifier.testTag("admin_stage_otw_button"),
                            ) {
                                ActionLabel(
                                    step = progress.of("on_the_way"),
                                    text = stringResource(R.string.admin_action_on_the_way),
                                    doneText = stringResource(R.string.status_order_in_transit),
                                    icon = Icons.Outlined.LocalShipping,
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { onUpdateDeliveryStage("delivered") },
                            enabled = !isActionRunning && progress.of("delivered") == ActionStep.READY,
                            colors = doneButtonColors(progress.of("delivered"), isOutlined = true),
                            modifier = Modifier.testTag("admin_stage_delivered_button"),
                        ) {
                            ActionLabel(
                                step = progress.of("delivered"),
                                text = stringResource(R.string.admin_action_delivered),
                                doneText = stringResource(R.string.status_order_delivered),
                            )
                        }
                    }
                }
            }

            // Server-valid order status transitions
            val transitions = order.allowedQuickStatusTransitions
            if (transitions.isNotEmpty()) {
                Text(
                    text = stringResource(id = R.string.admin_action_status_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = WawasanTheme.colors.textMuted,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    transitions.forEach { target ->
                        FilterChip(
                            selected = false,
                            enabled = !isActionRunning,
                            onClick = { onRequestStatusChange(target) },
                            label = { Text(text = stringResource(id = target.labelResId())) },
                            modifier = Modifier.testTag("admin_status_chip_${target.raw}"),
                        )
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            if (isAdmin) OrderDeleteButton(order, extras, onDone) else Spacer(Modifier)
            TextButton(onClick = onDismiss, modifier = Modifier.flushEnd()) {
                Text(text = stringResource(id = R.string.documents_detail_close))
            }
        }
    }
}

@Composable
private fun DetailLine(
    label: String,
    value: String,
    mono: Boolean = false,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = WawasanTheme.colors.textMuted,
            modifier = Modifier.weight(0.38f).alignByBaseline(),
        )
        Text(
            text = value,
            style = if (mono) {
                MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily)
            } else {
                MaterialTheme.typography.bodyMedium
            },
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.62f).alignByBaseline(),
        )
    }
}

/** What went wrong with the invoice e-mail and what to do, as in Pu. Null when there is nothing to do. */
internal fun invoiceEmailProblem(status: String): Pair<Int, Int>? = when (status) {
    "failed" -> R.string.admin_invoice_email_failed to R.string.admin_invoice_email_failed_hint
    "uncertain" -> R.string.admin_invoice_email_uncertain to R.string.admin_invoice_email_uncertain_hint
    "revised" -> R.string.admin_invoice_revised to R.string.admin_invoice_revised_hint
    else -> null
}
