package com.prismshield.adblocker.ui

import android.app.Application
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.prismshield.adblocker.PrismShieldApp
import com.prismshield.adblocker.data.AppBypassItem
import com.prismshield.adblocker.data.BlockEngine
import com.prismshield.adblocker.data.DnsProvider
import com.prismshield.adblocker.data.ListDownloader
import com.prismshield.adblocker.data.MalwareScanner
import com.prismshield.adblocker.data.PhoneScanSummary
import com.prismshield.adblocker.data.RemoteFilterSource
import com.prismshield.adblocker.data.RuleAction
import com.prismshield.adblocker.data.RuleCategory
import com.prismshield.adblocker.data.ShieldLevel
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
        SETUP_SHIELD_PIN,
        VERIFY_TO_DEACTIVATE_SHIELD,
        VERIFY_TO_PAUSE_SHIELD,
        VERIFY_TO_UNLOCK_SCREEN_TIME,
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

    private val _ytPinDialogMode = MutableStateFlow<YtPinDialogMode?>(null)
    val ytPinDialogMode: StateFlow<YtPinDialogMode?> = _ytPinDialogMode.asStateFlow()

    init {
        loadInstalledApps()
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

    fun setShieldLevel(level: ShieldLevel) {
        repository.setShieldLevel(level)
        showBanner("Shield level set to ${level.label}")
    }

    fun toggleCategory(category: RuleCategory, enabled: Boolean) {
        repository.toggleCategory(category, enabled)
    }

    fun onYtVideoToggleRequested() {
        if (!repository.blockYtVideos.value) {
            // Turning ON YouTube Video Blocker
            if (!repository.hasYtPin.value) {
                _ytPinDialogMode.value = YtPinDialogMode.SETUP_TO_ENABLE_YT
            } else {
                repository.setBlockYtVideos(true)
                PrismVpnService.rebuildIfRunning(getApplication())
                showBanner("YouTube Video Blocker ON (10-digit PIN required to turn off)")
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

    fun submitVerifyPin(pin: String, mode: YtPinDialogMode): String? {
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
                showBanner("YouTube Video Blocker turned OFF (Shorts remain permanently blocked)")
            }
            YtPinDialogMode.VERIFY_TO_DEACTIVATE_SHIELD -> {
                PrismVpnService.stop(getApplication(), pinVerified = true)
                showBanner("Shield deactivated")
            }
            YtPinDialogMode.VERIFY_TO_PAUSE_SHIELD -> {
                repository.setProtectionPaused(true)
                PrismVpnService.setPaused(getApplication(), pinVerified = true)
                showBanner("Shield paused")
            }
            YtPinDialogMode.VERIFY_TO_UNLOCK_SCREEN_TIME -> {
                repository.resetScreenTimeUsageAndLock()
                showBanner("Screen Time lock cleared")
            }
            else -> {}
        }
        _ytPinDialogMode.value = null
        return null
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
                val pm = getApplication<Application>().packageManager
                val selfPkg = getApplication<Application>().packageName
                val bypassed = repository.bypassedApps.value
                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                val resolved = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
                val fwList = mutableListOf<FirewallAppDisplay>()
                val appList = resolved
                    .mapNotNull { info ->
                        val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                        if (pkg == selfPkg) return@mapNotNull null
                        val label = info.loadLabel(pm)?.toString() ?: pkg
                        val uid = info.activityInfo.applicationInfo?.uid ?: -1
                        val isSys = (info.activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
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
}
