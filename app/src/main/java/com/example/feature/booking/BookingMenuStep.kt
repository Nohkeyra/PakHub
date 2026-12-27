package com.example.feature.booking

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Remove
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.RoundIconButton
import com.example.core.designsystem.WawasanMotion
import com.example.core.designsystem.WawasanSearch
import com.example.core.designsystem.bleed
import com.example.core.designsystem.flushEnd
import com.example.core.designsystem.pressScale
import com.example.domain.booking.BookingDraft
import com.example.domain.booking.BookingMeal
import com.example.domain.booking.BookingPolicy
import com.example.domain.booking.DishPcs
import com.example.domain.booking.MenuDish
import com.example.feature.dish3d.DishCache
import com.example.ui.theme.WawasanTheme

private const val ALL = "all"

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
    onOpenDish: (MenuDish) -> Unit,
    /** Lets the picture of a card grow into the page of its dish. */
    pictureModifier: @Composable (MenuDish) -> Modifier,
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
    val chosen = remember(draft.dishes) { draft.dishes.associateBy { it.id } }
    val context = LocalContext.current
    LaunchedEffect(shown) {
        DishCache.prewarm(context, shown.map { it.image })
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 148.dp),
        modifier = modifier.fillMaxSize().testTag("booking_menu_grid"),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        fullWidth("intro") {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                WawasanSearch(
                    query = query,
                    onQuery = { query = it },
                    hint = stringResource(R.string.booking_menu_search),
                    modifier = Modifier.testTag("booking_menu_search"),
                )
                Text(
                    text = stringResource(R.string.booking_menu_included),
                    style = MaterialTheme.typography.bodyMedium,
                    color = WawasanTheme.colors.textMuted,
                )
                Row(
                    modifier = Modifier.bleed(20.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp).selectableGroup(),
                ) {
                    (listOf(ALL) + categories).forEach { option ->
                        CategoryPlate(
                            category = option,
                            picture = remember(offered, option) { pictureOf(offered, option) },
                            isChosen = category == option || (option == ALL && category !in categories),
                            onChoose = { category = option },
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
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 12.dp).semantics { heading() },
                    )
                }
                items(dishes, key = { it.id }, contentType = { "dish" }) { dish ->
                    DishCard(
                        dish = dish,
                        english = english,
                        selected = dish.id in chosen,
                        pcs = chosen[dish.id]?.pcsPerPax,
                        onPcs = { pcs -> onEdit { it.withPcs(dish.id, pcs) } },
                        onToggle = { onToggleDish(dish) },
                        onDetails = { onOpenDish(dish) },
                        pictureModifier = pictureModifier(dish),
                    )
                }
            }
        }

        if (shown.isEmpty()) {
            fullWidth("empty") {
                Text(
                    text = stringResource(R.string.booking_menu_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = WawasanTheme.colors.textMuted,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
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

/** The picture that stands for a group. "All" takes the first dish, so a group takes its second one. */
private fun pictureOf(offered: List<MenuDish>, category: String): String? {
    val group = offered.filter { !it.image.isNullOrBlank() && (category == ALL || it.category == category) }
    return (if (category == ALL) group.firstOrNull() else group.getOrNull(1) ?: group.firstOrNull())?.image
}

@Composable
private fun CategoryPlate(category: String, picture: String?, isChosen: Boolean, onChoose: () -> Unit) {
    val ground by animateColorAsState(
        if (isChosen) WawasanTheme.colors.accentFill else MaterialTheme.colorScheme.surface,
        tween(WawasanMotion.QUICK),
        label = "category",
    )
    Column(
        modifier = Modifier
            .widthIn(min = 80.dp)
            .clip(MaterialTheme.shapes.large)
            .selectable(isChosen, role = Role.RadioButton, onClick = onChoose)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(modifier = Modifier.size(60.dp).background(ground, CircleShape), contentAlignment = Alignment.Center) {
            DishPicture(picture, category, Modifier.size(48.dp))
        }
        Text(
            categoryLabel(category),
            style = MaterialTheme.typography.titleSmall,
            color = if (isChosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
        )
    }
}

/** How far a plate stands out above its card. */
private val PLATE_RISE = 36.dp

@Composable
private fun DishCard(
    dish: MenuDish,
    english: Boolean,
    selected: Boolean,
    /** Pieces per person, only for a chosen dish that is counted by the piece. */
    pcs: Int?,
    onPcs: (Int) -> Unit,
    onToggle: () -> Unit,
    onDetails: () -> Unit,
    pictureModifier: Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val fill by animateColorAsState(
        if (selected) WawasanTheme.colors.accentSoft else MaterialTheme.colorScheme.surface,
        label = "dishFill",
    )
    val edge by animateColorAsState(if (selected) WawasanTheme.colors.accentFill else fill, label = "dishEdge")
    // The plate lifts when it is chosen.
    val lift = animateFloatAsState(if (selected) 1.06f else 1f, WawasanMotion.settle(), label = "dishLift")
    val press = remember { MutableInteractionSource() }
    Box(modifier = Modifier.pressScale(press), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .padding(top = PLATE_RISE)
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.extraLarge)
                .background(fill)
                .border(2.dp, edge, MaterialTheme.shapes.extraLarge)
                .combinedClickable(
                    interactionSource = press,
                    indication = LocalIndication.current,
                    role = Role.Checkbox,
                    onLongClickLabel = stringResource(R.string.booking_dish_details),
                    onLongClick = onDetails,
                ) {
                    haptics.performHapticFeedback(if (selected) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                    onToggle()
                }
                .semantics { toggleableState = ToggleableState(selected) }
                .testTag("dish_${dish.id}")
                .padding(top = 96.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = dish.name(english),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 12.dp).heightIn(min = 40.dp).wrapContentHeight(),
            )
            if (selected && pcs != null) PcsRow(dish.name(english), pcs, onPcs)
        }
        DishPicture(
            dish.image,
            dish.category,
            Modifier
                .size(144.dp, 128.dp)
                .graphicsLayer { scaleX = lift.value; scaleY = lift.value }
                .then(pictureModifier),
            sign = 44.dp,
            shadow = 0.42f,
        )
        androidx.compose.animation.AnimatedVisibility(
            visible = selected,
            modifier = Modifier.align(Alignment.TopEnd).padding(top = PLATE_RISE + 12.dp, end = 12.dp),
            enter = scaleIn(WawasanMotion.settle()) + fadeIn(),
            exit = scaleOut() + fadeOut(),
        ) {
            Box(
                modifier = Modifier.size(28.dp).background(WawasanTheme.colors.accentFill, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = WawasanTheme.colors.onAccentFill,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/** "− 4 pcs per pax +" inside the card of the dish. Where the buttons leave too little room, the words stand above them. */
@Composable
private fun PcsRow(name: String, pcs: Int, onPcs: (Int) -> Unit) {
    val words: @Composable (Modifier) -> Unit = { modifier ->
        Column(
            modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }.testTag("dish_pcs"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(R.string.booking_pcs, pcs),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.booking_per_pax),
                style = MaterialTheme.typography.labelMedium,
                color = WawasanTheme.colors.accentSoftContent,
                textAlign = TextAlign.Center,
            )
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 4.dp)) {
        val isBetween = maxWidth - PCS_BUTTON * 2 >= PCS_WORDS * LocalDensity.current.fontScale
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (!isBetween) words(Modifier.padding(bottom = 4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                RoundIconButton(
                    Icons.Rounded.Remove, stringResource(R.string.booking_pax_less, name), { onPcs(pcs - 1) }, enabled = pcs > DishPcs.RANGE.first,
                )
                if (isBetween) words(Modifier.weight(1f))
                RoundIconButton(
                    Icons.Rounded.Add, stringResource(R.string.booking_pax_more, name), { onPcs(pcs + 1) }, enabled = pcs < DishPcs.RANGE.last,
                )
            }
        }
    }
}

/** The size of a [RoundIconButton], and the room "10 pcs" and "per pax" need at normal text size. */
private val PCS_BUTTON = 48.dp
private val PCS_WORDS = 56.dp
