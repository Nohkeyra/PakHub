package com.example.feature.booking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BreakfastDining
import androidx.compose.material.icons.outlined.BusinessCenter
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.EmojiFoodBeverage
import androidx.compose.material.icons.outlined.LunchDining
import androidx.compose.material.icons.outlined.RoomService
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.TakeoutDining
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.booking.BookingDraft
import com.example.domain.booking.BookingEventType
import com.example.domain.booking.BookingField
import com.example.domain.booking.BookingIssue
import com.example.domain.booking.BookingMeal
import com.example.domain.booking.BookingPolicy
import com.example.domain.booking.ServingStyle
import com.example.ui.theme.WawasanTheme

@Composable
fun BookingEventStep(
    draft: BookingDraft,
    issues: Map<BookingField, BookingIssue>,
    onEdit: ((BookingDraft) -> BookingDraft) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(24.dp)) {
        FormSection(stringResource(R.string.booking_event_type), issue = issues[BookingField.EVENT_TYPE]) {
            TileRow(Modifier.selectableGroup()) {
                ChoiceTile(
                    title = stringResource(R.string.booking_event_office),
                    description = stringResource(R.string.booking_event_office_hint),
                    icon = Icons.Outlined.BusinessCenter,
                    selected = draft.eventType == BookingEventType.OFFICE,
                    onClick = { onEdit { it.copy(eventType = BookingEventType.OFFICE) } },
                    modifier = Modifier.weight(1f).fillMaxHeight().testTag("booking_event_office"),
                )
                ChoiceTile(
                    title = stringResource(R.string.booking_event_private),
                    description = stringResource(R.string.booking_event_private_hint),
                    icon = Icons.Outlined.Celebration,
                    selected = draft.eventType == BookingEventType.PRIVATE,
                    onClick = { onEdit { it.copy(eventType = BookingEventType.PRIVATE) } },
                    modifier = Modifier.weight(1f).fillMaxHeight().testTag("booking_event_private"),
                )
            }
        }

        FormSection(
            title = stringResource(R.string.booking_meals),
            hint = stringResource(R.string.booking_meals_hint),
            issue = issues[BookingField.MEALS],
        ) {
            TileRow {
                BookingMeal.entries.forEach { meal ->
                    val (icon, hours) = when (meal) {
                        BookingMeal.BREAKFAST -> Icons.Outlined.BreakfastDining to "7 – 10 AM"
                        BookingMeal.LUNCH -> Icons.Outlined.LunchDining to "12 – 3 PM"
                        BookingMeal.HI_TEA -> Icons.Outlined.EmojiFoodBeverage to "3 – 6 PM"
                    }
                    ChoiceTile(
                        title = stringResource(meal.labelRes()),
                        description = hours,
                        icon = icon,
                        selected = meal in draft.meals,
                        multiple = true,
                        onClick = {
                            onEdit { it.copy(meals = if (meal in it.meals) it.meals - meal else it.meals + meal) }
                        },
                        modifier = Modifier.weight(1f).fillMaxHeight().testTag("booking_meal_${meal.apiKey}"),
                    )
                }
            }
        }

        FormSection(stringResource(R.string.booking_serving_style)) {
            TileRow(Modifier.selectableGroup()) {
                ChoiceTile(
                    title = stringResource(R.string.booking_style_box),
                    description = stringResource(R.string.booking_style_box_hint),
                    icon = Icons.Outlined.TakeoutDining,
                    selected = draft.servingStyle == ServingStyle.MEAL_BOX,
                    onClick = { onEdit { it.copy(servingStyle = ServingStyle.MEAL_BOX) } },
                    modifier = Modifier.weight(1f).fillMaxHeight().testTag("booking_style_box"),
                )
                ChoiceTile(
                    title = stringResource(R.string.booking_style_buffet),
                    description = stringResource(R.string.booking_style_buffet_hint),
                    icon = Icons.Outlined.RoomService,
                    selected = draft.servingStyle == ServingStyle.BUFFET,
                    onClick = { onEdit { it.copy(servingStyle = ServingStyle.BUFFET) } },
                    modifier = Modifier.weight(1f).fillMaxHeight().testTag("booking_style_buffet"),
                )
            }
        }

        FormSection(
            title = stringResource(R.string.booking_pax),
            hint = if (draft.servingStyle == ServingStyle.BUFFET) {
                stringResource(
                    R.string.booking_pax_hint_buffet,
                    BookingPolicy.MIN_BUFFET_PAX,
                    BookingPolicy.MIN_RESTRICTED_DAY_PAX,
                )
            } else {
                stringResource(R.string.booking_pax_hint_box, BookingPolicy.MIN_RESTRICTED_DAY_PAX)
            },
            issue = issues[BookingField.PAX],
        ) {
            if (draft.usesPaxByMeal) {
                draft.meals.forEach { meal ->
                    PaxRow(
                        label = stringResource(meal.labelRes()),
                        pax = draft.paxFor(meal),
                        onChange = { pax ->
                            onEdit { it.copy(paxByMeal = it.paxByMeal.orEmpty() + (meal to pax)) }
                        },
                        tag = "booking_pax_${meal.apiKey}",
                    )
                }
            } else {
                PaxRow(
                    label = stringResource(R.string.booking_pax_people),
                    pax = draft.pax,
                    onChange = { pax -> onEdit { it.copy(pax = pax) } },
                    tag = "booking_pax",
                )
            }
            if (draft.meals.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .toggleable(
                            value = draft.usesPaxByMeal,
                            role = Role.Switch,
                            onValueChange = { on -> onEdit { it.copy(paxByMeal = if (on) emptyMap() else null) } },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.booking_pax_per_meal),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = draft.usesPaxByMeal,
                        onCheckedChange = null,
                        colors = SwitchDefaults.colors(
                            uncheckedThumbColor = WawasanTheme.colors.textMuted,
                            uncheckedBorderColor = WawasanTheme.colors.textMuted,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun TileRow(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
private fun PaxRow(label: String, pax: Int, onChange: (Int) -> Unit, tag: String) {
    val change = { value: Int -> onChange(value.coerceIn(0, BookingPolicy.MAX_PAX)) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        OutlinedIconButton(onClick = { change(pax - 1) }, enabled = pax > 1, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Outlined.Remove, stringResource(R.string.booking_pax_less, label))
        }
        OutlinedTextField(
            value = if (pax == 0) "" else pax.toString(),
            onValueChange = { text -> change(text.filter(Char::isDigit).take(4).toIntOrNull() ?: 0) },
            modifier = Modifier
                .width(92.dp)
                .testTag(tag)
                .semantics { contentDescription = label },
            textStyle = MaterialTheme.typography.titleLarge.copy(
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface,
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = WawasanTheme.colors.border,
            ),
        )
        OutlinedIconButton(
            onClick = { change(pax + 1) },
            enabled = pax < BookingPolicy.MAX_PAX,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(Icons.Outlined.Add, stringResource(R.string.booking_pax_more, label))
        }
    }
}
