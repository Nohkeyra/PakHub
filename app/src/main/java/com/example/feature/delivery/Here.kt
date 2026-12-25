package com.example.feature.delivery

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.data.repository.MapPoint
import kotlinx.coroutines.launch

internal enum class HereProblem { NOT_ALLOWED, SWITCHED_OFF, NOT_FOUND }

internal class Here(val context: Context, val find: () -> Unit, val isBusy: Boolean, val problem: HereProblem?)

/**
 * Asks for the permission when it is needed, then for the place. Closing the map stops the search.
 * With [isQuietStart] a phone that already may say where it is does so when the map opens, and keeps silent if it cannot.
 */
@Composable
internal fun rememberHere(
    findPlace: suspend (Context) -> CurrentPlace.Answer,
    isQuietStart: Boolean,
    onFound: (point: MapPoint, isAsked: Boolean) -> Unit,
): Here {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val show by rememberUpdatedState(onFound)
    var isBusy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<HereProblem?>(null) }
    fun look() {
        if (isBusy) return
        isBusy = true
        problem = null
        scope.launch {
            when (val answer = findPlace(context)) {
                is CurrentPlace.Answer.Found -> show(answer.point, true)
                CurrentPlace.Answer.SwitchedOff -> problem = HereProblem.SWITCHED_OFF
                CurrentPlace.Answer.NotFound -> problem = HereProblem.NOT_FOUND
            }
            isBusy = false
        }
    }
    LaunchedEffect(Unit) {
        if (!isQuietStart || !CurrentPlace.isAllowed(context)) return@LaunchedEffect
        val answer = findPlace(context)
        // The button was pressed meanwhile: that search counts.
        if (answer is CurrentPlace.Answer.Found && !isBusy) show(answer.point, false)
    }
    val asking = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { given ->
        if (given.values.any { it }) look() else problem = HereProblem.NOT_ALLOWED
    }
    // Back from the settings of Android with the permission given.
    LifecycleResumeEffect(Unit) {
        if (problem == HereProblem.NOT_ALLOWED && CurrentPlace.isAllowed(context)) problem = null
        onPauseOrDispose {}
    }
    return Here(context, { if (CurrentPlace.isAllowed(context)) look() else asking.launch(CurrentPlace.permissions) }, isBusy, problem)
}
