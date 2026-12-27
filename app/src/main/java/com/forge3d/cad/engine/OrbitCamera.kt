package com.forge3d.cad.engine

import android.opengl.Matrix
import com.forge3d.cad.core.math.Ray
import com.forge3d.cad.core.math.Vec3
import com.forge3d.cad.domain.model.CameraPreset
import kotlin.math.cos
import kotlin.math.sin

/**
 * Z-up spherical orbit camera supporting smooth 1-finger orbit,
 * 2-finger pinch zoom, 2-finger pan, camera presets, and screen-to-world ray unprojection.
 */
class OrbitCamera {
    var target: Vec3 = Vec3(0f, 0f, 8f)
        private set
    var distance: Float = 260f
        private set
    var azimuthDeg: Float = -42f
        private set
    var elevationDeg: Float = 32f
        private set

    var viewportWidth: Int = 1080
    var viewportHeight: Int = 1920

    val viewMatrix = FloatArray(16)
    val projectionMatrix = FloatArray(16)
    val viewProjectionMatrix = FloatArray(16)
    private val invVpMatrix = FloatArray(16)

    val eyePosition: Vec3
        get() {
            val az = Math.toRadians(azimuthDeg.toDouble())
            val el = Math.toRadians(elevationDeg.toDouble())
            val cosEl = cos(el)
            return Vec3(
                x = target.x + (distance * cosEl * cos(az)).toFloat(),
                y = target.y + (distance * cosEl * sin(az)).toFloat(),
                z = target.z + (distance * sin(el)).toFloat()
            )
        }

    fun orbit(dxPixels: Float, dyPixels: Float) {
        azimuthDeg -= dxPixels * 0.35f
        elevationDeg = (elevationDeg + dyPixels * 0.32f).coerceIn(-85f, 88f)
    }

    fun zoom(scaleFactor: Float) {
        if (scaleFactor <= 0.01f) return
        distance = (distance / scaleFactor).coerceIn(25f, 950f)
    }

    fun pan(dxPixels: Float, dyPixels: Float) {
        val eye = eyePosition
        val forward = (target - eye).normalized()
        val worldUp = if (kotlin.math.abs(forward.z) > 0.98f) Vec3.UNIT_Y else Vec3.UNIT_Z
        val right = forward.cross(worldUp).normalized()
        val up = right.cross(forward).normalized()
        val factor = distance * 0.0014f
        target = target - right * (dxPixels * factor) + up * (dyPixels * factor)
    }

    fun applyPreset(preset: CameraPreset) {
        when (preset) {
            CameraPreset.TOP -> {
                azimuthDeg = -90f
                elevationDeg = 88f
                target = Vec3(0f, 0f, 0f)
            }
            CameraPreset.FRONT -> {
                azimuthDeg = -90f
                elevationDeg = 2f
                target = Vec3(0f, 0f, 15f)
            }
            CameraPreset.SIDE -> {
                azimuthDeg = 0f
                elevationDeg = 2f
                target = Vec3(0f, 0f, 15f)
            }
            CameraPreset.ISO -> {
                azimuthDeg = -45f
                elevationDeg = 35f
                target = Vec3(0f, 0f, 8f)
            }
            CameraPreset.RESET -> {
                azimuthDeg = -42f
                elevationDeg = 32f
                distance = 260f
                target = Vec3(0f, 0f, 8f)
            }
        }
    }

    fun updateMatrices() {
        val aspect = if (viewportHeight > 0) {
            viewportWidth.toFloat() / viewportHeight.toFloat()
        } else {
            1f
        }
        Matrix.perspectiveM(projectionMatrix, 0, 42f, aspect, 1f, 3000f)
        val eye = eyePosition
        val upZ = if (elevationDeg > 86f) 0f else 1f
        val upY = if (elevationDeg > 86f) 1f else 0f
        Matrix.setLookAtM(
            viewMatrix, 0,
            eye.x, eye.y, eye.z,
            target.x, target.y, target.z,
            0f, upY, upZ
        )
        Matrix.multiplyMM(viewProjectionMatrix, 0, projectionMatrix, 0, viewMatrix, 0)
    }

    /** Converts a screen tap (x, y) into a world-space picking ray. */
    fun screenPointToRay(screenX: Float, screenY: Float): Ray {
        updateMatrices()
        Matrix.invertM(invVpMatrix, 0, viewProjectionMatrix, 0)

        val ndcX = (2f * screenX / viewportWidth.coerceAtLeast(1)) - 1f
        val ndcY = 1f - (2f * screenY / viewportHeight.coerceAtLeast(1))

        val nearPoint = unproject(ndcX, ndcY, -1f)
        val farPoint = unproject(ndcX, ndcY, 1f)
        return Ray(origin = nearPoint, direction = (farPoint - nearPoint).normalized())
    }

    private fun unproject(ndcX: Float, ndcY: Float, ndcZ: Float): Vec3 {
        val clip = floatArrayOf(ndcX, ndcY, ndcZ, 1f)
        val world = FloatArray(4)
        Matrix.multiplyMV(world, 0, invVpMatrix, 0, clip, 0)
        val w = if (kotlin.math.abs(world[3]) > 1e-6f) world[3] else 1f
        return Vec3(world[0] / w, world[1] / w, world[2] / w)
    }
}
