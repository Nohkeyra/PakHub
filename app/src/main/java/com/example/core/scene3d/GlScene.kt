package com.example.core.scene3d

import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLUtils
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * One 3D picture on the graphics chip: what every scene shares. [View] is what the screen asks for.
 * Every call must come from the thread that owns the context.
 */
internal abstract class GlScene<View> {
    class Mesh(val buffer: Int, val count: Int)

    var width = 1
        private set
    var height = 1
        private set
    private val uniforms = HashMap<String, Int>()

    /** Builds everything on the graphics chip. A lost context needs a new scene. */
    abstract fun create()

    /** Moves by [seconds] and draws. Returns true while something still moves. */
    abstract fun draw(wanted: View, seconds: Float): Boolean

    fun resize(width: Int, height: Int) {
        this.width = maxOf(1, width)
        this.height = maxOf(1, height)
    }

    /** Points the shader at the corners of [mesh]. */
    fun bind(mesh: Mesh, onlyPlaces: Boolean = false) {
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, mesh.buffer)
        var offset = 0
        ATTRIBUTES.forEachIndexed { index, (_, size) ->
            if (onlyPlaces && index > 0) {
                GLES20.glDisableVertexAttribArray(index)
            } else {
                GLES20.glEnableVertexAttribArray(index)
                GLES20.glVertexAttribPointer(index, size, GLES20.GL_FLOAT, false, MeshBuilder.STRIDE * 4, offset * 4)
            }
            offset += size
        }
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

    protected fun filter(small: Int, large: Int, wrap: Int) {
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, small)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, large)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
    }

    fun bindTexture(unit: Int, texture: Int) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + unit)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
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

    companion object {
        /** In the order of [MeshBuilder]. */
        private val ATTRIBUTES = listOf("aPosition" to 3, "aNormal" to 3, "aPlace" to 2, "aColour" to 3, "aGloss" to 1)

        private const val PRECISION = """
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
"""
    }
}
