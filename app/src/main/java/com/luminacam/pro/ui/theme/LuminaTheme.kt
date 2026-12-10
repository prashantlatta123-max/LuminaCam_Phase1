package com.luminacam.pro.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Moto G31 Dark Olive-Gold Material You Palette
val MotoCharcoalBg = Color(0xFF161712)
val MotoSurfaceDark = Color(0xFF21221B)
val MotoSurfaceElevated = Color(0xFF2B2D24)
val MotoOlivePill = Color(0xFFC5CD72)
val MotoOlivePillText = Color(0xFF1A1C11)
val MotoOliveControlBg = Color(0xFF393B2F)
val MotoSettingsBadge = Color(0xFF8C8E82)
val MotoSubtitleGray = Color(0xFF9EA095)
val MotoMoreBackdrop = Color(0xEB26221C)
val MotoDivider = Color(0xFF2F3128)
val ZeissBlueAccent = Color(0xFF4FC3F7)

private val LuminaDarkColors = darkColorScheme(
    primary = MotoOlivePill,
    onPrimary = MotoOlivePillText,
    secondary = MotoOliveControlBg,
    onSecondary = Color.White,
    background = MotoCharcoalBg,
    onBackground = Color.White,
    surface = MotoSurfaceDark,
    onSurface = Color.White,
    surfaceVariant = MotoSurfaceElevated,
    onSurfaceVariant = MotoSubtitleGray
)

@Composable
fun LuminaCamTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LuminaDarkColors,
        content = content
    )
}
