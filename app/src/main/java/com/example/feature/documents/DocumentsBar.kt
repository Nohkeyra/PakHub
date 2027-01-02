package com.example.feature.documents

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.WawasanDropdown
import com.example.core.designsystem.WawasanMotion
import com.example.core.designsystem.WawasanSearch
import com.example.core.designsystem.frostedGlass
import com.example.domain.model.DocumentFilter
import com.example.ui.theme.WawasanTheme

private val EDGE = 8.dp
private val FILTERS = mapOf(
    DocumentFilter.ALL to R.string.documents_filter_all,
    DocumentFilter.PENDING to R.string.documents_filter_pending,
    DocumentFilter.UNPAID to R.string.documents_badge_unpaid,
    DocumentFilter.INVOICES to R.string.documents_filter_invoices,
    DocumentFilter.QUOTATIONS to R.string.documents_filter_quotations,
)

/**
 * Where the search bar stands. The list keeps an empty row for it at [ROW]; the bar lies over that
 * row until the row scrolls away, and then stays at the top of the screen.
 */
internal class DocumentsBarState(val list: LazyListState, density: Density) {
    private val edge = with(density) { EDGE.roundToPx() }

    /** The height of the empty row: that of the bar at rest. */
    var rowHeight by mutableIntStateOf(with(density) { 52.dp.roundToPx() })

    /** Pixels from the top of the list to the bar. */
    val top: Int
        get() {
            val layout = list.layoutInfo
            val row = layout.visibleItemsInfo.firstOrNull { it.index == ROW } ?: return 0
            return maxOf(0, row.offset - layout.viewportStartOffset - edge)
        }

    val isPinned by derivedStateOf { list.layoutInfo.visibleItemsInfo.isNotEmpty() && top == 0 }

    /** Other results start right under the bar, not somewhere in the middle. */
    suspend fun showFirstResult() {
        if (isPinned) list.scrollToItem(ROW, list.layoutInfo.beforeContentPadding - edge)
    }

    companion object {
        const val ROW = 1
    }
}

@Composable
internal fun DocumentsBar(
    state: DocumentsBarState,
    behind: GraphicsLayer,
    query: String,
    onQuery: (String) -> Unit,
    filter: DocumentFilter,
    onFilter: (DocumentFilter) -> Unit,
    /** Null while the orders are still on their way. */
    counts: Map<DocumentFilter, Int>?,
    modifier: Modifier = Modifier,
) {
    val pinned = animateFloatAsState(if (state.isPinned) 1f else 0f, tween(WawasanMotion.QUICK), label = "pinned")
    val edge = with(LocalDensity.current) { EDGE.roundToPx() }
    Box(
        modifier = modifier
            .offset { IntOffset(0, state.top) }
            .fillMaxWidth()
            .frostedGlass(
                behind = behind,
                ground = MaterialTheme.colorScheme.background,
                edge = WawasanTheme.colors.border,
                top = {
                    // Read, so the glass is drawn again for every step of the list.
                    state.list.firstVisibleItemScrollOffset
                    state.top
                },
                strength = { pinned.value },
            )
            // A finger that starts on the bar still moves the list.
            .scrollable(state.list, Orientation.Vertical, reverseDirection = true)
            .onSizeChanged { if (pinned.value == 0f) state.rowHeight = it.height - 2 * edge }
            .testTag("documents_bar"),
        contentAlignment = Alignment.TopCenter,
    ) {
        val height = 52.dp - 4.dp * pinned.value
        val search: @Composable (Modifier) -> Unit = { place ->
            WawasanSearch(
                query = query,
                onQuery = onQuery,
                name = stringResource(R.string.documents_search_placeholder),
                hint = stringResource(R.string.documents_search_hint),
                modifier = place.testTag("documents_search_input"),
                minHeight = height,
            )
        }
        val choice: @Composable () -> Unit = {
            WawasanDropdown(
                choices = FILTERS.keys.toList(),
                chosen = filter,
                onChoose = onFilter,
                name = stringResource(R.string.documents_filter),
                modifier = Modifier.testTag("documents_filter"),
                isNarrowed = filter != DocumentFilter.ALL,
                minHeight = height,
                figure = { option -> counts?.let { "${it[option] ?: 0}" } },
                tag = { "documents_filter_${it.name.lowercase()}" },
                label = { stringResource(FILTERS.getValue(it)) },
            )
        }
        val place = Modifier.widthIn(max = 760.dp).padding(horizontal = 20.dp, vertical = EDGE)
        // Large letters leave no room to type beside the button.
        if (LocalDensity.current.fontScale >= 1.3f) {
            Column(place, Arrangement.spacedBy(8.dp)) {
                search(Modifier)
                choice()
            }
        } else {
            Row(place, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                search(Modifier.weight(1f))
                choice()
            }
        }
    }
}
