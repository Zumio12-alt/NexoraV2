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

private data class LabSample(
    val availableRamMb: Long,
    val batteryTempC: Float,
    val thermalStatus: Int
)

private data class LabRun(
    val type: String,
    val timestamp: Long,
    val durationMs: Long,
    val samples: Int,
    val averageAvailableRamMb: Long,
    val minimumAvailableRamMb: Long,
    val averageBatteryTempC: Float,
    val peakThermalStatus: Int
)

@Composable
fun PerformanceLabScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("nexora_performance_lab", Context.MODE_PRIVATE) }
    val history = remember {
        mutableStateListOf<LabRun>().apply { addAll(loadRuns(prefs)) }
    }
    var testType by remember { mutableStateOf("BASELINE") }
    var running by remember { mutableStateOf(false) }
    var startedAt by remember { mutableStateOf(0L) }
    var samples by remember { mutableStateOf<List<LabSample>>(emptyList()) }
    var elapsedSeconds by remember { mutableStateOf(0L) }
    var latest by remember { mutableStateOf<LabSample?>(null) }

    LaunchedEffect(running) {
        while (running) {
            val sample = captureLabSample(context)
            samples = samples + sample
            latest = sample
            elapsedSeconds = ((System.currentTimeMillis() - startedAt) / 1000L).coerceAtLeast(0L)
            delay(5000L)
        }
    }

    val baseline = history.firstOrNull { it.type == "BASELINE" }
    val tuned = history.firstOrNull { it.type == "TUNED" }

    Column(
        modifier = Modifier.fillMaxWidth().background(LabPanel, RoundedCornerShape(20.dp))
            .border(1.dp, LabLine, RoundedCornerShape(20.dp)).padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("NEXORA PERFORMANCE LAB", color = LabLime, fontSize = 9.sp,
                fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
            Text("Measure the difference.", color = LabText, fontSize = 19.sp, fontWeight = FontWeight.Black)
            Text(
                "Collects system memory, battery temperature and Android thermal severity while you play. It does not claim to measure in-game FPS.",
                color = LabMuted, fontSize = 9.sp, lineHeight = 14.sp
            )
        }

        Text("TEST PROFILE", color = LabLime, fontSize = 8.sp, fontWeight = FontWeight.Black)
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("BASELINE", "TUNED").forEach { type ->
                val selected = testType == type
                OutlinedButton(
                    onClick = { if (!running) testType = type },
                    enabled = !running,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (selected) LabLime else LabText
                    )
                ) {
                    Text(if (selected) "● $type" else type, fontSize = 9.sp, fontWeight = FontWeight.Black)
                }
            }
        }
        Text(
            if (testType == "BASELINE")
                "Baseline: run CODM with the stock/default Game Manager configuration."
            else
                "Tuned: apply your selected NEXORA override first (currently 120 FPS, native scale).",
            color = LabMuted, fontSize = 9.sp, lineHeight = 14.sp
        )

        if (running) {
            Text("TEST RUNNING • ${formatElapsed(elapsedSeconds)}", color = LabLime,
                fontSize = 12.sp, fontWeight = FontWeight.Black)
            latest?.let {
                LabMetricRow("AVAILABLE RAM", "${it.availableRamMb} MB")
                LabMetricRow("BATTERY TEMPERATURE", if (it.batteryTempC >= 0f) "${"%.1f".format(Locale.US, it.batteryTempC)} °C" else "Unavailable")
                LabMetricRow("THERMAL SEVERITY", thermalLabel(it.thermalStatus))
            }
            Text("${samples.size} samples • one sample every 5 seconds", color = LabMuted, fontSize = 8.sp)
            Button(
                onClick = {
                    val finalSample = captureLabSample(context)
                    val all = samples + finalSample
                    val run = buildRun(testType, startedAt, all)
                    history.add(0, run)
                    while (history.size > 10) history.removeAt(history.lastIndex)
                    saveRuns(prefs, history)
                    samples = emptyList()
                    running = false
                    elapsedSeconds = 0L
                    latest = finalSample
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = LabLime, contentColor = Color(0xFF090B0E)),
                shape = RoundedCornerShape(11.dp)
            ) { Text("STOP & SAVE TEST", fontSize = 9.sp, fontWeight = FontWeight.Black) }
        } else {
            Button(
                onClick = {
                    samples = listOf(captureLabSample(context))
                    latest = samples.first()
                    startedAt = System.currentTimeMillis()
                    elapsedSeconds = 0L
                    running = true
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = LabLime, contentColor = Color(0xFF090B0E)),
                shape = RoundedCornerShape(11.dp)
            ) { Text("START ${testType} TEST", fontSize = 9.sp, fontWeight = FontWeight.Black) }
        }

        if (baseline != null && tuned != null) {
            Text("BASELINE VS TUNED", color = LabLime, fontSize = 8.sp, fontWeight = FontWeight.Black)
            LabMetricRow("AVAILABLE RAM • AVG", "${baseline.averageAvailableRamMb} → ${tuned.averageAvailableRamMb} MB")
            LabMetricRow("AVAILABLE RAM • MIN", "${baseline.minimumAvailableRamMb} → ${tuned.minimumAvailableRamMb} MB")
            LabMetricRow("BATTERY TEMP • AVG", "${formatTemp(baseline.averageBatteryTempC)} → ${formatTemp(tuned.averageBatteryTempC)}")
            LabMetricRow("THERMAL PEAK", "${thermalLabel(baseline.peakThermalStatus)} → ${thermalLabel(tuned.peakThermalStatus)}")
            Text("These are system-level observations, not a controlled FPS benchmark. Repeat each test under similar conditions.", color = LabMuted, fontSize = 8.sp, lineHeight = 13.sp)
        } else {
            Text("Run one BASELINE test and one TUNED test to unlock the comparison.", color = LabMuted, fontSize = 9.sp)
        }

        if (history.isNotEmpty()) {
            Text("SAVED TESTS", color = LabLime, fontSize = 8.sp, fontWeight = FontWeight.Black)
            history.take(5).forEach { run ->
                val date = SimpleDateFormat("MMM d • HH:mm", Locale.getDefault()).format(Date(run.timestamp))
                Column(
                    modifier = Modifier.fillMaxWidth().background(Color(0xFF0D1217), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    LabMetricRow("${run.type} • $date", formatElapsed(run.durationMs / 1000L))
                    LabMetricRow("AVG AVAILABLE RAM", "${run.averageAvailableRamMb} MB")
                    LabMetricRow("AVG BATTERY TEMP", formatTemp(run.averageBatteryTempC))
                    LabMetricRow("PEAK THERMAL", thermalLabel(run.peakThermalStatus))
                    Text("${run.samples} samples", color = LabMuted, fontSize = 8.sp)
                }
            }
            OutlinedButton(
                onClick = {
                    history.clear()
                    prefs.edit().remove("runs").apply()
                },
                enabled = !running,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            ) { Text("CLEAR TEST HISTORY", fontSize = 8.sp) }
        }
    }
}

private fun captureLabSample(context: Context): LabSample {
    val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val memory = ActivityManager.MemoryInfo()
    manager.getMemoryInfo(memory)
    val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val rawTemp = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
    val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    val thermal = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
        power.currentThermalStatus
    } else {
        -1
    }
    return LabSample(memory.availMem / (1024L * 1024L), if (rawTemp >= 0) rawTemp / 10f else -1f, thermal)
}

private fun buildRun(type: String, startedAt: Long, samples: List<LabSample>): LabRun {
    val validTemps = samples.map { it.batteryTempC }.filter { it >= 0f }
    return LabRun(
        type = type,
        timestamp = startedAt,
        durationMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L),
        samples = samples.size,
        averageAvailableRamMb = samples.map { it.availableRamMb }.average().toLong(),
        minimumAvailableRamMb = samples.minOf { it.availableRamMb },
        averageBatteryTempC = if (validTemps.isEmpty()) -1f else validTemps.average().toFloat(),
        peakThermalStatus = samples.maxOf { it.thermalStatus }
    )
}

private fun saveRuns(prefs: android.content.SharedPreferences, runs: List<LabRun>) {
    val array = JSONArray()
    runs.forEach { run ->
        array.put(JSONObject().apply {
            put("type", run.type)
            put("timestamp", run.timestamp)
            put("durationMs", run.durationMs)
            put("samples", run.samples)
            put("averageAvailableRamMb", run.averageAvailableRamMb)
            put("minimumAvailableRamMb", run.minimumAvailableRamMb)
            put("averageBatteryTempC", run.averageBatteryTempC.toDouble())
            put("peakThermalStatus", run.peakThermalStatus)
        })
    }
    prefs.edit().putString("runs", array.toString()).apply()
}

private fun loadRuns(prefs: android.content.SharedPreferences): List<LabRun> {
    val raw = prefs.getString("runs", null) ?: return emptyList()
    return runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            LabRun(
                item.getString("type"),
                item.getLong("timestamp"),
                item.getLong("durationMs"),
                item.getInt("samples"),
                item.getLong("averageAvailableRamMb"),
                item.getLong("minimumAvailableRamMb"),
                item.optDouble("averageBatteryTempC", -1.0).toFloat(),
                item.getInt("peakThermalStatus")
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
