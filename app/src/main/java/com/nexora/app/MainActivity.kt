package com.nexora.app

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexora.app.monitoring.DeviceMonitor
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Bg = Color(0xFF080B12)
private val Panel = Color(0xFF111827)
private val PanelRaised = Color(0xFF182235)
private val Accent = Color(0xFF9B8CFF)
private val Cyan = Color(0xFF42D9E8)
private val Ink = Color(0xFFF4F6FF)
private val Muted = Color(0xFF98A4B8)
private val Stroke = Color(0xFF263249)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Accent, secondary = Cyan, background = Bg, surface = Panel, onSurface = Ink)) {
                Surface(Modifier.fillMaxSize(), color = Bg) { NexoraApp() }
            }
        }
    }
}

@Composable
private fun NexoraApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("nexora", Context.MODE_PRIVATE) }
    val monitor = remember { DeviceMonitor(context) }
    var page by remember { mutableStateOf("Home") }
    var ram by remember { mutableStateOf("Reading…") }
    var battery by remember { mutableStateOf("Reading…") }
    var storage by remember { mutableStateOf("Reading…") }
    var thermal by remember { mutableStateOf("Reading…") }
    var network by remember { mutableStateOf("Checking…") }
    var lastUpdated by remember { mutableStateOf("Waiting for first reading") }
    var games by remember { mutableStateOf(discoverGames(context, prefs)) }
    var activeName by remember { mutableStateOf(prefs.getString("active_name", null)) }
    var activePackage by remember { mutableStateOf(prefs.getString("active_package", null)) }
    var started by remember { mutableLongStateOf(prefs.getLong("started", 0L)) }
    var elapsed by remember { mutableLongStateOf(0L) }
    val history = remember { mutableStateListOf<String>().apply {
        addAll(prefs.getStringSet("history", emptySet())?.toList()?.sortedDescending() ?: emptyList())
    } }

    LaunchedEffect(Unit) {
        while (true) {
            val r = monitor.getRamInfo()
            ram = "${r.usagePercent}% • ${r.usedRamMb}/${r.totalRamMb} MB"
            val b = monitor.getBatteryInfo()
            battery = if (b == null) "Unavailable" else "${b.levelPercent}% • ${b.chargingStatus} • ${b.healthStatus}" +
                if (b.temperatureCelsius >= 0) " • ${b.temperatureCelsius}°C" else ""
            val s = monitor.getStorageInfo()
            storage = "${s.usagePercent}% • " + String.format(Locale.US, "%.1f/%.1f GB", s.usedStorageGb, s.totalStorageGb)
            thermal = monitor.getThermalInfo().status
            network = networkStatus(context)
            lastUpdated = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
            delay(2000)
        }
    }
    LaunchedEffect(page) {
        if (page == "Games") games = discoverGames(context, prefs)
    }
    LaunchedEffect(started) {
        while (started > 0L) {
            elapsed = ((System.currentTimeMillis() - started) / 1000L).coerceAtLeast(0L)
            delay(1000)
        }
    }

    val liveTransition = rememberInfiniteTransition(label = "live-pulse")
    val liveAlpha by liveTransition.animateFloat(initialValue = 0.45f, targetValue = 1f, animationSpec = infiniteRepeatable(tween(950), RepeatMode.Reverse), label = "live-alpha")

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF080B12), Color(0xFF111A2B), Color(0xFF080B12))))) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("N E X O R A", color = Cyan, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 3.sp)
                Text("Gaming Performance Suite", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 2, lineHeight = 24.sp)
            }
            Surface(shape = RoundedCornerShape(50), color = PanelRaised, border = BorderStroke(1.dp, Stroke)) {
                Text("● LIVE", Modifier.padding(horizontal = 11.dp, vertical = 7.dp), color = Cyan.copy(alpha = liveAlpha), fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        Text("DEVICE CONTROL CENTER  /  ANDROID", color = Muted, fontSize = 10.sp, letterSpacing = 1.2.sp)
        HeroPanel(activeName = activeName, started = started, elapsed = elapsed)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("AUTO-REFRESH  •  2 SEC", color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
            Text("UPDATED $lastUpdated", color = Muted, fontSize = 9.sp)
        }
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = Panel, border = BorderStroke(1.dp, Stroke)) {
            Row(Modifier.padding(5.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                listOf("Home", "Games", "Sessions", "Settings").forEach { tab ->
                    val selected = page == tab
                    val tabColor by animateColorAsState(if (selected) Accent.copy(alpha = 0.22f) else Color.Transparent, animationSpec = tween(220), label = "tab-color")
                    val textColor by animateColorAsState(if (selected) Ink else Muted, animationSpec = tween(220), label = "tab-text")
                    Surface(onClick = { page = tab }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(13.dp), color = tabColor) {
                        Text(tab, Modifier.padding(vertical = 12.dp), color = textColor, fontSize = 10.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
        }
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                (fadeIn(tween(240)) + slideInHorizontally(initialOffsetX = { it / 14 })) togetherWith
                    (fadeOut(tween(160)) + slideOutHorizontally(targetOffsetX = { -it / 18 }))
            },
            label = "screen-transition"
        ) { currentPage ->
        when (currentPage) {
            "Home" -> {
                Header("DEVICE OVERVIEW")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Metric("RAM", ram, Modifier.weight(1f))
                    Metric("BATTERY", battery, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Metric("STORAGE", storage, Modifier.weight(1f))
                    Metric("THERMAL", thermal, Modifier.weight(1f))
                }
                Info("NETWORK", network)
                Header("GAMING SESSION")
                if (started > 0L) {
                    Info("ACTIVE • ${activeName ?: "Game"}", duration(elapsed))
                    Button(onClick = {
                        val date = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(started))
                        history.add(0, "${activeName ?: "Game"} • ${duration(elapsed)} • $date")
                        while (history.size > 50) history.removeAt(history.lastIndex)
                        prefs.edit().putStringSet("history", history.toSet()).remove("started").remove("active_name").remove("active_package").apply()
                        started = 0L
                        activeName = null
                        activePackage = null
                    }, modifier = Modifier.fillMaxWidth()) { Text("End session") }
                } else {
                    Info("NO ACTIVE SESSION", "Choose a game and start a tracked session in Games.")
                    Button(onClick = { page = "Games" }, modifier = Modifier.fillMaxWidth()) { Text("Open game library") }
                }
                Text("Thermal shows Android's severity status, not CPU/GPU temperature. Network shows connection validation, not ping.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
            }
            "Games" -> {
                Header("GAME LIBRARY")
                Text("${games.size} game apps found. Save additional launcher apps to include them.", color = Muted, fontSize = 12.sp)
                OutlinedButton(onClick = { games = discoverGames(context, prefs) }, modifier = Modifier.fillMaxWidth()) { Text("Rescan installed apps") }
                if (games.isEmpty()) Info("NO GAMES FOUND", "Install a game or save a launcher app from this list after it appears as a detected game.")
                games.forEach { game ->
                    val saved = prefs.getStringSet("saved_games", emptySet()) ?: emptySet()
                    val profile = prefs.getString("profile_" + game.second, "Balanced") ?: "Balanced"
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, Stroke)) {
                        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(game.first, color = Ink, fontWeight = FontWeight.SemiBold)
                            Text(game.second, color = Muted, fontSize = 9.sp)
                            Text("Saved profile: $profile", color = Muted, fontSize = 11.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = {
                                    val next = when (profile) { "Balanced" -> "Performance"; "Performance" -> "Battery saver"; else -> "Balanced" }
                                    prefs.edit().putString("profile_" + game.second, next).apply()
                                    games = discoverGames(context, prefs)
                                }, modifier = Modifier.weight(1f)) { Text("Change profile", fontSize = 10.sp) }
                                Button(onClick = {
                                    context.packageManager.getLaunchIntentForPackage(game.second)?.let {
                                        it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(it)
                                    }
                                }, modifier = Modifier.weight(1f)) { Text("Launch") }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                TextButton(onClick = {
                                    val updated = saved.toMutableSet()
                                    if (updated.contains(game.second)) updated.remove(game.second) else updated.add(game.second)
                                    prefs.edit().putStringSet("saved_games", updated).apply()
                                    games = discoverGames(context, prefs)
                                }) { Text(if (saved.contains(game.second)) "★ Saved" else "☆ Save", color = Accent) }
                                TextButton(onClick = {
                                    if (started == 0L) {
                                        activeName = game.first
                                        activePackage = game.second
                                        started = System.currentTimeMillis()
                                        prefs.edit().putString("active_name", activeName).putString("active_package", activePackage).putLong("started", started).apply()
                                        page = "Home"
                                    }
                                }, enabled = started == 0L) { Text("Start session", color = Accent) }
                            }
                        }
                    }
                }
            }
            "Sessions" -> {
                Header("SESSION HISTORY")
                if (started > 0L) Info("IN PROGRESS • ${activeName ?: "Game"}", duration(elapsed))
                if (history.isEmpty()) Info("NO HISTORY", "Completed gaming sessions appear here.")
                history.forEach { Info("COMPLETED SESSION", it) }
                if (history.isNotEmpty()) OutlinedButton(onClick = {
                    history.clear()
                    prefs.edit().remove("history").apply()
                }, modifier = Modifier.fillMaxWidth()) { Text("Clear history") }
            }
            else -> {
                Header("SETTINGS")
                Info("LOCAL DATA", "Profiles, saved games, active session, and history are stored on this device.")
                Info("PROFILES", "Balanced, Performance, and Battery saver are saved preferences only. They do not alter Android CPU/GPU limits.")
                Info("METRICS", "Values use public Android APIs. NEXORA does not fabricate FPS, ping, or RAM-cleaning results.")
                OutlinedButton(onClick = { games = discoverGames(context, prefs) }, modifier = Modifier.fillMaxWidth()) { Text("Refresh game library") }
                OutlinedButton(onClick = {
                    history.clear()
                    prefs.edit().remove("history").apply()
                }, modifier = Modifier.fillMaxWidth()) { Text("Clear session history") }
            }
        }
        }
        Spacer(Modifier.height(8.dp))
        Text("NEXORA • VERSION 1.1.0", color = Muted, fontSize = 10.sp)
    }
}

}

@Composable private fun HeroPanel(activeName: String?, started: Long, elapsed: Long) {
    val glow by rememberInfiniteTransition(label = "hero-glow-transition").animateFloat(
        initialValue = 0.78f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Reverse),
        label = "hero-glow"
    )
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF17243A)),
        border = BorderStroke(1.dp, Accent.copy(alpha = 0.35f))
    ) {
        Box(
            Modifier
                .background(Brush.linearGradient(listOf(Color(0xFF202D4B), Color(0xFF142B3D), Color(0xFF171D35))))
                .padding(19.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("YOUR DEVICE, IN FOCUS", color = Cyan.copy(alpha = glow), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.8.sp)
                Text(if (started > 0L) "Gaming session active" else "Ready for your next session", color = Ink, fontSize = 21.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp)
                Text(
                    if (started > 0L) "${activeName ?: "Game"}  •  ${duration(elapsed)}" else "Live device insights and your gaming activity, together.",
                    color = Color(0xFFB8C6DD),
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.weight(1f).height(4.dp).background(Accent.copy(alpha = 0.85f), RoundedCornerShape(50)))
                    Box(Modifier.weight(0.55f).height(4.dp).background(Cyan.copy(alpha = 0.7f), RoundedCornerShape(50)))
                    Box(Modifier.weight(0.3f).height(4.dp).background(Color.White.copy(alpha = 0.25f), RoundedCornerShape(50)))
                }
            }
        }
    }
}

@Composable private fun Header(text: String) {
    Text(text, color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.8.sp)
}
@Composable private fun Metric(title: String, value: String, modifier: Modifier = Modifier) {
    val percent = Regex("(\\d{1,3})%").find(value)?.groupValues?.get(1)?.toFloatOrNull()?.div(100f)?.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(targetValue = percent ?: 0f, animationSpec = tween(650), label = "metric-progress-$title")
    Card(modifier.animateContentSize(tween(260)), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Panel), border = BorderStroke(1.dp, Stroke)) {
        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(title, color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Box(Modifier.size(6.dp).background(Cyan.copy(alpha = 0.8f), RoundedCornerShape(50)))
            }
            Text(value, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, lineHeight = 17.sp, maxLines = 3, minLines = 2)
            if (percent != null) {
                Box(Modifier.fillMaxWidth().height(4.dp).background(Stroke, RoundedCornerShape(50))) {
                    Box(Modifier.fillMaxWidth(animatedProgress).height(4.dp).background(Brush.horizontalGradient(listOf(Accent, Cyan)), RoundedCornerShape(50)))
                }
            } else {
                Box(Modifier.fillMaxWidth().height(4.dp).background(Brush.horizontalGradient(listOf(Accent.copy(alpha = 0.65f), Cyan.copy(alpha = 0.65f))), RoundedCornerShape(50)))
            }
        }
    }
}
@Composable private fun Info(title: String, value: String) {
    Card(Modifier.fillMaxWidth().animateContentSize(tween(220)), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Panel), border = BorderStroke(1.dp, Stroke)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text(value, color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}
private fun discoverGames(context: Context, prefs: android.content.SharedPreferences): List<Pair<String, String>> {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val saved = prefs.getStringSet("saved_games", emptySet()) ?: emptySet()
    return context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL).mapNotNull { item ->
        val app = item.activityInfo?.applicationInfo ?: return@mapNotNull null
        val pkg = app.packageName
        if (pkg == context.packageName) return@mapNotNull null
        if (app.category != ApplicationInfo.CATEGORY_GAME && !saved.contains(pkg)) return@mapNotNull null
        (item.loadLabel(context.packageManager).toString()) to pkg
    }.distinctBy { it.second }.sortedBy { it.first.lowercase(Locale.getDefault()) }
}
private fun networkStatus(context: Context): String {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val net = cm.activeNetwork ?: return "Offline • no active network"
    val caps = cm.getNetworkCapabilities(net) ?: return "Connected • details unavailable"
    val type = when {
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
        else -> "Other network"
    }
    return "$type • " + if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) "Internet validated" else "Internet not validated"
}
private fun duration(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) String.format(Locale.US, "%dh %02dm %02ds", h, m, s) else String.format(Locale.US, "%dm %02ds", m, s)
}
