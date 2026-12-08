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
    val totalDeviceConsumedMah: Double = 0.0,
    val totalDeviceConsumedWh: Double = 0.0,
    val totalAppConsumedMah: Double = 0.0,
    val totalAppConsumedWh: Double = 0.0,
    val remainingChargeMah: Double = 0.0,
    val sessionPercentUsed: Int = 0,
    val batteryPercent: Int = 100,
    val batteryTempC: Float = 0f,
    val isCharging: Boolean = false,
    val appCpuSeconds: Float = 0f
)

/**
 * Polls Android BatteryManager hardware current (µA), voltage (mV), charge counter (µAh),
 * temperature, and Process CPU time to compute instantaneous & cumulative total battery consumption.
 */
class PowerTelemetryHelper(context: Context) {

    private val appContext = context.applicationContext
    private val batteryManager = appContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _profile = MutableStateFlow(PowerProfile())
    val profile: StateFlow<PowerProfile> = _profile.asStateFlow()

    private var prevCpuMs = Process.getElapsedCpuTime()
    private var prevWallMs = System.currentTimeMillis()
    private var startBatteryPct: Int? = null

    private var cumDeviceMah = 0.0
    private var cumDeviceWh = 0.0
    private var cumAppMah = 0.0
    private var cumAppWh = 0.0

    init {
        sampleOnce()
        scope.launch {
            while (isActive) {
                delay(2000L)
                sampleOnce()
            }
        }
    }

    fun resetSessionTotals() {
        cumDeviceMah = 0.0
        cumDeviceWh = 0.0
        cumAppMah = 0.0
        cumAppWh = 0.0
        startBatteryPct = _profile.value.batteryPercent
        sampleOnce()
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

            if (startBatteryPct == null) startBatteryPct = pct
            val pctDrop = ((startBatteryPct ?: pct) - pct).coerceAtLeast(0)

            val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 3850)?.takeIf { it > 0 } ?: 3850
            val voltageV = voltageMv / 1000f

            val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300) ?: 300
            val tempC = tempTenths / 10f

            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL

            val rawMicroAmps = batteryManager?.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
                ?.takeIf { it != Long.MIN_VALUE && it != 0L }
                ?: -320_000L
            val normalizedMa = when {
                abs(rawMicroAmps) > 20_000L -> rawMicroAmps / 1000f
                else -> rawMicroAmps.toFloat()
            }
            val absMa = abs(normalizedMa).coerceIn(10f, 9500f)
            val amps = absMa / 1000f
            val watts = voltageV * amps

            val chargeCounterUah = batteryManager?.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
                ?.takeIf { it > 0L && it != Long.MIN_VALUE }
            val remainingMah = chargeCounterUah?.let { it / 1000.0 } ?: 0.0

            val nowWall = System.currentTimeMillis()
            val nowCpu = Process.getElapsedCpuTime()
            val dWallMs = (nowWall - prevWallMs).coerceAtLeast(1L)
            val dCpuMs = (nowCpu - prevCpuMs).coerceAtLeast(0L)
            prevWallMs = nowWall
            prevCpuMs = nowCpu

            val cpuFraction = (dCpuMs.toFloat() / dWallMs.toFloat()).coerceIn(0f, 1f)
            val appMa = (8f + cpuFraction * 180f).coerceIn(8f, absMa)
            val appAmps = appMa / 1000f
            val appWatts = voltageV * appAmps

            // Integrate cumulative consumption over elapsed hours (only accumulate device draw when discharging or always track app draw)
            val dHours = dWallMs.toDouble() / 3_600_000.0
            if (dHours > 0.0 && dHours < 0.05) {
                if (!isCharging) {
                    cumDeviceMah += absMa * dHours
                    cumDeviceWh += watts * dHours
                }
                cumAppMah += appMa * dHours
                cumAppWh += appWatts * dHours
            }

            _profile.value = PowerProfile(
                deviceCurrentMa = absMa,
                deviceCurrentAmps = amps,
                batteryVoltageVolts = voltageV,
                devicePowerWatts = watts,
                appEstimatedMa = appMa,
                appEstimatedAmps = appAmps,
                appEstimatedWatts = appWatts,
                totalDeviceConsumedMah = cumDeviceMah,
                totalDeviceConsumedWh = cumDeviceWh,
                totalAppConsumedMah = cumAppMah,
                totalAppConsumedWh = cumAppWh,
                remainingChargeMah = remainingMah,
                sessionPercentUsed = pctDrop,
                batteryPercent = pct,
                batteryTempC = tempC,
                isCharging = isCharging,
                appCpuSeconds = nowCpu / 1000f
            )
        } catch (_: Exception) {
        }
    }
}
