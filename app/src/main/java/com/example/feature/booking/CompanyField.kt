package com.example.feature.booking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.booking.BookingIssue
import com.example.domain.booking.PetronasCompanies
import com.example.domain.booking.SAVED_COMPANIES
import com.example.ui.theme.WawasanTheme

private const val MOST_SUGGESTIONS = 5

/**
 * A company, typed or chosen from the restaurant's own list and that of PETRONAS. A PETRONAS code
 * belongs to one exact legal name, so a name that only looks like one is asked about, not changed.
 */
@Composable
fun CompanyField(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    issue: BookingIssue? = null,
    /** The legal name chosen in place of what was typed. */
    onConfirm: (String) -> Unit = onChange,
) {
    var focused by remember { mutableStateOf(false) }
    val exact = remember(value) { PetronasCompanies.named(value) }
    val matches = remember(value) {
        val saved = SAVED_COMPANIES.filter { it.contains(value.trim(), ignoreCase = true) }
            .map { Triple(it, it.substringBefore(", "), it.substringAfter(", ", "")) }
        val petronas = PetronasCompanies.search(value).map { Triple(it.name, it.name, "PETRONAS ${it.code}") }
        (saved + petronas).take(MOST_SUGGESTIONS)
    }
    val candidates = remember(value) { PetronasCompanies.candidates(value) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BookingTextField(
            value = value,
            onValueChange = onChange,
            label = stringResource(R.string.booking_company),
            placeholder = stringResource(R.string.booking_company_hint),
            issue = issue,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.onFocusChanged { focused = it.isFocused }.testTag("booking_company"),
        )
        val isChoosing = focused && matches.isNotEmpty() && matches.none { it.first == value }
        when {
            exact != null -> Text(
                stringResource(R.string.company_petronas_code, exact.code),
                style = MaterialTheme.typography.bodySmall,
                color = WawasanTheme.colors.statusSuccess,
                modifier = Modifier.testTag("company_code"),
            )
            isChoosing -> SuggestionList(matches.map { it.second to it.third }, onPick = { onChange(matches[it].first) })
            candidates.isNotEmpty() -> {
                Text(
                    stringResource(R.string.company_petronas_question),
                    style = MaterialTheme.typography.bodySmall,
                    color = WawasanTheme.colors.textMuted,
                )
                SuggestionList(
                    candidates.map { it.name to "PETRONAS ${it.code}" },
                    onPick = { onConfirm(PetronasCompanies.confirm(value, candidates[it])) },
                    modifier = Modifier.testTag("company_candidates"),
                )
            }
        }
    }
}
