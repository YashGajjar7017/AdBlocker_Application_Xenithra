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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.prismshield.adblocker.ui.components.BlackholeLockOverlay
import com.prismshield.adblocker.ui.components.FloatingPrismNavBar
import com.prismshield.adblocker.ui.components.NavTabItem
import com.prismshield.adblocker.ui.components.PrismAuroraBackground
import com.prismshield.adblocker.ui.components.YtFocusPinDialog
import com.prismshield.adblocker.ui.screens.DashboardScreen
import com.prismshield.adblocker.ui.screens.ScreenTimeScreen
import com.prismshield.adblocker.ui.screens.SecurityCenterScreen
import com.prismshield.adblocker.ui.screens.ServicesMonitorScreen
import com.prismshield.adblocker.ui.screens.SystemAdminScreen
import com.prismshield.adblocker.ui.theme.PrismShieldTheme
import com.prismshield.adblocker.vpn.PrismVpnService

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
                val screenTimeLockUntilMs by repo.screenTimeLockUntilMs.collectAsState()
                val screenTimeBreakMin by repo.screenTimeBreakMinutes.collectAsState()
                val hasPin by repo.hasYtPin.collectAsState()
                val snackbarHostState = remember { SnackbarHostState() }

                var currentTab by remember { mutableStateOf("shield") }
                var listsSubtab by remember { mutableIntStateOf(0) }
                var openBulkOnDomains by remember { mutableStateOf(false) }

                val notifPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { _ -> }

                val vpnPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    if (result.resultCode == Activity.RESULT_OK) {
                        PrismVpnService.start(this)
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
                        }
                    }
                }

                LaunchedEffect(bannerMessage) {
                    bannerMessage?.let { msg ->
                        snackbarHostState.showSnackbar(msg)
                        viewModel.clearBanner()
                    }
                }

                // 5 Clean Tabs: Shield | Time | Firewall | System | Lists (No inbuilt browser)
                val navItems = remember {
                    listOf(
                        NavTabItem("shield", "Shield", Icons.Rounded.Shield),
                        NavTabItem("screentime", "Time", Icons.Rounded.Timer),
                        NavTabItem("firewall", "Firewall", Icons.Rounded.LocalFireDepartment),
                        NavTabItem("system", "System", Icons.Rounded.AdminPanelSettings),
                        NavTabItem("lists", "Lists", Icons.Rounded.EditNote)
                    )
                }

                val isScreenTimeLocked = screenTimeLockUntilMs > System.currentTimeMillis()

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
                                        }
                                    )
                                    "screentime" -> ScreenTimeScreen(viewModel = viewModel)
                                    "firewall" -> SecurityCenterScreen(viewModel = viewModel)
                                    "system" -> SystemAdminScreen(viewModel = viewModel)
                                    "lists" -> ServicesMonitorScreen(
                                        viewModel = viewModel,
                                        initialSubtab = listsSubtab,
                                        openBulkEditorInitially = openBulkOnDomains,
                                        onBulkEditorHandled = { openBulkOnDomains = false }
                                    )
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
                            onVerifyPin = { p1, m -> viewModel.submitVerifyPin(p1, m) },
                            onChangePin = { cur, newP -> viewModel.submitChangeYtPin(cur, newP) }
                        )
                    }
                }
            }
        }
    }
}
