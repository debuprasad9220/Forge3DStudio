package com.forge3d.cad.domain.io

import com.forge3d.cad.domain.geometry.MeshAnalyzer
import com.forge3d.cad.domain.model.SceneObject
import java.io.OutputStream
import java.util.Locale

/**
 * Pure Kotlin Wavefront .OBJ exporter.
 */
object ObjExporter {

    fun export(objects: List<SceneObject>, outputStream: OutputStream): Int {
        val visible = objects.filter { it.isVisible && it.mesh.triangleCount > 0 }
        val writer = outputStream.bufferedWriter(Charsets.UTF_8)
        writer.write("# Forge3D Studio Wavefront OBJ Export (mm, Z-up)\n")

        var vertexOffset = 1
        var totalTris = 0

        for (obj in visible) {
            val mesh = MeshAnalyzer.transformMesh(obj.mesh, obj.position, obj.rotationDeg, obj.scale)
            val safeName = obj.name.replace(Regex("[^A-Za-z0-9_.-]"), "_")
            writer.write("o $safeName\n")

            var v = 0
            while (v + 2 < mesh.positions.size) {
                writer.write(
                    String.format(
                        Locale.US, "v %.4f %.4f %.4f\n",
                        mesh.positions[v], mesh.positions[v + 1], mesh.positions[v + 2]
                    )
                )
                v += 3
            }
            var n = 0
            while (n + 2 < mesh.normals.size) {
                writer.write(
                    String.format(
                        Locale.US, "vn %.4f %.4f %.4f\n",
                        mesh.normals[n], mesh.normals[n + 1], mesh.normals[n + 2]
                    )
                )
                n += 3
            }
            var i = 0
            while (i + 2 < mesh.indices.size) {
                val a = mesh.indices[i] + vertexOffset
                val b = mesh.indices[i + 1] + vertexOffset
                val c = mesh.indices[i + 2] + vertexOffset
                writer.write("f $a//$a $b//$b $c//$c\n")
                i += 3
                totalTris++
            }
            vertexOffset += mesh.vertexCount
        }
        writer.flush()
        return totalTris
    }
}
