package com.forge3d.cad.core.math

import kotlin.math.sqrt

data class Vec3(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f
) {
    operator fun plus(o: Vec3): Vec3 = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3): Vec3 = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float): Vec3 = Vec3(x * s, y * s, z * s)
    operator fun div(s: Float): Vec3 = Vec3(x / s, y / s, z / s)
    operator fun unaryMinus(): Vec3 = Vec3(-x, -y, -z)

    fun dot(o: Vec3): Float = x * o.x + y * o.y + z * o.z

    fun cross(o: Vec3): Vec3 = Vec3(
        y * o.z - z * o.y,
        z * o.x - x * o.z,
        x * o.y - y * o.x
    )

    fun lengthSq(): Float = x * x + y * y + z * z
    fun length(): Float = sqrt(lengthSq())

    fun normalized(): Vec3 {
        val len = length()
        return if (len > 1e-6f) Vec3(x / len, y / len, z / len) else Vec3(0f, 0f, 1f)
    }

    companion object {
        val ZERO = Vec3(0f, 0f, 0f)
        val UNIT_X = Vec3(1f, 0f, 0f)
        val UNIT_Y = Vec3(0f, 1f, 0f)
        val UNIT_Z = Vec3(0f, 0f, 1f)
    }
}

data class Vec2(val x: Float = 0f, val y: Float = 0f)

data class Aabb(
    val min: Vec3,
    val max: Vec3
) {
    val size: Vec3 get() = max - min
    val center: Vec3 get() = (min + max) * 0.5f

    fun intersects(other: Aabb): Boolean {
        return min.x <= other.max.x && max.x >= other.min.x &&
            min.y <= other.max.y && max.y >= other.min.y &&
            min.z <= other.max.z && max.z >= other.min.z
    }

    fun union(other: Aabb): Aabb = Aabb(
        min = Vec3(
            minOf(min.x, other.min.x),
            minOf(min.y, other.min.y),
            minOf(min.z, other.min.z)
        ),
        max = Vec3(
            maxOf(max.x, other.max.x),
            maxOf(max.y, other.max.y),
            maxOf(max.z, other.max.z)
        )
    )
}

data class Ray(
    val origin: Vec3,
    val direction: Vec3
) {
    /** Slab method ray-AABB intersection; returns distance t >= 0 or null. */
    fun intersectAabb(box: Aabb): Float? {
        var tMin = 0f
        var tMax = Float.MAX_VALUE

        val axes = listOf(
            Triple(origin.x, direction.x, box.min.x to box.max.x),
            Triple(origin.y, direction.y, box.min.y to box.max.y),
            Triple(origin.z, direction.z, box.min.z to box.max.z)
        )

        for ((orig, dir, bounds) in axes) {
            val (bMin, bMax) = bounds
            if (kotlin.math.abs(dir) < 1e-6f) {
                if (orig < bMin || orig > bMax) return null
            } else {
                val invD = 1f / dir
                var t1 = (bMin - orig) * invD
                var t2 = (bMax - orig) * invD
                if (t1 > t2) {
                    val tmp = t1
                    t1 = t2
                    t2 = tmp
                }
                tMin = maxOf(tMin, t1)
                tMax = minOf(tMax, t2)
                if (tMin > tMax) return null
            }
        }
        return tMin
    }
}
