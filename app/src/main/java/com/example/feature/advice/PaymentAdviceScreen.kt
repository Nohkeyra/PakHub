package com.example.feature.advice

import com.example.core.designsystem.cornerFlower
import com.example.core.designsystem.FlowerAtFoot
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.PageHeader
import com.example.core.designsystem.RoundIconButton
import com.example.core.designsystem.Button
import com.example.core.designsystem.StatusTone
import com.example.core.designsystem.StatusWord
import com.example.core.designsystem.WawasanChip
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.WawasanTag
import com.example.core.designsystem.bleed
import com.example.core.localization.AppLanguage
import com.example.domain.model.LiveDataState
import com.example.domain.model.OfficialPdfType
import com.example.domain.model.OrderRecord
import com.example.domain.model.PaymentAdviceFilter
import com.example.domain.model.PaymentAdviceItem
import com.example.ui.theme.WawasanTheme

@Composable
fun PaymentAdviceScreen(
    adviceState: LiveDataState<List<PaymentAdviceItem>>,
    ordersState: LiveDataState<List<OrderRecord>>,
    reviewingId: String?,
    language: AppLanguage,
    onRefresh: () -> Unit,
    onMarkReviewed: (String) -> Unit,
    onOpenMatchedOrderPdf: (OrderRecord, OfficialPdfType, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    var selectedFilter by rememberSaveable { mutableStateOf(PaymentAdviceFilter.ALL) }
    val defaultPdfLang = if (language == AppLanguage.ENGLISH) "en" else "bm"

    val ordersById = remember(ordersState) {
        (ordersState as? LiveDataState.Ready)?.data.orEmpty().associateBy { it.id }
    }
    val ordersByInvoiceNo = remember(ordersState) {
        (ordersState as? LiveDataState.Ready)?.data.orEmpty()
            .filter { it.issuedInvoiceNumber.isNotBlank() }
            .associateBy { it.issuedInvoiceNumber.uppercase() }
    }

    val filteredItems = remember(adviceState, selectedFilter) {
        val all = (adviceState as? LiveDataState.Ready)?.data.orEmpty()
        when (selectedFilter) {
            PaymentAdviceFilter.ALL -> all
            PaymentAdviceFilter.NEEDS_REVIEW -> all.filter { it.isUnreviewed }
            PaymentAdviceFilter.MATCHED -> all.filter { it.isMatched }
            PaymentAdviceFilter.REVIEWED -> all.filter { it.isReviewed }
        }
    }

    val counts = remember(adviceState) {
        val all = (adviceState as? LiveDataState.Ready)?.data.orEmpty()
        mapOf(
            PaymentAdviceFilter.ALL to all.size,
            PaymentAdviceFilter.NEEDS_REVIEW to all.count { it.isUnreviewed },
            PaymentAdviceFilter.MATCHED to all.count { it.isMatched },
            PaymentAdviceFilter.REVIEWED to all.count { it.isReviewed },
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("payment_advice_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = FlowerAtFoot(12.dp),
        ) {
            item {
                PageHeader(stringResource(R.string.advice_title), onBack = onBack) {
                    RoundIconButton(
                        Icons.Outlined.Refresh,
                        stringResource(R.string.advice_action_refresh),
                        onRefresh,
                        Modifier.testTag("advice_refresh_button"),
                    )
                }
            }

            item {
                val filterItems = listOf(
                    PaymentAdviceFilter.ALL to R.string.advice_filter_all,
                    PaymentAdviceFilter.NEEDS_REVIEW to R.string.advice_filter_needs_review,
                    PaymentAdviceFilter.MATCHED to R.string.advice_filter_matched,
                    PaymentAdviceFilter.REVIEWED to R.string.advice_filter_reviewed,
                )
                LazyRow(
                    modifier = Modifier.bleed(20.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filterItems) { (filter, labelRes) ->
                        val count = counts[filter] ?: 0
                        val selected = selectedFilter == filter
                        WawasanChip(
                            text = if (adviceState is LiveDataState.Ready) {
                                "${stringResource(id = labelRes)} $count"
                            } else {
                                stringResource(id = labelRes)
                            },
                            isChosen = selected,
                            onClick = { selectedFilter = filter },
                            modifier = Modifier.testTag("advice_filter_${filter.name.lowercase()}"),
                        )
                    }
                }
            }

            when (adviceState) {
                LiveDataState.Loading -> {
                    item {
                        WawasanSurfaceCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = stringResource(id = R.string.advice_loading),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WawasanTheme.colors.textMuted,
                                )
                            }
                        }
                    }
                }

                is LiveDataState.Error -> {
                    item {
                        WawasanSurfaceCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                    Text(
                                        text = stringResource(
                                            id = if (adviceState.permissionDenied) {
                                                R.string.advice_error_permission
                                            } else {
                                                R.string.advice_error_load
                                            },
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                TextButton(onClick = onRefresh) {
                                    Text(text = stringResource(id = R.string.action_retry))
                                }
                            }
                        }
                    }
                }

                is LiveDataState.Ready -> {
                    if (filteredItems.isEmpty()) {
                        item {
                            WawasanSurfaceCard {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.MarkEmailRead,
                                        contentDescription = null,
                                        tint = WawasanTheme.colors.textMuted,
                                        modifier = Modifier.size(36.dp),
                                    )
                                    Text(
                                        text = stringResource(id = R.string.advice_empty_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = stringResource(id = R.string.advice_empty_body),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WawasanTheme.colors.textMuted,
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredItems, key = { it.id }) { item ->
                            val linkedOrders = remember(item, ordersById, ordersByInvoiceNo) {
                                val byId = item.matchedOrderIds.mapNotNull { ordersById[it] }
                                val byNo = item.matchedInvoices.mapNotNull { ordersByInvoiceNo[it.uppercase()] }
                                (byId + byNo).distinctBy { it.id }
                            }
                            PaymentAdviceCard(
                                item = item,
                                isReviewing = reviewingId == item.id,
                                linkedOrders = linkedOrders,
                                onMarkReviewed = { onMarkReviewed(item.id) },
                                onOpenOrderPdf = { order ->
                                    onOpenMatchedOrderPdf(
                                        order,
                                        if (order.hasIssuedInvoice) OfficialPdfType.INVOICE else OfficialPdfType.QUOTATION,
                                        defaultPdfLang,
                                    )
                                },
                            )
                        }
                    }
                }
            }
            cornerFlower(16.dp)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaymentAdviceCard(
    item: PaymentAdviceItem,
    isReviewing: Boolean,
    linkedOrders: List<OrderRecord>,
    onMarkReviewed: () -> Unit,
    onOpenOrderPdf: (OrderRecord) -> Unit,
) {
    val statusLabelRes = when (item.status.trim().lowercase()) {
        "needs_review" -> R.string.advice_status_needs_review
        "matched" -> R.string.advice_status_matched
        "reviewed" -> R.string.advice_status_reviewed
        else -> R.string.advice_status_received
    }

    WawasanSurfaceCard(modifier = Modifier.testTag("advice_card_${item.id}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            StatusWord(
                text = stringResource(id = statusLabelRes),
                tone = when {
                    item.isMatched -> StatusTone.GOOD
                    item.isUnreviewed -> StatusTone.WARNING
                    else -> StatusTone.QUIET
                },
            )
            Text(
                text = item.displayReceivedAt,
                style = MaterialTheme.typography.labelMedium,
                color = WawasanTheme.colors.textMuted,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = item.subject.ifBlank { stringResource(id = R.string.advice_no_subject) },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        if (item.from.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.from,
                style = MaterialTheme.typography.bodySmall,
                color = WawasanTheme.colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (item.excerpt.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = item.excerpt,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (item.reviewReason.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = MaterialTheme.shapes.small,
                color = WawasanTheme.colors.accentSoft,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(id = R.string.advice_reason_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = WawasanTheme.colors.accentSoftContent,
                    )
                    Text(
                        text = item.reviewReason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        if (item.matchedInvoices.isNotEmpty() || item.invoiceNumbers.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            val labelRes = if (item.matchedInvoices.isNotEmpty()) {
                R.string.advice_invoices_matched
            } else {
                R.string.advice_invoices_mentioned
            }
            Text(
                text = stringResource(id = labelRes),
                style = MaterialTheme.typography.labelSmall,
                color = WawasanTheme.colors.textMuted,
            )
            Spacer(modifier = Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val nums = if (item.matchedInvoices.isNotEmpty()) item.matchedInvoices else item.invoiceNumbers
                nums.forEach { invoiceNo ->
                    val matchingOrder = linkedOrders.firstOrNull {
                        it.issuedInvoiceNumber.equals(invoiceNo, ignoreCase = true) ||
                            it.storedInvoiceNumber.equals(invoiceNo, ignoreCase = true)
                    }
                    if (matchingOrder != null) {
                        Surface(
                            onClick = { onOpenOrderPdf(matchingOrder) },
                            shape = MaterialTheme.shapes.small,
                            color = WawasanTheme.colors.accentSoft,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PictureAsPdf,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = invoiceNo,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WawasanTheme.colors.accentSoftContent,
                                )
                            }
                        }
                    } else {
                        WawasanTag(text = invoiceNo, isMarked = item.matchedInvoices.contains(invoiceNo))
                    }
                }
            }
        }

        if (item.isUnreviewed) {
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = WawasanTheme.colors.border)
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onMarkReviewed,
                enabled = !isReviewing,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("advice_mark_reviewed_${item.id}"),
            ) {
                if (isReviewing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(modifier = Modifier.size(8.dp))
                Text(text = stringResource(id = R.string.advice_action_mark_reviewed))
            }
        }
    }
}
