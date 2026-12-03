package com.nexora.app.monitoring

import android.app.ActivityManager
import android.content.Context

data class RamInfo(
    val totalRamMb: Long,
    val availableRamMb: Long,
    val usedRamMb: Long,
    val usagePercent: Int
)

class DeviceMonitor(context: Context) {

    private val activityManager =
        context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager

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
}
