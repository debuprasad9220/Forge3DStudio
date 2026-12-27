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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.forge3d.cad.core.localization.AppLanguage
import com.forge3d.cad.domain.model.RenderMode
import com.forge3d.cad.ui.state.CadUiState
import com.forge3d.cad.ui.theme.ForgeColors
import java.util.Locale

@Composable
fun SettingsDialog(
    state: CadUiState,
    onSetRenderMode: (RenderMode) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onToggleGridSnap: () -> Unit,
    onSetBedSize: (Float, Float) -> Unit,
    onSetProjectName: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val s = state.strings
    val r = state.printability
    var nameDraft by remember(state.projectName) { mutableStateOf(state.projectName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ForgeColors.CardBg,
        title = {
            Text(s.settingsTitle, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = ForgeColors.TextPrimary)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Project Name
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = {
                        nameDraft = it
                        onSetProjectName(it)
                    },
                    label = { Text(s.projectName, fontSize = 11.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ForgeColors.RedAccent,
                        unfocusedBorderColor = ForgeColors.CardBorder,
                        focusedTextColor = ForgeColors.TextPrimary,
                        unfocusedTextColor = ForgeColors.TextPrimary,
                        focusedLabelColor = ForgeColors.RedAccent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // Printability Validation Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ForgeColors.SurfaceElevated)
                        .border(1.dp, ForgeColors.CardBorder, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(s.printabilityValidation, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ForgeColors.RedAccent)
                    StatRow(s.bedSize, String.format(Locale.US, "%.0f × %.0f mm", state.settings.bedWidthMm, state.settings.bedDepthMm))
                    StatRow(s.estPlaWeight, String.format(Locale.US, "%.1f g", r.plaWeightGrams))
                    StatRow(s.estVolume, String.format(Locale.US, "%.2f cm³", r.volumeCm3))
                    StatRow(
                        s.floatingWarning,
                        if (r.isFloating) s.statusFloating else s.statusOk,
                        if (r.isFloating) ForgeColors.WarnAmber else ForgeColors.OkGreen
                    )
                    StatRow(
                        s.bedOverflowWarning,
                        if (r.isOverflowing) s.statusOverflow else "None",
                        if (r.isOverflowing) Color(0xFFFF4D4F) else ForgeColors.TextSecondary
                    )
                }

                // Render Mode
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(s.renderMode, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ForgeColors.TextPrimary)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            RenderMode.SOLID to s.solidShaded,
                            RenderMode.WIREFRAME to s.wireframe,
                            RenderMode.XRAY to s.xray
                        ).forEach { (mode, label) ->
                            val active = state.settings.renderMode == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) ForgeColors.RedAccentDim else ForgeColors.SurfaceElevated)
                                    .border(1.dp, if (active) ForgeColors.RedAccent else ForgeColors.CardBorder, RoundedCornerShape(8.dp))
                                    .clickable { onSetRenderMode(mode) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(label, fontSize = 10.sp, color = if (active) ForgeColors.RedAccent else ForgeColors.TextPrimary)
                            }
                        }
                    }
                }

                // Language Toggle (Hinglish / English)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(s.languageLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ForgeColors.TextPrimary)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            val active = state.settings.language == lang
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) ForgeColors.RedAccentDim else ForgeColors.SurfaceElevated)
                                    .border(1.dp, if (active) ForgeColors.RedAccent else ForgeColors.CardBorder, RoundedCornerShape(8.dp))
                                    .clickable { onSetLanguage(lang) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(lang.label, fontSize = 12.sp, color = if (active) ForgeColors.RedAccent else ForgeColors.TextPrimary)
                            }
                        }
                    }
                }

                // Build Plate Quick Presets
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(180f to "180²", 220f to "220²", 300f to "300²").forEach { (size, label) ->
                        val active = state.settings.bedWidthMm == size
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) ForgeColors.RedAccentDim else ForgeColors.SurfaceElevated)
                                .border(1.dp, if (active) ForgeColors.RedAccent else ForgeColors.CardBorder, RoundedCornerShape(8.dp))
                                .clickable { onSetBedSize(size, size) }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, fontSize = 11.sp, color = if (active) ForgeColors.RedAccent else ForgeColors.TextPrimary)
                        }
                    }
                }

                // Grid Snapping toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.gridSnapping, fontSize = 12.sp, color = ForgeColors.TextPrimary)
                    Switch(
                        checked = state.settings.gridSnapEnabled,
                        onCheckedChange = { onToggleGridSnap() },
                        colors = SwitchDefaults.colors(checkedTrackColor = ForgeColors.RedAccent)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = ForgeColors.RedAccent)
            ) {
                Text("Done")
            }
        }
    )
}

@Composable
private fun StatRow(label: String, value: String, valueColor: Color = ForgeColors.TextPrimary) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 11.sp, color = ForgeColors.TextSecondary)
        Text(value, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = valueColor)
    }
}
