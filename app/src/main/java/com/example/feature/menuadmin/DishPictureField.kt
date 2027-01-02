package com.example.feature.menuadmin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.designsystem.ActionLabel
import com.example.core.designsystem.ActionStep
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.SoftButton
import com.example.core.designsystem.WawasanChip
import com.example.domain.booking.MenuDish
import com.example.domain.booking.UploadedPicture
import com.example.feature.booking.webPicture
import com.example.feature.dish3d.DishExploded
import com.example.ui.theme.WawasanDarkSurface
import com.example.ui.theme.WawasanLightSurface
import com.example.ui.theme.WawasanTheme
import kotlin.math.roundToInt

/** The two grounds a dish is seen on, whichever theme the admin uses. */
private val GROUNDS = listOf(WawasanLightSurface, WawasanDarkSurface)

/** The picture of a dish: cut out by the server, a line where its plate begins, and what guests may be allergic to. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DishPictureField(dish: MenuDish, english: Boolean, isBusy: Boolean, onChoose: () -> Unit, onChange: (MenuDish) -> Unit) {
    val own = UploadedPicture.read(dish.image)
    val assets = LocalContext.current.assets
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (own != null) {
            val line = MaterialTheme.colorScheme.primary
            var attempt by remember(own.id) { mutableIntStateOf(0) }
            var isMissing by remember(own.id) { mutableStateOf(false) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (ground in GROUNDS) {
                    Box(
                        Modifier.weight(1f).aspectRatio(768f / own.height).clip(MaterialTheme.shapes.medium).background(ground).drawWithContent {
                            drawContent()
                            val row = size.height * own.rim / own.height
                            drawLine(line, Offset(0f, row), Offset(size.width, row), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
                        },
                    ) {
                        key(attempt) {
                            AsyncImage(
                                webPicture(own.explodedPath), contentDescription = null, contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(), onError = { isMissing = true },
                            )
                        }
                    }
                }
            }
            if (isMissing) ErrorNotice(stringResource(R.string.menu_admin_picture_missing), onRetry = { isMissing = false; attempt++ })
            val lineLabel = stringResource(R.string.menu_admin_picture_line)
            Text(lineLabel, style = MaterialTheme.typography.bodySmall, color = WawasanTheme.colors.textMuted)
            Slider(
                value = own.rim.toFloat() / own.height,
                onValueChange = { onChange(dish.copy(image = own.copy(rim = (it * own.height).roundToInt()).path)) },
                valueRange = 0.3f..0.95f,
                modifier = Modifier.semantics { contentDescription = lineLabel },
            )
            Text(stringResource(R.string.menu_admin_picture_contains), style = MaterialTheme.typography.bodySmall, color = WawasanTheme.colors.textMuted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (name in UploadedPicture.ALLERGENS) {
                    WawasanChip(
                        text = DishExploded.word(assets, name, english),
                        isChosen = name in own.has,
                        onClick = { onChange(dish.copy(image = own.copy(has = if (name in own.has) own.has - name else own.has + name).path)) },
                        isOnCard = true,
                    )
                }
            }
        }
        SoftButton(onClick = onChoose, enabled = !isBusy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            val text = stringResource(if (own == null) R.string.menu_admin_picture_choose else R.string.menu_admin_picture_change)
            ActionLabel(if (isBusy) ActionStep.BUSY else ActionStep.READY, text, "")
        }
    }
}
