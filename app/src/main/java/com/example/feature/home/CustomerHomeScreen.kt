package com.example.feature.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.chatWithRestaurant
import com.example.core.designsystem.BrandHeader
import com.example.core.designsystem.Button
import com.example.core.designsystem.DateBlock
import com.example.core.designsystem.EndsRow
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.GoldPanel
import com.example.core.designsystem.HeritageCream
import com.example.core.designsystem.HeritageInk
import com.example.core.designsystem.LastAtFoot
import com.example.core.designsystem.RowCardPadding
import com.example.core.designsystem.SkeletonCards
import com.example.core.designsystem.WawasanMotion
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.flushStart
import com.example.core.designsystem.isEnglish
import com.example.core.designsystem.plateShadow
import com.example.core.designsystem.storyFoot
import com.example.core.time.formatDay
import com.example.core.time.formatTime
import com.example.core.time.rememberToday
import com.example.domain.billing.formatCents
import com.example.domain.booking.MenuDish
import com.example.domain.model.LiveDataState
import com.example.domain.model.OrderRecord
import com.example.domain.model.UnpaidInvoice
import com.example.domain.model.ordersToRepeat
import com.example.feature.booking.dishImageModel
import com.example.feature.more.BusyButton
import com.example.ui.theme.FigureSize
import com.example.ui.theme.WawasanTheme
import com.example.ui.theme.figure
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone

@Composable
fun CustomerHomeScreen(
    name: String,
    ordersState: LiveDataState<List<OrderRecord>>,
    onBook: () -> Unit,
    onOpenOrder: (OrderRecord) -> Unit,
    onTrack: (OrderRecord) -> Unit,
    onViewOrders: () -> Unit,
    onRetry: () -> Unit,
    menu: List<MenuDish> = emptyList(),
    english: Boolean = false,
    onPickDish: (MenuDish) -> Unit = {},
    onReorder: (OrderRecord) -> Unit = {},
    /** The bell with the news about the orders. */
    inboxBell: @Composable () -> Unit = {},
    today: String = rememberToday(),
    hour: Int = remember { hourInMalaysia() },
) {
    val orders = (ordersState as? LiveDataState.Ready)?.data.orEmpty()
    val upcoming = remember(orders, today) {
        orders.filter { it.eventDateKey >= today && orderProgress(it).let { step -> step != null && step < 5 } }
            .sortedBy { it.eventDateKey }
    }
    val unpaid = remember(orders) { UnpaidInvoice.listOf(orders) }
    val repeat = remember(orders, today) { ordersToRepeat(orders, today) }
    val list = rememberLazyListState()
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize().widthIn(max = 760.dp).testTag("customer_home"),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = LastAtFoot(16.dp),
        ) {
            item { BrandHeader(greeting(name, hour), action = inboxBell) }
            item {
                BookingHero(onBook) { if (list.firstVisibleItemIndex == 0) list.firstVisibleItemScrollOffset.toFloat() else 0f }
            }
            if (upcoming.isNotEmpty() || ordersState !is LiveDataState.Ready) {
                item {
                    Text(
                        stringResource(R.string.home_upcoming),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 12.dp).semantics { heading() },
                    )
                }
            }
            when {
                ordersState is LiveDataState.Loading -> item { SkeletonCards(2) }
                ordersState is LiveDataState.Error -> item { ErrorNotice(stringResource(R.string.home_orders_failed), onRetry = onRetry) }
            }
            items(upcoming, key = { it.id }) { order ->
                UpcomingCard(order, english, onOpen = { onOpenOrder(order) }, onTrack = { onTrack(order) }, Modifier.animateItem())
            }
            if (unpaid.isNotEmpty()) item(key = "unpaid") { UnpaidCard(unpaid, onOpenOrder) }
            if (repeat.isNotEmpty()) item(key = "repeat") { RepeatOrders(repeat, onReorder) }
            if (menu.isNotEmpty()) item(key = "dishes") { TemptingDishes(menu, english, onPickDish) }
            if (orders.size > upcoming.size) {
                item { TextButton(modifier = Modifier.flushStart(), onClick = onViewOrders) { Text(stringResource(R.string.home_all_orders)) } }
            }
            storyFoot(20.dp)
        }
    }
}

/** The offer of the restaurant. The dish is larger than its panel, so it stands out of it. */
@Composable
private fun BookingHero(onBook: () -> Unit, scrolled: () -> Float) {
    val turn = remember { Animatable(-28f) }
    LaunchedEffect(Unit) { turn.animateTo(0f, tween(WawasanMotion.GRAND, easing = WawasanMotion.Emphasized)) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // The words come first: with large text or on a narrow phone the dish gives way.
        val words = with(LocalDensity.current) { MaterialTheme.typography.headlineMedium.fontSize.toDp() } * 5.7f
        val plate = (maxWidth - words - 8.dp).coerceIn(112.dp, maxOf(112.dp, minOf(maxWidth * 0.6f, 260.dp)))
        val textWidth = maxWidth - plate - 8.dp
        GoldPanel(modifier = Modifier.padding(top = 24.dp), scrolled = scrolled) {
            Text(
                stringResource(R.string.home_book_title),
                style = MaterialTheme.typography.headlineMedium,
                color = HeritageInk,
                modifier = Modifier.widthIn(max = textWidth),
            )
            Button(
                onClick = onBook,
                colors = ButtonDefaults.buttonColors(containerColor = HeritageInk, contentColor = HeritageCream),
                contentPadding = PaddingValues(horizontal = 24.dp),
                modifier = Modifier.padding(top = 16.dp).heightIn(min = 56.dp).testTag("home_book"),
            ) { Text(stringResource(R.string.home_book)) }
        }
        AsyncImage(
            model = dishImageModel(HERO_DISH),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 24.dp, y = (-26).dp)
                .size(plate)
                .graphicsLayer { translationY = scrolled() * 0.12f }
                .plateShadow()
                .graphicsLayer { rotationZ = turn.value },
        )
    }
}

private const val HERO_DISH = "/assets/dishes/cutouts/nasi_briyani.webp"

@Composable
private fun UpcomingCard(order: OrderRecord, english: Boolean, onOpen: () -> Unit, onTrack: () -> Unit, modifier: Modifier) {
    val reached = orderProgress(order) ?: return
    WawasanSurfaceCard(modifier = modifier.testTag("order_card_${order.id}"), onClick = onOpen, isLive = order.isOnTheWay) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                DateBlock(order.eventDateKey)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(progressText(reached), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                    val time = listOf(formatDay(order.eventDateKey, "EEEE", english), formatTime(order.time))
                        .filter { it.isNotBlank() }.joinToString(", ")
                    Text(
                        time + " · " + stringResource(R.string.documents_detail_pax_format, order.quantity),
                        style = MaterialTheme.typography.bodyMedium,
                        color = WawasanTheme.colors.textMuted,
                    )
                }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = WawasanTheme.colors.textMuted)
            }
            OrderTracker(reached)
            if (order.effectiveDeliveryStage == "on_the_way") BusyButton(stringResource(R.string.tracking_open), onClick = onTrack)
        }
    }
}

/** What is still to be paid, also after the event. The bank account stands on the invoice. */
@Composable
private fun UnpaidCard(invoices: List<UnpaidInvoice>, onOpenOrder: (OrderRecord) -> Unit) {
    val context = LocalContext.current
    var isAll by rememberSaveable { mutableStateOf(false) }
    var hasNoApp by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.testTag("home_unpaid"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        EndsRow(Modifier.padding(top = 12.dp)) {
            Text(
                stringResource(R.string.documents_badge_unpaid),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            Text(formatCents(invoices.sumOf { it.cents }), style = figure(FigureSize.MEDIUM), color = MaterialTheme.colorScheme.onBackground)
        }
        WawasanSurfaceCard(contentPadding = RowCardPadding) {
            (if (isAll) invoices else invoices.take(SHOWN_INVOICES)).forEach { invoice ->
                EndsRow(
                    Modifier
                        .clickable { onOpenOrder(invoice.first) }
                        .heightIn(min = 60.dp)
                        .padding(vertical = 8.dp)
                        .testTag("home_unpaid_${invoice.number}"),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(invoice.number, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            invoice.first.displayEventDate(isEnglish()),
                            style = MaterialTheme.typography.bodySmall,
                            color = WawasanTheme.colors.textMuted,
                        )
                    }
                    // One invoice is the total above it already.
                    if (invoices.size > 1) {
                        Text(formatCents(invoice.cents), style = figure(FigureSize.SMALL), color = MaterialTheme.colorScheme.onSurface)
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = WawasanTheme.colors.textMuted)
                }
            }
            val text = stringResource(R.string.home_receipt_text, invoices.joinToString(", ") { it.number })
            Row {
                TextButton(
                    onClick = { hasNoApp = !context.chatWithRestaurant(text) },
                    modifier = Modifier.flushStart().testTag("home_receipt"),
                ) { Text(stringResource(R.string.home_receipt)) }
                if (!isAll && invoices.size > SHOWN_INVOICES) {
                    TextButton(onClick = { isAll = true }) { Text(stringResource(R.string.home_unpaid_all, invoices.size)) }
                }
            }
        }
        if (hasNoApp) ErrorNotice(stringResource(R.string.rider_no_app))
    }
}

private const val SHOWN_INVOICES = 3

/** One press fills a new booking with an old order; only the date is left to choose. */
@Composable
private fun RepeatOrders(orders: List<OrderRecord>, onReorder: (OrderRecord) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.order_reorder),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 12.dp).semantics { heading() },
        )
        WawasanSurfaceCard(contentPadding = RowCardPadding) {
            orders.forEach { order ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClickLabel = stringResource(R.string.order_reorder)) { onReorder(order) }
                        .heightIn(min = 64.dp)
                        .padding(vertical = 8.dp)
                        .testTag("home_repeat_${order.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            order.dishNames.ifBlank { order.displayClientTitle },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            order.displayEventDate(isEnglish()) + " · " + stringResource(R.string.documents_detail_pax_format, order.quantity),
                            style = MaterialTheme.typography.bodySmall,
                            color = WawasanTheme.colors.textMuted,
                        )
                    }
                    Icon(Icons.Outlined.Replay, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

private fun hourInMalaysia() = GregorianCalendar(TimeZone.getTimeZone("Asia/Kuala_Lumpur")).get(Calendar.HOUR_OF_DAY)

/** "Good morning, Noh" by the clock in Malaysia, with the first name only. */
@Composable
private fun greeting(name: String, hour: Int): String {
    val text = stringResource(
        when (hour) {
            in 0..11 -> R.string.greeting_morning
            in 12..13 -> R.string.greeting_noon
            in 14..18 -> R.string.greeting_afternoon
            else -> R.string.greeting_evening
        },
    )
    val first = name.trim().substringBefore(' ')
    return if (first.isBlank()) text else "$text, $first"
}
