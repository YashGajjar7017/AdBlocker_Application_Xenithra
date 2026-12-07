package com.prismshield.adblocker.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismshield.adblocker.ui.theme.PrismColors
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animated multi-chromatic aurora/prism backdrop with floating glass light orbs.
 */
@Composable
fun PrismAuroraBackground(
    isShieldActive: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val transition = rememberInfiniteTransition(label = "aurora")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "drift"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PrismColors.VoidBlack)
            .drawBehind {
                val w = size.width
                val h = size.height
                val intensity = if (isShieldActive) 0.32f else 0.16f

                // Cyan-blue prism orb (top-left)
                val p1 = Offset(
                    x = w * (0.22f + 0.08f * cos(drift)),
                    y = h * (0.16f + 0.05f * sin(drift))
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            PrismColors.PrismCyan.copy(alpha = intensity),
                            PrismColors.PrismBlue.copy(alpha = intensity * 0.45f),
                            Color.Transparent
                        ),
                        center = p1,
                        radius = w * 0.72f
                    ),
                    radius = w * 0.72f,
                    center = p1
                )

                // Electric violet prism orb (center-right)
                val p2 = Offset(
                    x = w * (0.82f + 0.08f * sin(drift * 0.8f)),
                    y = h * (0.38f + 0.07f * cos(drift * 0.8f))
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            PrismColors.PrismViolet.copy(alpha = intensity * 1.1f),
                            PrismColors.PrismMagenta.copy(alpha = intensity * 0.35f),
                            Color.Transparent
                        ),
                        center = p2,
                        radius = w * 0.75f
                    ),
                    radius = w * 0.75f,
                    center = p2
                )

                // Neon magenta-amber prism orb (bottom-left)
                val p3 = Offset(
                    x = w * (0.26f + 0.10f * sin(drift + 1.5f)),
                    y = h * (0.82f + 0.05f * cos(drift + 1.5f))
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            PrismColors.PrismMagenta.copy(alpha = intensity * 0.85f),
                            PrismColors.PrismAmber.copy(alpha = intensity * 0.25f),
                            Color.Transparent
                        ),
                        center = p3,
                        radius = w * 0.68f
                    ),
                    radius = w * 0.68f,
                    center = p3
                )
            },
        content = content
    )
}

/**
 * Frosted glassy prism card with translucent crystal sheen and chromatic border.
 */
@Composable
fun GlassyPrismCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    highlighted: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScopeContent.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val borderBrush = if (highlighted) PrismColors.PrismBorderBrush else PrismColors.SubtleGlassBorder
    val bgBrush = Brush.linearGradient(
        colors = if (highlighted) {
            listOf(
                Color(0x30FFFFFF),
                Color(0x241E2450),
                Color(0x280E1B32)
            )
        } else {
            listOf(
                Color(0x1CFFFFFF),
                Color(0x20131936),
                Color(0x240C1024)
            )
        }
    )

    val clickMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(bgBrush, shape)
            .border(width = if (highlighted) 1.3.dp else 1.dp, brush = borderBrush, shape = shape)
            .drawBehind {
                // Crisp top specular crystal bevel
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (highlighted) 0.22f else 0.12f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.28f
                    ),
                    cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
                )
            }
            .then(clickMod)
            .padding(contentPadding)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            ColumnScopeContent(this).content()
        }
    }
}

class ColumnScopeContent(private val delegate: androidx.compose.foundation.layout.ColumnScope) :
    androidx.compose.foundation.layout.ColumnScope by delegate

/**
 * Animated multi-faceted geometric Prism Shield orb for the main dashboard toggle.
 */
@Composable
fun AnimatedPrismShieldOrb(
    isActive: Boolean,
    isPaused: Boolean,
    blockedToday: Long,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "prismOrb")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val statusText = when {
        isActive && isPaused -> "SHIELD PAUSED"
        isActive -> "PRISM ACTIVE"
        else -> "TAP TO PROTECT"
    }

    val primaryGlow = when {
        isActive && !isPaused -> PrismColors.PrismCyan
        isActive && isPaused -> PrismColors.PrismAmber
        else -> PrismColors.PrismViolet.copy(alpha = 0.65f)
    }

    Box(
        modifier = modifier
            .size(216.dp)
            .clip(CircleShape)
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseR = size.minDimension * 0.40f * (if (isActive && !isPaused) pulse else 1f)

            // Outer chromatic halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryGlow.copy(alpha = if (isActive) 0.42f else 0.16f),
                        PrismColors.PrismViolet.copy(alpha = if (isActive) 0.24f else 0.08f),
                        PrismColors.PrismMagenta.copy(alpha = if (isActive) 0.12f else 0.02f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension * 0.50f
                ),
                radius = size.minDimension * 0.50f,
                center = center
            )

            // Rotating prismatic refraction ring
            if (isActive) {
                rotate(degrees = rotation, pivot = center) {
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                PrismColors.PrismCyan,
                                PrismColors.PrismBlue,
                                PrismColors.PrismViolet,
                                PrismColors.PrismMagenta,
                                PrismColors.PrismAmber,
                                PrismColors.PrismCyan
                            ),
                            center = center
                        ),
                        radius = baseR * 1.12f,
                        center = center,
                        style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                    )
                }
            }

            // Faceted crystal octagon backdrop
            val sides = 8
            val facetPath = Path()
            for (i in 0 until sides) {
                val angle = Math.toRadians((i * 360.0 / sides) - 90.0)
                val pt = Offset(
                    x = center.x + (baseR * cos(angle)).toFloat(),
                    y = center.y + (baseR * sin(angle)).toFloat()
                )
                if (i == 0) facetPath.moveTo(pt.x, pt.y) else facetPath.lineTo(pt.x, pt.y)
            }
            facetPath.close()

            drawPath(
                path = facetPath,
                brush = Brush.linearGradient(
                    colors = if (isActive && !isPaused) {
                        listOf(
                            PrismColors.PrismCyan.copy(alpha = 0.28f),
                            PrismColors.PrismViolet.copy(alpha = 0.34f),
                            PrismColors.PrismMagenta.copy(alpha = 0.28f)
                        )
                    } else if (isActive && isPaused) {
                        listOf(
                            PrismColors.PrismAmber.copy(alpha = 0.25f),
                            PrismColors.PrismViolet.copy(alpha = 0.22f)
                        )
                    } else {
                        listOf(
                            Color.White.copy(alpha = 0.08f),
                            Color(0xFF1A1E3A).copy(alpha = 0.55f)
                        )
                    }
                )
            )
            drawPath(
                path = facetPath,
                brush = if (isActive) PrismColors.PrismBorderBrush else PrismColors.SubtleGlassBorder,
                style = Stroke(width = 3f)
            )

            // Inner prism triangle facets
            val triTop = Offset(center.x, center.y - baseR * 0.56f)
            val triLeft = Offset(center.x - baseR * 0.48f, center.y + baseR * 0.34f)
            val triRight = Offset(center.x + baseR * 0.48f, center.y + baseR * 0.34f)
            val triPath = Path().apply {
                moveTo(triTop.x, triTop.y)
                lineTo(triRight.x, triRight.y)
                lineTo(triLeft.x, triLeft.y)
                close()
            }
            drawPath(
                path = triPath,
                color = Color.White.copy(alpha = if (isActive) 0.14f else 0.05f)
            )
            drawPath(
                path = triPath,
                brush = PrismColors.PrismSpectrumBrush,
                style = Stroke(width = 2f)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (isActive) "$blockedToday" else "OFF",
                color = PrismColors.TextPrimary,
                fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = if (isActive) "BLOCKED TODAY" else "TAP TO ARM",
                color = PrismColors.TextSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.2.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = primaryGlow.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, primaryGlow.copy(alpha = 0.65f))
            ) {
                Text(
                    text = statusText,
                    color = PrismColors.TextPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }
    }
}

data class NavTabItem(
    val id: String,
    val label: String,
    val icon: ImageVector
)

@Composable
fun FloatingPrismNavBar(
    items: List<NavTabItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(32.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xD90E1328),
                        Color(0xE6151B3B),
                        Color(0xD90B1528)
                    )
                ),
                shape
            )
            .border(1.2.dp, PrismColors.PrismBorderBrush, shape)
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val selected = item.id == selectedId
                val pillShape = RoundedCornerShape(24.dp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(pillShape)
                        .then(
                            if (selected) {
                                Modifier
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(
                                                PrismColors.PrismCyan.copy(alpha = 0.25f),
                                                PrismColors.PrismViolet.copy(alpha = 0.28f),
                                                PrismColors.PrismMagenta.copy(alpha = 0.22f)
                                            )
                                        ),
                                        pillShape
                                    )
                                    .border(1.dp, PrismColors.PrismBorderBrush, pillShape)
                            } else {
                                Modifier
                            }
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(item.id) }
                        )
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = if (selected) PrismColors.PrismCyan else PrismColors.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) PrismColors.TextPrimary else PrismColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SparklineBars(
    buckets: List<Int>,
    modifier: Modifier = Modifier
) {
    val maxVal = (buckets.maxOrNull() ?: 1).coerceAtLeast(1)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
    ) {
        val count = buckets.size.coerceAtLeast(1)
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)

        buckets.forEachIndexed { index, value ->
            val ratio = value.toFloat() / maxVal.toFloat()
            val barHeight = (size.height * ratio).coerceAtLeast(4.dp.toPx())
            val x = index * (barWidth + gap)
            val y = size.height - barHeight
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        PrismColors.PrismCyan,
                        PrismColors.PrismViolet,
                        PrismColors.PrismMagenta.copy(alpha = 0.7f)
                    )
                ),
                topLeft = Offset(x, y),
                size = androidx.compose.ui.geometry.Size(barWidth, barHeight),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
        }
    }
}

@Composable
fun PrismBadge(
    text: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
    ) {
        Text(
            text = text,
            color = accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}
