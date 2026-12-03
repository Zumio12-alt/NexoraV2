
package com.nexora.app.monitoring

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs

data class RamInfo(
    val totalRamMb: Long,
    val availableRamMb: Long,
    val usedRamMb: Long,
    val usagePercent: Int
)

data class BatteryInfo(
    val levelPercent: Int,
    val isCharging: Boolean,
    val chargingStatus: String,
    val healthStatus: String,
    val temperatureCelsius: Float
)

data class StorageInfo(
    val totalStorageGb: Double,
    val usedStorageGb: Double,
    val availableStorageGb: Double,
    val usagePercent: Int
)

class DeviceMonitor(context: Context) {

    private val appContext = context.applicationContext

    private val activityManager =
        appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager

    fun getRamInfo(): RamInfo {
        val memoryInfo = ActivityManager.MemoryInfo()

        activityManager.getMemoryInfo(memoryInfo)

        val totalRam = memoryInfo.totalMem / (1024 * 1024)
        val availableRam = memoryInfo.availMem / (1024 * 1024)
        val usedRam = totalRam - availableRam

        val usagePercent = if (totalRam > 0) {
            ((usedRam * 100) / totalRam).toInt()
        } else {
            0
        }

        return RamInfo(
            totalRamMb = totalRam,
            availableRamMb = availableRam,
            usedRamMb = usedRam,
            usagePercent = usagePercent
        )
    }

    fun getBatteryInfo(): BatteryInfo? {
        val intent = appContext.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        ) ?: return null

        val level = intent.getIntExtra(
            BatteryManager.EXTRA_LEVEL,
            -1
        )

        val scale = intent.getIntExtra(
            BatteryManager.EXTRA_SCALE,
            -1
        )

        val batteryPercent = if (level >= 0 && scale > 0) {
            (level * 100) / scale
        } else {
            -1
        }

        val status = intent.getIntExtra(
            BatteryManager.EXTRA_STATUS,
            BatteryManager.BATTERY_STATUS_UNKNOWN
        )

        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val chargingStatus = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
            else -> "Unknown"
        }

        val health = intent.getIntExtra(
            BatteryManager.EXTRA_HEALTH,
            BatteryManager.BATTERY_HEALTH_UNKNOWN
        )

        val healthStatus = when (health) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Failure"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Unknown"
        }

        val temperatureTenths = intent.getIntExtra(
            BatteryManager.EXTRA_TEMPERATURE,
            -1
        )

        val temperature = if (temperatureTenths >= 0) {
            temperatureTenths / 10f
        } else {
            -1f
        }

        return BatteryInfo(
            levelPercent = batteryPercent,
            isCharging = charging,
            chargingStatus = chargingStatus,
            healthStatus = healthStatus,
            temperatureCelsius = temperature
        )
    }

    fun getStorageInfo(): StorageInfo {
        val storagePath = Environment.getDataDirectory()
        val statFs = StatFs(storagePath.path)

        val blockSize = statFs.blockSizeLong
        val totalBytes = statFs.blockCountLong * blockSize
        val availableBytes = statFs.availableBlocksLong * blockSize
        val usedBytes = totalBytes - availableBytes

        val bytesPerGb = 1024.0 * 1024.0 * 1024.0

        val totalGb = totalBytes / bytesPerGb
        val availableGb = availableBytes / bytesPerGb
        val usedGb = usedBytes / bytesPerGb

        val usagePercent = if (totalBytes > 0) {
            ((usedBytes.toDouble() / totalBytes.toDouble()) * 100)
                .toInt()
                .coerceIn(0, 100)
        } else {
            0
        }

        return StorageInfo(
            totalStorageGb = totalGb,
            usedStorageGb = usedGb,
            availableStorageGb = availableGb,
            usagePercent = usagePercent
        )
    }
}
