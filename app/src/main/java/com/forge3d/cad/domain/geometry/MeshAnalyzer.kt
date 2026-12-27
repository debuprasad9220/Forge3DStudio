package com.forge3d.cad.domain.geometry

import android.opengl.Matrix
import com.forge3d.cad.core.math.Aabb
import com.forge3d.cad.core.math.Ray
import com.forge3d.cad.core.math.Vec3
import com.forge3d.cad.domain.model.CadSettings
import com.forge3d.cad.domain.model.MeshData
import com.forge3d.cad.domain.model.PrintabilityReport
import com.forge3d.cad.domain.model.SceneObject
import kotlin.math.abs

object MeshAnalyzer {

    /** Builds the 4x4 column-major OpenGL model matrix for a SceneObject (T * Rz * Ry * Rx * S). */
    fun buildModelMatrix(
        position: Vec3,
        rotationDeg: Vec3,
        scale: Vec3
    ): FloatArray {
        val m = FloatArray(16)
        Matrix.setIdentityM(m, 0)
        Matrix.translateM(m, 0, position.x, position.y, position.z)
        Matrix.rotateM(m, 0, rotationDeg.z, 0f, 0f, 1f)
        Matrix.rotateM(m, 0, rotationDeg.y, 0f, 1f, 0f)
        Matrix.rotateM(m, 0, rotationDeg.x, 1f, 0f, 0f)
        Matrix.scaleM(m, 0, scale.x, scale.y, scale.z)
        return m
    }

    /** Transforms a mesh's vertices and normals into world space. */
    fun transformMesh(
        mesh: MeshData,
        position: Vec3,
        rotationDeg: Vec3,
        scale: Vec3
    ): MeshData {
        val m = buildModelMatrix(position, rotationDeg, scale)
        val outPos = FloatArray(mesh.positions.size)
        val outNorm = FloatArray(mesh.normals.size)
        val src = FloatArray(4)
        val dst = FloatArray(4)

        val sx = if (abs(scale.x) > 1e-4f) 1f / scale.x else 1f
        val sy = if (abs(scale.y) > 1e-4f) 1f / scale.y else 1f
        val sz = if (abs(scale.z) > 1e-4f) 1f / scale.z else 1f

        var i = 0
        while (i < mesh.positions.size) {
            src[0] = mesh.positions[i]
            src[1] = mesh.positions[i + 1]
            src[2] = mesh.positions[i + 2]
            src[3] = 1f
            Matrix.multiplyMV(dst, 0, m, 0, src, 0)
            outPos[i] = dst[0]
            outPos[i + 1] = dst[1]
            outPos[i + 2] = dst[2]

            src[0] = mesh.normals[i] * sx
            src[1] = mesh.normals[i + 1] * sy
            src[2] = mesh.normals[i + 2] * sz
            src[3] = 0f
            Matrix.multiplyMV(dst, 0, m, 0, src, 0)
            val n = Vec3(dst[0], dst[1], dst[2]).normalized()
            outNorm[i] = n.x
            outNorm[i + 1] = n.y
            outNorm[i + 2] = n.z
            i += 3
        }
        return MeshData(outPos, outNorm, mesh.indices.copyOf())
    }

    /** Merges multiple meshes into a single combined MeshData. */
    fun mergeMeshes(meshes: List<MeshData>): MeshData {
        val totalPos = meshes.sumOf { it.positions.size }
        val totalIdx = meshes.sumOf { it.indices.size }
        val pos = FloatArray(totalPos)
        val norm = FloatArray(totalPos)
        val idx = IntArray(totalIdx)
        var pOff = 0
        var iOff = 0
        var vBase = 0
        for (mesh in meshes) {
            mesh.positions.copyInto(pos, pOff)
            mesh.normals.copyInto(norm, pOff)
            for (k in mesh.indices.indices) {
                idx[iOff + k] = mesh.indices[k] + vBase
            }
            pOff += mesh.positions.size
            iOff += mesh.indices.size
            vBase += mesh.vertexCount
        }
        return MeshData(pos, norm, idx)
    }

    /** Computes the world-space axis-aligned bounding box of a SceneObject. */
    fun worldBounds(obj: SceneObject): Aabb {
        val lb = obj.mesh.localBounds
        val m = buildModelMatrix(obj.position, obj.rotationDeg, obj.scale)
        val corners = arrayOf(
            floatArrayOf(lb.min.x, lb.min.y, lb.min.z, 1f),
            floatArrayOf(lb.max.x, lb.min.y, lb.min.z, 1f),
            floatArrayOf(lb.min.x, lb.max.y, lb.min.z, 1f),
            floatArrayOf(lb.max.x, lb.max.y, lb.min.z, 1f),
            floatArrayOf(lb.min.x, lb.min.y, lb.max.z, 1f),
            floatArrayOf(lb.max.x, lb.min.y, lb.max.z, 1f),
            floatArrayOf(lb.min.x, lb.max.y, lb.max.z, 1f),
            floatArrayOf(lb.max.x, lb.max.y, lb.max.z, 1f)
        )
        val out = FloatArray(4)
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var minZ = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        var maxZ = -Float.MAX_VALUE

        for (c in corners) {
            Matrix.multiplyMV(out, 0, m, 0, c, 0)
            if (out[0] < minX) minX = out[0]
            if (out[1] < minY) minY = out[1]
            if (out[2] < minZ) minZ = out[2]
            if (out[0] > maxX) maxX = out[0]
            if (out[1] > maxY) maxY = out[1]
            if (out[2] > maxZ) maxZ = out[2]
        }
        return Aabb(Vec3(minX, minY, minZ), Vec3(maxX, maxY, maxZ))
    }

    /** Returns the updated Z position so the lowest vertex touches Z = 0. */
    fun dropToBedPosition(obj: SceneObject): Vec3 {
        val b = worldBounds(obj)
        return obj.position.copy(z = obj.position.z - b.min.z)
    }

    /** Centers a mesh in XY and sits its bottom on Z = 0. */
    fun centerAndDropMesh(mesh: MeshData): MeshData {
        val b = mesh.localBounds
        val cx = (b.min.x + b.max.x) * 0.5f
        val cy = (b.min.y + b.max.y) * 0.5f
        val minZ = b.min.z
        val shifted = mesh.positions.copyOf()
        var i = 0
        while (i < shifted.size) {
            shifted[i] -= cx
            shifted[i + 1] -= cy
            shifted[i + 2] -= minZ
            i += 3
        }
        return MeshData(shifted, mesh.normals.copyOf(), mesh.indices.copyOf())
    }

    /** Computes full printability validation stats for the scene or a selected object. */
    fun analyzePrintability(
        objects: List<SceneObject>,
        settings: CadSettings
    ): PrintabilityReport {
        val visible = objects.filter { it.isVisible }
        if (visible.isEmpty()) return PrintabilityReport()

        var combinedBox = worldBounds(visible.first())
        var totalVolumeMm3 = 0f
        var anyFloating = false
        var anyOverflow = false
        val halfW = settings.bedWidthMm * 0.5f
        val halfD = settings.bedDepthMm * 0.5f

        for (obj in visible) {
            val box = worldBounds(obj)
            combinedBox = combinedBox.union(box)
            val scaleFactor = abs(obj.scale.x * obj.scale.y * obj.scale.z)
            totalVolumeMm3 += obj.mesh.volumeMm3 * scaleFactor
            if (box.min.z > 0.25f) anyFloating = true
            if (box.min.x < -halfW - 0.1f || box.max.x > halfW + 0.1f ||
                box.min.y < -halfD - 0.1f || box.max.y > halfD + 0.1f
            ) {
                anyOverflow = true
            }
        }

        val size = combinedBox.size
        val volumeCm3 = (totalVolumeMm3 / 1000f).coerceAtLeast(0f)
        val plaGrams = volumeCm3 * PrintabilityReport.PLA_DENSITY_G_PER_CM3
        return PrintabilityReport(
            sizeX = size.x,
            sizeY = size.y,
            sizeZ = size.z,
            minZ = combinedBox.min.z,
            isFloating = anyFloating,
            isOverflowing = anyOverflow,
            volumeCm3 = volumeCm3,
            plaWeightGrams = plaGrams
        )
    }

    /** Picks the closest visible SceneObject intersected by a world-space ray. */
    fun pickObject(ray: Ray, objects: List<SceneObject>): SceneObject? {
        var bestObj: SceneObject? = null
        var bestDist = Float.MAX_VALUE
        for (obj in objects) {
            if (!obj.isVisible || obj.isLocked) continue
            val t = ray.intersectAabb(worldBounds(obj)) ?: continue
            if (t < bestDist) {
                bestDist = t
                bestObj = obj
            }
        }
        return bestObj
    }

    /** Recomputes flat triangle normals for imported meshes lacking normals. */
    fun computeFlatNormals(positions: FloatArray, indices: IntArray): FloatArray {
        val normals = FloatArray(positions.size)
        var i = 0
        while (i + 2 < indices.size) {
            val i0 = indices[i] * 3
            val i1 = indices[i + 1] * 3
            val i2 = indices[i + 2] * 3
            val a = Vec3(positions[i0], positions[i0 + 1], positions[i0 + 2])
            val b = Vec3(positions[i1], positions[i1 + 1], positions[i1 + 2])
            val c = Vec3(positions[i2], positions[i2 + 1], positions[i2 + 2])
            val n = (b - a).cross(c - a).normalized()
            normals[i0] += n.x; normals[i0 + 1] += n.y; normals[i0 + 2] += n.z
            normals[i1] += n.x; normals[i1 + 1] += n.y; normals[i1 + 2] += n.z
            normals[i2] += n.x; normals[i2 + 1] += n.y; normals[i2 + 2] += n.z
            i += 3
        }
        var v = 0
        while (v + 2 < normals.size) {
            val n = Vec3(normals[v], normals[v + 1], normals[v + 2]).normalized()
            normals[v] = n.x
            normals[v + 1] = n.y
            normals[v + 2] = n.z
            v += 3
        }
        return normals
    }
}
