package com.nexora.app.performance

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val LabPanel = Color(0xFF14191F)
private val LabLine = Color(0xFF29323B)
private val LabLime = Color(0xFFC8F36A)
private val LabText = Color(0xFFF2F5F0)
private val LabMuted = Color(0xFF8D98A2)
private val LabAlert = Color(0xFFFFA36B)

private data class StabilitySample(
    val timestamp: Long,
    val availableRamMb: Long,
    val batteryTempC: Float,
    val thermalStatus: Int
)

private data class StabilityReport(
    val timestamp: Long,
    val durationMs: Long,
    val sampleCount: Int,
    val minimumAvailableRamMb: Long,
    val averageBatteryTempC: Float,
    val peakThermalStatus: Int,
    val events: List<String>
)

@Composable
fun PerformanceLabScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("nexora_stability_monitor", Context.MODE_PRIVATE) }
    val history = remember { mutableStateListOf<StabilityReport>().apply { addAll(loadStabilityReports(prefs)) } }
    val events = remember { mutableStateListOf<String>() }
    var running by remember { mutableStateOf(false) }
    var startedAt by remember { mutableStateOf(0L) }
    var elapsedSeconds by remember { mutableStateOf(0L) }
    var samples by remember { mutableStateOf<List<StabilitySample>>(emptyList()) }
    var latest by remember { mutableStateOf<StabilitySample?>(null) }
    var peakRamMb by remember { mutableStateOf(0L) }
    var previousThermal by remember { mutableStateOf(-1) }
    var ramDropActive by remember { mutableStateOf(false) }

    LaunchedEffect(running) {
        while (running) {
            val sample = captureStabilitySample(context)
            val previous = latest
            samples = samples + sample
            latest = sample
            elapsedSeconds = ((System.currentTimeMillis() - startedAt) / 1000L).coerceAtLeast(0L)

            if (peakRamMb == 0L || sample.availableRamMb > peakRamMb) {
                peakRamMb = sample.availableRamMb
                ramDropActive = false
            } else {
                val dropMb = peakRamMb - sample.availableRamMb
                val dropPercent = dropMb.toDouble() / peakRamMb.toDouble()
                if (!ramDropActive && dropMb >= 256L && dropPercent >= 0.25) {
                    addStabilityEvent(events, "Available RAM dropped by ${dropMb} MB (${(dropPercent * 100).toInt()}%) from this session's observed peak.")
                    ramDropActive = true
                } else if (dropPercent < 0.15) {
                    ramDropActive = false
                }
            }

            if (sample.thermalStatus >= 2 && previousThermal >= 0 && sample.thermalStatus > previousThermal) {
                addStabilityEvent(events, "Android thermal severity increased to ${thermalLabel(sample.thermalStatus)}.")
            }
            if (previous != null && previous.batteryTempC >= 0f && sample.batteryTempC >= 0f &&
                sample.batteryTempC - previous.batteryTempC >= 3f) {
                addStabilityEvent(events, "Battery temperature rose by ${"%.1f".format(Locale.US, sample.batteryTempC - previous.batteryTempC)} °C between samples.")
            }
            previousThermal = sample.thermalStatus
            delay(5000L)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth().background(LabPanel, RoundedCornerShape(20.dp))
            .border(1.dp, LabLine, RoundedCornerShape(20.dp)).padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("NEXORA STABILITY MONITOR", color = LabLime, fontSize = 9.sp,
                fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
            Text("Know how your session is holding up.", color = LabText, fontSize = 19.sp,
                fontWeight = FontWeight.Black)
            Text(
                "Live system telemetry while you play. Samples available RAM, battery temperature and Android thermal severity every 5 seconds. It does not measure game FPS or detect game crashes.",
                color = LabMuted, fontSize = 9.sp, lineHeight = 14.sp
            )
        }

        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(if (running) "MONITORING LIVE" else "MONITOR IDLE",
                color = if (running) LabLime else LabMuted, fontSize = 9.sp, fontWeight = FontWeight.Black)
            Text(if (running) formatElapsed(elapsedSeconds) else "5-SECOND SAMPLING",
                color = LabText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }

        latest?.let {
            LabMetricRow("AVAILABLE RAM", "${it.availableRamMb} MB")
            LabMetricRow("BATTERY TEMPERATURE", formatTemp(it.batteryTempC))
            LabMetricRow("THERMAL SEVERITY", thermalLabel(it.thermalStatus))
            LabMetricRow("SESSION SAMPLES", samples.size.toString())
        } ?: run {
            LabMetricRow("AVAILABLE RAM", "Waiting for session")
            LabMetricRow("BATTERY TEMPERATURE", "—")
            LabMetricRow("THERMAL SEVERITY", "—")
        }

        if (running) {
            Button(
                onClick = {
                    val finalSample = captureStabilitySample(context)
                    val allSamples = samples + finalSample
                    val report = buildStabilityReport(startedAt, allSamples, events.toList())
                    history.add(0, report)
                    while (history.size > 10) history.removeAt(history.lastIndex)
                    saveStabilityReports(prefs, history)
                    latest = finalSample
                    running = false
                    samples = emptyList()
                    elapsedSeconds = 0L
                    peakRamMb = 0L
                    previousThermal = -1
                    ramDropActive = false
                    events.clear()
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = LabLime, contentColor = Color(0xFF090B0E)),
                shape = RoundedCornerShape(11.dp)
            ) { Text("STOP MONITORING & SAVE REPORT", fontSize = 9.sp, fontWeight = FontWeight.Black) }
        } else {
            Button(
                onClick = {
                    val first = captureStabilitySample(context)
                    samples = listOf(first)
                    latest = first
                    startedAt = System.currentTimeMillis()
                    elapsedSeconds = 0L
                    peakRamMb = first.availableRamMb
                    previousThermal = first.thermalStatus
                    ramDropActive = false
                    events.clear()
                    running = true
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = LabLime, contentColor = Color(0xFF090B0E)),
                shape = RoundedCornerShape(11.dp)
            ) { Text("START LIVE MONITOR", fontSize = 9.sp, fontWeight = FontWeight.Black) }
        }

        if (events.isNotEmpty()) {
            Text("LIVE STABILITY EVENTS", color = LabAlert, fontSize = 8.sp, fontWeight = FontWeight.Black)
            events.takeLast(4).reversed().forEach { event ->
                Text("• $event", color = LabText, fontSize = 9.sp, lineHeight = 14.sp)
            }
        } else {
            Text(if (running) "No stability events detected in this session." else "Session events will appear here when monitoring is active.",
                color = LabMuted, fontSize = 9.sp)
        }

        if (history.isNotEmpty()) {
            Text("SAVED SESSION REPORTS", color = LabLime, fontSize = 8.sp, fontWeight = FontWeight.Black)
            history.take(5).forEach { report ->
                val date = SimpleDateFormat("MMM d • HH:mm", Locale.getDefault()).format(Date(report.timestamp))
                Column(
                    modifier = Modifier.fillMaxWidth().background(Color(0xFF0D1217), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LabMetricRow(date, formatElapsed(report.durationMs / 1000L))
                    LabMetricRow("SAMPLES", report.sampleCount.toString())
                    LabMetricRow("MIN AVAILABLE RAM", "${report.minimumAvailableRamMb} MB")
                    LabMetricRow("AVG BATTERY TEMP", formatTemp(report.averageBatteryTempC))
                    LabMetricRow("PEAK THERMAL", thermalLabel(report.peakThermalStatus))
                    LabMetricRow("STABILITY EVENTS", report.events.size.toString())
                    report.events.take(3).forEach { event ->
                        Text("• $event", color = LabMuted, fontSize = 8.sp, lineHeight = 12.sp)
                    }
                }
            }
            OutlinedButton(
                onClick = {
                    history.clear()
                    prefs.edit().remove("reports").apply()
                },
                enabled = !running,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            ) { Text("CLEAR SESSION HISTORY", fontSize = 8.sp) }
        }
    }
}

private fun addStabilityEvent(events: MutableList<String>, message: String) {
    if (events.size < 20) events.add(message)
}

private fun captureStabilitySample(context: Context): StabilitySample {
    val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val memory = ActivityManager.MemoryInfo()
    manager.getMemoryInfo(memory)
    val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val rawTemp = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
    val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    val thermal = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
        runCatching { power.currentThermalStatus }.getOrDefault(-1)
    } else -1
    return StabilitySample(
        System.currentTimeMillis(),
        memory.availMem / (1024L * 1024L),
        if (rawTemp >= 0) rawTemp / 10f else -1f,
        thermal
    )
}

private fun buildStabilityReport(startedAt: Long, samples: List<StabilitySample>, events: List<String>): StabilityReport {
    val validTemps = samples.map { it.batteryTempC }.filter { it >= 0f }
    return StabilityReport(
        timestamp = startedAt,
        durationMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L),
        sampleCount = samples.size,
        minimumAvailableRamMb = samples.minOfOrNull { it.availableRamMb } ?: 0L,
        averageBatteryTempC = if (validTemps.isEmpty()) -1f else validTemps.average().toFloat(),
        peakThermalStatus = samples.map { it.thermalStatus }.filter { it >= 0 }.maxOrNull() ?: -1,
        events = events
    )
}

private fun saveStabilityReports(prefs: android.content.SharedPreferences, reports: List<StabilityReport>) {
    val array = JSONArray()
    reports.forEach { report ->
        val eventArray = JSONArray()
        report.events.forEach { eventArray.put(it) }
        array.put(JSONObject().apply {
            put("timestamp", report.timestamp)
            put("durationMs", report.durationMs)
            put("sampleCount", report.sampleCount)
            put("minimumAvailableRamMb", report.minimumAvailableRamMb)
            put("averageBatteryTempC", report.averageBatteryTempC.toDouble())
            put("peakThermalStatus", report.peakThermalStatus)
            put("events", eventArray)
        })
    }
    prefs.edit().putString("reports", array.toString()).apply()
}

private fun loadStabilityReports(prefs: android.content.SharedPreferences): List<StabilityReport> {
    val raw = prefs.getString("reports", null) ?: return emptyList()
    return runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            val eventArray = item.optJSONArray("events") ?: JSONArray()
            StabilityReport(
                item.getLong("timestamp"),
                item.getLong("durationMs"),
                item.getInt("sampleCount"),
                item.getLong("minimumAvailableRamMb"),
                item.optDouble("averageBatteryTempC", -1.0).toFloat(),
                item.optInt("peakThermalStatus", -1),
                (0 until eventArray.length()).map { eventArray.getString(it) }
            )
        }
    }.getOrDefault(emptyList())
}

@Composable
private fun LabMetricRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = LabMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f))
        Text(value, color = LabText, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
    }
}

private fun thermalLabel(status: Int): String = when (status) {
    0 -> "Normal"
    1 -> "Light"
    2 -> "Moderate"
    3 -> "Severe"
    4 -> "Critical"
    5 -> "Emergency"
    6 -> "Shutdown"
    else -> "Unavailable"
}

private fun formatTemp(value: Float): String =
    if (value >= 0f) "${"%.1f".format(Locale.US, value)} °C" else "Unavailable"

private fun formatElapsed(seconds: Long): String =
    String.format(Locale.US, "%02d:%02d:%02d", seconds / 3600, (seconds % 3600) / 60, seconds % 60)
