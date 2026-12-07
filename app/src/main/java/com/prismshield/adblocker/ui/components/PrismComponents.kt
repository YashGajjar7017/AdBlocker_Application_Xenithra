package com.prismshield.adblocker.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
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

/**
 * Calm, neutral dark slate background with a soft Apple-like ambient radial glow.
 */
@Composable
fun PrismAuroraBackground(
    isShieldActive: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val glowAlpha by animateFloatAsState(
        targetValue = if (isShieldActive) 0.14f else 0.06f,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "ambientAlpha"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        PrismColors.VoidBlack,
                        PrismColors.DeepSpace,
                        PrismColors.VoidBlack
                    )
                )
            )
            .drawBehind {
                val topCenter = Offset(size.width * 0.5f, size.height * 0.14f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            PrismColors.AccentBlue.copy(alpha = glowAlpha),
                            PrismColors.IndigoAccent.copy(alpha = glowAlpha * 0.45f),
                            Color.Transparent
                        ),
                        center = topCenter,
                        radius = size.width * 0.85f
                    ),
                    radius = size.width * 0.85f,
                    center = topCenter
                )
            },
        content = content
    )
}

/**
 * Clean frosted card with subtle hairline border and smooth state transitions.
 */
@Composable
fun GlassyPrismCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    highlighted: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScopeContent.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) {
            PrismColors.AccentBlue.copy(alpha = 0.34f)
        } else {
            PrismColors.HairlineBorder
        },
        animationSpec = tween(300),
        label = "cardBorder"
    )
    val fillColor by animateColorAsState(
        targetValue = if (highlighted) {
            Color(0xE8181E2C)
        } else {
            PrismColors.CardSurface
        },
        animationSpec = tween(300),
        label = "cardFill"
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
            .background(fillColor, shape)
            .border(width = 0.85.dp, color = borderColor, shape = shape)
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
 * Smooth Apple-style circular status ring with spring press/status physics.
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
    val ringColor by animateColorAsState(
        targetValue = when {
            isActive && !isPaused -> PrismColors.SuccessGreen
            isActive && isPaused -> PrismColors.WarningAmber
            else -> PrismColors.TextMuted
        },
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "ringColor"
    )

    val scale by animateFloatAsState(
        targetValue = if (isActive && !isPaused) 1.0f else 0.96f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "orbScale"
    )

    val transition = rememberInfiniteTransition(label = "breath")
    val breath by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathFloat"
    )

    val statusText = when {
        isActive && isPaused -> "PAUSED"
        isActive -> "PROTECTED"
        else -> "INACTIVE"
    }

    Box(
        modifier = modifier
            .size(196.dp)
            .scale(scale)
            .clip(CircleShape)
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension * 0.42f

            // Subtle ambient glow
            if (isActive) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            ringColor.copy(alpha = 0.20f * breath),
                            Color.Transparent
                        ),
                        center = center,
                        radius = size.minDimension * 0.50f
                    ),
                    radius = size.minDimension * 0.50f,
                    center = center
                )
            }

            // Inner frosted circle
            drawCircle(
                color = Color(0xFF161B26),
                radius = radius,
                center = center
            )

            // Crisp progress/status ring
            drawCircle(
                color = ringColor.copy(alpha = if (isActive) 0.9f else 0.35f),
                radius = radius,
                center = center,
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
            Text(
                text = if (isActive) "$blockedToday" else "OFF",
                color = PrismColors.TextPrimary,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold
            )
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
                border = BorderStroke(0.75.dp, ringColor.copy(alpha = 0.5f))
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
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .clip(shape)
            .background(Color(0xEB141823), shape)
            .border(0.85.dp, Color(0x1FFFFFFF), shape)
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
                    targetValue = if (selected) PrismColors.AccentBlue.copy(alpha = 0.18f) else Color.Transparent,
                    animationSpec = tween(220),
                    label = "tabBg"
                )
                val tintColor by animateColorAsState(
                    targetValue = if (selected) PrismColors.AccentBlue else PrismColors.TextSecondary,
                    animationSpec = tween(220),
                    label = "tabTint"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(pillShape)
                        .background(pillBg, pillShape)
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
                            modifier = Modifier.size(20.dp)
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
                color = if (value > 0) PrismColors.AccentBlue else Color(0x22FFFFFF),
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
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.45f))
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
