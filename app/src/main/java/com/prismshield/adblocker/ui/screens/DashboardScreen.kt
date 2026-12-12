package com.prismshield.adblocker.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismshield.adblocker.data.BuiltInBlocklists
import com.prismshield.adblocker.data.DailyMotivationEngine
import com.prismshield.adblocker.data.FocusTreeGameEngine
import com.prismshield.adblocker.data.RuleCategory
import com.prismshield.adblocker.data.ShieldLevel
import com.prismshield.adblocker.ui.MainViewModel
import com.prismshield.adblocker.ui.components.AnimatedPrismShieldOrb
import com.prismshield.adblocker.ui.components.GlassyPrismCard
import com.prismshield.adblocker.ui.components.PrismBadge
import com.prismshield.adblocker.ui.components.SparklineBars
import com.prismshield.adblocker.ui.theme.PrismColors

@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    onToggleVpn: () -> Unit,
    onOpenScreenTime: () -> Unit,
    onOpenBulkDomains: () -> Unit,
    onOpenServices: () -> Unit = {},
    onOpenSidebar: () -> Unit = {},
    onEmergencyStop: () -> Unit = {},
    onOpenFocusTree: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    val repo = viewModel.repository
    val isVpnRunning by repo.isVpnRunning.collectAsState()
    val isPaused by repo.isProtectionPaused.collectAsState()
    val shieldLevel by repo.shieldLevel.collectAsState()
    val enabledCategories by repo.enabledCategories.collectAsState()
    val customRules by repo.customRules.collectAsState()
    val stats by repo.stats.collectAsState()
    val selectedDns by repo.selectedDnsProvider.collectAsState()
    val useDoh by repo.useDoh.collectAsState()
    val blockYtShorts by repo.blockYtShorts.collectAsState()
    val blockYtVideos by repo.blockYtVideos.collectAsState()
    val autoSkipYtAds by repo.autoSkipYtAds.collectAsState()
    val hasPin by repo.hasYtPin.collectAsState()
    val pinLockEnabled by repo.shieldPinLockEnabled.collectAsState()
    val bundled500kEnabled by repo.bundled500kEnabled.collectAsState()
    val bundled500kCount by repo.bundled500kCount.collectAsState()
    val adsDomainListCount by repo.adsDomainListCount.collectAsState()
    val serviceTelemetry by repo.serviceMonitor.telemetry.collectAsState()
    val serviceRules by repo.serviceMonitor.serviceRules.collectAsState()
    val powerProfile by repo.powerTelemetry.profile.collectAsState()
    val focusPoints by repo.focusPoints.collectAsState()
    val unusedMinutesToday by repo.unusedMinutesToday.collectAsState()
    val todayTreeStage by repo.todayTreeStage.collectAsState()
    val todayTreeGrowth by repo.todayTreeGrowthFraction.collectAsState()
    val equippedSpeciesId by repo.equippedSpeciesId.collectAsState()
    val equippedAtmosphereId by repo.equippedAtmosphereId.collectAsState()
    val equippedCompanionId by repo.equippedCompanionId.collectAsState()
    val fertilizerActive by repo.fertilizerActiveToday.collectAsState()
    val savedMotivationAnswer by repo.dailyMotivationAnswer.collectAsState()

    val todayPrompt = remember { DailyMotivationEngine.todayPrompt() }
    var editingMotivation by remember { mutableStateOf(false) }
    var motivationDraft by remember(savedMotivationAnswer) { mutableStateOf(savedMotivationAnswer) }
    val equippedSpecies = FocusTreeGameEngine.storeCatalog.firstOrNull { it.id == equippedSpeciesId }
        ?: FocusTreeGameEngine.storeCatalog.first()

    val isPinLocked = hasPin && pinLockEnabled
    val totalRuleCount = repo.blockEngine.getTotalActiveBuiltinCount() +
        customRules.count { it.enabled } +
        serviceRules.size

    val blockRate = if (stats.totalQueries > 0) {
        ((stats.blockedCount * 100f) / stats.totalQueries).coerceIn(0f, 100f)
    } else 0f

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Clean Daily-Use Header with Sidebar Drawer Trigger
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        onClick = onOpenSidebar,
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0x18FFFFFF),
                        border = BorderStroke(0.75.dp, Color(0x22FFFFFF)),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.Menu,
                                contentDescription = "All Services Sidebar",
                                tint = PrismColors.TextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "PrismShield",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrismColors.TextPrimary
                        )
                        Text(
                            text = if (isVpnRunning) {
                                "Active • ${if (useDoh) "Encrypted DoH" else selectedDns.name}"
                            } else {
                                "Network & Privacy Shield"
                            },
                            fontSize = 11.5.sp,
                            color = PrismColors.TextSecondary
                        )
                    }
                }
                PrismBadge(
                    text = "${formatCompact(totalRuleCount.toLong())} Rules",
                    accent = PrismColors.AccentBlue
                )
            }
        }

        // Daily Rotating Motivation Question Banner (changes every day)
        item {
            GlassyPrismCard(highlighted = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = PrismColors.AccentOrchid,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        PrismBadge(
                            text = "DAILY QUESTION • ${todayPrompt.category.uppercase()}",
                            accent = PrismColors.AccentOrchid
                        )
                    }
                    TextButton(
                        onClick = { editingMotivation = !editingMotivation },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = when {
                                editingMotivation -> "Close"
                                savedMotivationAnswer.isNotBlank() -> "Edit Answer"
                                else -> "Reflect"
                            },
                            fontSize = 11.sp,
                            color = PrismColors.AccentTeal
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = todayPrompt.question,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrismColors.TextPrimary,
                    lineHeight = 20.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (savedMotivationAnswer.isNotBlank()) {
                        "Your note: \"$savedMotivationAnswer\""
                    } else {
                        todayPrompt.nudge
                    },
                    fontSize = 11.5.sp,
                    color = if (savedMotivationAnswer.isNotBlank()) PrismColors.AccentTeal else PrismColors.TextSecondary
                )
                if (editingMotivation) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = motivationDraft,
                        onValueChange = { motivationDraft = it },
                        placeholder = { Text("Write a quick answer for today...", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = {
                            viewModel.saveDailyMotivationAnswer(motivationDraft)
                            editingMotivation = false
                        },
                        modifier = Modifier.align(Alignment.End),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text("Save Reflection", fontSize = 11.5.sp)
                    }
                }
            }
        }

        // Focus Tree Idle-Growth Game + 5h+ Store Preview Card
        item {
            GlassyPrismCard(
                onClick = { onOpenFocusTree(0) },
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedFocusTreeCanvas(
                        stage = todayTreeStage,
                        growthFraction = todayTreeGrowth,
                        speciesItem = equippedSpecies,
                        atmosphereId = equippedAtmosphereId,
                        companionId = equippedCompanionId,
                        fertilizerActive = fertilizerActive,
                        modifier = Modifier
                            .size(86.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = todayTreeStage.title,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = PrismColors.TextPrimary
                            )
                            PrismBadge(
                                text = "$focusPoints pts",
                                accent = PrismColors.WarningAmber
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        val unusedH = unusedMinutesToday / 60
                        val unusedM = unusedMinutesToday % 60
                        Text(
                            text = if (unusedMinutesToday >= FocusTreeGameEngine.UNUSED_REWARD_THRESHOLD_MINUTES) {
                                "${unusedH}h ${unusedM}m unused today • 5h+ store bonus unlocked!"
                            } else {
                                "${unusedH}h ${unusedM}m / 5h 00m unused today to earn +100 pts"
                            },
                            fontSize = 11.sp,
                            color = PrismColors.TextSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            QuickPillButton(
                                icon = Icons.Rounded.Park,
                                label = "My Tree",
                                accent = PrismColors.AccentTeal,
                                onClick = { onOpenFocusTree(0) }
                            )
                            QuickPillButton(
                                icon = Icons.Rounded.ShoppingBag,
                                label = "Store",
                                accent = PrismColors.WarningAmber,
                                onClick = { onOpenFocusTree(2) }
                            )
                        }
                    }
                }
            }
        }

        // Hero Shield Status Card + Explicit Activate/Deactivate Controls
        item {
            GlassyPrismCard(
                highlighted = isVpnRunning && !isPaused,
                contentPadding = PaddingValues(vertical = 18.dp, horizontal = 16.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AnimatedPrismShieldOrb(
                        isActive = isVpnRunning,
                        isPaused = isPaused,
                        blockedToday = stats.blockedToday,
                        isPinLocked = isPinLocked,
                        onToggle = onToggleVpn
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Explicit Activate / Deactivate Primary Action Button
                    Button(
                        onClick = onToggleVpn,
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isVpnRunning) Color(0x28FF453A) else PrismColors.AccentBlue,
                            contentColor = if (isVpnRunning) PrismColors.DangerRed else Color.White
                        )
                    ) {
                        if (isVpnRunning && isPinLocked) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = when {
                                isVpnRunning && isPinLocked -> "Deactivate Shield (PIN Required)"
                                isVpnRunning -> "Deactivate Shield"
                                else -> "Activate Background Shield"
                            },
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isVpnRunning) {
                            QuickPillButton(
                                icon = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                label = if (isPaused) "Resume" else "Pause",
                                accent = if (isPaused) PrismColors.SuccessGreen else PrismColors.WarningAmber,
                                onClick = { viewModel.togglePause() }
                            )
                        }
                        QuickPillButton(
                            icon = Icons.Rounded.Timer,
                            label = "Screen Time",
                            accent = PrismColors.AccentBlue,
                            onClick = onOpenScreenTime
                        )
                        QuickPillButton(
                            icon = Icons.Rounded.EditNote,
                            label = "Lists",
                            accent = PrismColors.AccentTeal,
                            onClick = onOpenBulkDomains
                        )
                        QuickPillButton(
                            icon = Icons.Rounded.PowerSettingsNew,
                            label = "Emergency",
                            accent = PrismColors.DangerRed,
                            onClick = onEmergencyStop
                        )
                    }
                }
            }
        }

        // App Power & Amps Profile Card (Live BatteryManager Telemetry)
        item {
            GlassyPrismCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.BatteryChargingFull,
                            contentDescription = null,
                            tint = PrismColors.SuccessGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Power & Amps Profile",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PrismColors.TextPrimary
                        )
                    }
                    PrismBadge(
                        text = "${powerProfile.batteryPercent}% • ${String.format("%.1f°C", powerProfile.batteryTempC)}",
                        accent = if (powerProfile.isCharging) PrismColors.SuccessGreen else PrismColors.AccentBlue
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PowerMetricBox(
                        modifier = Modifier.weight(1f),
                        label = "App Draw (Amps)",
                        value = String.format("%.3f A", powerProfile.appEstimatedAmps),
                        sub = "${powerProfile.appEstimatedMa.toInt()} mA"
                    )
                    PowerMetricBox(
                        modifier = Modifier.weight(1f),
                        label = "App Power",
                        value = String.format("%.2f W", powerProfile.appEstimatedWatts),
                        sub = String.format("%.2f V", powerProfile.batteryVoltageVolts)
                    )
                    PowerMetricBox(
                        modifier = Modifier.weight(1f),
                        label = "Device Draw",
                        value = String.format("%.2f A", powerProfile.deviceCurrentAmps),
                        sub = String.format("%.1f W", powerProfile.devicePowerWatts)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PowerMetricBox(
                        modifier = Modifier.weight(1f),
                        label = "Total Used (Phone)",
                        value = String.format("%.1f mAh", powerProfile.totalDeviceConsumedMah),
                        sub = "${powerProfile.sessionPercentUsed}% drop • ${String.format("%.2f Wh", powerProfile.totalDeviceConsumedWh)}"
                    )
                    PowerMetricBox(
                        modifier = Modifier.weight(1f),
                        label = "Total Used (App)",
                        value = String.format("%.2f mAh", powerProfile.totalAppConsumedMah),
                        sub = if (powerProfile.remainingChargeMah > 0.0) {
                            "${powerProfile.remainingChargeMah.toInt()} mAh left"
                        } else {
                            String.format("%.3f Wh", powerProfile.totalAppConsumedWh)
                        }
                    )
                }
            }
        }

        // YouTube Focus Guard (Toggleable Shorts + Toggleable All YouTube)
        item {
            GlassyPrismCard(highlighted = blockYtVideos || blockYtShorts) {
                Text(
                    text = "YouTube Focus Guard",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PrismColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(10.dp))

                // Toggleable YouTube Shorts Blocker (with Accessibility Guard for YouTube app)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x12FFFFFF))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text("Block YouTube Shorts", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = PrismColors.TextPrimary)
                        Text(
                            if (blockYtShorts) "ON • Blocks Shorts in YouTube app & browsers"
                            else "Toggle ON to auto-exit YouTube Shorts",
                            fontSize = 11.sp,
                            color = if (blockYtShorts) PrismColors.SuccessGreen else PrismColors.TextSecondary
                        )
                    }
                    Switch(
                        checked = blockYtShorts,
                        onCheckedChange = { viewModel.onYtShortsToggleRequested() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = PrismColors.SuccessGreen
                        )
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Toggleable Full YouTube Blocker
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x10FFFFFF))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text("Block YouTube (All Videos & App)", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = PrismColors.TextPrimary)
                        Text(
                            if (blockYtVideos) "ON • Blocks all YouTube domains (10-digit PIN to disable)"
                            else "Toggle ON to stop YouTube completely (10-digit PIN lock)",
                            fontSize = 11.sp,
                            color = if (blockYtVideos) PrismColors.AccentBlue else PrismColors.TextSecondary
                        )
                    }
                    Switch(
                        checked = blockYtVideos,
                        onCheckedChange = { viewModel.onYtVideoToggleRequested() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = PrismColors.AccentBlue
                        )
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Auto-Skip In-App YouTube Ads (Accessibility Guard)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x10FFFFFF))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text("Auto-Skip YouTube Video Ads", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = PrismColors.TextPrimary)
                        Text(
                            if (autoSkipYtAds) "ON • Auto-taps Skip Ad inside official YouTube app"
                            else "Toggle ON to auto-skip YouTube ads via Accessibility",
                            fontSize = 11.sp,
                            color = if (autoSkipYtAds) PrismColors.SuccessGreen else PrismColors.TextSecondary
                        )
                    }
                    Switch(
                        checked = autoSkipYtAds,
                        onCheckedChange = { repo.setAutoSkipYtAds(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = PrismColors.SuccessGreen
                        )
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val braveIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://m.youtube.com")).apply {
                                setPackage("com.brave.browser")
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            val opened = runCatching {
                                context.startActivity(braveIntent)
                                true
                            }.getOrDefault(false)
                            if (!opened) {
                                val fallback = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=com.brave.browser"))
                                runCatching { context.startActivity(fallback) }
                                viewModel.showBanner("Install Brave to stream YouTube with 0 video ads")
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrismColors.WarningAmber.copy(alpha = 0.22f),
                            contentColor = PrismColors.WarningAmber
                        )
                    ) {
                        Text("Ad-Free YT in Brave", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Accessibility Guard", fontSize = 11.sp, color = PrismColors.AccentBlue, maxLines = 1)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Note: Google's YouTube app serves video ads over the same encrypted googlevideo.com video stream, so DNS alone cannot strip them — enable Accessibility Guard above to auto-skip or open YouTube in Brave for 100% ad-free playback.",
                    fontSize = 10.5.sp,
                    color = PrismColors.TextMuted,
                    lineHeight = 14.5.sp
                )
            }
        }

        // System-Wide Brave/Chrome Popup, Redirect & Adblock Tip
        item {
            GlassyPrismCard {
                Text("System-Wide Browser Protection", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Blocks popup, redirect & ad domains across Brave, Chrome & all apps. For maximum blocking in Chrome/Brave, turn OFF \"Use Secure DNS\" in browser settings and set Android Private DNS to Off.",
                    fontSize = 11.5.sp,
                    color = PrismColors.TextSecondary,
                    lineHeight = 16.sp
                )
            }
        }

        // Always-On Network Lists & Microservice Card
        item {
            GlassyPrismCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text("AdsDomainList (All Networks)", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextPrimary)
                        Text("${String.format("%,d", adsDomainListCount)} domains permanently active across Wi-Fi & Cellular", fontSize = 11.sp, color = PrismColors.TextSecondary)
                    }
                    PrismBadge(text = "ALWAYS ON", accent = PrismColors.SuccessGreen)
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text("650K+ Mega Ad-List Dump", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextPrimary)
                        Text(
                            if (bundled500kCount > 0) "${String.format("%,d", bundled500kCount)} EasyList/AdGuard/HaGeZi domains"
                            else "Loading bundled ad lists...",
                            fontSize = 11.sp,
                            color = PrismColors.TextSecondary
                        )
                    }
                    Switch(
                        checked = bundled500kEnabled,
                        onCheckedChange = { repo.setBundled500kEnabled(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = PrismColors.AccentBlue
                        )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x12FFFFFF))
                        .clickable { onOpenServices() }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text("Traffic Microservice Monitor", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = PrismColors.TextPrimary)
                        Text("${serviceRules.size} service rules • ${serviceTelemetry.totalInspected} inspected", fontSize = 11.sp, color = PrismColors.TextSecondary)
                    }
                    PrismBadge(
                        text = if (serviceTelemetry.blockAllServices) "BLOCK ALL" else "MANAGE",
                        accent = if (serviceTelemetry.blockAllServices) PrismColors.DangerRed else PrismColors.AccentBlue
                    )
                }
            }
        }

        // 2x2 Clean Metrics Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatGlassTile(
                    modifier = Modifier.weight(1f),
                    label = "Total Blocked",
                    value = formatCompact(stats.blockedCount),
                    accent = PrismColors.AccentBlue,
                    icon = Icons.Rounded.Shield
                )
                StatGlassTile(
                    modifier = Modifier.weight(1f),
                    label = "Data Saved",
                    value = formatBytes(stats.estimatedBytesSaved),
                    accent = PrismColors.SuccessGreen,
                    icon = Icons.Rounded.Speed
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatGlassTile(
                    modifier = Modifier.weight(1f),
                    label = "Block Rate",
                    value = String.format("%.1f%%", blockRate),
                    accent = PrismColors.WarningAmber,
                    icon = Icons.Rounded.Security
                )
                StatGlassTile(
                    modifier = Modifier.weight(1f),
                    label = "Cache Hits",
                    value = formatCompact(stats.cachedCount),
                    accent = PrismColors.IndigoAccent,
                    icon = Icons.Rounded.CheckCircle
                )
            }
        }

        // 24h Activity Card
        item {
            GlassyPrismCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("24-Hour Blocked Activity", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextPrimary)
                    Text("${stats.totalQueries} queries", fontSize = 12.sp, color = PrismColors.AccentBlue)
                }
                Spacer(modifier = Modifier.height(10.dp))
                SparklineBars(buckets = stats.hourlyBuckets)
            }
        }

        // Shield Intensity Selector
        item {
            GlassyPrismCard {
                Text("Protection Intensity", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                Text(shieldLevel.subtitle, fontSize = 12.sp, color = PrismColors.TextSecondary)
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShieldLevel.entries.forEach { level ->
                        val selected = level == shieldLevel
                        val chipShape = RoundedCornerShape(12.dp)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(chipShape)
                                .background(
                                    if (selected) PrismColors.AccentBlue.copy(alpha = 0.22f)
                                    else Color(0x12FFFFFF),
                                    chipShape
                                )
                                .clickable { viewModel.setShieldLevel(level) }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = level.label,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) PrismColors.AccentBlue else PrismColors.TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Category Shield Packs
        item {
            Text(
                text = "Network Filter Categories",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = PrismColors.TextPrimary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        val builtinCategories = RuleCategory.entries.filter { it != RuleCategory.CUSTOM }
        items(builtinCategories.size) { index ->
            val category = builtinCategories[index]
            val enabled = enabledCategories.contains(category)
            val count = BuiltInBlocklists.getBuiltInDomainsFor(category).size
            GlassyPrismCard(
                highlighted = enabled,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(category.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextPrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("$count", fontSize = 11.sp, color = PrismColors.AccentBlue)
                        }
                        Text(
                            text = category.description,
                            fontSize = 11.5.sp,
                            color = PrismColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { viewModel.toggleCategory(category, it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = PrismColors.AccentBlue
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun PowerMetricBox(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x12FFFFFF))
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Text(label, fontSize = 10.sp, color = PrismColors.TextSecondary, maxLines = 1)
        Spacer(modifier = Modifier.height(2.dp))
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = PrismColors.TextPrimary)
        Text(sub, fontSize = 10.sp, color = PrismColors.AccentBlue)
    }
}

@Composable
private fun StatGlassTile(
    label: String,
    value: String,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    GlassyPrismCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = PrismColors.TextPrimary)
                Spacer(modifier = Modifier.height(2.dp))
                Text(label, fontSize = 11.sp, color = PrismColors.TextSecondary)
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun QuickPillButton(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = PrismColors.TextPrimary)
        }
    }
}

private fun formatCompact(n: Long): String = when {
    n >= 1_000_000 -> String.format("%.1fM", n / 1_000_000.0)
    n >= 1_000 -> String.format("%.1fK", n / 1_000.0)
    else -> n.toString()
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    bytes < 1024L * 1024L * 1024L -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
    else -> String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
}
