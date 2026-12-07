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
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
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
import com.prismshield.adblocker.ui.screens.ServicesMonitorScreen
import com.prismshield.adblocker.ui.screens.ToolboxScreen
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
                        // Requires 10-digit PIN if PIN lock is configured & enabled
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

                val navItems = remember {
                    listOf(
                        NavTabItem("shield", "Shield", Icons.Rounded.Shield),
                        NavTabItem("browser", "Browser", Icons.Rounded.Public),
                        NavTabItem("domains", "Lists", Icons.Rounded.EditNote),
                        NavTabItem("services", "Monitor", Icons.Rounded.Hub),
                        NavTabItem("profile", "Profile", Icons.Rounded.Person)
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
                                    "profile" -> ToolboxScreen(viewModel = viewModel)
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
