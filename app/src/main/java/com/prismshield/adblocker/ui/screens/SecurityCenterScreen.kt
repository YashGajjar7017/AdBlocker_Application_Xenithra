package com.prismshield.adblocker.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.prismshield.adblocker.data.AppScanResult
import com.prismshield.adblocker.data.ThreatSeverity
import com.prismshield.adblocker.ui.MainViewModel
import com.prismshield.adblocker.ui.components.GlassyPrismCard
import com.prismshield.adblocker.ui.components.PrismBadge
import com.prismshield.adblocker.ui.theme.PrismColors

@Composable
fun SecurityCenterScreen(viewModel: MainViewModel) {
    var selectedSection by remember { mutableIntStateOf(0) }
    val sections = listOf("Firewall", "Malware Scan", "Screen Time")

    Column(modifier = Modifier.fillMaxSize()) {
        // Apple-style 3-segment header control
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0x16FFFFFF))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            sections.forEachIndexed { idx, label ->
                val active = selectedSection == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) PrismColors.AccentBlue.copy(alpha = 0.24f) else Color.Transparent)
                        .clickable { selectedSection = idx }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (active) PrismColors.AccentBlue else PrismColors.TextSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        when (selectedSection) {
            0 -> FirewallSection(viewModel)
            1 -> MalwareScanSection(viewModel)
            else -> ScreenTimeSection(viewModel)
        }
    }
}

@Composable
private fun FirewallSection(viewModel: MainViewModel) {
    val repo = viewModel.repository
    val fw = repo.firewallEngine
    val fwConfig by fw.config.collectAsState()
    val appRules by fw.appRules.collectAsState()
    val currentNet by fw.currentNetwork.collectAsState()
    val firewallApps by viewModel.firewallApps.collectAsState()
    var search by remember { mutableStateOf("") }

    val rulesByPkg = remember(appRules) { appRules.associateBy { it.packageName } }
    val filteredApps = remember(firewallApps, search, rulesByPkg) {
        val list = if (search.isBlank()) firewallApps
        else firewallApps.filter {
            it.appName.contains(search, ignoreCase = true) ||
                it.packageName.contains(search, ignoreCase = true)
        }
        list.sortedByDescending { rulesByPkg[it.packageName] != null }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            GlassyPrismCard(highlighted = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = PrismColors.WarningAmber)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Network & App Firewall", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = PrismColors.TextPrimary)
                            Text("Active Network: ${currentNet.label} • ${appRules.size} app rules", fontSize = 11.5.sp, color = PrismColors.TextSecondary)
                        }
                    }
                    PrismBadge(text = currentNet.label.uppercase(), accent = PrismColors.AccentBlue)
                }

                Spacer(modifier = Modifier.height(10.dp))

                FirewallToggleRow(
                    title = "Strict Lockdown Mode",
                    subtitle = "Block all internet domains except your explicit Whitelist",
                    checked = fwConfig.lockdownMode,
                    onCheckedChange = { fw.setConfig(lockdownMode = it) }
                )
                Spacer(modifier = Modifier.height(6.dp))
                FirewallToggleRow(
                    title = "Block High-Risk TLDs",
                    subtitle = "Blocks .zip, .mov, .tk, .gq, .ml, .cf, .ga phishing domains",
                    checked = fwConfig.blockRiskyTlds,
                    onCheckedChange = { fw.setConfig(blockRiskyTlds = it) }
                )
                Spacer(modifier = Modifier.height(6.dp))
                FirewallToggleRow(
                    title = "Dynamic DNS / C2 Guard",
                    subtitle = "Blocks common dynamic DNS endpoints (duckdns, no-ip, ddns)",
                    checked = fwConfig.blockDynamicDnsC2,
                    onCheckedChange = { fw.setConfig(blockDynamicDnsC2 = it) }
                )
            }
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search apps to block Wi-Fi / Cellular...", fontSize = 12.5.sp, color = PrismColors.TextMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = PrismColors.AccentBlue) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PrismColors.AccentBlue,
                    unfocusedBorderColor = Color(0x28FFFFFF),
                    focusedTextColor = PrismColors.TextPrimary,
                    unfocusedTextColor = PrismColors.TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        items(filteredApps.take(60), key = { it.packageName }) { app ->
            val rule = rulesByPkg[app.packageName]
            val blockWifi = rule?.blockWifi == true
            val blockCell = rule?.blockCellular == true
            val blockAll = rule?.blockAll == true

            GlassyPrismCard(
                cornerRadius = 16.dp,
                highlighted = blockWifi || blockCell || blockAll,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(app.appName, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(app.packageName, fontSize = 10.sp, color = PrismColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FwMiniChip("Wi-Fi", blockWifi) {
                            fw.upsertAppRule(app.packageName, app.appName, app.uid, !blockWifi, blockCell, blockAll && !blockWifi)
                        }
                        FwMiniChip("Data", blockCell) {
                            fw.upsertAppRule(app.packageName, app.appName, app.uid, blockWifi, !blockCell, blockAll && !blockCell)
                        }
                        FwMiniChip("All", blockAll, danger = true) {
                            val nextAll = !blockAll
                            fw.upsertAppRule(app.packageName, app.appName, app.uid, nextAll, nextAll, nextAll)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FwMiniChip(
    label: String,
    blocked: Boolean,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    val activeColor = if (danger) PrismColors.DangerRed else PrismColors.WarningAmber
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (blocked) activeColor.copy(alpha = 0.22f) else Color(0x14FFFFFF),
        border = BorderStroke(0.75.dp, if (blocked) activeColor else Color(0x24FFFFFF))
    ) {
        Text(
            text = if (blocked) "✕ $label" else label,
            fontSize = 10.sp,
            fontWeight = if (blocked) FontWeight.Bold else FontWeight.Medium,
            color = if (blocked) activeColor else PrismColors.TextSecondary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun FirewallToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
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
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = PrismColors.TextPrimary)
            Text(subtitle, fontSize = 11.sp, color = PrismColors.TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = PrismColors.AccentBlue
            )
        )
    }
}

@Composable
private fun MalwareScanSection(viewModel: MainViewModel) {
    val context = LocalContext.current
    val scanSummary by viewModel.scanSummary.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val progressText by viewModel.scanProgressText.collectAsState()
    var showCleanApps by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            GlassyPrismCard(highlighted = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = PrismColors.AccentBlue)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Phone Malware & Spyware Scanner", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = PrismColors.TextPrimary)
                        Text("Inspects installed APKs for stalkerware, OTP stealers, hidden apps & sideloads", fontSize = 11.5.sp, color = PrismColors.TextSecondary)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = { viewModel.startMalwareScan() },
                    enabled = !isScanning,
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrismColors.AccentBlue,
                        contentColor = Color.White
                    )
                ) {
                    Text(if (isScanning) "Scanning Device..." else "Run Deep Device Malware Scan", fontWeight = FontWeight.SemiBold)
                }

                if (isScanning) {
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp)),
                        color = PrismColors.AccentBlue
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(progressText, fontSize = 11.sp, color = PrismColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        scanSummary?.let { summary ->
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ScanStatTile(Modifier.weight(1f), "Threats", "${summary.criticalCount}", PrismColors.DangerRed)
                    ScanStatTile(Modifier.weight(1f), "Suspicious", "${summary.suspiciousCount}", PrismColors.WarningAmber)
                    ScanStatTile(Modifier.weight(1f), "Clean", "${summary.cleanCount}", PrismColors.SuccessGreen)
                }
            }

            val flagged = summary.results.filter {
                it.severity == ThreatSeverity.CRITICAL || it.severity == ThreatSeverity.SUSPICIOUS || it.severity == ThreatSeverity.LOW_WARNING
            }
            val displayed = if (showCleanApps) summary.results else flagged

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (showCleanApps) "All Scanned Apps (${displayed.size})" else "Flagged & Review Apps (${flagged.size})",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PrismColors.TextPrimary
                    )
                    Text(
                        text = if (showCleanApps) "Show Flagged Only" else "Show All (${summary.totalScanned})",
                        fontSize = 12.sp,
                        color = PrismColors.AccentBlue,
                        modifier = Modifier.clickable { showCleanApps = !showCleanApps }
                    )
                }
            }

            if (displayed.isEmpty()) {
                item {
                    GlassyPrismCard {
                        Text("No Malware or Suspicious Apps Detected", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.SuccessGreen)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Scanned ${summary.totalScanned} installed apps in ${summary.scanDurationMs} ms.", fontSize = 12.sp, color = PrismColors.TextSecondary)
                    }
                }
            } else {
                items(displayed.take(60), key = { it.packageName }) { res ->
                    ScanResultCard(
                        res = res,
                        onBlockFirewall = {
                            viewModel.repository.firewallEngine.blockAppCompletely(res.packageName, res.appName, res.uid)
                            viewModel.showBanner("Blocked ${res.appName} in Firewall")
                        },
                        onUninstall = {
                            val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:${res.packageName}"))
                            runCatching { context.startActivity(intent) }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ScanStatTile(modifier: Modifier, label: String, value: String, accent: Color) {
    GlassyPrismCard(modifier = modifier, cornerRadius = 16.dp, contentPadding = PaddingValues(12.dp)) {
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = accent)
        Text(label, fontSize = 11.sp, color = PrismColors.TextSecondary)
    }
}

@Composable
private fun ScanResultCard(
    res: AppScanResult,
    onBlockFirewall: () -> Unit,
    onUninstall: () -> Unit
) {
    val accent = when (res.severity) {
        ThreatSeverity.CRITICAL -> PrismColors.DangerRed
        ThreatSeverity.SUSPICIOUS -> PrismColors.WarningAmber
        ThreatSeverity.LOW_WARNING -> PrismColors.AccentBlue
        ThreatSeverity.CLEAN -> PrismColors.SuccessGreen
    }

    GlassyPrismCard(cornerRadius = 16.dp, contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(res.appName, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${res.packageName} • ${res.installerLabel}", fontSize = 10.sp, color = PrismColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            PrismBadge(text = "${res.severity.label} (${res.riskScore})", accent = accent)
        }

        if (res.findings.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            res.findings.forEach { reason ->
                Text("• $reason", fontSize = 11.5.sp, color = PrismColors.TextSecondary)
            }
        }

        if (res.severity != ThreatSeverity.CLEAN) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onBlockFirewall, modifier = Modifier.weight(1f)) {
                    Text("Block Firewall", fontSize = 11.sp, color = PrismColors.WarningAmber)
                }
                if (!res.isSystemApp) {
                    OutlinedButton(onClick = onUninstall, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = PrismColors.DangerRed, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Uninstall", fontSize = 11.sp, color = PrismColors.DangerRed)
                    }
                }
            }
        }
    }
}

@Composable
private fun ScreenTimeSection(viewModel: MainViewModel) {
    val repo = viewModel.repository
    val enabled by repo.screenTimeEnabled.collectAsState()
    val limitMin by repo.screenTimeLimitMinutes.collectAsState()
    val breakMin by repo.screenTimeBreakMinutes.collectAsState()
    val usedSec by repo.screenTimeUsedSeconds.collectAsState()

    var customLimitInput by remember(limitMin) { mutableStateOf(limitMin.toString()) }
    var customBreakInput by remember(breakMin) { mutableStateOf(breakMin.toString()) }

    val limitSec = (limitMin * 60).coerceAtLeast(1)
    val usedRatio = (usedSec.toFloat() / limitSec.toFloat()).coerceIn(0f, 1f)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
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
                            Text("Screen Time Blackhole Lock", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = PrismColors.TextPrimary)
                            Text("Drops icons into empty wallpaper & blackhole vortex until break ends", fontSize = 11.sp, color = PrismColors.TextSecondary)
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

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Used: ${usedSec / 60}m ${usedSec % 60}s / ${limitMin}m",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PrismColors.TextPrimary
                    )
                    Text(
                        text = "Break: ${breakMin}m",
                        fontSize = 12.5.sp,
                        color = PrismColors.AccentBlue
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { usedRatio },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(6.dp)),
                    color = PrismColors.AccentBlue,
                    trackColor = Color(0x22FFFFFF)
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Test Blackhole Animation Button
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
                    Text("Test Blackhole Animation", fontWeight = FontWeight.SemiBold)
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = {
                        repo.resetScreenTimeUsageAndLock()
                        viewModel.showBanner("Screen time usage reset to 0m")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reset Active Timer", fontSize = 12.sp, color = PrismColors.TextSecondary)
                }
            }
        }

        // Custom Screen Time Limit Config
        item {
            GlassyPrismCard {
                Text("Custom Screen Time Limit (Minutes)", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(15, 30, 45, 60, 90, 120).forEach { mins ->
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
                                viewModel.showBanner("Screen limit set to ${it}m")
                            }
                        }
                    ) { Text("Set") }
                }
            }
        }

        // Custom Break / Continue After Time Config
        item {
            GlassyPrismCard {
                Text("Continue After Break Time (Minutes)", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(5, 10, 15, 30, 60).forEach { mins ->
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
                                viewModel.showBanner("Break duration set to ${it}m")
                            }
                        }
                    ) { Text("Set") }
                }
            }
        }
    }
}
