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
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.FilterChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.graphics.drawable.toBitmap
import com.nexora.app.monitoring.DeviceMonitor
import com.nexora.app.performance.PerformanceEngineScreen
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Night = Color(0xFF090B0E)
private val SurfaceA = Color(0xFF14191F)
private val SurfaceB = Color(0xFF1B2229)
private val SurfaceC = Color(0xFF303942)
private val Cyan = Color(0xFFC8F36A)
private val Violet = Color(0xFF8292FF)
private val White = Color(0xFFF2F5F0)
private val SecondaryText = Color(0xFF8D98A2)
private val Hairline = Color(0xFF29323B)
private val Green = Color(0xFFA8E36F)

private data class NavPage(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val pages = listOf(
    NavPage("Home", Icons.Filled.Dashboard),
    NavPage("Games", Icons.Filled.Gamepad),
    NavPage("Engine", Icons.Filled.Bolt),
    NavPage("Sessions", Icons.Filled.History),
    NavPage("Settings", Icons.Filled.Settings)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Cyan,
                    secondary = Violet,
                    background = Night,
                    surface = SurfaceA,
                    onSurface = White
                )
            ) {
                NexoraApp()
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
    var lastUpdated by remember { mutableStateOf("--:--:--") }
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

    Scaffold(
        containerColor = Night,
        bottomBar = {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .background(Color(0xFF101419))
                    .border(1.dp, Hairline)
                    .padding(start = 9.dp, end = 9.dp, top = 9.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                pages.forEach { item ->
                    val selected = page == item.label
                    Column(
                        modifier = Modifier.weight(1f)
                            .clip(RoundedCornerShape(15.dp))
                            .background(if (selected) Cyan else Color.Transparent)
                            .clickable { page = item.label }
                            .padding(vertical = 9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            item.icon,
                            contentDescription = item.label,
                            tint = if (selected) Night else SecondaryText,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            item.label.uppercase(),
                            color = if (selected) Night else SecondaryText,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.7.sp
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Night)
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                TopBar(lastUpdated)
                AnimatedContent(
                    targetState = page,
                    transitionSpec = {
                        (fadeIn(tween(220)) + slideInHorizontally(
                            animationSpec = tween(260, easing = FastOutSlowInEasing),
                            initialOffsetX = { it / 18 }
                        )) togetherWith fadeOut(tween(130))
                    },
                    label = "nexora-page"
                ) { selected ->
                    when (selected) {
                        "Home" -> DashboardScreen(
                            ram, battery, storage, thermal, network,
                            activeName, started, elapsed,
                            onGames = { page = "Games" },
                            onEnd = {
                                val date = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                                    .format(Date(started))
                                history.add(0, "${activeName ?: "Game"} • ${duration(elapsed)} • $date")
                                while (history.size > 50) history.removeAt(history.lastIndex)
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
                        "Games" -> GameLibrary(
                            context, games, prefs, started > 0L,
                            onRefresh = { games = discoverGames(context, prefs) },
                            onLaunch = { packageName ->
                                context.packageManager.getLaunchIntentForPackage(packageName)?.let {
                                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    context.startActivity(it)
                                }
                            },
                            onStart = { game ->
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
                        "Engine" -> PerformanceEngineScreen()
                        "Sessions" -> SessionScreen(
                            started, activeName, elapsed, history,
                            onEnd = {
                                if (started > 0L) {
                                    val date = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(started))
                                    history.add(0, "${activeName ?: "Game"} • ${duration(elapsed)} • $date")
                                    while (history.size > 50) history.removeAt(history.lastIndex)
                                    prefs.edit().putStringSet("history", history.toSet())
                                        .remove("started").remove("active_name").remove("active_package").apply()
                                    started = 0L
                                    activeName = null
                                    activePackage = null
                                }
                            },
                            onClear = {
                                history.clear()
                                prefs.edit().remove("history").apply()
                            }
                        )
                        else -> SettingsScreen(
                            onRefresh = { games = discoverGames(context, prefs) },
                            onClear = {
                                history.clear()
                                prefs.edit().remove("history").apply()
                            }
                        )
                    }
                }
                Text(
                    "NEXORA  //  PLAYER SYSTEMS  //  V1.1",
                    color = Color(0xFF59636D),
                    fontSize = 9.sp,
                    letterSpacing = 1.1.sp,
                    modifier = Modifier.fillMaxWidth().padding(top = 3.dp, bottom = 12.dp),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun TopBar(updated: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 3.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(39.dp).clip(RoundedCornerShape(12.dp))
                    .background(Cyan),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Bolt, null, tint = Night, modifier = Modifier.size(25.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text("NEXORA", color = White, fontSize = 19.sp, fontWeight = FontWeight.Black, letterSpacing = 2.6.sp)
                Text("PLAYER CONTROL SYSTEM", color = SecondaryText, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.15.sp)
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(Cyan))
                Text("SYSTEM ONLINE", color = Cyan, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
            }
            Text(updated, color = SecondaryText, fontSize = 10.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun DashboardScreen(
    ram: String, battery: String, storage: String, thermal: String, network: String,
    activeName: String?, started: Long, elapsed: Long,
    onGames: () -> Unit, onEnd: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
        CommandHero(activeName, started, elapsed, onGames)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("LIVE TELEMETRY", color = White, fontSize = 17.sp, fontWeight = FontWeight.Black, letterSpacing = 0.2.sp)
                Text("DEVICE STATUS  /  REFRESHES EVERY 2 SECONDS", color = SecondaryText, fontSize = 8.sp, letterSpacing = 0.8.sp)
            }
            Text("● LIVE", color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
        }
        Column(
            modifier = Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(19.dp))
                .background(SurfaceA)
                .border(1.dp, Hairline, RoundedCornerShape(19.dp))
        ) {
            MetricTile("MEMORY", ram, Icons.Filled.Memory, Cyan, Modifier.fillMaxWidth())
            Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline))
            MetricTile("BATTERY", battery, Icons.Filled.BatteryFull, Violet, Modifier.fillMaxWidth())
            Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline))
            MetricTile("STORAGE", storage, Icons.Filled.Storage, Violet, Modifier.fillMaxWidth())
            Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline))
            MetricTile("THERMAL", thermal, Icons.Filled.Thermostat, Color(0xFFFFB45F), Modifier.fillMaxWidth())
        }
        NetworkTile(network)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("SESSION CONTROL", color = White, fontSize = 17.sp, fontWeight = FontWeight.Black)
                Text("TRACK YOUR PLAYTIME", color = SecondaryText, fontSize = 8.sp, letterSpacing = 0.9.sp)
            }
            Text("02 / TRACK", color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
        if (started > 0L) {
            ActiveSessionCard(activeName ?: "Game", elapsed, onEnd)
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(SurfaceA).border(1.dp, Hairline, RoundedCornerShape(18.dp))
                    .clickable(onClick = onGames).padding(17.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                Box(Modifier.size(43.dp).clip(RoundedCornerShape(13.dp)).background(Cyan), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.PlayArrow, null, tint = Night, modifier = Modifier.size(25.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("NO ACTIVE SESSION", color = White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Choose a game to start tracking.", color = SecondaryText, fontSize = 10.sp)
                }
                Icon(Icons.Filled.Gamepad, null, tint = Cyan)
            }
        }
        Text(
            "Thermal shows Android device severity, not CPU/GPU temperature. Network shows connection validation, not ping. Profiles are saved preferences, not hardware overclocking.",
            color = SecondaryText, fontSize = 9.sp, lineHeight = 14.sp
        )
    }
}

@Composable
private fun CommandHero(activeName: String?, started: Long, elapsed: Long, onGames: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().height(246.dp)
            .clip(RoundedCornerShape(25.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF26352A), Color(0xFF17221D), Color(0xFF11171A))))
            .border(1.dp, Color(0xFF45583B), RoundedCornerShape(25.dp))
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width * 0.83f
            val cy = size.height * 0.48f
            for (i in 0..5) {
                drawCircle(
                    color = Cyan.copy(alpha = 0.10f - i * 0.012f),
                    radius = size.minDimension * (0.19f + i * 0.075f),
                    center = androidx.compose.ui.geometry.Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
            drawLine(Cyan.copy(alpha = 0.23f), androidx.compose.ui.geometry.Offset(size.width * 0.58f, size.height * 0.86f), androidx.compose.ui.geometry.Offset(size.width, size.height * 0.30f), 1.dp.toPx())
            drawLine(Cyan.copy(alpha = 0.14f), androidx.compose.ui.geometry.Offset(size.width * 0.65f, size.height), androidx.compose.ui.geometry.Offset(size.width, size.height * 0.54f), 1.dp.toPx())
        }
        Column(
            modifier = Modifier.fillMaxSize().padding(21.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(Cyan))
                Text(
                    if (started > 0L) "SESSION RUNNING" else "NEXORA COMMAND CENTER",
                    color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.25.sp
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth(0.82f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    if (started > 0L) activeName ?: "IN SESSION" else "PLAY\nWITHOUT\nLOSING TRACK.",
                    color = White, fontSize = if (started > 0L) 31.sp else 32.sp,
                    lineHeight = 33.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.7).sp
                )
                Text(
                    if (started > 0L) "ELAPSED  /  ${duration(elapsed)}" else "YOUR DEVICE. YOUR GAMES. YOUR DATA.",
                    color = Color(0xFFB9C4B5), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.9.sp
                )
            }
            if (started == 0L) {
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Cyan)
                        .clickable(onClick = onGames).padding(horizontal = 15.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("OPEN GAME VAULT", color = Night, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 0.7.sp)
                    Icon(Icons.Filled.ArrowForward, null, tint = Night, modifier = Modifier.size(15.dp))
                }
            } else {
                Text("●  TRACKING LIVE", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
            }
        }
    }
}

@Composable
private fun SectionHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, color = White, fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
        Text(subtitle, color = SecondaryText, fontSize = 8.sp, letterSpacing = 0.9.sp)
    }
}

@Composable
private fun MetricTile(
    title: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color, modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val percent = Regex("(\\d{1,3})%").find(value)?.groupValues?.get(1)?.toFloatOrNull()?.div(100f)?.coerceIn(0f, 1f)
    val progress by animateFloatAsState(percent ?: 0f, tween(650), label = "tile-progress-$title")
    val detail = when (title) {
        "MEMORY" -> "Android-reported RAM usage. This is a live reading, not a RAM cleaner."
        "BATTERY" -> "Battery level, charging state, and battery temperature when available."
        "STORAGE" -> "Used and total device storage from the Android storage reading."
        else -> "Android thermal severity status, not a direct CPU or GPU temperature."
    }
    Row(
        modifier = modifier.clickable { expanded = !expanded }.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Box(Modifier.size(35.dp).clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, color = SecondaryText, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
            Text(value, color = White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (expanded) Text(detail, color = SecondaryText, fontSize = 9.sp, lineHeight = 13.sp)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(7.dp)) {
            if (percent != null) {
                Text("${(percent * 100).toInt()}%", color = tint, fontSize = 11.sp, fontWeight = FontWeight.Black)
                Box(Modifier.width(48.dp).height(4.dp).clip(CircleShape).background(SurfaceC)) {
                    Box(Modifier.fillMaxWidth(progress).height(4.dp).clip(CircleShape).background(tint))
                }
            } else {
                Icon(Icons.Filled.ChevronRight, null, tint = if (expanded) tint else SecondaryText, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun NetworkTile(value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp))
            .background(SurfaceA).border(1.dp, Hairline, RoundedCornerShape(17.dp)).padding(15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(39.dp).clip(RoundedCornerShape(11.dp)).background(Violet.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Wifi, null, tint = Violet, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("NETWORK LINK", color = SecondaryText, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
            Text(value, color = White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        Box(Modifier.size(7.dp).clip(CircleShape).background(if (value.contains("validated", true)) Green else Color(0xFFFFB45F)))
    }
}

@Composable
private fun ActiveSessionCard(name: String, elapsed: Long, onEnd: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(SurfaceA).border(1.dp, Color(0xFF50643A), RoundedCornerShape(20.dp)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Cyan), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Gamepad, null, tint = Night)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(name, color = White, fontSize = 13.sp, fontWeight = FontWeight.Black)
                Text("SESSION ACTIVE", color = Cyan, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
            }
            Text("LIVE", color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.Black)
        }
        Text(duration(elapsed), color = White, fontSize = 34.sp, fontWeight = FontWeight.Light, letterSpacing = 1.sp)
        Button(
            onClick = onEnd, modifier = Modifier.fillMaxWidth().height(44.dp),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF442A2B), contentColor = Color(0xFFFFA09A))
        ) {
            Icon(Icons.Filled.Stop, null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(7.dp))
            Text("END SESSION", fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
        }
    }
}

@Composable
private fun GameLibrary(context: Context, games: List<Pair<String, String>>, prefs: android.content.SharedPreferences,
    activeSession: Boolean, onRefresh: () -> Unit, onLaunch: (String) -> Unit, onStart: (Pair<String, String>) -> Unit) {
    var query by remember { mutableStateOf("") }
    var favoritesOnly by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    var pickerQuery by remember { mutableStateOf("") }
    var availableApps by remember { mutableStateOf(emptyList<Pair<String, String>>()) }
    var favorites by remember { mutableStateOf(prefs.getStringSet("saved_games", emptySet())?.toSet() ?: emptySet()) }
    var manualApps by remember { mutableStateOf(prefs.getStringSet("manual_apps", emptySet())?.toSet() ?: emptySet()) }
    val visible = games.filter { it.first.contains(query, true) || it.second.contains(query, true) }
        .filter { !favoritesOnly || favorites.contains(it.second) }
        .sortedWith(compareByDescending<Pair<String, String>> { favorites.contains(it.second) }.thenBy { it.first.lowercase(Locale.getDefault()) })
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("LIBRARY / 01", color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text("Game space", color = White, fontSize = 31.sp, lineHeight = 35.sp, fontWeight = FontWeight.Black, letterSpacing = (-1.1).sp)
                Text(games.size.toString() + " APPS  ·  YOUR PERSONAL LIBRARY", color = SecondaryText, fontSize = 8.sp, letterSpacing = 1.sp)
            }
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Brush.linearGradient(listOf(Cyan, Color(0xFF8292FF)))), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Gamepad, null, tint = Night, modifier = Modifier.size(29.dp))
            }
        }
        OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text("Search games and apps", color = SecondaryText, fontSize = 12.sp) },
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = Cyan) }, shape = RoundedCornerShape(15.dp),
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Cyan, unfocusedBorderColor = Hairline, focusedTextColor = White,
                unfocusedTextColor = White, cursorColor = Cyan, focusedContainerColor = SurfaceA, unfocusedContainerColor = SurfaceA))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !favoritesOnly, onClick = { favoritesOnly = false }, label = { Text("ALL", fontSize = 9.sp) })
            FilterChip(selected = favoritesOnly, onClick = { favoritesOnly = true }, label = { Text("★ FAVORITES", fontSize = 9.sp) })
            Spacer(Modifier.weight(1f))
            Text(visible.size.toString() + " FOUND", color = Cyan, fontSize = 8.sp, fontWeight = FontWeight.Black)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { availableApps = discoverLaunchableApps(context); pickerQuery = ""; showPicker = true },
                modifier = Modifier.weight(1f).height(47.dp), shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Night)) {
                Icon(Icons.Filled.ArrowForward, null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text("ADD APP / GAME", fontSize = 9.sp, fontWeight = FontWeight.Black)
            }
            OutlinedButton(onClick = onRefresh, modifier = Modifier.height(47.dp), shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Filled.Refresh, null)
            }
        }
        if (visible.isEmpty()) EmptyState("Your library starts here",
            "Scan for Android-recognized games or use Add App / Game to select any installed app.")
        else visible.forEach { game ->
            val saved = favorites.contains(game.second)
            val profile = prefs.getString("profile_" + game.second, "Balanced") ?: "Balanced"
            GameCard(game, saved, profile, manualApps.contains(game.second), activeSession,
                onProfile = { prefs.edit().putString("profile_" + game.second, it).apply() },
                onSave = {
                    val updated = favorites.toMutableSet()
                    if (saved) updated.remove(game.second) else updated.add(game.second)
                    favorites = updated
                    prefs.edit().putStringSet("saved_games", updated).apply()
                },
                onRemove = {
                    val updated = manualApps.toMutableSet().apply { remove(game.second) }
                    manualApps = updated
                    val hidden = (prefs.getStringSet("hidden_apps", emptySet()) ?: emptySet()).toMutableSet()
                    hidden.add(game.second)
                    prefs.edit()
                        .putStringSet("manual_apps", updated)
                        .putStringSet("hidden_apps", hidden)
                        .apply()
                    onRefresh()
                },
                onLaunch = { onLaunch(game.second) }, onStart = { onStart(game) })
        }
    }
    if (showPicker) {
        val existing = games.map { it.second }.toSet()
        val filtered = availableApps.filter { it.first.contains(pickerQuery, true) || it.second.contains(pickerQuery, true) }
        Dialog(onDismissRequest = { showPicker = false }) {
            Surface(Modifier.fillMaxWidth().heightIn(max = 620.dp), shape = RoundedCornerShape(22.dp),
                color = SurfaceA, border = androidx.compose.foundation.BorderStroke(1.dp, Hairline)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("APP PICKER", color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
                            Text("Choose an app", color = White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                        }
                        Icon(Icons.Filled.Close, "Close", tint = SecondaryText, modifier = Modifier.clickable { showPicker = false }.padding(6.dp))
                    }
                    Text("Any installed app with a launcher icon can be added.", color = SecondaryText, fontSize = 10.sp)
                    OutlinedTextField(value = pickerQuery, onValueChange = { pickerQuery = it }, modifier = Modifier.fillMaxWidth(),
                        singleLine = true, placeholder = { Text("Search installed apps", fontSize = 11.sp) },
                        leadingIcon = { Icon(Icons.Filled.Search, null, tint = Cyan) })
                    Column(Modifier.fillMaxWidth().heightIn(max = 390.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        filtered.forEach { app ->
                            val added = existing.contains(app.second)
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SurfaceB).padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                AppIcon(app.second, 40.dp)
                                Column(Modifier.weight(1f)) {
                                    Text(app.first, color = White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(app.second, color = SecondaryText, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                TextButton(enabled = !added, onClick = {
                                    val set = (prefs.getStringSet("manual_apps", emptySet()) ?: emptySet()).toMutableSet()
                                    set.add(app.second)
                                    manualApps = set.toSet()
                                    val hidden = (prefs.getStringSet("hidden_apps", emptySet()) ?: emptySet()).toMutableSet()
                                    hidden.remove(app.second)
                                    prefs.edit()
                                        .putStringSet("manual_apps", set)
                                        .putStringSet("hidden_apps", hidden)
                                        .apply()
                                    onRefresh()
                                    showPicker = false
                                }) { Text(if (added) "ADDED" else "ADD", color = if (added) SecondaryText else Cyan, fontSize = 9.sp, fontWeight = FontWeight.Black) }
                            }
                        }
                    }
                    Button(
                        onClick = { showPicker = false },
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Night)
                    ) {
                        Text("DONE", fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppIcon(packageName: String, size: androidx.compose.ui.unit.Dp) {
    val context = LocalContext.current
    val bitmap = remember(packageName) {
        runCatching { context.packageManager.getApplicationIcon(packageName).toBitmap(128, 128).asImageBitmap() }.getOrNull()
    }
    Box(Modifier.size(size).clip(RoundedCornerShape(13.dp)).background(SurfaceB), contentAlignment = Alignment.Center) {
        if (bitmap != null) Image(bitmap, contentDescription = packageName + " icon",
            modifier = Modifier.fillMaxSize().padding(3.dp), contentScale = ContentScale.Fit)
        else Icon(Icons.Filled.Gamepad, null, tint = Cyan, modifier = Modifier.size(size * 0.55f))
    }
}

@Composable
private fun GameCard(game: Pair<String, String>, saved: Boolean, profile: String, manuallyAdded: Boolean,
    activeSession: Boolean, onProfile: (String) -> Unit, onSave: () -> Unit, onRemove: () -> Unit,
    onLaunch: () -> Unit, onStart: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var selected by remember(game.second, profile) { mutableStateOf(profile) }
    val tint = when (selected) { "Performance" -> Cyan; "Battery saver" -> Green; else -> Violet }
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF1B252D), Color(0xFF11171D), Color(0xFF171A24))))
            .border(1.dp, if (saved) Violet.copy(alpha = 0.75f) else Color(0xFF2A3741), RoundedCornerShape(22.dp))
            .padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box {
                AppIcon(game.second, 62.dp)
                Box(Modifier.align(Alignment.BottomEnd).size(15.dp).clip(CircleShape)
                    .background(if (manuallyAdded) Violet else Cyan).border(2.dp, SurfaceA, CircleShape))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(game.first, color = White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(game.second, color = SecondaryText, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (manuallyAdded) "PERSONAL APP" else "DETECTED GAME",
                    color = if (manuallyAdded) Violet else Cyan, fontSize = 8.sp,
                    fontWeight = FontWeight.Black, letterSpacing = 0.9.sp)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Filled.Star, if (saved) "Remove favorite" else "Add favorite",
                    tint = if (saved) Color(0xFFFFC979) else SecondaryText,
                    modifier = Modifier.clickable(onClick = onSave).padding(5.dp).size(21.dp))
                if (manuallyAdded) {
                    TextButton(onClick = onRemove, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 7.dp, vertical = 2.dp)) {
                        Text("REMOVE", color = Color(0xFFFF9A91), fontSize = 8.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp))
                .background(Color(0xFF0C1217)).clickable { menu = true }
                .padding(horizontal = 13.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("PER-APP PROFILE", color = SecondaryText, fontSize = 7.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                Text(selected, color = tint, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
            }
            Text("EDIT  ↗", color = Cyan, fontSize = 8.sp, fontWeight = FontWeight.Black)
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                listOf("Balanced", "Performance", "Battery saver").forEach { option ->
                    DropdownMenuItem(text = { Text(option) }, onClick = { selected = option; onProfile(option); menu = false })
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Button(onClick = onLaunch, modifier = Modifier.weight(1f).height(44.dp), shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Night)) {
                Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(5.dp))
                Text("PLAY NOW", fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp)
            }
            OutlinedButton(onClick = onStart, enabled = !activeSession, modifier = Modifier.weight(1f).height(44.dp),
                shape = RoundedCornerShape(12.dp)) {
                Text(if (activeSession) "SESSION ACTIVE" else "TRACK TIME", fontSize = 8.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
private fun SessionScreen(
    started: Long, activeName: String?, elapsed: Long, history: List<String>,
    onEnd: () -> Unit, onClear: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(15.dp)) {
        PageIntro("PLAYTIME ARCHIVE", "Your sessions, organized.", "${history.size} SAVED SESSIONS")
        if (started > 0L) {
            SectionHeading("CURRENT SESSION", "LIVE TRACKING")
            ActiveSessionCard(activeName ?: "Game", elapsed, onEnd)
        }
        SectionHeading("RECENT ACTIVITY", "LATEST FIRST")
        if (history.isEmpty()) {
            EmptyState("Nothing recorded yet", "Completed gaming sessions will appear here.")
        } else {
            history.forEachIndexed { index, entry ->
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(SurfaceA).border(1.dp, Hairline, RoundedCornerShape(16.dp)).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    Box(Modifier.size(34.dp).clip(CircleShape).background(Violet.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
                        Text("${index + 1}", color = Violet, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(entry, color = White, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.weight(1f))
                }
            }
            OutlinedButton(onClick = onClear, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(13.dp)) {
                Text("CLEAR SESSION HISTORY", fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun SettingsScreen(onRefresh: () -> Unit, onClear: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(15.dp)) {
        PageIntro("PREFERENCES", "Your setup. Your rules.", "LOCAL CONFIGURATION")
        SettingRow("LOCAL STORAGE", "Game selections, profiles and session history are stored on this device.")
        OutlinedButton(onClick = onClear, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(13.dp)) {
            Text("CLEAR SESSION HISTORY", fontSize = 10.sp)
        }
        Text("NEXORA 1.1.0", color = SecondaryText, fontSize = 10.sp, letterSpacing = 1.5.sp)
    }
}

@Composable
private fun PageIntro(title: String, subtitle: String, meta: String) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(title, color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.8.sp)
        Text(subtitle, color = White, fontSize = 29.sp, lineHeight = 33.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp)
        Text(meta, color = SecondaryText, fontSize = 8.sp, letterSpacing = 1.1.sp)
    }
}

@Composable
private fun EmptyState(title: String, message: String) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp))
            .background(SurfaceA).border(1.dp, Hairline, RoundedCornerShape(19.dp)).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(Modifier.size(49.dp).clip(RoundedCornerShape(14.dp)).background(Cyan), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Gamepad, null, tint = Night, modifier = Modifier.size(25.dp))
        }
        Text(title, color = White, fontSize = 15.sp, fontWeight = FontWeight.Black)
        Text(message, color = SecondaryText, fontSize = 11.sp, lineHeight = 16.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun SettingRow(title: String, detail: String) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp))
            .background(SurfaceA).border(1.dp, Hairline, RoundedCornerShape(15.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(title, color = Cyan, fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
        Text(detail, color = White, fontSize = 11.sp, lineHeight = 17.sp)
    }
}

private fun discoverLaunchableApps(context: Context): List<Pair<String, String>> {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        .mapNotNull { item ->
            val app = item.activityInfo?.applicationInfo ?: return@mapNotNull null
            if (app.packageName == context.packageName) return@mapNotNull null
            item.loadLabel(context.packageManager).toString() to app.packageName
        }
        .distinctBy { it.second }
        .sortedBy { it.first.lowercase(Locale.getDefault()) }
}

private fun discoverGames(context: Context, prefs: android.content.SharedPreferences): List<Pair<String, String>> {
    val manual = prefs.getStringSet("manual_apps", emptySet()) ?: emptySet()
    val hidden = prefs.getStringSet("hidden_apps", emptySet()) ?: emptySet()
    return discoverLaunchableApps(context).filter { app ->
        if (hidden.contains(app.second)) return@filter false
        val info = runCatching { context.packageManager.getApplicationInfo(app.second, 0) }.getOrNull()
        info?.category == ApplicationInfo.CATEGORY_GAME || manual.contains(app.second)
    }
}

private fun networkStatus(context: Context): String {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = manager.activeNetwork ?: return "Offline • no active network"
    val capabilities = manager.getNetworkCapabilities(network) ?: return "Connected • details unavailable"
    val type = when {
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
        else -> "Other network"
    }
    return "$type • " + if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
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
