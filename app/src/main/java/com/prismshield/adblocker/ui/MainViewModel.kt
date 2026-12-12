package com.prismshield.adblocker.ui

import android.app.Application
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.prismshield.adblocker.PrismShieldApp
import com.prismshield.adblocker.data.AppBypassItem
import com.prismshield.adblocker.data.AppTimeLimitRule
import com.prismshield.adblocker.data.BlockEngine
import com.prismshield.adblocker.data.DeviceStorageSummary
import com.prismshield.adblocker.data.DnsProvider
import com.prismshield.adblocker.data.InbuiltAdbClient
import com.prismshield.adblocker.data.ListDownloader
import com.prismshield.adblocker.data.MalwareScanner
import com.prismshield.adblocker.data.ManagedAppItem
import com.prismshield.adblocker.data.PhoneScanSummary
import com.prismshield.adblocker.data.PrivilegeBackend
import com.prismshield.adblocker.data.RemoteFilterSource
import com.prismshield.adblocker.data.RootDiagnostics
import com.prismshield.adblocker.data.RootSystemManager
import com.prismshield.adblocker.data.RuleAction
import com.prismshield.adblocker.data.RuleCategory
import com.prismshield.adblocker.data.RunningProcessItem
import com.prismshield.adblocker.data.ShieldLevel
import com.prismshield.adblocker.data.ShizukuBridge
import com.prismshield.adblocker.data.SystemAppItem
import com.prismshield.adblocker.vpn.PrismVpnService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(application: Application) : AndroidViewModel(application) {

    val repository = PrismShieldApp.instance.repository

    private val _installedApps = MutableStateFlow<List<AppBypassItem>>(emptyList())
    val installedApps: StateFlow<List<AppBypassItem>> = _installedApps.asStateFlow()

    private val _isDownloadingList = MutableStateFlow(false)
    val isDownloadingList: StateFlow<Boolean> = _isDownloadingList.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _diagnosticResult = MutableStateFlow<Pair<String, BlockEngine.MatchResult>?>(null)
    val diagnosticResult: StateFlow<Pair<String, BlockEngine.MatchResult>?> = _diagnosticResult.asStateFlow()

    enum class YtPinDialogMode {
        SETUP_TO_ENABLE_YT,
        VERIFY_TO_DISABLE_YT,
        VERIFY_TO_DISABLE_SHORTS,
        SETUP_SHIELD_PIN,
        VERIFY_TO_DEACTIVATE_SHIELD,
        VERIFY_TO_PAUSE_SHIELD,
        VERIFY_TO_UNLOCK_SCREEN_TIME,
        VERIFY_3X_TO_UNLOCK_APP,
        CHANGE_PIN
    }

    data class FirewallAppDisplay(
        val packageName: String,
        val appName: String,
        val uid: Int
    )

    private val _firewallApps = MutableStateFlow<List<FirewallAppDisplay>>(emptyList())
    val firewallApps: StateFlow<List<FirewallAppDisplay>> = _firewallApps.asStateFlow()

    private val _scanSummary = MutableStateFlow<PhoneScanSummary?>(null)
    val scanSummary: StateFlow<PhoneScanSummary?> = _scanSummary.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _scanProgressText = MutableStateFlow("")
    val scanProgressText: StateFlow<String> = _scanProgressText.asStateFlow()

    private val _showBlackholeTest = MutableStateFlow(false)
    val showBlackholeTest: StateFlow<Boolean> = _showBlackholeTest.asStateFlow()

    private val _isRooted = MutableStateFlow<Boolean?>(null)
    val isRooted: StateFlow<Boolean?> = _isRooted.asStateFlow()

    private val _runningProcesses = MutableStateFlow<List<RunningProcessItem>>(emptyList())
    val runningProcesses: StateFlow<List<RunningProcessItem>> = _runningProcesses.asStateFlow()

    private val _systemApps = MutableStateFlow<List<SystemAppItem>>(emptyList())
    val systemApps: StateFlow<List<SystemAppItem>> = _systemApps.asStateFlow()

    private val _managedApps = MutableStateFlow<List<ManagedAppItem>>(emptyList())
    val managedApps: StateFlow<List<ManagedAppItem>> = _managedApps.asStateFlow()

    private val _deviceStorageSummary = MutableStateFlow(DeviceStorageSummary())
    val deviceStorageSummary: StateFlow<DeviceStorageSummary> = _deviceStorageSummary.asStateFlow()

    private val _rootDiagnostics = MutableStateFlow(RootDiagnostics())
    val rootDiagnostics: StateFlow<RootDiagnostics> = _rootDiagnostics.asStateFlow()

    private val _privilegeBackend = MutableStateFlow(PrivilegeBackend.NONE)
    val privilegeBackend: StateFlow<PrivilegeBackend> = _privilegeBackend.asStateFlow()

    val shizukuStatus = ShizukuBridge.status
    val inbuiltAdbStatus = InbuiltAdbClient.status

    private val _adbConsoleOutput = MutableStateFlow("")
    val adbConsoleOutput: StateFlow<String> = _adbConsoleOutput.asStateFlow()

    private val _isLoadingSystem = MutableStateFlow(false)
    val isLoadingSystem: StateFlow<Boolean> = _isLoadingSystem.asStateFlow()

    private val _ytPinDialogMode = MutableStateFlow<YtPinDialogMode?>(null)
    val ytPinDialogMode: StateFlow<YtPinDialogMode?> = _ytPinDialogMode.asStateFlow()

    private val _pendingUnlockAppRule = MutableStateFlow<AppTimeLimitRule?>(null)
    val pendingUnlockAppRule: StateFlow<AppTimeLimitRule?> = _pendingUnlockAppRule.asStateFlow()

    init {
        loadInstalledApps()
        refreshSystemAdminAndRoot()
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun showBanner(msg: String) {
        _statusBanner.value = msg
    }

    fun togglePause() {
        val next = !repository.isProtectionPaused.value
        val ctx = getApplication<Application>()
        if (next && repository.isVpnRunning.value &&
            repository.hasYtPin.value && repository.shieldPinLockEnabled.value
        ) {
            _ytPinDialogMode.value = YtPinDialogMode.VERIFY_TO_PAUSE_SHIELD
            return
        }
        repository.setProtectionPaused(next)
        if (repository.isVpnRunning.value) {
            PrismVpnService.setPaused(ctx, pinVerified = true)
        }
    }

    fun requestDeactivateShield(): Boolean {
        if (!repository.isVpnRunning.value) return true
        if (repository.hasYtPin.value && repository.shieldPinLockEnabled.value) {
            _ytPinDialogMode.value = YtPinDialogMode.VERIFY_TO_DEACTIVATE_SHIELD
            return false
        }
        PrismVpnService.stop(getApplication(), pinVerified = true)
        showBanner("Shield deactivated")
        return true
    }

    fun requestPauseShieldFromExternal() {
        if (repository.isVpnRunning.value && !repository.isProtectionPaused.value) {
            if (repository.hasYtPin.value && repository.shieldPinLockEnabled.value) {
                _ytPinDialogMode.value = YtPinDialogMode.VERIFY_TO_PAUSE_SHIELD
            } else {
                togglePause()
            }
        }
    }

    fun stopAllMicroservices() {
        repository.setBlockAllServices(false)
        val rules = repository.serviceMonitor.serviceRules.value
        for (rule in rules) {
            if (rule.mode != com.prismshield.adblocker.data.ServiceWatchMode.OBSERVE_ONLY) {
                repository.serviceMonitor.setRuleMode(rule.id, com.prismshield.adblocker.data.ServiceWatchMode.OBSERVE_ONLY)
            }
        }
        if (repository.isVpnRunning.value) {
            PrismVpnService.stop(getApplication(), pinVerified = true)
        }
        showBanner("Stopped all active microservices & background blocking")
    }

    fun emergencyStopAll(killUserApps: Boolean = false) {
        val ctx = getApplication<Application>()
        _showBlackholeTest.value = false
        _ytPinDialogMode.value = null
        _pendingUnlockAppRule.value = null
        _isScanning.value = false
        _scanProgressText.value = ""

        repository.clearAllLocksEmergency()
        repository.setBlockAllServices(false)
        PrismVpnService.emergencyStopNow(ctx)

        if (killUserApps) {
            viewModelScope.launch {
                val rooted = _isRooted.value == true
                RootSystemManager.executePrivilegedShell(ctx, "am kill-all", rooted)
                val procs = _runningProcesses.value.filter { it.isUserApp }.take(25)
                for (proc in procs) {
                    val pkg = proc.name.substringBefore(':')
                    if (pkg.isNotBlank() && pkg != ctx.packageName && !pkg.startsWith("com.android.systemui")) {
                        RootSystemManager.forceStopPrivileged(ctx, pkg, rooted)
                    }
                }
                showBanner("EMERGENCY STOP: Halted VPN, locks, overlays & background user processes")
                refreshSystemAdminAndRoot()
            }
        } else {
            showBanner("EMERGENCY STOP: Halted VPN, overlays, locks & microservices")
        }
    }

    fun setShieldLevel(level: ShieldLevel) {
        repository.setShieldLevel(level)
        showBanner("Shield level set to ${level.label}")
    }

    fun toggleCategory(category: RuleCategory, enabled: Boolean) {
        repository.toggleCategory(category, enabled)
    }

    fun onYtShortsToggleRequested() {
        if (!repository.blockYtShorts.value) {
            repository.setBlockYtShorts(true)
            showBanner("YouTube Shorts Blocker ON (Enable Accessibility Guard for YouTube app)")
        } else {
            if (repository.hasYtPin.value && repository.shieldPinLockEnabled.value) {
                _ytPinDialogMode.value = YtPinDialogMode.VERIFY_TO_DISABLE_SHORTS
            } else {
                repository.setBlockYtShorts(false)
                showBanner("YouTube Shorts Blocker turned OFF")
            }
        }
    }

    fun onYtVideoToggleRequested() {
        if (!repository.blockYtVideos.value) {
            // Turning ON YouTube Video Blocker
            if (!repository.hasYtPin.value) {
                _ytPinDialogMode.value = YtPinDialogMode.SETUP_TO_ENABLE_YT
            } else {
                repository.setBlockYtVideos(true)
                PrismVpnService.rebuildIfRunning(getApplication())
                if (_isRooted.value == true) {
                    viewModelScope.launch { RootSystemManager.forceStopPackage("com.google.android.youtube") }
                }
                showBanner("YouTube Blocker ON — YouTube traffic blocked (10-digit PIN to turn off)")
            }
        } else {
            // Turning OFF YouTube Video Blocker requires verifying the 10-digit PIN
            if (!repository.hasYtPin.value) {
                _ytPinDialogMode.value = YtPinDialogMode.SETUP_TO_ENABLE_YT
            } else {
                _ytPinDialogMode.value = YtPinDialogMode.VERIFY_TO_DISABLE_YT
            }
        }
    }

    fun openChangeYtPinDialog() {
        _ytPinDialogMode.value = if (repository.hasYtPin.value) {
            YtPinDialogMode.CHANGE_PIN
        } else {
            YtPinDialogMode.SETUP_SHIELD_PIN
        }
    }

    fun dismissYtPinDialog() {
        _ytPinDialogMode.value = null
    }

    fun submitSetupPin(pin: String, confirmPin: String, enableYtVideos: Boolean): String? {
        if (!com.prismshield.adblocker.data.PreferencesRepository.isValidTenDigitPin(pin)) {
            return "PIN must be exactly 10 digits (0-9)"
        }
        if (pin != confirmPin) {
            return "PINs do not match"
        }
        repository.setYtPin(pin)
        repository.setShieldPinLockEnabled(true)
        if (enableYtVideos) {
            repository.setBlockYtVideos(true)
            PrismVpnService.rebuildIfRunning(getApplication())
            showBanner("10-digit PIN saved • Shield & YouTube Video Blocker locked")
        } else {
            showBanner("10-digit Security PIN saved • Shield deactivation is now PIN-locked")
        }
        _ytPinDialogMode.value = null
        return null
    }

    fun submitVerifyPin(pin: String, mode: YtPinDialogMode, extraBypassMinutes: Int = 15): String? {
        if (!com.prismshield.adblocker.data.PreferencesRepository.isValidTenDigitPin(pin)) {
            return "Enter your 10-digit PIN"
        }
        if (!repository.verifyYtPin(pin)) {
            return "Incorrect 10-digit PIN"
        }
        when (mode) {
            YtPinDialogMode.VERIFY_TO_DISABLE_YT -> {
                repository.setBlockYtVideos(false)
                PrismVpnService.rebuildIfRunning(getApplication())
                showBanner("YouTube Blocker turned OFF")
            }
            YtPinDialogMode.VERIFY_TO_DISABLE_SHORTS -> {
                repository.setBlockYtShorts(false)
                showBanner("YouTube Shorts Blocker turned OFF")
            }
            YtPinDialogMode.VERIFY_TO_DEACTIVATE_SHIELD -> {
                PrismVpnService.stop(getApplication(), pinVerified = true)
                repository.recordJournalSystemEvent("Shield Deactivated", "Unlocked with 10-digit PIN")
                showBanner("Shield deactivated")
            }
            YtPinDialogMode.VERIFY_TO_PAUSE_SHIELD -> {
                repository.setProtectionPaused(true)
                PrismVpnService.setPaused(getApplication(), pinVerified = true)
                showBanner("Shield paused")
            }
            YtPinDialogMode.VERIFY_TO_UNLOCK_SCREEN_TIME -> {
                repository.unlockScreenTimeWithPin(extraBypassMinutes)
                showBanner(
                    if (extraBypassMinutes <= 0) "Screen Time disabled for today"
                    else "Extended +${extraBypassMinutes}m • Real device usage kept"
                )
            }
            YtPinDialogMode.VERIFY_3X_TO_UNLOCK_APP -> {
                val targetPkg = _pendingUnlockAppRule.value?.packageName
                    ?: repository.blockedAppRule.value?.packageName
                if (!targetPkg.isNullOrBlank()) {
                    repository.unlockBlockedAppWith3xPin(targetPkg, extraBypassMinutes)
                    showBanner(
                        if (extraBypassMinutes <= 0) "App unlocked for today"
                        else "App unlocked (+${extraBypassMinutes}m) after 3x PIN check"
                    )
                }
                _pendingUnlockAppRule.value = null
            }
            else -> {}
        }
        _ytPinDialogMode.value = null
        return null
    }

    fun verifyPinMatchesSaved(pin: String): Boolean {
        return com.prismshield.adblocker.data.PreferencesRepository.isValidTenDigitPin(pin) &&
            repository.verifyYtPin(pin)
    }

    fun requestUnlockBlockedAppWith3xPin(rule: AppTimeLimitRule) {
        _pendingUnlockAppRule.value = rule
        if (repository.hasYtPin.value) {
            _ytPinDialogMode.value = YtPinDialogMode.VERIFY_3X_TO_UNLOCK_APP
        } else {
            _ytPinDialogMode.value = YtPinDialogMode.SETUP_SHIELD_PIN
            showBanner("Set a 10-digit PIN first to lock/unlock apps")
        }
    }

    fun triggerBlackholeTest() {
        _showBlackholeTest.value = true
    }

    fun dismissBlackholeTest() {
        _showBlackholeTest.value = false
    }

    fun requestUnlockScreenTimeWithPin() {
        if (repository.hasYtPin.value) {
            _ytPinDialogMode.value = YtPinDialogMode.VERIFY_TO_UNLOCK_SCREEN_TIME
        } else {
            repository.resetScreenTimeUsageAndLock()
        }
    }

    fun startMalwareScan() {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            _scanProgressText.value = "Inspecting installed apps & permissions..."
            val summary = MalwareScanner.scanInstalledApps(getApplication()) { scanned, total, current ->
                _scanProgressText.value = "Scanning $scanned / $total: $current"
            }
            _scanSummary.value = summary
            _isScanning.value = false
            _scanProgressText.value = ""
            showBanner(
                if (summary.criticalCount + summary.suspiciousCount > 0) {
                    "Scan complete: ${summary.criticalCount} threats, ${summary.suspiciousCount} suspicious apps"
                } else {
                    "Scan complete: ${summary.totalScanned} apps verified clean"
                }
            )
        }
    }

    fun refreshScreenTimeNow() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.refreshPhoneScreenTimeNow()
        }
    }

    fun refreshSystemAdminAndRoot() {
        viewModelScope.launch {
            _isLoadingSystem.value = true
            try {
                ShizukuBridge.ensureInitialized(getApplication())
                val diag = RootSystemManager.inspectRootDiagnostics()
                _rootDiagnostics.value = diag
                _isRooted.value = diag.isRooted
                if (!diag.isRooted && ShizukuBridge.status.value.let { it.isBinderAlive && it.hasPermission }) {
                    ShizukuBridge.bindIfNeeded(getApplication())
                }
                _privilegeBackend.value = RootSystemManager.detectActiveBackend(getApplication(), diag.isRooted)
                _runningProcesses.value = RootSystemManager.listRunningProcesses(getApplication(), diag.isRooted)
                _systemApps.value = RootSystemManager.listSystemApps(getApplication())
                val (summary, allApps) = RootSystemManager.queryAllManagedApps(getApplication(), diag.isRooted)
                _deviceStorageSummary.value = summary
                _managedApps.value = allApps
            } catch (_: Throwable) {
            } finally {
                _isLoadingSystem.value = false
            }
        }
    }

    fun requestShizukuAccess() {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            ShizukuBridge.ensureInitialized(ctx)
            val st = ShizukuBridge.refreshStatus(ctx)
            if (!st.isInstalled) {
                showBanner("Shizuku not installed — tap Get Shizuku or use Inbuilt ADB")
                return@launch
            }
            if (!st.isBinderAlive) {
                showBanner("Open Shizuku app and start via Wireless Debugging first")
                return@launch
            }
            if (!st.hasPermission) {
                ShizukuBridge.requestPermission(ctx)
                showBanner("Requested Shizuku permission — tap Allow")
                return@launch
            }
            val svc = ShizukuBridge.bindIfNeeded(ctx)
            if (svc != null) {
                showBanner("Shizuku connected (UID ${runCatching { svc.uid }.getOrDefault(2000)}) — Ready to remove system apps!")
                refreshSystemAdminAndRoot()
            } else {
                showBanner("Could not bind Shizuku service — check Shizuku app")
            }
        }
    }

    fun connectInbuiltAdb(host: String = "127.0.0.1", port: Int = 5555) {
        viewModelScope.launch {
            _isLoadingSystem.value = true
            try {
                val res = InbuiltAdbClient.connectAndTest(getApplication(), host.trim(), port)
                if (res.success) {
                    showBanner("Inbuilt ADB connected on $host:$port!")
                    refreshSystemAdminAndRoot()
                } else {
                    showBanner("Inbuilt ADB: ${res.output.take(55)}")
                }
            } catch (_: Throwable) {
            } finally {
                _isLoadingSystem.value = false
            }
        }
    }

    fun runInbuiltShellCommand(command: String) {
        val clean = command.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val rooted = _isRooted.value == true
            val res = RootSystemManager.executePrivilegedShell(getApplication(), clean, rooted)
            val prefix = if (res.success) "✓" else "✕"
            _adbConsoleOutput.value = "$prefix $ $clean\n${res.output.ifBlank { "(no output)" }}"
        }
    }

    fun requestRootAccessExplicitly() {
        viewModelScope.launch {
            _isLoadingSystem.value = true
            try {
                val diag = RootSystemManager.inspectRootDiagnostics()
                _rootDiagnostics.value = diag
                _isRooted.value = diag.isRooted
                _privilegeBackend.value = RootSystemManager.detectActiveBackend(getApplication(), diag.isRooted)
                if (diag.isRooted) {
                    showBanner(diag.managerDetail)
                } else {
                    showBanner("Root not found — Try Shizuku (no root!) or Inbuilt ADB below")
                }
                _runningProcesses.value = RootSystemManager.listRunningProcesses(getApplication(), diag.isRooted)
                val (summary, allApps) = RootSystemManager.queryAllManagedApps(getApplication(), diag.isRooted)
                _deviceStorageSummary.value = summary
                _managedApps.value = allApps
            } catch (_: Throwable) {
            } finally {
                _isLoadingSystem.value = false
            }
        }
    }

    fun killProcess(pid: Int, name: String) {
        viewModelScope.launch {
            val res = RootSystemManager.killProcessPrivileged(getApplication(), pid, _isRooted.value == true)
            if (res.success) {
                showBanner("Killed process $name (PID $pid)")
                refreshSystemAdminAndRoot()
            } else {
                showBanner("Root/Shizuku/ADB required to kill $name")
            }
        }
    }

    fun forceStopProcess(packageName: String) {
        viewModelScope.launch {
            val res = RootSystemManager.forceStopPrivileged(getApplication(), packageName, _isRooted.value == true)
            if (res.success) {
                showBanner("Stopped $packageName")
                refreshSystemAdminAndRoot()
            } else {
                showBanner("Grant Root, Shizuku, or Inbuilt ADB to force-stop $packageName")
            }
        }
    }

    fun clearAppCache(packageName: String, appName: String) {
        viewModelScope.launch {
            val res = RootSystemManager.clearAppCachePrivileged(getApplication(), packageName, _isRooted.value == true)
            if (res.success) {
                showBanner("Cleared cache for $appName")
                refreshSystemAdminAndRoot()
            } else {
                showBanner("Need Root / Shizuku / ADB: ${res.output.take(45)}")
            }
        }
    }

    fun clearAppData(packageName: String, appName: String) {
        viewModelScope.launch {
            val res = RootSystemManager.clearAppDataPrivileged(getApplication(), packageName, _isRooted.value == true)
            if (res.success) {
                showBanner("Cleared app data for $appName")
                refreshSystemAdminAndRoot()
            } else {
                showBanner("Need Root / Shizuku / ADB: ${res.output.take(45)}")
            }
        }
    }

    fun toggleSystemAppEnabled(pkg: String, enable: Boolean) {
        viewModelScope.launch {
            val res = RootSystemManager.setPackageEnabledPrivileged(
                getApplication(),
                pkg,
                enable,
                _isRooted.value == true
            )
            if (res.success) {
                showBanner(if (enable) "Enabled $pkg" else "Disabled $pkg")
                refreshSystemAdminAndRoot()
            } else {
                showBanner("Need Root / Shizuku / ADB (${res.output.take(40)})")
            }
        }
    }

    fun uninstallSystemApp(pkg: String) {
        viewModelScope.launch {
            val res = RootSystemManager.uninstallAppPrivileged(
                getApplication(),
                pkg,
                _isRooted.value == true
            )
            if (res.success) {
                val msg = if (res.output.isNotBlank()) res.output.take(60) else "Removed $pkg for user 0"
                showBanner(msg)
                repository.recordJournalSystemEvent("Debloated App", pkg)
                refreshSystemAdminAndRoot()
            } else {
                showBanner("Connect Root, Shizuku, or Inbuilt ADB (${res.output.take(35)})")
            }
        }
    }

    fun batchUninstallApps(packages: List<String>) {
        if (packages.isEmpty()) return
        viewModelScope.launch {
            _isLoadingSystem.value = true
            var okCount = 0
            val rooted = _isRooted.value == true
            for (pkg in packages.distinct()) {
                val res = RootSystemManager.uninstallAppPrivileged(getApplication(), pkg, rooted)
                if (res.success) okCount++
            }
            if (okCount > 0) {
                repository.recordJournalSystemEvent("Batch Debloated $okCount Apps", packages.take(5).joinToString(", "))
            }
            showBanner("Removed $okCount / ${packages.size} apps")
            refreshSystemAdminAndRoot()
        }
    }

    fun restoreSystemApp(pkg: String) {
        viewModelScope.launch {
            val res = RootSystemManager.restoreAppPrivileged(
                getApplication(),
                pkg,
                _isRooted.value == true
            )
            if (res.success) {
                showBanner("Restored $pkg")
                refreshSystemAdminAndRoot()
            } else {
                showBanner("Could not restore $pkg: ${res.output.take(40)}")
            }
        }
    }

    fun submitChangeYtPin(currentPin: String, newPin: String): String? {
        if (!repository.verifyYtPin(currentPin)) {
            return "Current 10-digit PIN is incorrect"
        }
        if (!repository.setYtPin(newPin)) {
            return "New PIN must be exactly 10 digits (0-9)"
        }
        _ytPinDialogMode.value = null
        showBanner("10-digit Security PIN updated")
        return null
    }

    fun selectDnsProvider(provider: DnsProvider) {
        repository.selectDnsProvider(provider)
        showBanner("DNS switched to ${provider.name}")
    }

    fun setCustomDns(ip: String, enabled: Boolean) {
        repository.setCustomDns(ip, enabled)
        showBanner(if (enabled) "Custom DNS set to $ip" else "Custom DNS disabled")
    }

    fun setUseDoh(enabled: Boolean) {
        repository.setUseDoh(enabled)
    }

    fun setAutoStartOnBoot(enabled: Boolean) {
        repository.setAutoStartOnBoot(enabled)
    }

    fun toggleAppBypass(packageName: String) {
        repository.toggleAppBypass(packageName)
        loadInstalledApps()
        PrismVpnService.rebuildIfRunning(getApplication())
    }

    fun loadInstalledApps() {
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) {
                try {
                    val pm = getApplication<Application>().packageManager
                    val selfPkg = getApplication<Application>().packageName
                    val bypassed = repository.bypassedApps.value
                    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    val resolved = runCatching {
                        pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
                    }.getOrDefault(emptyList())
                    val fwList = mutableListOf<FirewallAppDisplay>()
                    val appList = resolved
                        .mapNotNull { info ->
                            val act = info.activityInfo ?: return@mapNotNull null
                            val pkg = act.packageName ?: return@mapNotNull null
                            if (pkg == selfPkg) return@mapNotNull null
                            val label = runCatching { info.loadLabel(pm)?.toString() }.getOrNull() ?: pkg
                            val appInfo = act.applicationInfo
                            val uid = appInfo?.uid ?: -1
                            val isSys = ((appInfo?.flags ?: 0) and ApplicationInfo.FLAG_SYSTEM) != 0
                            fwList.add(FirewallAppDisplay(pkg, label, uid))
                            Triple(pkg, label, isSys)
                        }
                        .distinctBy { it.first }
                        .sortedWith(compareBy<Triple<String, String, Boolean>> { !bypassed.contains(it.first) }.thenBy { it.second.lowercase() })
                        .map { (pkg, label, _) ->
                            AppBypassItem(
                                packageName = pkg,
                                appName = label,
                                isBypassed = bypassed.contains(pkg)
                            )
                        }
                    _firewallApps.value = fwList.distinctBy { it.packageName }.sortedBy { it.appName.lowercase() }
                    appList
                } catch (_: Throwable) {
                    emptyList()
                }
            }
            _installedApps.value = apps
        }
    }

    fun importFromUrl(source: RemoteFilterSource) {
        importFromCustomUrl(source.url, source.category, source.name)
    }

    fun importFromCustomUrl(url: String, category: RuleCategory, label: String = "Remote List") {
        if (_isDownloadingList.value) return
        viewModelScope.launch {
            _isDownloadingList.value = true
            val res = ListDownloader.fetchFilterList(url)
            if (res.success) {
                val count = repository.applyBulkEdit(
                    rawText = res.rawText,
                    replaceExisting = false,
                    defaultAction = RuleAction.BLOCK,
                    category = category,
                    note = label
                )
                showBanner("Imported $count domains from $label")
            } else {
                showBanner("Import failed: ${res.errorMessage}")
            }
            _isDownloadingList.value = false
        }
    }

    fun runDiagnostic(input: String) {
        val clean = input.trim()
        if (clean.isEmpty()) return
        val result = if (clean.startsWith("http://") || clean.startsWith("https://")) {
            repository.blockEngine.evaluateUrl(clean)
        } else {
            repository.blockEngine.evaluateDomain(clean)
        }
        _diagnosticResult.value = clean to result
    }

    fun saveDailyMotivationAnswer(answer: String) {
        repository.saveTodayMotivationAnswer(answer)
        showBanner("Saved today's motivation reflection to your Journal")
    }

    fun purchaseOrEquipStoreItem(item: com.prismshield.adblocker.data.FocusStoreItem) {
        val feedback = repository.purchaseOrEquipStoreItem(item)
        showBanner(feedback)
    }

    fun refreshFocusTree() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.refreshPhoneScreenTimeNow()
        }
    }
}
