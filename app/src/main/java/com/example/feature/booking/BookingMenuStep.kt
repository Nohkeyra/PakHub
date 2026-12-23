package com.example.feature.booking

import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.combinedClickable
import com.example.core.designsystem.flushEnd
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.designsystem.BatikFlower
import com.example.core.designsystem.bleed
import com.example.domain.booking.BookingDraft
import com.example.domain.booking.BookingMeal
import com.example.domain.booking.BookingPolicy
import com.example.domain.booking.MenuDish
import com.example.ui.theme.WawasanTheme

private const val ALL = "all"
private const val WEB_ASSET_HOST = "https://wawasanhub.vercel.app"

@Composable
fun BookingMenuStep(
    draft: BookingDraft,
    menu: List<MenuDish>,
    isMenuLoading: Boolean,
    isMenuFallback: Boolean,
    english: Boolean,
    onToggleDish: (MenuDish) -> Unit,
    onEdit: ((BookingDraft) -> BookingDraft) -> Unit,
    onRetryMenu: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(ALL) }
    val offered = remember(menu, draft.meals) { BookingPolicy.dishesFor(menu, draft.meals) }
    val categories = remember(offered) {
        BookingMeal.entries.map { it.menuCategory }.plus(MenuDish.DRINKS)
            .filter { wanted -> offered.any { it.category == wanted } }
    }
    val shown = remember(offered, query, category) {
        val term = query.trim()
        offered.filter { dish ->
            (category == ALL || category !in categories || dish.category == category) &&
                (term.isEmpty() || dish.nameEn.contains(term, true) || dish.nameBm.contains(term, true))
        }
    }
    var opened by remember { mutableStateOf<MenuDish?>(null) }
    opened?.let { DishSheet(it, english, onDismiss = { opened = null }) }
    val selectedIds = remember(draft.dishes) { draft.dishes.map { it.id }.toSet() }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp),
        modifier = modifier.fillMaxSize().testTag("booking_menu_grid"),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        fullWidth("intro") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.booking_menu_included),
                    style = MaterialTheme.typography.bodyMedium,
                    color = WawasanTheme.colors.textMuted,
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().testTag("booking_menu_search"),
                    placeholder = { Text(stringResource(R.string.booking_menu_search)) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Outlined.Close, stringResource(R.string.booking_menu_clear_search))
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
                Row(
                    modifier = Modifier.bleed(20.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    (listOf(ALL) + categories).forEach { option ->
                        FilterChip(
                            selected = category == option || (option == ALL && category !in categories),
                            onClick = { category = option },
                            label = { Text(categoryLabel(option)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WawasanTheme.colors.accentSoft,
                                selectedLabelColor = WawasanTheme.colors.accentSoftContent,
                            ),
                        )
                    }
                }
                if (isMenuFallback && !isMenuLoading) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.booking_menu_fallback),
                            style = MaterialTheme.typography.bodySmall,
                            color = WawasanTheme.colors.textMuted,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(modifier = Modifier.flushEnd(), onClick = onRetryMenu) { Text(stringResource(R.string.action_retry)) }
                    }
                }
            }
        }

        categories.forEach { section ->
            val dishes = shown.filter { it.category == section }
            if (dishes.isNotEmpty()) {
                fullWidth("header_$section") {
                    Text(
                        text = categoryLabel(section),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
                items(dishes, key = { it.id }, contentType = { "dish" }) { dish ->
                    DishCard(
                        dish = dish,
                        english = english,
                        selected = dish.id in selectedIds,
                        onToggle = { onToggleDish(dish) },
                        onDetails = { opened = dish },
                    )
                }
            }
        }

        if (shown.isEmpty()) {
            fullWidth("empty") {
                Column(modifier = Modifier.padding(vertical = 24.dp)) {
                    BatikFlower()
                    Text(
                        text = stringResource(R.string.booking_menu_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = WawasanTheme.colors.textMuted,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
        }

        fullWidth("custom") {
            BookingTextField(
                value = draft.customMenu,
                onValueChange = { text -> onEdit { it.copy(customMenu = text) } },
                label = stringResource(R.string.booking_menu_custom),
                placeholder = stringResource(R.string.booking_menu_custom_hint),
                maxLength = 1000,
                minLines = 3,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

private fun LazyGridScope.fullWidth(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

@Composable
fun categoryLabel(category: String): String = when (category) {
    "breakfast" -> stringResource(R.string.booking_meal_breakfast)
    "lunch" -> stringResource(R.string.booking_meal_lunch)
    "hi tea" -> stringResource(R.string.booking_meal_hi_tea)
    MenuDish.DRINKS -> stringResource(R.string.booking_menu_drinks)
    else -> stringResource(R.string.booking_menu_all)
}

@Composable
private fun DishCard(dish: MenuDish, english: Boolean, selected: Boolean, onToggle: () -> Unit, onDetails: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val fill by animateColorAsState(
        if (selected) WawasanTheme.colors.accentSoft else MaterialTheme.colorScheme.surface,
        label = "dishFill",
    )
    val edge by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else WawasanTheme.colors.border,
        label = "dishEdge",
    )
    // The plate lifts when it is chosen.
    val lift = animateFloatAsState(if (selected) 1.08f else 1f, spring(dampingRatio = 0.5f), label = "dishLift")
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = fill,
        border = BorderStroke(if (selected) 2.dp else 1.dp, edge),
    ) {
        Column(
            modifier = Modifier
                .combinedClickable(
                    role = Role.Checkbox,
                    onLongClickLabel = stringResource(R.string.booking_dish_details),
                    onLongClick = onDetails,
                ) {
                    haptics.performHapticFeedback(if (selected) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                    onToggle()
                }
                .semantics { toggleableState = ToggleableState(selected) }
                .testTag("dish_${dish.id}")
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                AsyncImage(
                    model = dishImageModel(dish.image),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height(96.dp).graphicsLayer { scaleX = lift.value; scaleY = lift.value },
                )
                androidx.compose.animation.AnimatedVisibility(
                    visible = selected,
                    modifier = Modifier.align(Alignment.TopEnd),
                    enter = scaleIn(spring(dampingRatio = 0.5f)) + fadeIn(),
                    exit = scaleOut() + fadeOut(),
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(WawasanTheme.colors.accentFill, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = null,
                            tint = WawasanTheme.colors.onAccentFill,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            Text(
                text = dish.name(english),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.heightIn(min = 40.dp).wrapContentHeight(),
            )
        }
    }
}

/** What the card leaves out; a long press on the card opens it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DishSheet(dish: MenuDish, english: Boolean, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 32.dp).testTag("dish_details"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AsyncImage(
                model = dishImageModel(dish.image),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().height(200.dp).padding(bottom = 8.dp),
            )
            Text(dish.name(english), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
            if (dish.description(english).isNotBlank()) {
                Text(dish.description(english), style = MaterialTheme.typography.bodyLarge, color = WawasanTheme.colors.textMuted)
            }
        }
    }
}

/** Uses the picture inside the app when there is one, otherwise the one on the website. */
@Composable
internal fun dishImageModel(path: String?): String? {
    if (path.isNullOrBlank()) return null
    if (path.startsWith("http")) return path
    val assets = LocalContext.current.assets
    val bundled = remember { assets.list("dishes/cutouts").orEmpty().toSet() }
    val file = path.substringAfterLast('/')
    return if (path.startsWith("/assets/dishes/cutouts/") && file in bundled) {
        "file:///android_asset/dishes/cutouts/$file"
    } else {
        WEB_ASSET_HOST + "/" + path.trimStart('/')
    }
}
