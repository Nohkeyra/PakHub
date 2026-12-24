package com.example.feature.boxpreview

import android.graphics.Bitmap
import android.opengl.GLES20
import com.example.core.scene3d.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/** Draws the carton or the bowl with OpenGL ES 2. Every call must come from the thread that owns the context. */
internal class KraftBoxRenderer(
    private val batik: () -> Bitmap,
    hall: () -> HallFiles,
    private val onClosed: () -> Unit,
) : LitScene() {
    private val hall = Hall(this, hall)
    private lateinit var linen: Mesh
    private var linenTexture = 0
    private var ground = 0
    private var fabric = 0
    private val carton = Carton(this)
    private lateinit var frontPrint: Mesh
    private lateinit var sticker: Mesh
    private lateinit var bowl: Mesh
    private lateinit var lid: Mesh
    private lateinit var lidSticker: Mesh
    private lateinit var floor: Mesh
    private lateinit var cloth: Mesh
    private var foodMesh: Mesh? = null
    private var kraftTexture = 0
    private var printTexture = 0
    private var stickerTexture = 0
    private var clothTexture = 0
    /** One clear dot, for a carton without food. */
    private var clearTexture = 0
    private var foodTexture = 0
    private var oldFoodTexture = 0

    private var isBowl = false
    private var fold = 0f
    private var yaw = Float.NaN
    private var tilt = 0f
    private var distance = 0f
    private var leanYaw = 0f
    private var leanTilt = 0f
    private var food: BoxFood? = null
    private var foodAge = 1f
    private var bounceAge = 1f
    private var isShadowOld = true
    private var isStarted = false

    override fun create() {
        createPrograms()
        ground = program(MAIN_VERTEX, GROUND_FRAGMENT)
        fabric = program(MAIN_VERTEX, FABRIC_FRAGMENT)
        hall.create()
        linen = mesh(TableModel.cloth(TABLE_X, 1.9f))
        linenTexture = texture(BoxPictures.linen(), repeat = true, isOwned = true)
        carton.create()
        frontPrint = mesh(KraftBox.frontPrint())
        sticker = mesh(KraftBox.sticker())
        bowl = mesh(PaperBowl.body())
        lid = mesh(PaperBowl.lid())
        lidSticker = mesh(PaperBowl.sticker())
        floor = mesh(flat(3.2f, 3.2f, -0.012f))
        cloth = mesh(TableModel.runner(TABLE_X, 0.6f))
        kraftTexture = texture(BoxPictures.kraft(), repeat = true, isOwned = true)
        printTexture = texture(BoxPictures.frontPrint(), isOwned = true)
        stickerTexture = texture(BoxPictures.sticker(), isOwned = true)
        clothTexture = texture(BoxPictures.runner(batik()), repeat = true, isOwned = true)
        clearTexture = texture(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888), isOwned = true)
        createShadowMap(1024)

        aimSun()

        check(GLES20.glGetError() == GLES20.GL_NO_ERROR) { "The graphics chip refused the carton" }
    }

    /** The lamp stays in the room while the phone leans, so shine and shadow move over the carton. */
    private fun aimSun() = aimSun(leanYaw, leanTilt, eye = 6f, height = 0.7f, reach = 2.7f, near = 2f, far = 10f)

    override fun draw(wanted: BoxView, seconds: Float): Boolean {
        val isMoving = advance(wanted, seconds)
        if (isShadowOld) {
            drawShadowMap()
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
            distance = wanted.distance
        }
        val target = if (wanted.closed) 1f else 0f
        if (!isStarted || wanted.bowl != isBowl) {
            isStarted = true
            isBowl = wanted.bowl
            fold = target
            // Food keeps the shape of its container, so it never moves over to the other one.
            GLES20.glDeleteTextures(2, intArrayOf(foodTexture, oldFoodTexture), 0)
            foodTexture = 0
            oldFoodTexture = 0
            food = null
            foodAge = 1f
            isShadowOld = true
        }
        val follow = if (instant) 1f else 1 - exp(-seconds * 16)
        yaw += (wanted.yaw - yaw) * follow
        tilt += (wanted.tilt - tilt) * follow
        distance += (wanted.distance - distance) * follow
        val leanLeft = abs(wanted.leanYaw - leanYaw) + abs(wanted.leanTilt - leanTilt)
        if (leanLeft > 0.0005f) {
            leanYaw += (wanted.leanYaw - leanYaw) * follow
            leanTilt += (wanted.leanTilt - leanTilt) * follow
            aimSun()
            isShadowOld = true
        }
        val isMoving = abs(wanted.yaw - yaw) + abs(wanted.tilt - tilt) + abs(wanted.distance - distance) + leanLeft > 0.002f

        if (fold != target) {
            val duration = if (isBowl) LID_SECONDS else if (wanted.closed) CLOSE_SECONDS else OPEN_SECONDS
            val step = if (instant) 1f else seconds / duration
            fold = if (target > fold) minOf(target, fold + step) else maxOf(target, fold - step)
            isShadowOld = true
            if (fold == 1f) {
                if (!instant) bounceAge = 0f
                onClosed()
            }
        }
        if (!wanted.closed) {
            bounceAge = 1f
        } else if (fold == target && bounceAge < 1f) {
            bounceAge = minOf(1f, bounceAge + seconds / 0.425f)
        }
        // A picture that was still on its way for the other container is not for this one.
        val wantedFood = wanted.food?.takeIf { it.isSoup == isBowl }
        if (wantedFood !== food) {
            food = wantedFood
            GLES20.glDeleteTextures(1, intArrayOf(oldFoodTexture), 0)
            oldFoodTexture = foodTexture
            foodTexture = 0
            foodAge = if (instant) 1f else 0f
            food?.let(::loadFood)
            isShadowOld = true
        } else if (foodAge < 1f) {
            foodAge = minOf(1f, foodAge + seconds / 0.42f)
            isShadowOld = true
        }
        return isMoving || fold != target || bounceAge < 1f || foodAge < 1f
    }

    private fun drawShadowMap() {
        startShadowMap()
        drawPaper(depth, lift = 0f)
        if (foodTexture != 0) foodMesh?.let { drawFood(depth, it, 0f) }
        endShadowMap()
    }

    private fun drawScene(glow: Float) {
        val around = yaw + leanYaw
        val above = (tilt + leanTilt).coerceIn(BoxView.MIN_TILT, BoxView.MAX_TILT)
        val eye = Vec3(
            TARGET.x + distance * sin(above) * sin(around),
            TARGET.y + distance * cos(above),
            TARGET.z + distance * sin(above) * cos(around),
        )
        startScene(eye, TARGET, RISE, near = 0.8f, far = 40f) {
            hall.draw(eye, TARGET, RISE, PER_METRE, -Hall.TABLE_HEIGHT * PER_METRE, glow)
        }
        // The table of the hall under the carton: the same cloth as on the buffet, in its true size.
        GLES20.glDisable(GLES20.GL_BLEND)
        use(main, eye)
        GLES20.glUniform1f(uniform(main, "uMix"), 1f)
        bindTexture(0, linenTexture)
        place(main, y = -0.02f, scale = Vec3(LINEN, LINEN, LINEN))
        draw(main, linen)

        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        use(ground, eye, isRound = isBowl)
        place(ground)
        draw(ground, floor)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        use(fabric, eye, isRound = isBowl)
        place(fabric, y = -0.058f, scale = Vec3(LINEN, LINEN, LINEN))
        bindTexture(0, clothTexture)
        draw(fabric, cloth)

        val lift = sin(PI.toFloat() * 3 * bounceAge) * (1 - bounceAge) * (1 - bounceAge) * 0.058f
        use(main, eye, isRound = isBowl)
        GLES20.glUniform1f(uniform(main, "uMix"), 1f)
        GLES20.glDisable(GLES20.GL_BLEND)
        bindTexture(0, kraftTexture)
        drawPaper(main, lift)

        GLES20.glEnable(GLES20.GL_BLEND)
        foodMesh?.let {
            // A new dish drops in over the old one. Without a new one, the old one fades away.
            val hasNew = foodTexture != 0
            if (hasNew || foodAge < 1f) {
                bindTexture(0, if (hasNew) foodTexture else clearTexture)
                bindTexture(2, if (oldFoodTexture != 0) oldFoodTexture else clearTexture)
                GLES20.glUniform1f(uniform(main, "uMix"), smoothstep(foodAge, 0f, 0.81f))
                drawFood(main, it, lift)
                GLES20.glUniform1f(uniform(main, "uMix"), 1f)
            }
        }
        if (!isBowl) {
            bindTexture(0, printTexture)
            place(main, 0f, lift, 0f)
            draw(main, frontPrint)
        }
        bindTexture(0, stickerTexture)
        if (isBowl) placeLid(main, lift) else carton.placeBackFlap(main, FoldPose(fold), lift)
        draw(main, if (isBowl) lidSticker else sticker)
    }

    private fun drawPaper(program: Int, lift: Float) {
        if (isBowl) {
            place(program, 0f, lift, 0f)
            draw(program, bowl)
            placeLid(program, lift)
            draw(program, lid)
        } else {
            carton.draw(program, FoldPose(fold), lift)
        }
    }

    private fun placeLid(program: Int, lift: Float) = LidPose(fold).let { place(program, it.x, it.y + lift, it.z, it.turn) }

    private fun drawFood(program: Int, mesh: Mesh, lift: Float) {
        val drop = if (foodTexture == 0) 0f else (1 - smoothstep(foodAge, 0f, 0.65f)) * (if (isBowl) 0.05f else 0.12f)
        place(program, 0f, (if (isBowl) PaperBowl.FOOD_HEIGHT else KraftBox.FOOD_HEIGHT) + drop + lift, 0f)
        draw(program, mesh)
    }

    private fun loadFood(food: BoxFood) {
        foodMesh?.let { GLES20.glDeleteBuffers(1, intArrayOf(it.buffer), 0) }
        foodMesh = mesh(food.mound?.let(KraftBox::food) ?: PaperBowl.food())
        foodTexture = texture(food.picture)
    }

    private companion object {
        const val CLOSE_SECONDS = 1.28f

        /** The food is what people want to see, so the lid opens faster than it closes. */
        const val OPEN_SECONDS = 0.95f
        const val LID_SECONDS = 0.9f

        /** The carton is drawn at 7.5 cm for one step, four times as large as the buffet. */
        const val LINEN = 4f
        const val TABLE_X = 2.7f
        const val PER_METRE = TableModel.PER_METRE * LINEN
        const val RISE = 0.34f
        val TARGET = Vec3(-0.14f, 0.5f, -0.12f)

        /** Cotton in the same sun as the carton, but darker, so the food stays the brightest thing. */
        const val FABRIC_FRAGMENT = SHADOW_LOOKUP + TOUCH + """
uniform sampler2D uPicture;
varying vec3 vPosition;
varying vec2 vPlace;
void main() {
  vec3 base = pow(texture2D(uPicture, vPlace).rgb, vec3(2.2));
  base = mix(vec3(dot(base, vec3(0.3, 0.6, 0.1))), base, 0.82);
  float touch = 1.0 - 0.75 * touching(vPosition.xz);
  float light = 0.20 + 0.42 * sunlight();
  gl_FragColor = vec4(pow(base * light * touch, vec3(1.0 / 2.2)), 1.0);
}
"""

        const val GROUND_FRAGMENT = SHADOW_LOOKUP + TOUCH + """
varying vec3 vPosition;
void main() {
  // The soft dark patch under the carton, then the shadow of the sun.
  float touch = 0.5 * touching(vPosition.xz);
  float edge = 1.0 - smoothstep(1.8, 3.0, length(vPosition.xz));
  float dark = touch + (1.0 - sunlight()) * 0.26 * edge;
  gl_FragColor = vec4(0.0, 0.0, 0.0, min(dark, 0.7));
}
"""
    }
}
