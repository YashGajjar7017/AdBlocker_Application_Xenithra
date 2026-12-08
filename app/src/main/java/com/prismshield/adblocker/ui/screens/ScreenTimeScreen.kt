package com.prismshield.adblocker.ui.screens

import android.app.admin.DevicePolicyManager
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismshield.adblocker.ui.MainViewModel
import com.prismshield.adblocker.ui.components.GlassyPrismCard
import com.prismshield.adblocker.ui.components.PrismBadge
import com.prismshield.adblocker.ui.theme.PrismColors
import com.prismshield.adblocker.vpn.PrismDeviceAdminReceiver

@Composable
fun ScreenTimeScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val repo = viewModel.repository
    val enabled by repo.screenTimeEnabled.collectAsState()
    val limitMin by repo.screenTimeLimitMinutes.collectAsState()
    val breakMin by repo.screenTimeBreakMinutes.collectAsState()
    val usedSec by repo.screenTimeUsedSeconds.collectAsState()
    val bypassUntilMs by repo.screenTimeBypassUntilMs.collectAsState()
    val snapshot by repo.phoneScreenTimeSnapshot.collectAsState()

    var customLimitInput by remember(limitMin) { mutableStateOf(limitMin.toString()) }
    var customBreakInput by remember(breakMin) { mutableStateOf(breakMin.toString()) }

    LaunchedEffect(Unit) {
        viewModel.refreshScreenTimeNow()
    }

    val limitSec = (limitMin * 60).coerceAtLeast(1)
    val usedRatio = (usedSec.toFloat() / limitSec.toFloat()).coerceIn(0f, 1f)
    val usedHours = usedSec / 3600
    val usedMins = (usedSec % 3600) / 60

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Phone Screen Time",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrismColors.TextPrimary
                    )
                    Text(
                        text = if (snapshot.hasUsagePermission) {
                            "Reading total phone usage today"
                        } else {
                            "Session fallback — grant Usage Access for full phone stats"
                        },
                        fontSize = 12.sp,
                        color = PrismColors.TextSecondary
                    )
                }
                PrismBadge(
                    text = if (snapshot.hasUsagePermission) "SYSTEM STATS" else "SESSION MODE",
                    accent = if (snapshot.hasUsagePermission) PrismColors.SuccessGreen else PrismColors.WarningAmber
                )
            }
        }

        // Hero Screen Time & Blackhole Card
        item {
            GlassyPrismCard(highlighted = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Timer, contentDescription = null, tint = PrismColors.AccentBlue)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Auto Blackhole Lockout", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextPrimary)
                            Text("Minimizes open app -> drops home icons -> blackhole vortex -> ${breakMin}m lock", fontSize = 11.sp, color = PrismColors.TextSecondary)
                        }
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { repo.setScreenTimeConfig(enabled = it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = PrismColors.AccentBlue
                        )
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = if (usedHours > 0) "${usedHours}h ${usedMins}m" else "${usedMins}m ${usedSec % 60}s",
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrismColors.TextPrimary
                    )
                    Text(
                        text = "of ${limitMin}m limit • Break ${breakMin}m",
                        fontSize = 12.sp,
                        color = PrismColors.AccentBlue
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { usedRatio },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(6.dp)),
                    color = if (usedRatio >= 0.9f) PrismColors.DangerRed else PrismColors.AccentBlue,
                    trackColor = Color(0x22FFFFFF)
                )

                val bypassRemSec = ((bypassUntilMs - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
                if (bypassRemSec > 0L) {
                    Spacer(modifier = Modifier.height(10.dp))
                    PrismBadge(
                        text = "BYPASS ACTIVE: ${bypassRemSec / 60}m ${bypassRemSec % 60}s LEFT",
                        accent = PrismColors.SuccessGreen
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = { viewModel.triggerBlackholeTest() },
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrismColors.AccentBlue,
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Test Blackhole Animation & Sound", fontWeight = FontWeight.SemiBold)
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.refreshScreenTimeNow() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Refresh", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            repo.resetScreenTimeUsageAndLock()
                            viewModel.showBanner("Timer reset")
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Reset Timer", fontSize = 12.sp, color = PrismColors.TextSecondary)
                    }
                }
            }
        }

        // System Permissions for Full Phone Screen Time Enforcement
        item {
            GlassyPrismCard {
                Text("Phone Enforcement Permissions", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextPrimary)
                Spacer(modifier = Modifier.height(8.dp))

                PermissionActionRow(
                    title = "Usage Access (Total Phone Screen Time)",
                    subtitle = "Reads exact daily foreground usage across all installed apps",
                    granted = snapshot.hasUsagePermission,
                    onClick = {
                        runCatching { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                PermissionActionRow(
                    title = "Display Over Other Apps",
                    subtitle = "Launches Blackhole Lock immediately when background app time finishes",
                    granted = snapshot.hasOverlayPermission,
                    onClick = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                        runCatching { context.startActivity(intent) }
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                PermissionActionRow(
                    title = "Device Admin (Instant Screen Lockout)",
                    subtitle = "Allows locking device screen when time expires",
                    granted = snapshot.hasDeviceAdmin,
                    onClick = {
                        val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, PrismDeviceAdminReceiver.getComponentName(context))
                            putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Enables Screen Time lockout protection.")
                        }
                        runCatching { context.startActivity(intent) }
                    }
                )
            }
        }

        // Custom Daily Limit & Custom Break (5-10+ min)
        item {
            GlassyPrismCard {
                Text("Daily Phone Screen Time Limit (Minutes)", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(15, 30, 45, 60, 90, 120, 180).forEach { mins ->
                        FilterChip(
                            selected = limitMin == mins,
                            onClick = {
                                repo.setScreenTimeConfig(limitMinutes = mins)
                                customLimitInput = mins.toString()
                            },
                            label = { Text("${mins}m") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrismColors.AccentBlue.copy(alpha = 0.22f),
                                selectedLabelColor = PrismColors.AccentBlue
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = customLimitInput,
                        onValueChange = { customLimitInput = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("Custom limit (min)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            customLimitInput.toIntOrNull()?.let {
                                repo.setScreenTimeConfig(limitMinutes = it)
                                viewModel.showBanner("Limit set to ${it}m")
                            }
                        }
                    ) { Text("Set") }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text("Unlock / Break Duration (5–10+ Min)", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(5, 7, 10, 15, 30, 60).forEach { mins ->
                        FilterChip(
                            selected = breakMin == mins,
                            onClick = {
                                repo.setScreenTimeConfig(breakMinutes = mins)
                                customBreakInput = mins.toString()
                            },
                            label = { Text("${mins}m") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrismColors.AccentBlue.copy(alpha = 0.22f),
                                selectedLabelColor = PrismColors.AccentBlue
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = customBreakInput,
                        onValueChange = { customBreakInput = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("Custom break (min)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            customBreakInput.toIntOrNull()?.let {
                                repo.setScreenTimeConfig(breakMinutes = it)
                                viewModel.showBanner("Unlock timer set to ${it}m")
                            }
                        }
                    ) { Text("Set") }
                }
            }
        }

        // Top Used Apps Today
        if (snapshot.topUsedApps.isNotEmpty()) {
            item {
                Text(
                    text = "Phone Usage Breakdown Today",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PrismColors.TextPrimary
                )
            }
            val maxSec = (snapshot.topUsedApps.firstOrNull()?.foregroundSeconds ?: 1L).coerceAtLeast(1L)
            val uniqueTopApps = snapshot.topUsedApps.distinctBy { it.packageName }
            items(uniqueTopApps, key = { it.packageName }) { app ->
                GlassyPrismCard(cornerRadius = 16.dp, contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = app.appName,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PrismColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${app.foregroundSeconds / 60}m ${app.foregroundSeconds % 60}s",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PrismColors.AccentBlue
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (app.foregroundSeconds.toFloat() / maxSec.toFloat()).coerceIn(0.03f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp)),
                        color = PrismColors.AccentBlue,
                        trackColor = Color(0x1FFFFFFF)
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionActionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = Color(0x12FFFFFF),
        border = BorderStroke(0.75.dp, Color(0x22FFFFFF))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextPrimary)
                Text(subtitle, fontSize = 11.sp, color = PrismColors.TextSecondary)
            }
            PrismBadge(
                text = if (granted) "GRANTED" else "GRANT",
                accent = if (granted) PrismColors.SuccessGreen else PrismColors.WarningAmber
            )
        }
    }
}
