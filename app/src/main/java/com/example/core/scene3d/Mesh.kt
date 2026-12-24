package com.example.core.scene3d

import kotlin.math.sqrt

internal data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    fun cross(o: Vec3) = Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun unit() = this * (1 / sqrt(dot(this)))
}

/** Collects triangles as position, normal, texture place, colour and gloss: [STRIDE] numbers a corner. */
internal class MeshBuilder {
    private var data = FloatArray(1024)
    private var size = 0

    fun vertex(p: Vec3, n: Vec3, u: Float, v: Float, colour: FloatArray, gloss: Float) {
        if (size + STRIDE > data.size) data = data.copyOf(data.size * 2)
        for (value in floatArrayOf(p.x, p.y, p.z, n.x, n.y, n.z, u, v, colour[0], colour[1], colour[2], gloss)) {
            data[size++] = value
        }
    }

    /** Corners run anticlockwise from the bottom left of the picture. */
    fun picture(points: List<Vec3>, colour: FloatArray = floatArrayOf(1f, 1f, 1f)) {
        val normal = (points[1] - points[0]).cross(points[2] - points[0]).unit()
        for (i in listOf(0, 1, 2, 0, 2, 3)) {
            vertex(points[i], normal, if (i == 1 || i == 2) 1f else 0f, if (i < 2) 1f else 0f, colour, 0f)
        }
    }

    fun build(): FloatArray = data.copyOf(size)

    companion object {
        const val STRIDE = 12
    }
}
