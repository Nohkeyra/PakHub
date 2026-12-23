package com.example.feature.billing

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.failureText
import com.example.core.designsystem.RollingText
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.gleam
import com.example.domain.billing.OrderPricing
import com.example.domain.billing.OrderQuote
import com.example.domain.billing.formatCents
import com.example.domain.model.OrderRecord
import com.example.feature.more.BusyButton
import com.example.feature.more.ConfirmDialog
import com.example.feature.more.ToolMessage
import com.example.feature.more.ToolScreen
import com.example.ui.PricingUiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.WawasanTheme

data class PricingInput(val quote: OrderQuote, val consolidated: Boolean, val rememberForClient: Boolean)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PricingScreen(
    order: OrderRecord,
    state: PricingUiState,
    onSubmit: (PricingInput) -> Unit,
    onBack: () -> Unit,
) {
    val meals = OrderPricing.mealsOf(order)
    var prices by rememberSaveable(order.id) {
        mutableStateOf(meals.associateWith { meal -> order.prices[meal]?.let(::amountText).orEmpty() })
    }
    var delivery by rememberSaveable(order.id) { mutableStateOf(order.deliveryCharge?.let(::amountText) ?: "0") }
    var rate by rememberSaveable(order.id) {
        mutableStateOf(order.serviceChargeRate?.let(::amountText) ?: OrderPricing.DEFAULT_BUFFET_RATE)
    }
    // Null until the admin chooses: the client's usual mode applies, also when it loads late.
    var chosenMode by rememberSaveable(order.id) { mutableStateOf<Boolean?>(null) }
    var rememberClient by rememberSaveable(order.id) { mutableStateOf(false) }
    var confirming by rememberSaveable { mutableStateOf(false) }

    val usualMode = OrderPricing.matchText(order.to) in state.consolidatedClients
    val consolidated = !order.hasOwnInvoice &&
        (chosenMode ?: if (order.billingMode.isNotBlank()) order.billingMode == "consolidated" else usualMode)
    val quote = OrderPricing.quote(
        order = order,
        pricesCents = prices.mapValues { OrderPricing.parseHundredths(it.value) },
        deliveryCents = OrderPricing.parseHundredths(delivery),
        serviceRateHundredths = OrderPricing.parseHundredths(rate),
    )

    ToolScreen(
        title = stringResource(R.string.pricing_title),
        subtitle = "${order.displayClientTitle} · ${order.displayEventDate}",
        onBack = onBack,
        bottomBar = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.error?.let { ToolMessage(failureText(it), isError = true) }
                BusyButton(
                    text = stringResource(if (consolidated) R.string.pricing_save_prices else R.string.pricing_bill),
                    enabled = quote != null,
                    isBusy = state.isBusy,
                    doneText = state.savedInvoiceNo?.let { number ->
                        if (number.isBlank()) stringResource(R.string.pricing_saved) else stringResource(R.string.pricing_saved_invoice, number)
                    },
                    onClick = { confirming = true },
                    modifier = Modifier.testTag("pricing_submit"),
                )
            }
        },
    ) {
        item {
            WawasanSurfaceCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    meals.forEach { meal ->
                        val pax = OrderPricing.paxOf(order, meal)
                        AmountRow(
                            label = stringResource(mealLabel(meal)),
                            hint = stringResource(R.string.pricing_per_pax, pax),
                            value = prices[meal].orEmpty(),
                            onChange = { text -> prices = prices + (meal to text) },
                            tag = "price_$meal",
                        )
                    }
                    if (!order.isPickup) {
                        AmountRow(stringResource(R.string.pricing_delivery), "RM", delivery, { delivery = it }, "price_delivery")
                    }
                    if (order.preparationType == "buffet") {
                        AmountRow(stringResource(R.string.pricing_service), "%", rate, { rate = it }, "price_service")
                    }
                }
            }
        }
        item {
            // An invoice number has just come back from the server.
            WawasanSurfaceCard(modifier = Modifier.gleam(isPlaying = !state.savedInvoiceNo.isNullOrBlank())) {
                TotalRow(stringResource(R.string.pricing_food), quote?.foodCents)
                if (quote != null && quote.serviceCents > 0) {
                    TotalRow(stringResource(R.string.pricing_service), quote.serviceCents)
                }
                if (quote != null && quote.deliveryCents > 0) {
                    TotalRow(stringResource(R.string.pricing_delivery), quote.deliveryCents)
                }
                HorizontalDivider(color = WawasanTheme.colors.border)
                TotalRow(stringResource(R.string.pricing_total), quote?.totalCents, isTotal = true)
            }
        }
        if (!order.hasOwnInvoice) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        listOf(false to R.string.pricing_mode_single, true to R.string.pricing_mode_consolidated)
                            .forEachIndexed { index, (mode, label) ->
                                SegmentedButton(
                                    selected = consolidated == mode,
                                    onClick = { chosenMode = mode },
                                    shape = SegmentedButtonDefaults.itemShape(index, 2),
                                ) { Text(stringResource(label)) }
                            }
                    }
                    ToolMessage(
                        stringResource(
                            if (consolidated) R.string.pricing_mode_consolidated_hint else R.string.pricing_mode_single_hint,
                        ),
                    )
                    if (order.to.isNotBlank() && consolidated != usualMode) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .toggleable(rememberClient, role = Role.Checkbox) { rememberClient = it },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Checkbox(checked = rememberClient, onCheckedChange = null)
                            Text(
                                stringResource(R.string.pricing_remember_client),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirming && quote != null) {
        ConfirmDialog(
            title = formatCents(quote.totalCents),
            body = when {
                consolidated -> stringResource(R.string.pricing_confirm_consolidated)
                order.hasOwnInvoice -> stringResource(R.string.pricing_confirm_reprice, order.storedInvoiceNumber)
                order.email.isBlank() -> stringResource(R.string.pricing_confirm_no_email)
                else -> stringResource(R.string.pricing_confirm_bill, order.email)
            },
            confirm = stringResource(R.string.pricing_confirm),
            onConfirm = {
                onSubmit(PricingInput(quote, consolidated, rememberClient && consolidated != usualMode))
            },
            onDismiss = { confirming = false },
        )
    }
}

@StringRes
fun mealLabel(meal: String): Int = when (meal) {
    "breakfast" -> R.string.booking_meal_breakfast
    "lunch" -> R.string.booking_meal_lunch
    "hi_tea", "tea_break", "hi_tea_break" -> R.string.booking_meal_hi_tea
    "dinner" -> R.string.meal_dinner
    else -> R.string.meal_other
}

private fun amountText(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else String.format(java.util.Locale.ROOT, "%.2f", value)

@Composable
private fun AmountRow(label: String, hint: String, value: String, onChange: (String) -> Unit, tag: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = WawasanTheme.colors.textMuted)
        }
        OutlinedTextField(
            value = value,
            onValueChange = { onChange(it.replace(',', '.').take(10)) },
            isError = value.isNotEmpty() && OrderPricing.parseHundredths(value) == null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.width(120.dp).testTag(tag),
        )
    }
}

@Composable
private fun TotalRow(label: String, cents: Long?, isTotal: Boolean = false) {
    val style = if (isTotal) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyMedium
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = style, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        RollingText(
            text = cents?.let(::formatCents) ?: "—",
            style = style.copy(fontFamily = JetBrainsMonoFontFamily),
            color = if (isTotal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}
