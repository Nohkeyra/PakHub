package com.example.feature.debts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.EndsRow
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.SkeletonCards
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.flushStart
import com.example.core.designsystem.isEnglish
import com.example.core.shareText
import com.example.domain.billing.formatCents
import com.example.domain.model.CompanyDebt
import com.example.domain.model.LiveDataState
import com.example.domain.model.OrderRecord
import com.example.domain.model.UnpaidInvoice
import com.example.feature.more.ToolMessage
import com.example.feature.more.ToolScreen
import com.example.ui.theme.FigureSize
import com.example.ui.theme.WawasanTheme
import com.example.ui.theme.figure

private const val LATE_DAYS = 30

/** Who still owes the restaurant, the largest debt first. A company opens to its invoices. */
@Composable
fun DebtsScreen(
    ordersState: LiveDataState<List<OrderRecord>>,
    onOpenOrder: (OrderRecord) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    now: Long = remember { System.currentTimeMillis() },
) {
    val debts = remember(ordersState, now) { (ordersState as? LiveDataState.Ready)?.let { CompanyDebt.from(it.data, now) } }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    ToolScreen(
        title = stringResource(R.string.admin_home_unpaid),
        onBack = onBack,
        modifier = Modifier.testTag("debts"),
        subtitle = debts?.takeIf { it.isNotEmpty() }?.let { formatCents(it.sumOf(CompanyDebt::cents)) },
    ) {
        when (ordersState) {
            is LiveDataState.Loading -> item { SkeletonCards(3) }
            is LiveDataState.Error -> item { ErrorNotice(stringResource(R.string.documents_error_generic), onRetry = onRetry) }
            is LiveDataState.Ready -> {
                if (debts.isNullOrEmpty()) item { ToolMessage(stringResource(R.string.debts_empty)) }
                debts.orEmpty().forEach { debt ->
                    item(key = debt.company) {
                        DebtCard(debt, isOpen = open == debt.company, onToggle = { open = if (open == debt.company) null else debt.company }, onOpenOrder)
                    }
                }
            }
        }
    }
}

@Composable
private fun DebtCard(debt: CompanyDebt, isOpen: Boolean, onToggle: () -> Unit, onOpenOrder: (OrderRecord) -> Unit) {
    val context = LocalContext.current
    val statement = statementText(debt)
    WawasanSurfaceCard(onClick = onToggle, modifier = Modifier.testTag("debt_${debt.invoices.first().number}")) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            EndsRow {
                Text(debt.company, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(formatCents(debt.cents), style = figure(FigureSize.SMALL), color = MaterialTheme.colorScheme.onSurface)
            }
            val count = pluralStringResource(R.plurals.debts_invoices, debt.invoices.size, debt.invoices.size)
            Text(
                listOfNotNull(count, debt.oldestDays?.let { pluralStringResource(R.plurals.debts_days, it, it) }).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = if ((debt.oldestDays ?: 0) >= LATE_DAYS) MaterialTheme.colorScheme.error else WawasanTheme.colors.textMuted,
            )
            if (isOpen) {
                Column(Modifier.padding(top = 8.dp)) {
                    debt.invoices.forEach { invoice -> InvoiceRow(invoice) { onOpenOrder(invoice.first) } }
                    TextButton(onClick = { context.shareText(statement) }, modifier = Modifier.flushStart().testTag("debt_share")) {
                        Text(stringResource(R.string.debts_share))
                    }
                }
            }
        }
    }
}

@Composable
private fun InvoiceRow(invoice: UnpaidInvoice, onClick: () -> Unit) {
    EndsRow(Modifier.clickable(onClick = onClick).heightIn(min = 48.dp).padding(vertical = 8.dp).testTag("debt_invoice_${invoice.number}")) {
        Column(Modifier.weight(1f)) {
            Text(invoice.number, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            invoice.days?.let {
                Text(pluralStringResource(R.plurals.debts_days, it, it), style = MaterialTheme.typography.bodySmall, color = WawasanTheme.colors.textMuted)
            }
        }
        Text(formatCents(invoice.cents), style = figure(FigureSize.SMALL), color = MaterialTheme.colorScheme.onSurface)
    }
}

/** What the admin sends to the company. Plain words: the official papers come from the server. */
@Composable
private fun statementText(debt: CompanyDebt): String = buildString {
    append("*Restoran Wawasan*\n")
    append(stringResource(R.string.debts_statement, debt.company)).append("\n\n")
    debt.invoices.forEach { invoice ->
        val day = invoice.first.displayEventDate(isEnglish())
        append("${invoice.number} · $day · ${formatCents(invoice.cents)}\n")
    }
    append("\n*").append(stringResource(R.string.debts_total, formatCents(debt.cents))).append("*")
}
