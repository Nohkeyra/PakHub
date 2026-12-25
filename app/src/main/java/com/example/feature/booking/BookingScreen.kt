package com.example.feature.booking

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Animatable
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
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import com.example.R
import com.example.core.auth.EmailCodes
import com.example.core.designsystem.BusyMark
import com.example.core.designsystem.BatikClothFoot
import com.example.core.designsystem.BottomBar
import com.example.core.designsystem.Button
import com.example.core.designsystem.ConfirmDialog
import com.example.core.designsystem.ErrorNotice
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
import com.example.domain.booking.ServingStyle
import com.example.feature.auth.EmailCodeDialog
import com.example.feature.profile.SavedLocationActions
import com.example.ui.BookingActions
import com.example.ui.BookingConfirmation
import com.example.ui.BookingUiState
import com.example.ui.QuotationEmailStatus
import com.example.ui.theme.asCode
import com.example.ui.theme.WawasanTheme
import com.example.ui.theme.FigureSize
import com.example.ui.theme.figure

@Composable
fun BookingScreen(
    state: BookingUiState,
    actions: BookingActions,
    language: AppLanguage,
    onViewOrders: () -> Unit,
    modifier: Modifier = Modifier,
    savedLocations: SavedLocationActions? = null,
    isGuest: Boolean = false,
    /** The account that sends, to prove its address when the server asks for that. */
    emailCodes: EmailCodes? = null,
    accountEmail: String = "",
) {
    val english = language == AppLanguage.ENGLISH
    val confirmation = state.confirmation
    var isVerifying by rememberSaveable(state.needsVerifiedEmail) { mutableStateOf(state.needsVerifiedEmail) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 760.dp)) {
            when {
                confirmation != null -> BookingConfirmationContent(confirmation, actions::startNew, onViewOrders)
                state.hasUnconfirmedRequest -> UnconfirmedContent(state, actions, english, onViewOrders)
                else -> BookingWizard(state, actions, english, savedLocations, isGuest) { isVerifying = true }
            }
        }
        if (isVerifying && emailCodes != null && accountEmail.isNotBlank()) {
            EmailCodeDialog(
                codes = emailCodes,
                email = accountEmail,
                lang = if (english) "en" else "bm",
                onVerified = { isVerifying = false; actions.emailVerified() },
                onClose = { isVerifying = false },
                onSendLink = { isVerifying = false; actions.sendVerificationEmail() },
            )
        }
    }
}

@Composable
private fun BookingWizard(
    state: BookingUiState,
    actions: BookingActions,
    english: Boolean,
    savedLocations: SavedLocationActions?,
    isGuest: Boolean,
    onVerify: () -> Unit,
) {
    BackHandler(enabled = state.step > BookingUiState.FIRST_STEP && !state.isSubmitting, onBack = actions::back)

    /** The dish the preview opens on. */
    var previewed by rememberSaveable { mutableStateOf<String?>(null) }

    var opened by remember { mutableStateOf<MenuDish?>(null) }
    val flights = remember { DishFlights() }
    SharedTransitionLayout(Modifier.fillMaxSize().then(flights.page())) {
        Column(
            // The card of a dish covers the wizard, for a screen reader too.
            if (opened == null && previewed == null) Modifier.fillMaxSize() else Modifier.fillMaxSize().clearAndSetSemantics {},
        ) {
            StepHeader(state.step)
            WizardStep(state, actions, english, savedLocations, isGuest, onVerify, onPreview = { previewed = it.id }, flights, onOpenDish = { opened = it }) { dish ->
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
                DishPopUp(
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
        AnimatedVisibility(previewed != null, enter = fadeIn(tween(WawasanMotion.STANDARD)), exit = fadeOut(tween(WawasanMotion.STANDARD))) {
            val isChoosing = state.step == BookingUiState.MENU_STEP
            OrderPreview(state.draft, english, first = previewed, actions::toggleDish.takeIf { isChoosing }) { previewed = null }
        }
    }
}

private fun pictureKey(dish: MenuDish) = "picture-${dish.id}"

/** Back to the menu it goes faster than it came. */
private val GrowPicture = BoundsTransform { from, to ->
    tween(if (to.width > from.width) WawasanMotion.LARGE else WawasanMotion.STANDARD, easing = WawasanMotion.Emphasized)
}

@Composable
private fun WizardStep(
    state: BookingUiState,
    actions: BookingActions,
    english: Boolean,
    savedLocations: SavedLocationActions?,
    isGuest: Boolean,
    onVerify: () -> Unit,
    onPreview: (MenuDish) -> Unit,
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
                    (slideInHorizontally(slide) { side * it / 5 } + fadeIn(tween(WawasanMotion.QUICK)))
                        .togetherWith(slideOutHorizontally(slide) { -side * it / 8 } + fadeOut(tween(WawasanMotion.INSTANT)))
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
                    CompositionLocalProvider(LocalProblemOnStep provides ProblemOnStep(state.issues.keys.minOrNull(), state.problemCount)) {
                        Column(
                            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding),
                        ) {
                            when (step) {
                                BookingUiState.FIRST_STEP -> BookingEventStep(state.draft, state.issues, actions::edit)
                                BookingUiState.DETAILS_STEP -> BookingDetailsStep(
                                    draft = state.draft,
                                    issues = state.issues,
                                    locationSuggestions = state.locationSuggestions,
                                    isAddressMissing = state.isAddressMissing,
                                    english = english,
                                    onEdit = actions::edit,
                                    onSearchLocation = actions::searchLocation,
                                    onPickLocation = actions::pickLocation,
                                    onPickOnMap = actions::pickOnMap,
                                    savedLocations = savedLocations,
                                    onPickSaved = actions::pickSavedLocation,
                                    financeOffice = state.financeOffice,
                                )
                                else -> BookingSummary(state.draft, english, onEditStep = actions::goTo, onPreview = onPreview, invoiceTo = state.invoiceTo())
                            }
                        }
                    }
                }
            }
        }
        ActionBar(state, actions, english, onPreview, flights, isGuest, onVerify)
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
        verticalArrangement = Arrangement.spacedBy(16.dp),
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
    onPreview: (MenuDish) -> Unit,
    flights: DishFlights,
    isGuest: Boolean,
    onVerify: () -> Unit,
) {
    val isReview = state.step == BookingUiState.REVIEW_STEP
    val isMenu = state.step == BookingUiState.MENU_STEP
    BottomBar {
        // A problem with a field stands at that field, which scrolls into view; only the server's answer stands here.
        val error = state.submitError
        val summary = barSummary(state)
        if (error != null) {
            ErrorNotice(error.said ?: stringResource(error.text))
        } else if (summary.isNotBlank()) {
            Text(text = summary, style = MaterialTheme.typography.bodySmall, color = WawasanTheme.colors.textMuted)
        }
        if (state.needsVerifiedEmail) {
            if (state.verificationFailed) {
                ErrorNotice(stringResource(R.string.booking_verification_failed))
            }
            if (state.verificationSent) {
                Text(stringResource(R.string.profile_verification_sent), style = MaterialTheme.typography.bodySmall, color = WawasanTheme.colors.textMuted)
            }
            TextButton(modifier = Modifier.flushStart().testTag("booking_verify"), onClick = onVerify) {
                Text(stringResource(R.string.email_code_verify_action))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state.step > BookingUiState.FIRST_STEP) {
                RoundIconButton(
                    Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.booking_back), actions::back, enabled = !state.isSubmitting,
                )
            }
            if (isMenu) {
                ChosenPlates(state.draft.dishes, Modifier.weight(1f).then(flights.summary()))
                // While choosing, the newest dish is the interesting one.
                state.draft.dishes.lastOrNull()?.let { newest ->
                    RoundIconButton(
                        Icons.Outlined.Visibility,
                        stringResource(R.string.order_preview),
                        { onPreview(newest) },
                        Modifier.nodsOnLanding(flights).testTag("booking_preview"),
                    )
                }
                val next = stringResource(R.string.booking_next_details)
                Button(
                    onClick = actions::next,
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    modifier = Modifier.heightIn(min = 56.dp).semantics { contentDescription = next }.testTag("booking_primary"),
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
                            else -> if (isGuest) R.string.booking_sign_in_to_send else R.string.booking_submit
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
        val step = 24.dp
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
            RollingText("${dishes.size}", figure(FigureSize.MEDIUM), MaterialTheme.colorScheme.onSurface)
        }
    }
}

private val PLATE = 40.dp

@Composable
private fun barSummary(state: BookingUiState): String {
    val draft = state.draft
    return when (state.step) {
        BookingUiState.FIRST_STEP -> if (draft.meals.isEmpty()) {
            ""
        } else {
            listOf(mealsText(draft), "${draft.quantity} pax").joinToString(" · ")
        }
        BookingUiState.MENU_STEP -> when {
            draft.dishes.isNotEmpty() -> ""
            draft.servingStyle == ServingStyle.BUFFET -> stringResource(R.string.booking_menu_none_selected_buffet)
            else -> stringResource(R.string.booking_menu_none_selected)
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
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("booking_primary"),
    ) {
        if (isBusy) {
            BusyMark()
            Text(stringResource(R.string.booking_submitting), modifier = Modifier.padding(start = 12.dp))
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
        state.submitError?.let {
            ErrorNotice(it.said ?: stringResource(if (it.text == R.string.booking_submit_failed) R.string.booking_resend_failed else it.text))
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
        BookingSummary(state.draft, english, onEditStep = null, invoiceTo = state.invoiceTo())
        TextButton(modifier = Modifier.flushStart(), onClick = { confirmDiscard = true }, enabled = !state.isSubmitting) {
            Text(stringResource(R.string.booking_unconfirmed_edit))
        }
    }
    if (confirmDiscard) {
        ConfirmDialog(
            title = stringResource(R.string.booking_discard_title),
            body = stringResource(R.string.booking_discard_body),
            confirm = stringResource(R.string.booking_unconfirmed_edit),
            onConfirm = actions::discardUnconfirmed,
            onDismiss = { confirmDiscard = false },
            isDanger = true,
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
            stamp.animateTo(1f, WawasanMotion.celebrate())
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
            style = MaterialTheme.typography.titleLarge.asCode(),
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
