package com.prismshield.adblocker.ui.components

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.view.inputmethod.InputMethodManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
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
import kotlin.random.Random

private data class RealHomeAppIcon(
    val label: String,
    val bitmap: ImageBitmap?
)

private data class SpaceWarpStar(
    val angleRad: Float,
    val speed: Float,
    val offset: Float,
    val sizePx: Float,
    val tintIndex: Int
)

/**
 * Cinematic 4-stage Screen Time Lock sequence:
 * 1) Real app icons slowly spread outward into 4 directions (N/S/E/W quadrants)
 * 2) Viewer accelerates into deep-space time-travel warp tunnel
 * 3) Sudden Blackhole opens at center -> sudden cut to pitch black void
 * 4) "YOU DIED BY ENTERING INTO BLACKHOLE" + "Wait for Respawn" + live countdown timer
 */
@Composable
fun BlackholeLockOverlay(
    breakMinutes: Int,
    lockUntilMs: Long,
    isTestMode: Boolean,
    hasPin: Boolean,
    usedMinutesToday: Int = 0,
    limitMinutesToday: Int = 0,
    onDismissTest: () -> Unit,
    onUnlockWithPin: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val audioEngine = remember { BlackholeAudioEngine() }

    LaunchedEffect(Unit) {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        runCatching {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(view.windowToken, 0)
            (context as? Activity)?.currentFocus?.clearFocus()
        }
    }

    DisposableEffect(Unit) {
        onDispose { audioEngine.stop() }
    }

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

    val warpStars = remember {
        val rnd = Random(4207)
        List(84) { idx ->
            SpaceWarpStar(
                angleRad = rnd.nextFloat() * (2f * Math.PI.toFloat()),
                speed = 0.65f + rnd.nextFloat() * 1.45f,
                offset = rnd.nextFloat(),
                sizePx = 1.6f + rnd.nextFloat() * 2.4f,
                tintIndex = idx % 3
            )
        }
    }

    var replayKey by remember { mutableIntStateOf(0) }
    val timeline = remember(replayKey) { Animatable(0f) }

    LaunchedEffect(replayKey) {
        audioEngine.playFullBlackholeSequence()
        timeline.snapTo(0f)
        timeline.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 6600, easing = LinearEasing)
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
    // Phase 1: Icons slowly spread into 4 directions [0.00..0.30]
    val spreadFactor = CubicBezierEasing(0.22f, 0f, 0.35f, 1f).transform(
        (progress / 0.30f).coerceIn(0f, 1f)
    )
    // Phase 2: Time-travel space warp [0.24..0.72]
    val warpActive = ((progress - 0.22f) / 0.14f).coerceIn(0f, 1f) *
        (1f - ((progress - 0.72f) / 0.08f).coerceIn(0f, 1f))
    // Phase 3: Sudden Blackhole grows fast [0.62..0.77], then sudden pitch-black blackout [0.77..0.85]
    val blackholeSizeFactor = FastOutSlowInEasing.transform(((progress - 0.62f) / 0.14f).coerceIn(0f, 1f))
    val blackoutCutAlpha = ((progress - 0.76f) / 0.04f).coerceIn(0f, 1f) *
        (1f - ((progress - 0.85f) / 0.06f).coerceIn(0f, 0.35f))
    // Phase 4: Respawn screen fades in [0.85..1.00]
    val showPopup = progress >= 0.85f

    val infinite = rememberInfiniteTransition(label = "spaceLoop")
    val spinAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(5600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin"
    )
    val warpTick by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "warpTick"
    )

    val config = LocalConfiguration.current
    val density = LocalDensity.current
    val screenWidthPx = with(density) { config.screenWidthDp.dp.toPx() }
    val screenHeightPx = with(density) { config.screenHeightDp.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF04050B))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        // Space Time-Travel Warp + Sudden Blackhole Event Horizon + Sudden Black Cut
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.48f
            val maxR = size.maxDimension * 0.78f

            // Deep Cosmic Nebula Background
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF131836).copy(alpha = 0.88f * (1f - blackoutCutAlpha)),
                        Color(0xFF090D1E).copy(alpha = 0.94f),
                        Color.Black
                    ),
                    center = Offset(cx, cy),
                    radius = maxR
                )
            )

            // Phase 2: Hyperspace Time-Travel Warp Tunnel Stars
            if (warpActive > 0.01f) {
                val accel = (1f + ((progress - 0.24f) / 0.48f).coerceIn(0f, 1f) * 1.8f)
                warpStars.forEach { star ->
                    val phase = (star.offset + warpTick * star.speed * accel) % 1f
                    val dist = phase.pow(2.1f) * maxR
                    val tailDist = (phase - 0.09f * accel).coerceAtLeast(0f).pow(2.1f) * maxR
                    val sx = cx + cos(star.angleRad.toDouble()).toFloat() * dist
                    val sy = cy + sin(star.angleRad.toDouble()).toFloat() * dist
                    val tx = cx + cos(star.angleRad.toDouble()).toFloat() * tailDist
                    val ty = cy + sin(star.angleRad.toDouble()).toFloat() * tailDist

                    val starColor = when (star.tintIndex) {
                        0 -> Color(0xFF38BDF8)
                        1 -> Color(0xFFA78BFA)
                        else -> Color.White
                    }.copy(alpha = (phase * 0.95f * warpActive).coerceIn(0f, 1f))

                    drawLine(
                        color = starColor,
                        start = Offset(tx, ty),
                        end = Offset(sx, sy),
                        strokeWidth = (star.sizePx * (0.6f + phase)).coerceAtMost(5f),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Phase 3: Sudden Blackhole Appears & Engulfs Space
            if (blackholeSizeFactor > 0.01f && blackoutCutAlpha < 0.98f) {
                val bhRadius = size.minDimension * 0.30f * blackholeSizeFactor * (1f + ((progress - 0.72f).coerceAtLeast(0f) * 6f))
                val visAlpha = (1f - blackoutCutAlpha).coerceIn(0f, 1f)

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Black,
                            Color(0xFF38BDF8).copy(alpha = 0.55f * visAlpha),
                            Color(0xFFF472B6).copy(alpha = 0.32f * visAlpha),
                            Color(0xFFFBBF24).copy(alpha = 0.24f * visAlpha),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = bhRadius * 2.4f
                    ),
                    radius = bhRadius * 2.4f,
                    center = Offset(cx, cy)
                )

                for (ring in 1..4) {
                    val r = bhRadius * (1.06f + ring * 0.20f)
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color(0xFFFBBF24).copy(alpha = 0.85f * visAlpha),
                                Color(0xFF38BDF8).copy(alpha = 0.75f * visAlpha),
                                Color.Transparent,
                                Color(0xFFF472B6).copy(alpha = 0.65f * visAlpha),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy)
                        ),
                        startAngle = spinAngle * (if (ring % 2 == 0) 1.2f else -1.4f),
                        sweepAngle = 280f,
                        useCenter = false,
                        topLeft = Offset(cx - r, cy - r),
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = (3.5f - ring * 0.5f).coerceAtLeast(1.2f).dp.toPx())
                    )
                }

                drawCircle(color = Color.Black, radius = bhRadius, center = Offset(cx, cy))
            }

            // Sudden Pitch-Black Void Cut
            if (blackoutCutAlpha > 0.01f) {
                drawRect(color = Color.Black.copy(alpha = blackoutCutAlpha))
            }
        }

        // Phase 1: Real App Icons slowly spread outward into 4 directions
        val cols = 4
        val cellW = screenWidthPx * 0.21f
        val startX = (screenWidthPx - cellW * cols) / 2f
        val startY = screenHeightPx * 0.16f

        if (spreadFactor < 0.99f) {
            homeIcons.forEachIndexed { index, item ->
                val row = index / cols
                val col = index % cols
                val originX = startX + col * cellW + cellW * 0.14f
                val originY = startY + row * (cellW * 1.12f)

                // 4-direction quadrant spread vector: Up-Left, Up-Right, Down-Left, Down-Right
                val dirX = if (col < 2) -1f else 1f
                val dirY = if (row < 2) -1f else 1f
                val spreadDistX = screenWidthPx * 0.62f * spreadFactor
                val spreadDistY = screenHeightPx * 0.52f * spreadFactor

                val curX = originX + dirX * spreadDistX * (0.7f + (col % 2) * 0.35f)
                val curY = originY + dirY * spreadDistY * (0.7f + (row % 2) * 0.35f)
                val iconAlpha = (1f - spreadFactor).coerceIn(0f, 1f)
                val iconScale = (1f - spreadFactor * 0.35f).coerceIn(0.4f, 1f)

                if (iconAlpha > 0.02f) {
                    Column(
                        modifier = Modifier
                            .offset { IntOffset(curX.roundToInt(), curY.roundToInt()) }
                            .scale(iconScale)
                            .alpha(iconAlpha)
                            .width(56.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (item.bitmap != null) {
                            Image(
                                bitmap = item.bitmap,
                                contentDescription = item.label,
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(PrismColors.AccentBlue.copy(alpha = 0.85f))
                                    .border(0.75.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Apps, contentDescription = item.label, tint = Color.White, modifier = Modifier.size(26.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = item.label,
                            fontSize = 10.sp,
                            color = Color.White.copy(alpha = 0.85f * iconAlpha),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Phase 4: "YOU DIED BY ENTERING INTO BLACKHOLE" + Wait for Respawn + Timer
        AnimatedVisibility(
            visible = showPopup,
            enter = fadeIn(tween(480, easing = FastOutSlowInEasing)) + scaleIn(
                initialScale = 0.92f,
                animationSpec = tween(480, easing = FastOutSlowInEasing)
            ),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = Color(0xF2121324),
                border = BorderStroke(1.dp, PrismColors.PrismBorderBrush),
                shadowElevation = 28.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = PrismColors.DangerRed.copy(alpha = 0.16f),
                        border = BorderStroke(0.75.dp, PrismColors.DangerRed.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = if (isTestMode) "TEST • EVENT HORIZON" else "BLACKHOLE SINGULARITY",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.9.sp,
                            color = PrismColors.DangerRed,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "YOU DIED BY ENTERING INTO BLACKHOLE",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PrismColors.TextPrimary,
                        textAlign = TextAlign.Center,
                        lineHeight = 23.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Wait for Respawn",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PrismColors.AccentTeal
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = buildString {
                            if (usedMinutesToday > 0 && limitMinutesToday > 0) {
                                append("Device usage today: ${usedMinutesToday}m / ${limitMinutesToday}m. ")
                            }
                            append("Apps are locked until $resumeClock (${breakMinutes}m cooldown).")
                        },
                        fontSize = 12.5.sp,
                        color = PrismColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = String.format("%02d:%02d", mins, secs),
                        fontSize = 46.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrismColors.TextPrimary
                    )
                    Text(
                        text = "RESPAWN COUNTDOWN • LOCKSCREEN ACTIVE",
                        fontSize = 10.sp,
                        letterSpacing = 0.9.sp,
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
                            Text("Lock Screen Now", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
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
                                    contentColor = Color(0xFF08101E)
                                )
                            ) {
                                Text("Close Preview", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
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
                            Text("Respawn Early with 10-Digit PIN", fontSize = 12.sp, color = PrismColors.AccentTeal)
                        }
                    }
                }
            }
        }
    }
}
