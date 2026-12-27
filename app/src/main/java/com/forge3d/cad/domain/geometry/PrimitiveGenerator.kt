package com.forge3d.cad.domain.geometry

import com.forge3d.cad.core.math.Vec3
import com.forge3d.cad.domain.model.MeshData
import com.forge3d.cad.domain.model.PrimitiveParams
import com.forge3d.cad.domain.model.PrimitiveType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object PrimitiveGenerator {

    fun generate(type: PrimitiveType, params: PrimitiveParams): MeshData {
        val w = params.width.coerceAtLeast(1f)
        val d = params.depth.coerceAtLeast(1f)
        val h = params.height.coerceAtLeast(1f)
        val r = params.radius.coerceAtLeast(0.5f)
        val wall = params.wallThickness.coerceAtLeast(0f)

        return when (type) {
            PrimitiveType.CUBE -> {
                if (wall > 0.2f && wall * 2f < minOf(w, d)) {
                    createHollowBox(w, d, h, wall)
                } else {
                    createBox(w, d, h)
                }
            }
            PrimitiveType.CYLINDER -> {
                if (wall > 0.2f && wall < r) {
                    createHollowCylinder(r, r - wall, h, 36)
                } else {
                    createCylinder(r, r, h, 36)
                }
            }
            PrimitiveType.SPHERE -> createSphere(r, 28, 18)
            PrimitiveType.CONE -> createCylinder(r, 0.0f, h, 36)
            PrimitiveType.TORUS -> {
                val tube = (if (wall > 0.5f) wall else r * 0.28f).coerceIn(0.5f, r * 0.8f)
                createTorus(r, tube, 36, 18)
            }
            PrimitiveType.PRISM -> {
                if (wall > 0.2f && wall < r) {
                    createHollowCylinder(r, r - wall, h, 6)
                } else {
                    createCylinder(r, r, h, 6)
                }
            }
        }
    }

    /** Generates an axis-aligned box with bottom face on Z = 0. */
    fun createBox(width: Float, depth: Float, height: Float): MeshData {
        val builder = MeshBuilder()
        val hx = width * 0.5f
        val hy = depth * 0.5f
        val z0 = 0f
        val z1 = height

        // Top (+Z)
        builder.addQuad(
            Vec3(-hx, -hy, z1), Vec3(hx, -hy, z1),
            Vec3(hx, hy, z1), Vec3(-hx, hy, z1),
            Vec3(0f, 0f, 1f)
        )
        // Bottom (-Z)
        builder.addQuad(
            Vec3(-hx, hy, z0), Vec3(hx, hy, z0),
            Vec3(hx, -hy, z0), Vec3(-hx, -hy, z0),
            Vec3(0f, 0f, -1f)
        )
        // Front (-Y)
        builder.addQuad(
            Vec3(-hx, -hy, z0), Vec3(hx, -hy, z0),
            Vec3(hx, -hy, z1), Vec3(-hx, -hy, z1),
            Vec3(0f, -1f, 0f)
        )
        // Back (+Y)
        builder.addQuad(
            Vec3(hx, hy, z0), Vec3(-hx, hy, z0),
            Vec3(-hx, hy, z1), Vec3(hx, hy, z1),
            Vec3(0f, 1f, 0f)
        )
        // Right (+X)
        builder.addQuad(
            Vec3(hx, -hy, z0), Vec3(hx, hy, z0),
            Vec3(hx, hy, z1), Vec3(hx, -hy, z1),
            Vec3(1f, 0f, 0f)
        )
        // Left (-X)
        builder.addQuad(
            Vec3(-hx, hy, z0), Vec3(-hx, -hy, z0),
            Vec3(-hx, -hy, z1), Vec3(-hx, hy, z1),
            Vec3(-1f, 0f, 0f)
        )
        return builder.build()
    }

    /** Generates an open-top hollow rectangular enclosure (shell) with base thickness = wall. */
    fun createHollowBox(width: Float, depth: Float, height: Float, wall: Float): MeshData {
        val builder = MeshBuilder()
        val hx = width * 0.5f
        val hy = depth * 0.5f
        val ihx = (hx - wall).coerceAtLeast(0.5f)
        val ihy = (hy - wall).coerceAtLeast(0.5f)
        val z0 = 0f
        val zBase = wall.coerceAtMost(height * 0.8f)
        val z1 = height

        // Outer walls
        builder.addQuad(Vec3(-hx, -hy, z0), Vec3(hx, -hy, z0), Vec3(hx, -hy, z1), Vec3(-hx, -hy, z1), Vec3(0f, -1f, 0f))
        builder.addQuad(Vec3(hx, hy, z0), Vec3(-hx, hy, z0), Vec3(-hx, hy, z1), Vec3(hx, hy, z1), Vec3(0f, 1f, 0f))
        builder.addQuad(Vec3(hx, -hy, z0), Vec3(hx, hy, z0), Vec3(hx, hy, z1), Vec3(hx, -hy, z1), Vec3(1f, 0f, 0f))
        builder.addQuad(Vec3(-hx, hy, z0), Vec3(-hx, -hy, z0), Vec3(-hx, -hy, z1), Vec3(-hx, hy, z1), Vec3(-1f, 0f, 0f))
        // Bottom (-Z)
        builder.addQuad(Vec3(-hx, hy, z0), Vec3(hx, hy, z0), Vec3(hx, -hy, z0), Vec3(-hx, -hy, z0), Vec3(0f, 0f, -1f))
        // Inner floor (+Z)
        builder.addQuad(Vec3(-ihx, -ihy, zBase), Vec3(ihx, -ihy, zBase), Vec3(ihx, ihy, zBase), Vec3(-ihx, ihy, zBase), Vec3(0f, 0f, 1f))
        // Inner walls (inward normals)
        builder.addQuad(Vec3(ihx, -ihy, zBase), Vec3(-ihx, -ihy, zBase), Vec3(-ihx, -ihy, z1), Vec3(ihx, -ihy, z1), Vec3(0f, 1f, 0f))
        builder.addQuad(Vec3(-ihx, ihy, zBase), Vec3(ihx, ihy, zBase), Vec3(ihx, ihy, z1), Vec3(-ihx, ihy, z1), Vec3(0f, -1f, 0f))
        builder.addQuad(Vec3(ihx, ihy, zBase), Vec3(ihx, -ihy, zBase), Vec3(ihx, -ihy, z1), Vec3(ihx, ihy, z1), Vec3(-1f, 0f, 0f))
        builder.addQuad(Vec3(-ihx, -ihy, zBase), Vec3(-ihx, ihy, zBase), Vec3(-ihx, ihy, z1), Vec3(-ihx, -ihy, z1), Vec3(1f, 0f, 0f))
        // Top rim (+Z)
        builder.addQuad(Vec3(-hx, -hy, z1), Vec3(hx, -hy, z1), Vec3(ihx, -ihy, z1), Vec3(-ihx, -ihy, z1), Vec3(0f, 0f, 1f))
        builder.addQuad(Vec3(hx, hy, z1), Vec3(-hx, hy, z1), Vec3(-ihx, ihy, z1), Vec3(ihx, ihy, z1), Vec3(0f, 0f, 1f))
        builder.addQuad(Vec3(hx, -hy, z1), Vec3(hx, hy, z1), Vec3(ihx, ihy, z1), Vec3(ihx, -ihy, z1), Vec3(0f, 0f, 1f))
        builder.addQuad(Vec3(-hx, hy, z1), Vec3(-hx, -hy, z1), Vec3(-ihx, -ihy, z1), Vec3(-ihx, ihy, z1), Vec3(0f, 0f, 1f))
        return builder.build()
    }

    /** Generates a cylinder, cone (topRadius == 0), or polygonal prism (segments == 6). */
    fun createCylinder(
        bottomRadius: Float,
        topRadius: Float,
        height: Float,
        segments: Int
    ): MeshData {
        val builder = MeshBuilder()
        val segs = segments.coerceAtLeast(3)
        val step = (2.0 * PI / segs).toFloat()
        val isCone = topRadius <= 1e-4f
        val slopeZ = if (height > 1e-4f) (bottomRadius - topRadius) / height else 0f

        for (i in 0 until segs) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0)
            val s0 = sin(a0)
            val c1 = cos(a1)
            val s1 = sin(a1)

            val b0 = Vec3(bottomRadius * c0, bottomRadius * s0, 0f)
            val b1 = Vec3(bottomRadius * c1, bottomRadius * s1, 0f)
            val t0 = Vec3(topRadius * c0, topRadius * s0, height)
            val t1 = Vec3(topRadius * c1, topRadius * s1, height)

            val n0 = Vec3(c0, s0, slopeZ).normalized()
            val n1 = Vec3(c1, s1, slopeZ).normalized()

            if (isCone) {
                val nApex = Vec3(cos((a0 + a1) * 0.5f), sin((a0 + a1) * 0.5f), slopeZ).normalized()
                builder.addTri(b0, b1, Vec3(0f, 0f, height), n0, n1, nApex)
            } else {
                builder.addQuadSmooth(b0, b1, t1, t0, n0, n1, n1, n0)
                // Top cap
                builder.addTri(
                    Vec3(0f, 0f, height), t0, t1,
                    Vec3(0f, 0f, 1f), Vec3(0f, 0f, 1f), Vec3(0f, 0f, 1f)
                )
            }

            // Bottom cap
            builder.addTri(
                Vec3(0f, 0f, 0f), b1, b0,
                Vec3(0f, 0f, -1f), Vec3(0f, 0f, -1f), Vec3(0f, 0f, -1f)
            )
        }
        return builder.build()
    }

    /** Generates a hollow tube / pipe / ring with flat top and bottom faces. */
    fun createHollowCylinder(
        outerRadius: Float,
        innerRadius: Float,
        height: Float,
        segments: Int
    ): MeshData {
        val builder = MeshBuilder()
        val segs = segments.coerceAtLeast(6)
        val rOut = outerRadius.coerceAtLeast(1f)
        val rIn = innerRadius.coerceIn(0.3f, rOut - 0.2f)
        val step = (2.0 * PI / segs).toFloat()

        for (i in 0 until segs) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0)
            val s0 = sin(a0)
            val c1 = cos(a1)
            val s1 = sin(a1)

            val ob0 = Vec3(rOut * c0, rOut * s0, 0f)
            val ob1 = Vec3(rOut * c1, rOut * s1, 0f)
            val ot0 = Vec3(rOut * c0, rOut * s0, height)
            val ot1 = Vec3(rOut * c1, rOut * s1, height)

            val ib0 = Vec3(rIn * c0, rIn * s0, 0f)
            val ib1 = Vec3(rIn * c1, rIn * s1, 0f)
            val it0 = Vec3(rIn * c0, rIn * s0, height)
            val it1 = Vec3(rIn * c1, rIn * s1, height)

            val nOut0 = Vec3(c0, s0, 0f)
            val nOut1 = Vec3(c1, s1, 0f)

            // Outer wall
            builder.addQuadSmooth(ob0, ob1, ot1, ot0, nOut0, nOut1, nOut1, nOut0)
            // Inner wall
            builder.addQuadSmooth(ib1, ib0, it0, it1, -nOut1, -nOut0, -nOut0, -nOut1)
            // Top annulus
            builder.addQuad(ot0, ot1, it1, it0, Vec3(0f, 0f, 1f))
            // Bottom annulus
            builder.addQuad(ob1, ob0, ib0, ib1, Vec3(0f, 0f, -1f))
        }
        return builder.build()
    }

    /** Generates a UV sphere whose bottom pole rests at Z = 0. */
    fun createSphere(radius: Float, slices: Int, stacks: Int): MeshData {
        val builder = MeshBuilder()
        val sl = slices.coerceAtLeast(8)
        val st = stacks.coerceAtLeast(6)

        for (lat in 0 until st) {
            val v0 = lat.toFloat() / st
            val v1 = (lat + 1).toFloat() / st
            val phi0 = (PI * v0 - PI / 2.0).toFloat()
            val phi1 = (PI * v1 - PI / 2.0).toFloat()

            for (lon in 0 until sl) {
                val u0 = lon.toFloat() / sl
                val u1 = (lon + 1).toFloat() / sl
                val theta0 = (2.0 * PI * u0).toFloat()
                val theta1 = (2.0 * PI * u1).toFloat()

                val n00 = Vec3(cos(phi0) * cos(theta0), cos(phi0) * sin(theta0), sin(phi0))
                val n10 = Vec3(cos(phi0) * cos(theta1), cos(phi0) * sin(theta1), sin(phi0))
                val n11 = Vec3(cos(phi1) * cos(theta1), cos(phi1) * sin(theta1), sin(phi1))
                val n01 = Vec3(cos(phi1) * cos(theta0), cos(phi1) * sin(theta0), sin(phi1))

                val offset = Vec3(0f, 0f, radius)
                builder.addQuadSmooth(
                    n00 * radius + offset,
                    n10 * radius + offset,
                    n11 * radius + offset,
                    n01 * radius + offset,
                    n00, n10, n11, n01
                )
            }
        }
        return builder.build()
    }

    /** Generates a torus resting on Z = 0. */
    fun createTorus(majorRadius: Float, minorRadius: Float, majorSegs: Int, minorSegs: Int): MeshData {
        val builder = MeshBuilder()
        val maj = majorSegs.coerceAtLeast(12)
        val min = minorSegs.coerceAtLeast(8)

        for (i in 0 until maj) {
            val u0 = (2.0 * PI * i / maj).toFloat()
            val u1 = (2.0 * PI * (i + 1) / maj).toFloat()
            for (j in 0 until min) {
                val v0 = (2.0 * PI * j / min).toFloat()
                val v1 = (2.0 * PI * (j + 1) / min).toFloat()

                val (p00, n00) = torusPoint(majorRadius, minorRadius, u0, v0)
                val (p10, n10) = torusPoint(majorRadius, minorRadius, u1, v0)
                val (p11, n11) = torusPoint(majorRadius, minorRadius, u1, v1)
                val (p01, n01) = torusPoint(majorRadius, minorRadius, u0, v1)

                builder.addQuadSmooth(p00, p10, p11, p01, n00, n10, n11, n01)
            }
        }
        return builder.build()
    }

    private fun torusPoint(R: Float, r: Float, u: Float, v: Float): Pair<Vec3, Vec3> {
        val cu = cos(u)
        val su = sin(u)
        val cv = cos(v)
        val sv = sin(v)
        val normal = Vec3(cu * cv, su * cv, sv).normalized()
        val pos = Vec3((R + r * cv) * cu, (R + r * cv) * su, r * sv + r)
        return pos to normal
    }

    /** Generates a cool quadcopter drone frame mesh for the initial workspace showcase. */
    fun createDroneFrameSample(): MeshData {
        val armLength = 68f
        val armWidth = 10f
        val thickness = 6f
        val hubRadius = 22f
        val motorOuter = 13f
        val motorInner = 6f
        val motorHeight = 9f

        val parts = mutableListOf<MeshData>()
        parts += createCylinder(hubRadius, hubRadius, thickness, 24)
        for (i in 0 until 4) {
            val angleDeg = 45f + i * 90f
            val rad = Math.toRadians(angleDeg.toDouble()).toFloat()
            val cosA = cos(rad)
            val sinA = sin(rad)
            val arm = createBox(armLength, armWidth, thickness)
            parts += MeshAnalyzer.transformMesh(
                arm,
                position = Vec3(cosA * armLength * 0.42f, sinA * armLength * 0.42f, 0f),
                rotationDeg = Vec3(0f, 0f, angleDeg),
                scale = Vec3(1f, 1f, 1f)
            )
            val mount = createHollowCylinder(motorOuter, motorInner, motorHeight, 24)
            parts += MeshAnalyzer.transformMesh(
                mount,
                position = Vec3(cosA * armLength * 0.85f, sinA * armLength * 0.85f, 0f),
                rotationDeg = Vec3.ZERO,
                scale = Vec3(1f, 1f, 1f)
            )
        }
        return MeshAnalyzer.mergeMeshes(parts)
    }
}

class MeshBuilder {
    private val positions = ArrayList<Float>(1024)
    private val normals = ArrayList<Float>(1024)
    private val indices = ArrayList<Int>(1024)

    fun addVertex(p: Vec3, n: Vec3): Int {
        val idx = positions.size / 3
        positions.add(p.x)
        positions.add(p.y)
        positions.add(p.z)
        normals.add(n.x)
        normals.add(n.y)
        normals.add(n.z)
        return idx
    }

    fun addTri(a: Vec3, b: Vec3, c: Vec3, na: Vec3, nb: Vec3, nc: Vec3) {
        indices.add(addVertex(a, na))
        indices.add(addVertex(b, nb))
        indices.add(addVertex(c, nc))
    }

    fun addFlatTri(a: Vec3, b: Vec3, c: Vec3) {
        val n = (b - a).cross(c - a).normalized()
        addTri(a, b, c, n, n, n)
    }

    fun addQuad(a: Vec3, b: Vec3, c: Vec3, d: Vec3, n: Vec3) {
        val ia = addVertex(a, n)
        val ib = addVertex(b, n)
        val ic = addVertex(c, n)
        val id = addVertex(d, n)
        indices.add(ia); indices.add(ib); indices.add(ic)
        indices.add(ia); indices.add(ic); indices.add(id)
    }

    fun addQuadSmooth(a: Vec3, b: Vec3, c: Vec3, d: Vec3, na: Vec3, nb: Vec3, nc: Vec3, nd: Vec3) {
        val ia = addVertex(a, na)
        val ib = addVertex(b, nb)
        val ic = addVertex(c, nc)
        val id = addVertex(d, nd)
        indices.add(ia); indices.add(ib); indices.add(ic)
        indices.add(ia); indices.add(ic); indices.add(id)
    }

    fun build(): MeshData = MeshData(
        positions = positions.toFloatArray(),
        normals = normals.toFloatArray(),
        indices = indices.toIntArray()
    )
}
