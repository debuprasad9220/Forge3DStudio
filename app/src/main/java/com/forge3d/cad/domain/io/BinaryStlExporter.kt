package com.forge3d.cad.domain.io

import com.forge3d.cad.core.math.Vec3
import com.forge3d.cad.domain.geometry.MeshAnalyzer
import com.forge3d.cad.domain.model.SceneObject
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Pure Kotlin Little-Endian IEEE-754 Binary STL exporter.
 * 100% compatible with Cura, PrusaSlicer, OrcaSlicer, and Bambu Studio.
 */
object BinaryStlExporter {

    fun export(objects: List<SceneObject>, outputStream: OutputStream): Int {
        val visible = objects.filter { it.isVisible && it.mesh.triangleCount > 0 }
        val worldMeshes = visible.map { obj ->
            MeshAnalyzer.transformMesh(obj.mesh, obj.position, obj.rotationDeg, obj.scale)
        }
        val totalTriangles = worldMeshes.sumOf { it.triangleCount }

        val byteCount = 84 + totalTriangles * 50
        val buffer = ByteBuffer.allocate(byteCount).order(ByteOrder.LITTLE_ENDIAN)

        // 80-byte ASCII header
        val header = "Forge3D Studio Binary STL Export (mm, Z-up)".toByteArray(Charsets.US_ASCII)
        val headerBlock = ByteArray(80)
        header.copyInto(headerBlock, 0, 0, minOf(header.size, 80))
        buffer.put(headerBlock)

        // 4-byte uint32 triangle count
        buffer.putInt(totalTriangles)

        for (mesh in worldMeshes) {
            val pos = mesh.positions
            val idx = mesh.indices
            var i = 0
            while (i + 2 < idx.size) {
                val i0 = idx[i] * 3
                val i1 = idx[i + 1] * 3
                val i2 = idx[i + 2] * 3

                val v0 = Vec3(pos[i0], pos[i0 + 1], pos[i0 + 2])
                val v1 = Vec3(pos[i1], pos[i1 + 1], pos[i1 + 2])
                val v2 = Vec3(pos[i2], pos[i2 + 1], pos[i2 + 2])
                val n = (v1 - v0).cross(v2 - v0).normalized()

                buffer.putFloat(n.x); buffer.putFloat(n.y); buffer.putFloat(n.z)
                buffer.putFloat(v0.x); buffer.putFloat(v0.y); buffer.putFloat(v0.z)
                buffer.putFloat(v1.x); buffer.putFloat(v1.y); buffer.putFloat(v1.z)
                buffer.putFloat(v2.x); buffer.putFloat(v2.y); buffer.putFloat(v2.z)
                buffer.putShort(0) // attribute byte count
                i += 3
            }
        }

        outputStream.write(buffer.array())
        outputStream.flush()
        return totalTriangles
    }
}
