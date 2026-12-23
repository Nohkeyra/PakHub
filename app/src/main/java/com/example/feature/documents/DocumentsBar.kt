package com.example.feature.documents

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.WawasanMotion
import com.example.core.designsystem.frostedGlass
import com.example.domain.model.DocumentFilter
import com.example.ui.theme.WawasanTheme

private val EDGE = 8.dp
private val FILTERS = listOf(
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
    var rowHeight by mutableIntStateOf(with(density) { 116.dp.roundToPx() })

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
        Column(modifier = Modifier.widthIn(max = 760.dp).padding(vertical = EDGE), verticalArrangement = Arrangement.spacedBy(12.dp - 8.dp * pinned.value)) {
            SearchField(query, onQuery, minHeight = 56.dp - 8.dp * pinned.value, modifier = Modifier.padding(horizontal = 20.dp))
            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(FILTERS) { (option, label) ->
                    val isSelected = filter == option
                    FilterChip(
                        selected = isSelected,
                        onClick = { onFilter(option) },
                        modifier = Modifier.testTag("documents_filter_${option.name.lowercase()}"),
                        label = {
                            Text(
                                text = stringResource(label) + counts?.let { " (${it[option] ?: 0})" }.orEmpty(),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            selectedContainerColor = WawasanTheme.colors.accentSoft,
                            selectedLabelColor = WawasanTheme.colors.accentSoftContent,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = WawasanTheme.colors.border,
                            selectedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                }
            }
        }
    }
}

/** Material's own field cannot be lower than 56 dp without cutting its letters. */
@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, minHeight: Dp, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    val isFocused by source.collectIsFocusedAsState()
    val hint = stringResource(R.string.documents_search_placeholder)
    val style = MaterialTheme.typography.bodyLarge
    BasicTextField(
        value = query,
        onValueChange = onQuery,
        singleLine = true,
        textStyle = style.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        interactionSource = source,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = hint }.testTag("documents_search_input"),
        decorationBox = { field ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = if (isFocused) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, WawasanTheme.colors.border),
            ) {
                Row(modifier = Modifier.fillMaxWidth().heightIn(min = minHeight).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Search, contentDescription = null, tint = WawasanTheme.colors.textMuted)
                    Box(modifier = Modifier.weight(1f).padding(start = 16.dp), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(hint, style = style, color = WawasanTheme.colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        field()
                    }
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQuery("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.documents_detail_close))
                        }
                    }
                }
            }
        },
    )
}
