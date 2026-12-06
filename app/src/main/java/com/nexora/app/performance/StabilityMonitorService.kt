package com.nexora.app.performance

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.app.ActivityManager
import androidx.core.app.NotificationCompat
import com.nexora.app.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

class StabilityMonitorService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null
    private val prefs by lazy {
        getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopMonitoring()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                startForegroundCompat()
                beginMonitoring(reset = true)
            }
            else -> {
                if (prefs.getBoolean(KEY_RUNNING, false)) {
                    startForegroundCompat()
                    beginMonitoring(reset = false)
                } else {
                    stopSelf()
                }
            }
        }
        return START_STICKY
    }

    private fun startForegroundCompat() {
        val openIntent = Intent(this, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            this, 10, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentTitle("NEXORA stability monitor")
            .setContentText("Monitoring device telemetry every 5 seconds")
            .setContentIntent(pending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun beginMonitoring(reset: Boolean) {
        if (monitorJob?.isActive == true) return
        if (reset) {
            val first = captureSample()
            prefs.edit()
                .putBoolean(KEY_RUNNING, true)
                .putLong(KEY_STARTED_AT, System.currentTimeMillis())
                .putLong(KEY_PEAK_RAM, first.ramMb)
                .putLong(KEY_MIN_RAM, first.ramMb)
                .putInt(KEY_SAMPLES, 0)
                .putInt(KEY_PEAK_THERMAL, first.thermal)
                .putString(KEY_EVENTS, JSONArray().toString())
                .putString(KEY_LATEST, first.toJson().toString())
                .apply()
        } else {
            prefs.edit().putBoolean(KEY_RUNNING, true).apply()
        }

        monitorJob = scope.launch {
            while (isActive && prefs.getBoolean(KEY_RUNNING, false)) {
                val sample = captureSample()
                val previous = readLatest()
                val peakRam = prefs.getLong(KEY_PEAK_RAM, sample.ramMb)
                val minimumRam = minOf(prefs.getLong(KEY_MIN_RAM, sample.ramMb), sample.ramMb)
                val nextPeak = maxOf(peakRam, sample.ramMb)
                val count = prefs.getInt(KEY_SAMPLES, 0) + 1
                val events = readEvents().toMutableList()

                if (peakRam > 0L && sample.ramMb < peakRam) {
                    val drop = peakRam - sample.ramMb
                    val percent = drop.toDouble() / peakRam.toDouble()
                    if (drop >= 256L && percent >= 0.25 && events.none { it.startsWith("RAM_DROP") }) {
                        events.add("RAM_DROP|Available RAM fell ${drop} MB (${(percent * 100).toInt()}%) below the session peak.")
                    }
                }
                if (sample.thermal >= 2 && previous != null && sample.thermal > previous.thermal) {
                    events.add("THERMAL|Android thermal severity increased to ${thermalLabel(sample.thermal)}.")
                }
                if (sample.batteryTemp >= 0f && previous != null && previous.batteryTemp >= 0f &&
                    sample.batteryTemp - previous.batteryTemp >= 3f) {
                    events.add("BATTERY|Battery temperature rose by ${"%.1f".format(Locale.US, sample.batteryTemp - previous.batteryTemp)} °C.")
                }

                val peakThermal = maxOf(prefs.getInt(KEY_PEAK_THERMAL, -1), sample.thermal)
                prefs.edit()
                    .putLong(KEY_PEAK_RAM, nextPeak)
                    .putLong(KEY_MIN_RAM, minimumRam)
                    .putInt(KEY_SAMPLES, count)
                    .putInt(KEY_PEAK_THERMAL, peakThermal)
                    .putString(KEY_LATEST, sample.toJson().toString())
                    .putString(KEY_EVENTS, JSONArray(events.takeLast(20)).toString())
                    .apply()
                delay(SAMPLE_INTERVAL_MS)
            }
        }
    }

    private fun stopMonitoring() {
        monitorJob?.cancel()
        monitorJob = null
        if (prefs.getBoolean(KEY_RUNNING, false)) {
            val started = prefs.getLong(KEY_STARTED_AT, System.currentTimeMillis())
            val latest = readLatest()
            val events = readEvents()
            val reports = runCatching { JSONArray(prefs.getString(KEY_REPORTS, "[]")) }
                .getOrDefault(JSONArray())
            val temps = mutableListOf<Float>()
            val averageTemp = if (latest != null && latest.batteryTemp >= 0f) latest.batteryTemp else -1f
            val report = JSONObject().apply {
                put("timestamp", started)
                put("durationMs", (System.currentTimeMillis() - started).coerceAtLeast(0L))
                put("sampleCount", prefs.getInt(KEY_SAMPLES, 0) + if (latest == null) 0 else 1)
                put("minimumAvailableRamMb", prefs.getLong(KEY_MIN_RAM, 0L))
                put("averageBatteryTempC", averageTemp.toDouble())
                put("peakThermalStatus", prefs.getInt(KEY_PEAK_THERMAL, -1))
                put("events", JSONArray(events.map { it.substringAfter("|") }))
            }
            reports.put(0, report)
            val trimmed = JSONArray()
            for (i in 0 until minOf(reports.length(), 10)) trimmed.put(reports.get(i))
            prefs.edit().putString(KEY_REPORTS, trimmed.toString())
                .putBoolean(KEY_RUNNING, false).apply()
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun captureSample(): Sample {
        val manager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memory = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(memory)
        val battery = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val rawTemp = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        val power = getSystemService(Context.POWER_SERVICE) as PowerManager
        val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { power.currentThermalStatus }.getOrDefault(-1)
        } else -1
        return Sample(
            System.currentTimeMillis(),
            memory.availMem / (1024L * 1024L),
            if (rawTemp >= 0) rawTemp / 10f else -1f,
            thermal
        )
    }

    private fun readLatest(): Sample? = runCatching {
        val json = JSONObject(prefs.getString(KEY_LATEST, null) ?: return null)
        Sample(json.getLong("time"), json.getLong("ram"), json.getDouble("battery").toFloat(), json.getInt("thermal"))
    }.getOrNull()

    private fun readEvents(): List<String> = runCatching {
        val array = JSONArray(prefs.getString(KEY_EVENTS, "[]"))
        (0 until array.length()).map { array.getString(it) }
    }.getOrDefault(emptyList())

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Stability monitoring", NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Persistent notification while NEXORA monitors device telemetry." }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    data class Sample(val time: Long, val ramMb: Long, val batteryTemp: Float, val thermal: Int) {
        fun toJson() = JSONObject().put("time", time).put("ram", ramMb)
            .put("battery", batteryTemp.toDouble()).put("thermal", thermal)
    }

    companion object {
        const val PREFS = "nexora_stability_monitor"
        const val ACTION_START = "com.nexora.app.action.START_STABILITY_MONITOR"
        const val ACTION_STOP = "com.nexora.app.action.STOP_STABILITY_MONITOR"
        const val CHANNEL_ID = "nexora_stability_monitor_channel"
        const val NOTIFICATION_ID = 4120
        const val SAMPLE_INTERVAL_MS = 5000L
        const val KEY_RUNNING = "service_running"
        const val KEY_STARTED_AT = "service_started_at"
        const val KEY_PEAK_RAM = "service_peak_ram"
        const val KEY_MIN_RAM = "service_min_ram"
        const val KEY_SAMPLES = "service_samples"
        const val KEY_PEAK_THERMAL = "service_peak_thermal"
        const val KEY_LATEST = "service_latest"
        const val KEY_EVENTS = "service_events"
        const val KEY_REPORTS = "reports"

        fun thermalLabel(status: Int): String = when (status) {
            0 -> "Normal"; 1 -> "Light"; 2 -> "Moderate"; 3 -> "Severe"
            4 -> "Critical"; 5 -> "Emergency"; 6 -> "Shutdown"; else -> "Unavailable"
        }
    }
}
