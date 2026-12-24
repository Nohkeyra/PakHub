package com.example.feature.boxpreview

import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp

/** What the screen asks for. The renderer moves towards it and then stops drawing. */
internal data class BoxView(
    /** A paper bowl instead of the kraft box. */
    val bowl: Boolean = false,
    val closed: Boolean = false,
    val yaw: Float = 0.616f,
    /** Angle from straight above, so it never goes under the table. */
    val tilt: Float = 1.12f,
    val distance: Float = DISTANCE,
    val food: BoxFood? = null,
    /** Everything on the table, for [TableRenderer] only. */
    val table: List<TableDish> = emptyList(),
    /** How far the phone leans, see [PhoneLean]. */
    val leanYaw: Float = 0f,
    val leanTilt: Float = 0f,
    /** How bright the hall is: a little darker in the dark theme. */
    val glow: Float = 1f,
    /** The phone has animations switched off. */
    val instant: Boolean = false,
) {
    fun turned(yawBy: Float, tiltBy: Float, zoom: Float = 1f) = copy(
        yaw = yaw + yawBy,
        tilt = (tilt + tiltBy).coerceIn(MIN_TILT, MAX_TILT),
        distance = (distance / zoom).coerceIn(4.2f, 9.5f),
    )

    companion object {
        const val DISTANCE = 8f
        const val MIN_TILT = 0.25f
        const val MAX_TILT = (PI / 2).toFloat() - 0.05f
    }
}

/** One 3D picture on the graphics chip: what every scene shares. Every call must come from the thread that owns the context. */
internal abstract class GlScene {
    class Mesh(val buffer: Int, val count: Int)

    protected var main = 0
    protected var depth = 0
    var width = 1
        private set
    var height = 1
        private set
    private var shadowTexture = 0
    private var shadowFrame = 0
    private var shadowSize = 0
    private var sun = LIGHT

    /** Everything that is placed stands here. */
    var origin = Vec3(0f, 0f, 0f)

    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private val camera = FloatArray(16)
    private val light = FloatArray(16)
    private val model = FloatArray(16)
    private val uniforms = HashMap<String, Int>()

    /** Builds everything on the graphics chip. A lost context needs a new scene. */
    abstract fun create()

    /** Moves by [seconds] and draws. Returns true while something still moves. */
    abstract fun draw(wanted: BoxView, seconds: Float): Boolean

    fun resize(width: Int, height: Int) {
        this.width = maxOf(1, width)
        this.height = maxOf(1, height)
    }

    protected fun createPrograms() {
        main = program(MAIN_VERTEX, MAIN_FRAGMENT)
        depth = program(DEPTH_VERTEX, DEPTH_FRAGMENT)
    }

    protected fun aimSun(leanYaw: Float, leanTilt: Float, eye: Float, height: Float, reach: Float, near: Float, far: Float) {
        sun = Vec3(LIGHT.x + leanYaw * SUN_REACH, LIGHT.y, LIGHT.z - leanTilt * SUN_REACH).unit()
        Matrix.setLookAtM(view, 0, sun.x * eye, sun.y * eye + height, sun.z * eye, 0f, height, 0f, 0f, 1f, 0f)
        Matrix.orthoM(projection, 0, -reach, reach, -reach, reach, near, far)
        Matrix.multiplyMM(light, 0, projection, 0, view, 0)
    }

    /** Until [endShadowMap], [depth] draws how far everything is from the lamp. */
    protected fun startShadowMap() {
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, shadowFrame)
        GLES20.glViewport(0, 0, shadowSize, shadowSize)
        GLES20.glClearColor(1f, 1f, 1f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glUseProgram(depth)
        GLES20.glUniformMatrix4fv(uniform(depth, "uCamera"), 1, false, light, 0)
    }

    protected fun endShadowMap() = GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)

    /**
     * Sets the camera of [program]. [rise] lifts the horizon in the picture and keeps every upright line straight,
     * as the lens of an architect does.
     */
    fun lookAt(program: Int, eye: Vec3, target: Vec3, rise: Float, near: Float, far: Float) {
        aim(eye, target, rise, near, far)
        GLES20.glUniformMatrix4fv(uniform(program, "uCamera"), 1, false, camera, 0)
    }

    private fun aim(eye: Vec3, target: Vec3, rise: Float, near: Float, far: Float) {
        Matrix.perspectiveM(projection, 0, FIELD_OF_VIEW, width.toFloat() / height, near, far)
        projection[9] += rise
        Matrix.setLookAtM(view, 0, eye.x, eye.y, eye.z, target.x, target.y, target.z, 0f, 1f, 0f)
        Matrix.multiplyMM(camera, 0, projection, 0, view, 0)
    }

    /** Starts a new picture; [background] is drawn first and fills it. */
    protected fun startScene(eye: Vec3, target: Vec3, rise: Float, near: Float, far: Float, background: () -> Unit) {
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        background()
        aim(eye, target, rise, near, far)
        GLES20.glViewport(0, 0, width, height)
        bindTexture(1, shadowTexture)
        // Colours leave the shaders already multiplied by their opacity, as the screen expects.
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
    }

    fun place(
        program: Int, x: Float = 0f, y: Float = 0f, z: Float = 0f, turn: Float = 0f, aboutZ: Boolean = false,
        scale: Vec3? = null,
    ) {
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, origin.x + x, origin.y + y, origin.z + z)
        if (turn != 0f) Matrix.rotateM(model, 0, degrees(turn), if (aboutZ) 0f else 1f, 0f, if (aboutZ) 1f else 0f)
        scale?.let { Matrix.scaleM(model, 0, it.x, it.y, it.z) }
        GLES20.glUniformMatrix4fv(uniform(program, "uModel"), 1, false, model, 0)
    }

    fun use(program: Int, eye: Vec3, isRound: Boolean = false) {
        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(uniform(program, "uCamera"), 1, false, camera, 0)
        GLES20.glUniformMatrix4fv(uniform(program, "uLight"), 1, false, light, 0)
        GLES20.glUniform3f(uniform(program, "uEye"), eye.x, eye.y, eye.z)
        GLES20.glUniform3f(uniform(program, "uSun"), sun.x, sun.y, sun.z)
        GLES20.glUniform1f(uniform(program, "uRound"), if (isRound) 1f else 0f)
        GLES20.glUniform1i(uniform(program, "uPicture"), 0)
        GLES20.glUniform1i(uniform(program, "uShadow"), 1)
        GLES20.glUniform1i(uniform(program, "uOldPicture"), 2)
    }

    fun draw(program: Int, mesh: Mesh) {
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

    fun mesh(data: FloatArray): Mesh {
        val id = IntArray(1)
        GLES20.glGenBuffers(1, id, 0)
        val bytes = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(data)
        bytes.position(0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, id[0])
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, data.size * 4, bytes, GLES20.GL_STATIC_DRAW)
        return Mesh(id[0], data.size / MeshBuilder.STRIDE)
    }

    fun flat(reachX: Float, reachZ: Float, y: Float) = MeshBuilder().apply {
        for ((x, z) in listOf(-1f to 1f, 1f to 1f, 1f to -1f, -1f to 1f, 1f to -1f, -1f to -1f)) {
            vertex(Vec3(x * reachX, y, z * reachZ), Vec3(0f, 1f, 0f), (x + 1) / 2, (z + 1) / 2, floatArrayOf(1f, 1f, 1f), 0f)
        }
    }.build()

    /** All sizes are powers of two, which old graphics chips need for repeating and for mipmaps. */
    fun texture(bitmap: Bitmap, repeat: Boolean = false, isOwned: Boolean = false): Int {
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

    fun bindTexture(unit: Int, texture: Int) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + unit)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
    }

    /** [size] is the number of dots on each side. */
    protected fun createShadowMap(size: Int) {
        shadowSize = size
        val target = target(size, size, GLES20.GL_NEAREST)
        shadowTexture = target.texture
        shadowFrame = target.frame
    }

    class Target(val frame: Int, val texture: Int, val depth: Int)

    /** A picture to draw into, that can be used as a texture afterwards. */
    fun target(width: Int, height: Int, look: Int): Target {
        val id = IntArray(1)
        GLES20.glGenTextures(1, id, 0)
        val texture = id[0]
        bindTexture(1, texture)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null,
        )
        filter(look, look, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glGenRenderbuffers(1, id, 0)
        val depth = id[0]
        GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, depth)
        GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, GLES20.GL_DEPTH_COMPONENT16, width, height)
        GLES20.glGenFramebuffers(1, id, 0)
        val frame = id[0]
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, frame)
        GLES20.glFramebufferTexture2D(
            GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, texture, 0,
        )
        GLES20.glFramebufferRenderbuffer(GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT, GLES20.GL_RENDERBUFFER, depth)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        return Target(frame, texture, depth)
    }

    fun uniform(program: Int, name: String): Int =
        uniforms.getOrPut("$program $name") { GLES20.glGetUniformLocation(program, name) }

    fun program(vertex: String, fragment: String): Int {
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

    /** Places a part that hangs on the part placed last. */
    fun placeOn(program: Int, up: Float, turn: Float) {
        Matrix.translateM(model, 0, 0f, up, 0f)
        Matrix.rotateM(model, 0, degrees(turn), 1f, 0f, 0f)
        GLES20.glUniformMatrix4fv(uniform(program, "uModel"), 1, false, model, 0)
    }

    companion object {
        const val FIELD_OF_VIEW = 37.8f
        private val LIGHT = Vec3(-2.8f, 5f, 3f).unit()
        private const val SUN_REACH = 0.7f
        private val ATTRIBUTES = listOf("aPosition" to 3, "aNormal" to 3, "aPlace" to 2, "aColour" to 3, "aGloss" to 1)

        private const val PRECISION = """
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
"""

        private const val DEPTH_VERTEX = """
attribute vec3 aPosition;
uniform mat4 uCamera;
uniform mat4 uModel;
varying float vDepth;
void main() {
  gl_Position = uCamera * uModel * vec4(aPosition, 1.0);
  vDepth = gl_Position.z * 0.5 + 0.5;
}
"""

        private const val DEPTH_FRAGMENT = """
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
  // Outside the shadow picture everything is in the light.
  vec2 inside = step(abs(place - 0.5), vec2(0.5));
  return max(step(vShadow.z - 0.0012, nearest), 1.0 - inside.x * inside.y);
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

        /** Only the shadow of the lamp, for a floor that is already in the picture. */
        const val SHADOW_FRAGMENT = SHADOW_LOOKUP + """
varying vec2 vPlace;
void main() {
  float edge = 1.0 - smoothstep(0.6, 1.0, length(vPlace * 2.0 - 1.0));
  gl_FragColor = vec4(0.0, 0.0, 0.0, (1.0 - sunlight()) * 0.42 * edge);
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

        private const val MAIN_FRAGMENT = SHADOW_LOOKUP + """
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
  if (vGloss > 4.5) {
    // Steel shows the room: a dark floor, a warm wall and a bright lamp above.
    vec3 seen = reflect(-eye, normal);
    float up = seen.y + 0.12 * seen.x;
    vec3 room = mix(vec3(0.035, 0.028, 0.024), vec3(0.42, 0.37, 0.33), smoothstep(-0.35, 0.25, up));
    room = mix(room, vec3(0.13, 0.115, 0.105), smoothstep(0.25, 0.45, up));
    room = mix(room, vec3(1.05, 1.0, 0.94), smoothstep(0.55, 0.92, up));
    float lamp = pow(max(dot(seen, uSun), 0.0), 40.0) * shade;
    colour = vColour * (room * (0.55 + 0.45 * shade) + lamp * 0.9);
  }
  gl_FragColor = vec4(pow(colour, vec3(1.0 / 2.2)) * picture.a, picture.a);
}
"""
    }
}
