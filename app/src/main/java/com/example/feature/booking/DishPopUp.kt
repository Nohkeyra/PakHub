package com.example.feature.booking

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.Button
import com.example.core.designsystem.SoftButton
import com.example.domain.booking.MenuDish
import com.example.ui.theme.WawasanTheme

/** What the menu leaves out of a dish, in a card as large as its words; a long press on the dish opens it. */
@Composable
internal fun DishPopUp(
    dish: MenuDish,
    english: Boolean,
    isChosen: Boolean,
    onToggle: () -> Unit,
    onClose: () -> Unit,
    pictureModifier: Modifier,
) {
    BackHandler(onBack = onClose)
    val name = dish.name(english)
    var isPictureMissing by remember(dish.id) { mutableStateOf(false) }
    val words: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                name,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            if (dish.description(english).isNotBlank()) {
                Text(
                    dish.description(english),
                    style = MaterialTheme.typography.bodyLarge,
                    color = WawasanTheme.colors.textMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            val button = Modifier.padding(top = 24.dp).fillMaxWidth().heightIn(min = 52.dp).testTag("dish_choose")
            val press = { onToggle(); onClose() }
            if (isChosen) {
                SoftButton(onClick = press, modifier = button) { Text(stringResource(R.string.dish_remove), textAlign = TextAlign.Center) }
            } else {
                Button(onClick = press, modifier = button) { Text(stringResource(R.string.dish_choose), textAlign = TextAlign.Center) }
            }
        }
    }
    val picture: @Composable (Modifier) -> Unit = { modifier ->
        DishPicture(
            dish.image,
            dish.category,
            modifier.then(pictureModifier).keepTaps(),
            sign = 48.dp,
            shadow = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) 0.42f else 0.26f,
            onMissing = { isPictureMissing = true },
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.64f))
            .pointerInput(onClose) { detectTapGestures { onClose() } }
            .testTag("dish_details")
            .semantics { paneTitle = name },
        contentAlignment = Alignment.Center,
    ) {
        // On a phone held sideways the plate stands beside the words, so the button stays in sight.
        val isLow = maxHeight < 480.dp && maxWidth > maxHeight
        // Room beside the plate for the button that closes the card, on a narrow phone too.
        val plate = minOf(maxHeight * 0.4f, (maxWidth - 152.dp) / 1.17f).coerceIn(120.dp, 240.dp)
        Box(
            Modifier.verticalScroll(rememberScrollState()).padding(24.dp).widthIn(max = if (isLow) 640.dp else 420.dp).fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            // The dish stands out of its card, as on the menu. The sign for a missing picture stays inside.
            val rise = if (isLow || isPictureMissing) 0.dp else plate * 0.48f
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.padding(top = rise).fillMaxWidth().keepTaps(),
            ) {
                if (isLow) {
                    Row(Modifier.padding(start = 24.dp, end = 48.dp, top = 24.dp, bottom = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                        picture(Modifier.size(200.dp, 160.dp))
                        words(Modifier.weight(1f).padding(start = 24.dp))
                    }
                } else {
                    val space = if (isPictureMissing) 112.dp else plate - rise + 20.dp
                    words(Modifier.padding(start = 24.dp, end = 24.dp, top = space, bottom = 24.dp))
                }
            }
            if (!isLow) picture(Modifier.size(plate * 1.2f, if (isPictureMissing) 112.dp else plate))
            IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd).padding(top = rise + 8.dp, end = 8.dp)) {
                Icon(Icons.Outlined.Close, stringResource(R.string.documents_detail_close), tint = WawasanTheme.colors.textMuted)
            }
        }
    }
}

/** A tap beside the card closes it, a tap on the card does not. */
private fun Modifier.keepTaps() = pointerInput(Unit) { detectTapGestures {} }
