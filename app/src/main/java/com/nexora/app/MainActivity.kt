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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexora.app.monitoring.DeviceMonitor
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Bg = Color(0xFF080B12)
private val Panel = Color(0xFF111827)
private val PanelRaised = Color(0xFF1A263A)
private val Accent = Color(0xFF9B8CFF)
private val Cyan = Color(0xFF42D9E8)
private val Ink = Color(0xFFF4F6FF)
private val Muted = Color(0xFF98A4B8)
private val Stroke = Color(0xFF263249)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Accent,
                    secondary = Cyan,
                    background = Bg,
                    surface = Panel,
                    onSurface = Ink
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                    NexoraApp()
                }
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

    val history = remember {
        mutableStateListOf<String>().apply {
            addAll(
                prefs.getStringSet("history", emptySet())
                    ?.toList()
                    ?.sortedDescending()
                    ?: emptyList()
            )
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            val r = monitor.getRamInfo()
            ram = "${r.usagePercent}% used • ${r.usedRamMb} / ${r.totalRamMb} MB"

            val b = monitor.getBatteryInfo()
            battery = if (b == null) {
                "Unavailable"
            } else {
                "${b.levelPercent}% • ${b.chargingStatus}" +
                    if (b.temperatureCelsius >= 0) " • ${b.temperatureCelsius}°C" else ""
            }

            val s = monitor.getStorageInfo()
            storage = "${s.usagePercent}% used • " +
                String.format(Locale.US, "%.1f / %.1f GB", s.usedStorageGb, s.totalStorageGb)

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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF080B12), Color(0xFF111A2B), Color(0xFF080B12))
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AppHeader(lastUpdated)
            HeroPanel(activeName, started, elapsed)
            ScreenTabs(selected = page, onSelect = { page = it })

            AnimatedContent(
                targetState = page,
                transitionSpec = {
                    fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                },
                label = "page-content"
            ) { currentPage ->
                when (currentPage) {
                    "Home" -> HomeScreen(
                        ram = ram,
                        battery = battery,
                        storage = storage,
                        thermal = thermal,
                        network = network,
                        activeName = activeName,
                        started = started,
                        elapsed = elapsed,
                        onOpenGames = { page = "Games" },
                        onEndSession = {
                            val date = SimpleDateFormat(
                                "yyyy-MM-dd HH:mm",
                                Locale.getDefault()
                            ).format(Date(started))
                            history.add(
                                0,
                                "${activeName ?: "Game"} • ${duration(elapsed)} • $date"
                            )
                            while (history.size > 50) {
                                history.removeAt(history.lastIndex)
                            }
                            prefs.edit()
                                .putStringSet("history", history.toSet())
                                .remove("started")
                                .remove("active_name")
                                .remove("active_package")
                                .apply()
                            started = 0L
                            activeName = null
                            activePackage = null
                        }
                    )

                    "Games" -> GamesScreen(
                        games = games,
                        prefs = prefs,
                        activeSession = started > 0L,
                        onRefresh = { games = discoverGames(context, prefs) },
                        onLaunch = { packageName ->
                            context.packageManager
                                .getLaunchIntentForPackage(packageName)
                                ?.let {
                                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    context.startActivity(it)
                                }
                        },
                        onStartSession = { game ->
                            if (started == 0L) {
                                activeName = game.first
                                activePackage = game.second
                                started = System.currentTimeMillis()
                                prefs.edit()
                                    .putString("active_name", activeName)
                                    .putString("active_package", activePackage)
                                    .putLong("started", started)
                                    .apply()
                                page = "Home"
                            }
                        }
                    )

                    "Sessions" -> SessionsScreen(
                        started = started,
                        activeName = activeName,
                        elapsed = elapsed,
                        history = history,
                        onClear = {
                            history.clear()
                            prefs.edit().remove("history").apply()
                        }
                    )

                    else -> SettingsScreen(
                        onRefreshGames = { games = discoverGames(context, prefs) },
                        onClearHistory = {
                            history.clear()
                            prefs.edit().remove("history").apply()
                        }
                    )
                }
            }

            Text(
                "NEXORA • VERSION 1.1.0",
                color = Muted,
                fontSize = 10.sp,
                letterSpacing = 1.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 12.dp),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun AppHeader(lastUpdated: String) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    "N E X O R A",
                    color = Cyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.5.sp
                )
                Text(
                    "Gaming Performance Suite",
                    color = Ink,
                    fontSize = 19.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = PanelRaised,
                border = BorderStroke(1.dp, Stroke)
            ) {
                Text(
                    "● LIVE",
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                    color = Cyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Text(
            "DEVICE CONTROL CENTER  •  UPDATED $lastUpdated",
            color = Muted,
            fontSize = 9.sp,
            letterSpacing = 0.8.sp
        )
    }
}

@Composable
private fun HeroPanel(activeName: String?, started: Long, elapsed: Long) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = PanelRaised),
        border = BorderStroke(1.dp, Accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF202D4B), Color(0xFF142B3D), Color(0xFF171D35))
                    )
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text(
                "YOUR DEVICE, IN FOCUS",
                color = Cyan,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.6.sp
            )
            Text(
                if (started > 0L) "Gaming session active" else "Ready for your next session",
                color = Ink,
                fontSize = 21.sp,
                lineHeight = 27.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                if (started > 0L) "${activeName ?: "Game"}  •  ${duration(elapsed)}"
                else "Live device insights and gaming activity, together.",
                color = Color(0xFFB8C6DD),
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun ScreenTabs(selected: String, onSelect: (String) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Panel,
        border = BorderStroke(1.dp, Stroke)
    ) {
        Row(
            modifier = Modifier.padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("Home", "Games", "Sessions", "Settings").forEach { tab ->
                val isSelected = selected == tab
                Surface(
                    onClick = { onSelect(tab) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(13.dp),
                    color = if (isSelected) Accent.copy(alpha = 0.22f) else Color.Transparent
                ) {
                    Text(
                        tab,
                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 12.dp),
                        color = if (isSelected) Ink else Muted,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    ram: String,
    battery: String,
    storage: String,
    thermal: String,
    network: String,
    activeName: String?,
    started: Long,
    elapsed: Long,
    onOpenGames: () -> Unit,
    onEndSession: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle("DEVICE OVERVIEW")
        MetricCard("MEMORY", ram)
        MetricCard("BATTERY", battery)
        MetricCard("STORAGE", storage)
        MetricCard("THERMAL STATUS", thermal)
        InfoCard("NETWORK", network)

        SectionTitle("GAMING SESSION")
        if (started > 0L) {
            InfoCard("ACTIVE • ${activeName ?: "GAME"}", duration(elapsed))
            Button(
                onClick = onEndSession,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("End session")
            }
        } else {
            InfoCard(
                "NO ACTIVE SESSION",
                "Choose a game and start a tracked session from your game library."
            )
            Button(
                onClick = onOpenGames,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Open game library")
            }
        }
        Text(
            "Thermal shows Android's severity status, not CPU/GPU temperature. Network shows connection status, not ping.",
            color = Muted,
            fontSize = 11.sp,
            lineHeight = 16.sp
        )
    }
}

@Composable
private fun GamesScreen(
    games: List<Pair<String, String>>,
    prefs: android.content.SharedPreferences,
    activeSession: Boolean,
    onRefresh: () -> Unit,
    onLaunch: (String) -> Unit,
    onStartSession: (Pair<String, String>) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle("GAME LIBRARY")
        Text(
            "${games.size} detected game apps",
            color = Muted,
            fontSize = 12.sp
        )
        OutlinedButton(
            onClick = onRefresh,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Rescan installed apps")
        }

        if (games.isEmpty()) {
            InfoCard(
                "NO GAMES FOUND",
                "Install a game that appears in the Android launcher, then rescan."
            )
        }

        games.forEach { game ->
            val saved = prefs.getStringSet("saved_games", emptySet()) ?: emptySet()
            val profile = prefs.getString("profile_${game.second}", "Balanced") ?: "Balanced"

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(tween(180)),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Panel),
                border = BorderStroke(1.dp, Stroke)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(15.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Text(
                        game.first,
                        color = Ink,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        game.second,
                        color = Muted,
                        fontSize = 9.sp
                    )
                    Text(
                        "Profile: $profile",
                        color = Cyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val next = when (profile) {
                                    "Balanced" -> "Performance"
                                    "Performance" -> "Battery saver"
                                    else -> "Balanced"
                                }
                                prefs.edit()
                                    .putString("profile_${game.second}", next)
                                    .apply()
                                onRefresh()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Profile", fontSize = 11.sp, maxLines = 1)
                        }
                        Button(
                            onClick = { onLaunch(game.second) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Launch", fontSize = 11.sp)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(
                            onClick = {
                                val updated = saved.toMutableSet()
                                if (updated.contains(game.second)) {
                                    updated.remove(game.second)
                                } else {
                                    updated.add(game.second)
                                }
                                prefs.edit()
                                    .putStringSet("saved_games", updated)
                                    .apply()
                                onRefresh()
                            }
                        ) {
                            Text(
                                if (saved.contains(game.second)) "★ Saved" else "☆ Save",
                                color = Accent
                            )
                        }
                        TextButton(
                            onClick = { onStartSession(game) },
                            enabled = !activeSession
                        ) {
                            Text("Start session", color = Accent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionsScreen(
    started: Long,
    activeName: String?,
    elapsed: Long,
    history: List<String>,
    onClear: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle("SESSION HISTORY")
        if (started > 0L) {
            InfoCard(
                "IN PROGRESS • ${activeName ?: "GAME"}",
                duration(elapsed)
            )
        }
        if (history.isEmpty()) {
            InfoCard(
                "NO HISTORY YET",
                "Completed gaming sessions will appear here."
            )
        } else {
            history.forEach { entry ->
                InfoCard("COMPLETED SESSION", entry)
            }
            OutlinedButton(
                onClick = onClear,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Clear history")
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    onRefreshGames: () -> Unit,
    onClearHistory: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle("SETTINGS")
        InfoCard(
            "LOCAL DATA",
            "Profiles, saved games, active session, and history are stored on this device."
        )
        InfoCard(
            "GAME PROFILES",
            "Balanced, Performance, and Battery saver are saved preferences. They do not change Android CPU/GPU limits."
        )
        InfoCard(
            "DEVICE METRICS",
            "NEXORA uses public Android APIs. It does not fabricate FPS, ping, or RAM-cleaning results."
        )
        OutlinedButton(
            onClick = onRefreshGames,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Refresh game library")
        }
        OutlinedButton(
            onClick = onClearHistory,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Clear session history")
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        color = Cyan,
        fontSize = 11.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 1.5.sp
    )
}

@Composable
private fun MetricCard(title: String, value: String) {
    val percent = Regex("(\\d{1,3})%")
        .find(value)
        ?.groupValues
        ?.get(1)
        ?.toFloatOrNull()
        ?.div(100f)
        ?.coerceIn(0f, 1f)

    val progress by animateFloatAsState(
        targetValue = percent ?: 0f,
        animationSpec = tween(450),
        label = "progress-$title"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(tween(180)),
        shape = RoundedCornerShape(19.dp),
        colors = CardDefaults.cardColors(containerColor = Panel),
        border = BorderStroke(1.dp, Stroke)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                title,
                color = Cyan,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
            Text(
                value,
                color = Ink,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(Stroke, RoundedCornerShape(50))
            ) {
                if (percent != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(4.dp)
                            .background(
                                Brush.horizontalGradient(listOf(Accent, Cyan)),
                                RoundedCornerShape(50)
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoCard(title: String, value: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(tween(180)),
        shape = RoundedCornerShape(19.dp),
        colors = CardDefaults.cardColors(containerColor = Panel),
        border = BorderStroke(1.dp, Stroke)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                title,
                color = Ink,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                value,
                color = Muted,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
        }
    }
}

private fun discoverGames(
    context: Context,
    prefs: android.content.SharedPreferences
): List<Pair<String, String>> {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val saved = prefs.getStringSet("saved_games", emptySet()) ?: emptySet()

    return context.packageManager
        .queryIntentActivities(intent, PackageManager.MATCH_ALL)
        .mapNotNull { item ->
            val app = item.activityInfo?.applicationInfo ?: return@mapNotNull null
            val packageName = app.packageName
            if (packageName == context.packageName) return@mapNotNull null
            if (app.category != ApplicationInfo.CATEGORY_GAME && !saved.contains(packageName)) {
                return@mapNotNull null
            }
            item.loadLabel(context.packageManager).toString() to packageName
        }
        .distinctBy { it.second }
        .sortedBy { it.first.lowercase(Locale.getDefault()) }
}

private fun networkStatus(context: Context): String {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = manager.activeNetwork ?: return "Offline • no active network"
    val capabilities = manager.getNetworkCapabilities(network)
        ?: return "Connected • details unavailable"

    val type = when {
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
        else -> "Other network"
    }

    return "$type • " + if (
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    ) {
        "Internet validated"
    } else {
        "Internet not validated"
    }
}

private fun duration(seconds: Long): String {
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val remainingSeconds = seconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%dh %02dm %02ds", hours, minutes, remainingSeconds)
    } else {
        String.format(Locale.US, "%dm %02ds", minutes, remainingSeconds)
    }
}
