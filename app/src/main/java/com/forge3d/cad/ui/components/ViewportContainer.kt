package com.forge3d.cad.ui.components

import android.annotation.SuppressLint
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.forge3d.cad.domain.geometry.MeshAnalyzer
import com.forge3d.cad.domain.model.CadSettings
import com.forge3d.cad.domain.model.CameraPreset
import com.forge3d.cad.domain.model.PrintabilityReport
import com.forge3d.cad.domain.model.SceneObject
import com.forge3d.cad.engine.CadRenderer
import com.forge3d.cad.ui.theme.ForgeColors
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot

@SuppressLint("ClickableViewAccessibility")
@Composable
fun ViewportContainer(
    objects: List<SceneObject>,
    selectedIds: Set<String>,
    settings: CadSettings,
    printability: PrintabilityReport,
    cameraPreset: CameraPreset,
    cameraEventToken: Long,
    onPresetClick: (CameraPreset) -> Unit,
    onObjectTapped: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val renderer = remember { CadRenderer() }
    val glViewRef = remember { arrayOfNulls<GLSurfaceView>(1) }

    LaunchedEffect(objects, selectedIds, settings) {
        renderer.updateState(objects, selectedIds, settings)
        glViewRef[0]?.requestRender()
    }

    LaunchedEffect(cameraEventToken) {
        if (cameraEventToken > 0L) {
            renderer.camera.applyPreset(cameraPreset)
            glViewRef[0]?.requestRender()
        }
    }

    Box(modifier = modifier.background(ForgeColors.AmoledBg)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(3)
                    setEGLConfigChooser(8, 8, 8, 8, 24, 0)
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY

                    var lastX = 0f
                    var lastY = 0f
                    var downX = 0f
                    var downY = 0f
                    var lastMidX = 0f
                    var lastMidY = 0f
                    var moved = false
                    var isScaling = false

                    val scaleDetector = ScaleGestureDetector(
                        context,
                        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                                isScaling = true
                                return true
                            }

                            override fun onScale(detector: ScaleGestureDetector): Boolean {
                                renderer.camera.zoom(detector.scaleFactor)
                                requestRender()
                                return true
                            }

                            override fun onScaleEnd(detector: ScaleGestureDetector) {
                                isScaling = false
                            }
                        }
                    )

                    setOnTouchListener { view, event ->
                        scaleDetector.onTouchEvent(event)
                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN -> {
                                downX = event.x
                                downY = event.y
                                lastX = event.x
                                lastY = event.y
                                moved = false
                            }
                            MotionEvent.ACTION_POINTER_DOWN -> {
                                if (event.pointerCount >= 2) {
                                    lastMidX = (event.getX(0) + event.getX(1)) * 0.5f
                                    lastMidY = (event.getY(0) + event.getY(1)) * 0.5f
                                    moved = true
                                }
                            }
                            MotionEvent.ACTION_MOVE -> {
                                if (event.pointerCount >= 2) {
                                    val midX = (event.getX(0) + event.getX(1)) * 0.5f
                                    val midY = (event.getY(0) + event.getY(1)) * 0.5f
                                    val dx = midX - lastMidX
                                    val dy = midY - lastMidY
                                    renderer.camera.pan(dx, dy)
                                    lastMidX = midX
                                    lastMidY = midY
                                    moved = true
                                    requestRender()
                                } else if (!isScaling && event.pointerCount == 1) {
                                    val dx = event.x - lastX
                                    val dy = event.y - lastY
                                    if (hypot((event.x - downX).toDouble(), (event.y - downY).toDouble()) > 10.0) {
                                        moved = true
                                    }
                                    if (abs(dx) > 0.1f || abs(dy) > 0.1f) {
                                        renderer.camera.orbit(dx, dy)
                                        requestRender()
                                    }
                                    lastX = event.x
                                    lastY = event.y
                                }
                            }
                            MotionEvent.ACTION_UP -> {
                                if (!moved && event.pointerCount == 1) {
                                    val ray = renderer.camera.screenPointToRay(event.x, event.y)
                                    val hit = MeshAnalyzer.pickObject(ray, objects)
                                    onObjectTapped(hit?.id)
                                    view.performClick()
                                }
                            }
                        }
                        true
                    }
                    glViewRef[0] = this
                }
            },
            update = { view ->
                renderer.updateState(objects, selectedIds, settings)
                view.requestRender()
            }
        )

        // Floating Camera Presets (Right Rail)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CameraPreset.entries.forEach { preset ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(ForgeColors.CardBg.copy(alpha = 0.88f))
                        .border(1.dp, ForgeColors.CardBorder, RoundedCornerShape(8.dp))
                        .clickable { onPresetClick(preset) }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = preset.label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = ForgeColors.TextPrimary
                    )
                }
            }
        }

        // Bed size & RGB axes legend (Bottom-Left)
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, bottom = 52.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                AxisDot("X", ForgeColors.AxisX)
                AxisDot("Y", ForgeColors.AxisY)
                AxisDot("Z", ForgeColors.AxisZ)
            }
            Text(
                text = String.format(Locale.US, "%.0f × %.0f mm", settings.bedWidthMm, settings.bedDepthMm),
                fontSize = 10.sp,
                color = ForgeColors.TextSecondary
            )
        }

        // Live Bounding Box Dimension Pill (Bottom Center)
        val dimText = String.format(
            Locale.US,
            "%.1f × %.1f × %.1f mm",
            printability.sizeX,
            printability.sizeY,
            printability.sizeZ
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(ForgeColors.CardBg.copy(alpha = 0.92f))
                .border(
                    1.dp,
                    when {
                        printability.isOverflowing -> Color(0xFFFF4D4F)
                        printability.isFloating -> ForgeColors.WarnAmber
                        else -> ForgeColors.CardBorder
                    },
                    RoundedCornerShape(20.dp)
                )
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = dimText,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = ForgeColors.TextPrimary
            )
            if (printability.volumeCm3 > 0f) {
                Text(
                    text = String.format(Locale.US, "%.1f g PLA", printability.plaWeightGrams),
                    fontSize = 11.sp,
                    color = ForgeColors.RedAccent
                )
            }
        }
    }
}

@Composable
private fun AxisDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color)
        )
        Spacer(Modifier.width(3.dp))
        Text(text = label, fontSize = 10.sp, color = color, fontWeight = FontWeight.Bold)
    }
}
