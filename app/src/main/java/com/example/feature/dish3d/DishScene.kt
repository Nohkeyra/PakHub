package com.example.feature.dish3d

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.scene3d.SceneTextureView

/** The parts of [dish] over the whole card. It takes no touches: those are for the card below it. */
@Composable
internal fun DishScene(dish: DishPieces, view: DishView, apart: DishApart, modifier: Modifier = Modifier) = AndroidView(
    factory = { context ->
        SceneTextureView(
            context, onReady = { apart.isReady = true }, onUnavailable = { apart.giveUp() },
            newScene = { DishRenderer { pictures(context, dish) } },
        )
    },
    update = { it.showScene(view, isStill = true) },
    modifier = modifier.testTag("dish_scene"),
)

private fun pictures(context: Context, dish: DishPieces): DishPictures {
    val hasRice = dish.pieces.any { it.kind == DishPieces.Kind.DOME }
    return DishPictures(
        dish = dish,
        sheet = DishCache.decodeSheet(context.assets, dish.picture),
        rice = if (hasRice) DishCache.decodeRice(context.assets) else null,
    )
}
