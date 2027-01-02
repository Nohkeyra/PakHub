package com.example.feature.booking

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.Restaurant
import com.example.core.designsystem.GoldPanel
import com.example.core.designsystem.HeritageInk
import com.example.core.time.formatDay
import com.example.core.time.formatTime
import com.example.domain.booking.BookingDraft
import com.example.domain.booking.BookingEventType
import com.example.domain.booking.BookingPolicy
import com.example.domain.booking.MenuDish
import com.example.domain.booking.ServingStyle
import com.example.ui.BookingUiState
import com.example.ui.theme.WawasanTheme
import com.example.ui.theme.FigureSize
import com.example.ui.theme.figure

private const val PLATES_IN_ROW = 4
private val NOTCH = 12.dp

/** The whole booking as one ticket: when, for whom and where above the cut, the food below it. */
@Composable
internal fun BookingSummary(
    draft: BookingDraft,
    english: Boolean,
    onEditStep: ((Int) -> Unit)?,
    onPreview: ((MenuDish) -> Unit)? = null,
    /** The finance office that accepted, or blank. */
    invoiceTo: String = "",
) {
    val ground = MaterialTheme.colorScheme.surface
    Column {
        Column(Modifier.clip(TicketShape(isTop = true)).background(ground)) {
            TicketHead(draft, english)
            Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 12.dp)) { Facts(draft, invoiceTo, onEditStep) }
        }
        Box(Modifier.fillMaxWidth().background(ground, TicketShape(isTop = false))) {
            Cut()
            Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 16.dp)) {
                Dishes(draft, english, onEditStep, onPreview)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TicketHead(draft: BookingDraft, english: Boolean) {
    GoldPanel(shape = RectangleShape, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Figure(
                formatDay(draft.date, "d", english),
                formatDay(draft.date, "MMMM", english) + "\n" + formatDay(draft.date, "EEEE", english),
            )
            val time = formatTime(draft.time)
            Figure(time.substringBefore(' '), time.substringAfter(' ', ""))
            Figure("${draft.quantity}", "pax")
        }
    }
}

@Composable
private fun Figure(number: String, unit: String) = Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
) {
    Text(number, style = figure(FigureSize.LARGE), color = HeritageInk)
    Text(unit, style = MaterialTheme.typography.labelMedium, color = HeritageInk)
}

@Composable
private fun Facts(draft: BookingDraft, invoiceTo: String, onEditStep: ((Int) -> Unit)?) {
    val isOffice = draft.eventType == BookingEventType.OFFICE
    val meals = draft.meals.map { meal ->
        val label = stringResource(meal.labelRes())
        if (draft.usesPaxByMeal) "$label (${draft.paxFor(meal)} pax)" else label
    }.joinToString(", ")
    Fact(
        icon = Icons.Outlined.Groups,
        title = stringResource(if (isOffice) R.string.booking_event_office else R.string.booking_event_private),
        details = listOf(
            meals,
            stringResource(if (draft.servingStyle == ServingStyle.BUFFET) R.string.booking_style_buffet else R.string.booking_style_box),
        ),
        editLabel = stringResource(R.string.booking_summary_event),
        onEdit = onEditStep?.let { { it(BookingUiState.FIRST_STEP) } },
    )
    val isDelivery = draft.isDelivery
    val way = stringResource(if (isDelivery) R.string.booking_delivery else R.string.booking_pickup)
    val toDetails = onEditStep?.let { { it(BookingUiState.DETAILS_STEP) } }
    Fact(
        icon = if (isDelivery) Icons.Outlined.Place else Icons.Outlined.Storefront,
        title = if (isDelivery) draft.location.ifBlank { way } else way,
        details = if (isDelivery) {
            listOf(draft.locationDetails, way.takeIf { draft.location.isNotBlank() }.orEmpty())
        } else {
            listOf(Restaurant.ADDRESS)
        },
        editLabel = way,
        onEdit = toDetails,
    )
    val company = if (isOffice) draft.company else ""
    Fact(
        icon = if (isOffice) Icons.Outlined.Apartment else Icons.Outlined.Person,
        title = company.ifBlank { draft.name },
        details = listOf(
            if (isOffice) draft.department else "",
            listOf(draft.name.takeIf { company.isNotBlank() }.orEmpty(), draft.phone).filter { it.isNotBlank() }.joinToString(" · "),
            draft.email,
            if (invoiceTo.isNotBlank()) stringResource(R.string.booking_summary_invoice_to, invoiceTo) else "",
            if (isOffice) draft.billingAddress else "",
        ),
        editLabel = stringResource(R.string.booking_contact_section),
        onEdit = toDetails,
    )
    if (draft.notes.isNotBlank()) {
        Fact(
            icon = Icons.AutoMirrored.Outlined.Notes,
            title = stringResource(R.string.booking_notes),
            details = listOf(draft.notes),
            editLabel = stringResource(R.string.booking_notes),
            onEdit = toDetails,
        )
    }
}

@Composable
private fun Fact(icon: ImageVector, title: String, details: List<String>, editLabel: String, onEdit: (() -> Unit)?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Icon(icon, contentDescription = null, tint = WawasanTheme.colors.textMuted, modifier = Modifier.size(24.dp))
        Column(modifier = Modifier.weight(1f).padding(vertical = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            details.filter { it.isNotBlank() }.forEach {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = WawasanTheme.colors.textMuted)
            }
        }
        if (onEdit != null) EditButton(editLabel, onEdit)
    }
}

@Composable
private fun EditButton(what: String, onEdit: () -> Unit) = IconButton(onClick = onEdit) {
    Icon(
        Icons.Outlined.Edit,
        contentDescription = "${stringResource(R.string.booking_edit)}: $what",
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
    )
}

@Composable
private fun Dishes(draft: BookingDraft, english: Boolean, onEditStep: ((Int) -> Unit)?, onPreview: ((MenuDish) -> Unit)?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (draft.dishes.isEmpty()) {
                stringResource(R.string.booking_summary_menu)
            } else {
                pluralStringResource(R.plurals.booking_dishes, draft.dishes.size, draft.dishes.size)
            },
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).heightIn(min = 28.dp),
        )
        if (onEditStep != null) EditButton(stringResource(R.string.booking_summary_menu)) { onEditStep(BookingUiState.MENU_STEP) }
    }
    val groups = draft.dishes.groupBy { it.category }
    Column(Modifier.padding(end = 12.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        groups.forEach { (category, dishes) ->
            if (groups.size > 1) {
                Text(categoryLabel(category), style = MaterialTheme.typography.titleSmall, color = WawasanTheme.colors.textMuted)
            }
            dishes.chunked(PLATES_IN_ROW).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { dish ->
                        val press = if (onPreview == null) Modifier else {
                            Modifier.clip(MaterialTheme.shapes.extraSmall)
                                .clickable(onClickLabel = stringResource(R.string.order_preview)) { onPreview(dish) }
                                .testTag("preview_${dish.id}")
                                .padding(bottom = 4.dp)
                        }
                        Column(Modifier.weight(1f).then(press), horizontalAlignment = Alignment.CenterHorizontally) {
                            DishPicture(dish.image, dish.category, Modifier.fillMaxWidth().height(56.dp), shadow = 0.3f)
                            Text(
                                dish.name(english),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                            dish.pcsPerPax?.let { pcs ->
                                Text(
                                    "${stringResource(R.string.booking_pcs, pcs)} ${stringResource(R.string.booking_per_pax)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WawasanTheme.colors.textMuted,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                    repeat(PLATES_IN_ROW - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
        val custom = draft.customMenu.takeUnless(BookingPolicy::isEmptyMenuTitle).orEmpty()
        if (draft.dishes.isEmpty() && custom.isBlank()) {
            Text(
                BookingPolicy.emptyMenuTitle(draft.servingStyle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (custom.isNotBlank()) {
            Column {
                Text(stringResource(R.string.booking_menu_custom), style = MaterialTheme.typography.titleSmall, color = WawasanTheme.colors.textMuted)
                Text(custom, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

/** The dotted line where the ticket would be torn. */
@Composable
private fun Cut() {
    val color = WawasanTheme.colors.border
    Canvas(Modifier.fillMaxWidth().height(1.dp).padding(horizontal = NOTCH + 8.dp)) {
        drawLine(
            color,
            Offset(0f, 0f),
            Offset(size.width, 0f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(1f, 7.dp.toPx())),
        )
    }
}

/** One half of a ticket: round corners outside, half a notch on each side of the cut. */
private class TicketShape(private val isTop: Boolean) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        val round = CornerRadius(24.dp.toPx())
        val cut = NOTCH.toPx()
        val y = if (isTop) size.height else 0f
        val card = Path().apply {
            addRoundRect(
                if (isTop) {
                    RoundRect(Rect(Offset.Zero, size), topLeft = round, topRight = round)
                } else {
                    RoundRect(Rect(Offset.Zero, size), bottomLeft = round, bottomRight = round)
                },
            )
        }
        val notches = Path().apply {
            addOval(Rect(Offset(0f, y), cut))
            addOval(Rect(Offset(size.width, y), cut))
        }
        Outline.Generic(Path.combine(PathOperation.Difference, card, notches))
    }
}
