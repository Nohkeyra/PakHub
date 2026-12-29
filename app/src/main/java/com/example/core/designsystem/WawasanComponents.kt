package com.example.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.time.formatDay
import com.example.ui.theme.WawasanTheme
import com.example.ui.theme.FigureSize
import com.example.ui.theme.figure

/** The one choice of artwork: the lit neon sign after dark, the painted logo by day. */
@DrawableRes
fun brandLogo(isDark: Boolean): Int = if (isDark) R.drawable.wawasan_neon_sign else R.drawable.wawasan_official_logo

@Composable
fun WawasanBrandEmblem(
    size: Dp = 48.dp,
    modifier: Modifier = Modifier,
) {
    Image(
        painter = painterResource(id = brandLogo(WawasanTheme.colors.isDark)),
        contentDescription = stringResource(id = R.string.brand_emblem_desc),
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size),
    )
}

@Composable
fun WawasanSurfaceCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    /** Something is under way on this card right now. */
    isLive: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val light = if (isLive) Modifier.travellingLight(MaterialTheme.shapes.large) else Modifier
    if (onClick != null) {
        val source = remember { MutableInteractionSource() }
        Surface(
            onClick = onClick,
            interactionSource = source,
            modifier = modifier.fillMaxWidth().pressScale(source).then(light),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content,
            )
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth().then(light),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content,
            )
        }
    }
}

/** What a status asks of the reader. The word beside the dot says the same, so colour is never alone. */
enum class StatusTone { QUIET, GOOD, ACTIVE, WARNING, URGENT }

/** The state of an order or a bill: a dot and a word, without a frame. */
@Composable
fun StatusWord(text: String, tone: StatusTone, modifier: Modifier = Modifier) {
    val color = when (tone) {
        StatusTone.QUIET -> WawasanTheme.colors.textMuted
        StatusTone.GOOD -> WawasanTheme.colors.statusSuccess
        StatusTone.ACTIVE -> MaterialTheme.colorScheme.primary
        StatusTone.WARNING -> WawasanTheme.colors.statusWarning
        StatusTone.URGENT -> MaterialTheme.colorScheme.error
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A short fact that belongs to a title: a company code, a page number, a role. */
@Composable
fun WawasanTag(text: String, modifier: Modifier = Modifier, isMarked: Boolean = false) {
    val colors = WawasanTheme.colors
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = if (isMarked) colors.accentSoftContent else colors.textMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .background(if (isMarked) colors.accentSoft else colors.surfaceElevated, CircleShape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

/** The language the screen is shown in, for dates; words come from the string files. */
@Composable
fun isEnglish(): Boolean = LocalConfiguration.current.locales[0].language == "en"

/** The day of an order as a leaf of a calendar. Without a date it shows a dash. */
@Composable
fun DateBlock(dateKey: String, modifier: Modifier = Modifier) {
    val english = isEnglish()
    Column(
        modifier = modifier
            .width(56.dp)
            .background(WawasanTheme.colors.surfaceElevated, MaterialTheme.shapes.medium)
            .heightIn(min = 56.dp)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            if (dateKey.isBlank()) "–" else formatDay(dateKey, "d", english),
            style = figure(FigureSize.MEDIUM),
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (dateKey.isNotBlank()) {
            Text(formatDay(dateKey, "MMM", english), style = MaterialTheme.typography.labelMedium, color = WawasanTheme.colors.textMuted)
        }
    }
}

@Composable
fun WawasanSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        trailing?.invoke()
    }
}

/** For a card of tappable rows. The rows carry their own height, so the card adds little above and below. */
val RowCardPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)

/** A switch whose "off" state stays readable on dark cards. The row around it handles the tap when [onCheckedChange] is null. */
@Composable
fun WawasanSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            uncheckedThumbColor = WawasanTheme.colors.textMuted,
            uncheckedBorderColor = WawasanTheme.colors.textMuted,
        ),
    )
}

