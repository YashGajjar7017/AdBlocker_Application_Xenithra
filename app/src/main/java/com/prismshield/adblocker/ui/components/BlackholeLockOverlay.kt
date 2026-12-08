package com.prismshield.adblocker.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Games
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Message
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismshield.adblocker.ui.theme.PrismColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private data class HomeIconMock(
    val label: String,
    val icon: ImageVector,
    val color: Color
)

/**
 * Full-screen Screen Time Lock sequence:
 * 1) Home icons drop off one by one with gravity
 * 2) Empty animated wallpaper ripples briefly
 * 3) Blackhole event horizon & accretion vortex forms and sucks everything inside
 * 4) Clean popup informs user when the phone will continue after custom break time
 */
@Composable
fun BlackholeLockOverlay(
    breakMinutes: Int,
    lockUntilMs: Long,
    isTestMode: Boolean,
    hasPin: Boolean,
    onDismissTest: () -> Unit,
    onUnlockWithPin: () -> Unit
) {
    val icons = remember {
        listOf(
            HomeIconMock("Browser", Icons.Rounded.Public, Color(0xFF0A84FF)),
            HomeIconMock("Video", Icons.Rounded.PlayCircle, Color(0xFFFF453A)),
            HomeIconMock("Messages", Icons.Rounded.Message, Color(0xFF30D158)),
            HomeIconMock("Photos", Icons.Rounded.Photo, Color(0xFFFF9F0A)),
            HomeIconMock("Camera", Icons.Rounded.CameraAlt, Color(0xFF8E8E93)),
            HomeIconMock("Music", Icons.Rounded.MusicNote, Color(0xFFFF375F)),
            HomeIconMock("Maps", Icons.Rounded.Map, Color(0xFF32ADE6)),
            HomeIconMock("Mail", Icons.Rounded.Email, Color(0xFF0A84FF)),
            HomeIconMock("Explore", Icons.Rounded.Explore, Color(0xFF5E5CE6)),
            HomeIconMock("Games", Icons.Rounded.Games, Color(0xFFBF5AF2)),
            HomeIconMock("Files", Icons.Rounded.Folder, Color(0xFF64D2FF)),
            HomeIconMock("Store", Icons.Rounded.ShoppingBag, Color(0xFF30D158)),
            HomeIconMock("Clock", Icons.Rounded.Alarm, Color(0xFFFF9F0A)),
            HomeIconMock("Apps", Icons.Rounded.Apps, Color(0xFF5E5CE6)),
            HomeIconMock("Focus", Icons.Rounded.Timer, Color(0xFF0A84FF)),
            HomeIconMock("Settings", Icons.Rounded.Settings, Color(0xFF636366))
        )
    }

    var replayKey by remember { mutableIntStateOf(0) }
    val timeline = remember(replayKey) { Animatable(0f) }

    // Drive smooth 6.2-second choreography:
    // 0.00 -> 0.36 : icons drop off one by one (0 - 2.2s)
    // 0.36 -> 0.50 : empty animated wallpaper phase (2.2s - 3.1s)
    // 0.50 -> 0.90 : blackhole opens & sucks all icons + wallpaper particles inside (3.1s - 5.6s)
    // 0.90 -> 1.00 : popup message appears over swirling singularity
    LaunchedEffect(replayKey) {
        timeline.snapTo(0f)
        timeline.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 6200, easing = LinearEasing)
        )
    }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(500L)
        }
    }

    val effectiveLockUntil = if (isTestMode) {
        remember(replayKey) { System.currentTimeMillis() + breakMinutes * 60_000L }
    } else {
        lockUntilMs
    }
    val remainingSec = ((effectiveLockUntil - nowMs) / 1000L).coerceAtLeast(0L)
    val mins = remainingSec / 60L
    val secs = remainingSec % 60L
    val resumeClock = remember(effectiveLockUntil) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(effectiveLockUntil))
    }

    val progress = timeline.value
    val suctionProgress = ((progress - 0.50f) / 0.38f).coerceIn(0f, 1f)
    val blackholeSizeFactor = ((progress - 0.46f) / 0.25f).coerceIn(0f, 1f)
    val showPopup = progress >= 0.88f

    val infinite = rememberInfiniteTransition(label = "blackholeLoop")
    val spinAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(5500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin"
    )
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave"
    )

    val config = LocalConfiguration.current
    val density = LocalDensity.current
    val screenWidthPx = with(density) { config.screenWidthDp.dp.toPx() }
    val screenHeightPx = with(density) { config.screenHeightDp.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF040508))
    ) {
        // Animated Wallpaper + Blackhole Accretion Vortex + Sucked Star Particles
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f

            // Empty animated wallpaper gradient & gentle moving aurora waves (dims as blackhole sucks light)
            val wallpaperLight = (1f - suctionProgress * 0.85f).coerceIn(0.15f, 1f)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0D1426).copy(alpha = wallpaperLight),
                        Color(0xFF141B30).copy(alpha = wallpaperLight),
                        Color(0xFF070910)
                    )
                )
            )

            // Wallpaper floating light rings (warped inward during suction)
            for (i in 0 until 18) {
                val baseAngle = (i * 20f) + wavePhase * 15f + suctionProgress * 360f * (1f + (i % 3) * 0.2f)
                val rad = Math.toRadians(baseAngle.toDouble())
                val baseDist = (size.minDimension * (0.18f + (i % 5) * 0.11f)) * (1f - suctionProgress * 0.96f)
                val px = cx + (baseDist * cos(rad)).toFloat()
                val py = cy + (baseDist * sin(rad)).toFloat()
                drawCircle(
                    color = (if (i % 2 == 0) PrismColors.AccentBlue else Color(0xFF7B61FF))
                        .copy(alpha = (0.35f * (1f - suctionProgress * 0.5f)).coerceAtLeast(0.05f)),
                    radius = (18f - suctionProgress * 14f).coerceAtLeast(2f),
                    center = Offset(px, py)
                )
            }

            // Blackhole Structure (Event Horizon + Accretion Disk + Gravitational Rings)
            if (blackholeSizeFactor > 0f) {
                val bhRadius = size.minDimension * 0.22f * blackholeSizeFactor

                // Outer accretion glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Black,
                            Color(0xFF0A84FF).copy(alpha = 0.55f * blackholeSizeFactor),
                            Color(0xFFFF6B35).copy(alpha = 0.35f * blackholeSizeFactor),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = bhRadius * 2.5f
                    ),
                    radius = bhRadius * 2.5f,
                    center = Offset(cx, cy)
                )

                // Rotating gravitational lensing rings
                for (ring in 1..4) {
                    val r = bhRadius * (1.08f + ring * 0.24f)
                    val angleOffset = spinAngle * (if (ring % 2 == 0) 1f else -1.3f)
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color(0xFFFF9F0A),
                                Color(0xFF0A84FF),
                                Color.Transparent,
                                Color(0xFFFF453A),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy)
                        ),
                        startAngle = angleOffset,
                        sweepAngle = 250f,
                        useCenter = false,
                        topLeft = Offset(cx - r, cy - r),
                        size = androidx.compose.ui.geometry.Size(r * 2, r * 2),
                        style = Stroke(width = (5f - ring * 0.8f).coerceAtLeast(1.5f))
                    )
                }

                // Pure black singularity core
                drawCircle(
                    color = Color.Black,
                    radius = bhRadius,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.45f * blackholeSizeFactor),
                    radius = bhRadius,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }

        // 4x4 Home Screen Icons Grid: Drop off one by one -> then spiral into Blackhole
        val cols = 4
        val cellW = screenWidthPx * 0.20f
        val startX = (screenWidthPx - cellW * cols) / 2f
        val startY = screenHeightPx * 0.14f

        icons.forEachIndexed { index, item ->
            val row = index / cols
            val col = index % cols
            val originX = startX + col * cellW + cellW * 0.15f
            val originY = startY + row * (cellW * 1.15f)

            // Staggered drop start between 0.00 and 0.26
            val dropStart = index * 0.017f
            val dropDur = 0.12f
            val localDrop = ((progress - dropStart) / dropDur).coerceIn(0f, 1f)
            // Gravity curve t^2
            val fallFrac = localDrop.pow(2f)
            val floorY = screenHeightPx * 0.78f - (row * 10f)
            val droppedY = originY + (floorY - originY) * fallFrac
            val dropTilt = (if (index % 2 == 0) 1f else -1f) * 18f * fallFrac

            // Vortex spiral into center (screenWidthPx/2, screenHeightPx/2)
            val centerTargetX = screenWidthPx / 2f - 28f
            val centerTargetY = screenHeightPx / 2f - 28f
            val iconSuction = ((suctionProgress - index * 0.015f) / 0.75f).coerceIn(0f, 1f)
            val spiralAngle = iconSuction * 7.5f + index * 0.4f
            val dx = originX - centerTargetX
            val dy = droppedY - centerTargetY
            val shrink = (1f - iconSuction).coerceIn(0f, 1f)

            val curX = centerTargetX + (dx * cos(spiralAngle.toDouble()) - dy * sin(spiralAngle.toDouble())).toFloat() * shrink
            val curY = centerTargetY + (dx * sin(spiralAngle.toDouble()) + dy * cos(spiralAngle.toDouble())).toFloat() * shrink

            if (shrink > 0.02f) {
                Column(
                    modifier = Modifier
                        .offset { IntOffset(curX.roundToInt(), curY.roundToInt()) }
                        .scale(shrink)
                        .rotate(dropTilt + iconSuction * 540f)
                        .alpha(shrink),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(item.color.copy(alpha = 0.90f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(15.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = item.label,
                        fontSize = 10.sp,
                        color = Color.White.copy(alpha = 0.85f * (1f - localDrop))
                    )
                }
            }
        }

        // Frosted Popup Message after Blackhole swallows everything
        AnimatedVisibility(
            visible = showPopup,
            enter = fadeIn(tween(450)) + scaleIn(
                initialScale = 0.86f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
            ),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xEC141824),
                border = BorderStroke(1.dp, PrismColors.AccentBlue.copy(alpha = 0.45f)),
                shadowElevation = 24.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = PrismColors.AccentBlue.copy(alpha = 0.16f),
                        border = BorderStroke(0.75.dp, PrismColors.AccentBlue.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = if (isTestMode) "TEST PREVIEW • BLACKHOLE LOCK" else "SCREEN TIME LIMIT REACHED",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = PrismColors.AccentBlue,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Time for a Break",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrismColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Your custom screen time is over. Everything will continue after your ${breakMinutes}-minute break (resumes at $resumeClock).",
                        fontSize = 13.5.sp,
                        color = PrismColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 19.sp
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        text = String.format("%02d:%02d", mins, secs),
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrismColors.TextPrimary
                    )
                    Text(
                        text = "CONTINUES AFTER CUSTOM TIME",
                        fontSize = 10.sp,
                        letterSpacing = 1.sp,
                        color = PrismColors.TextMuted
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    if (isTestMode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { replayKey++ },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Replay", fontSize = 12.sp)
                            }
                            Button(
                                onClick = onDismissTest,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PrismColors.AccentBlue,
                                    contentColor = Color.White
                                )
                            ) {
                                Text("Exit Test", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            }
                        }
                    } else if (hasPin) {
                        OutlinedButton(
                            onClick = onUnlockWithPin,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Unlock Early with 10-Digit PIN", fontSize = 12.sp, color = PrismColors.AccentBlue)
                        }
                    }
                }
            }
        }
    }
}
