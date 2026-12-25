package com.example.feature.documents

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.BigFigure
import com.example.core.designsystem.Button
import com.example.core.designsystem.ConfirmDialog
import com.example.core.designsystem.GoldPanel
import com.example.core.designsystem.HeritageCream
import com.example.core.designsystem.HeritageInk
import com.example.core.designsystem.WawasanField
import com.example.core.time.formatDay
import com.example.domain.billing.formatCents
import com.example.domain.booking.BookingPolicy
import com.example.domain.model.OrderCancellation
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.feature.booking.formatTime
import com.example.ui.theme.FigureSize
import com.example.ui.theme.WawasanTheme
import com.example.ui.theme.figure

private enum class Ending { WITHOUT_CHARGE, WITH_CHARGE, KEEP }

/**
 * The one place where the restaurant cancels an order or answers a customer who asks to cancel.
 * The same choices as `CancelOrderDialog.tsx` in Pu, in PakHub's own style.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CancelOrderSheet(
    order: OrderRecord,
    today: String,
    english: Boolean,
    /** The charge in cents, or null when the customer pays nothing. */
    onCancelOrder: (Long?) -> Unit,
    onKeepOrder: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        CancelOrderChoices(
            order, today, english,
            onCancelOrder = { onDismiss(); onCancelOrder(it) },
            onKeepOrder = { onDismiss(); onKeepOrder() },
            modifier = Modifier.imePadding(),
        )
    }
}

/** What the decision rests on, the choices, and one button that says what it will do. */
@Composable
internal fun CancelOrderChoices(
    order: OrderRecord,
    today: String,
    english: Boolean,
    onCancelOrder: (Long?) -> Unit,
    onKeepOrder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var ending by rememberSaveable(order.id) { mutableStateOf<Ending?>(null) }
    var amount by rememberSaveable(order.id) { mutableStateOf("") }
    val charge = OrderCancellation.parseCharge(amount)
    val isRequested = order.status == OrderStatus.CANCEL_REQUESTED
    var isAsking by rememberSaveable(order.id) { mutableStateOf(false) }

    if (isAsking) {
        val sum = charge.takeIf { ending == Ending.WITH_CHARGE }
        ConfirmDialog(
            title = if (sum == null) {
                stringResource(R.string.admin_cancel_sure, order.displayClientTitle)
            } else {
                stringResource(R.string.admin_cancel_sure_charge, order.displayClientTitle, formatCents(sum))
            },
            body = null,
            confirm = stringResource(R.string.admin_cancel_yes),
            onConfirm = { onCancelOrder(sum) },
            onDismiss = { isAsking = false },
            isDanger = true,
            // "Batal" would read as the cancellation itself.
            dismiss = stringResource(R.string.action_back),
        )
    }
    Column(modifier.fillMaxWidth()) {
        FadingScroll(Modifier.weight(1f, fill = false)) {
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
            EventPanel(order, today, english)
            Text(
                stringResource(if (isRequested) R.string.admin_cancel_question else R.string.admin_cancel_order_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 8.dp).semantics { heading() },
            )
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val danger = MaterialTheme.colorScheme.error
                EndingCard(
                    R.string.admin_cancel_without_charge, R.string.admin_cancel_without_charge_hint, "cancel_without_charge",
                    Icons.Outlined.Block, danger,
                    isSelected = ending == Ending.WITHOUT_CHARGE, onClick = { ending = Ending.WITHOUT_CHARGE },
                )
                EndingCard(
                    R.string.admin_cancel_with_charge, R.string.admin_cancel_with_charge_hint, "cancel_with_charge",
                    Icons.Outlined.Payments, danger,
                    isSelected = ending == Ending.WITH_CHARGE, onClick = { ending = Ending.WITH_CHARGE },
                ) { ChargeField(amount, isWrong = amount.isNotBlank() && charge == null, onChange = { amount = it }) }
                if (isRequested) {
                    EndingCard(
                        R.string.admin_keep_order, R.string.admin_keep_order_hint, "cancel_keep_order",
                        Icons.Outlined.CheckCircle, MaterialTheme.colorScheme.primary,
                        isSelected = ending == Ending.KEEP, onClick = { ending = Ending.KEEP },
                    )
                }
            }
        }
        // Never scrolled away: on a small phone, with large text or above the keyboard, the act stays in reach.
        Column(Modifier.padding(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (order.hasOwnInvoice && (ending == Ending.WITHOUT_CHARGE || ending == Ending.WITH_CHARGE)) {
                Text(
                    stringResource(R.string.admin_cancel_invoice_ends),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            val isKeeping = ending == Ending.KEEP
            Button(
                onClick = {
                    when (ending) {
                        Ending.WITHOUT_CHARGE, Ending.WITH_CHARGE -> isAsking = true
                        Ending.KEEP -> onKeepOrder()
                        null -> Unit
                    }
                },
                enabled = ending != null && (ending != Ending.WITH_CHARGE || charge != null),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isKeeping) WawasanTheme.colors.accentFill else MaterialTheme.colorScheme.error,
                    contentColor = if (isKeeping) WawasanTheme.colors.onAccentFill else MaterialTheme.colorScheme.onError,
                    // It says what is still missing, so it is read, not only seen.
                    disabledContainerColor = WawasanTheme.colors.surfaceElevated,
                    disabledContentColor = WawasanTheme.colors.textMuted,
                ),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("cancel_confirm"),
            ) {
                Text(
                    when {
                        ending == null -> stringResource(R.string.admin_cancel_choose)
                        ending == Ending.WITHOUT_CHARGE -> stringResource(R.string.admin_cancel_do)
                        isKeeping -> stringResource(R.string.admin_keep_order)
                        charge == null -> stringResource(R.string.admin_cancel_type_charge)
                        else -> stringResource(R.string.admin_cancel_do_charge, formatCents(charge))
                    },
                )
            }
        }
    }
}

/** The choices; what goes on below the button fades out instead of being cut. */
@Composable
private fun FadingScroll(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) = Box(modifier) {
    val scroll = rememberScrollState()
    Column(
        Modifier.verticalScroll(scroll).padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
    if (scroll.canScrollForward) {
        val ground = MaterialTheme.colorScheme.surface
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(32.dp)
                .background(Brush.verticalGradient(listOf(ground.copy(alpha = 0f), ground))),
        )
    }
}

/** The amount, typed at once: the card around it is the edge of the field. */
@Composable
private fun ChargeField(amount: String, isWrong: Boolean, onChange: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    val view = remember { BringIntoViewRequester() }
    val keyboard = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(Unit) { focus.requestFocus() }
    // Chosen, and again with every step of the keyboard: the amount stays between the page and the button.
    LaunchedEffect(keyboard) { view.bringIntoView() }
    // The space below keeps the figure clear of the fade above the button.
    Column(Modifier.bringIntoViewRequester(view).padding(bottom = 16.dp)) {
        WawasanField(
            value = amount,
            onValueChange = { onChange(it.take(MAX_AMOUNT_LENGTH)) },
            label = stringResource(R.string.admin_cancel_charge_label),
            prefix = "RM",
            isError = isWrong,
            textStyle = figure(FigureSize.MEDIUM),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            contentPadding = PaddingValues(vertical = 8.dp),
            isFramed = false,
            modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("cancel_charge_amount"),
        )
        Text(
            stringResource(R.string.admin_cancel_charge_hint),
            style = MaterialTheme.typography.bodySmall,
            color = WawasanTheme.colors.accentSoftContent,
        )
    }
}

/** How close the event is and how big: most of the answer lies there. */
@Composable
private fun EventPanel(order: OrderRecord, today: String, english: Boolean) = GoldPanel(contentPadding = PaddingValues(20.dp)) {
    val days = daysBetween(today, order.eventDateKey)
    Row(horizontalArrangement = Arrangement.spacedBy(36.dp)) {
        if (days != null && days > 0) BigFigure(days, pluralStringResource(R.plurals.admin_cancel_days_left, days))
        if (order.quantity > 0) BigFigure(order.quantity, "pax")
    }
    val day = when {
        days == null -> order.displayEventDate
        days == 0 -> stringResource(R.string.admin_home_day_today)
        else -> formatDay(order.eventDateKey, if (order.eventDateKey.take(4) == today.take(4)) "EEEE d MMM" else "EEEE d MMM yyyy", english)
    }
    val price = order.displayTotalMyr.takeIf { (order.totalAmount ?: 0.0) > 0.0 }.orEmpty()
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = HeritageInk,
        contentColor = HeritageCream,
        modifier = Modifier.padding(top = 16.dp).fillMaxWidth(),
    ) {
        Row(
            Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Outlined.Schedule, contentDescription = null, Modifier.size(20.dp))
            // Each fact stays whole when the line is full: never "12:30" on one line and "PM" on the next.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                listOf(day, formatTime(order.time), price).filter { it.isNotBlank() }.forEach { Text(it, style = MaterialTheme.typography.titleSmall) }
            }
        }
    }
}

@Composable
private fun EndingCard(
    title: Int,
    hint: Int,
    tag: String,
    icon: ImageVector,
    tint: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    /** Asked for only while this card is chosen. */
    more: (@Composable ColumnScope.() -> Unit)? = null,
) = Surface(
    shape = MaterialTheme.shapes.large,
    color = if (isSelected) WawasanTheme.colors.accentSoft else WawasanTheme.colors.surfaceElevated,
    border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
) {
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
                .heightIn(min = 72.dp)
                .padding(12.dp)
                .testTag(tag),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.surface, CircleShape), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = tint)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(title),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isSelected) WawasanTheme.colors.accentSoftContent else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    stringResource(hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isSelected) WawasanTheme.colors.accentSoftContent else WawasanTheme.colors.textMuted,
                )
            }
            if (isSelected) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
        if (isSelected && more != null) {
            // In line with the words above.
            Column(Modifier.padding(start = 68.dp, end = 12.dp), content = more)
        }
    }
}

/** Whole days from [today] to [date]; null when the order has no readable date. */
private fun daysBetween(today: String, date: String): Int? {
    val start = BookingPolicy.eventMillis(today, "00:00") ?: return null
    val end = BookingPolicy.eventMillis(date, "00:00") ?: return null
    return ((end - start) / 86_400_000L).toInt()
}

private const val MAX_AMOUNT_LENGTH = 12
