package com.forge3d.cad.domain.io

import com.forge3d.cad.core.math.Vec3
import com.forge3d.cad.domain.geometry.MeshAnalyzer
import com.forge3d.cad.domain.model.MeshData
import java.io.InputStream

/**
 * Pure Kotlin Wavefront .OBJ importer.
 * Supports vertices (v), optional normals (vn), and triangulates n-gon faces (f).
 */
object ObjImporter {

    fun import(inputStream: InputStream): MeshData {
        val text = inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val rawVerts = ArrayList<Vec3>(1024)
        val rawNormals = ArrayList<Vec3>(1024)
        val outPos = ArrayList<Float>(2048)
        val outNorm = ArrayList<Float>(2048)
        val outIdx = ArrayList<Int>(2048)
        val ws = Regex("\\s+")

        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val parts = line.split(ws)
            when (parts[0]) {
                "v" -> if (parts.size >= 4) {
                    rawVerts.add(
                        Vec3(
                            parts[1].toFloatOrNull() ?: 0f,
                            parts[2].toFloatOrNull() ?: 0f,
                            parts[3].toFloatOrNull() ?: 0f
                        )
                    )
                }
                "vn" -> if (parts.size >= 4) {
                    rawNormals.add(
                        Vec3(
                            parts[1].toFloatOrNull() ?: 0f,
                            parts[2].toFloatOrNull() ?: 0f,
                            parts[3].toFloatOrNull() ?: 1f
                        ).normalized()
                    )
                }
                "f" -> if (parts.size >= 4) {
                    val faceVertIndices = ArrayList<Int>(parts.size - 1)
                    val faceNormIndices = ArrayList<Int?>(parts.size - 1)
                    for (k in 1 until parts.size) {
                        val tokens = parts[k].split("/")
                        val vIdx = parseObjIndex(tokens[0], rawVerts.size) ?: continue
                        val nIdx = tokens.getOrNull(2)?.takeIf { it.isNotEmpty() }
                            ?.let { parseObjIndex(it, rawNormals.size) }
                        faceVertIndices.add(vIdx)
                        faceNormIndices.add(nIdx)
                    }
                    // Triangle fan triangulation for quads / n-gons
                    for (i in 1 until faceVertIndices.size - 1) {
                        val triV = intArrayOf(faceVertIndices[0], faceVertIndices[i], faceVertIndices[i + 1])
                        val triN = arrayOf(faceNormIndices[0], faceNormIndices[i], faceNormIndices[i + 1])
                        val a = rawVerts[triV[0]]
                        val b = rawVerts[triV[1]]
                        val c = rawVerts[triV[2]]
                        val flatN = (b - a).cross(c - a).normalized()

                        val verts = arrayOf(a, b, c)
                        for (t in 0..2) {
                            val n = triN[t]?.let { rawNormals[it] } ?: flatN
                            outIdx.add(outPos.size / 3)
                            outPos.add(verts[t].x); outPos.add(verts[t].y); outPos.add(verts[t].z)
                            outNorm.add(n.x); outNorm.add(n.y); outNorm.add(n.z)
                        }
                    }
                }
            }
        }

        val mesh = MeshData(outPos.toFloatArray(), outNorm.toFloatArray(), outIdx.toIntArray())
        require(mesh.triangleCount > 0) { "No faces found in OBJ file" }
        val finalNormals = if (rawNormals.isEmpty()) {
            MeshAnalyzer.computeFlatNormals(mesh.positions, mesh.indices)
        } else {
            mesh.normals
        }
        return MeshAnalyzer.centerAndDropMesh(MeshData(mesh.positions, finalNormals, mesh.indices))
    }

    private fun parseObjIndex(raw: String, size: Int): Int? {
        val idx = raw.toIntOrNull() ?: return null
        val resolved = if (idx > 0) idx - 1 else size + idx
        return if (resolved in 0 until size) resolved else null
    }
}
