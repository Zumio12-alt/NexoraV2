package com.nexora.app.monitoring

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs

data class RamInfo(val totalRamMb: Long, val availableRamMb: Long, val usedRamMb: Long, val usagePercent: Int)
data class BatteryInfo(val levelPercent: Int, val isCharging: Boolean, val chargingStatus: String, val healthStatus: String, val temperatureCelsius: Float)
data class StorageInfo(val totalStorageGb: Double, val usedStorageGb: Double, val availableStorageGb: Double, val usagePercent: Int)
data class ThermalInfo(val status: String, val statusCode: Int)

class DeviceMonitor(context: Context) {
    private val app = context.applicationContext
    private val activity = app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val power = app.getSystemService(Context.POWER_SERVICE) as PowerManager

    fun getRamInfo(): RamInfo {
        val info = ActivityManager.MemoryInfo()
        activity.getMemoryInfo(info)
        val total = info.totalMem / (1024 * 1024)
        val available = info.availMem / (1024 * 1024)
        val used = (total - available).coerceAtLeast(0)
        val percent = if (total > 0) ((used * 100) / total).toInt().coerceIn(0, 100) else 0
        return RamInfo(total, available, used, percent)
    }

    fun getBatteryInfo(): BatteryInfo? {
        val intent = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val percent = if (level >= 0 && scale > 0) level * 100 / scale else -1
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val chargingText = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
            else -> "Unknown"
        }
        val health = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
        val healthText = when (health) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Failure"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Unknown"
        }
        val rawTemp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1)
        return BatteryInfo(percent, charging, chargingText, healthText, if (rawTemp >= 0) rawTemp / 10f else -1f)
    }

    fun getStorageInfo(): StorageInfo {
        val stat = StatFs(Environment.getDataDirectory().path)
        val totalBytes = stat.blockCountLong * stat.blockSizeLong
        val availableBytes = stat.availableBlocksLong * stat.blockSizeLong
        val usedBytes = (totalBytes - availableBytes).coerceAtLeast(0L)
        val gb = 1024.0 * 1024.0 * 1024.0
        val total = totalBytes / gb
        val available = availableBytes / gb
        val used = usedBytes / gb
        val percent = if (totalBytes > 0) ((usedBytes.toDouble() / totalBytes) * 100).toInt().coerceIn(0, 100) else 0
        return StorageInfo(total, used, available, percent)
    }

    fun getThermalInfo(): ThermalInfo {
        val code = power.currentThermalStatus
        val label = when (code) {
            PowerManager.THERMAL_STATUS_NONE -> "Normal"
            PowerManager.THERMAL_STATUS_LIGHT -> "Light"
            PowerManager.THERMAL_STATUS_MODERATE -> "Moderate"
            PowerManager.THERMAL_STATUS_SEVERE -> "Severe"
            PowerManager.THERMAL_STATUS_CRITICAL -> "Critical"
            PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergency"
            PowerManager.THERMAL_STATUS_SHUTDOWN -> "Shutdown"
            else -> "Unknown"
        }
        return ThermalInfo(label, code)
    }
}
