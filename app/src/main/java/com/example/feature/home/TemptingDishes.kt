package com.example.feature.home

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.designsystem.bleed
import com.example.core.designsystem.plateShadow
import com.example.core.designsystem.pressScale
import com.example.domain.booking.MenuDish
import com.example.feature.booking.dishImageModel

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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.home_craving),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 10.dp).semantics { heading() },
        )
        LazyRow(
            modifier = Modifier.bleed(20.dp).testTag("home_dishes"),
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(dishes, key = { it.id }) { dish ->
                val press = remember { MutableInteractionSource() }
                Box(Modifier.pressScale(press).width(150.dp), contentAlignment = Alignment.TopCenter) {
                    Surface(
                        onClick = { onPick(dish) },
                        interactionSource = press,
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.padding(top = 26.dp).fillMaxWidth().testTag("home_dish_${dish.id}"),
                    ) {
                        Text(
                            dish.name(english),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(start = 10.dp, end = 10.dp, top = 100.dp, bottom = 14.dp)
                                .heightIn(min = 44.dp)
                                .wrapContentHeight(),
                        )
                    }
                    AsyncImage(
                        model = dishImageModel(dish.image),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(132.dp, 118.dp).plateShadow(),
                    )
                }
            }
        }
    }
}
