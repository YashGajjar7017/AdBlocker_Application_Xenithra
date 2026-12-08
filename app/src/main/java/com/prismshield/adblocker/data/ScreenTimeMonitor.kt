package com.prismshield.adblocker.data

import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import com.prismshield.adblocker.vpn.PrismDeviceAdminReceiver
import java.util.Calendar

data class AppUsageEntry(
    val packageName: String,
    val appName: String,
    val foregroundSeconds: Long
)

data class PhoneScreenTimeSnapshot(
    val totalPhoneSecondsToday: Long = 0L,
    val hasUsagePermission: Boolean = false,
    val hasOverlayPermission: Boolean = false,
    val hasDeviceAdmin: Boolean = false,
    val topUsedApps: List<AppUsageEntry> = emptyList()
)

data class ScreenTimeEvaluation(
    val effectiveUsedSeconds: Int,
    val isLimitReached: Boolean,
    val isBypassActive: Boolean,
    val bypassRemainingSeconds: Long
)

object ScreenTimeMonitor {

    fun evaluateScreenTimeProgress(
        rawTotalTodaySeconds: Int,
        baselineSeconds: Int,
        limitMinutes: Int,
        bypassUntilMs: Long,
        nowMs: Long
    ): ScreenTimeEvaluation {
        val effectiveUsed = if (rawTotalTodaySeconds >= baselineSeconds) {
            rawTotalTodaySeconds - baselineSeconds
        } else {
            // Midnight rollover reset OS counter
            rawTotalTodaySeconds
        }.coerceAtLeast(0)

        val bypassRemainingSec = if (bypassUntilMs > nowMs) {
            ((bypassUntilMs - nowMs) / 1000L).coerceAtLeast(1L)
        } else 0L
        val isBypass = bypassRemainingSec > 0L
        val limitSec = limitMinutes.coerceAtLeast(1) * 60
        val reached = !isBypass && effectiveUsed >= limitSec

        return ScreenTimeEvaluation(
            effectiveUsedSeconds = effectiveUsed,
            isLimitReached = reached,
            isBypassActive = isBypass,
            bypassRemainingSeconds = bypassRemainingSec
        )
    }

    fun hasUsageAccess(context: Context): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Throwable) {
            false
        }
    }

    fun hasOverlayPermission(context: Context): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Settings.canDrawOverlays(context)
            } else true
        } catch (_: Throwable) {
            false
        }
    }

    fun isDeviceAdminActive(context: Context): Boolean {
        return try {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager ?: return false
            dpm.isAdminActive(PrismDeviceAdminReceiver.getComponentName(context))
        } catch (_: Throwable) {
            false
        }
    }

    fun lockScreenIfAdmin(context: Context): Boolean {
        return try {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager ?: return false
            val comp = PrismDeviceAdminReceiver.getComponentName(context)
            if (dpm.isAdminActive(comp)) {
                dpm.lockNow()
                true
            } else false
        } catch (_: Throwable) {
            false
        }
    }

    fun minimizeCurrentAppToHome(context: Context) {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { context.startActivity(homeIntent) }
    }

    fun queryTotalPhoneScreenTime(context: Context): PhoneScreenTimeSnapshot {
        val hasUsage = hasUsageAccess(context)
        val hasOverlay = hasOverlayPermission(context)
        val hasAdmin = isDeviceAdminActive(context)

        if (!hasUsage) {
            return PhoneScreenTimeSnapshot(
                totalPhoneSecondsToday = 0L,
                hasUsagePermission = false,
                hasOverlayPermission = hasOverlay,
                hasDeviceAdmin = hasAdmin
            )
        }

        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return PhoneScreenTimeSnapshot(
                    hasUsagePermission = true,
                    hasOverlayPermission = hasOverlay,
                    hasDeviceAdmin = hasAdmin
                )

            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val startMs = cal.timeInMillis
            val endMs = System.currentTimeMillis()

            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startMs, endMs).orEmpty()
            val pm = context.packageManager

            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val launcherPkgs = runCatching {
                pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
                    .mapNotNull { it.activityInfo?.packageName }
                    .toSet()
            }.getOrDefault(emptySet())

            val aggregated = HashMap<String, Long>()
            for (item in stats) {
                val pkg = item.packageName ?: continue
                if (pkg in launcherPkgs || pkg == "com.android.systemui" || pkg == "android") continue
                val ms = item.totalTimeInForeground
                if (ms > 0L) {
                    aggregated[pkg] = (aggregated[pkg] ?: 0L) + ms
                }
            }

            val totalSeconds = aggregated.values.sum() / 1000L
            val topApps = aggregated.entries
                .sortedByDescending { it.value }
                .take(8)
                .map { (pkg, ms) ->
                    val label = runCatching {
                        val info = pm.getApplicationInfo(pkg, 0)
                        pm.getApplicationLabel(info).toString()
                    }.getOrDefault(pkg)
                    AppUsageEntry(
                        packageName = pkg,
                        appName = label,
                        foregroundSeconds = ms / 1000L
                    )
                }

            PhoneScreenTimeSnapshot(
                totalPhoneSecondsToday = totalSeconds,
                hasUsagePermission = true,
                hasOverlayPermission = hasOverlay,
                hasDeviceAdmin = hasAdmin,
                topUsedApps = topApps
            )
        } catch (_: Throwable) {
            PhoneScreenTimeSnapshot(
                totalPhoneSecondsToday = 0L,
                hasUsagePermission = hasUsage,
                hasOverlayPermission = hasOverlay,
                hasDeviceAdmin = hasAdmin
            )
        }
    }
}
