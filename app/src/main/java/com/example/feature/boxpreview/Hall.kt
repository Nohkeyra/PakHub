package com.example.feature.boxpreview

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES20
import com.example.core.scene3d.GlScene
import com.example.core.scene3d.MeshBuilder
import com.example.core.scene3d.Vec3
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** The dining hall as it lies in the app: made by `tools/hall/hall.py`, with its light already in the picture. */
internal class HallFiles(val shape: ByteBuffer, val picture: Bitmap) {
    companion object {
        fun read(assets: AssetManager): HallFiles {
            val bytes = assets.open("hall/hall.bin").use { it.readBytes() }
            val shape = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.LITTLE_ENDIAN).put(bytes)
            return HallFiles(shape, assets.open("hall/hall.webp").use { BitmapFactory.decodeStream(it) })
        }
    }
}

/**
 * The room around the table. It is a real room, so it turns with the table and its floor is where the table stands.
 * It is drawn small first and then a little out of focus, like the background of a photo.
 */
internal class Hall(private val scene: LitScene, private val files: () -> HallFiles) {
    private var room = 0
    private var photo = 0
    private var corners = 0
    private var order = 0
    private var count = 0
    private var floorCount = 0
    private var picture = 0
    private var screen = 0
    private var frame = 0
    private var small = 0
    private var smallDepth = 0
    private var width = 0
    private var height = 0

    fun create() {
        room = scene.program(VERTEX, FRAGMENT)
        photo = scene.program(PHOTO_VERTEX, PHOTO_FRAGMENT)
        val files = files()
        val shape = files.shape
        shape.position(0)
        val cornerCount = shape.getInt(0)
        count = shape.getInt(4)
        floorCount = shape.getInt(8)
        val id = IntArray(2)
        GLES20.glGenBuffers(2, id, 0)
        corners = id[0]
        order = id[1]
        shape.position(HEADER)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, corners)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, cornerCount * STRIDE, shape, GLES20.GL_STATIC_DRAW)
        shape.position(HEADER + cornerCount * STRIDE)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, order)
        GLES20.glBufferData(GLES20.GL_ELEMENT_ARRAY_BUFFER, count * 2, shape, GLES20.GL_STATIC_DRAW)
        picture = scene.texture(files.picture, isOwned = true)
        screen = scene.mesh(
            MeshBuilder().apply {
                for ((x, y) in listOf(-1f to -1f, 3f to -1f, -1f to 3f)) {
                    vertex(Vec3(x, y, 0f), Vec3(0f, 0f, 1f), (x + 1) / 2, (y + 1) / 2, floatArrayOf(1f, 1f, 1f), 0f)
                }
            }.build(),
        ).buffer
    }

    private fun makeFrame() {
        val size = maxOf(1, scene.width * 2 / 3) to maxOf(1, scene.height * 2 / 3)
        if (size == width to height) return
        GLES20.glDeleteFramebuffers(1, intArrayOf(frame), 0)
        GLES20.glDeleteTextures(1, intArrayOf(small), 0)
        GLES20.glDeleteRenderbuffers(1, intArrayOf(smallDepth), 0)
        width = size.first
        height = size.second
        val target = scene.target(width, height, GLES20.GL_LINEAR)
        frame = target.frame
        small = target.texture
        smallDepth = target.depth
    }

    /** [perMetre] is the size of a metre in this scene, and [floor] the height of the floor. */
    fun draw(eye: Vec3, target: Vec3, rise: Float, perMetre: Float, floor: Float, glow: Float) {
        makeFrame()
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, frame)
        GLES20.glViewport(0, 0, width, height)
        GLES20.glClearColor(0.12f, 0.08f, 0.06f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glUseProgram(room)
        GLES20.glUniform1f(scene.uniform(room, "uScale"), REACH * perMetre)
        GLES20.glUniform1f(scene.uniform(room, "uFloor"), floor)
        GLES20.glUniform1f(scene.uniform(room, "uGlow"), glow)
        GLES20.glUniform1i(scene.uniform(room, "uPicture"), 0)
        scene.bindTexture(0, picture)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, corners)
        for (index in 0..4) GLES20.glDisableVertexAttribArray(index)
        GLES20.glEnableVertexAttribArray(0)
        GLES20.glVertexAttribPointer(0, 3, GLES20.GL_SHORT, true, STRIDE, 0)
        GLES20.glEnableVertexAttribArray(2)
        GLES20.glVertexAttribPointer(2, 2, GLES20.GL_UNSIGNED_SHORT, true, STRIDE, 8)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, order)

        val away = (eye - target).let { kotlin.math.sqrt(it.dot(it)) }
        val far = away + 2 * REACH * perMetre
        scene.lookAt(room, eye, target, rise, near = minOf(away * 0.15f, perMetre), far = far)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, floorCount, GLES20.GL_UNSIGNED_SHORT, 0)
        // What stands nearer than the table would be in the way of the camera.
        scene.lookAt(room, eye, target, rise, near = away, far = far)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, count - floorCount, GLES20.GL_UNSIGNED_SHORT, floorCount * 2)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)

        GLES20.glViewport(0, 0, scene.width, scene.height)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glUseProgram(photo)
        scene.bindTexture(0, small)
        GLES20.glUniform1i(scene.uniform(photo, "uPicture"), 0)
        GLES20.glUniform1f(scene.uniform(photo, "uAspect"), height.toFloat() / width)
        scene.draw(photo, GlScene.Mesh(screen, 3))
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    }

    companion object {
        /** The table is 75 cm high, as every table in the hall. */
        const val TABLE_HEIGHT = 0.75f

        /** The numbers in the file run to 1 for this many metres. */
        private const val REACH = 12f
        private const val HEADER = 16
        private const val STRIDE = 12

        private const val VERTEX = """
attribute vec3 aPosition;
attribute vec2 aPlace;
uniform mat4 uCamera;
uniform float uScale;
uniform float uFloor;
varying vec2 vPlace;
void main() {
  vPlace = aPlace;
  gl_Position = uCamera * vec4(aPosition * uScale + vec3(0.0, uFloor, 0.0), 1.0);
}
"""

        private const val FRAGMENT = """
uniform sampler2D uPicture;
uniform float uGlow;
varying vec2 vPlace;
void main() {
  gl_FragColor = vec4(texture2D(uPicture, vPlace).rgb * uGlow, 1.0);
}
"""

        private const val PHOTO_VERTEX = """
attribute vec3 aPosition;
attribute vec2 aPlace;
varying vec2 vPlace;
void main() {
  vPlace = aPlace;
  gl_Position = vec4(aPosition, 1.0);
}
"""

        /** Sixteen looks in a spiral: only slightly out of focus, and darker towards the corners. */
        private const val PHOTO_FRAGMENT = """
uniform sampler2D uPicture;
uniform float uAspect;
varying vec2 vPlace;
void main() {
  vec3 sum = vec3(0.0);
  float turn = 0.0;
  for (int i = 0; i < 16; i++) {
    float away = sqrt((float(i) + 0.5) / 16.0) * 0.0085;
    sum += texture2D(uPicture, vPlace + vec2(cos(turn) * uAspect, sin(turn)) * away).rgb;
    turn += 2.39996;
  }
  vec2 middle = vPlace - 0.5;
  gl_FragColor = vec4(sum / 16.0 * (1.0 - 0.5 * dot(middle, middle)), 1.0);
}
"""
    }
}
