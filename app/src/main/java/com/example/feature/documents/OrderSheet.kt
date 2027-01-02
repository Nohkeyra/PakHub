package com.example.feature.documents

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.RequestQuote
import androidx.compose.material.icons.outlined.Thunderstorm
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.BusyMark
import com.example.core.designsystem.ActionLabel
import com.example.core.designsystem.ActionStep
import com.example.core.designsystem.Button
import com.example.core.designsystem.ConfirmDialog
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.WawasanMotion
import com.example.core.designsystem.doneButtonColors
import com.example.core.dial
import com.example.core.time.SHORT_DAY
import com.example.core.time.formatDay
import com.example.core.time.formatTime
import com.example.domain.billing.OrderPricing
import com.example.domain.billing.PaymentReminder
import com.example.domain.billing.RejectionReason
import com.example.domain.delivery.DeliveryWeather
import com.example.domain.delivery.Sky
import com.example.domain.delivery.arrivesAt
import com.example.domain.model.CancelBlock
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.domain.model.OrderStep
import com.example.domain.model.canHideOwn
import com.example.domain.model.cancelBlock
import com.example.domain.model.formatMyr
import com.example.domain.model.isRemovedByRestaurant
import com.example.domain.model.nextStep
import com.example.feature.billing.mealLabel
import com.example.feature.booking.FinanceAccepted
import com.example.ui.theme.asCode
import com.example.ui.theme.WawasanTheme
import com.example.ui.theme.FigureSize
import com.example.ui.theme.figure

private enum class SheetPage { ORDER, MORE, STATUS }

private enum class SheetDialog { EDIT, HIDE, DELETE, EMAIL, OTHER_DAY }

/** One thing that can be done with the order, as a round button or as a row. */
private class SheetAction(
    val icon: ImageVector,
    val label: String,
    val tag: String,
    /** Said instead of a short [label]. */
    val description: String = label,
    val isDanger: Boolean = false,
    val opensPage: Boolean = false,
    val step: ActionStep = ActionStep.READY,
    /** Reading and calling are never held up by a running action. */
    val changesOrder: Boolean = true,
    val onClick: () -> Unit,
)

/** An order: what it is, its next step, and the rest behind round buttons and "More". */
@Composable
internal fun OrderSheet(
    order: OrderRecord,
    isAdmin: Boolean,
    extras: OrderExtraActions,
    english: Boolean,
    today: String,
    onDone: () -> Unit,
    isActionRunning: Boolean,
    onRequestCancellation: () -> Unit,
    onRemindRestaurant: () -> Unit,
    onOpenInvoicePdf: () -> Unit,
    onOpenQuotationPdf: () -> Unit,
    onRequestStatusChange: (OrderStatus) -> Unit,
    /** The restaurant answers a customer who asks to cancel. */
    onAnswerCancellation: () -> Unit,
    onRequestPaymentToggle: (Boolean) -> Unit,
    onUpdateDeliveryStage: (String) -> Unit,
    progress: ActionProgress,
    onOpenEmailComposer: () -> Unit,
    onOpenWhatsappDialog: () -> Unit,
) {
    var page by rememberSaveable(order.id) { mutableStateOf(SheetPage.ORDER) }
    var dialog by rememberSaveable(order.id) { mutableStateOf<SheetDialog?>(null) }
    var isPhoneMissing by rememberSaveable(order.id) { mutableStateOf(false) }
    val context = LocalContext.current
    val run = { action: () -> Unit -> onDone(); action() }

    // A pressed button stays in its place until its tick was seen, also when the order has already moved on.
    val next = when (progress.button) {
        STAGE_ON_THE_WAY -> OrderStep.ON_THE_WAY
        STAGE_DELIVERED -> OrderStep.DELIVERED
        else -> order.nextStep(isAdmin)
    }
    val leave = {
        if (order.eventDateKey.isNotBlank() && order.eventDateKey != today) {
            dialog = SheetDialog.OTHER_DAY
        } else {
            onUpdateDeliveryStage(STAGE_ON_THE_WAY)
        }
    }

    val price = SheetAction(Icons.Outlined.RequestQuote, stringResource(R.string.pricing_title), "order_price") {
        run { extras.onPrice(order) }
    }
    val onTheWay = SheetAction(
        Icons.Outlined.LocalShipping, stringResource(R.string.admin_action_on_the_way), "admin_stage_otw_button",
        step = progress.of(STAGE_ON_THE_WAY), onClick = leave,
    )
    val delivered = SheetAction(
        Icons.Outlined.CheckCircle, stringResource(R.string.admin_action_delivered), "admin_stage_delivered_button",
        step = progress.of(STAGE_DELIVERED),
    ) { onUpdateDeliveryStage(STAGE_DELIVERED) }
    val payment = SheetAction(
        Icons.Outlined.Payments,
        stringResource(if (order.isPaid) R.string.admin_action_mark_unpaid else R.string.admin_action_mark_paid),
        "admin_toggle_payment_button",
    ) { onRequestPaymentToggle(!order.isPaid) }
    val status = SheetAction(
        Icons.Outlined.Flag, stringResource(R.string.sheet_status), "order_status", opensPage = true,
    ) { page = SheetPage.STATUS }
    val invoicePdf = SheetAction(
        Icons.Outlined.PictureAsPdf, "PDF", "sheet_open_invoice_pdf_button",
        description = stringResource(R.string.documents_pdf_invoice), changesOrder = false, onClick = onOpenInvoicePdf,
    )
    val track = SheetAction(
        Icons.Outlined.Place, stringResource(R.string.sheet_track), "order_track",
        description = stringResource(R.string.tracking_open), changesOrder = false,
    ) { run { extras.onTrack(order) } }
    val reorder = SheetAction(
        Icons.Outlined.Replay, stringResource(R.string.order_reorder), "order_reorder", changesOrder = false,
    ) { run { extras.onReorder(order) } }
    val quotationName = stringResource(R.string.documents_pdf_quotation)

    val quick = buildList {
        if (!order.hasIssuedInvoice) {
            add(
                SheetAction(
                    Icons.Outlined.PictureAsPdf, "PDF", "sheet_open_quotation_pdf_button",
                    description = quotationName, changesOrder = false, onClick = onOpenQuotationPdf,
                ),
            )
        } else if (next != OrderStep.OPEN_INVOICE) {
            add(invoicePdf)
        }
        if (isAdmin) {
            // The answer a new customer waits for; the price may come later.
            if (order.status == OrderStatus.PENDING) {
                add(
                    SheetAction(Icons.Outlined.CheckCircle, stringResource(R.string.sheet_approve), "order_approve") {
                        onRequestStatusChange(OrderStatus.APPROVED)
                    },
                )
            }
            if (order.canEmailIssuedInvoice) {
                add(
                    SheetAction(
                        Icons.AutoMirrored.Outlined.Chat, stringResource(R.string.admin_action_whatsapp),
                        "admin_whatsapp_invoice_button", onClick = onOpenWhatsappDialog,
                    ),
                )
            }
            if (order.contact.any(Char::isDigit)) {
                add(
                    SheetAction(
                        Icons.Outlined.Call, stringResource(R.string.documents_detail_phone), "order_call", changesOrder = false,
                    ) { isPhoneMissing = !context.dial(order.contact) },
                )
            }
            if (order.canUpdateDeliveryStage) {
                add(
                    SheetAction(Icons.Outlined.Place, stringResource(R.string.sheet_rider), "order_rider", changesOrder = false) {
                        run { extras.onTrack(order) }
                    },
                )
            }
            add(
                SheetAction(Icons.Outlined.MoreHoriz, stringResource(R.string.sheet_more), "order_more", changesOrder = false) {
                    page = SheetPage.MORE
                },
            )
        } else {
            if (order.hasIssuedInvoice) {
                add(
                    SheetAction(
                        Icons.Outlined.RequestQuote, stringResource(R.string.sheet_quotation), "sheet_open_quotation_pdf_button",
                        description = quotationName, changesOrder = false, onClick = onOpenQuotationPdf,
                    ),
                )
            }
            if (order.status == OrderStatus.PENDING && !order.isRemovedByRestaurant) {
                add(
                    SheetAction(
                        Icons.Outlined.Edit, stringResource(R.string.sheet_edit), "order_edit",
                        description = stringResource(R.string.order_edit),
                    ) { dialog = SheetDialog.EDIT },
                )
            }
            if (next != OrderStep.REORDER) add(reorder)
            // Too close to the event the button stays, and says to phone.
            if (order.cancelBlock().let { it == null || it == CancelBlock.TOO_LATE }) {
                add(
                    SheetAction(
                        Icons.Outlined.Close, stringResource(R.string.customer_action_cancel), "order_cancel",
                        isDanger = true, onClick = onRequestCancellation,
                    ),
                )
            }
            if (order.canHideOwn) {
                add(
                    SheetAction(
                        Icons.Outlined.VisibilityOff, stringResource(R.string.sheet_hide), "order_hide",
                        description = stringResource(R.string.order_hide),
                    ) { dialog = SheetDialog.HIDE },
                )
            }
        }
    }

    val delivery = buildList {
        if (order.canUpdateDeliveryStage) {
            if (next != OrderStep.ON_THE_WAY && !order.isOnTheWay) add(onTheWay)
            if (next != OrderStep.DELIVERED || page == SheetPage.MORE) add(delivered)
        }
    }
    val billing = buildList {
        if (order.canTogglePayment && next != OrderStep.MARK_PAID) add(payment)
        if (order.canEmailIssuedInvoice) {
            add(
                SheetAction(
                    Icons.Outlined.Email, stringResource(R.string.admin_action_email_invoice), "admin_email_invoice_button",
                    onClick = onOpenEmailComposer,
                ),
            )
        }
        if (OrderPricing.canPrice(order) && next != OrderStep.PRICE) {
            add(
                SheetAction(Icons.Outlined.RequestQuote, stringResource(R.string.pricing_change), "order_price") {
                    run { extras.onPrice(order) }
                },
            )
        }
        if (order.hasInvoiceVersions) {
            add(
                SheetAction(
                    Icons.Outlined.History, stringResource(R.string.revisions_title), "order_revisions", changesOrder = false,
                ) { run { extras.onRevisions(order) } },
            )
        }
        if (order.hasIssuedInvoice) {
            add(
                SheetAction(
                    Icons.Outlined.PictureAsPdf, quotationName, "sheet_open_quotation_pdf_button",
                    changesOrder = false, onClick = onOpenQuotationPdf,
                ),
            )
        }
    }
    val ofOrder = buildList {
        add(
            SheetAction(
                Icons.AutoMirrored.Outlined.Send, stringResource(R.string.message_title), "order_message", changesOrder = false,
            ) { run { extras.onMessage(order) } },
        )
        add(reorder)
        if (order.allowedQuickStatusTransitions.isNotEmpty()) add(status)
        // A debt stays on the list until it is paid or cancelled.
        if (!order.isUnpaidInvoice) {
            add(
                SheetAction(Icons.Outlined.DeleteOutline, stringResource(R.string.order_delete), "order_delete", isDanger = true) {
                    dialog = SheetDialog.DELETE
                },
            )
        }
    }
    val more = listOf(
        R.string.sheet_group_delivery to delivery,
        R.string.sheet_group_billing to billing,
        R.string.sheet_group_order to ofOrder,
    ).filter { (_, actions) -> actions.isNotEmpty() }

    val primary = when (next) {
        OrderStep.DECIDE -> SheetAction(
            Icons.Outlined.Flag, stringResource(R.string.admin_cancel_request_answer), "order_answer_cancel",
            onClick = onAnswerCancellation,
        )
        OrderStep.PRICE -> price
        OrderStep.ON_THE_WAY -> onTheWay
        OrderStep.DELIVERED -> delivered
        OrderStep.MARK_PAID -> payment
        OrderStep.REMIND -> SheetAction(
            Icons.Outlined.NotificationsNone, stringResource(R.string.customer_action_remind), "order_remind",
            onClick = onRemindRestaurant,
        )
        OrderStep.TRACK -> track
        OrderStep.OPEN_INVOICE -> invoicePdf
        OrderStep.REORDER -> reorder
        null -> null
    }

    val goBack = { page = if (page == SheetPage.STATUS) SheetPage.MORE else SheetPage.ORDER }
    BackHandler(enabled = page != SheetPage.ORDER, onBack = goBack)

    AnimatedContent(
        targetState = page,
        transitionSpec = {
            (fadeIn(tween(WawasanMotion.QUICK, delayMillis = WawasanMotion.INSTANT)) togetherWith fadeOut(tween(WawasanMotion.INSTANT)))
                .using(SizeTransform { _, _ -> tween(WawasanMotion.STANDARD, easing = WawasanMotion.Emphasized) })
        },
        contentAlignment = Alignment.TopStart,
        label = "sheet page",
    ) { shown ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            when (shown) {
                SheetPage.ORDER -> {
                    OrderSummary(
                        order, isAdmin, english, extras.weather,
                        onEmailProblem = { dialog = SheetDialog.EMAIL },
                        onRemindPayment = { run { extras.onRemindPayment(order) } },
                    )
                    if (primary != null) PrimaryAction(primary, isEnabled = !(isActionRunning && primary.changesOrder))
                    QuickActions(quick, isActionRunning)
                    if (isPhoneMissing) {
                        ErrorNotice(stringResource(R.string.rider_no_app), Modifier.padding(top = 12.dp))
                    }
                }
                SheetPage.MORE -> {
                    PageTitle(stringResource(R.string.sheet_more), order, goBack)
                    more.forEachIndexed { index, (name, actions) ->
                        GroupName(stringResource(name), isFirst = index == 0)
                        actions.forEach { ActionRow(it, isEnabled = !(isActionRunning && it.changesOrder)) }
                    }
                }
                SheetPage.STATUS -> {
                    PageTitle(stringResource(R.string.sheet_status), order, goBack)
                    // Transitions the server accepts.
                    order.allowedQuickStatusTransitions.forEach { target ->
                        val stops = target == OrderStatus.REJECTED || target == OrderStatus.CANCELLED
                        ActionRow(
                            SheetAction(
                                if (stops) Icons.Outlined.Close else Icons.Outlined.CheckCircle,
                                stringResource(target.labelResId()), "admin_status_${target.raw}", isDanger = stops,
                            ) { onRequestStatusChange(target) },
                            isEnabled = !isActionRunning,
                        )
                    }
                }
            }
        }
    }

    val close = { dialog = null }
    when (dialog) {
        SheetDialog.EDIT -> EditOrderDialog(
            order = order,
            onSave = { time, notes -> run { extras.onEditOwn(order, time, notes) } },
            onDismiss = close,
        )
        SheetDialog.HIDE -> ConfirmDialog(
            title = stringResource(R.string.order_hide),
            body = stringResource(R.string.order_hide_body),
            confirm = stringResource(R.string.order_hide),
            onConfirm = { run { extras.onHideOwn(order) } },
            onDismiss = close,
        )
        SheetDialog.DELETE -> ConfirmDialog(
            title = stringResource(R.string.order_delete),
            body = stringResource(R.string.order_delete_body, order.documentReferenceLabel),
            confirm = stringResource(R.string.order_delete),
            onConfirm = { run { extras.onDeleteAsAdmin(order) } },
            onDismiss = close,
            isDanger = true,
        )
        SheetDialog.EMAIL -> invoiceEmailProblem(order.invoiceDeliveryStatus)?.let { problem ->
            ConfirmDialog(
                title = stringResource(problem.title),
                body = stringResource(problem.body) + " " + stringResource(problem.hint),
                confirm = stringResource(R.string.admin_action_email_invoice),
                onConfirm = onOpenEmailComposer,
                onDismiss = close,
            )
        }
        SheetDialog.OTHER_DAY -> ConfirmDialog(
            title = stringResource(R.string.sheet_other_day_title),
            body = stringResource(R.string.sheet_other_day_body, formatDay(order.eventDateKey, SHORT_DAY, english)),
            confirm = stringResource(R.string.admin_action_on_the_way),
            onConfirm = { onUpdateDeliveryStage(STAGE_ON_THE_WAY) },
            onDismiss = close,
        )
        null -> Unit
    }
}

private const val STAGE_ON_THE_WAY = "on_the_way"
private const val STAGE_DELIVERED = "delivered"

@Composable
private fun OrderSummary(
    order: OrderRecord,
    isAdmin: Boolean,
    english: Boolean,
    findWeather: suspend (OrderRecord) -> DeliveryWeather?,
    onEmailProblem: () -> Unit,
    onRemindPayment: () -> Unit,
) {
    var isOpen by rememberSaveable(order.id) { mutableStateOf(false) }
    val muted = WawasanTheme.colors.textMuted
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(
                order.displayClientTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Reference(order)
        }
        OrderStatusWord(order, Modifier.padding(top = 4.dp))
    }

    Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val hasPrice = (order.totalAmount ?: 0.0) > 0.0
        Text(
            if (hasPrice) order.displayTotalMyr else stringResource(R.string.sheet_no_price),
            style = if (hasPrice) figure(FigureSize.LARGE) else MaterialTheme.typography.titleMedium,
            color = if (hasPrice) MaterialTheme.colorScheme.onSurface else muted,
            modifier = Modifier.alignByBaseline(),
        )
        if (order.hasIssuedInvoice && !order.isRemovedByRestaurant) {
            Text(
                stringResource(if (order.isPaid) R.string.documents_badge_paid else R.string.documents_badge_unpaid),
                style = MaterialTheme.typography.bodyMedium,
                color = if (order.isPaid) WawasanTheme.colors.statusSuccess else muted,
                modifier = Modifier.alignByBaseline(),
            )
        }
    }

    endedText(order)?.let { text ->
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 12.dp).testTag("order_ended"),
        )
    }

    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val day = if (order.eventDateKey.isBlank()) order.displayEventDate(english) else formatDay(order.eventDateKey, "EEE $SHORT_DAY", english)
        val pax = if (order.quantity > 0) stringResource(R.string.documents_detail_pax_format, order.quantity) else ""
        Text(
            listOf(day, formatTime(order.time), pax).filter { it.isNotBlank() }.joinToString(" · "),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        val weather by produceState<DeliveryWeather?>(null, order.arrivesAt, order.location, order.latitude, order.longitude) {
            value = findWeather(order)
        }
        weather?.let { WeatherLine(it) }
        val place = listOf(order.location, order.locationDetails).map { it.trim() }.filter { it.isNotBlank() }.joinToString(", ")
            .ifBlank { if (order.isPickup) stringResource(R.string.booking_pickup) else "" }
        val meals = order.meals.map { stringResource(mealLabel(it)) }.joinToString(", ")
        val style = when (order.preparationType) {
            "buffet" -> stringResource(R.string.booking_style_buffet)
            "meal_box" -> stringResource(R.string.booking_style_box)
            else -> ""
        }
        val paxByMeal = order.meals.mapNotNull { meal -> order.paxByMeal[meal]?.let { "${stringResource(mealLabel(meal))} $it" } }
        val serving = (listOf(style) + paxByMeal).filter { it.isNotBlank() }.joinToString(" · ")
        // The written menu already names its meals.
        listOf(place, serving, order.menu.trim().ifBlank { meals }, order.notes.trim()).filter { it.isNotBlank() }.forEach { fact ->
            Text(
                fact,
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
                maxLines = if (isOpen) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    val problem = invoiceEmailProblem(order.invoiceDeliveryStatus)
    if (isAdmin && problem != null) {
        NoticeRow(
            icon = Icons.Outlined.ErrorOutline,
            text = stringResource(problem.title),
            tint = MaterialTheme.colorScheme.error,
            isEnabled = order.canEmailIssuedInvoice,
            tag = "order_email_problem",
            onClick = onEmailProblem,
        )
    }

    val unpaidDays = if (isAdmin) PaymentReminder.dueDays(order) else 0
    if (unpaidDays > 0) {
        val canSend = PaymentReminder.canSend(order)
        val isFailed = order.paymentReminderStatus == "failed"
        NoticeRow(
            icon = if (isFailed) Icons.Outlined.ErrorOutline else Icons.Outlined.NotificationsNone,
            text = when {
                isFailed -> stringResource(R.string.order_reminder_failed)
                canSend -> stringResource(R.string.order_reminder_send, unpaidDays)
                order.paymentReminderStatus == "uncertain" -> stringResource(R.string.order_reminder_uncertain)
                else -> stringResource(R.string.order_reminder_sent, unpaidDays)
            },
            tint = if (isFailed) MaterialTheme.colorScheme.error else if (canSend) MaterialTheme.colorScheme.primary else muted,
            isEnabled = canSend,
            tag = "order_payment_reminder",
            onClick = onRemindPayment,
        )
    }

    val turn by animateFloatAsState(if (isOpen) 180f else 0f, tween(WawasanMotion.QUICK), label = "details arrow")
    Row(
        modifier = Modifier
            .padding(top = 4.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(role = Role.Button) { isOpen = !isOpen }
            .heightIn(min = 48.dp)
            .semantics {
                if (isOpen) collapse { isOpen = false; true } else expand { isOpen = true; true }
            }
            .testTag("order_details"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            stringResource(R.string.sheet_details),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Icon(
            Icons.Outlined.KeyboardArrowDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp).rotate(turn),
        )
    }
    AnimatedVisibility(
        visible = isOpen,
        enter = fadeIn(tween(WawasanMotion.QUICK)) + expandVertically(tween(WawasanMotion.STANDARD, easing = WawasanMotion.Emphasized)),
        exit = fadeOut(tween(WawasanMotion.INSTANT)) + shrinkVertically(tween(WawasanMotion.QUICK)),
    ) {
        Column(Modifier.padding(top = 4.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // The number under the customer's name is not repeated here.
            val shownNumber = order.documentReferenceLabel
            DetailLine(R.string.documents_detail_invoice_no, order.issuedInvoiceNumber.takeIf { it != shownNumber }, mono = true)
            DetailLine(R.string.documents_detail_quote_no, order.quoteNo.takeIf { it != shownNumber }, mono = true)
            DetailLine(R.string.documents_detail_code, order.companyCode.takeIf { order.hasValidPetronasCodeFormat }, mono = true)
            DetailLine(R.string.documents_detail_department, order.department.ifBlank { order.division })
            DetailLine(R.string.documents_detail_attn, order.attn.takeIf { it != order.name })
            DetailLine(R.string.documents_detail_contact, order.name)
            DetailLine(R.string.documents_detail_phone, order.contact, mono = true)
            DetailLine(R.string.documents_detail_email, order.email)
            DetailLine(R.string.documents_detail_finance_email, order.financeEmail, mark = { FinanceAccepted() })
            DetailLine(R.string.documents_detail_billing_address, order.billingAddress)
        }
    }
}

/** One thing about the invoice that waits for the admin. The arrow says that a press leads somewhere. */
@Composable
private fun NoticeRow(icon: ImageVector, text: String, tint: Color, isEnabled: Boolean, tag: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = isEnabled,
        shape = MaterialTheme.shapes.medium,
        color = WawasanTheme.colors.surfaceElevated,
        contentColor = tint,
        modifier = Modifier.padding(top = 16.dp).testTag(tag),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            if (isEnabled) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/** Why the restaurant turned the order down, or what a cancelled order still costs. Null when neither was given. */
@Composable
private fun endedText(order: OrderRecord): String? {
    val charge = order.cancellationCharge?.takeIf { it > 0.0 }
    val reason = RejectionReason.entries.firstOrNull { it.code == order.rejectionReasonCode }
    return when {
        order.isRemovedByRestaurant -> stringResource(R.string.order_removed_note)
        order.status == OrderStatus.CANCELLED && charge != null -> stringResource(R.string.order_cancellation_charge, formatMyr(charge))
        order.status == OrderStatus.REJECTED && reason != null -> stringResource(R.string.order_rejection_reason, stringResource(reason.labelResId()))
        else -> null
    }
}

@Composable
private fun WeatherLine(weather: DeliveryWeather) {
    val (icon, name) = when (weather.sky) {
        Sky.CLEAR -> Icons.Outlined.WbSunny to R.string.weather_clear
        Sky.CLOUDY -> Icons.Outlined.Cloud to R.string.weather_cloudy
        Sky.FOG -> Icons.Outlined.Cloud to R.string.weather_fog
        Sky.LIGHT_RAIN -> Icons.Outlined.WaterDrop to R.string.weather_light_rain
        Sky.RAIN -> Icons.Outlined.WaterDrop to R.string.weather_rain
        Sky.HEAVY_RAIN -> Icons.Outlined.WaterDrop to R.string.weather_heavy_rain
        Sky.THUNDER -> Icons.Outlined.Thunderstorm to R.string.weather_thunder
    }
    Row(
        Modifier.testTag("order_weather"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, contentDescription = null, tint = WawasanTheme.colors.textMuted, modifier = Modifier.size(20.dp))
        Text(
            listOfNotNull(stringResource(name), weather.temperature?.let { "$it°" }).joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
internal fun Reference(order: OrderRecord) = Text(
    order.documentReferenceLabel,
    style = MaterialTheme.typography.labelLarge.asCode(),
    color = MaterialTheme.colorScheme.primary,
)

@Composable
private fun DetailLine(label: Int, value: String?, mono: Boolean = false, mark: (@Composable () -> Unit)? = null) {
    if (value.isNullOrBlank()) return
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(label),
            style = MaterialTheme.typography.bodySmall,
            color = WawasanTheme.colors.textMuted,
            modifier = Modifier.weight(0.38f).alignByBaseline(),
        )
        Column(Modifier.weight(0.62f).alignByBaseline(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium.let { if (mono) it.asCode() else it },
                color = MaterialTheme.colorScheme.onSurface,
            )
            mark?.invoke()
        }
    }
}

@Composable
private fun PrimaryAction(action: SheetAction, isEnabled: Boolean) {
    Button(
        onClick = action.onClick,
        enabled = isEnabled && action.step == ActionStep.READY,
        colors = doneButtonColors(action.step),
        modifier = Modifier.padding(top = 4.dp).fillMaxWidth().heightIn(min = 52.dp).testTag(action.tag),
    ) {
        ActionLabel(step = action.step, text = action.description, doneText = doneText(action), icon = action.icon)
    }
}

/** What a delivery button says once the server has confirmed it. */
@Composable
private fun doneText(action: SheetAction): String = when (action.tag) {
    "admin_stage_otw_button" -> stringResource(R.string.status_order_in_transit)
    "admin_stage_delivered_button" -> stringResource(R.string.status_order_delivered)
    else -> action.label
}

@Composable
private fun QuickActions(actions: List<SheetAction>, isActionRunning: Boolean) {
    Row(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        actions.forEach { action ->
            val isEnabled = !(isActionRunning && action.changesOrder)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.medium)
                    .clickable(enabled = isEnabled, role = Role.Button, onClick = action.onClick)
                    .alpha(if (isEnabled) 1f else DISABLED)
                    .padding(vertical = 4.dp, horizontal = 4.dp)
                    .testTag(action.tag),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = WawasanTheme.colors.surfaceElevated,
                    contentColor = if (action.isDanger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                ) {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        Icon(action.icon, contentDescription = null, modifier = Modifier.size(24.dp))
                    }
                }
                Text(
                    action.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = WawasanTheme.colors.textMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (action.description == action.label) {
                        Modifier
                    } else {
                        Modifier.semantics { contentDescription = action.description }
                    },
                )
            }
        }
    }
}

@Composable
private fun PageTitle(title: String, order: OrderRecord, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
        IconButton(onClick = onBack, modifier = Modifier.offset(x = (-12).dp).testTag("order_page_back")) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.sheet_back))
        }
        // In line with the words of the rows below.
        Column(Modifier.offset(x = (-8).dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Reference(order)
        }
    }
}

@Composable
private fun GroupName(text: String, isFirst: Boolean) = Text(
    text,
    style = MaterialTheme.typography.labelLarge,
    color = WawasanTheme.colors.textMuted,
    modifier = Modifier.padding(top = if (isFirst) 8.dp else 16.dp, bottom = 4.dp).semantics { heading() },
)

@Composable
private fun ActionRow(action: SheetAction, isEnabled: Boolean) {
    val color = if (action.isDanger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled = isEnabled && action.step == ActionStep.READY, role = Role.Button, onClick = action.onClick)
            .alpha(if (isEnabled || action.step != ActionStep.READY) 1f else DISABLED)
            .heightIn(min = 52.dp)
            .testTag(action.tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        CompositionLocalProvider(LocalContentColor provides if (action.isDanger) color else WawasanTheme.colors.textMuted) {
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                when (action.step) {
                    ActionStep.BUSY -> BusyMark()
                    ActionStep.DONE -> Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
                    ActionStep.READY -> Icon(action.icon, contentDescription = null, modifier = Modifier.size(24.dp))
                }
            }
        }
        Text(action.label, style = MaterialTheme.typography.bodyLarge, color = color, modifier = Modifier.weight(1f))
        if (action.opensPage) {
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = WawasanTheme.colors.textMuted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private const val DISABLED = 0.38f

/** What went wrong with the invoice e-mail, in one line and in full, and what to do about it. */
internal data class InvoiceEmailProblem(val title: Int, val body: Int, val hint: Int)

/** The same cases as in Pu. Null when there is nothing to do. */
internal fun invoiceEmailProblem(status: String): InvoiceEmailProblem? = when (status) {
    "failed" -> InvoiceEmailProblem(
        R.string.sheet_email_failed, R.string.admin_invoice_email_failed, R.string.admin_invoice_email_failed_hint,
    )
    "uncertain" -> InvoiceEmailProblem(
        R.string.sheet_email_uncertain, R.string.admin_invoice_email_uncertain, R.string.admin_invoice_email_uncertain_hint,
    )
    "revised" -> InvoiceEmailProblem(
        R.string.sheet_email_revised, R.string.admin_invoice_revised, R.string.admin_invoice_revised_hint,
    )
    else -> null
}
