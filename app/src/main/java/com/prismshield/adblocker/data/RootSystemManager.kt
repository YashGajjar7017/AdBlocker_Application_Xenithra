package com.prismshield.adblocker.data

import android.app.ActivityManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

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

data class RootShellResult(
    val success: Boolean,
    val output: String
)

object RootSystemManager {

    private val CORE_PROTECTED_PREFIXES = listOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.shell",
        "com.android.providers.",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.inputmethod"
    )

    suspend fun checkRootAccess(): Boolean = withContext(Dispatchers.IO) {
        val res = runSuCommand("id")
        res.success && res.output.contains("uid=0(root)")
    }

    suspend fun listRunningProcesses(context: Context, isRooted: Boolean): List<RunningProcessItem> =
        withContext(Dispatchers.IO) {
            if (isRooted) {
                val res = runSuCommand("ps -A -o PID,USER,RSS,NAME")
                if (res.success && res.output.isNotBlank()) {
                    val parsed = parsePsOutput(res.output)
                    if (parsed.isNotEmpty()) return@withContext parsed
                }
                val fallback = runSuCommand("ps -A")
                if (fallback.success && fallback.output.isNotBlank()) {
                    val parsed = parseGenericPsOutput(fallback.output)
                    if (parsed.isNotEmpty()) return@withContext parsed
                }
            }

            // Non-rooted fallback: ActivityManager + UsageStats recent active apps
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val fromAm = am?.runningAppProcesses.orEmpty().map { proc ->
                RunningProcessItem(
                    pid = proc.pid,
                    user = "app",
                    memoryMb = 0f,
                    name = proc.processName ?: "process",
                    isUserApp = true
                )
            }
            if (fromAm.size > 1) return@withContext fromAm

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
            (fromAm + fromUsage).distinctBy { it.name }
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
            val isUser = user.startsWith("u0_a") || user.startsWith("u") && user.contains("_a")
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

    suspend fun killProcessByPid(pid: Int): RootShellResult = withContext(Dispatchers.IO) {
        runSuCommand("kill -9 $pid")
    }

    suspend fun forceStopPackage(packageName: String): RootShellResult = withContext(Dispatchers.IO) {
        runSuCommand("am force-stop ${sanitizePkg(packageName)}")
    }

    suspend fun setPackageEnabledRoot(packageName: String, enable: Boolean): RootShellResult =
        withContext(Dispatchers.IO) {
            val pkg = sanitizePkg(packageName)
            if (enable) runSuCommand("pm enable $pkg")
            else runSuCommand("pm disable-user --user 0 $pkg")
        }

    suspend fun uninstallSystemAppRoot(packageName: String): RootShellResult =
        withContext(Dispatchers.IO) {
            val pkg = sanitizePkg(packageName)
            runSuCommand("pm uninstall -k --user 0 $pkg")
        }

    suspend fun restoreSystemAppRoot(packageName: String): RootShellResult =
        withContext(Dispatchers.IO) {
            val pkg = sanitizePkg(packageName)
            runSuCommand("cmd package install-existing $pkg")
        }

    suspend fun listSystemApps(context: Context): List<SystemAppItem> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        @Suppress("DEPRECATION")
        val flags = PackageManager.MATCH_UNINSTALLED_PACKAGES or PackageManager.MATCH_DISABLED_COMPONENTS
        val apps = pm.getInstalledApplications(flags)

        apps.filter { app ->
            (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                (app.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        }.map { app ->
            val pkg = app.packageName
            val label = runCatching { pm.getApplicationLabel(app).toString() }.getOrDefault(pkg)
            val path = app.sourceDir ?: ""
            val sizeMb = runCatching {
                val f = File(path)
                if (f.exists()) f.length() / (1024f * 1024f) else 0f
            }.getOrDefault(0f)
            val isInstalled = (app.flags and ApplicationInfo.FLAG_INSTALLED) != 0
            val isCore = CORE_PROTECTED_PREFIXES.any { prefix ->
                pkg == prefix || pkg.startsWith(prefix)
            }
            SystemAppItem(
                packageName = pkg,
                appName = label,
                apkPath = path,
                apkSizeMb = sizeMb,
                isEnabled = app.enabled,
                isInstalledForUser = isInstalled,
                isCoreOsProtected = isCore
            )
        }.sortedWith(compareBy<SystemAppItem> { it.isCoreOsProtected }.thenBy { it.appName.lowercase() })
    }

    private fun sanitizePkg(pkg: String): String {
        return pkg.replace(Regex("""[^a-zA-Z0-9._]"""), "")
    }

    fun runSuCommand(cmd: String): RootShellResult {
        return try {
            val process = ProcessBuilder("su", "-c", cmd)
                .redirectErrorStream(true)
                .start()
            val out = process.inputStream.bufferedReader().readText().trim()
            val code = process.waitFor()
            RootShellResult(success = code == 0, output = out)
        } catch (e: Exception) {
            RootShellResult(success = false, output = e.localizedMessage ?: "su not available")
        }
    }
}
