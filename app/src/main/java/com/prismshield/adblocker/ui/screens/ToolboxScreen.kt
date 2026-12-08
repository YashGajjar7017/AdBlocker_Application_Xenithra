package com.prismshield.adblocker.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismshield.adblocker.data.DnsProvider
import com.prismshield.adblocker.ui.MainViewModel
import com.prismshield.adblocker.ui.components.GlassyPrismCard
import com.prismshield.adblocker.ui.components.PrismBadge
import com.prismshield.adblocker.ui.theme.PrismColors

@Composable
fun ToolboxScreen(viewModel: MainViewModel) {
    val repo = viewModel.repository
    val context = LocalContext.current

    val selectedDns by repo.selectedDnsProvider.collectAsState()
    val customDnsIp by repo.customDnsIp.collectAsState()
    val useCustomDns by repo.useCustomDns.collectAsState()
    val useDoh by repo.useDoh.collectAsState()
    val autoStart by repo.autoStartOnBoot.collectAsState()
    val stats by repo.stats.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()
    val diagnosticResult by viewModel.diagnosticResult.collectAsState()
    val powerProfile by repo.powerTelemetry.profile.collectAsState()
    val hasPin by repo.hasYtPin.collectAsState()
    val pinLockEnabled by repo.shieldPinLockEnabled.collectAsState()

    var testDomainInput by remember { mutableStateOf("") }
    var customDnsInput by remember(customDnsIp) { mutableStateOf(customDnsIp) }
    var appSearch by remember { mutableStateOf("") }
    var showAppList by remember { mutableStateOf(false) }

    val isBatteryIgnored = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val pm = context.getSystemService(PowerManager::class.java)
            pm?.isIgnoringBatteryOptimizations(context.packageName) == true
        } else true
    }

    val topBlocked = remember(stats.topBlockedDomains) {
        stats.topBlockedDomains.entries.sortedByDescending { it.value }.take(8)
    }
    val maxTopCount = (topBlocked.firstOrNull()?.value ?: 1).coerceAtLeast(1)

    val filteredApps = remember(installedApps, appSearch) {
        if (appSearch.isBlank()) installedApps
        else installedApps.filter {
            it.appName.contains(appSearch, ignoreCase = true) ||
                it.packageName.contains(appSearch, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "App Profile & Settings",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = PrismColors.TextPrimary
            )
            Text(
                text = "Power & Amps Draw, 10-Digit Security PIN, DNS, Split Tunnel & Diagnostics",
                fontSize = 12.sp,
                color = PrismColors.TextSecondary
            )
        }

        // 0. Detailed App Power & Amps Profile
        item {
            GlassyPrismCard(highlighted = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, tint = PrismColors.SuccessGreen)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("App Power & Amps Consumption", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextPrimary)
                    }
                    PrismBadge(
                        text = if (powerProfile.isCharging) "CHARGING" else "${powerProfile.batteryPercent}%",
                        accent = PrismColors.SuccessGreen
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "App Draw: ${String.format("%.3f A", powerProfile.appEstimatedAmps)} (${powerProfile.appEstimatedMa.toInt()} mA) • ${String.format("%.3f W", powerProfile.appEstimatedWatts)}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PrismColors.AccentBlue
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Device Total: ${String.format("%.2f A", powerProfile.deviceCurrentAmps)} (${powerProfile.deviceCurrentMa.toInt()} mA) • ${String.format("%.2f W", powerProfile.devicePowerWatts)} @ ${String.format("%.2f V", powerProfile.batteryVoltageVolts)} • ${String.format("%.1f°C", powerProfile.batteryTempC)}",
                    fontSize = 11.5.sp,
                    color = PrismColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Total Battery Used: ${String.format("%.1f mAh", powerProfile.totalDeviceConsumedMah)} (${String.format("%.2f Wh", powerProfile.totalDeviceConsumedWh)}) • Session Drop: ${powerProfile.sessionPercentUsed}%",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = PrismColors.SuccessGreen
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "App Total Used: ${String.format("%.2f mAh", powerProfile.totalAppConsumedMah)} (${String.format("%.3f Wh", powerProfile.totalAppConsumedWh)})" +
                        if (powerProfile.remainingChargeMah > 0.0) " • Remaining: ${powerProfile.remainingChargeMah.toInt()} mAh" else "",
                    fontSize = 11.5.sp,
                    color = PrismColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Process CPU Time: ${String.format("%.1f s", powerProfile.appCpuSeconds)}",
                        fontSize = 11.sp,
                        color = PrismColors.TextMuted
                    )
                    Text(
                        text = "Reset Totals",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PrismColors.AccentBlue,
                        modifier = Modifier.clickable { repo.powerTelemetry.resetSessionTotals() }
                    )
                }
            }
        }

        // 1. Domain & URL Diagnostic Tester
        item {
            GlassyPrismCard(highlighted = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.BugReport, contentDescription = null, tint = PrismColors.PrismCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Domain & URL Shield Tester", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = PrismColors.TextPrimary)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = testDomainInput,
                        onValueChange = { testDomainInput = it },
                        placeholder = { Text("pagead2.googlesyndication.com", fontSize = 12.sp, color = PrismColors.TextMuted) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrismColors.PrismCyan,
                            unfocusedBorderColor = Color(0x33FFFFFF),
                            focusedTextColor = PrismColors.TextPrimary,
                            unfocusedTextColor = PrismColors.TextPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { viewModel.runDiagnostic(testDomainInput) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrismColors.PrismCyan,
                            contentColor = PrismColors.VoidBlack
                        )
                    ) {
                        Text("Test", fontWeight = FontWeight.Bold)
                    }
                }
                diagnosticResult?.let { (target, res) ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x18FFFFFF))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(target, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrismColors.TextPrimary)
                            Text(res.reason, fontSize = 11.sp, color = PrismColors.TextSecondary)
                        }
                        PrismBadge(
                            text = when {
                                res.isBlocked -> "BLOCKED"
                                res.isWhitelisted -> "WHITELISTED"
                                else -> "ALLOWED"
                            },
                            accent = if (res.isBlocked) PrismColors.PrismCoral else PrismColors.PrismEmerald
                        )
                    }
                }
            }
        }

        // 2. Upstream DNS & Encrypted DoH
        item {
            GlassyPrismCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Dns, contentDescription = null, tint = PrismColors.PrismViolet)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Encrypted DNS-over-HTTPS (DoH)", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = PrismColors.TextPrimary)
                            Text("Encrypts allowed DNS queries against ISP snooping", fontSize = 11.sp, color = PrismColors.TextSecondary)
                        }
                    }
                    Switch(
                        checked = useDoh,
                        onCheckedChange = { viewModel.setUseDoh(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PrismColors.VoidBlack,
                            checkedTrackColor = PrismColors.PrismCyan
                        )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                DnsProvider.PRESETS.forEach { provider ->
                    val selected = !useCustomDns && selectedDns.id == provider.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { viewModel.selectDnsProvider(provider) }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { viewModel.selectDnsProvider(provider) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = PrismColors.PrismCyan,
                                unselectedColor = PrismColors.TextMuted
                            )
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(provider.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextPrimary)
                            Text("${provider.ipv4} • ${provider.tagline}", fontSize = 11.sp, color = PrismColors.TextSecondary)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customDnsInput,
                        onValueChange = { customDnsInput = it },
                        label = { Text("Custom DNS IPv4", fontSize = 12.sp) },
                        placeholder = { Text("e.g. 94.140.14.15", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { viewModel.setCustomDns(customDnsInput, customDnsInput.isNotBlank()) }
                    ) {
                        Text(if (useCustomDns) "Active" else "Use IP", color = PrismColors.PrismCyan)
                    }
                }
            }
        }

        // 2b. 10-Digit Security PIN Lock Settings (Main Shield + YouTube)
        item {
            GlassyPrismCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text("10-Digit Security PIN Lock", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextPrimary)
                        Text(
                            if (hasPin) "Protects Shield Deactivate, Pause & YouTube Video Blocker"
                            else "Set a 10-digit PIN to prevent turning off Shield protection",
                            fontSize = 11.sp,
                            color = PrismColors.TextSecondary
                        )
                    }
                    OutlinedButton(onClick = { viewModel.openChangeYtPinDialog() }) {
                        Text(if (hasPin) "Change PIN" else "Set PIN", color = PrismColors.AccentBlue, fontSize = 11.sp)
                    }
                }
                if (hasPin) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Require PIN to Deactivate/Pause Shield", fontSize = 12.5.sp, color = PrismColors.TextSecondary)
                        Switch(
                            checked = pinLockEnabled,
                            onCheckedChange = { repo.setShieldPinLockEnabled(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = PrismColors.AccentBlue
                            )
                        )
                    }
                }
            }
        }

        // 3. Background Reliability (Auto-Start & Battery Optimization)
        item {
            GlassyPrismCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, tint = PrismColors.PrismEmerald)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Auto-Start on Device Boot", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = PrismColors.TextPrimary)
                            Text("Restores background VPN shield automatically", fontSize = 11.sp, color = PrismColors.TextSecondary)
                        }
                    }
                    Switch(
                        checked = autoStart,
                        onCheckedChange = { viewModel.setAutoStartOnBoot(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PrismColors.VoidBlack,
                            checkedTrackColor = PrismColors.PrismCyan
                        )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            runCatching { context.startActivity(intent) }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0x16FFFFFF),
                    border = BorderStroke(1.dp, Color(0x28FFFFFF))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, tint = PrismColors.PrismAmber)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("Unrestricted Background Battery", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextPrimary)
                                Text(
                                    if (isBatteryIgnored) "Exemption granted — stays alive 24/7"
                                    else "Tap to prevent Android from sleeping the shield",
                                    fontSize = 11.sp,
                                    color = PrismColors.TextSecondary
                                )
                            }
                        }
                        PrismBadge(
                            text = if (isBatteryIgnored) "OPTIMAL" else "ENABLE",
                            accent = if (isBatteryIgnored) PrismColors.PrismEmerald else PrismColors.PrismAmber
                        )
                    }
                }
            }
        }

        // 4. App-by-App Split Tunneling
        item {
            GlassyPrismCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showAppList = !showAppList },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Apps, contentDescription = null, tint = PrismColors.PrismMagenta)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("App Split Tunneling (Bypass VPN)", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = PrismColors.TextPrimary)
                            Text("${installedApps.count { it.isBypassed }} apps excluded • Tap to expand", fontSize = 11.sp, color = PrismColors.TextSecondary)
                        }
                    }
                    PrismBadge(
                        text = if (showAppList) "HIDE" else "MANAGE",
                        accent = PrismColors.PrismMagenta
                    )
                }

                if (showAppList) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = appSearch,
                        onValueChange = { appSearch = it },
                        placeholder = { Text("Search installed apps...", fontSize = 12.sp, color = PrismColors.TextMuted) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (showAppList) {
            items(filteredApps.take(40), key = { it.packageName }) { app ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x14FFFFFF))
                        .clickable { viewModel.toggleAppBypass(app.packageName) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(app.appName, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextPrimary)
                        Text(app.packageName, fontSize = 10.sp, color = PrismColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Checkbox(
                        checked = app.isBypassed,
                        onCheckedChange = { viewModel.toggleAppBypass(app.packageName) },
                        colors = CheckboxDefaults.colors(
                            checkedColor = PrismColors.PrismMagenta,
                            checkmarkColor = Color.White
                        )
                    )
                }
            }
        }

        // 5. Top Blocked Domains Leaderboard
        item {
            GlassyPrismCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Leaderboard, contentDescription = null, tint = PrismColors.PrismCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Top Blocked Ad & Tracker Domains", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = PrismColors.TextPrimary)
                    }
                    Icon(
                        Icons.Rounded.RestartAlt,
                        contentDescription = "Reset Stats",
                        tint = PrismColors.TextMuted,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable {
                                repo.resetStats()
                                viewModel.showBanner("Statistics reset")
                            }
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (topBlocked.isEmpty()) {
                    Text(
                        text = "No blocked domains recorded yet.",
                        fontSize = 12.sp,
                        color = PrismColors.TextSecondary
                    )
                } else {
                    topBlocked.forEach { (domain, count) ->
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = domain,
                                    fontSize = 12.sp,
                                    color = PrismColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "$count",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PrismColors.PrismCyan
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            LinearProgressIndicator(
                                progress = { count.toFloat() / maxTopCount.toFloat() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = PrismColors.PrismViolet,
                                trackColor = Color(0x1FFFFFFF)
                            )
                        }
                    }
                }
            }
        }
    }
}
