package com.prismshield.adblocker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object PrismColors {
    val VoidBlack = Color(0xFF050711)
    val DeepSpace = Color(0xFF0A0E21)
    val GlassFillStart = Color(0x26FFFFFF)
    val GlassFillMid = Color(0x141B2245)
    val GlassFillEnd = Color(0x220E132B)

    val PrismCyan = Color(0xFF00F5D4)
    val PrismBlue = Color(0xFF00BBF9)
    val PrismViolet = Color(0xFF9B5DE5)
    val PrismMagenta = Color(0xFFF15BB5)
    val PrismAmber = Color(0xFFFEE440)
    val PrismEmerald = Color(0xFF10F29C)
    val PrismCoral = Color(0xFFFF4D6D)

    val TextPrimary = Color(0xFFF6F8FF)
    val TextSecondary = Color(0xFFA8B3CF)
    val TextMuted = Color(0xFF6B7694)

    val PrismSpectrumBrush = Brush.linearGradient(
        colors = listOf(
            PrismCyan,
            PrismBlue,
            PrismViolet,
            PrismMagenta,
            PrismAmber,
            PrismCyan
        )
    )

    val PrismBorderBrush = Brush.linearGradient(
        colors = listOf(
            PrismCyan.copy(alpha = 0.72f),
            PrismViolet.copy(alpha = 0.55f),
            PrismMagenta.copy(alpha = 0.72f),
            PrismBlue.copy(alpha = 0.50f)
        )
    )

    val SubtleGlassBorder = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.30f),
            PrismViolet.copy(alpha = 0.22f),
            PrismCyan.copy(alpha = 0.28f),
            Color.White.copy(alpha = 0.10f)
        )
    )
}

private val PrismDarkScheme = darkColorScheme(
    primary = PrismColors.PrismCyan,
    onPrimary = PrismColors.VoidBlack,
    secondary = PrismColors.PrismViolet,
    onSecondary = Color.White,
    tertiary = PrismColors.PrismMagenta,
    background = PrismColors.VoidBlack,
    onBackground = PrismColors.TextPrimary,
    surface = PrismColors.DeepSpace,
    onSurface = PrismColors.TextPrimary,
    surfaceVariant = Color(0xFF131833),
    onSurfaceVariant = PrismColors.TextSecondary,
    error = PrismColors.PrismCoral
)

private val PrismTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        color = PrismColors.TextPrimary
    ),
    headlineSmall = TextStyle(
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp,
        color = PrismColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = PrismColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        color = PrismColors.TextSecondary
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.3.sp,
        color = PrismColors.TextSecondary
    )
)

@Composable
fun PrismShieldTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PrismDarkScheme,
        typography = PrismTypography,
        content = content
    )
}
