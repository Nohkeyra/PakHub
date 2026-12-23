package com.example.feature.booking

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.designsystem.Button
import com.example.core.designsystem.OutlinedButton
import com.example.domain.booking.MenuDish
import com.example.ui.theme.WawasanTheme

/** What the card leaves out; a long press on the card opens it. */
@Composable
internal fun DishPage(
    dish: MenuDish,
    english: Boolean,
    isChosen: Boolean,
    onToggle: () -> Unit,
    onClose: () -> Unit,
    pictureModifier: Modifier,
) {
    BackHandler(onBack = onClose)
    val name = dish.name(english)
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize().semantics { paneTitle = name }) {
        Column(modifier = Modifier.fillMaxSize().testTag("dish_details"), horizontalAlignment = Alignment.CenterHorizontally) {
            IconButton(onClick = onClose, modifier = Modifier.align(Alignment.Start).padding(start = 8.dp, top = 8.dp)) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.sheet_back))
            }
            Column(
                modifier = Modifier.weight(1f).widthIn(max = 560.dp).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AsyncImage(
                    model = dishImageModel(dish.image),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height(320.dp).then(pictureModifier),
                )
                Text(
                    name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 16.dp).semantics { heading() },
                )
                if (dish.description(english).isNotBlank()) {
                    Text(dish.description(english), style = MaterialTheme.typography.bodyLarge, color = WawasanTheme.colors.textMuted)
                }
            }
            val button = Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(20.dp).heightIn(min = 52.dp).testTag("dish_choose")
            val press = { onToggle(); onClose() }
            if (isChosen) {
                OutlinedButton(onClick = press, modifier = button) { Text(stringResource(R.string.dish_remove)) }
            } else {
                Button(onClick = press, modifier = button) { Text(stringResource(R.string.dish_choose)) }
            }
        }
    }
}
