package com.prismshield.adblocker.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.PowerManager
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.GZIPInputStream

class PreferencesRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences("prism_shield_prefs", Context.MODE_PRIVATE)
    private val ioExceptionHandler = CoroutineExceptionHandler { _, _ -> }
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + ioExceptionHandler)

    val blockEngine = BlockEngine()
    val powerTelemetry = PowerTelemetryHelper(appContext)
    val serviceMonitor = ServiceMonitorEngine(
        onPersistRules = { saveServiceWatchRules(it) },
        onSyncBlockEngine = { syncBlockEngine() }
    )
    val firewallEngine = FirewallEngine(
        onPersist = { saveFirewallState() },
        onSyncBlockEngine = { syncBlockEngine() }
    )

    private val _bundled500kEnabled =
        MutableStateFlow(prefs.getBoolean(KEY_BUNDLED_500K_ENABLED, true))
    val bundled500kEnabled: StateFlow<Boolean> = _bundled500kEnabled.asStateFlow()

    private val _bundled500kCount = MutableStateFlow(0)
    val bundled500kCount: StateFlow<Int> = _bundled500kCount.asStateFlow()

    private val _adsDomainListCount = MutableStateFlow(0)
    val adsDomainListCount: StateFlow<Int> = _adsDomainListCount.asStateFlow()

    private val _shieldPinLockEnabled =
        MutableStateFlow(prefs.getBoolean(KEY_SHIELD_PIN_LOCK, true))
    val shieldPinLockEnabled: StateFlow<Boolean> = _shieldPinLockEnabled.asStateFlow()

    private val logIdGen = AtomicLong(System.currentTimeMillis())

    private val _isVpnRunning = MutableStateFlow(false)
    val isVpnRunning: StateFlow<Boolean> = _isVpnRunning.asStateFlow()

    private val _isProtectionPaused = MutableStateFlow(false)
    val isProtectionPaused: StateFlow<Boolean> = _isProtectionPaused.asStateFlow()

    private val _shieldLevel = MutableStateFlow(loadShieldLevel())
    val shieldLevel: StateFlow<ShieldLevel> = _shieldLevel.asStateFlow()

    private val _enabledCategories = MutableStateFlow(loadEnabledCategories())
    val enabledCategories: StateFlow<Set<RuleCategory>> = _enabledCategories.asStateFlow()

    private val _customRules = MutableStateFlow(loadCustomRules())
    val customRules: StateFlow<List<DomainRule>> = _customRules.asStateFlow()

    private val _selectedDnsProvider = MutableStateFlow(loadDnsProvider())
    val selectedDnsProvider: StateFlow<DnsProvider> = _selectedDnsProvider.asStateFlow()

    private val _customDnsIp = MutableStateFlow(prefs.getString(KEY_CUSTOM_DNS_IP, "") ?: "")
    val customDnsIp: StateFlow<String> = _customDnsIp.asStateFlow()

    private val _useCustomDns = MutableStateFlow(prefs.getBoolean(KEY_USE_CUSTOM_DNS, false))
    val useCustomDns: StateFlow<Boolean> = _useCustomDns.asStateFlow()

    private val _useDoh = MutableStateFlow(prefs.getBoolean(KEY_USE_DOH, true))
    val useDoh: StateFlow<Boolean> = _useDoh.asStateFlow()

    private val _autoStartOnBoot = MutableStateFlow(prefs.getBoolean(KEY_AUTO_START_BOOT, true))
    val autoStartOnBoot: StateFlow<Boolean> = _autoStartOnBoot.asStateFlow()

    private val _bypassedApps = MutableStateFlow(
        prefs.getStringSet(KEY_BYPASSED_APPS, emptySet())?.toSet() ?: emptySet()
    )
    val bypassedApps: StateFlow<Set<String>> = _bypassedApps.asStateFlow()

    private val _browserCosmeticFiltering =
        MutableStateFlow(prefs.getBoolean(KEY_BROWSER_COSMETIC, true))
    val browserCosmeticFiltering: StateFlow<Boolean> = _browserCosmeticFiltering.asStateFlow()

    private val _browserStripTrackingParams =
        MutableStateFlow(prefs.getBoolean(KEY_BROWSER_STRIP_PARAMS, true))
    val browserStripTrackingParams: StateFlow<Boolean> = _browserStripTrackingParams.asStateFlow()

    private val _browserUpgradeHttps =
        MutableStateFlow(prefs.getBoolean(KEY_BROWSER_HTTPS_UPGRADE, true))
    val browserUpgradeHttps: StateFlow<Boolean> = _browserUpgradeHttps.asStateFlow()

    private val _browserBlockPopups =
        MutableStateFlow(prefs.getBoolean(KEY_BROWSER_BLOCK_POPUPS, true))
    val browserBlockPopups: StateFlow<Boolean> = _browserBlockPopups.asStateFlow()

    private val _browserAntiFingerprint =
        MutableStateFlow(prefs.getBoolean(KEY_BROWSER_FINGERPRINT, true))
    val browserAntiFingerprint: StateFlow<Boolean> = _browserAntiFingerprint.asStateFlow()

    private val _blockYtShorts =
        MutableStateFlow(prefs.getBoolean(KEY_BLOCK_YT_SHORTS, false))
    val blockYtShorts: StateFlow<Boolean> = _blockYtShorts.asStateFlow()

    private val _blockYtVideos =
        MutableStateFlow(prefs.getBoolean(KEY_BLOCK_YT_VIDEOS, false))
    val blockYtVideos: StateFlow<Boolean> = _blockYtVideos.asStateFlow()

    private val _hasYtPin =
        MutableStateFlow(!prefs.getString(KEY_YT_PIN_HASH, null).isNullOrEmpty())
    val hasYtPin: StateFlow<Boolean> = _hasYtPin.asStateFlow()

    private val _siteShieldsPaused = MutableStateFlow(
        prefs.getStringSet(KEY_SITE_SHIELDS_PAUSED, emptySet())?.toSet() ?: emptySet()
    )
    val siteShieldsPaused: StateFlow<Set<String>> = _siteShieldsPaused.asStateFlow()

    private val _stats = MutableStateFlow(loadStats())
    val stats: StateFlow<ProtectionStats> = _stats.asStateFlow()

    private val _logs = MutableStateFlow<List<TrafficLogEntry>>(emptyList())
    val logs: StateFlow<List<TrafficLogEntry>> = _logs.asStateFlow()

    // Screen Time Blackhole Lock State
    private val _screenTimeEnabled =
        MutableStateFlow(prefs.getBoolean(KEY_SCREEN_TIME_ENABLED, false))
    val screenTimeEnabled: StateFlow<Boolean> = _screenTimeEnabled.asStateFlow()

    private val _screenTimeLimitMinutes =
        MutableStateFlow(prefs.getInt(KEY_SCREEN_TIME_LIMIT_MIN, 45))
    val screenTimeLimitMinutes: StateFlow<Int> = _screenTimeLimitMinutes.asStateFlow()

    private val _screenTimeBreakMinutes =
        MutableStateFlow(prefs.getInt(KEY_SCREEN_TIME_BREAK_MIN, 10))
    val screenTimeBreakMinutes: StateFlow<Int> = _screenTimeBreakMinutes.asStateFlow()

    private val _screenTimeUsedSeconds =
        MutableStateFlow(prefs.getInt(KEY_SCREEN_TIME_USED_SEC, 0))
    val screenTimeUsedSeconds: StateFlow<Int> = _screenTimeUsedSeconds.asStateFlow()

    private val _screenTimeLockUntilMs =
        MutableStateFlow(prefs.getLong(KEY_SCREEN_TIME_LOCK_UNTIL, 0L))
    val screenTimeLockUntilMs: StateFlow<Long> = _screenTimeLockUntilMs.asStateFlow()

    private val _screenTimeBypassUntilMs =
        MutableStateFlow(prefs.getLong(KEY_SCREEN_TIME_BYPASS_UNTIL, 0L))
    val screenTimeBypassUntilMs: StateFlow<Long> = _screenTimeBypassUntilMs.asStateFlow()

    private val _screenTimeBaselineSeconds =
        MutableStateFlow(prefs.getInt(KEY_SCREEN_TIME_BASELINE_SEC, 0))

    private val _screenTimeExtraSecondsToday =
        MutableStateFlow(loadScreenTimeExtraSecondsToday())
    val screenTimeExtraSecondsToday: StateFlow<Int> = _screenTimeExtraSecondsToday.asStateFlow()

    private val _phoneScreenTimeSnapshot =
        MutableStateFlow(PhoneScreenTimeSnapshot())
    val phoneScreenTimeSnapshot: StateFlow<PhoneScreenTimeSnapshot> = _phoneScreenTimeSnapshot.asStateFlow()

    private val _appTimeLimits = MutableStateFlow(loadAppTimeLimits())
    val appTimeLimits: StateFlow<List<AppTimeLimitRule>> = _appTimeLimits.asStateFlow()

    private val _blockedAppRule = MutableStateFlow<AppTimeLimitRule?>(null)
    val blockedAppRule: StateFlow<AppTimeLimitRule?> = _blockedAppRule.asStateFlow()

    private val _autoSkipYtAds = MutableStateFlow(prefs.getBoolean(KEY_AUTO_SKIP_YT_ADS, true))
    val autoSkipYtAds: StateFlow<Boolean> = _autoSkipYtAds.asStateFlow()

    private val _todos = MutableStateFlow(loadTodos())
    val todos: StateFlow<List<TodoItem>> = _todos.asStateFlow()

    private val _calendarEvents = MutableStateFlow(loadCalendarEvents())
    val calendarEvents: StateFlow<List<CalendarJournalEntry>> = _calendarEvents.asStateFlow()

    // Focus Tree Game, Daily >5h Unused Points & Sanctuary Store State
    private val _focusPoints = MutableStateFlow(prefs.getInt(KEY_FOCUS_POINTS, 0))
    val focusPoints: StateFlow<Int> = _focusPoints.asStateFlow()

    private val _ownedStoreItems = MutableStateFlow(loadOwnedStoreItems())
    val ownedStoreItems: StateFlow<Set<String>> = _ownedStoreItems.asStateFlow()

    private val _equippedSpeciesId =
        MutableStateFlow(prefs.getString(KEY_EQUIPPED_TREE_SPECIES, "species_aurora_oak") ?: "species_aurora_oak")
    val equippedSpeciesId: StateFlow<String> = _equippedSpeciesId.asStateFlow()

    private val _equippedAtmosphereId =
        MutableStateFlow(prefs.getString(KEY_EQUIPPED_ATMOSPHERE, "") ?: "")
    val equippedAtmosphereId: StateFlow<String> = _equippedAtmosphereId.asStateFlow()

    private val _equippedCompanionId =
        MutableStateFlow(prefs.getString(KEY_EQUIPPED_COMPANION, "") ?: "")
    val equippedCompanionId: StateFlow<String> = _equippedCompanionId.asStateFlow()

    private val _fertilizerActiveToday =
        MutableStateFlow(prefs.getString(KEY_FERTILIZER_DAY, "") == currentDayKey())
    val fertilizerActiveToday: StateFlow<Boolean> = _fertilizerActiveToday.asStateFlow()

    private val _dailyTreeHistory = MutableStateFlow(loadDailyTreeHistory())
    val dailyTreeHistory: StateFlow<List<DailyTreeRecord>> = _dailyTreeHistory.asStateFlow()

    private val _unusedMinutesToday = MutableStateFlow(0)
    val unusedMinutesToday: StateFlow<Int> = _unusedMinutesToday.asStateFlow()

    private val _todayTreeStage = MutableStateFlow(TreeGrowthStage.SEEDLING)
    val todayTreeStage: StateFlow<TreeGrowthStage> = _todayTreeStage.asStateFlow()

    private val _todayTreeGrowthFraction = MutableStateFlow(0.12f)
    val todayTreeGrowthFraction: StateFlow<Float> = _todayTreeGrowthFraction.asStateFlow()

    private val _dailyMotivationAnswer = MutableStateFlow(loadTodayMotivationAnswer())
    val dailyMotivationAnswer: StateFlow<String> = _dailyMotivationAnswer.asStateFlow()

    init {
        blockEngine.attachServiceMonitor(serviceMonitor)
        blockEngine.attachFirewallEngine(firewallEngine)
        serviceMonitor.loadInitial(
            rules = loadServiceWatchRules(),
            blockAllServices = prefs.getBoolean(KEY_BLOCK_ALL_SERVICES, false)
        )
        firewallEngine.loadInitial(
            config = loadFirewallConfig(),
            rules = loadFirewallAppRules()
        )
        firewallEngine.updateNetworkTransport(appContext)
        syncBlockEngine()
        loadBundled500kAsync()
        updateFocusTreeProgress()
        startScreenTimeTicker()
    }

    fun refreshPhoneScreenTimeNow() {
        try {
            val today = currentDayKey()
            if (prefs.getString(KEY_SCREEN_TIME_EXTRA_DAY, today) != today) {
                _screenTimeExtraSecondsToday.value = 0
                _screenTimeUsedSeconds.value = 0
                _screenTimeBypassUntilMs.value = 0L
                _fertilizerActiveToday.value = false
                _dailyMotivationAnswer.value = loadTodayMotivationAnswer()
                prefs.edit()
                    .putString(KEY_SCREEN_TIME_EXTRA_DAY, today)
                    .putInt(KEY_SCREEN_TIME_EXTRA_SEC, 0)
                    .putInt(KEY_SCREEN_TIME_USED_SEC, 0)
                    .putLong(KEY_SCREEN_TIME_BYPASS_UNTIL, 0L)
                    .apply()
                resetPerAppDailyExtensions(today)
            }

            val snap = ScreenTimeMonitor.queryTotalPhoneScreenTime(appContext)
            _phoneScreenTimeSnapshot.value = snap
            if (snap.hasUsagePermission) {
                val raw = snap.totalPhoneSecondsToday.toInt()
                val eval = ScreenTimeMonitor.evaluateScreenTimeWithExtension(
                    rawTotalTodaySeconds = raw,
                    baseLimitMinutes = _screenTimeLimitMinutes.value,
                    extraGrantedSecondsToday = _screenTimeExtraSecondsToday.value,
                    bypassUntilMs = _screenTimeBypassUntilMs.value,
                    nowMs = System.currentTimeMillis()
                )
                // Always preserve real cumulative OS phone screen time today
                _screenTimeUsedSeconds.value = eval.effectiveUsedSeconds
            }
            updateFocusTreeProgress()
        } catch (_: Throwable) {
        }
    }

    private fun startScreenTimeTicker() {
        ioScope.launch {
            val pm = runCatching { appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager }.getOrNull()
            var tickCount = 0
            refreshPhoneScreenTimeNow()
            while (isActive) {
                delay(1000L)
                try {
                    tickCount++
                    val now = System.currentTimeMillis()
                    if (tickCount % 5 == 0) {
                        refreshPhoneScreenTimeNow()
                    }
                    val lockUntil = _screenTimeLockUntilMs.value
                    if (lockUntil > 0L) {
                        if (now >= lockUntil) {
                            val snapNow = ScreenTimeMonitor.queryTotalPhoneScreenTime(appContext)
                            _phoneScreenTimeSnapshot.value = snapNow
                            val rawNow = if (snapNow.hasUsagePermission) snapNow.totalPhoneSecondsToday.toInt() else _screenTimeUsedSeconds.value
                            val baseLimitSec = _screenTimeLimitMinutes.value.coerceAtLeast(1) * 60
                            // Keep real cumulative usage AND grant a fresh window of limitMinutes (min 15m) access
                            val neededExtra = maxOf(rawNow, rawNow + 15 * 60 - baseLimitSec)
                            val nextExtra = maxOf(_screenTimeExtraSecondsToday.value, neededExtra)
                            _screenTimeLockUntilMs.value = 0L
                            _screenTimeExtraSecondsToday.value = nextExtra
                            _screenTimeUsedSeconds.value = rawNow
                            com.prismshield.adblocker.vpn.PrismScreenLockOverlayService.stop(appContext)
                            prefs.edit()
                                .putLong(KEY_SCREEN_TIME_LOCK_UNTIL, 0L)
                                .putString(KEY_SCREEN_TIME_EXTRA_DAY, currentDayKey())
                                .putInt(KEY_SCREEN_TIME_EXTRA_SEC, nextExtra)
                                .putInt(KEY_SCREEN_TIME_USED_SEC, rawNow)
                                .apply()
                            recordJournalSystemEvent("Screen Time Break Finished", "Phone time preserved at ${rawNow / 60}m • Extra access granted")
                        } else if (pm?.isInteractive != false) {
                            com.prismshield.adblocker.vpn.PrismScreenLockOverlayService.start(appContext)
                        }
                        continue
                    }

                    if (_screenTimeEnabled.value && (pm?.isInteractive != false)) {
                        val snap = _phoneScreenTimeSnapshot.value
                        val rawUsed = if (snap.hasUsagePermission) {
                            snap.totalPhoneSecondsToday.toInt()
                        } else {
                            _screenTimeUsedSeconds.value + 1
                        }

                        val eval = ScreenTimeMonitor.evaluateScreenTimeWithExtension(
                            rawTotalTodaySeconds = rawUsed,
                            baseLimitMinutes = _screenTimeLimitMinutes.value,
                            extraGrantedSecondsToday = _screenTimeExtraSecondsToday.value,
                            bypassUntilMs = _screenTimeBypassUntilMs.value,
                            nowMs = now
                        )

                        _screenTimeUsedSeconds.value = eval.effectiveUsedSeconds
                        if (eval.effectiveUsedSeconds % 5 == 0) {
                            prefs.edit().putInt(KEY_SCREEN_TIME_USED_SEC, eval.effectiveUsedSeconds).apply()
                        }

                        if (eval.isLimitReached) {
                            val breakMs = _screenTimeBreakMinutes.value.coerceIn(1, 240) * 60_000L
                            val targetUntil = now + breakMs
                            _screenTimeLockUntilMs.value = targetUntil
                            prefs.edit()
                                .putLong(KEY_SCREEN_TIME_LOCK_UNTIL, targetUntil)
                                .putInt(KEY_SCREEN_TIME_USED_SEC, eval.effectiveUsedSeconds)
                                .apply()
                            recordJournalSystemEvent(
                                "Screen Time Limit Reached",
                                "Blackhole lock started for ${_screenTimeBreakMinutes.value} min (${eval.effectiveUsedSeconds / 60}m used)"
                            )

                            com.prismshield.adblocker.vpn.PrismScreenLockOverlayService.start(appContext)
                            ScreenTimeMonitor.minimizeCurrentAppToHome(appContext)
                            delay(280L)
                            runCatching {
                                val lockIntent = Intent(appContext, com.prismshield.adblocker.ui.MainActivity::class.java).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                    putExtra(EXTRA_SCREEN_TIME_LOCK_TRIGGERED, true)
                                }
                                appContext.startActivity(lockIntent)
                            }
                        }
                    }

                    // Clean up unused check removed below

                    // Enforce Per-App Time Limits if user opens an exceeded app
                    if (pm?.isInteractive != false && _appTimeLimits.value.isNotEmpty() && _blockedAppRule.value == null) {
                        val fgPkg = if (tickCount % 2 == 0) {
                            ScreenTimeMonitor.queryTotalPhoneScreenTime(appContext).also { _phoneScreenTimeSnapshot.value = it }.currentForegroundPackage
                        } else {
                            _phoneScreenTimeSnapshot.value.currentForegroundPackage
                        }
                        if (!fgPkg.isNullOrBlank() && fgPkg != appContext.packageName) {
                            val exceeded = findExceededRuleForPackage(fgPkg)
                            if (exceeded != null) {
                                triggerBlockedAppLock(exceeded)
                            }
                        }
                    }
                    if (tickCount % 60 == 0) {
                        updateFocusTreeProgress(now)
                    }
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun setScreenTimeConfig(enabled: Boolean? = null, limitMinutes: Int? = null, breakMinutes: Int? = null) {
        val e = enabled ?: _screenTimeEnabled.value
        val l = (limitMinutes ?: _screenTimeLimitMinutes.value).coerceIn(1, 720)
        val b = (breakMinutes ?: _screenTimeBreakMinutes.value).coerceIn(1, 240)
        _screenTimeEnabled.value = e
        _screenTimeLimitMinutes.value = l
        _screenTimeBreakMinutes.value = b
        prefs.edit()
            .putBoolean(KEY_SCREEN_TIME_ENABLED, e)
            .putInt(KEY_SCREEN_TIME_LIMIT_MIN, l)
            .putInt(KEY_SCREEN_TIME_BREAK_MIN, b)
            .apply()
    }

    /**
     * Unlocks Screen Time lock cleanly with user-selected extra access (+5m / +15m / +30m / +60m, or 0 = disable today).
     * NEVER resets real cumulative device screen time back to 0 — instead extends today's allowed limit!
     */
    fun unlockScreenTimeWithPin(extraBypassMinutes: Int = 15) {
        val snap = ScreenTimeMonitor.queryTotalPhoneScreenTime(appContext)
        _phoneScreenTimeSnapshot.value = snap
        val rawNow = if (snap.hasUsagePermission) snap.totalPhoneSecondsToday.toInt() else _screenTimeUsedSeconds.value
        val today = currentDayKey()

        _screenTimeLockUntilMs.value = 0L
        _screenTimeUsedSeconds.value = rawNow
        com.prismshield.adblocker.vpn.PrismScreenLockOverlayService.stop(appContext)

        if (extraBypassMinutes <= 0) {
            _screenTimeEnabled.value = false
            _screenTimeBypassUntilMs.value = 0L
            prefs.edit()
                .putBoolean(KEY_SCREEN_TIME_ENABLED, false)
                .putLong(KEY_SCREEN_TIME_LOCK_UNTIL, 0L)
                .putLong(KEY_SCREEN_TIME_BYPASS_UNTIL, 0L)
                .putInt(KEY_SCREEN_TIME_USED_SEC, rawNow)
                .apply()
            recordJournalSystemEvent("Screen Time Disabled via PIN", "Turned off after ${rawNow / 60}m used today")
        } else {
            val baseLimitSec = _screenTimeLimitMinutes.value.coerceAtLeast(1) * 60
            val newExtra = ((rawNow + extraBypassMinutes * 60) - baseLimitSec).coerceAtLeast(_screenTimeExtraSecondsToday.value)
            val bypassUntil = System.currentTimeMillis() + extraBypassMinutes * 60_000L
            _screenTimeExtraSecondsToday.value = newExtra
            _screenTimeBypassUntilMs.value = bypassUntil
            prefs.edit()
                .putLong(KEY_SCREEN_TIME_LOCK_UNTIL, 0L)
                .putLong(KEY_SCREEN_TIME_BYPASS_UNTIL, bypassUntil)
                .putString(KEY_SCREEN_TIME_EXTRA_DAY, today)
                .putInt(KEY_SCREEN_TIME_EXTRA_SEC, newExtra)
                .putInt(KEY_SCREEN_TIME_USED_SEC, rawNow)
                .apply()
            recordJournalSystemEvent("Screen Time Extended (+${extraBypassMinutes}m)", "Device usage preserved at ${rawNow / 60}m")
        }
    }

    fun resetScreenTimeUsageAndLock() {
        unlockScreenTimeWithPin(extraBypassMinutes = 15)
        _screenTimeBypassUntilMs.value = 0L
        prefs.edit().putLong(KEY_SCREEN_TIME_BYPASS_UNTIL, 0L).apply()
    }

    fun setAutoSkipYtAds(enabled: Boolean) {
        _autoSkipYtAds.value = enabled
        prefs.edit().putBoolean(KEY_AUTO_SKIP_YT_ADS, enabled).apply()
    }

    fun findExceededRuleForPackage(packageName: String): AppTimeLimitRule? {
        val rule = _appTimeLimits.value.firstOrNull { it.packageName == packageName && it.enabled } ?: return null
        val usedSec = _phoneScreenTimeSnapshot.value.perAppSecondsToday[packageName] ?: 0L
        return if (ScreenTimeMonitor.isPerAppLimitExceeded(usedSec, rule)) rule else null
    }

    fun triggerBlockedAppLock(rule: AppTimeLimitRule) {
        _blockedAppRule.value = rule
        com.prismshield.adblocker.vpn.PrismScreenLockOverlayService.start(appContext)
        ScreenTimeMonitor.minimizeCurrentAppToHome(appContext)
        runCatching {
            val lockIntent = Intent(appContext, com.prismshield.adblocker.ui.MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(EXTRA_BLOCKED_APP_PKG, rule.packageName)
            }
            appContext.startActivity(lockIntent)
        }
    }

    fun dismissBlockedAppLock() {
        _blockedAppRule.value = null
        if (_screenTimeLockUntilMs.value <= System.currentTimeMillis()) {
            com.prismshield.adblocker.vpn.PrismScreenLockOverlayService.stop(appContext)
        }
    }

    fun clearAllLocksEmergency() {
        _screenTimeLockUntilMs.value = 0L
        _screenTimeEnabled.value = false
        _blockedAppRule.value = null
        prefs.edit()
            .putLong(KEY_SCREEN_TIME_LOCK_UNTIL, 0L)
            .putBoolean(KEY_SCREEN_TIME_ENABLED, false)
            .apply()
        com.prismshield.adblocker.vpn.PrismScreenLockOverlayService.stop(appContext)
        recordJournalSystemEvent("Emergency Stop Executed", "Stopped services, locks & active blockers")
    }

    fun isHomeLauncherControlEnabled(): Boolean {
        return runCatching {
            val comp = ComponentName(appContext, "com.prismshield.adblocker.HomeLauncherAlias")
            appContext.packageManager.getComponentEnabledSetting(comp) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        }.getOrDefault(false)
    }

    fun setHomeLauncherControlEnabled(enabled: Boolean) {
        runCatching {
            val comp = ComponentName(appContext, "com.prismshield.adblocker.HomeLauncherAlias")
            appContext.packageManager.setComponentEnabledSetting(
                comp,
                if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }

    fun upsertAppTimeLimit(packageName: String, appName: String, limitMinutes: Int) {
        val today = currentDayKey()
        val list = _appTimeLimits.value.toMutableList()
        val idx = list.indexOfFirst { it.packageName == packageName }
        val cleanLimit = limitMinutes.coerceIn(1, 720)
        if (idx >= 0) {
            list[idx] = list[idx].copy(
                appName = appName,
                limitMinutes = cleanLimit,
                enabled = true,
                unlockedForToday = false,
                dayKey = today
            )
        } else {
            list.add(
                0,
                AppTimeLimitRule(
                    packageName = packageName,
                    appName = appName,
                    limitMinutes = cleanLimit,
                    dayKey = today
                )
            )
        }
        saveAppTimeLimits(list)
    }

    fun toggleAppTimeLimitEnabled(packageName: String, enabled: Boolean) {
        val next = _appTimeLimits.value.map {
            if (it.packageName == packageName) it.copy(enabled = enabled) else it
        }
        saveAppTimeLimits(next)
    }

    fun deleteAppTimeLimit(packageName: String) {
        if (_blockedAppRule.value?.packageName == packageName) {
            _blockedAppRule.value = null
        }
        saveAppTimeLimits(_appTimeLimits.value.filterNot { it.packageName == packageName })
    }

    fun unlockBlockedAppWith3xPin(packageName: String, extraMinutes: Int = 15) {
        val snap = ScreenTimeMonitor.queryTotalPhoneScreenTime(appContext)
        _phoneScreenTimeSnapshot.value = snap
        val usedSec = (snap.perAppSecondsToday[packageName] ?: 0L).toInt()
        val today = currentDayKey()

        val next = _appTimeLimits.value.map { rule ->
            if (rule.packageName == packageName) {
                if (extraMinutes <= 0) {
                    rule.copy(unlockedForToday = true, dayKey = today)
                } else {
                    val baseLimitSec = rule.limitMinutes.coerceAtLeast(1) * 60
                    val neededExtra = ((usedSec + extraMinutes * 60) - baseLimitSec).coerceAtLeast(rule.extraGrantedSecondsToday)
                    rule.copy(extraGrantedSecondsToday = neededExtra, dayKey = today)
                }
            } else rule
        }
        saveAppTimeLimits(next)
        _blockedAppRule.value = null
        if (_screenTimeLockUntilMs.value <= System.currentTimeMillis()) {
            com.prismshield.adblocker.vpn.PrismScreenLockOverlayService.stop(appContext)
        }
        recordJournalSystemEvent(
            "App Unlocked via 3x PIN",
            if (extraMinutes <= 0) "$packageName unlocked today" else "$packageName extended +${extraMinutes}m"
        )
    }

    private fun resetPerAppDailyExtensions(today: String) {
        val updated = _appTimeLimits.value.map {
            if (it.dayKey != today) {
                it.copy(extraGrantedSecondsToday = 0, unlockedForToday = false, dayKey = today)
            } else it
        }
        if (updated != _appTimeLimits.value) {
            saveAppTimeLimits(updated)
        }
    }

    private fun loadScreenTimeExtraSecondsToday(): Int {
        val today = currentDayKey()
        val savedDay = prefs.getString(KEY_SCREEN_TIME_EXTRA_DAY, today)
        return if (savedDay == today) prefs.getInt(KEY_SCREEN_TIME_EXTRA_SEC, 0) else 0
    }

    private fun saveAppTimeLimits(list: List<AppTimeLimitRule>) {
        _appTimeLimits.value = list
        val arr = JSONArray()
        for (item in list) {
            arr.put(
                JSONObject().apply {
                    put("pkg", item.packageName)
                    put("name", item.appName)
                    put("limitMin", item.limitMinutes)
                    put("extraSec", item.extraGrantedSecondsToday)
                    put("dayKey", item.dayKey)
                    put("unlocked", item.unlockedForToday)
                    put("enabled", item.enabled)
                }
            )
        }
        prefs.edit().putString(KEY_APP_TIME_LIMITS_JSON, arr.toString()).apply()
    }

    private fun loadAppTimeLimits(): List<AppTimeLimitRule> {
        val raw = prefs.getString(KEY_APP_TIME_LIMITS_JSON, null) ?: return emptyList()
        val today = currentDayKey()
        val list = mutableListOf<AppTimeLimitRule>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val day = obj.optString("dayKey", today)
                val isToday = day == today
                list.add(
                    AppTimeLimitRule(
                        packageName = obj.getString("pkg"),
                        appName = obj.optString("name", obj.getString("pkg")),
                        limitMinutes = obj.optInt("limitMin", 15).coerceIn(1, 720),
                        extraGrantedSecondsToday = if (isToday) obj.optInt("extraSec", 0) else 0,
                        dayKey = today,
                        unlockedForToday = if (isToday) obj.optBoolean("unlocked", false) else false,
                        enabled = obj.optBoolean("enabled", true)
                    )
                )
            }
        } catch (_: Throwable) {
        }
        return list
    }

    private fun loadBundled500kAsync() {
        // Load AdsDomainList (1k domains) + URL patterns immediately, then 650k mega bundle
        try {
            appContext.assets.open("adsdomainlist_always.txt.gz").use { stream ->
                val adsSet = PackedSortedDomainSet.loadFromGzipStream(stream)
                blockEngine.setAdsDomainListSet(adsSet)
                _adsDomainListCount.value = adsSet.size
            }
        } catch (_: Exception) {
        }

        ioScope.launch {
            try {
                appContext.assets.open("ad_url_patterns.txt.gz").use { stream ->
                    val patterns = mutableListOf<String>()
                    GZIPInputStream(stream).bufferedReader().useLines { lines ->
                        lines.forEach { l ->
                            val clean = l.trim()
                            if (clean.isNotEmpty()) patterns.add(clean)
                        }
                    }
                    blockEngine.setAdUrlPatterns(patterns)
                }
            } catch (_: Exception) {
            }

            try {
                appContext.assets.open("blocklist_500k.txt.gz").use { stream ->
                    val packed = PackedSortedDomainSet.loadFromGzipStream(stream)
                    blockEngine.setBundledDomainSet(packed)
                    _bundled500kCount.value = packed.size
                }
            } catch (_: Exception) {
            }
        }
    }

    fun setShieldPinLockEnabled(enabled: Boolean) {
        _shieldPinLockEnabled.value = enabled
        prefs.edit().putBoolean(KEY_SHIELD_PIN_LOCK, enabled).apply()
    }

    fun setBundled500kEnabled(enabled: Boolean) {
        _bundled500kEnabled.value = enabled
        prefs.edit().putBoolean(KEY_BUNDLED_500K_ENABLED, enabled).apply()
        syncBlockEngine()
    }

    fun setBlockAllServices(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLOCK_ALL_SERVICES, enabled).apply()
        serviceMonitor.setBlockAllServices(enabled)
    }

    private fun syncBlockEngine() {
        blockEngine.updateConfiguration(
            customRules = _customRules.value,
            enabledCategories = _enabledCategories.value,
            shieldLevel = _shieldLevel.value,
            blockYtVideos = _blockYtVideos.value,
            blockYtShorts = _blockYtShorts.value,
            bundled500kEnabled = _bundled500kEnabled.value
        )
    }

    fun setBlockYtShorts(enabled: Boolean) {
        _blockYtShorts.value = enabled
        prefs.edit().putBoolean(KEY_BLOCK_YT_SHORTS, enabled).apply()
        syncBlockEngine()
    }

    fun setBlockYtVideos(enabled: Boolean) {
        _blockYtVideos.value = enabled
        prefs.edit().putBoolean(KEY_BLOCK_YT_VIDEOS, enabled).apply()
        syncBlockEngine()
    }

    fun setYtPin(pin: String): Boolean {
        if (!isValidTenDigitPin(pin)) return false
        val hash = sha256Hex(pin)
        prefs.edit().putString(KEY_YT_PIN_HASH, hash).apply()
        _hasYtPin.value = true
        return true
    }

    fun verifyYtPin(pin: String): Boolean {
        if (!isValidTenDigitPin(pin)) return false
        val savedHash = prefs.getString(KEY_YT_PIN_HASH, null) ?: return false
        return savedHash == sha256Hex(pin)
    }

    fun unlockAndDisableYtVideos(pin: String): Boolean {
        if (!verifyYtPin(pin)) return false
        setBlockYtVideos(false)
        return true
    }

    fun setVpnRunning(running: Boolean) {
        _isVpnRunning.value = running
        prefs.edit().putBoolean(KEY_WAS_VPN_ENABLED, running).apply()
        if (!running) {
            _isProtectionPaused.value = false
        }
    }

    fun wasVpnEnabledBeforeReboot(): Boolean = prefs.getBoolean(KEY_WAS_VPN_ENABLED, false)

    fun setProtectionPaused(paused: Boolean) {
        _isProtectionPaused.value = paused
    }

    fun setShieldLevel(level: ShieldLevel) {
        _shieldLevel.value = level
        prefs.edit().putString(KEY_SHIELD_LEVEL, level.name).apply()
        syncBlockEngine()
    }

    fun toggleCategory(category: RuleCategory, enabled: Boolean) {
        val next = _enabledCategories.value.toMutableSet()
        if (enabled) next.add(category) else next.remove(category)
        _enabledCategories.value = next
        prefs.edit().putStringSet(KEY_ENABLED_CATEGORIES, next.map { it.name }.toSet()).apply()
        syncBlockEngine()
    }

    fun addOrUpdateRule(
        domainInput: String,
        action: RuleAction,
        category: RuleCategory = RuleCategory.CUSTOM,
        note: String = "",
        existingId: String? = null
    ): Boolean {
        val parsed = DomainParser.normalizeSingle(domainInput) ?: return false
        val current = _customRules.value.toMutableList()
        val finalAction = if (domainInput.trim().startsWith("@@")) parsed.action else action

        if (existingId != null) {
            val idx = current.indexOfFirst { it.id == existingId }
            if (idx >= 0) {
                current[idx] = current[idx].copy(
                    domain = parsed.domain,
                    action = finalAction,
                    category = category,
                    note = note.trim()
                )
            }
        } else {
            val duplicateIdx = current.indexOfFirst { it.domain == parsed.domain }
            if (duplicateIdx >= 0) {
                current[duplicateIdx] = current[duplicateIdx].copy(
                    action = finalAction,
                    category = category,
                    enabled = true,
                    note = note.ifBlank { current[duplicateIdx].note }
                )
            } else {
                current.add(
                    0,
                    DomainRule(
                        id = UUID.randomUUID().toString(),
                        domain = parsed.domain,
                        action = finalAction,
                        category = category,
                        enabled = true,
                        note = note.trim()
                    )
                )
            }
        }
        saveCustomRules(current)
        return true
    }

    fun toggleRuleEnabled(ruleId: String) {
        val next = _customRules.value.map {
            if (it.id == ruleId) it.copy(enabled = !it.enabled) else it
        }
        saveCustomRules(next)
    }

    fun toggleRuleAction(ruleId: String) {
        val next = _customRules.value.map {
            if (it.id == ruleId) {
                it.copy(action = if (it.action == RuleAction.BLOCK) RuleAction.ALLOW else RuleAction.BLOCK)
            } else it
        }
        saveCustomRules(next)
    }

    fun deleteRule(ruleId: String) {
        saveCustomRules(_customRules.value.filterNot { it.id == ruleId })
    }

    fun clearCustomRules() {
        saveCustomRules(emptyList())
    }

    /**
     * Applies a bulk edit session: either merges into existing rules or replaces all custom rules.
     * Returns count of rules imported.
     */
    fun applyBulkEdit(
        rawText: String,
        replaceExisting: Boolean,
        defaultAction: RuleAction,
        category: RuleCategory,
        note: String = ""
    ): Int {
        val parsed = DomainParser.parseBulk(rawText)
        val baseList = if (replaceExisting) mutableListOf() else _customRules.value.toMutableList()
        val indexByDomain = HashMap<String, Int>(baseList.size)
        baseList.forEachIndexed { idx, rule -> indexByDomain[rule.domain] = idx }

        for (entry in parsed.entries) {
            val effectiveAction = if (entry.action == RuleAction.ALLOW) RuleAction.ALLOW else defaultAction
            val existingIdx = indexByDomain[entry.domain]
            if (existingIdx != null) {
                val old = baseList[existingIdx]
                baseList[existingIdx] = old.copy(
                    action = effectiveAction,
                    category = category,
                    enabled = true,
                    note = note.ifBlank { old.note }
                )
            } else {
                val newRule = DomainRule(
                    id = UUID.randomUUID().toString(),
                    domain = entry.domain,
                    action = effectiveAction,
                    category = category,
                    enabled = true,
                    note = note
                )
                indexByDomain[entry.domain] = baseList.size
                baseList.add(newRule)
            }
        }

        saveCustomRules(baseList)
        return parsed.entries.size
    }

    fun exportCustomRulesAsText(): String {
        val header = "# PrismShield Domain Rules Export\n# Prefix @@|| for Whitelist, plain domain for Block\n"
        val lines = _customRules.value.map { rule ->
            val prefix = if (rule.action == RuleAction.ALLOW) "@@||" else ""
            val suffix = if (rule.action == RuleAction.ALLOW) "^" else ""
            val disabledComment = if (!rule.enabled) "# [DISABLED] " else ""
            val noteComment = if (rule.note.isNotBlank()) " # ${rule.note}" else ""
            "$disabledComment$prefix${rule.domain}$suffix$noteComment"
        }
        return header + lines.joinToString("\n")
    }

    fun selectDnsProvider(provider: DnsProvider) {
        _selectedDnsProvider.value = provider
        _useCustomDns.value = false
        prefs.edit()
            .putString(KEY_DNS_PROVIDER_ID, provider.id)
            .putBoolean(KEY_USE_CUSTOM_DNS, false)
            .apply()
    }

    fun setCustomDns(ip: String, enabled: Boolean) {
        _customDnsIp.value = ip.trim()
        _useCustomDns.value = enabled && ip.isNotBlank()
        prefs.edit()
            .putString(KEY_CUSTOM_DNS_IP, _customDnsIp.value)
            .putBoolean(KEY_USE_CUSTOM_DNS, _useCustomDns.value)
            .apply()
    }

    fun setUseDoh(enabled: Boolean) {
        _useDoh.value = enabled
        prefs.edit().putBoolean(KEY_USE_DOH, enabled).apply()
    }

    fun setAutoStartOnBoot(enabled: Boolean) {
        _autoStartOnBoot.value = enabled
        prefs.edit().putBoolean(KEY_AUTO_START_BOOT, enabled).apply()
    }

    fun toggleAppBypass(packageName: String) {
        val next = _bypassedApps.value.toMutableSet()
        if (next.contains(packageName)) next.remove(packageName) else next.add(packageName)
        _bypassedApps.value = next
        prefs.edit().putStringSet(KEY_BYPASSED_APPS, next).apply()
    }

    fun setBrowserSetting(
        cosmetic: Boolean? = null,
        stripParams: Boolean? = null,
        upgradeHttps: Boolean? = null,
        blockPopups: Boolean? = null,
        antiFingerprint: Boolean? = null
    ) {
        val editor = prefs.edit()
        cosmetic?.let {
            _browserCosmeticFiltering.value = it
            editor.putBoolean(KEY_BROWSER_COSMETIC, it)
        }
        stripParams?.let {
            _browserStripTrackingParams.value = it
            editor.putBoolean(KEY_BROWSER_STRIP_PARAMS, it)
        }
        upgradeHttps?.let {
            _browserUpgradeHttps.value = it
            editor.putBoolean(KEY_BROWSER_HTTPS_UPGRADE, it)
        }
        blockPopups?.let {
            _browserBlockPopups.value = it
            editor.putBoolean(KEY_BROWSER_BLOCK_POPUPS, it)
        }
        antiFingerprint?.let {
            _browserAntiFingerprint.value = it
            editor.putBoolean(KEY_BROWSER_FINGERPRINT, it)
        }
        editor.apply()
    }

    fun toggleSiteShieldPaused(host: String) {
        val clean = host.trim().lowercase()
        if (clean.isEmpty()) return
        val next = _siteShieldsPaused.value.toMutableSet()
        if (next.contains(clean)) next.remove(clean) else next.add(clean)
        _siteShieldsPaused.value = next
        prefs.edit().putStringSet(KEY_SITE_SHIELDS_PAUSED, next).apply()
    }

    fun isSiteShieldPaused(host: String): Boolean {
        val clean = host.trim().lowercase()
        return _siteShieldsPaused.value.contains(clean)
    }

    @Synchronized
    fun recordTrafficEvent(
        domain: String,
        decision: TrafficDecision,
        reason: String,
        latencyMs: Int,
        source: TrafficSource,
        queryType: String = "A"
    ) {
        val now = System.currentTimeMillis()
        val entry = TrafficLogEntry(
            id = logIdGen.incrementAndGet(),
            timestamp = now,
            domain = domain,
            decision = decision,
            reason = reason,
            latencyMs = latencyMs,
            source = source,
            queryType = queryType
        )
        val currentLogs = _logs.value
        val updatedLogs = ArrayList<TrafficLogEntry>(minOf(currentLogs.size + 1, MAX_LOGS))
        updatedLogs.add(entry)
        for (i in 0 until minOf(currentLogs.size, MAX_LOGS - 1)) {
            updatedLogs.add(currentLogs[i])
        }
        _logs.value = updatedLogs
        serviceMonitor.enqueueObservation(domain, decision == TrafficDecision.BLOCKED)

        // Update stats
        val todayKey = currentDayKey()
        val savedDayKey = prefs.getString(KEY_STATS_DAY, todayKey)
        val oldStats = _stats.value
        val resetToday = savedDayKey != todayKey
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
        val buckets = (if (resetToday) List(24) { 0 } else oldStats.hourlyBuckets).toMutableList()
        val topDomains = oldStats.topBlockedDomains.toMutableMap()

        var blocked = oldStats.blockedCount
        var blockedToday = if (resetToday) 0L else oldStats.blockedToday
        var cached = oldStats.cachedCount
        var bytesSaved = oldStats.estimatedBytesSaved

        when (decision) {
            TrafficDecision.BLOCKED -> {
                blocked++
                blockedToday++
                bytesSaved += ESTIMATED_AD_BYTES_PER_BLOCK
                buckets[hour] = buckets[hour] + 1
                val cleanDomain = domain.lowercase()
                topDomains[cleanDomain] = (topDomains[cleanDomain] ?: 0) + 1
                // Keep top 40 tracked domains to bound memory
                if (topDomains.size > 40) {
                    val trimmed = topDomains.entries
                        .sortedByDescending { it.value }
                        .take(30)
                        .associate { it.key to it.value }
                    topDomains.clear()
                    topDomains.putAll(trimmed)
                }
            }
            TrafficDecision.CACHED -> cached++
            else -> {}
        }

        val nextStats = ProtectionStats(
            totalQueries = oldStats.totalQueries + 1,
            blockedCount = blocked,
            blockedToday = blockedToday,
            cachedCount = cached,
            estimatedBytesSaved = bytesSaved,
            hourlyBuckets = buckets,
            topBlockedDomains = topDomains
        )
        _stats.value = nextStats
        persistStatsThrottled(nextStats, todayKey)
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    fun resetStats() {
        val empty = ProtectionStats()
        _stats.value = empty
        saveStats(empty, currentDayKey())
    }

    private var lastStatsPersistTime = 0L

    private fun persistStatsThrottled(stats: ProtectionStats, dayKey: String) {
        val now = System.currentTimeMillis()
        if (now - lastStatsPersistTime > 3000L) {
            lastStatsPersistTime = now
            saveStats(stats, dayKey)
        }
    }

    private fun saveStats(stats: ProtectionStats, dayKey: String) {
        val topJson = JSONObject()
        stats.topBlockedDomains.forEach { (k, v) -> topJson.put(k, v) }
        prefs.edit()
            .putString(KEY_STATS_DAY, dayKey)
            .putLong(KEY_TOTAL_QUERIES, stats.totalQueries)
            .putLong(KEY_BLOCKED_COUNT, stats.blockedCount)
            .putLong(KEY_BLOCKED_TODAY, stats.blockedToday)
            .putLong(KEY_CACHED_COUNT, stats.cachedCount)
            .putLong(KEY_BYTES_SAVED, stats.estimatedBytesSaved)
            .putString(KEY_HOURLY_BUCKETS, stats.hourlyBuckets.joinToString(","))
            .putString(KEY_TOP_DOMAINS, topJson.toString())
            .apply()
    }

    private fun loadStats(): ProtectionStats {
        val todayKey = currentDayKey()
        val savedDay = prefs.getString(KEY_STATS_DAY, todayKey)
        val isSameDay = savedDay == todayKey
        val bucketsRaw = prefs.getString(KEY_HOURLY_BUCKETS, "") ?: ""
        val buckets = if (isSameDay && bucketsRaw.isNotEmpty()) {
            bucketsRaw.split(",").mapNotNull { it.toIntOrNull() }.let {
                if (it.size == 24) it else List(24) { 0 }
            }
        } else {
            List(24) { 0 }
        }
        val topMap = mutableMapOf<String, Int>()
        val topRaw = prefs.getString(KEY_TOP_DOMAINS, "{}") ?: "{}"
        try {
            val obj = JSONObject(topRaw)
            obj.keys().forEach { key -> topMap[key] = obj.optInt(key, 0) }
        } catch (_: Exception) {
        }
        return ProtectionStats(
            totalQueries = prefs.getLong(KEY_TOTAL_QUERIES, 0L),
            blockedCount = prefs.getLong(KEY_BLOCKED_COUNT, 0L),
            blockedToday = if (isSameDay) prefs.getLong(KEY_BLOCKED_TODAY, 0L) else 0L,
            cachedCount = prefs.getLong(KEY_CACHED_COUNT, 0L),
            estimatedBytesSaved = prefs.getLong(KEY_BYTES_SAVED, 0L),
            hourlyBuckets = buckets,
            topBlockedDomains = topMap
        )
    }

    private fun saveCustomRules(rules: List<DomainRule>) {
        _customRules.value = rules
        val arr = JSONArray()
        for (rule in rules) {
            val obj = JSONObject().apply {
                put("id", rule.id)
                put("domain", rule.domain)
                put("action", rule.action.name)
                put("category", rule.category.name)
                put("enabled", rule.enabled)
                put("note", rule.note)
                put("createdAt", rule.createdAt)
            }
            arr.put(obj)
        }
        prefs.edit().putString(KEY_CUSTOM_RULES, arr.toString()).apply()
        syncBlockEngine()
    }

    private fun loadCustomRules(): List<DomainRule> {
        val raw = prefs.getString(KEY_CUSTOM_RULES, null)
        if (raw == null) {
            // Seed helpful starter custom examples so the edit list feels alive immediately
            return listOf(
                DomainRule(
                    id = "seed-1",
                    domain = "*.doubleclick.net",
                    action = RuleAction.BLOCK,
                    category = RuleCategory.ADS,
                    enabled = true,
                    note = "Google DoubleClick Ad Network"
                ),
                DomainRule(
                    id = "seed-2",
                    domain = "ads.youtube.com",
                    action = RuleAction.BLOCK,
                    category = RuleCategory.ADS,
                    enabled = true,
                    note = "YouTube Ad Delivery"
                ),
                DomainRule(
                    id = "seed-3",
                    domain = "pixel.facebook.com",
                    action = RuleAction.BLOCK,
                    category = RuleCategory.TRACKERS,
                    enabled = true,
                    note = "Meta Tracking Pixel"
                )
            )
        }
        val list = mutableListOf<DomainRule>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val action = runCatching { RuleAction.valueOf(obj.getString("action")) }
                    .getOrDefault(RuleAction.BLOCK)
                val category = runCatching { RuleCategory.valueOf(obj.getString("category")) }
                    .getOrDefault(RuleCategory.CUSTOM)
                list.add(
                    DomainRule(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        domain = obj.getString("domain"),
                        action = action,
                        category = category,
                        enabled = obj.optBoolean("enabled", true),
                        note = obj.optString("note", ""),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
        } catch (_: Exception) {
        }
        return list
    }

    private fun loadShieldLevel(): ShieldLevel {
        val name = prefs.getString(KEY_SHIELD_LEVEL, ShieldLevel.AGGRESSIVE.name)
        return runCatching { ShieldLevel.valueOf(name ?: "") }.getOrDefault(ShieldLevel.AGGRESSIVE)
    }

    private fun loadEnabledCategories(): Set<RuleCategory> {
        val saved = prefs.getStringSet(KEY_ENABLED_CATEGORIES, null)
            ?: return setOf(
                RuleCategory.ADS,
                RuleCategory.TRACKERS,
                RuleCategory.MALWARE,
                RuleCategory.OEM_TELEMETRY
            )
        return saved.mapNotNull { runCatching { RuleCategory.valueOf(it) }.getOrNull() }.toSet()
    }

    private fun loadDnsProvider(): DnsProvider {
        val id = prefs.getString(KEY_DNS_PROVIDER_ID, "cloudflare")
        return DnsProvider.PRESETS.firstOrNull { it.id == id } ?: DnsProvider.PRESETS.first()
    }

    private fun saveServiceWatchRules(rules: List<ServiceWatchRule>) {
        val arr = JSONArray()
        for (rule in rules) {
            val obj = JSONObject().apply {
                put("id", rule.id)
                put("name", rule.name)
                put("patterns", JSONArray(rule.patterns))
                put("mode", rule.mode.name)
                put("note", rule.note)
            }
            arr.put(obj)
        }
        prefs.edit().putString(KEY_SERVICE_WATCH_RULES, arr.toString()).apply()
    }

    private fun loadServiceWatchRules(): List<ServiceWatchRule> {
        val raw = prefs.getString(KEY_SERVICE_WATCH_RULES, null)
            ?: return ServiceMonitorEngine.defaultServiceWatchRules()
        val list = mutableListOf<ServiceWatchRule>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val patternsArr = obj.optJSONArray("patterns")
                val patterns = mutableListOf<String>()
                if (patternsArr != null) {
                    for (j in 0 until patternsArr.length()) {
                        patterns.add(patternsArr.getString(j))
                    }
                }
                val mode = runCatching { ServiceWatchMode.valueOf(obj.getString("mode")) }
                    .getOrDefault(ServiceWatchMode.OBSERVE_ONLY)
                list.add(
                    ServiceWatchRule(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        name = obj.getString("name"),
                        patterns = patterns,
                        mode = mode,
                        note = obj.optString("note", "")
                    )
                )
            }
        } catch (_: Exception) {
        }
        return list
    }

    private fun saveFirewallState() {
        val cfg = firewallEngine.config.value
        val cfgJson = JSONObject().apply {
            put("lockdown", cfg.lockdownMode)
            put("riskyTlds", cfg.blockRiskyTlds)
            put("ddns", cfg.blockDynamicDnsC2)
        }
        val arr = JSONArray()
        for (rule in firewallEngine.appRules.value) {
            arr.put(
                JSONObject().apply {
                    put("pkg", rule.packageName)
                    put("name", rule.appName)
                    put("uid", rule.uid)
                    put("wifi", rule.blockWifi)
                    put("cell", rule.blockCellular)
                    put("all", rule.blockAll)
                    put("count", rule.blockedCount)
                }
            )
        }
        prefs.edit()
            .putString(KEY_FIREWALL_CONFIG, cfgJson.toString())
            .putString(KEY_FIREWALL_APP_RULES, arr.toString())
            .apply()
    }

    private fun loadFirewallConfig(): FirewallConfig {
        val raw = prefs.getString(KEY_FIREWALL_CONFIG, null) ?: return FirewallConfig()
        return try {
            val obj = JSONObject(raw)
            FirewallConfig(
                lockdownMode = obj.optBoolean("lockdown", false),
                blockRiskyTlds = obj.optBoolean("riskyTlds", true),
                blockDynamicDnsC2 = obj.optBoolean("ddns", false)
            )
        } catch (_: Exception) {
            FirewallConfig()
        }
    }

    private fun loadFirewallAppRules(): List<AppFirewallRule> {
        val raw = prefs.getString(KEY_FIREWALL_APP_RULES, null) ?: return emptyList()
        val list = mutableListOf<AppFirewallRule>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    AppFirewallRule(
                        packageName = obj.getString("pkg"),
                        appName = obj.optString("name", obj.getString("pkg")),
                        uid = obj.optInt("uid", -1),
                        blockWifi = obj.optBoolean("wifi", false),
                        blockCellular = obj.optBoolean("cell", false),
                        blockAll = obj.optBoolean("all", false),
                        blockedCount = obj.optLong("count", 0L)
                    )
                )
            }
        } catch (_: Exception) {
        }
        return list
    }

    // Todos & Full Calendar Journal CRUD
    fun addOrUpdateTodo(
        title: String,
        dateKey: String,
        timeLabel: String = "",
        priority: TodoPriority = TodoPriority.NORMAL,
        note: String = "",
        existingId: String? = null
    ) {
        if (title.isBlank()) return
        val list = _todos.value.toMutableList()
        if (existingId != null) {
            val idx = list.indexOfFirst { it.id == existingId }
            if (idx >= 0) {
                list[idx] = list[idx].copy(
                    title = title.trim(),
                    dateKey = dateKey,
                    timeLabel = timeLabel.trim(),
                    priority = priority,
                    note = note.trim()
                )
            }
        } else {
            list.add(
                0,
                TodoItem(
                    id = UUID.randomUUID().toString(),
                    title = title.trim(),
                    dateKey = dateKey,
                    timeLabel = timeLabel.trim(),
                    priority = priority,
                    note = note.trim()
                )
            )
        }
        saveTodos(list)
    }

    fun toggleTodoCompleted(id: String) {
        var completedTitle: String? = null
        var completedDate: String? = null
        val next = _todos.value.map { item ->
            if (item.id == id) {
                val nowDone = !item.completed
                if (nowDone) {
                    completedTitle = item.title
                    completedDate = item.dateKey
                }
                item.copy(completed = nowDone)
            } else item
        }
        saveTodos(next)
        if (completedTitle != null && completedDate != null) {
            addJournalEntry(
                title = "Completed: $completedTitle",
                details = "Marked done in Todos",
                dateKey = completedDate!!,
                type = JournalEntryType.TASK_DONE
            )
        }
    }

    fun deleteTodo(id: String) {
        saveTodos(_todos.value.filterNot { it.id == id })
    }

    fun addJournalEntry(
        title: String,
        details: String = "",
        dateKey: String = currentDayKey(),
        type: JournalEntryType = JournalEntryType.USER_NOTE
    ) {
        if (title.isBlank()) return
        val list = _calendarEvents.value.toMutableList()
        list.add(
            0,
            CalendarJournalEntry(
                id = UUID.randomUUID().toString(),
                dateKey = dateKey,
                timestamp = System.currentTimeMillis(),
                title = title.trim(),
                details = details.trim(),
                type = type
            )
        )
        saveCalendarEvents(list.take(400))
    }

    fun recordJournalSystemEvent(title: String, details: String = "") {
        addJournalEntry(title = title, details = details, dateKey = currentDayKey(), type = JournalEntryType.SYSTEM_EVENT)
    }

    fun deleteJournalEntry(id: String) {
        saveCalendarEvents(_calendarEvents.value.filterNot { it.id == id })
    }

    private fun saveTodos(list: List<TodoItem>) {
        _todos.value = list
        val arr = JSONArray()
        for (item in list) {
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("dateKey", item.dateKey)
                    put("timeLabel", item.timeLabel)
                    put("priority", item.priority.name)
                    put("completed", item.completed)
                    put("note", item.note)
                    put("createdAt", item.createdAt)
                }
            )
        }
        prefs.edit().putString(KEY_TODOS_JSON, arr.toString()).apply()
    }

    private fun loadTodos(): List<TodoItem> {
        val raw = prefs.getString(KEY_TODOS_JSON, null) ?: return emptyList()
        val list = mutableListOf<TodoItem>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val p = runCatching { TodoPriority.valueOf(obj.optString("priority", "NORMAL")) }
                    .getOrDefault(TodoPriority.NORMAL)
                list.add(
                    TodoItem(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        title = obj.getString("title"),
                        dateKey = obj.optString("dateKey", currentDayKey()),
                        timeLabel = obj.optString("timeLabel", ""),
                        priority = p,
                        completed = obj.optBoolean("completed", false),
                        note = obj.optString("note", ""),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
        } catch (_: Exception) {
        }
        return list
    }

    private fun saveCalendarEvents(list: List<CalendarJournalEntry>) {
        _calendarEvents.value = list
        val arr = JSONArray()
        for (e in list) {
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("dateKey", e.dateKey)
                    put("timestamp", e.timestamp)
                    put("title", e.title)
                    put("details", e.details)
                    put("type", e.type.name)
                }
            )
        }
        prefs.edit().putString(KEY_CALENDAR_EVENTS_JSON, arr.toString()).apply()
    }

    private fun loadCalendarEvents(): List<CalendarJournalEntry> {
        val raw = prefs.getString(KEY_CALENDAR_EVENTS_JSON, null) ?: return emptyList()
        val list = mutableListOf<CalendarJournalEntry>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val t = runCatching { JournalEntryType.valueOf(obj.optString("type", "USER_NOTE")) }
                    .getOrDefault(JournalEntryType.USER_NOTE)
                list.add(
                    CalendarJournalEntry(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        dateKey = obj.optString("dateKey", currentDayKey()),
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                        title = obj.getString("title"),
                        details = obj.optString("details", ""),
                        type = t
                    )
                )
            }
        } catch (_: Exception) {
        }
        return list
    }

    fun updateFocusTreeProgress(nowMs: Long = System.currentTimeMillis()) {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))
        val elapsedMinutesToday = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val usedMinutesToday = (_screenTimeUsedSeconds.value / 60).coerceIn(0, 1440)
        val unusedMinutes = FocusTreeGameEngine.computeUnusedMinutes(elapsedMinutesToday, usedMinutesToday)
        val fertilized = prefs.getString(KEY_FERTILIZER_DAY, "") == today
        if (_fertilizerActiveToday.value != fertilized) {
            _fertilizerActiveToday.value = fertilized
        }

        val stage = FocusTreeGameEngine.stageForActivity(unusedMinutes, usedMinutesToday, fertilized)
        val growthFraction = FocusTreeGameEngine.computeGrowthFraction(unusedMinutes, usedMinutesToday, fertilized)
        _unusedMinutesToday.value = unusedMinutes
        _todayTreeStage.value = stage
        _todayTreeGrowthFraction.value = growthFraction

        val earnedForUnused = FocusTreeGameEngine.calculateDailyPointsForUnused(unusedMinutes)
        val history = _dailyTreeHistory.value.toMutableList()
        val existingIdx = history.indexOfFirst { it.dateKey == today }
        val prevAwardedToday = if (existingIdx >= 0) history[existingIdx].pointsAwarded else 0
        val effectiveAwardedToday = maxOf(prevAwardedToday, earnedForUnused)

        if (earnedForUnused > prevAwardedToday) {
            val delta = earnedForUnused - prevAwardedToday
            val updatedBalance = _focusPoints.value + delta
            _focusPoints.value = updatedBalance
            prefs.edit().putInt(KEY_FOCUS_POINTS, updatedBalance).apply()
            if (prevAwardedToday == 0) {
                recordJournalSystemEvent(
                    "Focus Tree 5h+ Reward (+$delta pts)",
                    "Passed 5 hrs unused today (${unusedMinutes / 60}h ${unusedMinutes % 60}m away from screen)"
                )
            }
        }

        val todayRecord = DailyTreeRecord(
            dateKey = today,
            usedMinutes = usedMinutesToday,
            unusedMinutes = unusedMinutes,
            stageLevel = stage.level,
            speciesId = _equippedSpeciesId.value,
            pointsAwarded = effectiveAwardedToday,
            growthPercent = (growthFraction * 100f).toInt().coerceIn(8, 100)
        )
        if (existingIdx >= 0) {
            history[existingIdx] = todayRecord
        } else {
            history.add(0, todayRecord)
        }
        saveDailyTreeHistory(history.take(90))
    }

    fun purchaseOrEquipStoreItem(item: FocusStoreItem): String {
        val owned = _ownedStoreItems.value
        val alreadyOwned = !item.isConsumable && (item.cost == 0 || item.id in owned)

        if (alreadyOwned) {
            equipStoreItem(item)
            return when (item.category) {
                StoreItemCategory.TREE_SPECIES -> "Planted ${item.name}"
                StoreItemCategory.ATMOSPHERE ->
                    if (_equippedAtmosphereId.value == item.id) "Activated ${item.name}" else "Turned off ${item.name}"
                StoreItemCategory.COMPANION ->
                    if (_equippedCompanionId.value == item.id) "Invited ${item.name}" else "Resting ${item.name}"
                StoreItemCategory.POWERUP -> "${item.name} ready"
            }
        }

        val currentPts = _focusPoints.value
        if (currentPts < item.cost) {
            val need = item.cost - currentPts
            return "Need $need more pts (reach 5+ hrs unused in a day to earn Focus Points)"
        }

        val nextPts = currentPts - item.cost
        _focusPoints.value = nextPts
        prefs.edit().putInt(KEY_FOCUS_POINTS, nextPts).apply()

        if (!item.isConsumable) {
            val nextOwned = owned + item.id
            _ownedStoreItems.value = nextOwned
            prefs.edit().putStringSet(KEY_OWNED_STORE_ITEMS, nextOwned).apply()
            equipStoreItem(item, forceEnable = true)
        } else {
            when (item.id) {
                "perk_sun_fertilizer" -> {
                    val today = currentDayKey()
                    _fertilizerActiveToday.value = true
                    prefs.edit().putString(KEY_FERTILIZER_DAY, today).apply()
                    updateFocusTreeProgress()
                }
                else -> {
                    val nextOwned = owned + item.id
                    _ownedStoreItems.value = nextOwned
                    prefs.edit().putStringSet(KEY_OWNED_STORE_ITEMS, nextOwned).apply()
                }
            }
        }
        recordJournalSystemEvent("Store Purchase: ${item.name}", "Spent ${item.cost} Focus Points")
        return "Bought ${item.name} (-${item.cost} pts)"
    }

    private fun equipStoreItem(item: FocusStoreItem, forceEnable: Boolean = false) {
        when (item.category) {
            StoreItemCategory.TREE_SPECIES -> {
                _equippedSpeciesId.value = item.id
                prefs.edit().putString(KEY_EQUIPPED_TREE_SPECIES, item.id).apply()
                updateFocusTreeProgress()
            }
            StoreItemCategory.ATMOSPHERE -> {
                val next = if (!forceEnable && _equippedAtmosphereId.value == item.id) "" else item.id
                _equippedAtmosphereId.value = next
                prefs.edit().putString(KEY_EQUIPPED_ATMOSPHERE, next).apply()
            }
            StoreItemCategory.COMPANION -> {
                val next = if (!forceEnable && _equippedCompanionId.value == item.id) "" else item.id
                _equippedCompanionId.value = next
                prefs.edit().putString(KEY_EQUIPPED_COMPANION, next).apply()
            }
            StoreItemCategory.POWERUP -> {}
        }
    }

    fun saveTodayMotivationAnswer(answer: String) {
        val clean = answer.trim()
        val today = currentDayKey()
        _dailyMotivationAnswer.value = clean
        prefs.edit()
            .putString(KEY_DAILY_MOTIVATION_DAY, today)
            .putString(KEY_DAILY_MOTIVATION_ANSWER, clean)
            .apply()
        if (clean.isNotEmpty()) {
            val prompt = DailyMotivationEngine.todayPrompt()
            addJournalEntry(
                title = "Daily Reflection: ${prompt.category}",
                details = "${prompt.question} -> $clean",
                dateKey = today,
                type = JournalEntryType.USER_NOTE
            )
        }
    }

    private fun loadTodayMotivationAnswer(): String {
        val today = currentDayKey()
        val savedDay = prefs.getString(KEY_DAILY_MOTIVATION_DAY, "")
        return if (savedDay == today) prefs.getString(KEY_DAILY_MOTIVATION_ANSWER, "") ?: "" else ""
    }

    private fun loadOwnedStoreItems(): Set<String> {
        val saved = prefs.getStringSet(KEY_OWNED_STORE_ITEMS, emptySet())?.toSet() ?: emptySet()
        return saved + "species_aurora_oak"
    }

    private fun saveDailyTreeHistory(list: List<DailyTreeRecord>) {
        _dailyTreeHistory.value = list
        val arr = JSONArray()
        for (r in list) {
            arr.put(
                JSONObject().apply {
                    put("dateKey", r.dateKey)
                    put("usedMin", r.usedMinutes)
                    put("unusedMin", r.unusedMinutes)
                    put("stageLevel", r.stageLevel)
                    put("speciesId", r.speciesId)
                    put("pointsAwarded", r.pointsAwarded)
                    put("growthPercent", r.growthPercent)
                }
            )
        }
        prefs.edit().putString(KEY_DAILY_TREE_HISTORY_JSON, arr.toString()).apply()
    }

    private fun loadDailyTreeHistory(): List<DailyTreeRecord> {
        val raw = prefs.getString(KEY_DAILY_TREE_HISTORY_JSON, null) ?: return emptyList()
        val list = mutableListOf<DailyTreeRecord>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    DailyTreeRecord(
                        dateKey = obj.getString("dateKey"),
                        usedMinutes = obj.optInt("usedMin", 0),
                        unusedMinutes = obj.optInt("unusedMin", 0),
                        stageLevel = obj.optInt("stageLevel", 0),
                        speciesId = obj.optString("speciesId", "species_aurora_oak"),
                        pointsAwarded = obj.optInt("pointsAwarded", 0),
                        growthPercent = obj.optInt("growthPercent", 10)
                    )
                )
            }
        } catch (_: Exception) {
        }
        return list
    }

    private fun currentDayKey(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    companion object {
        private const val MAX_LOGS = 400
        private const val ESTIMATED_AD_BYTES_PER_BLOCK = 48_000L // ~48 KB avg ad payload + tracker script

        private const val KEY_WAS_VPN_ENABLED = "was_vpn_enabled"
        private const val KEY_SHIELD_LEVEL = "shield_level"
        private const val KEY_ENABLED_CATEGORIES = "enabled_categories"
        private const val KEY_CUSTOM_RULES = "custom_rules_json"
        private const val KEY_DNS_PROVIDER_ID = "dns_provider_id"
        private const val KEY_CUSTOM_DNS_IP = "custom_dns_ip"
        private const val KEY_USE_CUSTOM_DNS = "use_custom_dns"
        private const val KEY_USE_DOH = "use_doh"
        private const val KEY_AUTO_START_BOOT = "auto_start_boot"
        private const val KEY_BYPASSED_APPS = "bypassed_apps"
        private const val KEY_BROWSER_COSMETIC = "browser_cosmetic"
        private const val KEY_BROWSER_STRIP_PARAMS = "browser_strip_params"
        private const val KEY_BROWSER_HTTPS_UPGRADE = "browser_https_upgrade"
        private const val KEY_BROWSER_BLOCK_POPUPS = "browser_block_popups"
        private const val KEY_BROWSER_FINGERPRINT = "browser_fingerprint"
        private const val KEY_BLOCK_YT_SHORTS = "block_yt_shorts"
        private const val KEY_BLOCK_YT_VIDEOS = "block_yt_videos"
        const val EXTRA_SCREEN_TIME_LOCK_TRIGGERED = "extra_screen_time_lock_triggered"
        const val EXTRA_BLOCKED_APP_PKG = "extra_blocked_app_pkg"
        private const val KEY_YT_PIN_HASH = "yt_pin_sha256"
        private const val KEY_AUTO_SKIP_YT_ADS = "auto_skip_yt_ads"
        private const val KEY_SCREEN_TIME_EXTRA_SEC = "screen_time_extra_sec_today"
        private const val KEY_SCREEN_TIME_EXTRA_DAY = "screen_time_extra_day"
        private const val KEY_APP_TIME_LIMITS_JSON = "app_time_limits_json"
        private const val KEY_SITE_SHIELDS_PAUSED = "site_shields_paused"
        private const val KEY_BUNDLED_500K_ENABLED = "bundled_500k_enabled"
        private const val KEY_SERVICE_WATCH_RULES = "service_watch_rules_json"
        private const val KEY_BLOCK_ALL_SERVICES = "block_all_services"
        private const val KEY_SHIELD_PIN_LOCK = "shield_pin_lock_enabled"
        private const val KEY_FIREWALL_CONFIG = "firewall_config_json"
        private const val KEY_FIREWALL_APP_RULES = "firewall_app_rules_json"
        private const val KEY_SCREEN_TIME_ENABLED = "screen_time_enabled"
        private const val KEY_SCREEN_TIME_LIMIT_MIN = "screen_time_limit_min"
        private const val KEY_SCREEN_TIME_BREAK_MIN = "screen_time_break_min"
        private const val KEY_SCREEN_TIME_USED_SEC = "screen_time_used_sec"
        private const val KEY_SCREEN_TIME_LOCK_UNTIL = "screen_time_lock_until_ms"
        private const val KEY_SCREEN_TIME_BYPASS_UNTIL = "screen_time_bypass_until_ms"
        private const val KEY_SCREEN_TIME_BASELINE_SEC = "screen_time_baseline_sec"
        private const val KEY_TODOS_JSON = "todos_json"
        private const val KEY_CALENDAR_EVENTS_JSON = "calendar_events_json"
        private const val KEY_FOCUS_POINTS = "focus_points_balance"
        private const val KEY_OWNED_STORE_ITEMS = "focus_store_owned_ids"
        private const val KEY_EQUIPPED_TREE_SPECIES = "focus_tree_equipped_species"
        private const val KEY_EQUIPPED_ATMOSPHERE = "focus_tree_equipped_atmosphere"
        private const val KEY_EQUIPPED_COMPANION = "focus_tree_equipped_companion"
        private const val KEY_FERTILIZER_DAY = "focus_tree_fertilizer_day"
        private const val KEY_DAILY_TREE_HISTORY_JSON = "focus_tree_daily_history_json"
        private const val KEY_DAILY_MOTIVATION_DAY = "daily_motivation_day"
        private const val KEY_DAILY_MOTIVATION_ANSWER = "daily_motivation_answer"

        fun isValidTenDigitPin(pin: String): Boolean {
            return pin.length == 10 && pin.all { it in '0'..'9' }
        }

        fun sha256Hex(raw: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
        private const val KEY_STATS_DAY = "stats_day"
        private const val KEY_TOTAL_QUERIES = "stats_total"
        private const val KEY_BLOCKED_COUNT = "stats_blocked"
        private const val KEY_BLOCKED_TODAY = "stats_blocked_today"
        private const val KEY_CACHED_COUNT = "stats_cached"
        private const val KEY_BYTES_SAVED = "stats_bytes_saved"
        private const val KEY_HOURLY_BUCKETS = "stats_hourly"
        private const val KEY_TOP_DOMAINS = "stats_top_domains"
    }
}
