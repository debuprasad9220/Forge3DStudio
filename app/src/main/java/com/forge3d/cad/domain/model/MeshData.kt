package com.forge3d.cad.domain.model

import com.forge3d.cad.core.math.Aabb
import com.forge3d.cad.core.math.Vec3
import kotlin.math.abs

/**
 * Immutable triangle mesh stored in local object space (Z-up, millimeters).
 * [positions] has length = vertexCount * 3 (x, y, z).
 * [normals] has length = vertexCount * 3 (nx, ny, nz).
 * [indices] has length = triangleCount * 3.
 */
data class MeshData(
    val positions: FloatArray,
    val normals: FloatArray,
    val indices: IntArray
) {
    val vertexCount: Int get() = positions.size / 3
    val triangleCount: Int get() = indices.size / 3

    val localBounds: Aabb by lazy {
        if (vertexCount == 0) {
            Aabb(Vec3.ZERO, Vec3.ZERO)
        } else {
            var minX = Float.MAX_VALUE
            var minY = Float.MAX_VALUE
            var minZ = Float.MAX_VALUE
            var maxX = -Float.MAX_VALUE
            var maxY = -Float.MAX_VALUE
            var maxZ = -Float.MAX_VALUE
            var i = 0
            while (i < positions.size) {
                val x = positions[i]
                val y = positions[i + 1]
                val z = positions[i + 2]
                if (x < minX) minX = x
                if (y < minY) minY = y
                if (z < minZ) minZ = z
                if (x > maxX) maxX = x
                if (y > maxY) maxY = y
                if (z > maxZ) maxZ = z
                i += 3
            }
            Aabb(Vec3(minX, minY, minZ), Vec3(maxX, maxY, maxZ))
        }
    }

    /** Signed tetrahedral volume in mm^3. Returns positive magnitude. */
    val volumeMm3: Float by lazy {
        var sum = 0.0
        var i = 0
        while (i + 2 < indices.size) {
            val a = indices[i] * 3
            val b = indices[i + 1] * 3
            val c = indices[i + 2] * 3
            val ax = positions[a].toDouble()
            val ay = positions[a + 1].toDouble()
            val az = positions[a + 2].toDouble()
            val bx = positions[b].toDouble()
            val by = positions[b + 1].toDouble()
            val bz = positions[b + 2].toDouble()
            val cx = positions[c].toDouble()
            val cy = positions[c + 1].toDouble()
            val cz = positions[c + 2].toDouble()
            sum += (ax * (by * cz - bz * cy) +
                ay * (bz * cx - bx * cz) +
                az * (bx * cy - by * cx)) / 6.0
            i += 3
        }
        abs(sum).toFloat()
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MeshData) return false
        return positions.contentEquals(other.positions) &&
            normals.contentEquals(other.normals) &&
            indices.contentEquals(other.indices)
    }

    override fun hashCode(): Int {
        var result = positions.contentHashCode()
        result = 31 * result + normals.contentHashCode()
        result = 31 * result + indices.contentHashCode()
        return result
    }
}
