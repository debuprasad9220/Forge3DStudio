package com.forge3d.cad.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.forge3d.cad.core.localization.AppStrings
import com.forge3d.cad.domain.model.DockTab
import com.forge3d.cad.ui.theme.ForgeColors

@Composable
fun BottomDock(
    activeTab: DockTab?,
    strings: AppStrings,
    onTabSelected: (DockTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = listOf(
        Triple(DockTab.ADD, strings.tabAdd, Icons.Default.AddBox),
        Triple(DockTab.TRANSFORM, strings.tabTransform, Icons.Default.OpenWith),
        Triple(DockTab.IO, strings.tabImportExport, Icons.Default.SwapHoriz),
        Triple(DockTab.CSG, strings.tabEditCsg, Icons.Default.Tune),
        Triple(DockTab.OBJECTS, strings.tabObjects, Icons.Default.Layers)
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(62.dp)
            .background(ForgeColors.DockBg)
            .border(0.5.dp, ForgeColors.CardBorder)
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { (tab, label, icon: ImageVector) ->
            val selected = activeTab == tab
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) ForgeColors.RedAccentDim else ForgeColors.DockBg)
                    .clickable { onTabSelected(tab) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (selected) ForgeColors.RedAccent else ForgeColors.TextSecondary,
                    modifier = Modifier.size(21.dp)
                )
                Text(
                    text = label,
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) ForgeColors.RedAccent else ForgeColors.TextSecondary
                )
            }
        }
    }
}
