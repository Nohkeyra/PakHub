package com.example.feature.dish3d

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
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
    // The view lies over the whole card. With semantics of its own it counts as covering it, and a screen
    // reader then finds neither the words nor the buttons underneath.
    modifier = modifier.clearAndSetSemantics { testTag = "dish_scene" },
)

private fun pictures(context: Context, dish: DishPieces): DishPictures {
    val hasRice = dish.pieces.any { it.kind == DishPieces.Kind.DOME }
    return DishPictures(
        dish = dish,
        sheet = DishCache.decodeSheet(context.assets, dish.picture),
        rice = if (hasRice) DishCache.decodeRice(context.assets) else null,
    )
}
