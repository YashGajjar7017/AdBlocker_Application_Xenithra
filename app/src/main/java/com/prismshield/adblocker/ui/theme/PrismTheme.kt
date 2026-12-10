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

/**
 * Multi-hue Aurora & Apple Liquid-Glass gradient palette (Iridescent Teal, Velvet Indigo,
 * Orchid Rose, and Luminous Mint over rich Twilight Slate — never flat black or dull blue).
 */
object PrismColors {
    val VoidBlack = Color(0xFF0D0F1E)       // Rich midnight twilight base
    val DeepSpace = Color(0xFF171833)       // Deep plum-indigo midtone
    val TwilightTeal = Color(0xFF10253A)    // Cool aurora ocean depth
    val ElevatedSurface = Color(0xFF1B1F3A)
    val CardSurface = Color(0xD2191E36)
    val HairlineBorder = Color(0x2EFFFFFF)

    val AccentBlue = Color(0xFF38BDF8)      // Luminous Sky Cyan
    val AccentTeal = Color(0xFF2DD4BF)      // Aurora Teal
    val AccentOrchid = Color(0xFFF472B6)    // Soft Silk Rose
    val SuccessGreen = Color(0xFF34D399)    // Vibrant Mint Emerald
    val WarningAmber = Color(0xFFFBBF24)    // Warm Sunset Amber
    val DangerRed = Color(0xFFFB7185)       // Crisp Coral Rose
    val IndigoAccent = Color(0xFF818CF8)    // Periwinkle Indigo

    // Semantic aliases preserved for cross-screen harmony
    val PrismCyan = AccentTeal
    val PrismBlue = AccentBlue
    val PrismViolet = Color(0xFFA78BFA)
    val PrismMagenta = AccentOrchid
    val PrismAmber = WarningAmber
    val PrismEmerald = SuccessGreen
    val PrismCoral = DangerRed

    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFFB4BCCE)
    val TextMuted = Color(0xFF7B859E)

    val AuroraBackdropBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFF0E1022),
            Color(0xFF191638),
            Color(0xFF11263B),
            Color(0xFF151229)
        )
    )

    val LiquidGlassCardBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xDA232949),
            Color(0xCC191F38),
            Color(0xD2142034)
        )
    )

    val LiquidGlassHighlightBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xE2223052),
            Color(0xD6262148),
            Color(0xD416283E)
        )
    )

    val PrismSpectrumBrush = Brush.linearGradient(
        colors = listOf(
            AccentTeal,
            AccentBlue,
            IndigoAccent,
            AccentOrchid
        )
    )

    val PrismBorderBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.34f),
            AccentTeal.copy(alpha = 0.36f),
            AccentOrchid.copy(alpha = 0.24f),
            Color.White.copy(alpha = 0.08f)
        )
    )

    val SubtleGlassBorder = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.24f),
            IndigoAccent.copy(alpha = 0.16f),
            Color.White.copy(alpha = 0.06f)
        )
    )
}

private val PrismDarkScheme = darkColorScheme(
    primary = PrismColors.AccentBlue,
    onPrimary = Color(0xFF08101E),
    secondary = PrismColors.IndigoAccent,
    onSecondary = Color.White,
    tertiary = PrismColors.AccentOrchid,
    background = PrismColors.VoidBlack,
    onBackground = PrismColors.TextPrimary,
    surface = PrismColors.DeepSpace,
    onSurface = PrismColors.TextPrimary,
    surfaceVariant = PrismColors.ElevatedSurface,
    onSurfaceVariant = PrismColors.TextSecondary,
    error = PrismColors.DangerRed
)

private val PrismTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 27.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        color = PrismColors.TextPrimary
    ),
    headlineSmall = TextStyle(
        fontSize = 19.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
        color = PrismColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        color = PrismColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 13.5.sp,
        fontWeight = FontWeight.Normal,
        color = PrismColors.TextSecondary
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp,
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
