package com.example.feature.booking

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.designsystem.BatikClothFoot
import com.example.core.designsystem.BottomBar
import com.example.core.designsystem.Button
import com.example.core.designsystem.PageHeader
import com.example.core.designsystem.RollingText
import com.example.core.designsystem.RoundIconButton
import com.example.core.designsystem.SoftButton
import com.example.core.designsystem.StepsBar
import com.example.core.designsystem.WawasanMotion
import com.example.core.designsystem.flushStart
import com.example.core.designsystem.gleam
import com.example.core.designsystem.openingRings
import com.example.core.localization.AppLanguage
import com.example.domain.booking.BookingDraft
import com.example.domain.booking.MenuDish
import com.example.feature.boxpreview.BoxPreviewSheet
import com.example.feature.boxpreview.hasPreview
import com.example.feature.profile.SavedLocationActions
import com.example.ui.BookingActions
import com.example.ui.BookingConfirmation
import com.example.ui.BookingUiState
import com.example.ui.QuotationEmailStatus
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.WawasanTheme
import com.example.ui.theme.figure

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
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        StepsBar(BookingUiState.REVIEW_STEP, step)
        PageHeader(
            title = stringResource(title),
            subtitle = stringResource(R.string.booking_step_count, step, BookingUiState.REVIEW_STEP),
            titleModifier = Modifier.testTag("booking_step_$step"),
        )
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
    val isMenu = state.step == BookingUiState.MENU_STEP
    BottomBar {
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
            Text(text = summary, style = MaterialTheme.typography.bodySmall, color = WawasanTheme.colors.textMuted)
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
                        if (state.verificationSent) R.string.profile_verification_sent else R.string.profile_send_verification,
                    ),
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (state.step > BookingUiState.FIRST_STEP) {
                RoundIconButton(
                    Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.booking_back), actions::back, enabled = !state.isSubmitting,
                )
            }
            if (isMenu) {
                ChosenPlates(state.draft.dishes, Modifier.weight(1f).then(flights.summary()))
                if (onPreview != null) {
                    RoundIconButton(
                        Icons.Outlined.ViewInAr,
                        stringResource(R.string.box_preview_open),
                        onPreview,
                        Modifier.nodsOnLanding(flights).testTag("booking_preview"),
                    )
                }
                val next = stringResource(R.string.booking_next_details)
                Button(
                    onClick = actions::next,
                    contentPadding = PaddingValues(horizontal = 22.dp),
                    modifier = Modifier.heightIn(min = 54.dp).semantics { contentDescription = next }.testTag("booking_primary"),
                ) {
                    Text(stringResource(R.string.booking_next_details_short))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, Modifier.padding(start = 8.dp).size(20.dp))
                }
            } else {
                PrimaryButton(
                    text = stringResource(
                        when (state.step) {
                            BookingUiState.FIRST_STEP -> R.string.booking_next_menu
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

/** The dishes chosen so far as a small stack, with their number. */
@Composable
private fun ChosenPlates(dishes: List<MenuDish>, modifier: Modifier) {
    val label = if (dishes.isEmpty()) "" else pluralStringResource(R.plurals.booking_menu_selected, dishes.size, dishes.size)
    BoxWithConstraints(modifier.height(48.dp), contentAlignment = Alignment.CenterStart) {
        if (dishes.isEmpty()) return@BoxWithConstraints
        val step = 22.dp
        val fitting = (((maxWidth - PLATE - 36.dp) / step).toInt() + 1).coerceIn(1, 3)
        Row(
            modifier = Modifier.clearAndSetSemantics { contentDescription = label },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box {
                dishes.takeLast(fitting).forEachIndexed { index, dish ->
                    DishPicture(dish.image, dish.category, Modifier.offset(x = step * index).size(PLATE))
                }
                Spacer(Modifier.size(PLATE + step * (minOf(fitting, dishes.size) - 1), PLATE))
            }
            RollingText("${dishes.size}", figure(22.sp), MaterialTheme.colorScheme.onSurface)
        }
    }
}

private val PLATE = 42.dp

@Composable
private fun barSummary(state: BookingUiState): String {
    val draft = state.draft
    return when (state.step) {
        BookingUiState.FIRST_STEP -> if (draft.meals.isEmpty()) {
            ""
        } else {
            listOf(mealsText(draft), "${draft.quantity} pax").joinToString(" · ")
        }
        BookingUiState.MENU_STEP -> if (draft.dishes.isEmpty()) stringResource(R.string.booking_menu_none_selected) else ""
        BookingUiState.REVIEW_STEP -> stringResource(R.string.booking_price_note)
        else -> ""
    }
}

@Composable
private fun PrimaryButton(text: String, onClick: () -> Unit, isBusy: Boolean = false) {
    Button(
        onClick = onClick,
        enabled = !isBusy,
        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).testTag("booking_primary"),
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
        SoftButton(
            onClick = onViewOrders,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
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
        SoftButton(
            onClick = onStartNew,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) { Text(stringResource(R.string.booking_start_new)) }
    }
}
