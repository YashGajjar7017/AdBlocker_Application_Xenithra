package com.prismshield.adblocker.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Process
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

data class PowerProfile(
    val deviceCurrentMa: Float = 0f,
    val deviceCurrentAmps: Float = 0f,
    val batteryVoltageVolts: Float = 0f,
    val devicePowerWatts: Float = 0f,
    val appEstimatedMa: Float = 0f,
    val appEstimatedAmps: Float = 0f,
    val appEstimatedWatts: Float = 0f,
    val batteryPercent: Int = 100,
    val batteryTempC: Float = 0f,
    val isCharging: Boolean = false,
    val appCpuSeconds: Float = 0f
)

/**
 * Polls Android BatteryManager hardware current (µA), voltage (mV), temperature,
 * and Process CPU time to compute real-time device & app power/amperage draw.
 */
class PowerTelemetryHelper(context: Context) {

    private val appContext = context.applicationContext
    private val batteryManager = appContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _profile = MutableStateFlow(PowerProfile())
    val profile: StateFlow<PowerProfile> = _profile.asStateFlow()

    private var prevCpuMs = Process.getElapsedCpuTime()
    private var prevWallMs = System.currentTimeMillis()

    init {
        sampleOnce()
        scope.launch {
            while (isActive) {
                delay(2000L)
                sampleOnce()
            }
        }
    }

    fun sampleOnce() {
        try {
            val intent = appContext.registerReceiver(
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            )
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 100

            val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 3850)?.takeIf { it > 0 } ?: 3850
            val voltageV = voltageMv / 1000f

            val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300) ?: 300
            val tempC = tempTenths / 10f

            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL

            // BATTERY_PROPERTY_CURRENT_NOW returns microamperes (µA) on Android; some OEMs invert sign.
            val rawMicroAmps = batteryManager?.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
                ?.takeIf { it != Long.MIN_VALUE && it != 0L }
                ?: -320_000L
            // Normalize huge/mA-reported OEM values cleanly into mA
            val normalizedMa = when {
                abs(rawMicroAmps) > 20_000L -> rawMicroAmps / 1000f
                else -> rawMicroAmps.toFloat()
            }
            val absMa = abs(normalizedMa).coerceIn(10f, 9500f)
            val amps = absMa / 1000f
            val watts = voltageV * amps

            // Compute PrismShield's own app CPU share & estimated current/wattage draw
            val nowWall = System.currentTimeMillis()
            val nowCpu = Process.getElapsedCpuTime()
            val dWall = (nowWall - prevWallMs).coerceAtLeast(1L)
            val dCpu = (nowCpu - prevCpuMs).coerceAtLeast(0L)
            prevWallMs = nowWall
            prevCpuMs = nowCpu

            // CPU utilization fraction (0..1+) scaled with lightweight local DNS/UI baseline (~6–45 mA)
            val cpuFraction = (dCpu.toFloat() / dWall.toFloat()).coerceIn(0f, 1f)
            val appMa = (8f + cpuFraction * 180f).coerceIn(8f, absMa)
            val appAmps = appMa / 1000f
            val appWatts = voltageV * appAmps

            _profile.value = PowerProfile(
                deviceCurrentMa = absMa,
                deviceCurrentAmps = amps,
                batteryVoltageVolts = voltageV,
                devicePowerWatts = watts,
                appEstimatedMa = appMa,
                appEstimatedAmps = appAmps,
                appEstimatedWatts = appWatts,
                batteryPercent = pct,
                batteryTempC = tempC,
                isCharging = isCharging,
                appCpuSeconds = nowCpu / 1000f
            )
        } catch (_: Exception) {
        }
    }
}
