package com.forge3d.cad.engine

import android.graphics.Color
import android.opengl.GLES32
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.forge3d.cad.core.math.Vec3
import com.forge3d.cad.domain.geometry.MeshAnalyzer
import com.forge3d.cad.domain.model.CadSettings
import com.forge3d.cad.domain.model.MeshData
import com.forge3d.cad.domain.model.RenderMode
import com.forge3d.cad.domain.model.SceneObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class CadRenderer(
    val camera: OrbitCamera = OrbitCamera()
) : GLSurfaceView.Renderer {

    @Volatile
    private var sceneObjects: List<SceneObject> = emptyList()

    @Volatile
    private var selectedIds: Set<String> = emptySet()

    @Volatile
    private var settings: CadSettings = CadSettings()

    @Volatile
    private var gridDirty: Boolean = true

    private var meshProgram = 0
    private var lineProgram = 0

    // Mesh shader uniforms
    private var uMvpMatrixLoc = -1
    private var uModelMatrixLoc = -1
    private var uNormalMatrixLoc = -1
    private var uBaseColorLoc = -1
    private var uCameraPosLoc = -1
    private var uAlphaLoc = -1
    private var uSelectedLoc = -1
    private var uIsWireLoc = -1

    // Line shader uniforms
    private var uVpMatrixLoc = -1

    // Cached GL buffers for grid & axes
    private var gridBuffer: FloatBuffer? = null
    private var gridVertexCount = 0

    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val normalMatrix = FloatArray(9)

    // Simple per-mesh buffer cache keyed by object ID + mesh identity
    private class CachedGpuMesh(
        val mesh: MeshData,
        val posBuffer: FloatBuffer,
        val normBuffer: FloatBuffer,
        val idxBuffer: IntBuffer,
        val wireIdxBuffer: IntBuffer
    )

    private val meshCache = HashMap<String, CachedGpuMesh>()

    fun updateState(
        objects: List<SceneObject>,
        selectedIds: Set<String>,
        settings: CadSettings
    ) {
        if (this.settings.bedWidthMm != settings.bedWidthMm ||
            this.settings.bedDepthMm != settings.bedDepthMm
        ) {
            gridDirty = true
        }
        this.sceneObjects = objects
        this.selectedIds = selectedIds
        this.settings = settings
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES32.glClearColor(0.02f, 0.02f, 0.027f, 1.0f) // Pure AMOLED #050507
        GLES32.glEnable(GLES32.GL_DEPTH_TEST)
        GLES32.glDepthFunc(GLES32.GL_LEQUAL)
        GLES32.glEnable(GLES32.GL_BLEND)
        GLES32.glBlendFunc(GLES32.GL_SRC_ALPHA, GLES32.GL_ONE_MINUS_SRC_ALPHA)

        meshProgram = CadShaders.compileProgram(
            CadShaders.MESH_VERTEX_SHADER,
            CadShaders.MESH_FRAGMENT_SHADER
        )
        uMvpMatrixLoc = GLES32.glGetUniformLocation(meshProgram, "uMvpMatrix")
        uModelMatrixLoc = GLES32.glGetUniformLocation(meshProgram, "uModelMatrix")
        uNormalMatrixLoc = GLES32.glGetUniformLocation(meshProgram, "uNormalMatrix")
        uBaseColorLoc = GLES32.glGetUniformLocation(meshProgram, "uBaseColor")
        uCameraPosLoc = GLES32.glGetUniformLocation(meshProgram, "uCameraPos")
        uAlphaLoc = GLES32.glGetUniformLocation(meshProgram, "uAlpha")
        uSelectedLoc = GLES32.glGetUniformLocation(meshProgram, "uSelected")
        uIsWireLoc = GLES32.glGetUniformLocation(meshProgram, "uIsWire")

        lineProgram = CadShaders.compileProgram(
            CadShaders.LINE_VERTEX_SHADER,
            CadShaders.LINE_FRAGMENT_SHADER
        )
        uVpMatrixLoc = GLES32.glGetUniformLocation(lineProgram, "uVpMatrix")

        gridDirty = true
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES32.glViewport(0, 0, width, height)
        camera.viewportWidth = width
        camera.viewportHeight = height
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES32.glClear(GLES32.GL_COLOR_BUFFER_BIT or GLES32.GL_DEPTH_BUFFER_BIT)
        if (meshProgram == 0 || lineProgram == 0) return

        camera.updateMatrices()
        val currentSettings = settings
        val objects = sceneObjects
        val activeIds = selectedIds

        if (gridDirty) {
            rebuildGrid(currentSettings.bedWidthMm, currentSettings.bedDepthMm)
            gridDirty = false
        }

        // 1. Draw Build Plate Grid & RGB Origin Axes
        drawLinesBuffer(gridBuffer, gridVertexCount, 1.3f)

        // 2. Draw Scene Objects
        val renderMode = currentSettings.renderMode
        val eye = camera.eyePosition
        GLES32.glUseProgram(meshProgram)
        GLES32.glUniform3f(uCameraPosLoc, eye.x, eye.y, eye.z)

        if (renderMode == RenderMode.XRAY) {
            GLES32.glDepthMask(false)
        } else {
            GLES32.glDepthMask(true)
        }

        // Clean stale cache entries
        val aliveIds = objects.mapTo(HashSet()) { it.id }
        meshCache.keys.retainAll(aliveIds)

        for (obj in objects) {
            if (!obj.isVisible || obj.mesh.triangleCount == 0) continue

            val cached = getOrUploadMesh(obj)
            val isSelected = if (activeIds.contains(obj.id)) 1f else 0f

            val m = MeshAnalyzer.buildModelMatrix(obj.position, obj.rotationDeg, obj.scale)
            System.arraycopy(m, 0, modelMatrix, 0, 16)
            Matrix.multiplyMM(mvpMatrix, 0, camera.viewProjectionMatrix, 0, modelMatrix, 0)
            computeNormalMatrix(modelMatrix, normalMatrix)

            GLES32.glUniformMatrix4fv(uMvpMatrixLoc, 1, false, mvpMatrix, 0)
            GLES32.glUniformMatrix4fv(uModelMatrixLoc, 1, false, modelMatrix, 0)
            GLES32.glUniformMatrix3fv(uNormalMatrixLoc, 1, false, normalMatrix, 0)

            val r = Color.red(obj.colorRgb) / 255f
            val g = Color.green(obj.colorRgb) / 255f
            val b = Color.blue(obj.colorRgb) / 255f
            GLES32.glUniform3f(uBaseColorLoc, r, g, b)
            GLES32.glUniform1f(uSelectedLoc, isSelected)

            GLES32.glEnableVertexAttribArray(0)
            GLES32.glVertexAttribPointer(0, 3, GLES32.GL_FLOAT, false, 0, cached.posBuffer)
            GLES32.glEnableVertexAttribArray(1)
            GLES32.glVertexAttribPointer(1, 3, GLES32.GL_FLOAT, false, 0, cached.normBuffer)

            when (renderMode) {
                RenderMode.SOLID -> {
                    GLES32.glUniform1f(uIsWireLoc, 0f)
                    GLES32.glUniform1f(uAlphaLoc, 1f)
                    GLES32.glDrawElements(
                        GLES32.GL_TRIANGLES,
                        obj.mesh.indices.size,
                        GLES32.GL_UNSIGNED_INT,
                        cached.idxBuffer
                    )
                }
                RenderMode.WIREFRAME -> {
                    GLES32.glUniform1f(uIsWireLoc, 1f)
                    GLES32.glUniform1f(uAlphaLoc, 1f)
                    GLES32.glLineWidth(1.5f)
                    GLES32.glDrawElements(
                        GLES32.GL_LINES,
                        cached.wireIdxBuffer.capacity(),
                        GLES32.GL_UNSIGNED_INT,
                        cached.wireIdxBuffer
                    )
                }
                RenderMode.XRAY -> {
                    GLES32.glUniform1f(uIsWireLoc, 0f)
                    GLES32.glUniform1f(uAlphaLoc, 0.28f)
                    GLES32.glDrawElements(
                        GLES32.GL_TRIANGLES,
                        obj.mesh.indices.size,
                        GLES32.GL_UNSIGNED_INT,
                        cached.idxBuffer
                    )
                }
            }

            GLES32.glDisableVertexAttribArray(0)
            GLES32.glDisableVertexAttribArray(1)
        }

        GLES32.glDepthMask(true)

        // 3. Draw Selection Bounding Box & 3D RGB Transform Gizmo on top
        val primary = objects.firstOrNull { activeIds.contains(it.id) && it.isVisible }
        if (primary != null) {
            drawSelectionOverlay(primary)
        }
    }

    private fun drawSelectionOverlay(obj: SceneObject) {
        val box = MeshAnalyzer.worldBounds(obj)
        val c = box.center
        val lines = ArrayList<Float>(128)

        // Selection bounding box edges (#E50914 dark red)
        val rr = 0.90f; val rg = 0.04f; val rb = 0.08f; val ra = 0.85f
        val x0 = box.min.x; val y0 = box.min.y; val z0 = box.min.z
        val x1 = box.max.x; val y1 = box.max.y; val z1 = box.max.z

        addLine(lines, x0, y0, z0, x1, y0, z0, rr, rg, rb, ra)
        addLine(lines, x1, y0, z0, x1, y1, z0, rr, rg, rb, ra)
        addLine(lines, x1, y1, z0, x0, y1, z0, rr, rg, rb, ra)
        addLine(lines, x0, y1, z0, x0, y0, z0, rr, rg, rb, ra)

        addLine(lines, x0, y0, z1, x1, y0, z1, rr, rg, rb, ra)
        addLine(lines, x1, y0, z1, x1, y1, z1, rr, rg, rb, ra)
        addLine(lines, x1, y1, z1, x0, y1, z1, rr, rg, rb, ra)
        addLine(lines, x0, y1, z1, x0, y0, z1, rr, rg, rb, ra)

        addLine(lines, x0, y0, z0, x0, y0, z1, rr, rg, rb, ra)
        addLine(lines, x1, y0, z0, x1, y0, z1, rr, rg, rb, ra)
        addLine(lines, x1, y1, z0, x1, y1, z1, rr, rg, rb, ra)
        addLine(lines, x0, y1, z0, x0, y1, z1, rr, rg, rb, ra)

        // Draw gizmo without depth test so axes remain clickable/visible inside models
        GLES32.glDisable(GLES32.GL_DEPTH_TEST)
        val boxBuf = toFloatBuffer(lines)
        drawLinesBuffer(boxBuf, lines.size / 7, 2.0f)

        val gizmoLines = ArrayList<Float>(64)
        val len = maxOf(box.size.x, box.size.y, box.size.z, 28f) * 0.72f
        // X axis (Red)
        addLine(gizmoLines, c.x, c.y, c.z, c.x + len, c.y, c.z, 0.96f, 0.14f, 0.18f, 1f)
        // Y axis (Green)
        addLine(gizmoLines, c.x, c.y, c.z, c.x, c.y + len, c.z, 0.18f, 0.85f, 0.42f, 1f)
        // Z axis (Blue)
        addLine(gizmoLines, c.x, c.y, c.z, c.x, c.y, c.z + len, 0.23f, 0.56f, 0.98f, 1f)

        val gizmoBuf = toFloatBuffer(gizmoLines)
        drawLinesBuffer(gizmoBuf, gizmoLines.size / 7, 4.5f)
        GLES32.glEnable(GLES32.GL_DEPTH_TEST)
    }

    private fun drawLinesBuffer(buffer: FloatBuffer?, vertexCount: Int, lineWidth: Float) {
        if (buffer == null || vertexCount <= 0) return
        GLES32.glUseProgram(lineProgram)
        GLES32.glUniformMatrix4fv(uVpMatrixLoc, 1, false, camera.viewProjectionMatrix, 0)
        GLES32.glLineWidth(lineWidth)

        buffer.position(0)
        GLES32.glEnableVertexAttribArray(0)
        GLES32.glVertexAttribPointer(0, 3, GLES32.GL_FLOAT, false, 7 * 4, buffer)

        buffer.position(3)
        GLES32.glEnableVertexAttribArray(1)
        GLES32.glVertexAttribPointer(1, 4, GLES32.GL_FLOAT, false, 7 * 4, buffer)

        GLES32.glDrawArrays(GLES32.GL_LINES, 0, vertexCount)

        GLES32.glDisableVertexAttribArray(0)
        GLES32.glDisableVertexAttribArray(1)
    }

    private fun rebuildGrid(bedW: Float, bedD: Float) {
        val hw = bedW * 0.5f
        val hd = bedD * 0.5f
        val data = ArrayList<Float>(4096)

        val minorStep = 10f
        var x = -hw
        while (x <= hw + 0.01f) {
            val isMajor = kotlin.math.abs(x % 50f) < 0.01f || kotlin.math.abs(kotlin.math.abs(x) - hw) < 0.1f
            val v = if (isMajor) 0.28f else 0.15f
            addLine(data, x, -hd, 0f, x, hd, 0f, v, v, v + 0.02f, 0.85f)
            x += minorStep
        }
        var y = -hd
        while (y <= hd + 0.01f) {
            val isMajor = kotlin.math.abs(y % 50f) < 0.01f || kotlin.math.abs(kotlin.math.abs(y) - hd) < 0.1f
            val v = if (isMajor) 0.28f else 0.15f
            addLine(data, -hw, y, 0f, hw, y, 0f, v, v, v + 0.02f, 0.85f)
            y += minorStep
        }

        // Crisp outer build plate border
        addLine(data, -hw, -hd, 0.05f, hw, -hd, 0.05f, 0.42f, 0.44f, 0.50f, 1f)
        addLine(data, hw, -hd, 0.05f, hw, hd, 0.05f, 0.42f, 0.44f, 0.50f, 1f)
        addLine(data, hw, hd, 0.05f, -hw, hd, 0.05f, 0.42f, 0.44f, 0.50f, 1f)
        addLine(data, -hw, hd, 0.05f, -hw, -hd, 0.05f, 0.42f, 0.44f, 0.50f, 1f)

        // Origin RGB axes (X = Red, Y = Green, Z = Blue)
        val axisLen = 45f
        addLine(data, 0f, 0f, 0.15f, axisLen, 0f, 0.15f, 0.90f, 0.04f, 0.08f, 1f)
        addLine(data, 0f, 0f, 0.15f, 0f, axisLen, 0.15f, 0.18f, 0.85f, 0.42f, 1f)
        addLine(data, 0f, 0f, 0.15f, 0f, 0f, axisLen, 0.23f, 0.56f, 0.98f, 1f)

        gridBuffer = toFloatBuffer(data)
        gridVertexCount = data.size / 7
    }

    private fun getOrUploadMesh(obj: SceneObject): CachedGpuMesh {
        val existing = meshCache[obj.id]
        if (existing != null && existing.mesh === obj.mesh) {
            return existing
        }
        val m = obj.mesh
        val posBuf = toDirectFloatBuffer(m.positions)
        val normBuf = toDirectFloatBuffer(m.normals)
        val idxBuf = toDirectIntBuffer(m.indices)

        val wireIndices = IntArray(m.indices.size * 2)
        var i = 0
        var w = 0
        while (i + 2 < m.indices.size) {
            val a = m.indices[i]
            val b = m.indices[i + 1]
            val c = m.indices[i + 2]
            wireIndices[w++] = a; wireIndices[w++] = b
            wireIndices[w++] = b; wireIndices[w++] = c
            wireIndices[w++] = c; wireIndices[w++] = a
            i += 3
        }
        val wireBuf = toDirectIntBuffer(wireIndices)

        val created = CachedGpuMesh(m, posBuf, normBuf, idxBuf, wireBuf)
        meshCache[obj.id] = created
        return created
    }

    private fun addLine(
        out: ArrayList<Float>,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        r: Float, g: Float, b: Float, a: Float
    ) {
        out.add(x0); out.add(y0); out.add(z0); out.add(r); out.add(g); out.add(b); out.add(a)
        out.add(x1); out.add(y1); out.add(z1); out.add(r); out.add(g); out.add(b); out.add(a)
    }

    private fun computeNormalMatrix(m: FloatArray, out: FloatArray) {
        val inv = FloatArray(16)
        if (!Matrix.invertM(inv, 0, m, 0)) {
            out[0] = 1f; out[1] = 0f; out[2] = 0f
            out[3] = 0f; out[4] = 1f; out[5] = 0f
            out[6] = 0f; out[7] = 0f; out[8] = 1f
            return
        }
        // Upper 3x3 of transpose(inverse(model))
        out[0] = inv[0]; out[1] = inv[4]; out[2] = inv[8]
        out[3] = inv[1]; out[4] = inv[5]; out[5] = inv[9]
        out[6] = inv[2]; out[7] = inv[6]; out[8] = inv[10]
    }

    private fun toFloatBuffer(list: ArrayList<Float>): FloatBuffer {
        val arr = FloatArray(list.size)
        for (i in list.indices) arr[i] = list[i]
        return toDirectFloatBuffer(arr)
    }

    private fun toDirectFloatBuffer(arr: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(arr.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(arr)
                position(0)
            }

    private fun toDirectIntBuffer(arr: IntArray): IntBuffer =
        ByteBuffer.allocateDirect(arr.size * 4)
            .order(ByteOrder.nativeOrder())
            .asIntBuffer()
            .apply {
                put(arr)
                position(0)
            }
}
