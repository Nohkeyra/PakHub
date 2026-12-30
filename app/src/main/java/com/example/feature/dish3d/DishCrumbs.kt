package com.example.feature.dish3d

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.roundToInt

/** The pictures of the loose bits, one sheet for every dish. */
internal class CrumbPictures(val sheet: ImageBitmap, private val kinds: Map<String, List<IntArray>>) {
    /** The bits of [wanted] kinds, one of each in turn. */
    fun of(wanted: List<String>, most: Int = 10): List<IntArray> {
        val lists = wanted.mapNotNull { kinds[it] }
        return (0 until (lists.maxOfOrNull { it.size } ?: 0)).flatMap { turn -> lists.mapNotNull { it.getOrNull(turn) } }.take(most)
    }

    companion object {
        fun read(assets: AssetManager): CrumbPictures {
            val json = JSONObject(assets.open("dishes/crumbs.json").bufferedReader().use { it.readText() })
            val kinds = json.keys().asSequence().associateWith { kind ->
                val list = json.getJSONArray(kind)
                List(list.length()) { index -> list.getJSONArray(index).let { rect -> IntArray(4) { rect.getInt(it) } } }
            }
            val sheet = assets.open("dishes/crumbs.webp").use { BitmapFactory.decodeStream(it) }
            return CrumbPictures(sheet.asImageBitmap(), kinds)
        }
    }
}

/** Bits of the dish thrown out as it bursts open. Closing is a quiet settling back, so nothing flies then. */
@Composable
internal fun DishCrumbs(dish: DishPieces, view: DishView, isWanted: Boolean, instant: Boolean, modifier: Modifier = Modifier) {
    if (instant || dish.isCalm || dish.crumbs.isEmpty()) return
    val assets = LocalContext.current.assets
    val pictures = remember(assets) { CrumbPictures.read(assets) }
    val bits = remember(dish) { pictures.of(dish.crumbs) }
    val motion = remember(dish) { DishMotion(dish) }
    val clock = remember(dish) { Animatable(0f) }
    LaunchedEffect(isWanted) {
        clock.snapTo(0f)
        if (!isWanted) return@LaunchedEffect
        clock.animateTo(DishMotion.CRUMB_SECONDS, tween((DishMotion.CRUMB_SECONDS * 1000).roundToInt(), easing = LinearEasing))
        clock.snapTo(0f)
    }
    Canvas(modifier.fillMaxSize()) {
        val now = clock.value
        if (now <= 0f || bits.isEmpty()) return@Canvas
        // Each bit is thrown twice, along two paths, so a few pictures still fill the burst.
        for (index in 0 until bits.size * 2) {
            val crumb = motion.crumb(index, now, view) ?: continue
            val (left, top, width, height) = bits[index % bits.size]
            val size = IntSize((width * crumb.dot).roundToInt(), (height * crumb.dot).roundToInt())
            rotate(crumb.turn * 180 / PI.toFloat(), Offset(crumb.x, crumb.y)) {
                drawImage(
                    pictures.sheet,
                    srcOffset = IntOffset(left, top),
                    srcSize = IntSize(width, height),
                    dstOffset = IntOffset((crumb.x - size.width / 2f).roundToInt(), (crumb.y - size.height / 2f).roundToInt()),
                    dstSize = size,
                    alpha = crumb.alpha,
                )
            }
        }
    }
}
