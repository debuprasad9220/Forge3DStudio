package com.forge3d.cad.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.forge3d.cad.ui.theme.ForgeColors

@Composable
fun CadTopBar(
    projectName: String,
    canUndo: Boolean,
    canRedo: Boolean,
    gridSnapEnabled: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleGridSnap: () -> Unit,
    onOpenIo: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .background(ForgeColors.DockBg)
            .border(width = 0.5.dp, color = ForgeColors.CardBorder)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
            Text(
                text = "FORGE3D STUDIO",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                color = ForgeColors.RedAccent
            )
            Text(
                text = projectName,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = ForgeColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            IconButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo",
                    tint = if (canUndo) ForgeColors.TextPrimary else ForgeColors.TextSecondary.copy(alpha = 0.35f),
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "Redo",
                    tint = if (canRedo) ForgeColors.TextPrimary else ForgeColors.TextSecondary.copy(alpha = 0.35f),
                    modifier = Modifier.size(19.dp)
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (gridSnapEnabled) ForgeColors.RedAccentDim else ForgeColors.CardBg)
                    .border(
                        1.dp,
                        if (gridSnapEnabled) ForgeColors.RedAccent else ForgeColors.CardBorder,
                        RoundedCornerShape(8.dp)
                    )
                    .clickable(onClick = onToggleGridSnap)
                    .padding(horizontal = 7.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.GridOn,
                    contentDescription = "Grid Snap",
                    tint = if (gridSnapEnabled) ForgeColors.RedAccent else ForgeColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }

            IconButton(onClick = onOpenIo, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Default.SwapVert,
                    contentDescription = "Import / Export",
                    tint = ForgeColors.TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(onClick = onOpenSettings, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Settings",
                    tint = ForgeColors.TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
