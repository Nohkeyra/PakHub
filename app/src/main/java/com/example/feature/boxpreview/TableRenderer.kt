package com.example.feature.boxpreview

import android.graphics.Bitmap
import android.opengl.GLES20
import com.example.core.scene3d.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan

/** Draws every chosen dish on one table. The dishes are set down one after another. */
internal class TableRenderer(private val batik: () -> Bitmap, hall: () -> HallFiles) : LitScene() {
    private val hall = Hall(this, hall)
    private var floorShadow = 0
    /** What stands on one place. */
    private class Place(val dish: TableDish, val at: Vec3) {
        var age = 0f
        var food: BoxFood? = null
        var foodAge = 1f
        var foodMesh: Mesh? = null
        var foodTexture = 0
        var glasses: Mesh? = null
        var colour = 0
    }

    private val carton = Carton(this)
    private lateinit var bowl: Mesh
    private lateinit var tray: Mesh
    private lateinit var pot: Mesh
    private lateinit var patch: Mesh
    private var cloth: Mesh? = null
    private var runner: Mesh? = null
    private var kraftTexture = 0
    private var plainTexture = 0
    private var linenTexture = 0
    private var clothTexture = 0
    private var patchTexture = 0

    private var layout = TableLayout(0)
    private var places = emptyList<Place>()
    private var yaw = Float.NaN
    private var tilt = 0f
    private var zoom = 0f
    private var leanYaw = 0f
    private var leanTilt = 0f
    private var isShadowOld = true

    override fun create() {
        createPrograms()
        floorShadow = program(MAIN_VERTEX, SHADOW_FRAGMENT)
        hall.create()
        carton.create()
        bowl = mesh(PaperBowl.body())
        tray = mesh(TableModel.tray())
        pot = mesh(TableModel.pot())
        patch = mesh(flat(1f, 1f, 0f))
        kraftTexture = texture(BoxPictures.kraft(), repeat = true, isOwned = true)
        linenTexture = texture(BoxPictures.linen(), repeat = true, isOwned = true)
        plainTexture = texture(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).apply { eraseColor(-1) }, isOwned = true)
        clothTexture = texture(BoxPictures.runner(batik()), repeat = true, isOwned = true)
        patchTexture = texture(BoxPictures.softPatch(), isOwned = true)
        createShadowMap(2048)
        check(GLES20.glGetError() == GLES20.GL_NO_ERROR) { "The graphics chip refused the table" }
    }

    override fun draw(wanted: BoxView, seconds: Float): Boolean {
        val isMoving = advance(wanted, seconds)
        if (isShadowOld) {
            startShadowMap()
            origin = Vec3(0f, 0f, 0f)
            place(depth)
            cloth?.let { draw(depth, it) }
            drawThings(depth)
            endShadowMap()
            isShadowOld = false
        }
        drawScene(wanted.glow)
        return isMoving
    }

    private fun advance(wanted: BoxView, seconds: Float): Boolean {
        val instant = wanted.instant
        if (yaw.isNaN()) {
            yaw = wanted.yaw
            tilt = wanted.tilt
            zoom = wanted.distance
        }
        if (wanted.table.map { it.id } != places.map { it.dish.id }) setTable(wanted.table)

        val follow = if (instant) 1f else 1 - exp(-seconds * 16)
        yaw += (wanted.yaw - yaw) * follow
        tilt += (wanted.tilt - tilt) * follow
        zoom += (wanted.distance - zoom) * follow
        val leanLeft = abs(wanted.leanYaw - leanYaw) + abs(wanted.leanTilt - leanTilt)
        if (leanLeft > 0.0005f) {
            leanYaw += (wanted.leanYaw - leanYaw) * follow
            leanTilt += (wanted.leanTilt - leanTilt) * follow
            aimSun()
            isShadowOld = true
        }
        var isMoving = abs(wanted.yaw - yaw) + abs(wanted.tilt - tilt) + abs(wanted.distance - zoom) + leanLeft > 0.002f

        places.forEachIndexed { index, place ->
            // The next dish starts while the one before it is still coming down.
            val isNext = index == 0 || places[index - 1].age > 0.3f
            if (place.age < 1f && (isNext || instant)) {
                place.age = if (instant) 1f else minOf(1f, place.age + seconds / 0.45f)
                isShadowOld = true
            }
            val dish = wanted.table[index]
            if (dish.serving == Serving.GLASS && dish.colour != place.colour) {
                place.glasses?.let { GLES20.glDeleteBuffers(1, intArrayOf(it.buffer), 0) }
                place.glasses = mesh(TableModel.glasses(dish.colour))
                place.colour = dish.colour
            }
            val food = dish.food
            if (food != null && place.food == null) {
                place.food = food
                place.foodMesh = mesh(food.mound?.let(KraftBox::food) ?: PaperBowl.food())
                place.foodTexture = texture(food.picture)
                place.foodAge = if (instant) 1f else 0f
                isShadowOld = true
            } else if (place.foodAge < 1f) {
                place.foodAge = minOf(1f, place.foodAge + seconds / 0.42f)
                isShadowOld = true
            }
            if (place.age < 1f || place.foodAge < 1f) isMoving = true
        }
        return isMoving
    }

    private fun setTable(dishes: List<TableDish>) {
        for (place in places) {
            GLES20.glDeleteTextures(1, intArrayOf(place.foodTexture), 0)
            GLES20.glDeleteBuffers(2, intArrayOf(place.foodMesh?.buffer ?: 0, place.glasses?.buffer ?: 0), 0)
        }
        GLES20.glDeleteBuffers(2, intArrayOf(cloth?.buffer ?: 0, runner?.buffer ?: 0), 0)
        layout = TableLayout(dishes.size)
        places = dishes.mapIndexed { index, dish -> Place(dish, layout.places[index]) }
        cloth = mesh(TableModel.cloth(layout.halfWidth, layout.halfDepth))
        runner = mesh(TableModel.runner(layout.halfWidth, layout.halfDepth - 0.42f))
        aimSun()
        isShadowOld = true
    }

    private fun aimSun() {
        val reach = maxOf(3f, hypot(layout.halfWidth, layout.halfDepth) + 1.6f)
        aimSun(leanYaw, leanTilt, eye = reach + 2f, height = -0.6f, reach = reach, near = 1f, far = 2 * reach + 3f)
    }

    private fun drawScene(glow: Float) {
        val around = yaw + leanYaw
        val above = (tilt + leanTilt).coerceIn(BoxView.MIN_TILT, BoxView.MAX_TILT)
        val direction = Vec3(sin(above) * sin(around), cos(above), sin(above) * cos(around))
        val distance = distanceFor(direction) * zoom / BoxView.DISTANCE
        val eye = TARGET + direction * distance
        val far = distance + 2 * (layout.halfWidth + layout.halfDepth) + 4f
        startScene(eye, TARGET, RISE, near = maxOf(0.4f, far / 40), far = far) {
            hall.draw(eye, TARGET, RISE, TableModel.PER_METRE, TableModel.FLOOR, glow)
        }

        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        origin = Vec3(0f, 0f, 0f)
        use(floorShadow, eye)
        place(floorShadow, y = TableModel.FLOOR, scale = Vec3(layout.halfWidth + 5f, 1f, layout.halfDepth + 5f))
        draw(floorShadow, patch)
        use(main, eye)
        GLES20.glUniform1f(uniform(main, "uMix"), 1f)
        drawPatch(Vec3(0f, TableModel.FLOOR, 0f), layout.halfWidth + 1.4f, layout.halfDepth + 1.4f)

        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDisable(GLES20.GL_BLEND)
        place(main)
        bindTexture(0, linenTexture)
        cloth?.let { draw(main, it) }
        bindTexture(0, clothTexture)
        runner?.let { draw(main, it) }

        // The dark where a dish touches the cloth.
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glDepthMask(false)
        for (place in places) if (place.age > 0f) {
            val spread = 1.35f + 0.5f * (1 - place.age)
            drawPatch(place.at + Vec3(0f, 0.02f, 0f), spread * 1.15f, if (place.dish.serving == Serving.TRAY) spread else spread * 1.05f)
        }
        GLES20.glDepthMask(true)
        drawThings(main)
        origin = Vec3(0f, 0f, 0f)
    }

    private fun drawPatch(at: Vec3, reachX: Float, reachZ: Float) {
        bindTexture(0, patchTexture)
        place(main, at.x, at.y, at.z, scale = Vec3(reachX, 1f, reachZ))
        draw(main, patch)
    }

    private fun drawThings(program: Int) {
        for (place in places) {
            if (place.age <= 0f) continue
            // Down onto the table, with a very small rebound.
            val left = 1 - place.age
            origin = place.at + Vec3(0f, left * left * 0.9f + 0.05f * abs(sin(PI.toFloat() * 2 * place.age)) * left, 0f)
            drawServing(program, place)
            val mesh = place.foodMesh ?: continue
            if (program == main) {
                bindTexture(0, place.foodTexture)
                GLES20.glEnable(GLES20.GL_BLEND)
            }
            val height = when (place.dish.serving) {
                Serving.BOX -> KraftBox.FOOD_HEIGHT
                Serving.BOWL -> PaperBowl.FOOD_HEIGHT
                else -> TableModel.FOOD_HEIGHT
            }
            place(program, y = height + 0.12f * (1 - smoothstep(place.foodAge, 0f, 0.65f)))
            draw(program, mesh)
        }
    }

    private fun drawServing(program: Int, place: Place) {
        val isPaper = place.dish.serving == Serving.BOX || place.dish.serving == Serving.BOWL
        if (program == main) {
            bindTexture(0, if (isPaper) kraftTexture else plainTexture)
            GLES20.glDisable(GLES20.GL_BLEND)
        }
        if (place.dish.serving == Serving.BOX) {
            carton.draw(program, OPEN, 0f)
            return
        }
        place(program)
        when (place.dish.serving) {
            Serving.BOWL -> draw(program, bowl)
            Serving.TRAY -> draw(program, tray)
            Serving.POT -> draw(program, pot)
            else -> place.glasses?.let { draw(program, it) }
        }
    }

    /** Far enough to see everything on the table from this side, whatever the shape of the screen. */
    private fun distanceFor(direction: Vec3): Float {
        val right = Vec3(0f, 1f, 0f).cross(direction).unit()
        val up = direction.cross(right)
        val vertical = tan(FIELD_OF_VIEW * PI.toFloat() / 360)
        val horizontal = vertical * width / height
        var distance = 0f
        for (x in listOf(-1, 1)) for (z in listOf(-1, 1)) for (y in listOf(-0.35f, 0.95f)) {
            val corner = Vec3(x * layout.halfWidth, y, z * layout.halfDepth) - TARGET
            val height = corner.dot(up) / vertical
            val needed = maxOf(abs(corner.dot(right)) / horizontal, height / (1 + RISE), -height / (1 - RISE))
            distance = maxOf(distance, corner.dot(direction) + needed * 1.03f)
        }
        return distance
    }

    private companion object {
        val TARGET = Vec3(0f, 0.25f, 0f)
        val OPEN = FoldPose(0f)

        /** The table stands low in the picture, so there is room for the hall above it. */
        const val RISE = 0.2f
    }
}
