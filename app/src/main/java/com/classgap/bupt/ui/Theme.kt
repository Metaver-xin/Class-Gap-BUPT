package com.classgap.bupt.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Paper = Color(0xFFF5F2EA)
val PaperDeep = Color(0xFFECE7DA)
val White = Color(0xFFFFFFFF)
val Ink = Color(0xFF121826)
val InkSoft = Color(0xFF5B6474)
val InkMuted = Color(0xFF8C94A2)
val Cobalt = Color(0xFF165DFF)
val CobaltDeep = Color(0xFF0B3BC4)
val CobaltInk = Color(0xFF0D3DB8)
val CobaltSoft = Color(0xFFE7EEFF)
val Sun = Color(0xFFFFC83D)
val SunSoft = Color(0xFFFFF3CC)
val SunDeep = Color(0xFF8A6200)
val Coral = Color(0xFFFF6B4A)
val CoralSoft = Color(0xFFFFECE6)
val CoralDeep = Color(0xFFB8381D)
val Mint = Color(0xFF16A36A)
val MintSoft = Color(0xFFE4F6EE)
val Line = Color(0xFFE5E0D5)
val ErrorRed = Color(0xFFD14343)

private val ClassGapColorScheme = lightColorScheme(
    primary = Cobalt,
    onPrimary = White,
    primaryContainer = CobaltSoft,
    onPrimaryContainer = CobaltInk,
    secondary = Sun,
    onSecondary = Ink,
    secondaryContainer = SunSoft,
    onSecondaryContainer = SunDeep,
    tertiary = Coral,
    onTertiary = White,
    tertiaryContainer = CoralSoft,
    onTertiaryContainer = CoralDeep,
    background = Paper,
    onBackground = Ink,
    surface = White,
    onSurface = Ink,
    surfaceVariant = PaperDeep,
    onSurfaceVariant = InkSoft,
    outline = Line,
    outlineVariant = Line,
    error = ErrorRed,
    onError = White,
    errorContainer = CoralSoft,
    onErrorContainer = CoralDeep,
)

private val ClassGapTypography = Typography(
    displayLarge = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 42.sp,
        lineHeight = 44.sp,
        letterSpacing = (-1).sp,
    ),
    headlineLarge = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
    ),
)

private val ClassGapShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
)

@Composable
fun ClassGapTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ClassGapColorScheme,
        typography = ClassGapTypography,
        shapes = ClassGapShapes,
        content = content,
    )
}

/** 每栋楼一套可读性良好的浅底深字配色，避免依赖外部资源。 */
fun buildingColors(building: String): Pair<Color, Color> = when {
    building == "教1" -> Color(0xFFE8EFFF) to Color(0xFF1747B8)
    building == "教2" -> Color(0xFFFFF3D2) to Color(0xFF805A00)
    building == "教3" -> Color(0xFFFFE8E1) to Color(0xFFB43B1D)
    building == "教4" -> Color(0xFFE2F5EC) to Color(0xFF0B7455)
    building == "主楼" -> Color(0xFFE5F1FF) to Color(0xFF1554B8)
    building == "综合教学楼N" -> Color(0xFFE6F6F5) to Color(0xFF0B6A75)
    building == "综合教学楼S" -> Color(0xFFFFEFE2) to Color(0xFFA94B0B)
    building == "教学实验综合楼N" -> Color(0xFFE9EFFF) to Color(0xFF2448B0)
    building == "教学实验综合楼S" -> Color(0xFFFDECEC) to Color(0xFFAF2C2C)
    building == "智慧教学楼" -> Color(0xFFFFF6D8) to Color(0xFF7A5B00)
    else -> Color(0xFFF0EEE8) to InkSoft
}