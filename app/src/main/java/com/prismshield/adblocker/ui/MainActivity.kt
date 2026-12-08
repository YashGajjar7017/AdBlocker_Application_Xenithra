package com.prismshield.adblocker.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.prismshield.adblocker.ui.components.BlackholeLockOverlay
import com.prismshield.adblocker.ui.components.FloatingPrismNavBar
import com.prismshield.adblocker.ui.components.NavTabItem
import com.prismshield.adblocker.ui.components.PrismAuroraBackground
import com.prismshield.adblocker.ui.components.PrismBadge
import com.prismshield.adblocker.ui.components.YtFocusPinDialog
import com.prismshield.adblocker.ui.screens.DashboardScreen
import com.prismshield.adblocker.ui.screens.PlannerScreen
import com.prismshield.adblocker.ui.screens.ScreenTimeScreen
import com.prismshield.adblocker.ui.screens.SecurityCenterScreen
import com.prismshield.adblocker.ui.screens.ServicesMonitorScreen
import com.prismshield.adblocker.ui.screens.SystemAdminScreen
import com.prismshield.adblocker.ui.theme.PrismColors
import com.prismshield.adblocker.ui.theme.PrismShieldTheme
import com.prismshield.adblocker.vpn.PrismVpnService
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handlePendingPinIntent(intent)
    }

    private fun handlePendingPinIntent(intent: Intent?) {
        when (intent?.getStringExtra(PrismVpnService.EXTRA_PENDING_PIN_ACTION)) {
            "deactivate" -> {
                intent.removeExtra(PrismVpnService.EXTRA_PENDING_PIN_ACTION)
                viewModel.requestDeactivateShield()
            }
            "pause" -> {
                intent.removeExtra(PrismVpnService.EXTRA_PENDING_PIN_ACTION)
                viewModel.requestPauseShieldFromExternal()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handlePendingPinIntent(intent)

        setContent {
            PrismShieldTheme {
                val repo = viewModel.repository
                val isVpnRunning by repo.isVpnRunning.collectAsState()
                val bannerMessage by viewModel.statusBanner.collectAsState()
                val ytPinDialogMode by viewModel.ytPinDialogMode.collectAsState()
                val showBlackholeTest by viewModel.showBlackholeTest.collectAsState()
                val screenTimeEnabled by repo.screenTimeEnabled.collectAsState()
                val screenTimeLockUntilMs by repo.screenTimeLockUntilMs.collectAsState()
                val screenTimeBypassUntilMs by repo.screenTimeBypassUntilMs.collectAsState()
                val screenTimeBreakMin by repo.screenTimeBreakMinutes.collectAsState()
                val hasPin by repo.hasYtPin.collectAsState()
                val todos by repo.todos.collectAsState()
                val calendarEvents by repo.calendarEvents.collectAsState()
                val powerProfile by repo.powerTelemetry.profile.collectAsState()
                val firewallConfig by repo.firewallEngine.config.collectAsState()
                val firewallAppRules by repo.firewallEngine.appRules.collectAsState()
                val isRooted by viewModel.isRooted.collectAsState()
                val storageSummary by viewModel.deviceStorageSummary.collectAsState()
                val snackbarHostState = remember { SnackbarHostState() }

                var currentTab by remember { mutableStateOf("shield") }
                var listsSubtab by remember { mutableIntStateOf(0) }
                var firewallSection by remember { mutableIntStateOf(0) }
                var systemSubtab by remember { mutableIntStateOf(0) }
                var openBulkOnDomains by remember { mutableStateOf(false) }

                val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
                val scope = rememberCoroutineScope()

                val notifPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { _ -> }

                val vpnPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    if (result.resultCode == Activity.RESULT_OK) {
                        PrismVpnService.start(this)
                        repo.recordJournalSystemEvent(
                            "Shield Activated",
                            "Background Ad & DNS VPN protection started"
                        )
                    } else {
                        viewModel.showBanner("VPN permission is required for background system-wide blocking")
                    }
                }

                fun toggleVpnProtection() {
                    if (isVpnRunning) {
                        viewModel.requestDeactivateShield()
                    } else {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                            != PackageManager.PERMISSION_GRANTED
                        ) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        val prepareIntent = VpnService.prepare(this)
                        if (prepareIntent != null) {
                            vpnPermissionLauncher.launch(prepareIntent)
                        } else {
                            PrismVpnService.start(this)
                            repo.recordJournalSystemEvent(
                                "Shield Activated",
                                "Background Ad & DNS VPN protection started"
                            )
                        }
                    }
                }

                LaunchedEffect(bannerMessage) {
                    bannerMessage?.let { msg ->
                        snackbarHostState.showSnackbar(msg)
                        viewModel.clearBanner()
                    }
                }

                // Existing 5-Tab Bottom Bar kept intact: Shield | Time | Firewall | System | Lists
                val navItems = remember {
                    listOf(
                        NavTabItem("shield", "Shield", Icons.Rounded.Shield),
                        NavTabItem("screentime", "Time", Icons.Rounded.Timer),
                        NavTabItem("firewall", "Firewall", Icons.Rounded.LocalFireDepartment),
                        NavTabItem("system", "System", Icons.Rounded.AdminPanelSettings),
                        NavTabItem("lists", "Lists", Icons.Rounded.EditNote)
                    )
                }

                val nowMs = System.currentTimeMillis()
                val isScreenTimeLocked = screenTimeLockUntilMs > nowMs
                val isBypassActive = screenTimeBypassUntilMs > nowMs
                val openTodoCount = todos.count { !it.completed }

                fun navigateFromSidebar(
                    tab: String,
                    subLists: Int = listsSubtab,
                    subFirewall: Int = firewallSection,
                    subSystem: Int = systemSubtab
                ) {
                    listsSubtab = subLists
                    firewallSection = subFirewall
                    systemSubtab = subSystem
                    currentTab = tab
                    scope.launch { drawerState.close() }
                }

                ModalNavigationDrawer(
                    drawerState = drawerState,
                    gesturesEnabled = !showBlackholeTest && !isScreenTimeLocked,
                    drawerContent = {
                        ModalDrawerSheet(
                            drawerContainerColor = Color(0xF50B1120),
                            drawerContentColor = PrismColors.TextPrimary,
                            modifier = Modifier.width(304.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                // Sidebar Brand + Live Telemetry Banner
                                Surface(
                                    color = Color(0xFF111A2E),
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, PrismColors.HairlineBorder)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "PrismShield Services",
                                                color = PrismColors.TextPrimary,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            PrismBadge(
                                                text = if (isVpnRunning) "SHIELD ON" else "PAUSED",
                                                accent = if (isVpnRunning) PrismColors.SuccessGreen else PrismColors.WarningAmber
                                            )
                                        }
                                        Text(
                                            "Battery ${powerProfile.batteryPercent}% • Phone used ${String.format("%.1f", powerProfile.totalDeviceConsumedMah)} mAh • App ${String.format("%.2f", powerProfile.totalAppConsumedMah)} mAh",
                                            color = PrismColors.TextSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))
                                SidebarSectionLabel("PROTECTION & NETWORK")

                                SidebarServiceItem(
                                    title = "Ad & DNS Shield",
                                    subtitle = "500k+ hosts • Brave-grade URL block",
                                    icon = Icons.Rounded.Shield,
                                    selected = currentTab == "shield",
                                    badgeText = if (isVpnRunning) "ACTIVE" else "OFF",
                                    badgeColor = if (isVpnRunning) PrismColors.SuccessGreen else PrismColors.TextMuted,
                                    onClick = { navigateFromSidebar("shield") }
                                )
                                SidebarServiceItem(
                                    title = "Domain List Studio",
                                    subtitle = "Edit / bulk-add domains & whitelist",
                                    icon = Icons.Rounded.EditNote,
                                    selected = currentTab == "lists" && listsSubtab == 0,
                                    onClick = { navigateFromSidebar("lists", subLists = 0) }
                                )
                                SidebarServiceItem(
                                    title = "Service Watchers",
                                    subtitle = "Monitor & block custom microservices",
                                    icon = Icons.Rounded.MonitorHeart,
                                    selected = currentTab == "lists" && listsSubtab == 1,
                                    onClick = { navigateFromSidebar("lists", subLists = 1) }
                                )
                                SidebarServiceItem(
                                    title = "Live Traffic Logs",
                                    subtitle = "Real-time DNS & packet decisions",
                                    icon = Icons.AutoMirrored.Rounded.ListAlt,
                                    selected = currentTab == "lists" && listsSubtab == 2,
                                    onClick = { navigateFromSidebar("lists", subLists = 2) }
                                )

                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 4.dp),
                                    color = PrismColors.HairlineBorder
                                )
                                SidebarSectionLabel("PLANNER & FOCUS")

                                SidebarServiceItem(
                                    title = "Todos, Calendar & Log",
                                    subtitle = "${openTodoCount} open tasks • ${calendarEvents.size} events",
                                    icon = Icons.Rounded.CalendarMonth,
                                    selected = currentTab == "planner",
                                    badgeText = if (openTodoCount > 0) "$openTodoCount OPEN" else "CLEAR",
                                    badgeColor = if (openTodoCount > 0) PrismColors.AccentBlue else PrismColors.SuccessGreen,
                                    onClick = { navigateFromSidebar("planner") }
                                )
                                SidebarServiceItem(
                                    title = "Screen Time & Blackhole",
                                    subtitle = "OS usage guard & gravity lock",
                                    icon = Icons.Rounded.Timer,
                                    selected = currentTab == "screentime",
                                    badgeText = when {
                                        isBypassActive -> "BYPASS"
                                        screenTimeEnabled -> "ON"
                                        else -> "OFF"
                                    },
                                    badgeColor = when {
                                        isBypassActive -> PrismColors.AccentBlue
                                        screenTimeEnabled -> PrismColors.WarningAmber
                                        else -> PrismColors.TextMuted
                                    },
                                    onClick = { navigateFromSidebar("screentime") }
                                )

                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 4.dp),
                                    color = PrismColors.HairlineBorder
                                )
                                SidebarSectionLabel("SECURITY & ROOT ADMIN")

                                val fwActiveCount = firewallAppRules.count { it.blockAll || it.blockWifi || it.blockCellular }
                                SidebarServiceItem(
                                    title = "App Firewall",
                                    subtitle = "Per-app WiFi / Mobile / Lockdown block",
                                    icon = Icons.Rounded.LocalFireDepartment,
                                    selected = currentTab == "firewall" && firewallSection == 0,
                                    badgeText = when {
                                        firewallConfig.lockdownMode -> "LOCKDOWN"
                                        fwActiveCount > 0 -> "$fwActiveCount BLOCKED"
                                        else -> "READY"
                                    },
                                    badgeColor = when {
                                        firewallConfig.lockdownMode -> PrismColors.DangerRed
                                        fwActiveCount > 0 -> PrismColors.SuccessGreen
                                        else -> PrismColors.AccentBlue
                                    },
                                    onClick = { navigateFromSidebar("firewall", subFirewall = 0) }
                                )
                                SidebarServiceItem(
                                    title = "Malware Scanner",
                                    subtitle = "Deep APK permissions & spyware check",
                                    icon = Icons.Rounded.BugReport,
                                    selected = currentTab == "firewall" && firewallSection == 1,
                                    onClick = { navigateFromSidebar("firewall", subFirewall = 1) }
                                )
                                SidebarServiceItem(
                                    title = "App Manager & Storage",
                                    subtitle = if (storageSummary.appCount > 0) "${storageSummary.appCount} apps • Cache/Data/APK breakdown" else "Storage usage, clear cache & uninstall",
                                    icon = Icons.Rounded.SdStorage,
                                    selected = currentTab == "system" && systemSubtab == 0,
                                    badgeText = if (isRooted == true) "ROOT" else "STD",
                                    badgeColor = if (isRooted == true) PrismColors.SuccessGreen else PrismColors.AccentBlue,
                                    onClick = { navigateFromSidebar("system", subSystem = 0) }
                                )
                                SidebarServiceItem(
                                    title = "Google & System Remover",
                                    subtitle = "Debloat protected Google & OEM packages",
                                    icon = Icons.Rounded.DeleteSweep,
                                    selected = currentTab == "system" && systemSubtab == 1,
                                    onClick = { navigateFromSidebar("system", subSystem = 1) }
                                )
                                SidebarServiceItem(
                                    title = "Running Processes",
                                    subtitle = "View & stop background UID processes",
                                    icon = Icons.Rounded.Memory,
                                    selected = currentTab == "system" && systemSubtab == 2,
                                    onClick = { navigateFromSidebar("system", subSystem = 2) }
                                )

                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 4.dp),
                                    color = PrismColors.HairlineBorder
                                )
                                SidebarSectionLabel("POWER & SETTINGS")

                                SidebarServiceItem(
                                    title = "Power & Battery Profile",
                                    subtitle = "Total mAh / Wh drain & app amps",
                                    icon = Icons.Rounded.BatteryChargingFull,
                                    selected = currentTab == "lists" && listsSubtab == 3,
                                    onClick = { navigateFromSidebar("lists", subLists = 3) }
                                )
                                SidebarServiceItem(
                                    title = if (hasPin) "Manage 10-Digit PIN" else "Set 10-Digit PIN Lock",
                                    subtitle = "Guard Shield, YT Shorts & Screen Time",
                                    icon = Icons.Rounded.Key,
                                    selected = false,
                                    badgeText = if (hasPin) "SET" else "SETUP",
                                    badgeColor = if (hasPin) PrismColors.SuccessGreen else PrismColors.DangerRed,
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        viewModel.openChangeYtPinDialog()
                                    }
                                )
                                SidebarServiceItem(
                                    title = "Crash & Debug Logs",
                                    subtitle = "Inspect stack traces & safe boot reset",
                                    icon = Icons.Rounded.Terminal,
                                    selected = false,
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        startActivity(Intent(this@MainActivity, CrashReportActivity::class.java))
                                    }
                                )
                            }
                        }
                    }
                ) {
                    PrismAuroraBackground(isShieldActive = isVpnRunning) {
                        Scaffold(
                            containerColor = Color.Transparent,
                            snackbarHost = {
                                SnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier.padding(bottom = 88.dp)
                                )
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .systemBarsPadding()
                        ) { innerPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    // Slim top bar on non-Shield tabs so Sidebar & Planner are always 1 tap away
                                    if (currentTab != "shield") {
                                        SubpageTopBar(
                                            title = when (currentTab) {
                                                "screentime" -> "Screen Time & Blackhole"
                                                "firewall" -> if (firewallSection == 1) "Malware Scanner" else "App Firewall"
                                                "system" -> "System & Root Admin"
                                                "lists" -> "Lists, Services & Profile"
                                                "planner" -> "Todos & Activity Calendar"
                                                else -> "PrismShield"
                                            },
                                            openTodoCount = openTodoCount,
                                            isPlannerActive = currentTab == "planner",
                                            onOpenDrawer = { scope.launch { drawerState.open() } },
                                            onOpenPlanner = { currentTab = "planner" }
                                        )
                                    }

                                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                        AnimatedContent(
                                            targetState = currentTab,
                                            transitionSpec = {
                                                fadeIn(animationSpec = tween(220)) togetherWith
                                                    fadeOut(animationSpec = tween(160))
                                            },
                                            label = "tabTransition"
                                        ) { tab ->
                                            when (tab) {
                                                "shield" -> DashboardScreen(
                                                    viewModel = viewModel,
                                                    onToggleVpn = { toggleVpnProtection() },
                                                    onOpenScreenTime = { currentTab = "screentime" },
                                                    onOpenBulkDomains = {
                                                        listsSubtab = 0
                                                        openBulkOnDomains = true
                                                        currentTab = "lists"
                                                    },
                                                    onOpenServices = {
                                                        listsSubtab = 1
                                                        currentTab = "lists"
                                                    },
                                                    onOpenSidebar = {
                                                        scope.launch { drawerState.open() }
                                                    }
                                                )
                                                "screentime" -> ScreenTimeScreen(viewModel = viewModel)
                                                "firewall" -> SecurityCenterScreen(
                                                    viewModel = viewModel,
                                                    initialSection = firewallSection
                                                )
                                                "system" -> SystemAdminScreen(
                                                    viewModel = viewModel,
                                                    initialSubtab = systemSubtab
                                                )
                                                "lists" -> ServicesMonitorScreen(
                                                    viewModel = viewModel,
                                                    initialSubtab = listsSubtab,
                                                    openBulkEditorInitially = openBulkOnDomains,
                                                    onBulkEditorHandled = { openBulkOnDomains = false }
                                                )
                                                "planner" -> PlannerScreen(viewModel = viewModel)
                                            }
                                        }
                                    }
                                }

                                FloatingPrismNavBar(
                                    items = navItems,
                                    selectedId = currentTab,
                                    onSelect = { currentTab = it },
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                )
                            }
                        }

                        // Screen Time Blackhole Gravity Animation & Sound Lock Overlay
                        if (showBlackholeTest || isScreenTimeLocked) {
                            BlackholeLockOverlay(
                                breakMinutes = screenTimeBreakMin,
                                lockUntilMs = screenTimeLockUntilMs,
                                isTestMode = showBlackholeTest,
                                hasPin = hasPin,
                                onDismissTest = { viewModel.dismissBlackholeTest() },
                                onUnlockWithPin = { viewModel.requestUnlockScreenTimeWithPin() }
                            )
                        }

                        ytPinDialogMode?.let { mode ->
                            YtFocusPinDialog(
                                mode = mode,
                                onDismiss = { viewModel.dismissYtPinDialog() },
                                onSetupPin = { p1, p2, enableYt -> viewModel.submitSetupPin(p1, p2, enableYt) },
                                onVerifyPin = { p1, m, bypass -> viewModel.submitVerifyPin(p1, m, bypass) },
                                onChangePin = { cur, newP -> viewModel.submitChangeYtPin(cur, newP) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun SidebarSectionLabel(text: String) {
    Text(
        text = text,
        color = PrismColors.TextMuted,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

@androidx.compose.runtime.Composable
private fun SidebarServiceItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    badgeText: String? = null,
    badgeColor: Color = PrismColors.AccentBlue,
    onClick: () -> Unit
) {
    NavigationDrawerItem(
        selected = selected,
        onClick = onClick,
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) PrismColors.AccentBlue else PrismColors.TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        },
        label = {
            Column {
                Text(
                    text = title,
                    color = PrismColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = PrismColors.TextMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        badge = badgeText?.let { b ->
            { PrismBadge(text = b, accent = badgeColor) }
        },
        shape = RoundedCornerShape(12.dp),
        colors = NavigationDrawerItemDefaults.colors(
            selectedContainerColor = PrismColors.AccentBlue.copy(alpha = 0.16f),
            unselectedContainerColor = Color.Transparent
        )
    )
}

@androidx.compose.runtime.Composable
private fun SubpageTopBar(
    title: String,
    openTodoCount: Int,
    isPlannerActive: Boolean,
    onOpenDrawer: () -> Unit,
    onOpenPlanner: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            IconButton(
                onClick = onOpenDrawer,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x16FFFFFF))
            ) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = "Open All Services Sidebar",
                    tint = PrismColors.TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = title,
                color = PrismColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Surface(
            color = if (isPlannerActive) PrismColors.AccentBlue.copy(alpha = 0.22f) else Color(0x16FFFFFF),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(
                1.dp,
                if (isPlannerActive) PrismColors.AccentBlue.copy(alpha = 0.5f) else PrismColors.HairlineBorder
            ),
            modifier = Modifier.clickable(onClick = onOpenPlanner)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = "Todos & Calendar",
                    tint = PrismColors.AccentBlue,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (openTodoCount > 0) "Todos ($openTodoCount)" else "Calendar",
                    color = PrismColors.TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
