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
 * Clean, neutral dark slate & frosted glass palette inspired by iOS/macOS daily-use utilities.
 */
object PrismColors {
    val VoidBlack = Color(0xFF0B0D12)
    val DeepSpace = Color(0xFF12151E)
    val ElevatedSurface = Color(0xFF171B26)
    val CardSurface = Color(0xDE161A25)
    val HairlineBorder = Color(0x1CFFFFFF)

    val AccentBlue = Color(0xFF0A84FF)
    val SuccessGreen = Color(0xFF30D158)
    val WarningAmber = Color(0xFFFF9F0A)
    val DangerRed = Color(0xFFFF453A)
    val IndigoAccent = Color(0xFF5E5CE6)

    // Semantic aliases preserved for clean cross-screen consistency
    val PrismCyan = AccentBlue
    val PrismBlue = Color(0xFF64D2FF)
    val PrismViolet = IndigoAccent
    val PrismMagenta = Color(0xFFBF5AF2)
    val PrismAmber = WarningAmber
    val PrismEmerald = SuccessGreen
    val PrismCoral = DangerRed

    val TextPrimary = Color(0xFFF4F6FA)
    val TextSecondary = Color(0xFF939AA8)
    val TextMuted = Color(0xFF5E6575)

    val PrismSpectrumBrush = Brush.linearGradient(
        colors = listOf(
            AccentBlue,
            Color(0xFF5AC8FA),
            IndigoAccent
        )
    )

    val PrismBorderBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.16f),
            AccentBlue.copy(alpha = 0.28f),
            Color.White.copy(alpha = 0.08f)
        )
    )

    val SubtleGlassBorder = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.13f),
            Color.White.copy(alpha = 0.05f)
        )
    )
}

private val PrismDarkScheme = darkColorScheme(
    primary = PrismColors.AccentBlue,
    onPrimary = Color.White,
    secondary = PrismColors.IndigoAccent,
    onSecondary = Color.White,
    tertiary = PrismColors.SuccessGreen,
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
