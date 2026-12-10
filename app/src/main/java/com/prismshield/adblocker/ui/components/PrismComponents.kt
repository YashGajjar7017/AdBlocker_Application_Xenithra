package com.prismshield.adblocker.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
 * Multi-hue drifting Liquid-Glass Aurora mesh gradient inspired by Apple VisionOS / iOS 18.
 */
@Composable
fun PrismAuroraBackground(
    isShieldActive: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val glowAlpha by animateFloatAsState(
        targetValue = if (isShieldActive) 0.30f else 0.18f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "ambientAlpha"
    )
    val drift = rememberInfiniteTransition(label = "auroraDrift")
    val phase by drift.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "auroraPhase"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PrismColors.AuroraBackdropBrush)
            .drawBehind {
                val tealCenter = Offset(
                    x = size.width * (0.24f + 0.10f * cos(phase.toDouble()).toFloat()),
                    y = size.height * (0.16f + 0.06f * sin(phase.toDouble()).toFloat())
                )
                val orchidCenter = Offset(
                    x = size.width * (0.82f + 0.08f * sin(phase.toDouble()).toFloat()),
                    y = size.height * (0.34f + 0.08f * cos(phase.toDouble()).toFloat())
                )
                val indigoCenter = Offset(
                    x = size.width * (0.45f + 0.12f * cos((phase + 2f).toDouble()).toFloat()),
                    y = size.height * (0.82f + 0.05f * sin((phase + 1f).toDouble()).toFloat())
                )

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            PrismColors.AccentTeal.copy(alpha = glowAlpha),
                            PrismColors.AccentBlue.copy(alpha = glowAlpha * 0.45f),
                            Color.Transparent
                        ),
                        center = tealCenter,
                        radius = size.width * 0.80f
                    ),
                    radius = size.width * 0.80f,
                    center = tealCenter
                )

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            PrismColors.AccentOrchid.copy(alpha = glowAlpha * 0.65f),
                            PrismColors.IndigoAccent.copy(alpha = glowAlpha * 0.35f),
                            Color.Transparent
                        ),
                        center = orchidCenter,
                        radius = size.width * 0.72f
                    ),
                    radius = size.width * 0.72f,
                    center = orchidCenter
                )

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            PrismColors.PrismViolet.copy(alpha = glowAlpha * 0.65f),
                            Color.Transparent
                        ),
                        center = indigoCenter,
                        radius = size.width * 0.85f
                    ),
                    radius = size.width * 0.85f,
                    center = indigoCenter
                )
            },
        content = content
    )
}

/**
 * Apple-style Liquid Glass card with gradient frosted surface, specular top edge reflection,
 * and tactile spring press physics.
 */
@Composable
fun GlassyPrismCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    highlighted: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScopeContent.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 0.978f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "glassPress"
    )

    val borderBrush = if (highlighted) PrismColors.PrismBorderBrush else PrismColors.SubtleGlassBorder
    val bgBrush = if (highlighted) PrismColors.LiquidGlassHighlightBrush else PrismColors.LiquidGlassCardBrush

    val clickMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .scale(pressScale)
            .clip(shape)
            .background(bgBrush, shape)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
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
 * Animated dual-ring Aurora Prism Shield orb with smooth numeric digit transitions & spring physics.
 */
@Composable
fun AnimatedPrismShieldOrb(
    isActive: Boolean,
    isPaused: Boolean,
    blockedToday: Long,
    isPinLocked: Boolean = false,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val ringColor by animateColorAsState(
        targetValue = when {
            isActive && !isPaused -> PrismColors.SuccessGreen
            isActive && isPaused -> PrismColors.WarningAmber
            else -> PrismColors.IndigoAccent
        },
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "ringColor"
    )

    val scale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.94f
            isActive && !isPaused -> 1.0f
            else -> 0.96f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "orbScale"
    )

    val transition = rememberInfiniteTransition(label = "breath")
    val breath by transition.animateFloat(
        initialValue = 0.84f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathFloat"
    )
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbSpin"
    )

    val statusText = when {
        isActive && isPaused -> "PAUSED"
        isActive -> "PROTECTED"
        else -> "STANDBY"
    }

    Box(
        modifier = modifier
            .size(198.dp)
            .scale(scale)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onToggle
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension * 0.42f

            // Multi-hue Liquid Aurora halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ringColor.copy(alpha = (if (isActive) 0.28f else 0.14f) * breath),
                        PrismColors.AccentOrchid.copy(alpha = (if (isActive) 0.12f else 0.05f) * breath),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension * 0.50f
                ),
                radius = size.minDimension * 0.50f,
                center = center
            )

            // Frosted inner glass circle
            drawCircle(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xE81F2544),
                        Color(0xE8141A31)
                    )
                ),
                radius = radius,
                center = center
            )

            // Rotating iridescent liquid prism arc
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        PrismColors.AccentTeal.copy(alpha = if (isActive) 0.95f else 0.40f),
                        PrismColors.AccentBlue.copy(alpha = if (isActive) 0.90f else 0.35f),
                        PrismColors.AccentOrchid.copy(alpha = if (isActive) 0.85f else 0.25f),
                        Color.Transparent,
                        PrismColors.AccentTeal.copy(alpha = if (isActive) 0.95f else 0.40f)
                    ),
                    center = center
                ),
                startAngle = spin,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = if (isActive && isPinLocked) Icons.Rounded.Lock else Icons.Rounded.Shield,
                contentDescription = null,
                tint = ringColor,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            AnimatedContent(
                targetState = if (isActive) blockedToday.toString() else "OFF",
                transitionSpec = {
                    (slideInVertically { -it / 2 } + fadeIn(tween(240))) togetherWith
                        (slideOutVertically { it / 2 } + fadeOut(tween(180)))
                },
                label = "blockedCounter"
            ) { display ->
                Text(
                    text = display,
                    color = PrismColors.TextPrimary,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = if (isActive) "BLOCKED TODAY" else "TAP TO ACTIVATE",
                color = PrismColors.TextSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.8.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = ringColor.copy(alpha = 0.16f),
                border = BorderStroke(0.75.dp, ringColor.copy(alpha = 0.55f))
            ) {
                Text(
                    text = statusText,
                    color = ringColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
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
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xEA1B203D),
                        Color(0xEA16233B),
                        Color(0xEA1F1C3A)
                    )
                ),
                shape
            )
            .border(1.dp, PrismColors.SubtleGlassBorder, shape)
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val selected = item.id == selectedId
                val pillShape = RoundedCornerShape(20.dp)
                val pillBg by animateColorAsState(
                    targetValue = if (selected) PrismColors.AccentBlue.copy(alpha = 0.22f) else Color.Transparent,
                    animationSpec = tween(260, easing = FastOutSlowInEasing),
                    label = "tabBg"
                )
                val tintColor by animateColorAsState(
                    targetValue = if (selected) PrismColors.AccentTeal else PrismColors.TextSecondary,
                    animationSpec = tween(260),
                    label = "tabTint"
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (selected) 1.15f else 0.96f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "tabIconScale"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(pillShape)
                        .background(pillBg, pillShape)
                        .then(
                            if (selected) Modifier.border(0.75.dp, PrismColors.AccentBlue.copy(alpha = 0.38f), pillShape)
                            else Modifier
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
                            tint = tintColor,
                            modifier = Modifier
                                .size(20.dp)
                                .scale(iconScale)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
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
            .height(50.dp)
    ) {
        val count = buckets.size.coerceAtLeast(1)
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)

        buckets.forEachIndexed { index, value ->
            val ratio = value.toFloat() / maxVal.toFloat()
            val barHeight = (size.height * ratio).coerceAtLeast(3.dp.toPx())
            val x = index * (barWidth + gap)
            val y = size.height - barHeight
            drawRoundRect(
                brush = if (value > 0) PrismColors.PrismSpectrumBrush else Brush.verticalGradient(listOf(Color(0x22FFFFFF), Color(0x14FFFFFF))),
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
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
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.50f))
    ) {
        Text(
            text = text,
            color = accent,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}
