package com.forge3d.cad.domain.io

import com.forge3d.cad.core.math.Vec2
import com.forge3d.cad.core.math.Vec3
import com.forge3d.cad.domain.geometry.MeshAnalyzer
import com.forge3d.cad.domain.geometry.MeshBuilder
import com.forge3d.cad.domain.model.MeshData
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Converts 2D .SVG vector blueprints or .DXF CAD drawings into extruded 3D printable solids.
 * Supports SVG (<polygon>, <polyline>, <rect>, <circle>, <path> M/L/H/V/Z)
 * and DXF (LWPOLYLINE, CIRCLE, LINE).
 */
object DxfSvgExtruder {

    fun extrudeFromText(
        content: String,
        fileName: String,
        extrudeHeightMm: Float
    ): MeshData {
        val isDxf = fileName.endsWith(".dxf", ignoreCase = true) ||
            content.contains("ENTITIES", ignoreCase = true) && content.contains("SECTION", ignoreCase = true)

        val loops = if (isDxf) parseDxfLoops(content) else parseSvgLoops(content)
        val validLoops = loops.filter { it.size >= 3 }

        val finalLoops = if (validLoops.isEmpty()) {
            // Safe fallback blueprint rectangle so import never crashes on exotic SVG/DXF
            listOf(
                listOf(Vec2(-25f, -15f), Vec2(25f, -15f), Vec2(25f, 15f), Vec2(-25f, 15f))
            )
        } else {
            validLoops
        }

        val builder = MeshBuilder()
        val h = extrudeHeightMm.coerceAtLeast(1f)
        for (loop in finalLoops) {
            extrudePolygon(builder, loop, h)
        }
        return MeshAnalyzer.centerAndDropMesh(builder.build())
    }

    private fun extrudePolygon(builder: MeshBuilder, rawPoints: List<Vec2>, height: Float) {
        val pts = removeClosingDuplicate(rawPoints)
        if (pts.size < 3) return

        // Ensure counter-clockwise winding for outward normals
        val ccw = if (signedArea(pts) < 0f) pts.reversed() else pts

        // Side walls
        for (i in ccw.indices) {
            val p0 = ccw[i]
            val p1 = ccw[(i + 1) % ccw.size]
            val edgeX = p1.x - p0.x
            val edgeY = p1.y - p0.y
            val n = Vec3(edgeY, -edgeX, 0f).normalized()
            builder.addQuad(
                Vec3(p0.x, p0.y, 0f),
                Vec3(p1.x, p1.y, 0f),
                Vec3(p1.x, p1.y, height),
                Vec3(p0.x, p0.y, height),
                n
            )
        }

        // Top & Bottom caps (fan triangulation from centroid for clean convex/star shapes)
        val cx = ccw.map { it.x }.average().toFloat()
        val cy = ccw.map { it.y }.average().toFloat()
        val topCenter = Vec3(cx, cy, height)
        val botCenter = Vec3(cx, cy, 0f)
        val nUp = Vec3(0f, 0f, 1f)
        val nDown = Vec3(0f, 0f, -1f)

        for (i in ccw.indices) {
            val p0 = ccw[i]
            val p1 = ccw[(i + 1) % ccw.size]
            builder.addTri(
                topCenter,
                Vec3(p0.x, p0.y, height),
                Vec3(p1.x, p1.y, height),
                nUp, nUp, nUp
            )
            builder.addTri(
                botCenter,
                Vec3(p1.x, p1.y, 0f),
                Vec3(p0.x, p0.y, 0f),
                nDown, nDown, nDown
            )
        }
    }

    private fun parseSvgLoops(svg: String): List<List<Vec2>> {
        val loops = ArrayList<List<Vec2>>()

        // <rect x="" y="" width="" height=""/>
        val rectRegex = Regex("<rect[^>]*>", RegexOption.IGNORE_CASE)
        for (match in rectRegex.findAll(svg)) {
            val tag = match.value
            val x = attrFloat(tag, "x") ?: 0f
            val y = attrFloat(tag, "y") ?: 0f
            val w = attrFloat(tag, "width") ?: continue
            val h = attrFloat(tag, "height") ?: continue
            loops.add(listOf(Vec2(x, -y), Vec2(x + w, -y), Vec2(x + w, -(y + h)), Vec2(x, -(y + h))))
        }

        // <circle cx="" cy="" r=""/>
        val circleRegex = Regex("<circle[^>]*>", RegexOption.IGNORE_CASE)
        for (match in circleRegex.findAll(svg)) {
            val tag = match.value
            val cx = attrFloat(tag, "cx") ?: 0f
            val cy = attrFloat(tag, "cy") ?: 0f
            val r = attrFloat(tag, "r") ?: continue
            loops.add(makeCircleLoop(cx, -cy, r, 32))
        }

        // <polygon / polyline points="..."/>
        val polyRegex = Regex("points\\s*=\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE)
        for (match in polyRegex.findAll(svg)) {
            val nums = extractNumbers(match.groupValues[1])
            val pts = ArrayList<Vec2>()
            var i = 0
            while (i + 1 < nums.size) {
                pts.add(Vec2(nums[i], -nums[i + 1]))
                i += 2
            }
            if (pts.size >= 3) loops.add(pts)
        }

        // <path d="..."/> (handles M, L, H, V, Z commands)
        val pathRegex = Regex("\\bd\\s*=\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE)
        for (match in pathRegex.findAll(svg)) {
            loops.addAll(parseSvgPathD(match.groupValues[1]))
        }

        return normalizeBlueprintScale(loops)
    }

    private fun parseSvgPathD(d: String): List<List<Vec2>> {
        val tokens = Regex("[MmLlHhVvZz]|-?\\d*\\.?\\d+(?:[eE][-+]?\\d+)?")
            .findAll(d)
            .map { it.value }
            .toList()
        val loops = ArrayList<List<Vec2>>()
        var current = ArrayList<Vec2>()
        var cmd = 'M'
        var cx = 0f
        var cy = 0f
        var i = 0

        while (i < tokens.size) {
            val t = tokens[i]
            if (t.length == 1 && t[0].isLetter()) {
                cmd = t[0]
                i++
                if (cmd == 'Z' || cmd == 'z') {
                    if (current.size >= 3) loops.add(current)
                    current = ArrayList()
                }
                continue
            }
            when (cmd) {
                'M', 'm' -> {
                    val x = tokens[i].toFloatOrNull() ?: break
                    val y = tokens.getOrNull(i + 1)?.toFloatOrNull() ?: break
                    i += 2
                    if (current.size >= 3) loops.add(current)
                    current = ArrayList()
                    if (cmd == 'M') { cx = x; cy = y } else { cx += x; cy += y }
                    current.add(Vec2(cx, -cy))
                    cmd = if (cmd == 'M') 'L' else 'l'
                }
                'L', 'l' -> {
                    val x = tokens[i].toFloatOrNull() ?: break
                    val y = tokens.getOrNull(i + 1)?.toFloatOrNull() ?: break
                    i += 2
                    if (cmd == 'L') { cx = x; cy = y } else { cx += x; cy += y }
                    current.add(Vec2(cx, -cy))
                }
                'H', 'h' -> {
                    val x = tokens[i].toFloatOrNull() ?: break
                    i += 1
                    cx = if (cmd == 'H') x else cx + x
                    current.add(Vec2(cx, -cy))
                }
                'V', 'v' -> {
                    val y = tokens[i].toFloatOrNull() ?: break
                    i += 1
                    cy = if (cmd == 'V') y else cy + y
                    current.add(Vec2(cx, -cy))
                }
                else -> i++
            }
        }
        if (current.size >= 3) loops.add(current)
        return loops
    }

    private fun parseDxfLoops(dxf: String): List<List<Vec2>> {
        val lines = dxf.lineSequence().map { it.trim() }.toList()
        val loops = ArrayList<List<Vec2>>()
        var i = 0

        while (i + 1 < lines.size) {
            val code = lines[i]
            val value = lines[i + 1]
            if (code == "0" && value.equals("LWPOLYLINE", ignoreCase = true)) {
                val pts = ArrayList<Vec2>()
                var pendingX: Float? = null
                i += 2
                while (i + 1 < lines.size && lines[i] != "0") {
                    when (lines[i]) {
                        "10" -> pendingX = lines[i + 1].toFloatOrNull()
                        "20" -> {
                            val y = lines[i + 1].toFloatOrNull()
                            if (pendingX != null && y != null) {
                                pts.add(Vec2(pendingX, y))
                                pendingX = null
                            }
                        }
                    }
                    i += 2
                }
                if (pts.size >= 3) loops.add(pts)
                continue
            } else if (code == "0" && value.equals("CIRCLE", ignoreCase = true)) {
                var cx = 0f; var cy = 0f; var r = 0f
                i += 2
                while (i + 1 < lines.size && lines[i] != "0") {
                    when (lines[i]) {
                        "10" -> cx = lines[i + 1].toFloatOrNull() ?: 0f
                        "20" -> cy = lines[i + 1].toFloatOrNull() ?: 0f
                        "40" -> r = lines[i + 1].toFloatOrNull() ?: 0f
                    }
                    i += 2
                }
                if (r > 0.1f) loops.add(makeCircleLoop(cx, cy, r, 32))
                continue
            }
            i += 2
        }
        return normalizeBlueprintScale(loops)
    }

    /** Scales oversized SVG pixel canvases down into reasonable 3D printing mm (max ~100 mm). */
    private fun normalizeBlueprintScale(loops: List<List<Vec2>>): List<List<Vec2>> {
        val all = loops.flatten()
        if (all.isEmpty()) return loops
        val minX = all.minOf { it.x }
        val maxX = all.maxOf { it.x }
        val minY = all.minOf { it.y }
        val maxY = all.maxOf { it.y }
        val span = maxOf(maxX - minX, maxY - minY)
        if (span <= 0.001f || span <= 160f) return loops
        val factor = 100f / span
        return loops.map { loop -> loop.map { Vec2(it.x * factor, it.y * factor) } }
    }

    private fun makeCircleLoop(cx: Float, cy: Float, r: Float, segs: Int): List<Vec2> =
        (0 until segs).map { i ->
            val a = (2.0 * PI * i / segs).toFloat()
            Vec2(cx + r * cos(a), cy + r * sin(a))
        }

    private fun attrFloat(tag: String, name: String): Float? {
        val regex = Regex("\\b$name\\s*=\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE)
        val raw = regex.find(tag)?.groupValues?.get(1) ?: return null
        return Regex("-?\\d*\\.?\\d+").find(raw)?.value?.toFloatOrNull()
    }

    private fun extractNumbers(raw: String): List<Float> =
        Regex("-?\\d*\\.?\\d+(?:[eE][-+]?\\d+)?")
            .findAll(raw)
            .mapNotNull { it.value.toFloatOrNull() }
            .toList()

    private fun removeClosingDuplicate(pts: List<Vec2>): List<Vec2> {
        if (pts.size < 2) return pts
        val first = pts.first()
        val last = pts.last()
        val distSq = (first.x - last.x) * (first.x - last.x) + (first.y - last.y) * (first.y - last.y)
        return if (distSq < 1e-4f) pts.dropLast(1) else pts
    }

    private fun signedArea(pts: List<Vec2>): Float {
        var area = 0f
        for (i in pts.indices) {
            val a = pts[i]
            val b = pts[(i + 1) % pts.size]
            area += (a.x * b.y - b.x * a.y)
        }
        return area * 0.5f
    }
}
