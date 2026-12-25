package com.example.feature.booking

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.WawasanField
import com.example.core.designsystem.announced
import com.example.domain.billing.FinanceAnswer
import com.example.domain.billing.FinanceEmail
import com.example.domain.booking.BookingField
import com.example.domain.booking.BookingIssue
import com.example.domain.booking.BookingMeal
import com.example.domain.booking.BookingPolicy
import com.example.ui.theme.WawasanLit
import com.example.ui.theme.WawasanLitLine
import com.example.ui.theme.WawasanTheme

/** The first problem on a step; [count] grows each time "next" is pressed without it being solved. */
class ProblemOnStep(val field: BookingField? = null, val count: Int = 0)

val LocalProblemOnStep = compositionLocalOf { ProblemOnStep() }

/** Scrolls this part of the form into view when [field] holds the customer up. */
@Composable
fun Modifier.showsProblemOf(field: BookingField): Modifier {
    val problem = LocalProblemOnStep.current
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(problem.count) { if (problem.count > 0 && problem.field == field) requester.bringIntoView() }
    return bringIntoViewRequester(requester)
}

@Composable
fun FormSection(
    title: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    issue: BookingIssue? = null,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
            if (hint != null) {
                Text(hint, style = MaterialTheme.typography.bodySmall, color = WawasanTheme.colors.textMuted)
            }
        }
        content()
        if (issue != null) IssueText(issue)
    }
}

@Composable
fun IssueText(issue: BookingIssue) {
    Text(
        text = issueMessage(issue),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.announced(),
    )
}

/** One selectable tile. [multiple] switches it from a radio button to a checkbox for TalkBack. */
@Composable
fun ChoiceTile(
    title: String,
    description: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    multiple: Boolean = false,
) {
    val interaction = if (multiple) {
        Modifier.toggleable(value = selected, role = Role.Checkbox, onValueChange = { onClick() })
    } else {
        Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
    }
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = if (selected) WawasanTheme.colors.accentSoft else MaterialTheme.colorScheme.surface,
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Column(
            modifier = interaction
                .heightIn(min = 88.dp)
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else WawasanTheme.colors.textMuted,
                modifier = Modifier.size(24.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) WawasanTheme.colors.accentSoftContent else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) WawasanTheme.colors.accentSoftContent else WawasanTheme.colors.textMuted,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun BookingTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    issue: BookingIssue? = null,
    maxLength: Int = 200,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    WawasanField(
        value = value,
        onValueChange = { onValueChange(it.take(maxLength)) },
        modifier = modifier.fillMaxWidth(),
        label = label,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        problem = issue?.let { issueMessage(it) },
        minLines = minLines,
        keyboardOptions = keyboardOptions,
    )
}

/**
 * The finance office of the customer's department, with its answer in the same box, a box like any
 * other: only the tick beside "Disahkan" is lit. The same box in the booking and in the profile.
 * Without [onValueChange] it only shows the saved address.
 */
@Composable
fun FinanceEmailField(
    value: String,
    answer: FinanceAnswer,
    modifier: Modifier = Modifier,
    onValueChange: ((String) -> Unit)? = null,
    issue: BookingIssue? = null,
) = WawasanField(
    value = value,
    onValueChange = { if (onValueChange != null && it.length <= FinanceEmail.MAX_LENGTH) onValueChange(it) },
    modifier = modifier.fillMaxWidth(),
    label = stringResource(if (onValueChange == null) R.string.booking_finance_email_saved else R.string.booking_finance_email),
    trailingIcon = answer.mark()?.let { { FinanceMark(it, Modifier.padding(end = 16.dp)) } },
    hint = stringResource(
        when (answer) {
            FinanceAnswer.NONE -> R.string.finance_hint_none
            FinanceAnswer.ACCEPTED -> R.string.finance_hint_accepted
            FinanceAnswer.WAITING, FinanceAnswer.UNANSWERED -> R.string.finance_hint_waiting
            FinanceAnswer.DECLINED -> R.string.finance_hint_declined
        },
    ),
    problem = issue?.let { issueMessage(it) },
    isReadOnly = onValueChange == null,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
)

private class Mark(val icon: ImageVector, val word: Int, val isGood: Boolean = false, val isBad: Boolean = false)

private fun FinanceAnswer.mark(): Mark? = when (this) {
    FinanceAnswer.NONE -> null
    FinanceAnswer.ACCEPTED -> Mark(Icons.Outlined.Verified, R.string.finance_accepted, isGood = true)
    FinanceAnswer.WAITING -> Mark(Icons.Outlined.Schedule, R.string.finance_waiting)
    FinanceAnswer.UNANSWERED -> Mark(Icons.Outlined.Schedule, R.string.finance_unanswered)
    FinanceAnswer.DECLINED -> Mark(Icons.Outlined.Block, R.string.finance_declined, isBad = true)
}

@Composable
private fun FinanceMark(mark: Mark, modifier: Modifier = Modifier) {
    val colour = when {
        mark.isGood -> WawasanTheme.colors.statusSuccess
        mark.isBad -> MaterialTheme.colorScheme.error
        else -> WawasanTheme.colors.textMuted
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (mark.isGood) LitTick() else Icon(mark.icon, contentDescription = null, tint = colour, modifier = Modifier.size(20.dp))
        Text(stringResource(mark.word), style = MaterialTheme.typography.labelLarge, color = colour)
    }
}

/** Fluorescent green with its own soft light. The dark line keeps it clear on a pale field. */
@Composable
private fun LitTick() = Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier.size(20.dp).drawBehind {
        val light = size.minDimension * 0.9f
        drawCircle(Brush.radialGradient(0.4f to WawasanLit.copy(alpha = 0.6f), 0.7f to WawasanLit.copy(alpha = 0.2f), 1f to Color.Transparent, center = center, radius = light), light)
        // Seen through the tick that is cut out of the icon.
        drawCircle(WawasanLitLine, size.minDimension * 0.3f)
    },
) {
    Icon(Icons.Filled.Verified, contentDescription = null, tint = WawasanLitLine, modifier = Modifier.size(20.dp))
    Icon(Icons.Filled.Verified, contentDescription = null, tint = WawasanLit, modifier = Modifier.size(16.dp))
}

/** The small "Disahkan" beside an address the office accepted, in the admin's order. */
@Composable
fun FinanceAccepted(modifier: Modifier = Modifier) = FinanceMark(Mark(Icons.Outlined.Verified, R.string.finance_accepted, isGood = true), modifier)

/** Suggestions directly under a text field, so the keyboard stays open. */
@Composable
fun SuggestionList(items: List<Pair<String, String>>, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    if (items.isEmpty()) return
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = WawasanTheme.colors.surfaceElevated,
    ) {
        Column {
            items.forEachIndexed { index, (title, subtitle) ->
                if (index > 0) HorizontalDivider(color = WawasanTheme.colors.border)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPick(index) }
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = WawasanTheme.colors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@StringRes
fun BookingMeal.labelRes(): Int = when (this) {
    BookingMeal.BREAKFAST -> R.string.booking_meal_breakfast
    BookingMeal.LUNCH -> R.string.booking_meal_lunch
    BookingMeal.HI_TEA -> R.string.booking_meal_hi_tea
}

@Composable
fun issueMessage(issue: BookingIssue): String = when (issue) {
    BookingIssue.EVENT_TYPE_REQUIRED -> stringResource(R.string.booking_issue_event_type)
    BookingIssue.MEAL_REQUIRED -> stringResource(R.string.booking_issue_meal)
    BookingIssue.PAX_REQUIRED -> stringResource(R.string.booking_issue_pax)
    BookingIssue.PAX_TOO_MANY -> stringResource(R.string.booking_issue_pax_max, BookingPolicy.MAX_PAX)
    BookingIssue.BUFFET_MINIMUM -> stringResource(R.string.booking_issue_buffet, BookingPolicy.MIN_BUFFET_PAX)
    BookingIssue.COMPANY_REQUIRED -> stringResource(R.string.booking_issue_company)
    BookingIssue.NAME_REQUIRED -> stringResource(R.string.booking_issue_name)
    BookingIssue.PHONE_INVALID -> stringResource(R.string.booking_issue_phone)
    BookingIssue.FINANCE_EMAIL_INVALID -> stringResource(R.string.booking_issue_finance_email)
    BookingIssue.EMAIL_INVALID -> stringResource(R.string.booking_issue_email)
    BookingIssue.DATE_REQUIRED -> stringResource(R.string.booking_issue_date)
    BookingIssue.DATE_TOO_FAR -> stringResource(R.string.booking_issue_date_far)
    BookingIssue.RESTRICTED_DAY_MINIMUM -> {
        stringResource(R.string.booking_issue_restricted_day, BookingPolicy.MIN_RESTRICTED_DAY_PAX)
    }
    BookingIssue.TIME_INVALID -> stringResource(R.string.booking_issue_time)
    BookingIssue.TIME_PAST -> stringResource(R.string.booking_issue_time_past)
    BookingIssue.TIME_NOTICE -> stringResource(
        R.string.booking_issue_notice,
        BookingPolicy.ADVANCE_BOOKING_PAX,
        BookingPolicy.ADVANCE_BOOKING_HOURS,
    )
    BookingIssue.LOCATION_REQUIRED -> stringResource(R.string.booking_issue_location)
}
