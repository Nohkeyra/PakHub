package com.example.feature.menuadmin

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.ActionLabel
import com.example.core.designsystem.ActionStep
import com.example.core.designsystem.ConfirmDialog
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.RowCardPadding
import com.example.core.designsystem.WawasanChip
import com.example.core.designsystem.WawasanSearch
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.WawasanSwitch
import com.example.core.designsystem.failureText
import com.example.core.designsystem.flushStart
import com.example.domain.billing.OrderPricing
import com.example.domain.billing.formatCents
import com.example.domain.booking.MenuDish
import com.example.domain.booking.UploadedPicture
import com.example.feature.booking.BookingTextField
import com.example.feature.booking.categoryLabel
import com.example.feature.more.BusyButton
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
    onEdit: (MenuDish?) -> Unit,
    onSave: (MenuDish) -> Unit,
    onDelete: (MenuDish) -> Unit,
    onRepairPictures: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onPicture: (Uri) -> Unit = {},
    onPictureTaken: () -> Unit = {},
) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let(onPicture) }
    var query by rememberSaveable { mutableStateOf("") }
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
                state.error?.takeIf { state.editing == null }?.let { ErrorNotice(failureText(it)) }
                state.repaired?.let {
                    ToolMessage(
                        if (it == 0) stringResource(R.string.menu_admin_repaired_none)
                        else pluralStringResource(R.plurals.menu_admin_repaired, it, it),
                    )
                }
                BusyButton(
                    text = stringResource(R.string.menu_admin_add),
                    enabled = canEdit,
                    onClick = { onEdit(MenuDish(id = "", category = "lunch")) },
                )
            }
        },
    ) {
        item {
            WawasanSearch(query, { query = it }, stringResource(R.string.booking_menu_search))
        }
        if (state.isOffline && !state.isLoading) {
            item { ErrorNotice(stringResource(R.string.menu_admin_offline), onRetry = onRetry) }
        }
        items(shown, key = { it.id }) { dish ->
            WawasanSurfaceCard(onClick = if (canEdit) ({ onEdit(dish) }) else null, contentPadding = RowCardPadding) {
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

    state.editing?.let { dish ->
        DishDialog(
            dish = dish,
            state = state,
            english = english,
            onChoosePicture = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onPictureTaken = onPictureTaken,
            onSave = onSave,
            onDelete = if (dish.id.isBlank()) null else ({ onEdit(null); deleting = dish }),
            onDismiss = { onEdit(null) },
        )
    }
    deleting?.let { dish ->
        ConfirmDialog(
            title = stringResource(R.string.menu_admin_delete_title, dish.name(english)),
            body = stringResource(R.string.menu_admin_delete_body),
            confirm = stringResource(R.string.menu_admin_delete),
            onConfirm = { onDelete(dish) },
            onDismiss = { deleting = null },
            isDanger = true,
        )
    }
}

@Composable
private fun DishDialog(
    dish: MenuDish,
    state: MenuAdminUiState,
    english: Boolean,
    onChoosePicture: () -> Unit,
    onPictureTaken: () -> Unit,
    onSave: (MenuDish) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val isBusy = state.busyDishId != null
    val form = rememberSaveable(dish, saver = DishForm.saver(dish)) { DishForm(dish) }
    LaunchedEffect(state.newPicture) {
        val made = UploadedPicture.read(state.newPicture) ?: return@LaunchedEffect
        // What was ticked for the picture before it still holds.
        form.draft = form.draft.copy(image = made.copy(has = UploadedPicture.read(form.draft.image)?.has.orEmpty()).path)
        onPictureTaken()
    }
    AlertDialog(
        // While a picture is sent, only Cancel closes the form, not a stray tap beside it.
        onDismissRequest = { if (!isBusy && !state.isPictureBusy) onDismiss() },
        title = { Text(stringResource(if (dish.id.isBlank()) R.string.menu_admin_add else R.string.menu_admin_edit)) },
        text = {
            DishFields(form, (state.error ?: state.pictureError)?.let { failureText(it) }, if (onDelete == null) null else ({ if (!isBusy) onDelete() })) {
                DishPictureField(
                    form.draft, english, state.isPictureBusy,
                    onChoose = onChoosePicture, onChange = { form.draft = it },
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = form.finished != null && !isBusy && !state.isPictureBusy,
                onClick = { form.finished?.let(onSave) },
            ) { ActionLabel(if (isBusy) ActionStep.BUSY else ActionStep.READY, stringResource(R.string.menu_admin_save), "") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !isBusy) { Text(stringResource(R.string.booking_picker_cancel)) } },
    )
}

/** What is being typed about [dish]; it survives turning the phone. */
internal class DishForm(dish: MenuDish) {
    var draft by mutableStateOf(dish)
    var price by mutableStateOf(if (dish.id.isBlank()) "" else String.format(Locale.ROOT, "%.2f", dish.price))

    /** Null while something is missing or wrong. */
    val finished: MenuDish?
        get() {
            val cents = OrderPricing.parseHundredths(price)?.takeIf { it <= 999_900 } ?: return null
            if (!NAME_REGEX.matches(draft.nameBm.trim()) || !NAME_REGEX.matches(draft.nameEn.trim())) return null
            return draft.copy(price = cents / 100.0)
        }

    companion object {
        fun saver(dish: MenuDish) = listSaver<DishForm, String?>(
            save = { with(it.draft) { listOf(nameBm, nameEn, descBm, descEn, category, suitability, it.price, image) } },
            restore = {
                DishForm(dish).apply {
                    draft = dish.copy(
                        nameBm = it[0].orEmpty(), nameEn = it[1].orEmpty(), descBm = it[2].orEmpty(), descEn = it[3].orEmpty(),
                        category = it[4].orEmpty(), suitability = it[5], image = it[7],
                    )
                    price = it[6].orEmpty()
                }
            },
        )
    }
}

@Composable
internal fun DishFields(form: DishForm, problem: String?, onDelete: (() -> Unit)?, picture: @Composable () -> Unit = {}) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Outside the scrolling part, so that it is seen wherever the form was left.
        if (problem != null) ErrorNotice(problem)
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BookingTextField(form.draft.nameBm, { form.draft = form.draft.copy(nameBm = it) }, stringResource(R.string.menu_admin_name_bm), maxLength = 100)
            BookingTextField(form.draft.nameEn, { form.draft = form.draft.copy(nameEn = it) }, stringResource(R.string.menu_admin_name_en), maxLength = 100)
            BookingTextField(form.draft.descBm, { form.draft = form.draft.copy(descBm = it) }, stringResource(R.string.menu_admin_desc_bm), maxLength = 500)
            BookingTextField(form.draft.descEn, { form.draft = form.draft.copy(descEn = it) }, stringResource(R.string.menu_admin_desc_en), maxLength = 500)
            BookingTextField(
                form.price, { form.price = it.replace(',', '.') }, stringResource(R.string.menu_admin_price),
                maxLength = 7,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
            CATEGORIES.chunked(2).forEach { pair ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { category ->
                        WawasanChip(
                            text = categoryLabel(category),
                            isChosen = form.draft.category == category,
                            onClick = {
                                form.draft = form.draft.copy(
                                    category = category,
                                    suitability = if (category == MenuDish.DRINKS) "breakfast_hitea" else null,
                                )
                            },
                            isOnCard = true,
                        )
                    }
                }
            }
            if (form.draft.category == MenuDish.DRINKS) {
                listOf("breakfast_hitea" to R.string.menu_admin_drink_morning, "lunch" to R.string.menu_admin_drink_lunch)
                    .forEach { (value, label) ->
                        WawasanChip(
                            text = stringResource(label),
                            isChosen = form.draft.suitability == value,
                            onClick = { form.draft = form.draft.copy(suitability = value) },
                            isOnCard = true,
                        )
                    }
            }
            picture()
            if (onDelete != null) {
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.menu_admin_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
