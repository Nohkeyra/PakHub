package com.example.feature.booking

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import coil.compose.AsyncImage
import com.example.core.designsystem.WawasanMotion
import com.example.domain.booking.MenuDish

/** The picture of a dish that is chosen flies from its card to the summary at the foot of the page. */
@Stable
internal class DishFlights {
    class Flight(val dish: MenuDish, val start: Rect)

    val inTheAir = mutableStateListOf<Flight>()

    /** Grows with every dish that lands. */
    val landed = mutableIntStateOf(0)

    private var page: LayoutCoordinates? = null
    private var summary: LayoutCoordinates? = null
    private val pictures = HashMap<String, LayoutCoordinates>()

    fun page(): Modifier = Modifier.onGloballyPositioned { page = it }

    fun summary(): Modifier = Modifier.onGloballyPositioned { summary = it }

    fun picture(dish: MenuDish): Modifier = Modifier.onGloballyPositioned { pictures[dish.id] = it }

    fun launch(dish: MenuDish) {
        val start = place(pictures[dish.id]) ?: return
        if (place(summary) != null) inTheAir += Flight(dish, start)
    }

    fun land(flight: Flight) {
        inTheAir -= flight
        landed.intValue++
    }

    fun goal(): Rect? = place(summary)

    private fun place(item: LayoutCoordinates?): Rect? {
        val page = page?.takeIf { it.isAttached } ?: return null
        return item?.takeIf { it.isAttached }?.let { page.localBoundingBoxOf(it, clipBounds = false) }
    }
}

@Composable
internal fun DishesInTheAir(flights: DishFlights) {
    val density = LocalDensity.current
    val rise = with(density) { 56.dp.toPx() }
    val buttonMiddle = with(density) { 48.dp.toPx() }
    Box(Modifier.fillMaxSize()) {
        flights.inTheAir.forEach { flight ->
            key(flight) {
                val progress = remember { Animatable(0f) }
                LaunchedEffect(Unit) {
                    progress.animateTo(1f, tween(FLIGHT_MS, easing = FastOutSlowInEasing))
                    flights.land(flight)
                }
                AsyncImage(
                    model = dishImageModel(flight.dish.image),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(with(density) { flight.start.width.toDp() }, with(density) { flight.start.height.toDp() })
                        .graphicsLayer {
                            val part = progress.value
                            val start = flight.start.center
                            val end = flights.goal()?.let { Offset(it.right - buttonMiddle, it.center.y) } ?: start
                            // Up first, then down in a curve, as something that is thrown.
                            val top = Offset((start.x + end.x) / 2, minOf(start.y, end.y) - rise)
                            val back = 1 - part
                            val place = start * (back * back) + top * (2 * back * part) + end * (part * part)
                            translationX = place.x - size.width / 2
                            translationY = place.y - size.height / 2
                            scaleX = lerp(1.08f, 0.3f, part)
                            scaleY = scaleX
                            alpha = ((1 - part) / 0.05f).coerceAtMost(1f)
                        },
                )
            }
        }
    }
}

/** A short nod of the button when a dish lands on it. */
@Composable
internal fun Modifier.nodsOnLanding(flights: DishFlights): Modifier {
    val scale = remember { Animatable(1f) }
    val landed = flights.landed.intValue
    LaunchedEffect(landed) {
        if (landed == 0) return@LaunchedEffect
        scale.animateTo(1.12f, tween(WawasanMotion.QUICK / 2))
        scale.animateTo(1f, tween(WawasanMotion.QUICK))
    }
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

private const val FLIGHT_MS = 520
