package com.prismshield.adblocker.ui

import android.Manifest
import android.app.Activity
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.prismshield.adblocker.ui.components.FloatingPrismNavBar
import com.prismshield.adblocker.ui.components.NavTabItem
import com.prismshield.adblocker.ui.components.PrismAuroraBackground
import com.prismshield.adblocker.ui.components.YtFocusPinDialog
import com.prismshield.adblocker.ui.screens.BrowserScreen
import com.prismshield.adblocker.ui.screens.DashboardScreen
import com.prismshield.adblocker.ui.screens.DomainsScreen
import com.prismshield.adblocker.ui.screens.LogsScreen
import com.prismshield.adblocker.ui.screens.ServicesMonitorScreen
import com.prismshield.adblocker.ui.screens.ToolboxScreen
import com.prismshield.adblocker.ui.theme.PrismShieldTheme
import com.prismshield.adblocker.vpn.PrismVpnService

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            PrismShieldTheme {
                val isVpnRunning by viewModel.repository.isVpnRunning.collectAsState()
                val bannerMessage by viewModel.statusBanner.collectAsState()
                val ytPinDialogMode by viewModel.ytPinDialogMode.collectAsState()
                val snackbarHostState = remember { SnackbarHostState() }

                var currentTab by remember { mutableStateOf("shield") }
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
                        PrismVpnService.stop(this)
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

                val navItems = remember {
                    listOf(
                        NavTabItem("shield", "Shield", Icons.Rounded.Shield),
                        NavTabItem("browser", "Browser", Icons.Rounded.Public),
                        NavTabItem("domains", "Domains", Icons.Rounded.EditNote),
                        NavTabItem("services", "Services", Icons.Rounded.Hub),
                        NavTabItem("logs", "Logs", Icons.Rounded.Timeline),
                        NavTabItem("toolbox", "Tools", Icons.Rounded.Construction)
                    )
                }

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
                            when (currentTab) {
                                "shield" -> DashboardScreen(
                                    viewModel = viewModel,
                                    onToggleVpn = { toggleVpnProtection() },
                                    onOpenBrowser = { currentTab = "browser" },
                                    onOpenBulkDomains = {
                                        openBulkOnDomains = true
                                        currentTab = "domains"
                                    },
                                    onOpenServices = { currentTab = "services" }
                                )
                                "browser" -> BrowserScreen(viewModel = viewModel)
                                "domains" -> DomainsScreen(
                                    viewModel = viewModel,
                                    openBulkEditorInitially = openBulkOnDomains,
                                    onBulkEditorHandled = { openBulkOnDomains = false }
                                )
                                "services" -> ServicesMonitorScreen(viewModel = viewModel)
                                "logs" -> LogsScreen(viewModel = viewModel)
                                "toolbox" -> ToolboxScreen(viewModel = viewModel)
                            }

                            FloatingPrismNavBar(
                                items = navItems,
                                selectedId = currentTab,
                                onSelect = { currentTab = it },
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }

                    ytPinDialogMode?.let { mode ->
                        YtFocusPinDialog(
                            mode = mode,
                            onDismiss = { viewModel.dismissYtPinDialog() },
                            onSetupEnable = { p1, p2 -> viewModel.submitSetupPinAndEnable(p1, p2) },
                            onVerifyDisable = { p1 -> viewModel.submitVerifyPinAndDisable(p1) },
                            onChangePin = { cur, newP -> viewModel.submitChangeYtPin(cur, newP) }
                        )
                    }
                }
            }
        }
    }
}
