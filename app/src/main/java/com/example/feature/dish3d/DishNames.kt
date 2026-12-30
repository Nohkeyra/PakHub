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
            val (toX, toY) = motion.anchor(label.part, view)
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
    "baby_corn" to R.string.part_baby_corn,
    "banana" to R.string.part_banana,
    "banana_fritter" to R.string.part_banana_fritter,
    "banana_leaf" to R.string.part_banana_leaf,
    "batter_crumbs" to R.string.part_batter_crumbs,
    "bean_sprouts" to R.string.part_bean_sprouts,
    "beef" to R.string.part_beef,
    "belacan" to R.string.part_belacan,
    "bell_pepper" to R.string.part_bell_pepper,
    "berlada_sauce" to R.string.part_berlada_sauce,
    "bihun_noodles" to R.string.part_bihun_noodles,
    "briyani_rice" to R.string.part_briyani_rice,
    "broccoli" to R.string.part_broccoli,
    "butter" to R.string.part_butter,
    "cakoi" to R.string.part_cakoi,
    "carrot" to R.string.part_carrot,
    "cauliflower" to R.string.part_cauliflower,
    "celery_leaf" to R.string.part_celery_leaf,
    "chicken" to R.string.part_chicken,
    "chinese_fried_rice" to R.string.part_chinese_fried_rice,
    "chives" to R.string.part_chives,
    "cinnamon" to R.string.part_cinnamon,
    "coconut_chutney" to R.string.part_coconut_chutney,
    "coconut_rice" to R.string.part_coconut_rice,
    "coffee_beans" to R.string.part_coffee_beans,
    "condensed_milk" to R.string.part_condensed_milk,
    "cordial" to R.string.part_cordial,
    "coriander" to R.string.part_coriander,
    "cucumber" to R.string.part_cucumber,
    "curry_gravy" to R.string.part_curry_gravy,
    "curry_leaf" to R.string.part_curry_leaf,
    "curry_puff" to R.string.part_curry_puff,
    "dalcha" to R.string.part_dalcha,
    "dendeng_glaze" to R.string.part_dendeng_glaze,
    "dhal_curry" to R.string.part_dhal_curry,
    "dried_shrimp" to R.string.part_dried_shrimp,
    "egg" to R.string.part_egg,
    "egg_coating" to R.string.part_egg_coating,
    "egg_filling" to R.string.part_egg_filling,
    "fern_shoots" to R.string.part_fern_shoots,
    "fish" to R.string.part_fish,
    "fishball" to R.string.part_fishball,
    "fried_egg" to R.string.part_fried_egg,
    "fried_shallots" to R.string.part_fried_shallots,
    "garlic" to R.string.part_garlic,
    "ghee" to R.string.part_ghee,
    "ginger" to R.string.part_ginger,
    "green_chilli" to R.string.part_green_chilli,
    "green_mango" to R.string.part_green_mango,
    "green_peas" to R.string.part_green_peas,
    "herb_salad" to R.string.part_herb_salad,
    "ice" to R.string.part_ice,
    "kaffir_lime_leaf" to R.string.part_kaffir_lime_leaf,
    "kampung_fried_rice" to R.string.part_kampung_fried_rice,
    "kangkung" to R.string.part_kangkung,
    "kerisik" to R.string.part_kerisik,
    "kicap_gravy" to R.string.part_kicap_gravy,
    "kuih_lapis" to R.string.part_kuih_lapis,
    "kurma_gravy" to R.string.part_kurma_gravy,
    "laksa_broth" to R.string.part_laksa_broth,
    "laksa_johor_gravy" to R.string.part_laksa_johor_gravy,
    "laksa_leaf" to R.string.part_laksa_leaf,
    "laksa_noodles" to R.string.part_laksa_noodles,
    "lemak_gravy" to R.string.part_lemak_gravy,
    "lemongrass" to R.string.part_lemongrass,
    "lime" to R.string.part_lime,
    "lodeh_gravy" to R.string.part_lodeh_gravy,
    "long_bean" to R.string.part_long_bean,
    "maggi_noodles" to R.string.part_maggi_noodles,
    "main_dish" to R.string.part_main_dish,
    "mee_rebus_gravy" to R.string.part_mee_rebus_gravy,
    "mee_siam_noodles" to R.string.part_mee_siam_noodles,
    "milk" to R.string.part_milk,
    "milo_powder" to R.string.part_milo_powder,
    "mint" to R.string.part_mint,
    "mint_chutney" to R.string.part_mint_chutney,
    "mutton" to R.string.part_mutton,
    "mutton_bone" to R.string.part_mutton_bone,
    "nasi_minyak" to R.string.part_nasi_minyak,
    "nasi_tomato" to R.string.part_nasi_tomato,
    "okra" to R.string.part_okra,
    "omelette" to R.string.part_omelette,
    "ondeh_ondeh" to R.string.part_ondeh_ondeh,
    "onion" to R.string.part_onion,
    "oyster_sauce" to R.string.part_oyster_sauce,
    "paprik_gravy" to R.string.part_paprik_gravy,
    "patty" to R.string.part_patty,
    "peanuts" to R.string.part_peanuts,
    "petai" to R.string.part_petai,
    "petis" to R.string.part_petis,
    "petis_sauce" to R.string.part_petis_sauce,
    "pineapple" to R.string.part_pineapple,
    "porridge" to R.string.part_porridge,
    "potato" to R.string.part_potato,
    "prawns" to R.string.part_prawns,
    "raisins" to R.string.part_raisins,
    "red_chilli" to R.string.part_red_chilli,
    "red_sauce" to R.string.part_red_sauce,
    "rendang_gravy" to R.string.part_rendang_gravy,
    "rice_cubes" to R.string.part_rice_cubes,
    "rojak_sauce" to R.string.part_rojak_sauce,
    "rose_apple" to R.string.part_rose_apple,
    "rose_syrup" to R.string.part_rose_syrup,
    "roti_boom" to R.string.part_roti_boom,
    "roti_canai" to R.string.part_roti_canai,
    "roti_sardin" to R.string.part_roti_sardin,
    "roti_telur" to R.string.part_roti_telur,
    "salted_fish" to R.string.part_salted_fish,
    "sambal" to R.string.part_sambal,
    "sambal_belacan" to R.string.part_sambal_belacan,
    "sambal_kicap" to R.string.part_sambal_kicap,
    "samosa" to R.string.part_samosa,
    "sardines" to R.string.part_sardines,
    "sawi" to R.string.part_sawi,
    "scrambled_egg" to R.string.part_scrambled_egg,
    "seri_muka" to R.string.part_seri_muka,
    "serunding" to R.string.part_serunding,
    "shredded_chicken" to R.string.part_shredded_chicken,
    "snow_peas" to R.string.part_snow_peas,
    "soup" to R.string.part_soup,
    "sour_gravy" to R.string.part_sour_gravy,
    "soy_garlic_sauce" to R.string.part_soy_garlic_sauce,
    "soy_glaze" to R.string.part_soy_glaze,
    "spaghetti" to R.string.part_spaghetti,
    "spice_crumbs" to R.string.part_spice_crumbs,
    "spring_onion" to R.string.part_spring_onion,
    "spring_roll" to R.string.part_spring_roll,
    "squid" to R.string.part_squid,
    "star_anise" to R.string.part_star_anise,
    "sugar" to R.string.part_sugar,
    "sweet_chilli_sauce" to R.string.part_sweet_chilli_sauce,
    "tea_leaves" to R.string.part_tea_leaves,
    "tofu" to R.string.part_tofu,
    "tomato" to R.string.part_tomato,
    "tomato_chutney" to R.string.part_tomato_chutney,
    "torch_ginger" to R.string.part_torch_ginger,
    "tosai" to R.string.part_tosai,
    "turmeric" to R.string.part_turmeric,
    "turmeric_leaf" to R.string.part_turmeric_leaf,
    "vegetables" to R.string.part_vegetables,
    "white_rice" to R.string.part_white_rice,
    "yellow_noodles" to R.string.part_yellow_noodles,
)
