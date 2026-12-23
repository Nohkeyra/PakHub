package com.example.feature.booking

import com.example.domain.booking.MenuDish
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.BoundsTransform
import com.example.feature.profile.SavedLocationActions
import com.example.core.designsystem.FlowerWithThemeSwitch
import androidx.compose.foundation.layout.offset
import com.example.core.designsystem.flushStart
import com.example.core.designsystem.flushEnd
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import com.example.core.designsystem.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.example.core.designsystem.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.BatikClothFoot
import com.example.core.designsystem.WawasanMotion
import com.example.core.designsystem.gleam
import com.example.core.designsystem.openingRings
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.localization.AppLanguage
import com.example.domain.booking.BookingDraft
import com.example.domain.booking.BookingEventType
import com.example.domain.booking.DeliveryMethod
import com.example.domain.booking.ServingStyle
import com.example.domain.model.formatMalaysiaDate
import com.example.feature.boxpreview.BoxPreviewSheet
import com.example.feature.boxpreview.hasPreview
import com.example.ui.BookingActions
import com.example.ui.BookingConfirmation
import com.example.ui.BookingUiState
import com.example.ui.QuotationEmailStatus
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.WawasanTheme

@Composable
fun BookingScreen(
    state: BookingUiState,
    actions: BookingActions,
    language: AppLanguage,
    onViewOrders: () -> Unit,
    modifier: Modifier = Modifier,
    savedLocations: SavedLocationActions? = null,
) {
    val english = language == AppLanguage.ENGLISH
    val confirmation = state.confirmation

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 760.dp)) {
            when {
                confirmation != null -> BookingConfirmationContent(confirmation, actions::startNew, onViewOrders)
                state.hasUnconfirmedRequest -> UnconfirmedContent(state, actions, english, onViewOrders)
                else -> BookingWizard(state, actions, english, savedLocations)
            }
        }
    }
}

@Composable
private fun BookingWizard(
    state: BookingUiState,
    actions: BookingActions,
    english: Boolean,
    savedLocations: SavedLocationActions?,
) {
    BackHandler(enabled = state.step > BookingUiState.FIRST_STEP && !state.isSubmitting, onBack = actions::back)

    var isPreviewOpen by rememberSaveable { mutableStateOf(false) }
    val openPreview = { isPreviewOpen = true }.takeIf { hasPreview(state.draft) }
    if (isPreviewOpen) {
        BoxPreviewSheet(
            draft = state.draft,
            english = english,
            // While choosing, the newest dish is the interesting one.
            startWithLast = state.step == BookingUiState.MENU_STEP,
            onDismiss = { isPreviewOpen = false },
        )
    }

    var opened by remember { mutableStateOf<MenuDish?>(null) }
    val flights = remember { DishFlights() }
    SharedTransitionLayout(Modifier.fillMaxSize().then(flights.page())) {
        Column(
            // The page of a dish covers the wizard, for a screen reader too.
            if (opened == null) Modifier.fillMaxSize() else Modifier.fillMaxSize().clearAndSetSemantics {},
        ) {
            StepHeader(state.step)
            WizardStep(state, actions, english, savedLocations, openPreview, flights, onOpenDish = { opened = it }) { dish ->
                flights.picture(dish).sharedElementWithCallerManagedVisibility(
                    sharedContentState = rememberSharedContentState(pictureKey(dish)),
                    visible = opened?.id != dish.id,
                    boundsTransform = GrowPicture,
                )
            }
        }
        DishesInTheAir(flights)
        AnimatedContent(
            targetState = opened,
            transitionSpec = { fadeIn(tween(WawasanMotion.STANDARD)) togetherWith fadeOut(tween(WawasanMotion.STANDARD)) using null },
            label = "dish",
        ) { dish ->
            if (dish != null) {
                DishPage(
                    dish = dish,
                    english = english,
                    isChosen = state.draft.dishes.any { it.id == dish.id },
                    onToggle = { actions.toggleDish(dish) },
                    onClose = { opened = null },
                    pictureModifier = Modifier.sharedElement(
                        sharedContentState = rememberSharedContentState(pictureKey(dish)),
                        animatedVisibilityScope = this,
                        boundsTransform = GrowPicture,
                    ),
                )
            }
        }
    }
}

private fun pictureKey(dish: MenuDish) = "picture-${dish.id}"

private val GrowPicture = BoundsTransform { _, _ -> tween(380, easing = WawasanMotion.Emphasized) }

@Composable
private fun WizardStep(
    state: BookingUiState,
    actions: BookingActions,
    english: Boolean,
    savedLocations: SavedLocationActions?,
    openPreview: (() -> Unit)?,
    flights: DishFlights,
    onOpenDish: (MenuDish) -> Unit,
    pictureModifier: @Composable (MenuDish) -> Modifier,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f)) {
            val padding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp)
            AnimatedContent(
                targetState = state.step,
                transitionSpec = {
                    val side = if (targetState > initialState) 1 else -1
                    val slide = tween<IntOffset>(WawasanMotion.STANDARD, easing = WawasanMotion.Emphasized)
                    (slideInHorizontally(slide) { side * it / 5 } + fadeIn(tween(220)))
                        .togetherWith(slideOutHorizontally(slide) { -side * it / 8 } + fadeOut(tween(120)))
                },
                label = "step",
            ) { step ->
                if (step == BookingUiState.MENU_STEP) {
                    BookingMenuStep(
                        draft = state.draft,
                        menu = state.menu,
                        isMenuLoading = state.isMenuLoading,
                        isMenuFallback = state.isMenuFallback,
                        english = english,
                        onToggleDish = { dish ->
                            if (state.draft.dishes.none { it.id == dish.id }) flights.launch(dish)
                            actions.toggleDish(dish)
                        },
                        onEdit = actions::edit,
                        onRetryMenu = actions::retryMenu,
                        contentPadding = padding,
                        onOpenDish = onOpenDish,
                        pictureModifier = pictureModifier,
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding),
                    ) {
                        when (step) {
                            BookingUiState.FIRST_STEP -> BookingEventStep(state.draft, state.issues, actions::edit)
                            BookingUiState.DETAILS_STEP -> BookingDetailsStep(
                                draft = state.draft,
                                issues = state.issues,
                                locationSuggestions = state.locationSuggestions,
                                english = english,
                                onEdit = actions::edit,
                                onSearchLocation = actions::searchLocation,
                                onPickLocation = actions::pickLocation,
                                onPickOnMap = actions::pickOnMap,
                                savedLocations = savedLocations,
                                onPickSaved = actions::pickSavedLocation,
                            )
                            else -> BookingSummary(state.draft, english, onEditStep = actions::goTo, onPreview = openPreview)
                        }
                    }
                }
            }
        }
        ActionBar(state, actions, english, openPreview, flights)
    }
}

@Composable
private fun StepHeader(step: Int) {
    val title = when (step) {
        BookingUiState.FIRST_STEP -> R.string.booking_step_event
        BookingUiState.MENU_STEP -> R.string.booking_step_menu
        BookingUiState.DETAILS_STEP -> R.string.booking_step_details
        else -> R.string.booking_step_review
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (index in BookingUiState.FIRST_STEP..BookingUiState.REVIEW_STEP) {
                val filled by animateFloatAsState(if (index <= step) 1f else 0f, tween(WawasanMotion.STANDARD), label = "bar")
                val gold = MaterialTheme.colorScheme.primary
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(WawasanTheme.colors.border)
                        .drawBehind { drawRect(gold, size = Size(size.width * filled, size.height)) },
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.booking_step_count, step, BookingUiState.REVIEW_STEP),
                    style = MaterialTheme.typography.bodySmall,
                    color = WawasanTheme.colors.textMuted,
                )
                Text(
                    text = stringResource(title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() }.testTag("booking_step_$step"),
                )
            }
            // The stem runs off the edge of the screen.
            FlowerWithThemeSwitch(margin = 20.dp, modifier = Modifier.offset(x = 20.dp))
        }
    }
}

@Composable
private fun ActionBar(
    state: BookingUiState,
    actions: BookingActions,
    english: Boolean,
    onPreview: (() -> Unit)?,
    flights: DishFlights,
) {
    val isReview = state.step == BookingUiState.REVIEW_STEP
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column {
            HorizontalDivider(color = WawasanTheme.colors.border)
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // The field itself may be scrolled away, so the first problem also shows here.
                val error = state.submitError ?: state.issues.values.firstOrNull()?.let { issueMessage(it) }
                val summary = barSummary(state)
                if (error != null) {
                    Text(
                        text = error.ifBlank { stringResource(R.string.booking_submit_failed) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (summary.isNotBlank()) {
                    Row(modifier = flights.summary(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = WawasanTheme.colors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (state.step == BookingUiState.MENU_STEP && onPreview != null) {
                            TextButton(
                                onClick = onPreview,
                                modifier = Modifier.flushEnd().nodsOnLanding(flights).testTag("booking_preview"),
                            ) {
                                Text(stringResource(R.string.box_preview_open))
                            }
                        }
                    }
                }
                if (state.needsVerifiedEmail) {
                    if (state.verificationFailed) {
                        Text(
                            stringResource(R.string.booking_verification_failed),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    TextButton(modifier = Modifier.flushStart(), onClick = actions::sendVerificationEmail, enabled = !state.verificationSent) {
                        Text(
                            stringResource(
                                if (state.verificationSent) {
                                    R.string.profile_verification_sent
                                } else {
                                    R.string.profile_send_verification
                                },
                            ),
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (state.step > BookingUiState.FIRST_STEP) {
                        OutlinedIconButton(
                            onClick = actions::back,
                            enabled = !state.isSubmitting,
                            modifier = Modifier.size(52.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.booking_back))
                        }
                    }
                    PrimaryButton(
                        text = stringResource(
                            when (state.step) {
                                BookingUiState.FIRST_STEP -> R.string.booking_next_menu
                                BookingUiState.MENU_STEP -> R.string.booking_next_details
                                BookingUiState.DETAILS_STEP -> R.string.booking_next_review
                                else -> R.string.booking_submit
                            },
                        ),
                        isBusy = state.isSubmitting,
                        onClick = { if (isReview) actions.submit(if (english) "en" else "bm") else actions.next() },
                    )
                }
            }
        }
    }
}

@Composable
private fun barSummary(state: BookingUiState): String {
    val draft = state.draft
    return when (state.step) {
        BookingUiState.FIRST_STEP -> if (draft.meals.isEmpty()) {
            ""
        } else {
            listOf(mealsText(draft), "${draft.quantity} pax").joinToString(" · ")
        }
        BookingUiState.MENU_STEP -> if (draft.dishes.isEmpty()) {
            stringResource(R.string.booking_menu_none_selected)
        } else {
            pluralStringResource(R.plurals.booking_menu_selected, draft.dishes.size, draft.dishes.size)
        }
        BookingUiState.REVIEW_STEP -> stringResource(R.string.booking_price_note)
        else -> ""
    }
}

@Composable
private fun PrimaryButton(text: String, onClick: () -> Unit, isBusy: Boolean = false) {
    Button(
        onClick = onClick,
        enabled = !isBusy,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("booking_primary"),
        shape = MaterialTheme.shapes.medium,
    ) {
        if (isBusy) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(stringResource(R.string.booking_submitting), modifier = Modifier.padding(start = 10.dp))
        } else {
            Text(text)
        }
    }
}

@Composable
private fun mealsText(draft: BookingDraft): String =
    draft.meals.map { stringResource(it.labelRes()) }.joinToString(", ")

@Composable
private fun BookingSummary(
    draft: BookingDraft,
    english: Boolean,
    onEditStep: ((Int) -> Unit)?,
    onPreview: (() -> Unit)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SummaryCard(
            title = stringResource(R.string.booking_summary_event),
            onEdit = onEditStep?.let { { it(BookingUiState.FIRST_STEP) } },
            rows = listOf(
                stringResource(R.string.booking_event_type) to stringResource(
                    if (draft.eventType == BookingEventType.OFFICE) {
                        R.string.booking_event_office
                    } else {
                        R.string.booking_event_private
                    },
                ),
                stringResource(R.string.booking_meals) to draft.meals.map { meal ->
                    val label = stringResource(meal.labelRes())
                    if (draft.usesPaxByMeal) "$label (${draft.paxFor(meal)} pax)" else label
                }.joinToString(", "),
                stringResource(R.string.booking_pax) to "${draft.quantity} pax",
                stringResource(R.string.booking_serving_style) to stringResource(
                    if (draft.servingStyle == ServingStyle.BUFFET) {
                        R.string.booking_style_buffet
                    } else {
                        R.string.booking_style_box
                    },
                ),
            ),
        )
        SummaryCard(
            title = stringResource(R.string.booking_summary_menu),
            onEdit = onEditStep?.let { { it(BookingUiState.MENU_STEP) } },
            rows = draft.dishes.groupBy { it.category }.map { (category, dishes) ->
                categoryLabel(category) to dishes.joinToString(", ") { it.name(english) }
            } + listOfNotNull(
                draft.customMenu.takeIf { it.isNotBlank() }?.let { stringResource(R.string.booking_menu_custom) to it },
            ),
        )
        if (onPreview != null) {
            OutlinedButton(
                onClick = onPreview,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("booking_preview"),
                shape = MaterialTheme.shapes.medium,
            ) { Text(stringResource(R.string.box_preview_open)) }
        }
        SummaryCard(
            title = stringResource(R.string.booking_step_details),
            onEdit = onEditStep?.let { { it(BookingUiState.DETAILS_STEP) } },
            rows = listOf(
                stringResource(R.string.booking_when) to
                    "${formatMalaysiaDate(draft.date, null)}, ${formatTime(draft.time)}",
                stringResource(
                    if (draft.delivery == DeliveryMethod.DELIVERY) R.string.booking_delivery else R.string.booking_pickup,
                ) to listOf(draft.location, draft.locationDetails).filter { it.isNotBlank() }.joinToString("\n"),
                stringResource(R.string.booking_company) to
                    if (draft.eventType == BookingEventType.OFFICE) draft.company else "",
                stringResource(R.string.booking_department) to
                    if (draft.eventType == BookingEventType.OFFICE) draft.department else "",
                stringResource(R.string.booking_billing_address) to
                    if (draft.eventType == BookingEventType.OFFICE) draft.billingAddress else "",
                stringResource(R.string.booking_contact_section) to
                    listOf(draft.name, draft.phone, draft.email).filter { it.isNotBlank() }.joinToString("\n"),
                stringResource(R.string.booking_notes) to draft.notes,
            ),
        )
    }
}

@Composable
private fun SummaryCard(title: String, rows: List<Pair<String, String>>, onEdit: (() -> Unit)?) {
    // The button is taller than the title, so the card gives that height back.
    val top = if (onEdit == null) 16.dp else 4.dp
    WawasanSurfaceCard(contentPadding = PaddingValues(start = 16.dp, top = top, end = 16.dp, bottom = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (onEdit != null) TextButton(modifier = Modifier.flushEnd(), onClick = onEdit) { Text(stringResource(R.string.booking_edit)) }
        }
        rows.filter { it.second.isNotBlank() }.forEachIndexed { index, (label, value) ->
            Column(modifier = Modifier.padding(top = if (index == 0 && onEdit != null) 0.dp else 8.dp)) {
                Text(label, style = MaterialTheme.typography.bodySmall, color = WawasanTheme.colors.textMuted)
                Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

/** The answer to a sent order never arrived. Only repeating the same request is safe. */
@Composable
private fun UnconfirmedContent(
    state: BookingUiState,
    actions: BookingActions,
    english: Boolean,
    onViewOrders: () -> Unit,
) {
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.booking_unconfirmed_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.testTag("booking_unconfirmed"),
        )
        Text(
            text = stringResource(R.string.booking_unconfirmed_body),
            style = MaterialTheme.typography.bodyMedium,
            color = WawasanTheme.colors.textMuted,
        )
        state.submitError?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        PrimaryButton(
            text = stringResource(R.string.booking_unconfirmed_retry),
            isBusy = state.isSubmitting,
            onClick = { actions.submit(if (english) "en" else "bm") },
        )
        OutlinedButton(
            onClick = onViewOrders,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = MaterialTheme.shapes.medium,
        ) { Text(stringResource(R.string.booking_view_orders)) }
        BookingSummary(state.draft, english, onEditStep = null)
        TextButton(modifier = Modifier.flushStart(), onClick = { confirmDiscard = true }, enabled = !state.isSubmitting) {
            Text(stringResource(R.string.booking_unconfirmed_edit))
        }
    }
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(stringResource(R.string.booking_discard_title)) },
            text = { Text(stringResource(R.string.booking_discard_body)) },
            confirmButton = {
                TextButton(onClick = { confirmDiscard = false; actions.discardUnconfirmed() }) {
                    Text(stringResource(R.string.booking_unconfirmed_edit))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) { Text(stringResource(R.string.booking_picker_cancel)) }
            },
        )
    }
}

@Composable
private fun BookingConfirmationContent(
    confirmation: BookingConfirmation,
    onStartNew: () -> Unit,
    onViewOrders: () -> Unit,
) = BoxWithConstraints(Modifier.fillMaxSize()) {
    if (maxHeight >= 600.dp) BatikClothFoot(Modifier.align(Alignment.BottomCenter).height(maxHeight * 0.33f))
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val haptics = LocalHapticFeedback.current
        val stamp = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            stamp.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow))
        }
        Box(modifier = Modifier.openingRings(), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .graphicsLayer { scaleX = stamp.value; scaleY = stamp.value }
                    .size(80.dp)
                    .background(WawasanTheme.colors.accentFill, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = WawasanTheme.colors.onAccentFill,
                    modifier = Modifier.size(44.dp),
                )
            }
        }
        Text(
            text = stringResource(R.string.booking_done_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Text(
            text = confirmation.reference,
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            modifier = Modifier.gleam(isPlaying = true, delayMillis = 500).testTag("booking_reference"),
        )
        Text(
            text = stringResource(R.string.booking_done_body),
            style = MaterialTheme.typography.bodyMedium,
            color = WawasanTheme.colors.textMuted,
            textAlign = TextAlign.Center,
        )
        Text(
            text = when (confirmation.emailStatus) {
                QuotationEmailStatus.SENDING -> stringResource(R.string.booking_email_sending)
                QuotationEmailStatus.SENT -> if (confirmation.emailedTo.isBlank()) {
                    stringResource(R.string.booking_email_sent)
                } else {
                    stringResource(R.string.booking_email_sent_to, confirmation.emailedTo)
                }
                QuotationEmailStatus.FAILED -> stringResource(R.string.booking_email_failed)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        PrimaryButton(text = stringResource(R.string.booking_view_orders), onClick = onViewOrders)
        OutlinedButton(
            onClick = onStartNew,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            shape = MaterialTheme.shapes.medium,
        ) { Text(stringResource(R.string.booking_start_new)) }
    }
}
