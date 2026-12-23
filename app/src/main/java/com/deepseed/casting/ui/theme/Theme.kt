package com.deepseed.casting.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Amber = Color(0xFFFFB454)
val Coral = Color(0xFFFF6B4A)
val Mint = Color(0xFF6EE7B7)
val Sky = Color(0xFF7DD3FC)
val Ink = Color(0xFF0B0F14)
val SurfaceInk = Color(0xFF11161F)

private val CastingDarkColors = darkColorScheme(
    primary = Amber,
    onPrimary = Color(0xFF2A1900),
    primaryContainer = Color(0xFF4A3210),
    onPrimaryContainer = Color(0xFFFFDDB0),
    secondary = Mint,
    onSecondary = Color(0xFF003828),
    secondaryContainer = Color(0xFF0E3B2E),
    onSecondaryContainer = Color(0xFF9CF2D2),
    tertiary = Sky,
    onTertiary = Color(0xFF00344A),
    tertiaryContainer = Color(0xFF0D3B50),
    onTertiaryContainer = Color(0xFFBEE9FF),
    background = Ink,
    onBackground = Color(0xFFE8EDF4),
    surface = SurfaceInk,
    onSurface = Color(0xFFE8EDF4),
    surfaceVariant = Color(0xFF1A222E),
    onSurfaceVariant = Color(0xFF9BA9BC),
    surfaceContainerLowest = Color(0xFF080C11),
    surfaceContainerLow = Color(0xFF0E141C),
    surfaceContainer = Color(0xFF121A24),
    surfaceContainerHigh = Color(0xFF182231),
    surfaceContainerHighest = Color(0xFF202C3D),
    outline = Color(0xFF354458),
    outlineVariant = Color(0xFF202B39),
    error = Color(0xFFFF8A8A),
    onError = Color(0xFF3D0000),
    errorContainer = Color(0xFF5A1212),
    onErrorContainer = Color(0xFFFFDAD6),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFE8EDF4),
    inverseOnSurface = Color(0xFF11161F),
    inversePrimary = Color(0xFF8A5A0B)
)

private val CastingTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 24.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 21.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.3.sp
    )
)

private val CastingShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun CastingTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CastingDarkColors,
        typography = CastingTypography,
        shapes = CastingShapes,
        content = content
    )
}
