package com.nexora.app.performance

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import rikka.shizuku.Shizuku
import java.util.Locale

private val EnginePanel = Color(0xFF14191F)
private val EngineLine = Color(0xFF29323B)
private val EngineLime = Color(0xFFC8F36A)
private val EngineText = Color(0xFFF2F5F0)
private val EngineMuted = Color(0xFF8D98A2)
private val EngineViolet = Color(0xFF8292FF)
private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
private const val SHIZUKU_PERMISSION_REQUEST = 7301

private data class BridgeState(
    val installed: Boolean,
    val running: Boolean,
    val permissionGranted: Boolean,
    val uid: Int?
)

private data class DeviceSnapshot(
    val model: String,
    val android: String,
    val ram: String,
    val cpu: String,
    val abi: String,
    val thermalApi: String,
    val thermalStatus: String,
    val gameMode: String
)

@Composable
fun PerformanceEngineScreen() {
    val context = LocalContext.current
    var bridge by remember { mutableStateOf(readBridgeState(context)) }

    LaunchedEffect(Unit) {
        while (true) {
            bridge = readBridgeState(context)
            delay(1500)
        }
    }

    val device = remember {
        val activity = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memory = ActivityManager.MemoryInfo().also { activity.getMemoryInfo(it) }
        val totalRamGb = memory.totalMem / (1024.0 * 1024.0 * 1024.0)
        val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val thermalStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                when (power.currentThermalStatus) {
                    PowerManager.THERMAL_STATUS_NONE -> "Normal"
                    PowerManager.THERMAL_STATUS_LIGHT -> "Light"
                    PowerManager.THERMAL_STATUS_MODERATE -> "Moderate"
                    PowerManager.THERMAL_STATUS_SEVERE -> "Severe"
                    PowerManager.THERMAL_STATUS_CRITICAL -> "Critical"
                    PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergency"
                    PowerManager.THERMAL_STATUS_SHUTDOWN -> "Shutdown"
                    else -> "Unknown"
                }
            }.getOrDefault("Unavailable")
        } else "Not supported"
        DeviceSnapshot(
            model = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            android = "Android ${Build.VERSION.RELEASE} • API ${Build.VERSION.SDK_INT}",
            ram = String.format(Locale.US, "%.1f GB", totalRamGb),
            cpu = "${Runtime.getRuntime().availableProcessors()} logical cores",
            abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown",
            thermalApi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) "Available" else "Not supported",
            thermalStatus = thermalStatus,
            gameMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                "Android Game Mode framework present" else "Android 12+ required"
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("PERFORMANCE ENGINE", color = EngineLime, fontSize = 9.sp,
                fontWeight = FontWeight.Black, letterSpacing = 1.8.sp)
            Text("Build the advantage.", color = EngineText, fontSize = 28.sp,
                lineHeight = 32.sp, fontWeight = FontWeight.Black)
            Text("Device capability detection and privileged bridge status.",
                color = EngineMuted, fontSize = 11.sp, lineHeight = 16.sp)
        }

        Column(
            modifier = Modifier.fillMaxWidth().background(EnginePanel, RoundedCornerShape(20.dp))
                .border(1.dp, EngineLine, RoundedCornerShape(20.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                androidx.compose.foundation.layout.Box(
                    Modifier.size(36.dp).background(EngineLime, RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Security, null, tint = Color(0xFF090B0E), modifier = Modifier.size(21.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("SHIZUKU BRIDGE", color = EngineText, fontSize = 13.sp, fontWeight = FontWeight.Black)
                    Text(bridgeLabel(bridge), color = EngineMuted, fontSize = 10.sp)
                }
                androidx.compose.foundation.layout.Box(
                    Modifier.size(8.dp).background(
                        if (bridge.permissionGranted) EngineLime else if (bridge.running) EngineViolet else Color(0xFFFFA36B),
                        CircleShape
                    )
                )
            }
            Text(
                when {
                    !bridge.installed -> "Shizuku is not installed. Install it to provide an optional ADB/root bridge."
                    !bridge.running -> "Shizuku is installed but its service is offline. Start it in the Shizuku app, then return here."
                    !bridge.permissionGranted -> "The service is running. Grant NEXORA access to the bridge."
                    bridge.uid == 0 -> "Connected with root identity. Available operations still depend on Android permissions and interfaces."
                    bridge.uid == 2000 -> "Connected with ADB shell identity. Shell permissions vary by Android version."
                    else -> "Connected. Bridge identity: ${bridge.uid ?: "unavailable"}."
                },
                color = EngineMuted, fontSize = 10.sp, lineHeight = 15.sp
            )
            when {
                !bridge.installed -> Button(
                    onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/"))) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = EngineLime, contentColor = Color(0xFF090B0E)),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("GET SHIZUKU", fontSize = 10.sp, fontWeight = FontWeight.Black) }
                !bridge.running -> Button(
                    onClick = {
                        context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)?.let { context.startActivity(it) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = EngineLime, contentColor = Color(0xFF090B0E)),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("OPEN SHIZUKU", fontSize = 10.sp, fontWeight = FontWeight.Black) }
                !bridge.permissionGranted -> Button(
                    onClick = {
                        runCatching { Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST) }
                        bridge = readBridgeState(context)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = EngineLime, contentColor = Color(0xFF090B0E)),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("GRANT NEXORA ACCESS", fontSize = 10.sp, fontWeight = FontWeight.Black) }
                else -> OutlinedButton(
                    onClick = { bridge = readBridgeState(context) },
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)
                ) { Text("REFRESH BRIDGE STATUS", fontSize = 10.sp, fontWeight = FontWeight.Black) }
            }
            Text(
                "The bridge is currently used for connection and permission detection only. NEXORA has not changed CPU/GPU clocks or system settings.",
                color = EngineMuted, fontSize = 9.sp, lineHeight = 14.sp
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth().background(EnginePanel, RoundedCornerShape(20.dp))
                .border(1.dp, EngineLine, RoundedCornerShape(20.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Memory, null, tint = EngineViolet, modifier = Modifier.size(18.dp))
                Text("DEVICE CAPABILITIES", color = EngineText, fontSize = 12.sp,
                    fontWeight = FontWeight.Black, letterSpacing = 0.7.sp)
            }
            CapabilityRow("DEVICE", device.model)
            CapabilityRow("PLATFORM", device.android)
            CapabilityRow("TOTAL MEMORY", device.ram)
            CapabilityRow("PROCESSORS", device.cpu)
            CapabilityRow("PRIMARY ABI", device.abi)
            CapabilityRow("THERMAL API", device.thermalApi)
            CapabilityRow("THERMAL STATUS", device.thermalStatus)
            CapabilityRow("GAME MODE", device.gameMode)
        }

        Column(
            modifier = Modifier.fillMaxWidth().background(Color(0xFF111820), RoundedCornerShape(18.dp))
                .border(1.dp, EngineViolet.copy(alpha = 0.35f), RoundedCornerShape(18.dp)).padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Thermostat, null, tint = EngineViolet, modifier = Modifier.size(18.dp))
                Text("ENGINE STATUS", color = EngineText, fontSize = 11.sp, fontWeight = FontWeight.Black)
            }
            Text("Capability scan complete", color = EngineLime, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(
                "Next modules: supported system controls, game-aware profiles, and repeatable before/after performance tests.",
                color = EngineMuted, fontSize = 10.sp, lineHeight = 15.sp
            )
        }
    }
}

@Composable
private fun CapabilityRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = EngineMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Text(value, color = EngineText, fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1.2f))
    }
}

private fun bridgeLabel(state: BridgeState): String = when {
    !state.installed -> "NOT INSTALLED"
    !state.running -> "SERVICE OFFLINE"
    !state.permissionGranted -> "ACCESS NOT GRANTED"
    state.uid == 0 -> "ROOT CONNECTED"
    state.uid == 2000 -> "ADB SHELL CONNECTED"
    else -> "CONNECTED"
}

private fun readBridgeState(context: Context): BridgeState {
    val installed = runCatching {
        context.packageManager.getApplicationInfo(SHIZUKU_PACKAGE, 0)
        true
    }.getOrDefault(false)
    val running = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
    val granted = running && runCatching {
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)
    val uid = if (running && granted) runCatching { Shizuku.getUid() }.getOrNull() else null
    return BridgeState(installed, running, granted, uid)
}
