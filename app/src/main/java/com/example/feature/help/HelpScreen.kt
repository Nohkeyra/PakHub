package com.example.feature.help

import android.content.Intent
import android.net.Uri
import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.Restaurant
import com.example.core.chatWithRestaurant
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.RowCardPadding
import com.example.core.designsystem.WawasanChip
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.dial
import com.example.core.open
import com.example.feature.more.BusyButton
import com.example.feature.more.ToolScreen
import com.example.ui.theme.WawasanTheme

private enum class HelpPart(@StringRes val label: Int, @ArrayRes val titles: Int, @ArrayRes val bodies: Int?) {
    FAQ(R.string.help_faq, R.array.help_faq_titles, R.array.help_faq_bodies),
    TERMS(R.string.help_terms, R.array.help_terms_titles, R.array.help_terms_bodies),
    PRIVACY(R.string.help_privacy, R.array.help_privacy_titles, R.array.help_privacy_bodies),
    /** "name|licence", all in one array. */
    LICENCES(R.string.help_licences, R.array.help_licences, null),
}

@Composable
fun HelpScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var part by rememberSaveable { mutableStateOf(HelpPart.FAQ) }
    var hasNoApp by remember { mutableStateOf(false) }
    val titles = stringArrayResource(part.titles)
    val bodies = part.bodies?.let { stringArrayResource(it) }

    ToolScreen(
        title = stringResource(R.string.help_title),
        onBack = onBack,
        bottomBar = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasNoApp) ErrorNotice(stringResource(R.string.rider_no_app))
                BusyButton(stringResource(R.string.help_whatsapp), onClick = { hasNoApp = !context.chatWithRestaurant() })
            }
        },
    ) {
        item(key = "contact") { ContactCard(onNoApp = { hasNoApp = true }) }
        item(key = "parts") {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HelpPart.entries.forEach {
                    WawasanChip(stringResource(it.label), part == it, { part = it })
                }
            }
        }
        itemsIndexed(titles, key = { index, _ -> "${part.name}_$index" }) { index, title ->
            if (index > 0) HorizontalDivider(color = WawasanTheme.colors.border)
            if (bodies != null) Answer(title, bodies[index]) else Licence(title)
        }
    }
}

/** Where the restaurant is, when it is open and its phone. */
@Composable
private fun ContactCard(onNoApp: () -> Unit) {
    val context = LocalContext.current
    WawasanSurfaceCard(contentPadding = RowCardPadding) {
        ContactRow(Icons.Outlined.Place, Restaurant.ADDRESS, Modifier.testTag("help_address")) {
            if (!context.open(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(Restaurant.ADDRESS)))) onNoApp()
        }
        HorizontalDivider(color = WawasanTheme.colors.border)
        ContactRow(Icons.Outlined.Phone, Restaurant.PHONE_SHOWN, Modifier.testTag("help_phone")) {
            if (!context.dial(Restaurant.PHONE)) onNoApp()
        }
        HorizontalDivider(color = WawasanTheme.colors.border)
        ContactRow(Icons.Outlined.Schedule, stringResource(R.string.help_hours))
    }
}

@Composable
private fun ContactRow(icon: ImageVector, text: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)).heightIn(min = 48.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = WawasanTheme.colors.textMuted, modifier = Modifier.size(24.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun Answer(title: String, body: String) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val state = stringResource(if (isOpen) R.string.help_open else R.string.help_closed)
    Column(
        Modifier.fillMaxWidth().clickable { isOpen = !isOpen }.semantics { stateDescription = state },
    ) {
        Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(vertical = 8.dp))
            Icon(
                Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = WawasanTheme.colors.textMuted,
                modifier = Modifier.rotate(if (isOpen) 180f else 0f),
            )
        }
        AnimatedVisibility(isOpen) {
            Text(
                body,
                style = MaterialTheme.typography.bodyLarge,
                color = WawasanTheme.colors.textMuted,
                modifier = Modifier.padding(bottom = 12.dp),
            )
        }
    }
}

@Composable
private fun Licence(entry: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(entry.substringBefore('|'), style = MaterialTheme.typography.titleMedium)
        Text(entry.substringAfter('|'), style = MaterialTheme.typography.bodySmall, color = WawasanTheme.colors.textMuted)
    }
}
