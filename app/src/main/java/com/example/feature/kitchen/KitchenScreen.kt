package com.example.feature.kitchen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.EndsRow
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.RowCardPadding
import com.example.core.designsystem.SkeletonCards
import com.example.core.designsystem.WawasanSegments
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.shareText
import com.example.core.time.formatDay
import com.example.core.time.formatTime
import com.example.core.time.rememberToday
import com.example.domain.calendar.CalendarMonth
import com.example.domain.model.KitchenDay
import com.example.domain.model.KitchenDish
import com.example.domain.model.LiveDataState
import com.example.domain.model.OrderRecord
import com.example.feature.billing.mealLabel
import com.example.feature.more.BusyButton
import com.example.feature.more.ToolMessage
import com.example.feature.more.ToolScreen
import com.example.ui.theme.FigureSize
import com.example.ui.theme.WawasanTheme
import com.example.ui.theme.figure

/** Every dish of the day added up over all orders, to cook from and to share with the kitchen. */
@Composable
fun KitchenScreen(
    ordersState: LiveDataState<List<OrderRecord>>,
    english: Boolean,
    onOpenOrder: (OrderRecord) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    today: String = rememberToday(),
) {
    val tomorrow = CalendarMonth.dayAfter(today)
    val orders = (ordersState as? LiveDataState.Ready)?.data
    // With nothing left to cook today, the list of tomorrow is the one that is needed.
    var chosen by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val isTomorrow = chosen ?: (orders != null && KitchenDay.from(orders, today).orders.isEmpty())
    val date = if (isTomorrow) tomorrow else today
    val day = remember(orders, date) { orders?.let { KitchenDay.from(it, date) } }
    val context = LocalContext.current
    val title = stringResource(R.string.kitchen_title)
    val dateText = formatDay(date, "EEEE, d MMMM", english)
    val text = day?.takeIf { it.orders.isNotEmpty() }?.let { kitchenText(it, "$title, $dateText") }

    ToolScreen(
        title = title,
        onBack = onBack,
        modifier = Modifier.testTag("kitchen"),
        subtitle = dateText,
        bottomBar = text?.let {
            { BusyButton(stringResource(R.string.kitchen_share), onClick = { context.shareText(it) }, modifier = Modifier.testTag("kitchen_share")) }
        },
    ) {
        item {
            WawasanSegments(listOf(false, true), isTomorrow, { chosen = it }, isOnCard = false) {
                stringResource(if (it) R.string.kitchen_tomorrow else R.string.admin_home_today)
            }
        }
        when {
            ordersState is LiveDataState.Loading -> item { SkeletonCards(2) }
            ordersState is LiveDataState.Error -> item { ErrorNotice(stringResource(R.string.documents_error_generic), onRetry = onRetry) }
            day == null -> Unit
            else -> {
                if (day.undecided > 0) item { ToolMessage(stringResource(R.string.kitchen_undecided, day.undecided)) }
                if (day.orders.isEmpty()) {
                    item { ToolMessage(stringResource(R.string.kitchen_empty)) }
                } else {
                    day.meals.forEach { meal ->
                        item(key = "meal_${meal.meal}") {
                            Section(mealName(meal.meal)) { meal.dishes.forEach { DishRow(it) } }
                        }
                    }
                    item(key = "orders") {
                        Section(stringResource(R.string.kitchen_orders)) {
                            day.orders.forEach { order -> OrderRow(order) { onOpenOrder(order) } }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 8.dp).semantics { heading() },
        )
        WawasanSurfaceCard(contentPadding = RowCardPadding) { content() }
    }
}

@Composable
private fun DishRow(dish: KitchenDish) {
    EndsRow(Modifier.heightIn(min = 52.dp).padding(vertical = 8.dp)) {
        Text(dish.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text((dish.pieces ?: dish.portions).toString(), style = figure(FigureSize.MEDIUM), color = MaterialTheme.colorScheme.primary)
            if (dish.pieces != null) Text("pcs", style = MaterialTheme.typography.bodySmall, color = WawasanTheme.colors.textMuted)
        }
    }
}

@Composable
private fun OrderRow(order: OrderRecord, onClick: () -> Unit) {
    EndsRow(
        Modifier.clickable(onClick = onClick).heightIn(min = 52.dp).padding(vertical = 8.dp).testTag("kitchen_order_${order.id}"),
    ) {
        Text(order.displayClientTitle, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(
            listOf(formatTime(order.time), stringResource(R.string.documents_detail_pax_format, order.quantity)).filter { it.isNotBlank() }.joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = WawasanTheme.colors.textMuted,
        )
    }
}

@Composable
private fun mealName(meal: String): String =
    if (meal.isBlank()) stringResource(R.string.kitchen_other) else stringResource(mealLabel(meal))

@Composable
private fun kitchenText(day: KitchenDay, heading: String): String {
    val parts = mutableListOf("*$heading*")
    day.meals.forEach { meal ->
        parts += "\n*${mealName(meal.meal)}*\n" + meal.dishes.joinToString("\n") { dish ->
            "${dish.name}: " + (dish.pieces?.let { "$it pcs" } ?: "${dish.portions}")
        }
    }
    val pax = day.orders.map { stringResource(R.string.documents_detail_pax_format, it.quantity) }
    parts += "\n*${stringResource(R.string.kitchen_orders)}*\n" + day.orders.mapIndexed { i, order ->
        listOf(formatTime(order.time), order.displayClientTitle, pax[i], order.notes.trim()).filter { it.isNotBlank() }.joinToString(" · ")
    }.joinToString("\n")
    if (day.undecided > 0) parts += "\n" + stringResource(R.string.kitchen_undecided, day.undecided)
    return parts.joinToString("\n")
}
