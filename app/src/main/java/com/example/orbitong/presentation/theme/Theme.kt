package com.example.orbitong.presentation.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Typography

object OrbitongColors {
    val AmoledBlack = Color(0xFF000000)
    val TealSurface = Color(0xFF071618)
    val TealSurfaceElevated = Color(0xFF0D2D30)
    val OrbitalTeal = Color(0xFF64FFDA)
    val DeepNeonTeal = Color(0xFF00D0D0)
    val TealBorderMuted = Color(0xFF153D40)
    val TealCourtRing = Color(0xFF17484C)
    val TextSecondaryTeal = Color(0xFF80CBC4)
    val TextMutedTeal = Color(0xFF4F8A8B)
    val AlertCoral = Color(0xFFFF5252)
    val RareGold = Color(0xFFFFD54F)
    val RarityRare = Color(0xFF40C4FF)
    val RarityEpic = Color(0xFFCE93D8)
}

internal val wearColorPalette: Colors = Colors(
    primary = OrbitongColors.OrbitalTeal,
    primaryVariant = OrbitongColors.DeepNeonTeal,
    secondary = OrbitongColors.DeepNeonTeal,
    secondaryVariant = OrbitongColors.OrbitalTeal,
    background = OrbitongColors.AmoledBlack,
    surface = OrbitongColors.TealSurface,
    error = OrbitongColors.AlertCoral,
    onPrimary = OrbitongColors.AmoledBlack,
    onSecondary = OrbitongColors.AmoledBlack,
    onBackground = Color.White,
    onSurface = Color.White,
    onError = OrbitongColors.AmoledBlack,
)

val Typography = Typography(
    body1 = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
    )
)

@Composable
fun WearOSAppTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colors = wearColorPalette,
        typography = Typography,
        content = content
    )
}
