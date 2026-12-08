package com.prismshield.adblocker.data

import android.app.ActivityManager
import android.app.admin.DevicePolicyManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.StatFs
import com.prismshield.adblocker.vpn.PrismDeviceAdminReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

data class RunningProcessItem(
    val pid: Int,
    val user: String,
    val memoryMb: Float,
    val name: String,
    val isUserApp: Boolean
)

data class SystemAppItem(
    val packageName: String,
    val appName: String,
    val apkPath: String,
    val apkSizeMb: Float,
    val isEnabled: Boolean,
    val isInstalledForUser: Boolean,
    val isCoreOsProtected: Boolean
)

enum class AppOriginCategory(val label: String) {
    USER("User App"),
    GOOGLE("Google App"),
    SYSTEM("System / OEM"),
    CORE_OS("Core OS")
}

data class ManagedAppItem(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val apkPath: String,
    val appBytes: Long,
    val dataBytes: Long,
    val cacheBytes: Long,
    val totalBytes: Long,
    val category: AppOriginCategory,
    val isSystemApp: Boolean,
    val isEnabled: Boolean,
    val isInstalledForUser: Boolean,
    val isCoreOsProtected: Boolean,
    val uid: Int
)

data class DeviceStorageSummary(
    val totalDeviceBytes: Long = 0L,
    val freeDeviceBytes: Long = 0L,
    val usedDeviceBytes: Long = 0L,
    val totalAppsBytes: Long = 0L,
    val totalCacheBytes: Long = 0L,
    val appCount: Int = 0,
    val hasStorageStatsAccess: Boolean = false
)

data class RootDiagnostics(
    val isRooted: Boolean = false,
    val suBinaryPath: String? = null,
    val managerDetail: String = "Not checked"
)

data class RootShellResult(
    val success: Boolean,
    val output: String
)

enum class PrivilegeBackend(val label: String) {
    ROOT_SU("Root (su • uid=0)"),
    SHIZUKU("Shizuku (ADB • uid=2000)"),
    INBUILT_ADB("Inbuilt Local ADB"),
    DEVICE_OWNER("Device Owner (DPM)"),
    NONE("No Root / ADB Active")
}

object RootSystemManager {

    private val CORE_PROTECTED_EXACT = setOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.shell",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller"
    )

    private val CORE_PROTECTED_PREFIXES = listOf(
        "com.android.providers.",
        "com.android.inputmethod"
    )

    private val SU_CANDIDATE_PATHS = listOf(
        "su",
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/su/bin/su",
        "/data/adb/magisk/su",
        "/data/adb/ksu/bin/su",
        "/data/adb/ap/bin/su"
    )

    fun classifyAppCategory(packageName: String, isSystemApp: Boolean): AppOriginCategory {
        val pkg = packageName.lowercase()
        val isCore = pkg in CORE_PROTECTED_EXACT ||
            CORE_PROTECTED_PREFIXES.any { pkg.startsWith(it) }
        if (isCore) return AppOriginCategory.CORE_OS
        if (pkg.startsWith("com.google.") || pkg == "com.android.chrome" || pkg == "com.android.vending") {
            return AppOriginCategory.GOOGLE
        }
        return if (isSystemApp) AppOriginCategory.SYSTEM else AppOriginCategory.USER
    }

    fun formatStorageSize(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "$safe B"
            safe < 1024L * 1024L -> "${safe / 1024L} KB"
            safe < 1024L * 1024L * 1024L -> String.format("%.1f MB", safe / (1024.0 * 1024.0))
            else -> String.format("%.2f GB", safe / (1024.0 * 1024.0 * 1024.0))
        }
    }

    suspend fun checkRootAccess(): Boolean = withContext(Dispatchers.IO) {
        val res = runSuCommand("id", timeoutMs = 3500L)
        res.success && res.output.contains("uid=0")
    }

    suspend fun inspectRootDiagnostics(): RootDiagnostics = withContext(Dispatchers.IO) {
        val foundBin = SU_CANDIDATE_PATHS.firstOrNull { path ->
            path != "su" && runCatching { File(path).exists() }.getOrDefault(false)
        }
        val res = runSuCommand(
            "id; which su 2>/dev/null || true; magisk -v 2>/dev/null || ksu -V 2>/dev/null || true",
            timeoutMs = 5000L
        )
        val granted = res.success && res.output.contains("uid=0")
        val lines = res.output.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val resolvedSu = lines.firstOrNull { it.endsWith("/su") } ?: foundBin
        val mgrInfo = lines.firstOrNull {
            !it.startsWith("uid=") && !it.endsWith("/su")
        }
        val detail = when {
            granted && !mgrInfo.isNullOrBlank() -> "Root Granted ($mgrInfo)"
            granted -> "Root Granted (uid=0)"
            resolvedSu != null -> "su binary found at $resolvedSu — Grant PrismShield in Magisk / KernelSU"
            res.output.isNotBlank() -> res.output.take(80)
            else -> "Device not rooted (Magisk / KernelSU required)"
        }
        RootDiagnostics(
            isRooted = granted,
            suBinaryPath = resolvedSu,
            managerDetail = detail
        )
    }

    suspend fun listRunningProcesses(context: Context, isRooted: Boolean): List<RunningProcessItem> =
        withContext(Dispatchers.IO) {
            try {
                if (isRooted) {
                    val res = runSuCommand("ps -A -o PID,USER,RSS,NAME", timeoutMs = 4000L)
                    if (res.success && res.output.isNotBlank()) {
                        val parsed = parsePsOutput(res.output)
                        if (parsed.isNotEmpty()) return@withContext parsed.distinctBy { "${it.pid}-${it.name}" }
                    }
                    val fallback = runSuCommand("ps -A", timeoutMs = 4000L)
                    if (fallback.success && fallback.output.isNotBlank()) {
                        val parsed = parseGenericPsOutput(fallback.output)
                        if (parsed.isNotEmpty()) return@withContext parsed.distinctBy { "${it.pid}-${it.name}" }
                    }
                } else {
                    val privPs = executePrivilegedShell(context, "ps -A -o PID,USER,RSS,NAME", isRooted = false)
                    if (privPs.success && privPs.output.isNotBlank()) {
                        val parsed = parsePsOutput(privPs.output)
                        if (parsed.isNotEmpty()) return@withContext parsed.distinctBy { "${it.pid}-${it.name}" }
                    }
                }

                // Non-rooted fallback: ActivityManager + UsageStats recent active apps
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                val fromAm = runCatching {
                    am?.runningAppProcesses.orEmpty().map { proc ->
                        RunningProcessItem(
                            pid = proc.pid,
                            user = "app",
                            memoryMb = 0f,
                            name = proc.processName ?: "process",
                            isUserApp = true
                        )
                    }
                }.getOrDefault(emptyList())
                if (fromAm.size > 1) return@withContext fromAm.distinctBy { "${it.pid}-${it.name}" }

                val usageSnapshot = ScreenTimeMonitor.queryTotalPhoneScreenTime(context)
                val fromUsage = usageSnapshot.topUsedApps.mapIndexed { idx, app ->
                    RunningProcessItem(
                        pid = 1000 + idx,
                        user = "active",
                        memoryMb = 0f,
                        name = app.packageName,
                        isUserApp = true
                    )
                }
                (fromAm + fromUsage).distinctBy { "${it.pid}-${it.name}" }
            } catch (_: Throwable) {
                emptyList()
            }
        }

    fun parsePsOutput(rawOutput: String): List<RunningProcessItem> {
        val result = mutableListOf<RunningProcessItem>()
        for (line in rawOutput.lines()) {
            val parts = line.trim().split(Regex("""\s+"""))
            if (parts.size < 4) continue
            val pid = parts[0].toIntOrNull() ?: continue
            val user = parts[1]
            val rssKb = parts[2].toLongOrNull() ?: 0L
            val name = parts.drop(3).joinToString(" ")
            if (name.startsWith("[") && name.endsWith("]")) continue // skip kernel threads
            val isUser = user.startsWith("u0_a") || (user.startsWith("u") && user.contains("_a"))
            result.add(
                RunningProcessItem(
                    pid = pid,
                    user = user,
                    memoryMb = rssKb / 1024f,
                    name = name,
                    isUserApp = isUser
                )
            )
        }
        return result.sortedWith(compareByDescending<RunningProcessItem> { it.isUserApp }.thenByDescending { it.memoryMb })
    }

    private fun parseGenericPsOutput(rawOutput: String): List<RunningProcessItem> {
        val result = mutableListOf<RunningProcessItem>()
        for (line in rawOutput.lines()) {
            val parts = line.trim().split(Regex("""\s+"""))
            if (parts.size < 4) continue
            val pid = parts[1].toIntOrNull() ?: continue
            val user = parts[0]
            val name = parts.last()
            if (name.startsWith("[")) continue
            result.add(
                RunningProcessItem(
                    pid = pid,
                    user = user,
                    memoryMb = 0f,
                    name = name,
                    isUserApp = user.startsWith("u0_a")
                )
            )
        }
        return result
    }

    fun isDeviceOwner(context: Context): Boolean {
        return try {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager ?: return false
            dpm.isDeviceOwnerApp(context.packageName)
        } catch (_: Throwable) {
            false
        }
    }

    fun detectActiveBackend(context: Context, isRooted: Boolean): PrivilegeBackend {
        if (isRooted) return PrivilegeBackend.ROOT_SU
        val shizuku = ShizukuBridge.status.value
        if (shizuku.isBinderAlive && shizuku.hasPermission) return PrivilegeBackend.SHIZUKU
        if (InbuiltAdbClient.status.value.connected) return PrivilegeBackend.INBUILT_ADB
        if (isDeviceOwner(context)) return PrivilegeBackend.DEVICE_OWNER
        return PrivilegeBackend.NONE
    }

    suspend fun executePrivilegedShell(
        context: Context,
        cmd: String,
        isRooted: Boolean
    ): RootShellResult = withContext(Dispatchers.IO) {
        if (isRooted) {
            val suRes = runSuCommand(cmd)
            if (suRes.success) return@withContext suRes
        }
        val shizuku = ShizukuBridge.refreshStatus(context)
        if (shizuku.isBinderAlive && shizuku.hasPermission) {
            val shRes = ShizukuBridge.runShell(context, cmd)
            if (shRes.success) return@withContext shRes
            // If command executed via Shizuku and returned shell stderr, propagate stderr if ADB not connected
            if (!InbuiltAdbClient.status.value.connected) return@withContext shRes
        }
        if (InbuiltAdbClient.status.value.connected) {
            return@withContext InbuiltAdbClient.runShell(context, cmd)
        }
        RootShellResult(false, "Connect Root, Shizuku, or Inbuilt ADB first")
    }

    suspend fun killProcessByPid(pid: Int): RootShellResult = withContext(Dispatchers.IO) {
        runSuCommand("kill -9 $pid")
    }

    suspend fun killProcessPrivileged(context: Context, pid: Int, isRooted: Boolean): RootShellResult {
        return executePrivilegedShell(context, "kill -9 $pid", isRooted)
    }

    suspend fun forceStopPackage(packageName: String): RootShellResult = withContext(Dispatchers.IO) {
        runSuCommand("am force-stop ${sanitizePkg(packageName)}")
    }

    suspend fun forceStopPrivileged(context: Context, packageName: String, isRooted: Boolean): RootShellResult {
        return executePrivilegedShell(context, "am force-stop ${sanitizePkg(packageName)}", isRooted)
    }

    suspend fun clearAppCacheRoot(packageName: String): RootShellResult = withContext(Dispatchers.IO) {
        val pkg = sanitizePkg(packageName)
        runSuCommand(
            "rm -rf /data/user/0/$pkg/cache/* /data/user/0/$pkg/code_cache/* /sdcard/Android/data/$pkg/cache/* 2>/dev/null; echo cleared"
        )
    }

    suspend fun clearAppCachePrivileged(context: Context, packageName: String, isRooted: Boolean): RootShellResult {
        val pkg = sanitizePkg(packageName)
        val cmd = if (isRooted) {
            "rm -rf /data/user/0/$pkg/cache/* /data/user/0/$pkg/code_cache/* /sdcard/Android/data/$pkg/cache/* 2>/dev/null; echo cleared"
        } else {
            "rm -rf /sdcard/Android/data/$pkg/cache/* 2>/dev/null; pm trim-caches 100M"
        }
        return executePrivilegedShell(context, cmd, isRooted)
    }

    suspend fun clearAppDataRoot(packageName: String): RootShellResult = withContext(Dispatchers.IO) {
        val pkg = sanitizePkg(packageName)
        runSuCommand("pm clear $pkg")
    }

    suspend fun clearAppDataPrivileged(context: Context, packageName: String, isRooted: Boolean): RootShellResult {
        return executePrivilegedShell(context, "pm clear ${sanitizePkg(packageName)}", isRooted)
    }

    suspend fun setPackageEnabledRoot(packageName: String, enable: Boolean): RootShellResult =
        withContext(Dispatchers.IO) {
            val pkg = sanitizePkg(packageName)
            if (enable) runSuCommand("pm enable $pkg")
            else runSuCommand("pm disable-user --user 0 $pkg")
        }

    suspend fun setPackageEnabledPrivileged(
        context: Context,
        packageName: String,
        enable: Boolean,
        isRooted: Boolean
    ): RootShellResult = withContext(Dispatchers.IO) {
        val pkg = sanitizePkg(packageName)
        val cmd = if (enable) "pm enable $pkg" else "pm disable-user --user 0 $pkg"
        val res = executePrivilegedShell(context, cmd, isRooted)
        if (res.success) return@withContext res

        if (isDeviceOwner(context)) {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            val ok = runCatching {
                dpm?.setApplicationHidden(PrismDeviceAdminReceiver.getComponentName(context), pkg, !enable) ?: false
            }.getOrDefault(false)
            if (ok) {
                return@withContext RootShellResult(true, if (enable) "Unhidden via Device Owner" else "Hidden via Device Owner")
            }
        }
        res
    }

    /**
     * Multi-strategy root/ADB/Shizuku uninstaller for user apps, Google apps, and protected OEM/system apps:
     * 1) `pm uninstall --user 0 <pkg>` (removes app + clears data for current user)
     * 2) Fallback `pm uninstall -k --user 0 <pkg>`
     * 3) Standard `pm uninstall <pkg>`
     * 4) Fallback `pm clear + pm disable-user --user 0` (or Device Owner `setApplicationHidden`)
     */
    suspend fun uninstallSystemAppRoot(packageName: String): RootShellResult =
        withContext(Dispatchers.IO) {
            val pkg = sanitizePkg(packageName)
            val fullRes = runSuCommand("pm uninstall --user 0 $pkg")
            if (fullRes.success) return@withContext fullRes

            val keepDataRes = runSuCommand("pm uninstall -k --user 0 $pkg")
            if (keepDataRes.success) return@withContext keepDataRes

            val regularRes = runSuCommand("pm uninstall $pkg")
            if (regularRes.success) return@withContext regularRes

            val disableRes = runSuCommand("pm clear $pkg; pm disable-user --user 0 $pkg")
            if (disableRes.success) {
                return@withContext RootShellResult(
                    success = true,
                    output = "Cleared & disabled $pkg (system partition immutable)"
                )
            }
            RootShellResult(
                success = false,
                output = fullRes.output.ifBlank { keepDataRes.output }
            )
        }

    suspend fun uninstallAppPrivileged(
        context: Context,
        packageName: String,
        isRooted: Boolean
    ): RootShellResult = withContext(Dispatchers.IO) {
        val pkg = sanitizePkg(packageName)
        val fullRes = executePrivilegedShell(context, "pm uninstall --user 0 $pkg", isRooted)
        if (fullRes.success && !fullRes.output.contains("Failure", ignoreCase = true)) {
            return@withContext RootShellResult(true, "Removed $pkg for user 0")
        }

        val keepDataRes = executePrivilegedShell(context, "pm uninstall -k --user 0 $pkg", isRooted)
        if (keepDataRes.success && !keepDataRes.output.contains("Failure", ignoreCase = true)) {
            return@withContext RootShellResult(true, "Removed $pkg (-k user 0)")
        }

        val regularRes = executePrivilegedShell(context, "pm uninstall $pkg", isRooted)
        if (regularRes.success && !regularRes.output.contains("Failure", ignoreCase = true)) {
            return@withContext RootShellResult(true, "Uninstalled $pkg")
        }

        val disableRes = executePrivilegedShell(context, "pm clear $pkg; pm disable-user --user 0 $pkg", isRooted)
        if (disableRes.success) {
            return@withContext RootShellResult(true, "Cleared & disabled $pkg")
        }

        if (isDeviceOwner(context)) {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            val hidden = runCatching {
                dpm?.setApplicationHidden(PrismDeviceAdminReceiver.getComponentName(context), pkg, true) ?: false
            }.getOrDefault(false)
            if (hidden) {
                return@withContext RootShellResult(true, "Hidden $pkg via Device Owner")
            }
        }

        RootShellResult(false, fullRes.output.ifBlank { keepDataRes.output })
    }

    suspend fun restoreAppPrivileged(
        context: Context,
        packageName: String,
        isRooted: Boolean
    ): RootShellResult = withContext(Dispatchers.IO) {
        val pkg = sanitizePkg(packageName)
        val installRes = executePrivilegedShell(context, "cmd package install-existing $pkg", isRooted)
        executePrivilegedShell(context, "pm enable $pkg", isRooted)
        if (!installRes.success && isDeviceOwner(context)) {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            val ok = runCatching {
                dpm?.setApplicationHidden(PrismDeviceAdminReceiver.getComponentName(context), pkg, false) ?: false
            }.getOrDefault(false)
            if (ok) return@withContext RootShellResult(true, "Restored $pkg via Device Owner")
        }
        installRes
    }

    fun buildBatchAdbScript(packages: List<String>): String {
        return packages.distinct()
            .filter { it.isNotBlank() }
            .joinToString("\n") { pkg ->
                "pm uninstall --user 0 ${sanitizePkg(pkg)} || pm disable-user --user 0 ${sanitizePkg(pkg)}"
            }
    }

    fun buildPcAdbBatchCommand(packages: List<String>): String {
        val inner = buildBatchAdbScript(packages).replace("\n", "; ")
        return "adb shell \"$inner\""
    }

    suspend fun restoreSystemAppRoot(packageName: String): RootShellResult =
        withContext(Dispatchers.IO) {
            val pkg = sanitizePkg(packageName)
            val installRes = runSuCommand("cmd package install-existing $pkg")
            runSuCommand("pm enable $pkg")
            installRes
        }

    suspend fun queryAllManagedApps(
        context: Context,
        isRooted: Boolean
    ): Pair<DeviceStorageSummary, List<ManagedAppItem>> = withContext(Dispatchers.IO) {
        try {
            val pm = context.packageManager
            val apps = fetchInstalledApplicationsSafely(pm)
            val hasStorageAccess = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                ScreenTimeMonitor.hasUsageAccess(context)
            val storageStatsManager = if (hasStorageAccess && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching {
                    context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager
                }.getOrNull()
            } else null

            // Fast batch root data-folder sizing if rooted and Android UsageStats permission isn't granted
            val rootDataSizesBytes = if (isRooted && !hasStorageAccess) {
                fetchRootDataSizesMap()
            } else emptyMap()

            val userHandle = Process.myUserHandle()
            val items = ArrayList<ManagedAppItem>(apps.size)
            var sumAppsBytes = 0L
            var sumCacheBytes = 0L

            for (app in apps) {
                val pkg = app.packageName ?: continue
                if (pkg == context.packageName) continue
                val label = runCatching { pm.getApplicationLabel(app).toString() }.getOrDefault(pkg)
                val version = runCatching {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)?.versionName ?: ""
                }.getOrDefault("")
                val apkPath = app.sourceDir ?: ""

                val isSys = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                    (app.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                val isInstalled = (app.flags and ApplicationInfo.FLAG_INSTALLED) != 0
                val cat = classifyAppCategory(pkg, isSys)
                val isCore = cat == AppOriginCategory.CORE_OS

                var appBytes = 0L
                var dataBytes = 0L
                var cacheBytes = 0L

                if (storageStatsManager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isInstalled) {
                    runCatching {
                        val stats = storageStatsManager.queryStatsForPackage(app.storageUuid, pkg, userHandle)
                        appBytes = stats.appBytes.coerceAtLeast(0L)
                        dataBytes = (stats.dataBytes - stats.cacheBytes).coerceAtLeast(0L)
                        cacheBytes = stats.cacheBytes.coerceAtLeast(0L)
                    }
                }

                if (appBytes == 0L) {
                    appBytes = computeApkFilesBytes(app)
                }
                if (dataBytes == 0L && rootDataSizesBytes.containsKey(pkg)) {
                    dataBytes = rootDataSizesBytes[pkg] ?: 0L
                }

                val total = appBytes + dataBytes + cacheBytes
                if (isInstalled) {
                    sumAppsBytes += total
                    sumCacheBytes += cacheBytes
                }

                items.add(
                    ManagedAppItem(
                        packageName = pkg,
                        appName = label,
                        versionName = version,
                        apkPath = apkPath,
                        appBytes = appBytes,
                        dataBytes = dataBytes,
                        cacheBytes = cacheBytes,
                        totalBytes = total,
                        category = cat,
                        isSystemApp = isSys,
                        isEnabled = app.enabled,
                        isInstalledForUser = isInstalled,
                        isCoreOsProtected = isCore,
                        uid = app.uid
                    )
                )
            }

            val deduped = items.distinctBy { it.packageName }
                .sortedByDescending { it.totalBytes }

            val deviceStorage = runCatching {
                val statFs = StatFs(Environment.getDataDirectory().path)
                val totalDev = statFs.totalBytes
                val freeDev = statFs.availableBytes
                DeviceStorageSummary(
                    totalDeviceBytes = totalDev,
                    freeDeviceBytes = freeDev,
                    usedDeviceBytes = (totalDev - freeDev).coerceAtLeast(0L),
                    totalAppsBytes = sumAppsBytes,
                    totalCacheBytes = sumCacheBytes,
                    appCount = deduped.size,
                    hasStorageStatsAccess = hasStorageAccess
                )
            }.getOrDefault(
                DeviceStorageSummary(
                    totalAppsBytes = sumAppsBytes,
                    totalCacheBytes = sumCacheBytes,
                    appCount = deduped.size,
                    hasStorageStatsAccess = hasStorageAccess
                )
            )

            deviceStorage to deduped
        } catch (_: Throwable) {
            DeviceStorageSummary() to emptyList()
        }
    }

    private fun computeApkFilesBytes(app: ApplicationInfo): Long {
        var total = 0L
        runCatching {
            app.sourceDir?.let { path ->
                val f = File(path)
                if (f.exists()) total += f.length()
            }
            app.splitSourceDirs?.forEach { splitPath ->
                val f = File(splitPath)
                if (f.exists()) total += f.length()
            }
        }
        return total
    }

    private fun fetchRootDataSizesMap(): Map<String, Long> {
        val map = HashMap<String, Long>()
        val res = runSuCommand("du -sk /data/user/0/* 2>/dev/null", timeoutMs = 4000L)
        if (!res.success && res.output.isBlank()) return map
        for (line in res.output.lines()) {
            val parts = line.trim().split(Regex("""\s+"""))
            if (parts.size < 2) continue
            val kb = parts[0].toLongOrNull() ?: continue
            val pkg = parts[1].substringAfterLast('/').trim()
            if (pkg.isNotEmpty()) {
                map[pkg] = kb * 1024L
            }
        }
        return map
    }

    @Suppress("DEPRECATION")
    private fun fetchInstalledApplicationsSafely(pm: PackageManager): List<ApplicationInfo> {
        val fullFlags = PackageManager.MATCH_UNINSTALLED_PACKAGES or PackageManager.MATCH_DISABLED_COMPONENTS
        return runCatching { pm.getInstalledApplications(fullFlags) }
            .recoverCatching { pm.getInstalledApplications(PackageManager.MATCH_DISABLED_COMPONENTS) }
            .recoverCatching { pm.getInstalledApplications(0) }
            .getOrDefault(emptyList())
            .distinctBy { it.packageName }
    }

    suspend fun listSystemApps(context: Context): List<SystemAppItem> = withContext(Dispatchers.IO) {
        try {
            val pm = context.packageManager
            val apps = fetchInstalledApplicationsSafely(pm)
            apps.filter { app ->
                (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                    (app.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            }.map { app ->
                val pkg = app.packageName
                val label = runCatching { pm.getApplicationLabel(app).toString() }.getOrDefault(pkg)
                val path = app.sourceDir ?: ""
                val sizeMb = computeApkFilesBytes(app) / (1024f * 1024f)
                val isInstalled = (app.flags and ApplicationInfo.FLAG_INSTALLED) != 0
                val isCore = classifyAppCategory(pkg, isSystemApp = true) == AppOriginCategory.CORE_OS
                SystemAppItem(
                    packageName = pkg,
                    appName = label,
                    apkPath = path,
                    apkSizeMb = sizeMb,
                    isEnabled = app.enabled,
                    isInstalledForUser = isInstalled,
                    isCoreOsProtected = isCore
                )
            }.distinctBy { it.packageName }
                .sortedWith(compareBy<SystemAppItem> { it.isCoreOsProtected }.thenBy { it.appName.lowercase() })
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun sanitizePkg(pkg: String): String {
        return pkg.replace(Regex("""[^a-zA-Z0-9._]"""), "")
    }

    fun runSuCommand(cmd: String, timeoutMs: Long = 6000L): RootShellResult {
        val binaries = listOf("su") + SU_CANDIDATE_PATHS.filter {
            it != "su" && runCatching { File(it).exists() }.getOrDefault(false)
        }
        var lastError = "su not available"

        for (bin in binaries.distinct()) {
            var process: java.lang.Process? = null
            try {
                process = ProcessBuilder(bin, "-c", cmd)
                    .redirectErrorStream(true)
                    .start()

                val outputBuffer = StringBuilder()
                val readerThread = Thread {
                    runCatching {
                        process.inputStream.bufferedReader().useLines { lines ->
                            lines.forEach { line ->
                                if (outputBuffer.length < 256_000) {
                                    outputBuffer.appendLine(line)
                                }
                            }
                        }
                    }
                }.apply {
                    isDaemon = true
                    start()
                }

                val finished = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
                } else {
                    readerThread.join(timeoutMs)
                    !readerThread.isAlive
                }

                if (!finished) {
                    process.destroy()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        process.destroyForcibly()
                    }
                    lastError = "Root prompt timed out (${timeoutMs / 1000}s)"
                    continue
                }

                readerThread.join(500L)
                val code = process.exitValue()
                val out = outputBuffer.toString().trim()
                if (code == 0) {
                    return RootShellResult(success = true, output = out)
                }
                lastError = out.ifBlank { "Exit code $code" }
            } catch (e: Throwable) {
                lastError = e.localizedMessage ?: "su not available"
            } finally {
                runCatching { process?.destroy() }
            }
        }
        return RootShellResult(success = false, output = lastError)
    }
}
