package com.example.feature.billing

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.ConfirmDialog
import com.example.core.designsystem.EndsRow
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.GoldPanel
import com.example.core.designsystem.HeritageInk
import com.example.core.designsystem.RollingText
import com.example.core.designsystem.WawasanField
import com.example.core.designsystem.WawasanSegments
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.failureText
import com.example.core.designsystem.flushStart
import com.example.core.designsystem.gleam
import com.example.core.designsystem.isEnglish
import com.example.core.time.SHORT_DAY
import com.example.core.time.formatDay
import com.example.domain.billing.FinanceEmail
import com.example.domain.billing.OrderPricing
import com.example.domain.billing.OrderQuote
import com.example.domain.billing.PriceHint
import com.example.domain.billing.PriceHints
import com.example.domain.billing.formatCents
import com.example.domain.booking.MenuDish
import com.example.domain.model.OrderRecord
import com.example.feature.more.BusyButton
import com.example.feature.more.ToolMessage
import com.example.feature.more.ToolScreen
import com.example.ui.PricingUiState
import com.example.ui.theme.FigureSize
import com.example.ui.theme.WawasanTheme
import com.example.ui.theme.figure

/** [seenTotal] is the order's total when the screen opened, 0 when it had no price yet. */
data class PricingInput(val quote: OrderQuote, val consolidated: Boolean, val rememberForClient: Boolean, val seenTotal: Double)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PricingScreen(
    order: OrderRecord,
    state: PricingUiState,
    onSubmit: (PricingInput) -> Unit,
    onBack: () -> Unit,
    /** All orders and the menu, to suggest a price from. */
    orders: List<OrderRecord> = emptyList(),
    menu: List<MenuDish> = emptyList(),
) {
    val english = isEnglish()
    val meals = OrderPricing.mealsOf(order)
    var prices by rememberSaveable(order.id) {
        mutableStateOf(meals.associateWith { meal -> order.prices[meal]?.let(::amountText).orEmpty() })
    }
    // Kept from when the boxes were filled: [order] itself follows the server while the screen is open.
    val seenTotal = rememberSaveable(order.id) { order.totalAmount ?: 0.0 }
    var delivery by rememberSaveable(order.id) { mutableStateOf(order.deliveryCharge?.let(::amountText) ?: "0") }
    // The server gives a new buffet order its rate. An older one without a rate was made before the service charge, as in Pu.
    var rate by rememberSaveable(order.id) { mutableStateOf(order.serviceChargeRate?.let(::amountText) ?: "0") }
    // Null until the admin chooses: the client's usual mode applies, also when it loads late.
    var chosenMode by rememberSaveable(order.id) { mutableStateOf<Boolean?>(null) }
    var rememberClient by rememberSaveable(order.id) { mutableStateOf(false) }
    var confirming by rememberSaveable { mutableStateOf(false) }

    val hints = remember(order, orders, menu) { meals.associateWith { PriceHints.of(order, it, orders, menu) } }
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
        title = stringResource(R.string.pricing_page_title),
        subtitle = "${formatDay(order.eventDateKey, SHORT_DAY, english)} · ${order.displayClientTitle}",
        onBack = onBack,
        bottomBar = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.error?.let { ErrorNotice(failureText(it)) }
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
        // An invoice number has just come back from the server.
        item { TotalPanel(quote, Modifier.gleam(isPlaying = !state.savedInvoiceNo.isNullOrBlank())) }
        item {
            AmountCard(stringResource(R.string.pricing_each)) {
                meals.forEach { meal ->
                    Column {
                        AmountRow(
                            label = stringResource(mealLabel(meal)),
                            hint = stringResource(R.string.pricing_per_pax, OrderPricing.paxOf(order, meal)),
                            value = prices[meal].orEmpty(),
                            onChange = { text -> prices = prices + (meal to text) },
                            tag = "price_$meal",
                        )
                        PriceHelp(
                            hint = hints[meal]?.takeIf { it.cents != OrderPricing.parseHundredths(prices[meal].orEmpty()) },
                            market = PriceHints.market(order, meal),
                            onTake = { cents -> prices = prices + (meal to amountText(cents / 100.0)) },
                            tag = "price_hint_$meal",
                        )
                    }
                }
            }
        }
        val hasService = order.preparationType == "buffet"
        if (!order.isPickup || hasService) {
            item {
                AmountCard(stringResource(R.string.pricing_extra)) {
                    if (!order.isPickup) {
                        AmountRow(stringResource(R.string.pricing_delivery), "RM", delivery, { delivery = it }, "price_delivery")
                    }
                    if (hasService) AmountRow(stringResource(R.string.pricing_service), "%", rate, { rate = it }, "price_service")
                }
            }
        }
        if (!order.hasOwnInvoice) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    WawasanSegments(listOf(false, true), consolidated, { chosenMode = it }, isOnCard = false) {
                        stringResource(if (it) R.string.pricing_mode_consolidated else R.string.pricing_mode_single)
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
        val recipients = FinanceEmail.recipientsOf(order)
        ConfirmDialog(
            title = formatCents(quote.totalCents),
            body = when {
                consolidated -> stringResource(R.string.pricing_confirm_consolidated)
                order.hasOwnInvoice -> stringResource(R.string.pricing_confirm_reprice, order.storedInvoiceNumber)
                recipients.to.isBlank() -> stringResource(R.string.pricing_confirm_no_email)
                recipients.cc.isNotBlank() -> stringResource(R.string.pricing_confirm_bill_copy, recipients.to, recipients.cc)
                else -> stringResource(R.string.pricing_confirm_bill, recipients.to)
            },
            confirm = stringResource(R.string.pricing_confirm),
            onConfirm = {
                onSubmit(PricingInput(quote, consolidated, rememberClient && consolidated != usualMode, seenTotal))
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
    EndsRow {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = WawasanTheme.colors.textMuted)
        }
        WawasanField(
            value = value,
            onValueChange = { onChange(it.replace(',', '.').take(10)) },
            isError = value.isNotEmpty() && OrderPricing.parseHundredths(value) == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            textStyle = figure(FigureSize.MEDIUM).copy(textAlign = TextAlign.End),
            modifier = Modifier.width(144.dp).testTag(tag).semantics { contentDescription = "$label, $hint" },
        )
    }
}

/** One press fills the price in. What others ask stands beside it only to compare, in small letters. */
@Composable
private fun PriceHelp(hint: PriceHint?, market: LongRange?, onTake: (Long) -> Unit, tag: String) {
    if (hint != null) {
        val price = formatCents(hint.cents)
        TextButton(onClick = { onTake(hint.cents) }, modifier = Modifier.flushStart().testTag(tag)) {
            Text(
                when (hint) {
                    is PriceHint.Last -> stringResource(R.string.pricing_hint_last, price, formatDay(hint.date, SHORT_DAY, isEnglish()))
                    is PriceHint.RiceSet -> stringResource(R.string.pricing_hint_set, price)
                    is PriceHint.Menu -> stringResource(R.string.pricing_hint_menu, price)
                },
            )
        }
    }
    if (market != null) {
        Text(
            stringResource(
                R.string.pricing_market, PriceHints.MARKET_YEAR, formatCents(market.first), formatCents(market.last).removePrefix("RM "),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = WawasanTheme.colors.textMuted,
            modifier = Modifier.padding(top = if (hint == null) 4.dp else 0.dp),
        )
    }
}

@Composable
private fun AmountCard(title: String, rows: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 8.dp).semantics { heading() },
        )
        WawasanSurfaceCard { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { rows() } }
    }
}

/** What the client will pay, and the parts it is made of. It follows every key that is pressed. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TotalPanel(quote: OrderQuote?, modifier: Modifier) {
    GoldPanel(modifier = modifier, contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp)) {
        Text(stringResource(R.string.pricing_total), style = MaterialTheme.typography.titleSmall, color = HeritageInk)
        val total = quote?.totalCents?.let(::formatCents)
        val amount = total?.removePrefix("RM")?.trim()
        Row(
            Modifier.clearAndSetSemantics {
                this.testTag = "pricing_total"
                contentDescription = total ?: "—"
            },
        ) {
            if (amount == null) {
                Text("—", style = figure(FigureSize.HERO), color = HeritageInk)
            } else {
                Text("RM", style = figure(FigureSize.MEDIUM), color = HeritageInk, modifier = Modifier.alignByBaseline().padding(end = 8.dp))
                RollingText(amount.substringBefore('.'), figure(FigureSize.HERO), HeritageInk, Modifier.alignByBaseline())
                Text("." + amount.substringAfter('.'), style = figure(FigureSize.MEDIUM), color = HeritageInk, modifier = Modifier.alignByBaseline())
            }
        }
        FlowRow(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            Part(R.string.pricing_food, quote?.foodCents)
            if (quote != null && quote.serviceCents > 0) Part(R.string.pricing_service_short, quote.serviceCents)
            if (quote != null && quote.deliveryCents > 0) Part(R.string.pricing_delivery_short, quote.deliveryCents)
        }
    }
}

@Composable
private fun Part(@StringRes label: Int, cents: Long?) = Column {
    Text(stringResource(label), style = MaterialTheme.typography.labelMedium, color = HeritageInk)
    RollingText(cents?.let(::formatCents)?.removePrefix("RM")?.trim() ?: "—", figure(FigureSize.SMALL), HeritageInk)
}
