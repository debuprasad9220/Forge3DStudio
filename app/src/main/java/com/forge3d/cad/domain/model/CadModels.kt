package com.forge3d.cad.domain.model

import com.forge3d.cad.core.localization.AppLanguage
import com.forge3d.cad.core.math.Vec3
import java.util.UUID

enum class PrimitiveType(val displayName: String) {
    CUBE("Cube"),
    CYLINDER("Cylinder"),
    SPHERE("Sphere"),
    CONE("Cone"),
    TORUS("Torus"),
    PRISM("Prism")
}

enum class RenderMode(val label: String) {
    SOLID("Solid"),
    WIREFRAME("Wire"),
    XRAY("X-Ray")
}

enum class CameraPreset(val label: String) {
    TOP("Top"),
    FRONT("Front"),
    SIDE("Side"),
    ISO("Iso"),
    RESET("Reset")
}

enum class TransformMode {
    MOVE, ROTATE, SCALE
}

enum class DockTab {
    ADD, TRANSFORM, IO, CSG, OBJECTS
}

data class PrimitiveParams(
    val width: Float = 40f,
    val depth: Float = 40f,
    val height: Float = 20f,
    val radius: Float = 20f,
    val wallThickness: Float = 0f
)

data class SceneObject(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val typeLabel: String,
    val mesh: MeshData,
    val position: Vec3 = Vec3.ZERO,
    val rotationDeg: Vec3 = Vec3.ZERO,
    val scale: Vec3 = Vec3(1f, 1f, 1f),
    val colorRgb: Int = 0x9AA0A6,
    val isVisible: Boolean = true,
    val isLocked: Boolean = false
)

data class CadSettings(
    val bedWidthMm: Float = 220f,
    val bedDepthMm: Float = 220f,
    val gridSnapEnabled: Boolean = true,
    val gridSnapMm: Float = 1f,
    val rotateSnapDeg: Int = 15,
    val renderMode: RenderMode = RenderMode.SOLID,
    val language: AppLanguage = AppLanguage.HINGLISH
)

data class PrintabilityReport(
    val sizeX: Float = 0f,
    val sizeY: Float = 0f,
    val sizeZ: Float = 0f,
    val minZ: Float = 0f,
    val isFloating: Boolean = false,
    val isOverflowing: Boolean = false,
    val volumeCm3: Float = 0f,
    val plaWeightGrams: Float = 0f
) {
    companion object {
        const val PLA_DENSITY_G_PER_CM3 = 1.24f
    }
}
