package com.example.feature.dish3d

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.R

/** The names of the parts, on both sides of the dish. They come one after another, each with a line to its part. */
@Composable
internal fun DishNames(dish: DishPieces, view: DishView, shown: () -> Float, modifier: Modifier = Modifier) {
    val motion = remember(dish) { DishMotion(dish) }
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val ink = MaterialTheme.colorScheme.onBackground
    val line = MaterialTheme.colorScheme.primary
    val names = dish.labels.map { stringResource(partName(it.name)) }
    Canvas(modifier.fillMaxSize()) {
        val progress = shown()
        if (progress <= 0f) return@Canvas
        val edge = 16.dp.toPx()
        dish.labels.forEachIndexed { index, label ->
            val share = (progress * (1 + dish.labels.size * STEP) - index * STEP).coerceIn(0f, 1f)
            if (share <= 0f) return@forEachIndexed
            val align = if (label.isRight) TextAlign.End else TextAlign.Start
            val text = measurer.measure(names[index], style.copy(textAlign = align), constraints = Constraints(maxWidth = 116.dp.roundToPx()))
            val y = view.frame.openY - label.height * view.frame.unit
            drawText(
                text, ink, Offset(if (label.isRight) size.width - edge - text.size.width else edge, y - text.size.height / 2f), alpha = share,
            )
            val side = if (label.isRight) 1 else -1
            val from = (if (label.isRight) size.width - edge - text.size.width else edge + text.size.width) - side * 6.dp.toPx()
            val (toX, toY) = motion.anchor(label.name, view)
            val whole = Path().apply {
                moveTo(from, y)
                // A part right beside its name needs no bend.
                if (side * (from - toX) > 20.dp.toPx()) lineTo(from - side * 14.dp.toPx(), y)
                lineTo(toX, toY)
            }
            val drawn = Path()
            PathMeasure().apply { setPath(whole, false) }.run { getSegment(0f, length * share, drawn, true) }
            drawPath(drawn, line, style = Stroke(1.2.dp.toPx()))
            if (share == 1f) drawCircle(line, 3.dp.toPx(), Offset(toX, toY))
        }
    }
}

/** How long one name waits for the one before it, against the time it takes itself. */
private const val STEP = 0.25f

/** The word for a part, from its name in the files of tools/dish_pieces. */
internal fun partName(name: String): Int = NAMES.getValue(name)

private val NAMES = mapOf(
    "acar" to R.string.part_acar,
    "anchovies" to R.string.part_anchovies,
    "banana_leaf" to R.string.part_banana_leaf,
    "bean_sprouts" to R.string.part_bean_sprouts,
    "beef" to R.string.part_beef,
    "bell_pepper" to R.string.part_bell_pepper,
    "briyani_rice" to R.string.part_briyani_rice,
    "chicken" to R.string.part_chicken,
    "cinnamon" to R.string.part_cinnamon,
    "coconut_rice" to R.string.part_coconut_rice,
    "cucumber" to R.string.part_cucumber,
    "curry_gravy" to R.string.part_curry_gravy,
    "curry_puff" to R.string.part_curry_puff,
    "dalcha" to R.string.part_dalcha,
    "dhal_curry" to R.string.part_dhal_curry,
    "egg" to R.string.part_egg,
    "fish" to R.string.part_fish,
    "fried_shallots" to R.string.part_fried_shallots,
    "kuih_lapis" to R.string.part_kuih_lapis,
    "laksa_leaf" to R.string.part_laksa_leaf,
    "main_dish" to R.string.part_main_dish,
    "mutton" to R.string.part_mutton,
    "mutton_bone" to R.string.part_mutton_bone,
    "okra" to R.string.part_okra,
    "ondeh_ondeh" to R.string.part_ondeh_ondeh,
    "onion" to R.string.part_onion,
    "patty" to R.string.part_patty,
    "peanuts" to R.string.part_peanuts,
    "potato" to R.string.part_potato,
    "red_chilli" to R.string.part_red_chilli,
    "red_sauce" to R.string.part_red_sauce,
    "rice_cubes" to R.string.part_rice_cubes,
    "roti_canai" to R.string.part_roti_canai,
    "sambal" to R.string.part_sambal,
    "seri_muka" to R.string.part_seri_muka,
    "shredded_chicken" to R.string.part_shredded_chicken,
    "soup" to R.string.part_soup,
    "sour_gravy" to R.string.part_sour_gravy,
    "star_anise" to R.string.part_star_anise,
    "tomato" to R.string.part_tomato,
    "torch_ginger" to R.string.part_torch_ginger,
    "vegetables" to R.string.part_vegetables,
    "white_rice" to R.string.part_white_rice,
)
