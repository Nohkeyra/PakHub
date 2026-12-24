package com.example.feature.dish3d

import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.Matrix
import com.example.core.scene3d.GlScene
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.atan

/** The pictures of one dish, read when the drawing thread needs them. */
internal class DishPictures(val dish: DishPieces, val sheet: Bitmap, val rice: Bitmap?)

/** Draws a dish that comes apart, on nothing: the card and the page behind it stay in sight. */
internal class DishRenderer(private val read: () -> DishPictures) : GlScene<DishView>() {
    private class Part(val mesh: Mesh, val order: Int, val count: Int, val piece: DishPieces.Piece?)

    private lateinit var motion: DishMotion
    private var parts = emptyList<Part>()
    private var program = 0
    private var sheet = 0
    private var rice = 0
    private var seconds = 0f
    private val projection = FloatArray(16)
    private val model = FloatArray(16)

    override fun create() {
        val pictures = read()
        val dish = pictures.dish
        motion = DishMotion(dish)
        program = program(VERTEX, FRAGMENT)
        val bitmap = pictures.sheet
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val flat = Sheet(pixels, bitmap.width, bitmap.height)
        parts = listOfNotNull(
            part(PieceMesh.vessel(dish.vessel), null),
            dish.vessel.gravy?.let { part(PieceMesh.gravy(dish.vessel, it, flat), null) },
        ) + dish.pieces.map { piece -> part(PieceMesh.of(piece, flat, dish.vessel.seenFrom), piece) }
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

    override fun draw(wanted: DishView, seconds: Float): Boolean {
        GLES20.glViewport(0, 0, width, height)
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        // While the dish is whole its picture on the card is what people see.
        if (wanted.open <= 0f) return false
        val isTumbling = !wanted.instant && wanted.open > 0.8f
        if (isTumbling) this.seconds += seconds

        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glUseProgram(program)
        val away = DishMotion.eyeDistance(wanted.frame)
        val angle = 2 * atan(wanted.frame.height / 2 / away) * 180 / PI.toFloat()
        Matrix.perspectiveM(projection, 0, angle, wanted.frame.width / wanted.frame.height, away * 0.3f, away * 2)
        Matrix.translateM(projection, 0, 0f, 0f, -away)
        GLES20.glUniformMatrix4fv(uniform(program, "uCamera"), 1, false, projection, 0)
        GLES20.glUniform1f(uniform(program, "uAway"), away)
        GLES20.glUniform1f(uniform(program, "uLit"), DishMotion.smooth(wanted.open / 0.25f))
        GLES20.glUniform1i(uniform(program, "uPicture"), 0)
        for (part in parts) {
            val pose = part.piece?.let { motion.piece(it, wanted, this.seconds) } ?: motion.vessel(wanted)
            val isRice = part.piece?.kind == DishPieces.Kind.DOME
            bindTexture(0, if (isRice) rice else sheet)
            GLES20.glUniform1f(uniform(program, "uGrain"), if (isRice) 1f else 0f)
            GLES20.glUniform1f(uniform(program, "uThin"), pose.thin)
            GLES20.glUniform1f(uniform(program, "uBase"), if (part.piece == null) 0.56f else if (isRice) 0.52f else 0.6f)
            pose.into(model)
            GLES20.glUniformMatrix4fv(uniform(program, "uModel"), 1, false, model, 0)
            bind(part.mesh)
            GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, part.order)
            GLES20.glDrawElements(GLES20.GL_TRIANGLES, part.count, GLES20.GL_UNSIGNED_SHORT, 0)
        }
        return isTumbling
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

        /** The light comes from the upper left, as in the pictures on the menu. */
        const val FRAGMENT = """
uniform sampler2D uPicture;
uniform float uAway;
uniform float uLit;
uniform float uGrain;
uniform float uBase;
varying vec3 vPosition;
varying vec3 vNormal;
varying vec3 vOwnPlace;
varying vec3 vOwnNormal;
varying vec2 vPlace;
varying vec4 vColour;
void main() {
  vec3 colour;
  if (uGrain > 0.5) {
    vec3 share = pow(abs(normalize(vOwnNormal)), vec3(5.0));
    share /= share.x + share.y + share.z;
    colour = texture2D(uPicture, vOwnPlace.zy / 90.0).rgb * share.x
        + texture2D(uPicture, vOwnPlace.xz / 90.0).rgb * share.y
        + texture2D(uPicture, vOwnPlace.xy / 90.0).rgb * share.z;
    colour = pow(colour, vec3(1.6)) * 1.12;
  } else {
    vec4 picture = texture2D(uPicture, vPlace);
    colour = mix(picture.rgb / max(picture.a, 0.05), vColour.rgb, vColour.a);
  }
  vec3 normal = normalize(vNormal);
  vec3 eye = normalize(vec3(0.0, 0.0, uAway) - vPosition);
  float light = uBase + 0.52 * max(dot(normal, vec3(-0.424, 0.707, 0.566)), 0.0) - 0.16 * max(-normal.y, 0.0);
  float rim = pow(1.0 - max(dot(normal, eye), 0.0), 3.0) * 0.22;
  float shine = pow(max(dot(normal, vec3(-0.249, 0.498, 0.83)), 0.0), 40.0) * 0.16;
  gl_FragColor = vec4(mix(colour, colour * (light + rim) + shine, uLit), 1.0);
}
"""
    }
}
