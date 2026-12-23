package com.example.feature.help

import android.content.ActivityNotFoundException
import android.content.Context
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.feature.more.BusyButton
import com.example.feature.more.ToolMessage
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
                if (hasNoApp) ToolMessage(stringResource(R.string.rider_no_app), isError = true)
                BusyButton(stringResource(R.string.help_whatsapp), onClick = { hasNoApp = !context.openWhatsapp() })
            }
        },
    ) {
        item(key = "parts") {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HelpPart.entries.forEach {
                    FilterChip(selected = part == it, onClick = { part = it }, label = { Text(stringResource(it.label)) })
                }
            }
        }
        itemsIndexed(titles, key = { index, _ -> "${part.name}_$index" }) { index, title ->
            if (index > 0) HorizontalDivider(color = WawasanTheme.colors.border)
            if (bodies != null) Answer(title, bodies[index]) else Licence(title)
        }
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

/** `RESTORAN_CONTACT.whatsappRaw` in Pu. */
private const val RESTAURANT_WHATSAPP = "60173157721"

private fun Context.openWhatsapp(): Boolean = try {
    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$RESTAURANT_WHATSAPP")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (_: ActivityNotFoundException) {
    false
}
