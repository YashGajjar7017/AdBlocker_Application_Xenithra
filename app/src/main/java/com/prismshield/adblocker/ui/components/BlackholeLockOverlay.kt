package com.prismshield.adblocker.ui.components

import android.app.WallpaperManager
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.prismshield.adblocker.data.BlackholeAudioEngine
import com.prismshield.adblocker.data.ScreenTimeMonitor
import com.prismshield.adblocker.ui.theme.PrismColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private data class RealHomeAppIcon(
    val label: String,
    val bitmap: ImageBitmap?
)

/**
 * Full-screen Screen Time Lock sequence with real installed app icons, wallpaper backdrop,
 * synthesized Blackhole sound effects, and 5-10+ min custom lockout countdown:
 * 1) Real installed app icons drop off one by one with gravity
 * 2) Empty animated wallpaper ripples briefly
 * 3) Blackhole event horizon & accretion vortex sucks everything inside (with sub-bass/whoosh audio)
 * 4) Lockout timer message informs user when the phone continues after custom break time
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
    val context = LocalContext.current
    val audioEngine = remember { BlackholeAudioEngine() }

    DisposableEffect(Unit) {
        onDispose { audioEngine.stop() }
    }

    // Load up to 16 real installed launcher app icons from the user's phone
    val homeIcons = remember {
        val list = mutableListOf<RealHomeAppIcon>()
        runCatching {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
                .distinctBy { it.activityInfo?.packageName }
                .take(16)
            for (info in resolved) {
                val label = info.loadLabel(pm)?.toString() ?: "App"
                val bmp = runCatching { info.loadIcon(pm).toBitmap(96, 96).asImageBitmap() }.getOrNull()
                list.add(RealHomeAppIcon(label, bmp))
            }
        }
        while (list.size < 16) {
            list.add(RealHomeAppIcon("App ${list.size + 1}", null))
        }
        list
    }

    // Try reading device wallpaper safely (falls back to animated dark-slate wallpaper if restricted)
    val wallpaperBitmap = remember {
        runCatching {
            val wm = WallpaperManager.getInstance(context)
            wm.peekDrawable()?.toBitmap(540, 960)?.asImageBitmap()
        }.getOrNull()
    }

    var replayKey by remember { mutableIntStateOf(0) }
    val timeline = remember(replayKey) { Animatable(0f) }

    LaunchedEffect(replayKey) {
        audioEngine.playFullBlackholeSequence()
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

    val testLockTargetMs = remember(replayKey, breakMinutes) {
        System.currentTimeMillis() + breakMinutes * 60_000L
    }
    val effectiveLockUntil = if (isTestMode) testLockTargetMs else lockUntilMs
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
            animation = tween(5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin"
    )
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(3800, easing = LinearEasing),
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
        // Optional actual phone wallpaper layer that shrinks & fades as blackhole sucks light
        if (wallpaperBitmap != null && suctionProgress < 0.96f) {
            val wpScale = (1f - suctionProgress * 0.88f).coerceIn(0.1f, 1f)
            Image(
                bitmap = wallpaperBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .scale(wpScale)
                    .rotate(suctionProgress * 120f)
                    .alpha((0.65f * (1f - suctionProgress)).coerceIn(0f, 1f))
            )
        }

        // Animated Wallpaper Waves + Blackhole Accretion Vortex + Sucked Star Particles
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f

            val wallpaperLight = (1f - suctionProgress * 0.85f).coerceIn(0.12f, 1f)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0B1222).copy(alpha = 0.72f * wallpaperLight),
                        Color(0xFF10192E).copy(alpha = 0.65f * wallpaperLight),
                        Color(0xFF05070D).copy(alpha = 0.88f)
                    )
                )
            )

            // Wallpaper floating light rings (warped inward during suction)
            for (i in 0 until 20) {
                val baseAngle = (i * 18f) + wavePhase * 18f + suctionProgress * 420f * (1f + (i % 3) * 0.2f)
                val rad = Math.toRadians(baseAngle.toDouble())
                val baseDist = (size.minDimension * (0.16f + (i % 5) * 0.11f)) * (1f - suctionProgress * 0.97f)
                val px = cx + (baseDist * cos(rad)).toFloat()
                val py = cy + (baseDist * sin(rad)).toFloat()
                drawCircle(
                    color = (if (i % 2 == 0) PrismColors.AccentBlue else Color(0xFF7B61FF))
                        .copy(alpha = (0.35f * (1f - suctionProgress * 0.5f)).coerceAtLeast(0.05f)),
                    radius = (16f - suctionProgress * 13f).coerceAtLeast(2f),
                    center = Offset(px, py)
                )
            }

            // Blackhole Structure (Event Horizon + Accretion Disk + Gravitational Lensing)
            if (blackholeSizeFactor > 0f) {
                val bhRadius = size.minDimension * 0.23f * blackholeSizeFactor

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Black,
                            Color(0xFF0A84FF).copy(alpha = 0.60f * blackholeSizeFactor),
                            Color(0xFFFF6B35).copy(alpha = 0.35f * blackholeSizeFactor),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = bhRadius * 2.6f
                    ),
                    radius = bhRadius * 2.6f,
                    center = Offset(cx, cy)
                )

                for (ring in 1..4) {
                    val r = bhRadius * (1.06f + ring * 0.24f)
                    val angleOffset = spinAngle * (if (ring % 2 == 0) 1f else -1.35f)
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color(0xFFFF9F0A),
                                Color(0xFF0A84FF),
                                Color.Transparent,
                                Color(0xFF5E5CE6),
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

                drawCircle(color = Color.Black, radius = bhRadius, center = Offset(cx, cy))
                drawCircle(
                    color = Color.White.copy(alpha = 0.48f * blackholeSizeFactor),
                    radius = bhRadius,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }

        // 4x4 Real Installed App Icons Grid: Drop off one by one -> then spiral into Blackhole
        val cols = 4
        val cellW = screenWidthPx * 0.21f
        val startX = (screenWidthPx - cellW * cols) / 2f
        val startY = screenHeightPx * 0.14f

        homeIcons.forEachIndexed { index, item ->
            val row = index / cols
            val col = index % cols
            val originX = startX + col * cellW + cellW * 0.15f
            val originY = startY + row * (cellW * 1.15f)

            val dropStart = index * 0.017f
            val dropDur = 0.12f
            val localDrop = ((progress - dropStart) / dropDur).coerceIn(0f, 1f)
            val fallFrac = localDrop.pow(2f)
            val floorY = screenHeightPx * 0.78f - (row * 10f)
            val droppedY = originY + (floorY - originY) * fallFrac
            val dropTilt = (if (index % 2 == 0) 1f else -1f) * 18f * fallFrac

            val centerTargetX = screenWidthPx / 2f - 28f
            val centerTargetY = screenHeightPx / 2f - 28f
            val iconSuction = ((suctionProgress - index * 0.015f) / 0.75f).coerceIn(0f, 1f)
            val spiralAngle = iconSuction * 7.8f + index * 0.4f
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
                        .alpha(shrink)
                        .width(58.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (item.bitmap != null) {
                        Image(
                            bitmap = item.bitmap,
                            contentDescription = item.label,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(PrismColors.AccentBlue.copy(alpha = 0.85f))
                                .border(0.75.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Apps, contentDescription = item.label, tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = item.label,
                        fontSize = 10.sp,
                        color = Color.White.copy(alpha = 0.88f * (1f - localDrop)),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
                            text = if (isTestMode) "TEST PREVIEW • BLACKHOLE LOCK" else "PHONE LOCKED • SCREEN TIME OVER",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = PrismColors.AccentBlue,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Phone Paused for Break",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrismColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Your total phone screen time is exhausted. The phone will unlock and continue after ${breakMinutes} minutes (at $resumeClock).",
                        fontSize = 13.5.sp,
                        color = PrismColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 19.sp
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        text = String.format("%02d:%02d", mins, secs),
                        fontSize = 42.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrismColors.TextPrimary
                    )
                    Text(
                        text = "UNLOCKS AUTOMATICALLY AFTER TIMER",
                        fontSize = 10.sp,
                        letterSpacing = 1.sp,
                        color = PrismColors.TextMuted
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    if (ScreenTimeMonitor.isDeviceAdminActive(context) && !isTestMode) {
                        Button(
                            onClick = { ScreenTimeMonitor.lockScreenIfAdmin(context) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrismColors.DangerRed,
                                contentColor = Color.White
                            )
                        ) {
                            Text("Lock Device Screen Now", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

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
                                onClick = {
                                    audioEngine.stop()
                                    onDismissTest()
                                },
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
