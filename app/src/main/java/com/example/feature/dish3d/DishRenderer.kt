package com.example.feature.dish3d

import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.Matrix
import com.example.core.scene3d.GlScene
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** The pictures of one dish, read when the drawing thread needs them. */
internal class DishPictures(val dish: DishPieces, val sheet: Bitmap, val rice: Bitmap?)

/** Draws a dish that comes apart, on nothing: the card and the page behind it stay in sight. */
internal class DishRenderer(private val read: () -> DishPictures) : GlScene<DishView>() {
    private class Part(val mesh: Mesh, val order: Int, val count: Int, val piece: DishPieces.Piece?)
    private class SideShell(val mesh: Mesh, val order: Int, val count: Int, val localX: Float, val localY: Float, val localZ: Float)

    private lateinit var motion: DishMotion
    private lateinit var dish: DishPieces
    private var parts = emptyList<Part>()
    private var sideShells = emptyList<SideShell>()
    private var program = 0
    private var shadowProgram = 0
    private var flatProgram = 0
    /** A drink as pictured, and the stream that falls: flat, and as clear at the edges as their pictures. */
    private var cup: Part? = null
    private var stream: Part? = null
    private var sheetWidth = 1f
    private var sheetHeight = 1f
    private var shadowQuad = 0
    private var sheet = 0
    private var rice = 0
    private var seconds = 0f
    private val projection = FloatArray(16)
    private val model = FloatArray(16)
    private val vesselModel = FloatArray(16)
    private val shadowModel = FloatArray(16)

    override fun create() {
        val pictures = read()
        dish = pictures.dish
        motion = DishMotion(dish)
        program = program(VERTEX, FRAGMENT)
        shadowProgram = program(SHADOW_VERTEX, SHADOW_FRAGMENT)
        shadowQuad = createQuad()
        flatProgram = program(FLAT_VERTEX, FLAT_FRAGMENT)
        val bitmap = pictures.sheet
        sheetWidth = bitmap.width.toFloat()
        sheetHeight = bitmap.height.toFloat()
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val flat = Sheet(pixels, bitmap.width, bitmap.height)
        cup = dish.vessel.cup?.let { part(PieceMesh.vessel(dish.vessel), null) }
        stream = dish.pour?.let { part(PieceMesh.card(it.tall * it.cut.width / it.cut.height, 0f, it.tall), null) }
        parts = listOfNotNull(
            if (dish.vessel.isCup) null else part(PieceMesh.vessel(dish.vessel), null),
            dish.vessel.gravy?.let { part(PieceMesh.gravy(dish.vessel, it, flat), null) },
        ) + dish.pieces.map { piece ->
            val solid = if (piece.isFlat) {
                PieceMesh.card(piece.width, -piece.height / 2, piece.height / 2)
            } else {
                PieceMesh.of(piece, flat, dish.vessel.seenFrom)
            }
            part(solid, piece)
        }

        // Build empty ceramic ramekin shells seated on the plate for side bowls (e.g. dalcha, acar, sambal, dhal).
        sideShells = if (!dish.vessel.isBowl) {
            dish.pieces.filter { PieceMesh.isSideBowl(it) }.map { piece ->
                val radius = min(piece.width, piece.height) * 0.46f
                var dx = piece.x - dish.vessel.x
                var dz = (piece.y - dish.vessel.y) / max(0.28f, dish.vessel.seenFrom)
                val maxDist = max(0f, dish.vessel.radius * 0.94f - radius)
                val dist = hypot(dx, dz)
                if (dist > maxDist && dist > 0.001f) {
                    val k = maxDist / dist
                    dx *= k
                    dz *= k
                }
                val floorY = -0.082f * dish.vessel.radius + 0.68f * radius
                val solid = PieceMesh.ramekin(radius)
                val p = part(solid, piece)
                SideShell(p.mesh, p.order, p.count, dx, floorY, dz)
            }
        } else {
            emptyList()
        }

        sheet = texture(bitmap, isOwned = true)
        rice = pictures.rice?.let { texture(it, repeat = true, isOwned = true) } ?: 0
        check(GLES20.glGetError() == GLES20.GL_NO_ERROR) { "The graphics chip refused the dish" }
    }

    private fun part(solid: Solid, piece: DishPieces.Piece?): Part {
        val id = IntArray(1)
        GLES20.glGenBuffers(1, id, 0)
        val bytes = ByteBuffer.allocateDirect(solid.order.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer().put(solid.order)
        bytes.position(0)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, id[0])
        GLES20.glBufferData(GLES20.GL_ELEMENT_ARRAY_BUFFER, solid.order.size * 2, bytes, GLES20.GL_STATIC_DRAW)
        return Part(mesh(solid.corners), id[0], solid.order.size, piece)
    }

    private fun createQuad(): Int {
        val quad = floatArrayOf(
            -1f, 0f, -1f,
            1f, 0f, -1f,
            -1f, 0f, 1f,
            1f, 0f, 1f,
        )
        val id = IntArray(1)
        GLES20.glGenBuffers(1, id, 0)
        val bytes = ByteBuffer.allocateDirect(quad.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(quad)
        bytes.position(0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, id[0])
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, quad.size * 4, bytes, GLES20.GL_STATIC_DRAW)
        return id[0]
    }

    override fun draw(wanted: DishView, seconds: Float): Boolean {
        GLES20.glViewport(0, 0, width, height)
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        // While the dish is whole its picture on the card is what people see.
        if (wanted.open <= 0f) return false
        val isFloating = !wanted.instant && wanted.open > 0.72f
        if (isFloating) this.seconds += seconds

        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glUseProgram(program)
        val away = DishMotion.eyeDistance(wanted.frame)
        val angle = 2 * atan(wanted.frame.height / 2 / away) * 180 / PI.toFloat()
        Matrix.perspectiveM(projection, 0, angle, wanted.frame.width / wanted.frame.height, away * 0.3f, away * 2)
        Matrix.translateM(projection, 0, 0f, 0f, -away)
        val lit = DishMotion.smooth(wanted.open / 0.25f)
        GLES20.glUniformMatrix4fv(uniform(program, "uCamera"), 1, false, projection, 0)
        GLES20.glUniform1f(uniform(program, "uAway"), away)
        GLES20.glUniform1f(uniform(program, "uLit"), lit)
        GLES20.glUniform1i(uniform(program, "uPicture"), 0)

        val vesselPose = motion.vessel(wanted)
        vesselPose.into(vesselModel)

        // 1. Draw the main plate/bowl and gravy surface first.
        for (part in parts) {
            if (part.piece != null && part.piece.kind != DishPieces.Kind.POOL) continue
            val pose = if (part.piece == null) vesselPose else motion.piece(part.piece, wanted, this.seconds)
            drawSolid(part, pose, isRice = false, isShell = part.piece == null)
        }

        // 2. Draw empty ceramic ramekin shells seated on the plate beneath lifted side bowls.
        if (sideShells.isNotEmpty() && wanted.open > 0.03f) {
            for (shell in sideShells) {
                System.arraycopy(vesselModel, 0, model, 0, 16)
                Matrix.translateM(model, 0, shell.localX, shell.localY, shell.localZ)
                bindTexture(0, sheet)
                GLES20.glUniform1f(uniform(program, "uGrain"), 0f)
                GLES20.glUniform1f(uniform(program, "uThin"), 1f)
                GLES20.glUniform1f(uniform(program, "uBase"), 0.56f)
                GLES20.glUniform1f(uniform(program, "uGlossBoost"), 0.24f)
                GLES20.glUniformMatrix4fv(uniform(program, "uModel"), 1, false, model, 0)
                bind(shell.mesh)
                GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, shell.order)
                GLES20.glDrawElements(GLES20.GL_TRIANGLES, shell.count, GLES20.GL_UNSIGNED_SHORT, 0)
            }
        }

        // 3. Draw soft grounded contact shadows projected onto the plate/bowl surface.
        drawContactShadows(wanted, vesselPose)

        // 4. Draw all floating ingredients with warm studio lighting & ambient hover.
        GLES20.glUseProgram(program)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
        for (part in parts) {
            val piece = part.piece ?: continue
            if (piece.kind == DishPieces.Kind.POOL || piece.isFlat) continue
            val pose = motion.piece(piece, wanted, this.seconds)
            val isRice = piece.kind == DishPieces.Kind.DOME
            drawSolid(part, pose, isRice = isRice, isShell = false)
        }
        drawFlat(wanted, vesselPose)
        return isFloating
    }

    private fun drawSolid(part: Part, pose: Pose, isRice: Boolean, isShell: Boolean) {
        bindTexture(0, if (isRice) rice else sheet)
        GLES20.glUniform1f(uniform(program, "uGrain"), if (isRice) 1f else 0f)
        GLES20.glUniform1f(uniform(program, "uThin"), pose.thin)
        GLES20.glUniform1f(uniform(program, "uBase"), if (isShell) 0.57f else if (isRice) 0.54f else 0.62f)
        GLES20.glUniform1f(
            uniform(program, "uGlossBoost"),
            when {
                part.piece?.kind == DishPieces.Kind.POOL -> 0.34f
                isShell -> 0.22f
                isRice -> 0.08f
                else -> 0.16f
            },
        )
        pose.into(model)
        GLES20.glUniformMatrix4fv(uniform(program, "uModel"), 1, false, model, 0)
        bind(part.mesh)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, part.order)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, part.count, GLES20.GL_UNSIGNED_SHORT, 0)
    }

    /** The cup, the stream and the other liquids, drawn last so that their soft edges lie over what is behind them. */
    private fun drawFlat(wanted: DishView, vesselPose: Pose) {
        val cupCut = dish.vessel.cup
        val pour = dish.pour
        val liquids = parts.filter { it.piece?.isFlat == true }
        if (cupCut == null && pour == null && liquids.isEmpty()) return
        GLES20.glUseProgram(flatProgram)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)
        bindTexture(0, sheet)
        GLES20.glUniformMatrix4fv(uniform(flatProgram, "uCamera"), 1, false, projection, 0)
        GLES20.glUniform1i(uniform(flatProgram, "uPicture"), 0)

        fun show(part: Part, cut: DishPieces.Cut, shown: Float, strength: Float) {
            GLES20.glUniform4f(
                uniform(flatProgram, "uRect"),
                cut.x / sheetWidth, cut.y / sheetHeight, cut.width / sheetWidth, cut.height / sheetHeight,
            )
            GLES20.glUniform1f(uniform(flatProgram, "uShown"), shown)
            GLES20.glUniform1f(uniform(flatProgram, "uStrength"), strength)
            GLES20.glUniformMatrix4fv(uniform(flatProgram, "uModel"), 1, false, model, 0)
            bind(part.mesh)
            GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, part.order)
            GLES20.glDrawElements(GLES20.GL_TRIANGLES, part.count, GLES20.GL_UNSIGNED_SHORT, 0)
        }

        cup?.let {
            vesselPose.into(model)
            show(it, cupCut!!, shown = 1.01f, strength = 1f)
        }
        for (part in liquids) {
            val piece = part.piece ?: continue
            motion.piece(piece, wanted, this.seconds).into(model)
            show(part, piece.cut ?: continue, shown = 1.01f, strength = 1f)
        }
        val falls = stream
        val fallen = DishMotion.smooth((wanted.open - 0.3f) / 0.6f)
        if (falls != null && pour != null && fallen > 0f) {
            // It lands where the soup or the drink lies.
            val own = floatArrayOf(
                pour.foot?.let { it.first - DishPieces.PICTURE / 2 } ?: 0f,
                pour.foot?.let { DishPieces.PICTURE / 2 - it.second } ?: -dish.vessel.surface.second * dish.vessel.radius,
                0f, 1f,
            )
            vesselPose.into(model)
            val foot = FloatArray(4)
            Matrix.multiplyMV(foot, 0, model, 0, own, 0)
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, foot[0], foot[1], foot[2] + 2f)
            Matrix.scaleM(model, 0, vesselPose.scale, vesselPose.scale, vesselPose.scale)
            show(falls, pour.cut, shown = fallen, strength = min(1f, fallen * 3f))
        }
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawContactShadows(wanted: DishView, vesselPose: Pose) {
        // A cup stands on nothing that could take a shadow.
        if (dish.vessel.isCup) return
        val shadowStrength = DishMotion.smooth(wanted.open / 0.18f)
        if (shadowStrength <= 0.01f) return

        GLES20.glUseProgram(shadowProgram)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)
        GLES20.glUniformMatrix4fv(uniform(shadowProgram, "uCamera"), 1, false, projection, 0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, shadowQuad)
        val posLoc = GLES20.glGetAttribLocation(shadowProgram, "aPosition")
        if (posLoc < 0) return
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, 12, 0)

        val floorY = (if (dish.vessel.isBowl) -dish.vessel.surface.second + 0.025f else -0.072f) * dish.vessel.radius
        val maxSpread = dish.vessel.radius * 0.78f
        val unit = max(0.001f, wanted.frame.unit)
        val keyShiftX = 14f
        val keyShiftZ = 10f

        for (part in parts) {
            val piece = part.piece ?: continue
            if (piece.kind == DishPieces.Kind.POOL) continue
            val pose = motion.piece(piece, wanted, this.seconds)
            val risePx = max(0f, pose.at.y - vesselPose.at.y)
            val heightNorm = (risePx / (320f * unit)).coerceIn(0f, 1.4f)
            val alpha = shadowStrength * (0.36f / (1f + heightNorm * 2.2f))
            if (alpha < 0.02f) continue

            // Project piece offset onto the plate floor with a soft upper-left key light offset.
            val homeDx = piece.x - dish.vessel.x
            val homeDz = (piece.y - dish.vessel.y) / max(0.28f, dish.vessel.seenFrom)
            val driftX = (pose.at.x - vesselPose.at.x) / max(0.01f, vesselPose.scale)
            var sx = DishMotion.mix(homeDx, driftX * 0.42f, DishMotion.smooth(wanted.open)) + keyShiftX * heightNorm
            var sz = homeDz + keyShiftZ * heightNorm
            val dist = hypot(sx, sz)
            if (dist > maxSpread && dist > 0.001f) {
                val clamp = maxSpread / dist
                sx *= clamp
                sz *= clamp
            }
            val sizeBoost = 1f + heightNorm * 0.55f
            val rx = max(14f, piece.width * 0.56f * sizeBoost)
            val rz = max(14f, piece.height * 0.56f * sizeBoost)

            System.arraycopy(vesselModel, 0, shadowModel, 0, 16)
            Matrix.translateM(shadowModel, 0, sx, floorY, sz)
            Matrix.scaleM(shadowModel, 0, rx, 1f, rz)
            GLES20.glUniformMatrix4fv(uniform(shadowProgram, "uModel"), 1, false, shadowModel, 0)
            GLES20.glUniform1f(uniform(shadowProgram, "uAlpha"), alpha.coerceIn(0f, 0.4f))
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        }
        GLES20.glDisableVertexAttribArray(posLoc)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    companion object {
        /** The place of a part as the graphics chip takes it. */
        fun Pose.into(model: FloatArray) {
            fun degrees(radians: Float) = radians * 180 / PI.toFloat()
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, at.x, at.y, at.z)
            if (isStanding) {
                Matrix.rotateM(model, 0, degrees(turnX), 1f, 0f, 0f)
                Matrix.rotateM(model, 0, degrees(turnY), 0f, 1f, 0f)
            } else {
                Matrix.rotateM(model, 0, degrees(turnY), 0f, 1f, 0f)
                Matrix.rotateM(model, 0, degrees(turnX), 1f, 0f, 0f)
            }
            Matrix.rotateM(model, 0, degrees(turnZ), 0f, 0f, 1f)
            Matrix.scaleM(model, 0, scale, scale, scale)
        }

        const val VERTEX = """
attribute vec3 aPosition;
attribute vec3 aNormal;
attribute vec2 aPlace;
attribute vec3 aColour;
attribute float aGloss;
uniform mat4 uCamera;
uniform mat4 uModel;
uniform float uThin;
varying vec3 vPosition;
varying vec3 vNormal;
varying vec3 vOwnPlace;
varying vec3 vOwnNormal;
varying vec2 vPlace;
varying vec4 vColour;
void main() {
  vec4 position = uModel * vec4(aPosition.xy, aPosition.z * uThin, 1.0);
  vPosition = position.xyz;
  vNormal = mat3(uModel[0].xyz, uModel[1].xyz, uModel[2].xyz) * vec3(aNormal.xy, aNormal.z / uThin);
  vOwnPlace = aPosition;
  vOwnNormal = aNormal;
  vPlace = aPlace;
  vColour = vec4(aColour, aGloss);
  gl_Position = uCamera * position;
}
"""

        /** Warm studio key light, gentle amber table bounce, crisp rim light, and food-friendly specular sheen. */
        const val FRAGMENT = """
uniform sampler2D uPicture;
uniform float uAway;
uniform float uLit;
uniform float uGrain;
uniform float uBase;
uniform float uGlossBoost;
varying vec3 vPosition;
varying vec3 vNormal;
varying vec3 vOwnPlace;
varying vec3 vOwnNormal;
varying vec2 vPlace;
varying vec4 vColour;
void main() {
  vec3 colour;
  if (uGrain > 0.5) {
    vec3 share = pow(max(abs(normalize(vOwnNormal)), vec3(0.0001)), vec3(5.0));
    share /= share.x + share.y + share.z;
    colour = texture2D(uPicture, vOwnPlace.zy / 90.0).rgb * share.x
        + texture2D(uPicture, vOwnPlace.xz / 90.0).rgb * share.y
        + texture2D(uPicture, vOwnPlace.xy / 90.0).rgb * share.z;
    colour = pow(max(colour, vec3(0.0001)), vec3(1.55)) * 1.14;
  } else {
    vec4 picture = texture2D(uPicture, vPlace);
    colour = mix(picture.rgb / max(picture.a, 0.05), vColour.rgb, vColour.a);
  }
  vec3 normal = normalize(vNormal);
  vec3 eye = normalize(vec3(0.0, 0.0, uAway) - vPosition);
  float key = max(dot(normal, normalize(vec3(-0.42, 0.72, 0.58))), 0.0);
  float bounce = max(-normal.y, 0.0) * 0.18;
  float fresnel = pow(max(1.0 - max(dot(normal, eye), 0.0), 0.0001), 2.8);
  vec3 litColour = colour * (uBase + 0.52 * key)
      + colour * vec3(1.06, 0.94, 0.78) * bounce
      + vec3(1.0, 0.93, 0.80) * (fresnel * 0.18);
  float shine = pow(max(dot(normal, normalize(vec3(-0.26, 0.50, 0.83))), 0.0001), 34.0) * uGlossBoost;
  litColour += vec3(1.0, 0.96, 0.88) * shine;
  // Subtle depth separation for parts floating slightly behind the focal plane.
  float depthFade = clamp((-vPosition.z) / max(uAway * 0.9, 1.0), 0.0, 0.12);
  litColour = mix(litColour, litColour * vec3(0.95, 0.91, 0.86), depthFade);
  gl_FragColor = vec4(mix(colour, litColour, uLit), 1.0);
}
"""

        const val FLAT_VERTEX = """
attribute vec3 aPosition;
attribute vec2 aPlace;
uniform mat4 uCamera;
uniform mat4 uModel;
uniform vec4 uRect;
varying vec2 vUv;
varying float vDown;
void main() {
  vUv = uRect.xy + aPlace * uRect.zw;
  vDown = aPlace.y;
  gl_Position = uCamera * uModel * vec4(aPosition, 1.0);
}
"""

        /** The colours come already multiplied by their opacity. [uShown] is how far down the picture has come. */
        const val FLAT_FRAGMENT = """
uniform sampler2D uPicture;
uniform float uShown;
uniform float uStrength;
varying vec2 vUv;
varying float vDown;
void main() {
  if (vDown > uShown) discard;
  gl_FragColor = texture2D(uPicture, vUv) * uStrength;
}
"""

        const val SHADOW_VERTEX = """
attribute vec3 aPosition;
uniform mat4 uCamera;
uniform mat4 uModel;
varying vec2 vUv;
void main() {
  vUv = aPosition.xz;
  gl_Position = uCamera * uModel * vec4(aPosition, 1.0);
}
"""

        const val SHADOW_FRAGMENT = """
uniform float uAlpha;
varying vec2 vUv;
void main() {
  float d = dot(vUv, vUv);
  if (d >= 1.0) discard;
  float soft = (1.0 - d) * (1.0 - d);
  gl_FragColor = vec4(0.14, 0.07, 0.02, soft * uAlpha);
}
"""
    }
}
