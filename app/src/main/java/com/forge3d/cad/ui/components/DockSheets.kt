package com.forge3d.cad.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.forge3d.cad.domain.geometry.CsgMode
import com.forge3d.cad.domain.model.PrimitiveParams
import com.forge3d.cad.domain.model.PrimitiveType
import com.forge3d.cad.domain.model.SceneObject
import com.forge3d.cad.domain.model.TransformMode
import com.forge3d.cad.ui.state.CadUiState
import com.forge3d.cad.ui.state.PendingBlueprint
import com.forge3d.cad.ui.theme.ForgeColors
import java.util.Locale

@Composable
private fun SheetHeader(title: String, onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = ForgeColors.TextPrimary
        )
        IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Default.Close, contentDescription = "Close", tint = ForgeColors.TextSecondary, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun AddShapeSheet(
    state: CadUiState,
    onSelectPrimitive: (PrimitiveType) -> Unit,
    onUpdateParams: (PrimitiveParams) -> Unit,
    onAddClick: () -> Unit,
    onClose: () -> Unit
) {
    val s = state.strings
    val p = state.primitiveParams

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ForgeColors.CardBg, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .border(1.dp, ForgeColors.CardBorder, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .padding(14.dp)
    ) {
        SheetHeader(title = "Add Shape", onClose = onClose)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PrimitiveType.entries.forEach { type ->
                val active = state.selectedPrimitive == type
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) ForgeColors.RedAccentDim else ForgeColors.SurfaceElevated)
                        .border(
                            1.dp,
                            if (active) ForgeColors.RedAccent else ForgeColors.CardBorder,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onSelectPrimitive(type) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = type.displayName,
                        fontSize = 10.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) ForgeColors.RedAccent else ForgeColors.TextPrimary,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (state.selectedPrimitive == PrimitiveType.CUBE) {
            DimensionSlider(s.widthMm, p.width, 5f..180f) { onUpdateParams(p.copy(width = it)) }
            DimensionSlider(s.depthMm, p.depth, 5f..180f) { onUpdateParams(p.copy(depth = it)) }
            DimensionSlider(s.heightMm, p.height, 2f..150f) { onUpdateParams(p.copy(height = it)) }
            DimensionSlider(s.wallThicknessMm, p.wallThickness, 0f..15f) { onUpdateParams(p.copy(wallThickness = it)) }
        } else {
            DimensionSlider(s.radiusMm, p.radius, 2f..90f) { onUpdateParams(p.copy(radius = it)) }
            if (state.selectedPrimitive != PrimitiveType.SPHERE) {
                DimensionSlider(s.heightMm, p.height, 2f..150f) { onUpdateParams(p.copy(height = it)) }
            }
            if (state.selectedPrimitive == PrimitiveType.CYLINDER ||
                state.selectedPrimitive == PrimitiveType.PRISM ||
                state.selectedPrimitive == PrimitiveType.TORUS
            ) {
                DimensionSlider(s.wallThicknessMm, p.wallThickness, 0f..15f) { onUpdateParams(p.copy(wallThickness = it)) }
            }
        }

        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onAddClick,
            modifier = Modifier.fillMaxWidth().height(44.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ForgeColors.RedAccent),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text(s.addToPlate, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
    }
}

@Composable
private fun DimensionSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, fontSize = 11.sp, color = ForgeColors.TextSecondary)
            Text(
                String.format(Locale.US, "%.1f mm", value),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = ForgeColors.TextPrimary
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.height(26.dp),
            colors = SliderDefaults.colors(
                thumbColor = ForgeColors.RedAccent,
                activeTrackColor = ForgeColors.RedAccent,
                inactiveTrackColor = ForgeColors.SurfaceElevated
            )
        )
    }
}

@Composable
fun TransformSheet(
    state: CadUiState,
    onModeChange: (TransformMode) -> Unit,
    onNudge: (Char, Float) -> Unit,
    onDropToBed: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onRotateSnapChange: (Int) -> Unit,
    onUniformScaleChange: (Boolean) -> Unit,
    onCsg: (CsgMode) -> Unit,
    onClose: () -> Unit
) {
    val s = state.strings
    val sel = state.primarySelected

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ForgeColors.CardBg, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .border(1.dp, ForgeColors.CardBorder, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .padding(14.dp)
    ) {
        SheetHeader(title = sel?.name ?: s.noObjectSelected, onClose = onClose)

        // Move / Rotate / Scale segmented control
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(ForgeColors.SurfaceElevated)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                TransformMode.MOVE to s.move,
                TransformMode.ROTATE to s.rotate,
                TransformMode.SCALE to s.scale
            ).forEach { (mode, label) ->
                val active = state.transformMode == mode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) ForgeColors.CardBg else Color.Transparent)
                        .border(
                            1.dp,
                            if (active) ForgeColors.RedAccent else Color.Transparent,
                            RoundedCornerShape(8.dp)
                        )
                        .clickable { onModeChange(mode) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) ForgeColors.TextPrimary else ForgeColors.TextSecondary
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (sel != null) {
            val vals = when (state.transformMode) {
                TransformMode.MOVE -> Triple(sel.position.x, sel.position.y, sel.position.z)
                TransformMode.ROTATE -> Triple(sel.rotationDeg.x, sel.rotationDeg.y, sel.rotationDeg.z)
                TransformMode.SCALE -> Triple(sel.scale.x, sel.scale.y, sel.scale.z)
            }
            val unit = when (state.transformMode) {
                TransformMode.MOVE -> "mm"
                TransformMode.ROTATE -> "°"
                TransformMode.SCALE -> "x"
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AxisStepper("X", vals.first, unit, ForgeColors.AxisX, { onNudge('X', -1f) }, { onNudge('X', 1f) }, Modifier.weight(1f))
                AxisStepper("Y", vals.second, unit, ForgeColors.AxisY, { onNudge('Y', -1f) }, { onNudge('Y', 1f) }, Modifier.weight(1f))
                AxisStepper("Z", vals.third, unit, ForgeColors.AxisZ, { onNudge('Z', -1f) }, { onNudge('Z', 1f) }, Modifier.weight(1f))
            }
        }

        if (state.transformMode == TransformMode.ROTATE) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(s.rotateSnap, fontSize = 11.sp, color = ForgeColors.TextSecondary)
                listOf(15, 45, 90).forEach { deg ->
                    val active = state.settings.rotateSnapDeg == deg
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (active) ForgeColors.RedAccentDim else ForgeColors.SurfaceElevated)
                            .border(1.dp, if (active) ForgeColors.RedAccent else ForgeColors.CardBorder, RoundedCornerShape(6.dp))
                            .clickable { onRotateSnapChange(deg) }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("$deg°", fontSize = 11.sp, color = if (active) ForgeColors.RedAccent else ForgeColors.TextPrimary)
                    }
                }
            }
        } else if (state.transformMode == TransformMode.SCALE) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(s.uniformScale, fontSize = 12.sp, color = ForgeColors.TextSecondary)
                Switch(
                    checked = state.uniformScale,
                    onCheckedChange = onUniformScaleChange,
                    colors = SwitchDefaults.colors(checkedTrackColor = ForgeColors.RedAccent)
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onDropToBed,
                modifier = Modifier.weight(1f).height(42.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ForgeColors.RedAccent),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(s.dropToBed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            IconButton(
                onClick = onDuplicate,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ForgeColors.SurfaceElevated)
                    .border(1.dp, ForgeColors.CardBorder, RoundedCornerShape(10.dp))
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = s.duplicate, tint = ForgeColors.TextPrimary, modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ForgeColors.SurfaceElevated)
                    .border(1.dp, ForgeColors.CardBorder, RoundedCornerShape(10.dp))
            ) {
                Icon(Icons.Default.Delete, contentDescription = s.delete, tint = ForgeColors.RedAccent, modifier = Modifier.size(18.dp))
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CsgQuickTile(s.unionMerge, { onCsg(CsgMode.UNION) }, Modifier.weight(1f))
            CsgQuickTile(s.subtractCut, { onCsg(CsgMode.SUBTRACT) }, Modifier.weight(1f))
            CsgQuickTile(s.intersect, { onCsg(CsgMode.INTERSECT) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun AxisStepper(
    axis: String,
    value: Float,
    unit: String,
    accent: Color,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ForgeColors.SurfaceElevated)
            .border(1.dp, ForgeColors.CardBorder, RoundedCornerShape(10.dp))
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "$axis: ${String.format(Locale.US, "%.1f", value)}$unit",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = accent
        )
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(ForgeColors.CardBg)
                    .clickable(onClick = onMinus)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text("-", fontWeight = FontWeight.Bold, color = ForgeColors.TextPrimary)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(ForgeColors.CardBg)
                    .clickable(onClick = onPlus)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text("+", fontWeight = FontWeight.Bold, color = ForgeColors.TextPrimary)
            }
        }
    }
}

@Composable
private fun CsgQuickTile(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ForgeColors.SurfaceElevated)
            .border(1.dp, ForgeColors.CardBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            lineHeight = 13.sp,
            textAlign = TextAlign.Center,
            color = ForgeColors.TextPrimary
        )
    }
}

@Composable
fun ImportExportSheet(
    state: CadUiState,
    onImportStl: () -> Unit,
    onImportObj: () -> Unit,
    onImportBlueprint: () -> Unit,
    onImportJson: () -> Unit,
    onExportStl: () -> Unit,
    onExportObj: () -> Unit,
    onExportJson: () -> Unit,
    onShareStl: () -> Unit,
    onClose: () -> Unit
) {
    val s = state.strings
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ForgeColors.CardBg, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .border(1.dp, ForgeColors.CardBorder, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .padding(14.dp)
    ) {
        SheetHeader(title = "${s.importTitle} / ${s.exportTitle}", onClose = onClose)

        Text(s.importTitle, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ForgeColors.TextSecondary, letterSpacing = 1.sp)
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IoTile("STL\n(Bin/ASCII)", true, onImportStl, Modifier.weight(1f))
            IoTile("OBJ\nMesh", true, onImportObj, Modifier.weight(1f))
            IoTile("SVG / DXF\n2D→3D", true, onImportBlueprint, Modifier.weight(1f))
            IoTile("JSON\nProject", true, onImportJson, Modifier.weight(1f))
        }

        Spacer(Modifier.height(12.dp))
        Text(s.exportTitle, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ForgeColors.TextSecondary, letterSpacing = 1.sp)
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IoTile("STL Binary\n(Slicers)", false, onExportStl, Modifier.weight(1f))
            IoTile("OBJ\nWavefront", false, onExportObj, Modifier.weight(1f))
            IoTile("JSON\nBackup", false, onExportJson, Modifier.weight(1f))
        }

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onShareStl,
            modifier = Modifier.fillMaxWidth().height(44.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ForgeColors.RedAccent),
            shape = RoundedCornerShape(10.dp)
        ) {
            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(s.shareStl, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun IoTile(label: String, isImport: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ForgeColors.SurfaceElevated)
            .border(1.dp, ForgeColors.CardBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = if (isImport) Icons.Default.Download else Icons.Default.Upload,
            contentDescription = label,
            tint = if (isImport) ForgeColors.AxisZ else ForgeColors.RedAccent,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            textAlign = TextAlign.Center,
            color = ForgeColors.TextPrimary
        )
    }
}

@Composable
fun EditCsgSheet(
    state: CadUiState,
    onCsg: (CsgMode) -> Unit,
    onHollowWallChange: (Float) -> Unit,
    onApplyHollow: () -> Unit,
    onClose: () -> Unit
) {
    val s = state.strings
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ForgeColors.CardBg, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .border(1.dp, ForgeColors.CardBorder, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .padding(14.dp)
    ) {
        SheetHeader(title = "CSG / Shell Modifiers", onClose = onClose)

        Text(
            text = if (state.selectedIds.size >= 2) {
                "${state.selectedIds.size} objects selected — ready for Boolean!"
            } else {
                s.selectTwoObjectsCsg
            },
            fontSize = 11.sp,
            color = if (state.selectedIds.size >= 2) ForgeColors.OkGreen else ForgeColors.TextSecondary
        )
        Spacer(Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CsgQuickTile(s.unionMerge, { onCsg(CsgMode.UNION) }, Modifier.weight(1f))
            CsgQuickTile(s.subtractCut, { onCsg(CsgMode.SUBTRACT) }, Modifier.weight(1f))
            CsgQuickTile(s.intersect, { onCsg(CsgMode.INTERSECT) }, Modifier.weight(1f))
        }

        Spacer(Modifier.height(12.dp))
        DimensionSlider(s.wallThicknessMm, state.hollowWallMm, 0.8f..12f, onHollowWallChange)
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onApplyHollow,
            modifier = Modifier.fillMaxWidth().height(42.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ForgeColors.RedAccent),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text(s.hollowShell, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun SceneObjectsSheet(
    state: CadUiState,
    onSelect: (String, Boolean) -> Unit,
    onToggleVisibility: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onDelete: (String) -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ForgeColors.CardBg, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .border(1.dp, ForgeColors.CardBorder, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .padding(14.dp)
    ) {
        SheetHeader(title = "${state.strings.sceneObjects} (${state.objects.size})", onClose = onClose)
        Text(
            text = "Tap to select · Long-press hint: tap chip to multi-select for CSG",
            fontSize = 10.sp,
            color = ForgeColors.TextSecondary,
            modifier = Modifier.padding(bottom = 6.dp)
        )

        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(state.objects, key = { it.id }) { obj ->
                val active = state.selectedIds.contains(obj.id)
                SceneObjectRow(
                    obj = obj,
                    isSelected = active,
                    onSelect = { onSelect(obj.id, false) },
                    onMultiSelect = { onSelect(obj.id, true) },
                    onToggleVisibility = { onToggleVisibility(obj.id) },
                    onToggleLock = { onToggleLock(obj.id) },
                    onDelete = { onDelete(obj.id) }
                )
            }
        }
    }
}

@Composable
private fun SceneObjectRow(
    obj: SceneObject,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onMultiSelect: () -> Unit,
    onToggleVisibility: () -> Unit,
    onToggleLock: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isSelected) ForgeColors.RedAccentDim else ForgeColors.SurfaceElevated)
            .border(
                1.dp,
                if (isSelected) ForgeColors.RedAccent else ForgeColors.CardBorder,
                RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onSelect)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(if (isSelected) ForgeColors.RedAccent else ForgeColors.CardBg)
                .clickable(onClick = onMultiSelect)
                .padding(horizontal = 5.dp, vertical = 2.dp)
        ) {
            Text(
                text = if (isSelected) "SEL" else "+",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = obj.name,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = ForgeColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${obj.typeLabel} · ${obj.mesh.triangleCount} tris",
                fontSize = 10.sp,
                color = ForgeColors.TextSecondary
            )
        }
        IconButton(onClick = onToggleVisibility, modifier = Modifier.size(30.dp)) {
            Icon(
                imageVector = if (obj.isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                contentDescription = "Visibility",
                tint = if (obj.isVisible) ForgeColors.TextPrimary else ForgeColors.TextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
        IconButton(onClick = onToggleLock, modifier = Modifier.size(30.dp)) {
            Icon(
                imageVector = if (obj.isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                contentDescription = "Lock",
                tint = if (obj.isLocked) ForgeColors.WarnAmber else ForgeColors.TextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
            Icon(
                imageVector = Icons.Default.Delete,
                contentDescription = "Delete",
                tint = ForgeColors.RedAccent,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun ExtrudeBlueprintDialog(
    blueprint: PendingBlueprint,
    title: String,
    confirmLabel: String,
    onHeightChange: (Float) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ForgeColors.CardBg,
        title = { Text(title, color = ForgeColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(blueprint.fileName, fontSize = 12.sp, color = ForgeColors.TextSecondary)
                DimensionSlider("Extrude Height", blueprint.extrudeHeightMm, 1f..100f, onHeightChange)
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = ForgeColors.RedAccent)
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = ForgeColors.TextSecondary)
            }
        }
    )
}
