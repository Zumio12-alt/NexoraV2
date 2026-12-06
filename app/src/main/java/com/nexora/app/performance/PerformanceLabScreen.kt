package com.nexora.app.performance

import android.content.Context
import android.content.Intent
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
import androidx.core.content.ContextCompat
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

private data class LiveStabilitySample(
    val ramMb: Long,
    val batteryTemp: Float,
    val thermal: Int
)

private data class SavedStabilityReport(
    val timestamp: Long,
    val durationMs: Long,
    val sampleCount: Int,
    val minimumRamMb: Long,
    val lastBatteryTemp: Float,
    val peakThermal: Int,
    val events: List<String>
)

@Composable
fun PerformanceLabScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(StabilityMonitorService.PREFS, Context.MODE_PRIVATE) }
    var running by remember { mutableStateOf(prefs.getBoolean(StabilityMonitorService.KEY_RUNNING, false)) }
    var startedAt by remember { mutableStateOf(prefs.getLong(StabilityMonitorService.KEY_STARTED_AT, 0L)) }
    var sampleCount by remember { mutableStateOf(prefs.getInt(StabilityMonitorService.KEY_SAMPLES, 0)) }
    var latest by remember { mutableStateOf(readLiveSample(prefs)) }
    val events = remember { mutableStateListOf<String>() }
    val history = remember { mutableStateListOf<SavedStabilityReport>().apply { addAll(readSavedReports(prefs)) } }
    var elapsedSeconds by remember { mutableStateOf(0L) }

    LaunchedEffect(Unit) {
        while (true) {
            running = prefs.getBoolean(StabilityMonitorService.KEY_RUNNING, false)
            startedAt = prefs.getLong(StabilityMonitorService.KEY_STARTED_AT, 0L)
            sampleCount = prefs.getInt(StabilityMonitorService.KEY_SAMPLES, 0)
            latest = readLiveSample(prefs)
            elapsedSeconds = if (running && startedAt > 0L)
                ((System.currentTimeMillis() - startedAt) / 1000L).coerceAtLeast(0L) else 0L
            events.clear()
            events.addAll(readLiveEvents(prefs))
            val refreshed = readSavedReports(prefs)
            history.clear()
            history.addAll(refreshed)
            delay(1000L)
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
            Text("Monitor while you play.", color = LabText, fontSize = 19.sp,
                fontWeight = FontWeight.Black)
            Text(
                "Runs in a foreground service with an ongoing Android notification. Samples available RAM, battery temperature and Android thermal severity every 5 seconds, including while CODM is in front.",
                color = LabMuted, fontSize = 9.sp, lineHeight = 14.sp
            )
        }

        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(if (running) "BACKGROUND SERVICE ACTIVE" else "MONITOR IDLE",
                color = if (running) LabLime else LabMuted, fontSize = 9.sp, fontWeight = FontWeight.Black)
            Text(if (running) formatElapsed(elapsedSeconds) else "5-SECOND SAMPLING",
                color = LabText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }

        latest?.let {
            LabMetricRow("AVAILABLE RAM", "${it.ramMb} MB")
            LabMetricRow("BATTERY TEMPERATURE", formatTemp(it.batteryTemp))
            LabMetricRow("THERMAL SEVERITY", thermalLabel(it.thermal))
            LabMetricRow("SAMPLES COLLECTED", sampleCount.toString())
        } ?: run {
            LabMetricRow("AVAILABLE RAM", "Waiting for session")
            LabMetricRow("BATTERY TEMPERATURE", "—")
            LabMetricRow("THERMAL SEVERITY", "—")
            LabMetricRow("SAMPLES COLLECTED", sampleCount.toString())
        }

        if (running) {
            OutlinedButton(
                onClick = {
                    context.startService(Intent(context, StabilityMonitorService::class.java).apply {
                        action = StabilityMonitorService.ACTION_STOP
                    })
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(11.dp)
            ) { Text("STOP SERVICE & SAVE REPORT", fontSize = 9.sp, fontWeight = FontWeight.Black) }
        } else {
            Button(
                onClick = {
                    val intent = Intent(context, StabilityMonitorService::class.java).apply {
                        action = StabilityMonitorService.ACTION_START
                    }
                    ContextCompat.startForegroundService(context, intent)
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = LabLime, contentColor = Color(0xFF090B0E)),
                shape = RoundedCornerShape(11.dp)
            ) { Text("START BACKGROUND MONITOR", fontSize = 9.sp, fontWeight = FontWeight.Black) }
        }

        if (events.isNotEmpty()) {
            Text("LIVE STABILITY EVENTS", color = LabAlert, fontSize = 8.sp, fontWeight = FontWeight.Black)
            events.takeLast(4).reversed().forEach { event ->
                Text("• $event", color = LabText, fontSize = 9.sp, lineHeight = 14.sp)
            }
        } else {
            Text(if (running) "No stability events detected in this session." else "Start monitoring to collect a session report.",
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
                    LabMetricRow("MIN AVAILABLE RAM", "${report.minimumRamMb} MB")
                    LabMetricRow("LAST BATTERY TEMP", formatTemp(report.lastBatteryTemp))
                    LabMetricRow("PEAK THERMAL", thermalLabel(report.peakThermal))
                    LabMetricRow("STABILITY EVENTS", report.events.size.toString())
                    report.events.take(3).forEach { event ->
                        Text("• $event", color = LabMuted, fontSize = 8.sp, lineHeight = 12.sp)
                    }
                }
            }
            OutlinedButton(
                onClick = {
                    prefs.edit().remove(StabilityMonitorService.KEY_REPORTS).apply()
                    history.clear()
                },
                enabled = !running,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            ) { Text("CLEAR SESSION HISTORY", fontSize = 8.sp) }
        }
    }
}

private fun readLiveSample(prefs: android.content.SharedPreferences): LiveStabilitySample? =
    runCatching {
        val json = JSONObject(prefs.getString(StabilityMonitorService.KEY_LATEST, null) ?: return null)
        LiveStabilitySample(json.getLong("ram"), json.getDouble("battery").toFloat(), json.getInt("thermal"))
    }.getOrNull()

private fun readLiveEvents(prefs: android.content.SharedPreferences): List<String> = runCatching {
    val array = JSONArray(prefs.getString(StabilityMonitorService.KEY_EVENTS, "[]"))
    (0 until array.length()).map { array.getString(it).substringAfter("|") }
}.getOrDefault(emptyList())

private fun readSavedReports(prefs: android.content.SharedPreferences): List<SavedStabilityReport> = runCatching {
    val array = JSONArray(prefs.getString(StabilityMonitorService.KEY_REPORTS, "[]"))
    (0 until array.length()).map { index ->
        val item = array.getJSONObject(index)
        val eventArray = item.optJSONArray("events") ?: JSONArray()
        SavedStabilityReport(
            item.optLong("timestamp"),
            item.optLong("durationMs"),
            item.optInt("sampleCount"),
            item.optLong("minimumAvailableRamMb"),
            item.optDouble("averageBatteryTempC", -1.0).toFloat(),
            item.optInt("peakThermalStatus", -1),
            (0 until eventArray.length()).map { eventArray.getString(it) }
        )
    }
}.getOrDefault(emptyList())

@Composable
private fun LabMetricRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = LabMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f))
        Text(value, color = LabText, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
    }
}

private fun thermalLabel(status: Int): String = StabilityMonitorService.thermalLabel(status)
private fun formatTemp(value: Float): String =
    if (value >= 0f) "${"%.1f".format(Locale.US, value)} °C" else "Unavailable"
private fun formatElapsed(seconds: Long): String =
    String.format(Locale.US, "%02d:%02d:%02d", seconds / 3600, (seconds % 3600) / 60, seconds % 60)
