package com.forge3d.cad.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object ForgeColors {
    val AmoledBg = Color(0xFF050507)
    val DockBg = Color(0xFF0B0B0F)
    val CardBg = Color(0xFF121218)
    val CardBorder = Color(0xFF23232E)
    val SurfaceElevated = Color(0xFF1A1A23)
    val RedAccent = Color(0xFFE50914)
    val RedAccentDim = Color(0xFF4A0E12)
    val AxisX = Color(0xFFE50914)
    val AxisY = Color(0xFF2ECC71)
    val AxisZ = Color(0xFF3B82F6)
    val TextPrimary = Color(0xFFF5F5F7)
    val TextSecondary = Color(0xFF9EA0AD)
    val OkGreen = Color(0xFF2ECC71)
    val WarnAmber = Color(0xFFF59E0B)
}

private val ForgeDarkColorScheme = darkColorScheme(
    primary = ForgeColors.RedAccent,
    onPrimary = Color.White,
    secondary = ForgeColors.SurfaceElevated,
    onSecondary = ForgeColors.TextPrimary,
    background = ForgeColors.AmoledBg,
    onBackground = ForgeColors.TextPrimary,
    surface = ForgeColors.CardBg,
    onSurface = ForgeColors.TextPrimary,
    surfaceVariant = ForgeColors.SurfaceElevated,
    onSurfaceVariant = ForgeColors.TextSecondary,
    outline = ForgeColors.CardBorder,
    error = Color(0xFFFF4D4F)
)

private val ForgeTypography = Typography(
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = ForgeColors.TextPrimary
    ),
    titleSmall = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = ForgeColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        color = ForgeColors.TextPrimary
    ),
    bodySmall = TextStyle(
        fontSize = 11.sp,
        color = ForgeColors.TextSecondary
    ),
    labelMedium = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        color = ForgeColors.TextPrimary
    ),
    labelSmall = TextStyle(
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium,
        color = ForgeColors.TextSecondary
    )
)

@Composable
fun Forge3DTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ForgeDarkColorScheme,
        typography = ForgeTypography,
        content = content
    )
}
