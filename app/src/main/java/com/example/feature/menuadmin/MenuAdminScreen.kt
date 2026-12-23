package com.example.feature.menuadmin

import androidx.compose.material3.Icon
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.Icons
import androidx.compose.ui.res.pluralStringResource
import com.example.core.designsystem.flushStart
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.failureText
import com.example.core.designsystem.WawasanSwitch
import com.example.core.designsystem.RowCardPadding
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.domain.billing.OrderPricing
import com.example.domain.billing.formatCents
import com.example.domain.booking.MenuDish
import com.example.feature.booking.BookingTextField
import com.example.feature.booking.categoryLabel
import com.example.feature.more.BusyButton
import com.example.feature.more.ConfirmDialog
import com.example.feature.more.ToolMessage
import com.example.feature.more.ToolScreen
import com.example.ui.MenuAdminUiState
import com.example.ui.theme.WawasanTheme
import java.util.Locale
import kotlin.math.roundToLong

private val CATEGORIES = listOf("breakfast", "lunch", "hi tea", MenuDish.DRINKS)
private val NAME_REGEX = Regex("^[a-zA-Z0-9\\s\\-'&/().]{1,100}$")

@Composable
fun MenuAdminScreen(
    state: MenuAdminUiState,
    english: Boolean,
    onSetAvailable: (MenuDish, Boolean) -> Unit,
    onSave: (MenuDish) -> Unit,
    onDelete: (MenuDish) -> Unit,
    onRepairPictures: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<MenuDish?>(null) }
    var deleting by remember { mutableStateOf<MenuDish?>(null) }
    val shown = remember(state.dishes, query) {
        state.dishes.filter { it.nameBm.contains(query.trim(), true) || it.nameEn.contains(query.trim(), true) }
    }
    val canEdit = !state.isOffline && state.busyDishId == null

    ToolScreen(
        title = stringResource(R.string.menu_admin_title),
        subtitle = stringResource(R.string.menu_admin_subtitle, state.dishes.count { it.available }, state.dishes.size),
        onBack = onBack,
        bottomBar = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.error?.let { ToolMessage(failureText(it), isError = true) }
                state.repaired?.let {
                    ToolMessage(
                        if (it == 0) stringResource(R.string.menu_admin_repaired_none)
                        else pluralStringResource(R.plurals.menu_admin_repaired, it, it),
                    )
                }
                BusyButton(
                    text = stringResource(R.string.menu_admin_add),
                    enabled = canEdit,
                    onClick = { editing = MenuDish(id = "", category = "lunch") },
                )
            }
        },
    ) {
        item {
            BookingTextField(
                query, { query = it }, stringResource(R.string.booking_menu_search),
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            )
        }
        if (state.isOffline && !state.isLoading) {
            item {
                Column {
                    ToolMessage(stringResource(R.string.menu_admin_offline), isError = true)
                    TextButton(modifier = Modifier.flushStart(), onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
                }
            }
        }
        items(shown, key = { it.id }) { dish ->
            WawasanSurfaceCard(onClick = if (canEdit) ({ editing = dish }) else null, contentPadding = RowCardPadding) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            dish.name(english),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            "${categoryLabel(dish.category)} · ${formatCents((dish.price * 100).roundToLong())}",
                            style = MaterialTheme.typography.bodySmall,
                            color = WawasanTheme.colors.textMuted,
                        )
                    }
                    val label = stringResource(R.string.menu_admin_available)
                    WawasanSwitch(
                        checked = dish.available,
                        onCheckedChange = { onSetAvailable(dish, it) },
                        enabled = canEdit,
                        modifier = Modifier.semantics { contentDescription = "$label: ${dish.name(english)}" },
                    )
                }
            }
        }
        if (canEdit && query.isBlank()) {
            item(key = "repair") {
                TextButton(modifier = Modifier.flushStart(), onClick = onRepairPictures) { Text(stringResource(R.string.menu_admin_repair)) }
            }
        }
    }

    editing?.let { dish ->
        DishDialog(
            dish = dish,
            onSave = { editing = null; onSave(it) },
            onDelete = if (dish.id.isBlank()) null else ({ editing = null; deleting = dish }),
            onDismiss = { editing = null },
        )
    }
    deleting?.let { dish ->
        ConfirmDialog(
            title = stringResource(R.string.menu_admin_delete_title, dish.name(english)),
            body = stringResource(R.string.menu_admin_delete_body),
            confirm = stringResource(R.string.menu_admin_delete),
            onConfirm = { onDelete(dish) },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun DishDialog(
    dish: MenuDish,
    onSave: (MenuDish) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    var draft by remember(dish) { mutableStateOf(dish) }
    var price by remember(dish) {
        mutableStateOf(if (dish.id.isBlank()) "" else String.format(Locale.ROOT, "%.2f", dish.price))
    }
    val priceCents = OrderPricing.parseHundredths(price)?.takeIf { it <= 999_900 }
    val isValid = NAME_REGEX.matches(draft.nameBm.trim()) && NAME_REGEX.matches(draft.nameEn.trim()) && priceCents != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (dish.id.isBlank()) R.string.menu_admin_add else R.string.menu_admin_edit)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BookingTextField(draft.nameBm, { draft = draft.copy(nameBm = it) }, stringResource(R.string.menu_admin_name_bm), maxLength = 100)
                BookingTextField(draft.nameEn, { draft = draft.copy(nameEn = it) }, stringResource(R.string.menu_admin_name_en), maxLength = 100)
                BookingTextField(draft.descBm, { draft = draft.copy(descBm = it) }, stringResource(R.string.menu_admin_desc_bm), maxLength = 500)
                BookingTextField(draft.descEn, { draft = draft.copy(descEn = it) }, stringResource(R.string.menu_admin_desc_en), maxLength = 500)
                BookingTextField(
                    price, { price = it.replace(',', '.') }, stringResource(R.string.menu_admin_price),
                    maxLength = 7,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                CATEGORIES.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { category ->
                            FilterChip(
                                selected = draft.category == category,
                                onClick = {
                                    draft = draft.copy(
                                        category = category,
                                        suitability = if (category == MenuDish.DRINKS) "breakfast_hitea" else null,
                                    )
                                },
                                label = { Text(categoryLabel(category)) },
                            )
                        }
                    }
                }
                if (draft.category == MenuDish.DRINKS) {
                    listOf("breakfast_hitea" to R.string.menu_admin_drink_morning, "lunch" to R.string.menu_admin_drink_lunch)
                        .forEach { (value, label) ->
                            FilterChip(
                                selected = draft.suitability == value,
                                onClick = { draft = draft.copy(suitability = value) },
                                label = { Text(stringResource(label)) },
                            )
                        }
                }
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text(stringResource(R.string.menu_admin_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = isValid,
                onClick = { priceCents?.let { onSave(draft.copy(price = it / 100.0)) } },
            ) { Text(stringResource(R.string.menu_admin_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.booking_picker_cancel)) } },
    )
}
