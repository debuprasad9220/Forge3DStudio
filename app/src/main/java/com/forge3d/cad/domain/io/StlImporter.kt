package com.forge3d.cad.domain.io

import com.forge3d.cad.core.math.Vec3
import com.forge3d.cad.domain.geometry.MeshAnalyzer
import com.forge3d.cad.domain.geometry.MeshBuilder
import com.forge3d.cad.domain.model.MeshData
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Pure Kotlin Binary & ASCII STL importer.
 * Automatically detects format, computes/preserves normals, and centers the mesh on Z = 0.
 */
object StlImporter {

    fun import(inputStream: InputStream): MeshData {
        val bytes = inputStream.readBytes()
        require(bytes.isNotEmpty()) { "STL file is empty" }

        val mesh = if (isBinaryStl(bytes)) {
            parseBinary(bytes)
        } else {
            parseAscii(bytes.toString(Charsets.UTF_8))
        }
        require(mesh.triangleCount > 0) { "No triangles found in STL file" }
        return MeshAnalyzer.centerAndDropMesh(mesh)
    }

    private fun isBinaryStl(bytes: ByteArray): Boolean {
        if (bytes.size < 84) return false
        val header = bytes.copyOfRange(0, minOf(80, bytes.size)).toString(Charsets.US_ASCII)
        val triCount = ByteBuffer.wrap(bytes, 80, 4).order(ByteOrder.LITTLE_ENDIAN).int
        val expectedSize = 84L + triCount.toLong() * 50L
        if (triCount > 0 && expectedSize == bytes.size.toLong()) {
            return true
        }
        // Fallback: if starts with "solid" and contains "facet", treat as ASCII
        return !(header.trimStart().startsWith("solid", ignoreCase = true) &&
            bytes.toString(Charsets.US_ASCII).contains("facet", ignoreCase = true))
    }

    private fun parseBinary(bytes: ByteArray): MeshData {
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        buf.position(80)
        val triCount = buf.int.coerceAtLeast(0)
        val builder = MeshBuilder()

        for (i in 0 until triCount) {
            if (buf.remaining() < 50) break
            val nx = buf.float
            val ny = buf.float
            val nz = buf.float

            val v0 = Vec3(buf.float, buf.float, buf.float)
            val v1 = Vec3(buf.float, buf.float, buf.float)
            val v2 = Vec3(buf.float, buf.float, buf.float)
            buf.short // attribute byte count

            val nRaw = Vec3(nx, ny, nz)
            val n = if (nRaw.lengthSq() > 1e-6f) {
                nRaw.normalized()
            } else {
                (v1 - v0).cross(v2 - v0).normalized()
            }
            builder.addTri(v0, v1, v2, n, n, n)
        }
        return builder.build()
    }

    private fun parseAscii(text: String): MeshData {
        val builder = MeshBuilder()
        var currentNormal = Vec3.UNIT_Z
        val verts = ArrayList<Vec3>(3)
        val ws = Regex("\\s+")

        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            when {
                line.startsWith("facet normal", ignoreCase = true) -> {
                    val parts = line.split(ws)
                    if (parts.size >= 5) {
                        currentNormal = Vec3(
                            parts[2].toFloatOrNull() ?: 0f,
                            parts[3].toFloatOrNull() ?: 0f,
                            parts[4].toFloatOrNull() ?: 1f
                        ).normalized()
                    }
                    verts.clear()
                }
                line.startsWith("vertex", ignoreCase = true) -> {
                    val parts = line.split(ws)
                    if (parts.size >= 4) {
                        verts.add(
                            Vec3(
                                parts[1].toFloatOrNull() ?: 0f,
                                parts[2].toFloatOrNull() ?: 0f,
                                parts[3].toFloatOrNull() ?: 0f
                            )
                        )
                        if (verts.size == 3) {
                            val n = if (currentNormal.lengthSq() > 1e-6f) {
                                currentNormal
                            } else {
                                (verts[1] - verts[0]).cross(verts[2] - verts[0]).normalized()
                            }
                            builder.addTri(verts[0], verts[1], verts[2], n, n, n)
                            verts.clear()
                        }
                    }
                }
            }
        }
        return builder.build()
    }
}
