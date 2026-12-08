package com.prismshield.adblocker.ui.screens

import android.app.admin.DevicePolicyManager
import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismshield.adblocker.data.AppOriginCategory
import com.prismshield.adblocker.data.ManagedAppItem
import com.prismshield.adblocker.data.PrivilegeBackend
import com.prismshield.adblocker.data.RootSystemManager
import com.prismshield.adblocker.data.RunningProcessItem
import com.prismshield.adblocker.data.ScreenTimeMonitor
import com.prismshield.adblocker.data.ShizukuBridge
import com.prismshield.adblocker.ui.MainViewModel
import com.prismshield.adblocker.ui.components.GlassyPrismCard
import com.prismshield.adblocker.ui.components.PrismBadge
import com.prismshield.adblocker.ui.theme.PrismColors
import com.prismshield.adblocker.vpn.PrismDeviceAdminReceiver

private enum class AppManagerFilter(val label: String) {
    ALL("All Apps"),
    GOOGLE("Google Apps"),
    SYSTEM("System & OEM"),
    USER("User Apps"),
    REMOVED("Removed / Disabled")
}

@Composable
fun SystemAdminScreen(
    viewModel: MainViewModel,
    initialSubtab: Int = 0
) {
    val context = LocalContext.current
    val isRooted by viewModel.isRooted.collectAsState()
    val rootDiag by viewModel.rootDiagnostics.collectAsState()
    val shizukuStatus by viewModel.shizukuStatus.collectAsState()
    val inbuiltAdbStatus by viewModel.inbuiltAdbStatus.collectAsState()
    val activeBackend by viewModel.privilegeBackend.collectAsState()
    val isLoading by viewModel.isLoadingSystem.collectAsState()

    var subtab by remember { mutableIntStateOf(initialSubtab.coerceIn(0, 2)) } // 0=App Manager, 1=Google & System Remover, 2=Processes
    LaunchedEffect(initialSubtab) {
        subtab = initialSubtab.coerceIn(0, 2)
    }

    var showAdbDialog by remember { mutableStateOf(false) }

    val hasDeviceAdmin = remember(subtab) { ScreenTimeMonitor.isDeviceAdminActive(context) }
    val isDeviceOwner = remember(subtab) { RootSystemManager.isDeviceOwner(context) }
    val isPrivileged = activeBackend != PrivilegeBackend.NONE ||
        isRooted == true ||
        (shizukuStatus.isBinderAlive && shizukuStatus.hasPermission) ||
        inbuiltAdbStatus.connected ||
        isDeviceOwner

    Column(modifier = Modifier.fillMaxSize()) {
        // Header Status Card: Root + Shizuku + Inbuilt ADB + Device Admin
        GlassyPrismCard(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            cornerRadius = 18.dp,
            highlighted = isPrivileged || hasDeviceAdmin,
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
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("System, Root & ADB", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = PrismColors.TextPrimary)
                            PrismBadge(
                                text = activeBackend.label.uppercase(),
                                accent = if (isPrivileged) PrismColors.SuccessGreen else PrismColors.WarningAmber
                            )
                        }
                        Text(
                            text = when {
                                isRooted == true -> rootDiag.managerDetail
                                shizukuStatus.isBinderAlive -> shizukuStatus.detail
                                inbuiltAdbStatus.connected -> inbuiltAdbStatus.detail
                                else -> "Use Root (su), Shizuku (no root!), or Inbuilt Local ADB to remove Google & system apps"
                            },
                            fontSize = 10.5.sp,
                            color = PrismColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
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
                        modifier = Modifier
                            .size(22.dp)
                            .clickable { viewModel.refreshSystemAdminAndRoot() }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Direct Multi-Backend Activation Strip
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1. Root (su)
                BackendPill(
                    label = if (isRooted == true) "ROOT: ACTIVE" else "REQUEST ROOT (su)",
                    icon = Icons.Rounded.Security,
                    accent = if (isRooted == true) PrismColors.SuccessGreen else PrismColors.WarningAmber,
                    onClick = { viewModel.requestRootAccessExplicitly() }
                )

                // 2. Shizuku (Wireless Debugging UID 2000 on-device, NO ROOT NEEDED!)
                BackendPill(
                    label = when {
                        shizukuStatus.isBinderAlive && shizukuStatus.hasPermission -> "SHIZUKU: ACTIVE"
                        shizukuStatus.isBinderAlive -> "GRANT SHIZUKU"
                        shizukuStatus.isInstalled -> "OPEN SHIZUKU"
                        else -> "GET SHIZUKU (NO ROOT)"
                    },
                    icon = Icons.Rounded.Bolt,
                    accent = if (shizukuStatus.isBinderAlive && shizukuStatus.hasPermission) PrismColors.SuccessGreen else PrismColors.AccentBlue,
                    onClick = {
                        when {
                            shizukuStatus.isBinderAlive -> viewModel.requestShizukuAccess()
                            shizukuStatus.isInstalled -> {
                                val launch = context.packageManager.getLaunchIntentForPackage(ShizukuBridge.SHIZUKU_PACKAGE)
                                if (launch != null) {
                                    runCatching { context.startActivity(launch) }
                                }
                            }
                            else -> {
                                val market = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=${ShizukuBridge.SHIZUKU_PACKAGE}"))
                                runCatching { context.startActivity(market) }
                            }
                        }
                    }
                )

                // 3. Inbuilt ADB TCP Client + Interactive Shell
                BackendPill(
                    label = if (inbuiltAdbStatus.connected) "INBUILT ADB: ON" else "INBUILT ADB",
                    icon = Icons.Rounded.Terminal,
                    accent = if (inbuiltAdbStatus.connected) PrismColors.SuccessGreen else PrismColors.IndigoAccent,
                    onClick = { showAdbDialog = true }
                )

                // 4. Device Admin
                BackendPill(
                    label = when {
                        isDeviceOwner -> "DEVICE OWNER"
                        hasDeviceAdmin -> "ADMIN: ON"
                        else -> "ENABLE ADMIN"
                    },
                    icon = Icons.Rounded.AdminPanelSettings,
                    accent = if (isDeviceOwner || hasDeviceAdmin) PrismColors.SuccessGreen else PrismColors.TextSecondary,
                    onClick = {
                        val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, PrismDeviceAdminReceiver.getComponentName(context))
                            putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Grants Device Admin for screen lock & tamper guard.")
                        }
                        runCatching { context.startActivity(intent) }
                    }
                )
            }
        }

        // 3-Segment Control: App Manager | System Remover | Processes
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0x16FFFFFF))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                0 to "App Manager",
                1 to "System Remover",
                2 to "Processes"
            ).forEach { (idx, label) ->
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
                        fontSize = 11.5.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (active) PrismColors.AccentBlue else PrismColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        when (subtab) {
            0 -> AppManagerStorageView(
                viewModel = viewModel,
                isPrivileged = isPrivileged,
                isRooted = isRooted == true,
                defaultSystemOnly = false,
                onOpenAdbTools = { showAdbDialog = true }
            )
            1 -> AppManagerStorageView(
                viewModel = viewModel,
                isPrivileged = isPrivileged,
                isRooted = isRooted == true,
                defaultSystemOnly = true,
                onOpenAdbTools = { showAdbDialog = true }
            )
            else -> RunningProcessesList(viewModel, isPrivileged)
        }
    }

    if (showAdbDialog) {
        InbuiltAdbToolsDialog(
            viewModel = viewModel,
            onDismiss = { showAdbDialog = false }
        )
    }
}

@Composable
private fun BackendPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

@Composable
private fun InbuiltAdbToolsDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val adbStatus by viewModel.inbuiltAdbStatus.collectAsState()
    val consoleOut by viewModel.adbConsoleOutput.collectAsState()
    var host by remember { mutableStateOf(adbStatus.host) }
    var portInput by remember { mutableStateOf(adbStatus.port.toString()) }
    var customCmd by remember { mutableStateOf("pm list packages -s | head -n 20") }

    val deviceOwnerCmd = "adb shell dpm set-device-owner com.prismshield.adblocker/.vpn.PrismDeviceAdminReceiver"

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PrismColors.ElevatedSurface,
        titleContentColor = PrismColors.TextPrimary,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Terminal, contentDescription = null, tint = PrismColors.AccentBlue)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Inbuilt Local ADB & Tools", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    adbStatus.detail,
                    fontSize = 11.5.sp,
                    color = if (adbStatus.connected) PrismColors.SuccessGreen else PrismColors.WarningAmber
                )
                Text(
                    "No Root? Use Shizuku (Wireless Debugging on-device) OR connect Inbuilt ADB to localhost (after 'adb tcpip 5555' or Wireless Debugging port).",
                    fontSize = 11.sp,
                    color = PrismColors.TextSecondary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = host,
                        onValueChange = { host = it },
                        label = { Text("Host", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                    OutlinedTextField(
                        value = portInput,
                        onValueChange = { portInput = it.filter { c -> c.isDigit() }.take(5) },
                        label = { Text("Port", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val p = portInput.toIntOrNull() ?: 5555
                            viewModel.connectInbuiltAdb(host, p)
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = PrismColors.AccentBlue)
                    ) {
                        Text("Connect Local ADB", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Dev Options", fontSize = 11.5.sp)
                    }
                }

                OutlinedTextField(
                    value = customCmd,
                    onValueChange = { customCmd = it },
                    label = { Text("ADB / Root / Shizuku Shell Command", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { viewModel.runInbuiltShellCommand(customCmd) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = PrismColors.IndigoAccent)
                ) {
                    Text("Run Shell Command", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                if (consoleOut.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0A0D14))
                            .padding(8.dp)
                    ) {
                        Text(
                            text = consoleOut,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = Color(0xFFDCE3F0)
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(deviceOwnerCmd))
                        viewModel.showBanner("Copied Device Owner setup command")
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Copy Device Owner Command (Hide Any App)", fontSize = 10.5.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun AppManagerStorageView(
    viewModel: MainViewModel,
    isPrivileged: Boolean,
    isRooted: Boolean,
    defaultSystemOnly: Boolean,
    onOpenAdbTools: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val apps by viewModel.managedApps.collectAsState()
    val storage by viewModel.deviceStorageSummary.collectAsState()

    var query by remember { mutableStateOf("") }
    var filter by remember(defaultSystemOnly) {
        mutableStateOf(if (defaultSystemOnly) AppManagerFilter.GOOGLE else AppManagerFilter.ALL)
    }
    var sortBySize by remember { mutableStateOf(true) }
    var selectedPackages by remember { mutableStateOf(setOf<String>()) }
    var batchMode by remember { mutableStateOf(false) }

    var confirmRemoveApp by remember { mutableStateOf<ManagedAppItem?>(null) }
    var confirmClearDataApp by remember { mutableStateOf<ManagedAppItem?>(null) }
    var confirmBatchRemove by remember { mutableStateOf(false) }

    val filtered = remember(apps, query, filter, sortBySize, defaultSystemOnly) {
        val list = apps.filter { item ->
            val matchesFilter = when (filter) {
                AppManagerFilter.ALL -> !defaultSystemOnly || item.isSystemApp
                AppManagerFilter.GOOGLE -> item.category == AppOriginCategory.GOOGLE
                AppManagerFilter.SYSTEM -> item.category == AppOriginCategory.SYSTEM || item.category == AppOriginCategory.CORE_OS
                AppManagerFilter.USER -> item.category == AppOriginCategory.USER
                AppManagerFilter.REMOVED -> !item.isInstalledForUser || !item.isEnabled
            }
            val matchesQuery = query.isBlank() ||
                item.appName.contains(query, ignoreCase = true) ||
                item.packageName.contains(query, ignoreCase = true)
            matchesFilter && matchesQuery
        }.distinctBy { it.packageName }

        if (sortBySize) list.sortedByDescending { it.totalBytes }
        else list.sortedBy { it.appName.lowercase() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Device & App Storage Overview Card
        item {
            GlassyPrismCard(cornerRadius = 16.dp, contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.SdStorage, contentDescription = null, tint = PrismColors.AccentBlue, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Phone & App Storage", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextPrimary)
                    }
                    PrismBadge(
                        text = if (storage.hasStorageStatsAccess) "EXACT DATA/CACHE" else if (isRooted) "ROOT DATA SIZES" else "APK + LIB SIZE",
                        accent = if (storage.hasStorageStatsAccess || isRooted) PrismColors.SuccessGreen else PrismColors.WarningAmber
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                val usedRatio = if (storage.totalDeviceBytes > 0L) {
                    (storage.usedDeviceBytes.toFloat() / storage.totalDeviceBytes.toFloat()).coerceIn(0f, 1f)
                } else 0f

                LinearProgressIndicator(
                    progress = { usedRatio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(6.dp)),
                    color = if (usedRatio > 0.88f) PrismColors.DangerRed else PrismColors.AccentBlue,
                    trackColor = Color(0x20FFFFFF)
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Used ${RootSystemManager.formatStorageSize(storage.usedDeviceBytes)} / ${RootSystemManager.formatStorageSize(storage.totalDeviceBytes)}",
                        fontSize = 11.sp,
                        color = PrismColors.TextSecondary
                    )
                    Text(
                        text = "${RootSystemManager.formatStorageSize(storage.freeDeviceBytes)} Free",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PrismColors.SuccessGreen
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "${storage.appCount} packages • Apps total ${RootSystemManager.formatStorageSize(storage.totalAppsBytes)} • Cache ${RootSystemManager.formatStorageSize(storage.totalCacheBytes)}",
                    fontSize = 11.sp,
                    color = PrismColors.AccentBlue
                )

                if (!storage.hasStorageStatsAccess) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            "Grant Usage Access for Exact Per-App Data & Cache Sizes",
                            fontSize = 11.sp,
                            color = PrismColors.AccentBlue
                        )
                    }
                }
            }
        }

        // Batch Multi-Select Bar
        item {
            GlassyPrismCard(cornerRadius = 14.dp, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable {
                            batchMode = !batchMode
                            if (!batchMode) selectedPackages = emptySet()
                        }
                    ) {
                        Icon(
                            if (batchMode) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                            contentDescription = "Batch Select",
                            tint = PrismColors.AccentBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (batchMode) "Selected ${selectedPackages.size} apps" else "Multi-Select Batch Remover",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PrismColors.TextPrimary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (batchMode && selectedPackages.isNotEmpty()) {
                            AppMiniActionChip("Remove (${selectedPackages.size})", PrismColors.DangerRed) {
                                if (isPrivileged) {
                                    confirmBatchRemove = true
                                } else {
                                    val cmd = RootSystemManager.buildPcAdbBatchCommand(selectedPackages.toList())
                                    clipboard.setText(AnnotatedString(cmd))
                                    viewModel.showBanner("Copied ADB batch command for ${selectedPackages.size} apps")
                                }
                            }
                            AppMiniActionChip("Copy Script", PrismColors.WarningAmber) {
                                val script = RootSystemManager.buildPcAdbBatchCommand(selectedPackages.toList())
                                clipboard.setText(AnnotatedString(script))
                                viewModel.showBanner("Copied batch ADB/Shell script (${selectedPackages.size} apps)")
                            }
                        } else if (!isPrivileged) {
                            AppMiniActionChip("Setup Shizuku / ADB", PrismColors.AccentBlue, onClick = onOpenAdbTools)
                        }
                    }
                }
            }
        }

        // Search + Filter Chips + Sort Switch
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = {
                    Text(
                        if (defaultSystemOnly) "Search Google, OEM bloat (youtube, chrome, bixby)..."
                        else "Search all apps by name or package...",
                        fontSize = 12.sp,
                        color = PrismColors.TextMuted
                    )
                },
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

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppManagerFilter.entries.forEach { tab ->
                    FilterChip(
                        selected = filter == tab,
                        onClick = { filter = tab },
                        label = { Text(tab.label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrismColors.AccentBlue.copy(alpha = 0.22f),
                            selectedLabelColor = PrismColors.AccentBlue
                        )
                    )
                }
                FilterChip(
                    selected = sortBySize,
                    onClick = { sortBySize = !sortBySize },
                    label = { Text(if (sortBySize) "Sort: Largest" else "Sort: Name", fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PrismColors.SuccessGreen.copy(alpha = 0.2f),
                        selectedLabelColor = PrismColors.SuccessGreen
                    )
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                GlassyPrismCard {
                    Text("No matching apps found", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextPrimary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Try switching filter chips above or tap Refresh.", fontSize = 11.5.sp, color = PrismColors.TextSecondary)
                }
            }
        } else {
            val safeList = filtered.take(100)
            items(safeList, key = { it.packageName }) { app ->
                val isSelected = selectedPackages.contains(app.packageName)
                ManagedAppCard(
                    app = app,
                    isPrivileged = isPrivileged,
                    batchMode = batchMode,
                    isSelected = isSelected,
                    onToggleSelect = {
                        selectedPackages = if (isSelected) selectedPackages - app.packageName
                        else selectedPackages + app.packageName
                    },
                    onOpenInfo = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.packageName}"))
                        runCatching { context.startActivity(intent) }
                    },
                    onForceStop = { viewModel.forceStopProcess(app.packageName) },
                    onClearCache = { viewModel.clearAppCache(app.packageName, app.appName) },
                    onClearData = { confirmClearDataApp = app },
                    onToggleEnabled = { viewModel.toggleSystemAppEnabled(app.packageName, !app.isEnabled) },
                    onRemove = {
                        if (!app.isSystemApp && !isPrivileged) {
                            val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}"))
                            runCatching { context.startActivity(intent) }
                        } else if (isPrivileged) {
                            confirmRemoveApp = app
                        } else {
                            val cmd = "adb shell pm uninstall --user 0 ${app.packageName}"
                            clipboard.setText(AnnotatedString(cmd))
                            viewModel.showBanner("Enable Shizuku or Inbuilt ADB (ADB command copied)")
                            onOpenAdbTools()
                        }
                    },
                    onRestore = { viewModel.restoreSystemApp(app.packageName) },
                    onCopyAdb = {
                        val cmd = "adb shell pm uninstall --user 0 ${app.packageName}"
                        clipboard.setText(AnnotatedString(cmd))
                        viewModel.showBanner("Copied: $cmd")
                    }
                )
            }
        }
    }

    confirmRemoveApp?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmRemoveApp = null },
            containerColor = PrismColors.ElevatedSurface,
            titleContentColor = PrismColors.TextPrimary,
            title = {
                Text(
                    if (target.isCoreOsProtected) "Warning: Core OS Package" else "Remove ${target.appName}?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    if (target.isCoreOsProtected) {
                        "${target.packageName} is marked CORE OS. Removing critical Android system components can cause crashes or bootloops. Only proceed if certain."
                    } else {
                        "Removes ${target.packageName} (${RootSystemManager.formatStorageSize(target.totalBytes)}) for User 0 using active privileges. You can restore system apps anytime from Removed / Disabled."
                    },
                    fontSize = 13.sp,
                    color = PrismColors.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.uninstallSystemApp(target.packageName)
                        confirmRemoveApp = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrismColors.DangerRed,
                        contentColor = Color.White
                    )
                ) {
                    Text("Remove Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemoveApp = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (confirmBatchRemove && selectedPackages.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { confirmBatchRemove = false },
            containerColor = PrismColors.ElevatedSurface,
            titleContentColor = PrismColors.TextPrimary,
            title = { Text("Remove ${selectedPackages.size} Selected Apps?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Will execute pm uninstall --user 0 (or disable) on ${selectedPackages.size} apps via active Root / Shizuku / Inbuilt ADB backend.",
                    fontSize = 13.sp,
                    color = PrismColors.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val list = selectedPackages.toList()
                        confirmBatchRemove = false
                        batchMode = false
                        selectedPackages = emptySet()
                        viewModel.batchUninstallApps(list)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrismColors.DangerRed, contentColor = Color.White)
                ) {
                    Text("Remove All (${selectedPackages.size})")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmBatchRemove = false }) { Text("Cancel") }
            }
        )
    }

    confirmClearDataApp?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmClearDataApp = null },
            containerColor = PrismColors.ElevatedSurface,
            titleContentColor = PrismColors.TextPrimary,
            title = { Text("Clear App Data: ${target.appName}", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Deletes local accounts, settings, and databases (${RootSystemManager.formatStorageSize(target.dataBytes)}) for ${target.packageName}.",
                    fontSize = 13.sp,
                    color = PrismColors.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAppData(target.packageName, target.appName)
                        confirmClearDataApp = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrismColors.WarningAmber,
                        contentColor = Color.Black
                    )
                ) {
                    Text("Clear Data")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearDataApp = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ManagedAppCard(
    app: ManagedAppItem,
    isPrivileged: Boolean,
    batchMode: Boolean,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onOpenInfo: () -> Unit,
    onForceStop: () -> Unit,
    onClearCache: () -> Unit,
    onClearData: () -> Unit,
    onToggleEnabled: () -> Unit,
    onRemove: () -> Unit,
    onRestore: () -> Unit,
    onCopyAdb: () -> Unit
) {
    val categoryColor = when (app.category) {
        AppOriginCategory.GOOGLE -> PrismColors.WarningAmber
        AppOriginCategory.SYSTEM -> PrismColors.AccentBlue
        AppOriginCategory.CORE_OS -> PrismColors.DangerRed
        AppOriginCategory.USER -> PrismColors.SuccessGreen
    }

    GlassyPrismCard(
        cornerRadius = 16.dp,
        highlighted = isSelected,
        contentPadding = PaddingValues(14.dp),
        onClick = if (batchMode) onToggleSelect else null
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (batchMode) {
                Icon(
                    if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                    contentDescription = "Select",
                    tint = if (isSelected) PrismColors.AccentBlue else PrismColors.TextSecondary,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = app.appName,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PrismColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    PrismBadge(text = app.category.label.uppercase(), accent = categoryColor)
                }
                Text(
                    text = app.packageName + if (app.versionName.isNotBlank()) " • v${app.versionName}" else "",
                    fontSize = 10.sp,
                    color = PrismColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = RootSystemManager.formatStorageSize(app.totalBytes),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrismColors.AccentBlue
                )
                Text(
                    text = when {
                        !app.isInstalledForUser -> "REMOVED"
                        !app.isEnabled -> "DISABLED"
                        else -> "UID ${app.uid}"
                    },
                    fontSize = 9.5.sp,
                    color = if (!app.isInstalledForUser || !app.isEnabled) PrismColors.WarningAmber else PrismColors.TextMuted
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Storage Breakdown: App + Data + Cache
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0x12FFFFFF))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("App: ${RootSystemManager.formatStorageSize(app.appBytes)}", fontSize = 10.5.sp, color = PrismColors.TextSecondary)
            Text("Data: ${RootSystemManager.formatStorageSize(app.dataBytes)}", fontSize = 10.5.sp, color = PrismColors.TextSecondary)
            Text("Cache: ${RootSystemManager.formatStorageSize(app.cacheBytes)}", fontSize = 10.5.sp, color = PrismColors.AccentBlue)
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Quick Actions Row
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!app.isInstalledForUser) {
                AppMiniActionChip("Restore App", PrismColors.SuccessGreen, onClick = onRestore)
                AppMiniActionChip("App Info", PrismColors.AccentBlue, onClick = onOpenInfo)
            } else {
                if (isPrivileged) {
                    AppMiniActionChip("Clear Cache", PrismColors.AccentBlue, onClick = onClearCache)
                    AppMiniActionChip("Clear Data", PrismColors.WarningAmber, onClick = onClearData)
                    AppMiniActionChip(
                        if (app.isEnabled) "Disable" else "Enable",
                        if (app.isEnabled) PrismColors.WarningAmber else PrismColors.SuccessGreen,
                        onClick = onToggleEnabled
                    )
                    AppMiniActionChip("Stop", PrismColors.TextSecondary, onClick = onForceStop)
                    AppMiniActionChip("Remove", PrismColors.DangerRed, onClick = onRemove)
                } else {
                    AppMiniActionChip("App Info / Clear", PrismColors.AccentBlue, onClick = onOpenInfo)
                    if (!app.isSystemApp) {
                        AppMiniActionChip("Uninstall", PrismColors.DangerRed, onClick = onRemove)
                    } else {
                        AppMiniActionChip("Copy ADB Remove", PrismColors.WarningAmber, onClick = onCopyAdb)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppMiniActionChip(
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.45f))
    ) {
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = accent,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun RunningProcessesList(viewModel: MainViewModel, isPrivileged: Boolean) {
    val context = LocalContext.current
    val processes by viewModel.runningProcesses.collectAsState()
    var query by remember { mutableStateOf("") }

    val filtered = remember(processes, query) {
        val list = if (query.isBlank()) processes
        else processes.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.pid.toString().contains(query) ||
                it.user.contains(query, ignoreCase = true)
        }
        list.distinctBy { "${it.pid}-${it.name}" }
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
                isPrivileged = isPrivileged,
                onKill = { viewModel.killProcess(proc.pid, proc.name) },
                onForceStopOrAppInfo = {
                    val pkg = proc.name.substringBefore(':')
                    if (isPrivileged) {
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
    isPrivileged: Boolean,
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
                if (isPrivileged) {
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
                        Text(if (isPrivileged) "Stop" else "App Info", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.WarningAmber)
                    }
                }
            }
        }
    }
}
