package com.prismshield.adblocker.ui.screens

import android.app.admin.DevicePolicyManager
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismshield.adblocker.data.RunningProcessItem
import com.prismshield.adblocker.data.ScreenTimeMonitor
import com.prismshield.adblocker.data.SystemAppItem
import com.prismshield.adblocker.ui.MainViewModel
import com.prismshield.adblocker.ui.components.GlassyPrismCard
import com.prismshield.adblocker.ui.components.PrismBadge
import com.prismshield.adblocker.ui.theme.PrismColors
import com.prismshield.adblocker.vpn.PrismDeviceAdminReceiver

@Composable
fun SystemAdminScreen(
    viewModel: MainViewModel,
    initialSubtab: Int = 0
) {
    val context = LocalContext.current
    val isRooted by viewModel.isRooted.collectAsState()
    val isLoading by viewModel.isLoadingSystem.collectAsState()
    var subtab by remember { mutableIntStateOf(initialSubtab) } // 0 = Processes, 1 = System App Remover
    LaunchedEffect(initialSubtab) {
        subtab = initialSubtab
    }
    val hasDeviceAdmin = remember(subtab) { ScreenTimeMonitor.isDeviceAdminActive(context) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header Status Card: Root + Device Admin
        GlassyPrismCard(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            cornerRadius = 18.dp,
            highlighted = isRooted == true || hasDeviceAdmin,
            contentPadding = PaddingValues(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = PrismColors.AccentBlue)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Root & Device Admin Center", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = PrismColors.TextPrimary)
                        Text(
                            when (isRooted) {
                                true -> "Root (su) Granted • Full Process & System App Control"
                                false -> "Non-Rooted • Device Admin + ADB Removal Commands"
                                null -> "Checking root access..."
                            },
                            fontSize = 11.sp,
                            color = PrismColors.TextSecondary
                        )
                    }
                }
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = "Refresh",
                        tint = PrismColors.AccentBlue,
                        modifier = Modifier.size(20.dp).clickable { viewModel.refreshSystemAdminAndRoot() }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrismBadge(
                    text = if (isRooted == true) "ROOT: ACTIVE" else "ROOT: NOT FOUND",
                    accent = if (isRooted == true) PrismColors.SuccessGreen else PrismColors.WarningAmber
                )
                Surface(
                    onClick = {
                        val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, PrismDeviceAdminReceiver.getComponentName(context))
                            putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Grants Device Admin for screen lock & tamper guard.")
                        }
                        runCatching { context.startActivity(intent) }
                    },
                    shape = RoundedCornerShape(50),
                    color = (if (hasDeviceAdmin) PrismColors.SuccessGreen else PrismColors.AccentBlue).copy(alpha = 0.16f),
                    border = BorderStroke(0.75.dp, if (hasDeviceAdmin) PrismColors.SuccessGreen else PrismColors.AccentBlue)
                ) {
                    Text(
                        text = if (hasDeviceAdmin) "DEVICE ADMIN: ON" else "ENABLE DEVICE ADMIN",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (hasDeviceAdmin) PrismColors.SuccessGreen else PrismColors.AccentBlue,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // Segmented Pill: Running Processes | Inbuilt System App Remover
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0x16FFFFFF))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(0 to "Running Processes", 1 to "Inbuilt App Remover").forEach { (idx, label) ->
                val active = subtab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) PrismColors.AccentBlue.copy(alpha = 0.24f) else Color.Transparent)
                        .clickable { subtab = idx }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (active) PrismColors.AccentBlue else PrismColors.TextSecondary
                    )
                }
            }
        }

        if (subtab == 0) {
            RunningProcessesList(viewModel, isRooted == true)
        } else {
            SystemBloatwareRemoverList(viewModel, isRooted == true)
        }
    }
}

@Composable
private fun RunningProcessesList(viewModel: MainViewModel, isRooted: Boolean) {
    val context = LocalContext.current
    val processes by viewModel.runningProcesses.collectAsState()
    var query by remember { mutableStateOf("") }

    val filtered = remember(processes, query) {
        if (query.isBlank()) processes
        else processes.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.pid.toString().contains(query) ||
                it.user.contains(query, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search PID, package, or process...", fontSize = 12.5.sp, color = PrismColors.TextMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = PrismColors.AccentBlue) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PrismColors.AccentBlue,
                    unfocusedBorderColor = Color(0x28FFFFFF),
                    focusedTextColor = PrismColors.TextPrimary,
                    unfocusedTextColor = PrismColors.TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        items(filtered.take(80), key = { "${it.pid}-${it.name}" }) { proc ->
            ProcessCard(
                proc = proc,
                isRooted = isRooted,
                onKill = { viewModel.killProcess(proc.pid, proc.name) },
                onForceStopOrAppInfo = {
                    val pkg = proc.name.substringBefore(':')
                    if (isRooted) {
                        viewModel.forceStopProcess(pkg)
                    } else {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
                        runCatching { context.startActivity(intent) }
                    }
                }
            )
        }
    }
}

@Composable
private fun ProcessCard(
    proc: RunningProcessItem,
    isRooted: Boolean,
    onKill: () -> Unit,
    onForceStopOrAppInfo: () -> Unit
) {
    GlassyPrismCard(cornerRadius = 16.dp, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Icon(Icons.Rounded.Memory, contentDescription = null, tint = PrismColors.AccentBlue, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(proc.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "PID ${proc.pid} • ${proc.user}" + if (proc.memoryMb > 0f) " • ${String.format("%.1f MB", proc.memoryMb)}" else "",
                        fontSize = 10.5.sp,
                        color = PrismColors.TextSecondary
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (isRooted) {
                    Surface(
                        onClick = onKill,
                        shape = RoundedCornerShape(8.dp),
                        color = PrismColors.DangerRed.copy(alpha = 0.18f),
                        border = BorderStroke(0.75.dp, PrismColors.DangerRed)
                    ) {
                        Text("Kill", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = PrismColors.DangerRed, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                    }
                }
                Surface(
                    onClick = onForceStopOrAppInfo,
                    shape = RoundedCornerShape(8.dp),
                    color = PrismColors.WarningAmber.copy(alpha = 0.16f),
                    border = BorderStroke(0.75.dp, PrismColors.WarningAmber)
                ) {
                    Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.StopCircle, contentDescription = null, tint = PrismColors.WarningAmber, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(if (isRooted) "Stop" else "App Info", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.WarningAmber)
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemBloatwareRemoverList(viewModel: MainViewModel, isRooted: Boolean) {
    val clipboard = LocalClipboardManager.current
    val systemApps by viewModel.systemApps.collectAsState()
    var query by remember { mutableStateOf("") }

    val filtered = remember(systemApps, query) {
        if (query.isBlank()) systemApps
        else systemApps.filter {
            it.appName.contains(query, ignoreCase = true) ||
                it.packageName.contains(query, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search inbuilt system apps & bloatware...", fontSize = 12.5.sp, color = PrismColors.TextMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = PrismColors.AccentBlue) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PrismColors.AccentBlue,
                    unfocusedBorderColor = Color(0x28FFFFFF),
                    focusedTextColor = PrismColors.TextPrimary,
                    unfocusedTextColor = PrismColors.TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        items(filtered.take(80), key = { it.packageName }) { app ->
            SystemAppCard(
                app = app,
                isRooted = isRooted,
                onToggleEnabled = { viewModel.toggleSystemAppEnabled(app.packageName, !app.isEnabled) },
                onRemove = { viewModel.uninstallSystemApp(app.packageName) },
                onRestore = { viewModel.restoreSystemApp(app.packageName) },
                onCopyAdb = {
                    val cmd = "adb shell pm uninstall -k --user 0 ${app.packageName}"
                    clipboard.setText(AnnotatedString(cmd))
                    viewModel.showBanner("Copied: $cmd")
                }
            )
        }
    }
}

@Composable
private fun SystemAppCard(
    app: SystemAppItem,
    isRooted: Boolean,
    onToggleEnabled: () -> Unit,
    onRemove: () -> Unit,
    onRestore: () -> Unit,
    onCopyAdb: () -> Unit
) {
    GlassyPrismCard(cornerRadius = 16.dp, contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(app.appName, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${app.packageName} • ${String.format("%.1f MB", app.apkSizeMb)}", fontSize = 10.5.sp, color = PrismColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (app.isCoreOsProtected) {
                PrismBadge(text = "CORE OS", accent = PrismColors.WarningAmber)
            } else if (!app.isInstalledForUser) {
                PrismBadge(text = "REMOVED", accent = PrismColors.TextMuted)
            } else {
                PrismBadge(
                    text = if (app.isEnabled) "ENABLED" else "DISABLED",
                    accent = if (app.isEnabled) PrismColors.SuccessGreen else PrismColors.WarningAmber
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isRooted) {
                if (app.isInstalledForUser) {
                    OutlinedButton(onClick = onToggleEnabled, modifier = Modifier.weight(1f)) {
                        Text(if (app.isEnabled) "Disable" else "Enable", fontSize = 11.sp)
                    }
                    Button(
                        onClick = onRemove,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrismColors.DangerRed.copy(alpha = 0.22f),
                            contentColor = PrismColors.DangerRed
                        )
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Remove", fontSize = 11.sp)
                    }
                } else {
                    OutlinedButton(onClick = onRestore, modifier = Modifier.fillMaxWidth()) {
                        Text("Restore System App", fontSize = 11.sp, color = PrismColors.SuccessGreen)
                    }
                }
            } else {
                OutlinedButton(onClick = onCopyAdb, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy ADB Remove Command (No Root)", fontSize = 11.sp, color = PrismColors.AccentBlue)
                }
            }
        }
    }
}
