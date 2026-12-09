package com.prismshield.adblocker.ui.components

import android.app.Activity
import android.app.WallpaperManager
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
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

private data class RealHomeAppIcon(
    val label: String,
    val bitmap: ImageBitmap?
)

/**
 * Refined, smooth 3-phase Screen Time Blackhole sequence:
 * 1) Icons gently drop from top to bottom floor with water-droplet ripples & water audio.
 * 2) Blackhole grows smoothly from a tiny point at center and draws resting icons upward
 *    from the bottom floor in curved trajectories into the event horizon.
 * 3) Sleek glassmorphic lockout modal fades in showing real device time & PIN unlock.
 * Also forcibly dismisses any open keyboard / text focus on entry so the IME never pops up.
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

    // Immediately hide soft keyboard & clear any active text-field focus when Blackhole appears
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
            animationSpec = tween(durationMillis = 6400, easing = LinearEasing)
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
    // Phase 2: Blackhole grows smoothly from 0 -> 1 during [0.43..0.68], pulls icons during [0.48..0.87]
    val blackholeSizeFactor = FastOutSlowInEasing.transform(((progress - 0.43f) / 0.28f).coerceIn(0f, 1f))
    val suctionProgress = CubicBezierEasing(0.35f, 0f, 0.25f, 1f).transform(
        ((progress - 0.48f) / 0.39f).coerceIn(0f, 1f)
    )
    val showPopup = progress >= 0.87f

    val infinite = rememberInfiniteTransition(label = "blackholeLoop")
    val spinAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(6800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin"
    )

    val config = LocalConfiguration.current
    val density = LocalDensity.current
    val screenWidthPx = with(density) { config.screenWidthDp.dp.toPx() }
    val screenHeightPx = with(density) { config.screenHeightDp.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF04060B))
            // Consume all taps behind overlay so underlying controls never receive clicks or focus
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        if (wallpaperBitmap != null && suctionProgress < 0.96f) {
            val wpScale = (1f - suctionProgress * 0.65f).coerceIn(0.35f, 1f)
            Image(
                bitmap = wallpaperBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .scale(wpScale)
                    .alpha((0.45f * (1f - suctionProgress)).coerceIn(0f, 1f))
            )
        }

        // Smooth Water Ripples at Bottom Landing Floor + Growing Relativistic Blackhole
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.46f
            val floorY = size.height * 0.80f

            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF090D18).copy(alpha = 0.86f),
                        Color(0xFF0C1426).copy(alpha = 0.82f),
                        Color(0xFF04060B).copy(alpha = 0.96f)
                    )
                )
            )

            // Expanding water ripples when icons drop onto the floor (Phase 1)
            val cols = 4
            val cellW = size.width * 0.21f
            val startX = (size.width - cellW * cols) / 2f
            for (i in 0 until 16) {
                val dropEnd = i * 0.020f + 0.16f
                val rippleAge = ((progress - dropEnd) / 0.18f).coerceIn(0f, 1f)
                if (rippleAge > 0f && rippleAge < 1f) {
                    val col = i % cols
                    val rx = startX + col * cellW + cellW * 0.40f
                    val ry = floorY + (i / cols) * 8f
                    val rad = 10f + rippleAge * 68f
                    drawOval(
                        color = PrismColors.AccentBlue.copy(alpha = 0.42f * (1f - rippleAge)),
                        topLeft = Offset(rx - rad, ry - rad * 0.28f),
                        size = Size(rad * 2f, rad * 0.56f),
                        style = Stroke(width = 1.6.dp.toPx() * (1f - rippleAge))
                    )
                }
            }

            // Smooth Blackhole Singularity growing small -> big & drawing light inward (Phase 2)
            if (blackholeSizeFactor > 0.01f) {
                val bhRadius = size.minDimension * 0.24f * blackholeSizeFactor

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Black,
                            Color(0xFF0A84FF).copy(alpha = 0.42f * blackholeSizeFactor),
                            Color(0xFFFF9F0A).copy(alpha = 0.24f * blackholeSizeFactor),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = bhRadius * 2.8f
                    ),
                    radius = bhRadius * 2.8f,
                    center = Offset(cx, cy)
                )

                for (ring in 1..4) {
                    val r = bhRadius * (1.08f + ring * 0.22f)
                    val angleOffset = spinAngle * (if (ring % 2 == 0) 1f else -1.15f)
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color(0xFFFFB347).copy(alpha = 0.72f * blackholeSizeFactor),
                                Color(0xFF38BDF8).copy(alpha = 0.65f * blackholeSizeFactor),
                                Color.Transparent,
                                Color(0xFF6366F1).copy(alpha = 0.55f * blackholeSizeFactor),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy)
                        ),
                        startAngle = angleOffset,
                        sweepAngle = 265f,
                        useCenter = false,
                        topLeft = Offset(cx - r, cy - r),
                        size = Size(r * 2, r * 2),
                        style = Stroke(width = (3.8f - ring * 0.6f).coerceAtLeast(1.2f).dp.toPx())
                    )
                }

                // Pure Schwarzschild shadow + soft photon ring
                drawCircle(color = Color.Black, radius = bhRadius, center = Offset(cx, cy))
                drawCircle(
                    color = Color.White.copy(alpha = 0.40f * blackholeSizeFactor),
                    radius = bhRadius,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        }

        // 4x4 Real Installed App Icons:
        // Phase 1: Slow top-to-bottom fluid drop with subtle sway
        // Phase 2: Curved lift from bottom floor upward into center Blackhole circle
        val cols = 4
        val cellW = screenWidthPx * 0.21f
        val startX = (screenWidthPx - cellW * cols) / 2f
        val startY = screenHeightPx * 0.12f
        val bhCenterX = screenWidthPx / 2f - with(density) { 27.dp.toPx() }
        val bhCenterY = screenHeightPx * 0.46f - with(density) { 27.dp.toPx() }
        val fallEase = CubicBezierEasing(0.32f, 0f, 0.72f, 1f)

        homeIcons.forEachIndexed { index, item ->
            val row = index / cols
            val col = index % cols
            val originX = startX + col * cellW + cellW * 0.14f
            val originY = startY + row * (cellW * 1.12f)

            val dropStart = index * 0.020f
            val dropDur = 0.16f
            val localDrop = fallEase.transform(((progress - dropStart) / dropDur).coerceIn(0f, 1f))
            val floorY = screenHeightPx * 0.77f + (row * 5f)
            val restY = originY + (floorY - originY) * localDrop
            val swayX = sin(localDrop * Math.PI).toFloat() * (if (index % 2 == 0) 6f else -6f)
            val restX = originX + swayX

            // Bottom-to-circle smooth curved spiral suction into growing Blackhole
            val iconSuction = ((suctionProgress - index * 0.014f) / 0.78f).coerceIn(0f, 1f)
            val pullEase = iconSuction.pow(1.6f)
            val spiralTheta = iconSuction * 5.2f + (col - 1.5f) * 0.35f
            val dx = restX - bhCenterX
            val dy = restY - bhCenterY
            val shrink = (1f - pullEase).coerceIn(0f, 1f)

            val curX = bhCenterX + (dx * cos(spiralTheta.toDouble()) - dy * sin(spiralTheta.toDouble())).toFloat() * shrink
            val curY = bhCenterY + (dx * sin(spiralTheta.toDouble()) + dy * cos(spiralTheta.toDouble())).toFloat() * shrink
            val labelAlpha = (1f - localDrop * 1.2f).coerceIn(0f, 0.85f)

            if (shrink > 0.02f) {
                Column(
                    modifier = Modifier
                        .offset { IntOffset(curX.roundToInt(), curY.roundToInt()) }
                        .scale(shrink)
                        .rotate(iconSuction * 300f)
                        .alpha(shrink)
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
                    if (labelAlpha > 0.02f) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = item.label,
                            fontSize = 10.sp,
                            color = Color.White.copy(alpha = labelAlpha),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Sleek, mature glassmorphic lockout modal
        AnimatedVisibility(
            visible = showPopup,
            enter = fadeIn(tween(420, easing = FastOutSlowInEasing)) + scaleIn(
                initialScale = 0.94f,
                animationSpec = tween(420, easing = FastOutSlowInEasing)
            ),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xF0121723),
                border = BorderStroke(1.dp, PrismColors.AccentBlue.copy(alpha = 0.35f)),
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
                        color = PrismColors.AccentBlue.copy(alpha = 0.14f),
                        border = BorderStroke(0.75.dp, PrismColors.AccentBlue.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = if (isTestMode) "PREVIEW • SCREEN TIME LOCK" else "SCREEN TIME LIMIT REACHED",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = PrismColors.AccentBlue,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Phone Paused",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrismColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = buildString {
                            if (usedMinutesToday > 0 && limitMinutesToday > 0) {
                                append("Today's phone usage: ${usedMinutesToday}m / ${limitMinutesToday}m. ")
                            }
                            append("Access resumes automatically at $resumeClock (${breakMinutes}m break), or extend with your PIN.")
                        },
                        fontSize = 13.sp,
                        color = PrismColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 19.sp
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = String.format("%02d:%02d", mins, secs),
                        fontSize = 42.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrismColors.TextPrimary
                    )
                    Text(
                        text = "REMAINING BREAK TIME",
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
                                    contentColor = Color.White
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
                            Text("Extend Time with 10-Digit PIN", fontSize = 12.sp, color = PrismColors.AccentBlue)
                        }
                    }
                }
            }
        }
    }
}
