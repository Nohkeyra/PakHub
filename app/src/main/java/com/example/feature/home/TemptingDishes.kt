package com.example.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.designsystem.bleed
import com.example.core.designsystem.lampLight
import com.example.core.designsystem.pressScale
import com.example.domain.booking.MenuDish
import com.example.feature.booking.dishImageModel
import com.example.ui.theme.WawasanTheme

/** Dishes that look good on their own, in the order they are shown. The menu decides which ones can be ordered. */
private val SHOWN_FIRST = listOf(
    "nasi_briyani", "rendang_daging", "ayam_masak_merah", "nasi_lemak_ayam_goreng",
    "sambal_udang", "kari_kambing", "ayam_goreng_berempah", "asam_pedas",
)
private const val MOST = 8

fun temptingDishes(menu: List<MenuDish>): List<MenuDish> {
    val ready = menu.filter { it.available && !it.isDrink && !it.image.isNullOrBlank() }
    return (SHOWN_FIRST.mapNotNull { id -> ready.firstOrNull { it.id == id } } + ready).distinctBy { it.id }.take(MOST)
}

/** A row of plates. One tap starts a booking with that dish in it. */
@Composable
fun TemptingDishes(menu: List<MenuDish>, english: Boolean, onPick: (MenuDish) -> Unit) {
    val dishes = remember(menu) { temptingDishes(menu) }
    if (dishes.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.home_craving),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )
        LazyRow(
            modifier = Modifier.bleed(20.dp).testTag("home_dishes"),
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(dishes, key = { it.id }) { dish ->
                val press = remember { MutableInteractionSource() }
                Surface(
                    onClick = { onPick(dish) },
                    interactionSource = press,
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, WawasanTheme.colors.border),
                    modifier = Modifier.pressScale(press).width(152.dp).testTag("home_dish_${dish.id}"),
                ) {
                    Column {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(120.dp).background(lampLight()),
                            contentAlignment = Alignment.Center,
                        ) {
                            AsyncImage(
                                model = dishImageModel(dish.image),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxWidth().height(120.dp).padding(8.dp),
                            )
                        }
                        Text(
                            dish.name(english),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp).heightIn(min = 40.dp).wrapContentHeight(),
                        )
                    }
                }
            }
        }
    }
}
