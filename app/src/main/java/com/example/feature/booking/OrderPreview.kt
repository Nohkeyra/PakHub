package com.example.feature.booking

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.rememberInstant
import com.example.domain.booking.BookingDraft
import com.example.domain.booking.MenuDish
import kotlinx.coroutines.launch

/**
 * What was chosen, one card for each dish. A swipe goes to the next, and the row of dishes to any of them.
 * A dish comes apart once it stands still, and is made whole as soon as it is on its way out.
 * Null in place of [onRemove] where the order is only looked at.
 */
@Composable
internal fun OrderPreview(
    draft: BookingDraft,
    english: Boolean,
    first: String?,
    onRemove: ((MenuDish) -> Unit)?,
    onClose: () -> Unit,
) {
    // A dish that is taken out stays in sight until its card has closed.
    val dishes = remember { draft.dishes }
    if (dishes.isEmpty()) return
    val pages = rememberPagerState(dishes.indexOfFirst { it.id == first }.coerceAtLeast(0)) { dishes.size }
    val ground = MaterialTheme.colorScheme.background
    val scope = rememberCoroutineScope()
    val instant = rememberInstant()
    Column(Modifier.fillMaxSize().background(ground).testTag("order_preview")) {
        HorizontalPager(pages, Modifier.weight(1f), key = { dishes[it].id }) { page ->
            DishPopUp(
                dish = dishes[page],
                english = english,
                isChosen = true,
                onToggle = onRemove?.let { remove -> { remove(dishes[page]) } },
                onClose = onClose,
                pictureModifier = Modifier,
                ground = ground,
                isStill = pages.settledPage == page && !pages.isScrollInProgress,
            )
        }
        if (dishes.size > 1) {
            DishRow(dishes, english, pages.targetPage, Modifier.align(Alignment.CenterHorizontally)) { page ->
                scope.launch { if (instant) pages.scrollToPage(page) else pages.animateScrollToPage(page) }
            }
        }
    }
}

/** Every chosen dish as a small plate; the one in sight has a ring. */
@Composable
private fun DishRow(dishes: List<MenuDish>, english: Boolean, current: Int, modifier: Modifier, onChoose: (Int) -> Unit) = Row(
    modifier.horizontalScroll(rememberScrollState()).selectableGroup().padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    dishes.forEachIndexed { index, dish ->
        val place = remember { BringIntoViewRequester() }
        LaunchedEffect(current) { if (index == current) place.bringIntoView() }
        val name = dish.name(english)
        DishPicture(
            dish.image,
            dish.category,
            Modifier
                .bringIntoViewRequester(place)
                .clip(CircleShape)
                .selectable(selected = index == current, role = Role.Tab) { onChoose(index) }
                .border(2.dp, if (index == current) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape)
                .semantics { contentDescription = name }
                .size(56.dp)
                .padding(8.dp),
        )
    }
}
