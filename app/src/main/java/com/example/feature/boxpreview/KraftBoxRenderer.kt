package com.example.feature.boxpreview

import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/** What the screen asks for. The renderer moves towards it and then stops drawing. */
internal data class BoxView(
    /** A paper bowl instead of the kraft box. */
    val bowl: Boolean = false,
    val closed: Boolean = false,
    val yaw: Float = 0.616f,
    /** Angle from straight above, so it never goes under the table. */
    val tilt: Float = 0.92f,
    val distance: Float = 6.8f,
    val food: BoxFood? = null,
    /** How far the phone leans, see [PhoneLean]. */
    val leanYaw: Float = 0f,
    val leanTilt: Float = 0f,
    /** The phone has animations switched off. */
    val instant: Boolean = false,
) {
    fun turned(yawBy: Float, tiltBy: Float, zoom: Float = 1f) = copy(
        yaw = yaw + yawBy,
        tilt = (tilt + tiltBy).coerceIn(MIN_TILT, MAX_TILT),
        distance = (distance / zoom).coerceIn(4.2f, 8f),
    )

    companion object {
        const val MIN_TILT = 0.25f
        const val MAX_TILT = (PI / 2).toFloat() - 0.05f
    }
}

/** Draws the carton or the bowl with OpenGL ES 2. Every call must come from the thread that owns the context. */
internal class KraftBoxRenderer(private val batik: () -> Bitmap, private val onClosed: () -> Unit) {
    private class Mesh(val buffer: Int, val count: Int)

    private var main = 0
    private var depth = 0
    private var ground = 0
    private var fabric = 0
    private lateinit var body: Mesh
    private lateinit var left: Mesh
    private lateinit var right: Mesh
    private lateinit var front: Mesh
    private lateinit var back: Mesh
    private lateinit var tab: Mesh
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
    private var shadowTexture = 0
    private var shadowFrame = 0
    private var shadowDepth = 0
    private var width = 1
    private var height = 1

    private var isBowl = false
    private var fold = 0f
    private var yaw = Float.NaN
    private var tilt = 0f
    private var distance = 0f
    private var leanYaw = 0f
    private var leanTilt = 0f
    private var sun = LIGHT
    private var food: BoxFood? = null
    private var foodAge = 1f
    private var bounceAge = 1f
    private var isShadowOld = true
    private var isStarted = false

    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private val camera = FloatArray(16)
    private val light = FloatArray(16)
    private val model = FloatArray(16)
    private val scratch = FloatArray(16)

    /** Builds everything on the graphics chip. A lost context needs a new renderer. */
    fun create() {
        main = program(MAIN_VERTEX, MAIN_FRAGMENT)
        depth = program(DEPTH_VERTEX, DEPTH_FRAGMENT)
        ground = program(MAIN_VERTEX, GROUND_FRAGMENT)
        fabric = program(MAIN_VERTEX, FABRIC_FRAGMENT)
        body = mesh(KraftBox.body())
        left = mesh(KraftBox.leftFlap())
        right = mesh(KraftBox.rightFlap())
        front = mesh(KraftBox.frontFlap())
        back = mesh(KraftBox.backFlap())
        tab = mesh(KraftBox.backTab())
        frontPrint = mesh(KraftBox.frontPrint())
        sticker = mesh(KraftBox.sticker())
        bowl = mesh(PaperBowl.body())
        lid = mesh(PaperBowl.lid())
        lidSticker = mesh(PaperBowl.sticker())
        floor = mesh(flat(3.2f, 3.2f, -0.012f))
        cloth = mesh(flat(KraftBox.CLOTH_X / 2, KraftBox.CLOTH_Z / 2, -0.01f))
        kraftTexture = texture(BoxPictures.kraft(), repeat = true, isOwned = true)
        printTexture = texture(BoxPictures.frontPrint(), isOwned = true)
        stickerTexture = texture(BoxPictures.sticker(), isOwned = true)
        clothTexture = texture(BoxPictures.cloth(batik()), isOwned = true)
        clearTexture = texture(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888), isOwned = true)
        createShadowMap()

        aimSun()

        check(GLES20.glGetError() == GLES20.GL_NO_ERROR) { "The graphics chip refused the carton" }
    }

    /** The lamp stays in the room while the phone leans, so shine and shadow move over the carton. */
    private fun aimSun() {
        sun = Vec3(LIGHT.x + leanYaw * SUN_REACH, LIGHT.y, LIGHT.z - leanTilt * SUN_REACH).unit()
        Matrix.setLookAtM(view, 0, sun.x * 6, sun.y * 6 + 0.7f, sun.z * 6, 0f, 0.7f, 0f, 0f, 1f, 0f)
        Matrix.orthoM(projection, 0, -SHADOW_REACH, SHADOW_REACH, -SHADOW_REACH, SHADOW_REACH, 2f, 10f)
        Matrix.multiplyMM(light, 0, projection, 0, view, 0)
    }

    fun resize(width: Int, height: Int) {
        this.width = maxOf(1, width)
        this.height = maxOf(1, height)
    }

    /** Moves by [seconds] and draws. Returns true while something still moves. */
    fun draw(wanted: BoxView, seconds: Float): Boolean {
        val isMoving = advance(wanted, seconds)
        if (isShadowOld) {
            drawShadowMap()
            isShadowOld = false
        }
        drawScene()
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
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, shadowFrame)
        GLES20.glViewport(0, 0, SHADOW_SIZE, SHADOW_SIZE)
        GLES20.glClearColor(1f, 1f, 1f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glUseProgram(depth)
        GLES20.glUniformMatrix4fv(uniform(depth, "uCamera"), 1, false, light, 0)
        drawPaper(depth, lift = 0f)
        if (foodTexture != 0) foodMesh?.let { drawFood(depth, it, 0f) }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
    }

    private fun drawScene() {
        Matrix.perspectiveM(projection, 0, FIELD_OF_VIEW, width.toFloat() / height, 0.8f, 20f)
        val around = yaw + leanYaw
        val above = (tilt + leanTilt).coerceIn(BoxView.MIN_TILT, BoxView.MAX_TILT)
        val eye = Vec3(
            TARGET.x + distance * sin(above) * sin(around),
            TARGET.y + distance * cos(above),
            TARGET.z + distance * sin(above) * cos(around),
        )
        Matrix.setLookAtM(view, 0, eye.x, eye.y, eye.z, TARGET.x, TARGET.y, TARGET.z, 0f, 1f, 0f)
        Matrix.multiplyMM(camera, 0, projection, 0, view, 0)

        GLES20.glViewport(0, 0, width, height)
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        bindTexture(1, shadowTexture)
        // Colours leave the shaders already multiplied by their opacity, as the screen expects.
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        use(ground, eye)
        place(ground)
        draw(ground, floor)
        use(fabric, eye)
        place(fabric)
        bindTexture(0, clothTexture)
        draw(fabric, cloth)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)

        val lift = sin(PI.toFloat() * 3 * bounceAge) * (1 - bounceAge) * (1 - bounceAge) * 0.058f
        use(main, eye)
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
        if (isBowl) placeLid(main, lift) else placeBackFlap(main, FoldPose(fold), lift)
        draw(main, if (isBowl) lidSticker else sticker)
    }

    private fun drawPaper(program: Int, lift: Float) {
        if (isBowl) {
            place(program, 0f, lift, 0f)
            draw(program, bowl)
            placeLid(program, lift)
            draw(program, lid)
        } else {
            drawCarton(program, FoldPose(fold), lift)
        }
    }

    private fun placeLid(program: Int, lift: Float) = LidPose(fold).let { place(program, it.x, it.y + lift, it.z, it.turn) }

    private fun drawCarton(program: Int, pose: FoldPose, lift: Float) {
        val hinge = KraftBox.HEIGHT + lift
        place(program, 0f, lift, 0f)
        draw(program, body)
        place(program, -KraftBox.RIM_X, hinge - 0.012f, 0f, -pose.sides, aboutZ = true)
        draw(program, left)
        place(program, KraftBox.RIM_X, hinge - 0.012f, 0f, pose.sides, aboutZ = true)
        draw(program, right)
        place(program, 0f, hinge, KraftBox.RIM_Z, pose.front)
        draw(program, front)
        placeBackFlap(program, pose, lift)
        draw(program, back)
        Matrix.translateM(model, 0, 0f, KraftBox.BACK_FLAP_LENGTH + KraftBox.TAB_NECK, 0f)
        Matrix.rotateM(model, 0, degrees(pose.tab), 1f, 0f, 0f)
        GLES20.glUniformMatrix4fv(uniform(program, "uModel"), 1, false, model, 0)
        draw(program, tab)
    }

    private fun placeBackFlap(program: Int, pose: FoldPose, lift: Float) =
        place(program, 0f, KraftBox.HEIGHT + KraftBox.BACK_FLAP_LIFT + lift, -KraftBox.RIM_Z, pose.back)

    private fun drawFood(program: Int, mesh: Mesh, lift: Float) {
        val drop = if (foodTexture == 0) 0f else (1 - smoothstep(foodAge, 0f, 0.65f)) * (if (isBowl) 0.05f else 0.12f)
        place(program, 0f, (if (isBowl) PaperBowl.FOOD_HEIGHT else KraftBox.FOOD_HEIGHT) + drop + lift, 0f)
        draw(program, mesh)
    }

    private fun place(
        program: Int, x: Float = 0f, y: Float = 0f, z: Float = 0f, turn: Float = 0f, aboutZ: Boolean = false,
    ) {
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, x, y, z)
        if (turn != 0f) Matrix.rotateM(model, 0, degrees(turn), if (aboutZ) 0f else 1f, 0f, if (aboutZ) 1f else 0f)
        GLES20.glUniformMatrix4fv(uniform(program, "uModel"), 1, false, model, 0)
    }

    private fun use(program: Int, eye: Vec3) {
        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(uniform(program, "uCamera"), 1, false, camera, 0)
        GLES20.glUniformMatrix4fv(uniform(program, "uLight"), 1, false, light, 0)
        GLES20.glUniform3f(uniform(program, "uEye"), eye.x, eye.y, eye.z)
        GLES20.glUniform3f(uniform(program, "uSun"), sun.x, sun.y, sun.z)
        GLES20.glUniform1f(uniform(program, "uRound"), if (isBowl) 1f else 0f)
        GLES20.glUniform1i(uniform(program, "uPicture"), 0)
        GLES20.glUniform1i(uniform(program, "uShadow"), 1)
        GLES20.glUniform1i(uniform(program, "uOldPicture"), 2)
    }

    private fun draw(program: Int, mesh: Mesh) {
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, mesh.buffer)
        var offset = 0
        ATTRIBUTES.forEachIndexed { index, (_, size) ->
            if (program == depth && index > 0) {
                GLES20.glDisableVertexAttribArray(index)
            } else {
                GLES20.glEnableVertexAttribArray(index)
                GLES20.glVertexAttribPointer(index, size, GLES20.GL_FLOAT, false, MeshBuilder.STRIDE * 4, offset * 4)
            }
            offset += size
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.count)
    }

    private fun loadFood(food: BoxFood) {
        foodMesh?.let { GLES20.glDeleteBuffers(1, intArrayOf(it.buffer), 0) }
        foodMesh = mesh(food.mound?.let(KraftBox::food) ?: PaperBowl.food())
        foodTexture = texture(food.picture)
    }

    private fun mesh(data: FloatArray): Mesh {
        val id = IntArray(1)
        GLES20.glGenBuffers(1, id, 0)
        val bytes = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(data)
        bytes.position(0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, id[0])
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, data.size * 4, bytes, GLES20.GL_STATIC_DRAW)
        return Mesh(id[0], data.size / MeshBuilder.STRIDE)
    }

    private fun flat(reachX: Float, reachZ: Float, y: Float) = MeshBuilder().apply {
        for ((x, z) in listOf(-1f to 1f, 1f to 1f, 1f to -1f, -1f to 1f, 1f to -1f, -1f to -1f)) {
            vertex(Vec3(x * reachX, y, z * reachZ), Vec3(0f, 1f, 0f), (x + 1) / 2, (z + 1) / 2, floatArrayOf(1f, 1f, 1f), 0f)
        }
    }.build()

    /** All sizes are powers of two, which old graphics chips need for repeating and for mipmaps. */
    private fun texture(bitmap: Bitmap, repeat: Boolean = false, isOwned: Boolean = false): Int {
        val id = IntArray(1)
        GLES20.glGenTextures(1, id, 0)
        bindTexture(0, id[0])
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        filter(GLES20.GL_LINEAR_MIPMAP_LINEAR, GLES20.GL_LINEAR, if (repeat) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE)
        if (isOwned) bitmap.recycle()
        return id[0]
    }

    private fun filter(small: Int, large: Int, wrap: Int) {
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, small)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, large)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
    }

    private fun bindTexture(unit: Int, texture: Int) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + unit)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
    }

    private fun createShadowMap() {
        val id = IntArray(1)
        GLES20.glGenTextures(1, id, 0)
        shadowTexture = id[0]
        bindTexture(1, shadowTexture)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, SHADOW_SIZE, SHADOW_SIZE, 0,
            GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null,
        )
        filter(GLES20.GL_NEAREST, GLES20.GL_NEAREST, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glGenRenderbuffers(1, id, 0)
        shadowDepth = id[0]
        GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, shadowDepth)
        GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, GLES20.GL_DEPTH_COMPONENT16, SHADOW_SIZE, SHADOW_SIZE)
        GLES20.glGenFramebuffers(1, id, 0)
        shadowFrame = id[0]
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, shadowFrame)
        GLES20.glFramebufferTexture2D(
            GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, shadowTexture, 0,
        )
        GLES20.glFramebufferRenderbuffer(
            GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT, GLES20.GL_RENDERBUFFER, shadowDepth,
        )
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
    }

    private val uniforms = HashMap<String, Int>()

    private fun uniform(program: Int, name: String): Int =
        uniforms.getOrPut("$program $name") { GLES20.glGetUniformLocation(program, name) }

    private fun program(vertex: String, fragment: String): Int {
        uniforms.clear()
        val id = GLES20.glCreateProgram()
        for ((type, source) in listOf(GLES20.GL_VERTEX_SHADER to vertex, GLES20.GL_FRAGMENT_SHADER to PRECISION + fragment)) {
            val shader = GLES20.glCreateShader(type)
            GLES20.glShaderSource(shader, source)
            GLES20.glCompileShader(shader)
            GLES20.glAttachShader(id, shader)
            GLES20.glDeleteShader(shader)
        }
        ATTRIBUTES.forEachIndexed { index, (name, _) -> GLES20.glBindAttribLocation(id, index, name) }
        GLES20.glLinkProgram(id)
        val status = IntArray(1)
        GLES20.glGetProgramiv(id, GLES20.GL_LINK_STATUS, status, 0)
        check(status[0] == GLES20.GL_TRUE) { "Shader: ${GLES20.glGetProgramInfoLog(id)}" }
        return id
    }

    private fun degrees(radians: Float) = radians * 180 / PI.toFloat()

    private companion object {
        const val CLOSE_SECONDS = 1.28f

        /** The food is what people want to see, so the lid opens faster than it closes. */
        const val OPEN_SECONDS = 0.95f
        const val LID_SECONDS = 0.9f
        const val FIELD_OF_VIEW = 37.8f
        const val SHADOW_SIZE = 1024
        const val SHADOW_REACH = 2.7f
        val TARGET = Vec3(-0.14f, 0.5f, -0.12f)
        val LIGHT = Vec3(-2.8f, 5f, 3f).unit()
        const val SUN_REACH = 0.7f
        val ATTRIBUTES = listOf("aPosition" to 3, "aNormal" to 3, "aPlace" to 2, "aColour" to 3, "aGloss" to 1)

        const val PRECISION = """
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
"""

        const val DEPTH_VERTEX = """
attribute vec3 aPosition;
uniform mat4 uCamera;
uniform mat4 uModel;
varying float vDepth;
void main() {
  gl_Position = uCamera * uModel * vec4(aPosition, 1.0);
  vDepth = gl_Position.z * 0.5 + 0.5;
}
"""

        const val DEPTH_FRAGMENT = """
varying float vDepth;
void main() {
  vec3 parts = fract(vDepth * vec3(1.0, 255.0, 65025.0));
  parts.xy -= parts.yz / 255.0;
  gl_FragColor = vec4(parts, 1.0);
}
"""

        const val MAIN_VERTEX = """
attribute vec3 aPosition;
attribute vec3 aNormal;
attribute vec2 aPlace;
attribute vec3 aColour;
attribute float aGloss;
uniform mat4 uCamera;
uniform mat4 uLight;
uniform mat4 uModel;
varying vec3 vPosition;
varying vec3 vNormal;
varying vec2 vPlace;
varying vec3 vColour;
varying float vGloss;
varying vec3 vShadow;
void main() {
  vec4 position = uModel * vec4(aPosition, 1.0);
  vPosition = position.xyz;
  vNormal = mat3(uModel[0].xyz, uModel[1].xyz, uModel[2].xyz) * aNormal;
  vPlace = aPlace;
  vColour = aColour;
  vGloss = aGloss;
  vShadow = (uLight * vec4(position.xyz + vNormal * 0.018, 1.0)).xyz * 0.5 + 0.5;
  gl_Position = uCamera * position;
}
"""

        const val SHADOW_LOOKUP = """
uniform sampler2D uShadow;
varying vec3 vShadow;
float lit(vec2 place) {
  float nearest = dot(texture2D(uShadow, place).rgb, vec3(1.0, 1.0 / 255.0, 1.0 / 65025.0));
  return step(vShadow.z - 0.0012, nearest);
}
float sunlight() {
  float sum = 0.0;
  for (int x = -2; x <= 2; x++) {
    for (int y = -2; y <= 2; y++) {
      sum += lit(vShadow.xy + vec2(float(x), float(y)) * 1.7 / 1024.0);
    }
  }
  return sum / 25.0;
}
"""

        /** How dark it is right beside the base: square for the carton, round for the bowl. */
        const val TOUCH = """
uniform float uRound;
float touching(vec2 place) {
  float square = length(max(abs(place) - vec2(0.85, 0.55), 0.0));
  float beside = mix(square, max(length(place) - 0.62, 0.0), uRound);
  return exp(-beside * beside * 9.0);
}
"""

        const val MAIN_FRAGMENT = SHADOW_LOOKUP + """
uniform sampler2D uPicture;
uniform sampler2D uOldPicture;
uniform float uMix;
uniform vec3 uEye;
uniform vec3 uSun;
varying vec3 vPosition;
varying vec3 vNormal;
varying vec2 vPlace;
varying vec3 vColour;
varying float vGloss;
void main() {
  vec4 picture = texture2D(uPicture, vPlace);
  if (uMix < 1.0) picture = mix(texture2D(uOldPicture, vPlace), picture, uMix);
  if (picture.a < 0.02) discard;
  vec3 base = pow(picture.rgb / picture.a, vec3(2.2)) * vColour;
  vec3 normal = normalize(vNormal);
  vec3 eye = normalize(uEye - vPosition);
  float shade = sunlight();
  float facing = max(dot(normal, uSun), 0.0) * shade;
  vec3 sky = mix(vec3(0.40, 0.29, 0.22), vec3(0.60, 0.57, 0.53), normal.y * 0.5 + 0.5);
  float shine = pow(max(dot(normal, normalize(uSun + eye)), 0.0), 26.0) * vGloss * 0.16 * shade;
  vec3 colour = base * (sky + vec3(0.92, 0.85, 0.76) * facing) + shine;
  gl_FragColor = vec4(pow(colour, vec3(1.0 / 2.2)) * picture.a, picture.a);
}
"""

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
