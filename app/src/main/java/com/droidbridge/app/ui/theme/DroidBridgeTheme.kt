package com.droidbridge.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object DbColors {
    val Canvas = Color(0xFF141414)
    val NavBar = Color(0xFF18181A)
    val Surface = Color(0xFF1E1E20)
    val InactiveTile = Color(0xFF28282B)
    val PrimaryAccent = Color(0xFFE4E4E7)
    val OnAccent = Color(0xFF141414)
    val TonalActive = Color(0xFF36363A)
    val OnTonalActive = Color(0xFFF4F4F5)

    val StatusBg = Color(0xFF1A2B23)
    val StatusOk = Color(0xFF5ED19B)
    val StatusWarnBg = Color(0xFF2E2719)
    val StatusWarn = Color(0xFFE5B567)
    val StatusBadBg = Color(0xFF3D2323)
    val StatusBad = Color(0xFFF28B82)

    val TextPrimary = Color(0xFFF4F4F5)
    val TextSecondary = Color(0xFF9E9EA4)
    val Outline = Color(0xFF343438)
}

private val TitaniumDarkScheme = darkColorScheme(
    primary = DbColors.PrimaryAccent,
    onPrimary = DbColors.OnAccent,
    primaryContainer = DbColors.TonalActive,
    onPrimaryContainer = DbColors.OnTonalActive,
    secondary = DbColors.TonalActive,
    onSecondary = DbColors.OnTonalActive,
    secondaryContainer = DbColors.InactiveTile,
    onSecondaryContainer = DbColors.TextPrimary,
    background = DbColors.Canvas,
    onBackground = DbColors.TextPrimary,
    surface = DbColors.Surface,
    onSurface = DbColors.TextPrimary,
    surfaceVariant = DbColors.InactiveTile,
    onSurfaceVariant = DbColors.TextSecondary,
    outline = DbColors.Outline,
    error = DbColors.StatusBad,
    onError = DbColors.OnAccent,
    errorContainer = DbColors.StatusBadBg,
    onErrorContainer = DbColors.StatusBad,
)

private val DbTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
    ),
)

@Composable
fun DroidBridgeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TitaniumDarkScheme,
        typography = DbTypography,
        content = content,
    )
}
