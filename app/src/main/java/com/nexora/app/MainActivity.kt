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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexora.app.monitoring.DeviceMonitor
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Night = Color(0xFFF3F0E9)
private val SurfaceA = Color(0xFFFFFEFB)
private val SurfaceB = Color(0xFFE9E4DA)
private val SurfaceC = Color(0xFFD8D1C5)
private val Cyan = Color(0xFFF05A36)
private val Violet = Color(0xFF6256B8)
private val White = Color(0xFF20242A)
private val SecondaryText = Color(0xFF77756F)
private val Hairline = Color(0xFFE0DAD0)
private val Green = Color(0xFF26845F)

private data class NavPage(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val pages = listOf(
    NavPage("Home", Icons.Filled.Dashboard),
    NavPage("Games", Icons.Filled.Gamepad),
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
            NavigationBar(
                containerColor = Color(0xFFFFFEFB),
                contentColor = White,
                tonalElevation = 0.dp
            ) {
                pages.forEach { item ->
                    val selected = page == item.label
                    NavigationBarItem(
                        selected = selected,
                        onClick = { page = item.label },
                        icon = {
                            Icon(
                                item.icon,
                                contentDescription = item.label,
                                modifier = Modifier.size(21.dp)
                            )
                        },
                        label = {
                            Text(
                                item.label,
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        alwaysShowLabel = true
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFFFFFCF5), Night, Color(0xFFEDE7DC))
                    )
                )
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(19.dp)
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
                            games, prefs, started > 0L,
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
                    "NEXORA  /  GAMING PERFORMANCE SUITE  /  1.1.0",
                    color = Color(0xFF999187),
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
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            Box(
                modifier = Modifier
                    .size(43.dp)
                    .shadow(12.dp, RoundedCornerShape(14.dp), ambientColor = Cyan.copy(alpha = 0.18f))
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(Cyan, Violet))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Bolt, contentDescription = null, tint = Night, modifier = Modifier.size(25.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("NEXORA", color = White, fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 2.4.sp)
                Text("PLAY. TRACK. REPEAT.", color = SecondaryText, fontSize = 8.sp, letterSpacing = 1.35.sp)
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                val pulse by rememberInfiniteTransition(label = "live-pulse").animateFloat(
                    initialValue = 0.45f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(tween(900)),
                    label = "live-alpha"
                )
                Box(Modifier.size(6.dp).clip(CircleShape).background(Cyan.copy(alpha = pulse)))
                Text("LIVE", color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
            }
            Text(updated, color = SecondaryText, fontSize = 10.sp)
        }
    }
}

@Composable
private fun DashboardScreen(
    ram: String, battery: String, storage: String, thermal: String, network: String,
    activeName: String?, started: Long, elapsed: Long,
    onGames: () -> Unit, onEnd: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(17.dp)) {
        CommandHero(activeName, started, elapsed, onGames)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            SectionHeading("DEVICE PULSE", "A CLEAR LOOK AT YOUR DEVICE")
            Text("2 SEC", color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            MetricTile("MEMORY", ram, Icons.Filled.Memory, Cyan, Modifier.weight(1f))
            MetricTile("BATTERY", battery, Icons.Filled.BatteryFull, Violet, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            MetricTile("STORAGE", storage, Icons.Filled.Storage, Violet, Modifier.weight(1f))
            MetricTile("THERMAL", thermal, Icons.Filled.Thermostat, Color(0xFFFFB86B), Modifier.weight(1f))
        }
        NetworkTile(network)
        SectionHeading("YOUR PLAY SESSION", "TIME WELL SPENT")
        if (started > 0L) {
            ActiveSessionCard(activeName ?: "Game", elapsed, onEnd)
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceA),
                border = androidx.compose.foundation.BorderStroke(1.dp, Hairline)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(17.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("NO ACTIVE SESSION", color = White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Pick a game to start tracking your play time.", color = SecondaryText, fontSize = 11.sp, lineHeight = 16.sp)
                    }
                    Box(
                        Modifier.size(43.dp).clip(CircleShape).background(Cyan.copy(alpha = 0.13f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.PlayArrow, null, tint = Cyan)
                    }
                }
            }
        }
        Text(
            "Thermal is Android's device severity status. Network reports connection type and validation—not ping. Profiles are saved preferences, not hardware overclocking.",
            color = SecondaryText, fontSize = 10.sp, lineHeight = 15.sp
        )
    }
}

@Composable
private fun CommandHero(activeName: String?, started: Long, elapsed: Long, onGames: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(18.dp, RoundedCornerShape(27.dp), ambientColor = Violet.copy(alpha = 0.12f))
            .clip(RoundedCornerShape(27.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFFFFB18D), Color(0xFFF05A36), Color(0xFFDA432E))
                )
            )
            .border(1.dp, Color(0xFFFFD0B9).copy(alpha = 0.9f), RoundedCornerShape(27.dp))
    ) {
        Canvas(Modifier.matchParentSize()) {
            val centerX = size.width * 0.88f
            val centerY = size.height * 0.48f
            drawCircle(Cyan.copy(alpha = 0.07f), radius = size.minDimension * 0.43f, center = androidx.compose.ui.geometry.Offset(centerX, centerY))
            drawCircle(Cyan.copy(alpha = 0.16f), radius = size.minDimension * 0.32f, center = androidx.compose.ui.geometry.Offset(centerX, centerY), style = Stroke(width = 1.2.dp.toPx()))
            drawCircle(Violet.copy(alpha = 0.24f), radius = size.minDimension * 0.22f, center = androidx.compose.ui.geometry.Offset(centerX, centerY), style = Stroke(width = 1.dp.toPx()))
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(21.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Surface(color = Cyan.copy(alpha = 0.13f), shape = RoundedCornerShape(50)) {
                Text(
                    if (started > 0L) "  SESSION IN PROGRESS  " else "  YOUR GAMING HQ  ",
                    color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.1.sp, modifier = Modifier.padding(vertical = 7.dp, horizontal = 3.dp)
                )
            }
            Text(
                if (started > 0L) activeName ?: "Gaming session" else "Own your\nplaytime.",
                color = White, fontSize = 29.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.fillMaxWidth(0.78f)
            )
            Text(
                if (started > 0L) "SESSION ELAPSED  •  ${duration(elapsed)}"
                else "Your games, device stats and play history. All in one place.",
                color = Color(0xFFFFF0E8), fontSize = 11.sp, lineHeight = 17.sp,
                modifier = Modifier.fillMaxWidth(0.78f)
            )
            if (started == 0L) {
                Button(
                    onClick = onGames,
                    shape = RoundedCornerShape(13.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Night)
                ) {
                    Text("EXPLORE GAMES", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
                    Spacer(Modifier.width(5.dp))
                    Icon(Icons.Filled.Gamepad, null, modifier = Modifier.size(16.dp))
                }
            } else {
                Text("TRACKING ACTIVE", color = Green, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            }
        }
    }
}

@Composable
private fun SectionHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, color = White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.15.sp)
        Text(subtitle, color = SecondaryText, fontSize = 9.sp, letterSpacing = 1.sp)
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
        "MEMORY" -> "Shows Android-reported RAM usage. This is a live reading, not a cleaner or free-memory booster."
        "BATTERY" -> "Shows battery level, charging state, and battery temperature when Android provides it."
        "STORAGE" -> "Shows used and total device storage. Free space is calculated from the device storage reading."
        else -> "Shows Android thermal status severity. It is not a direct CPU or GPU temperature measurement."
    }
    Card(
        modifier = modifier.animateContentSize().clickable { expanded = !expanded },
        shape = RoundedCornerShape(21.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceA),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (expanded) tint.copy(alpha = 0.65f) else Hairline)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Box(Modifier.size(32.dp).clip(RoundedCornerShape(11.dp)).background(tint.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = tint, modifier = Modifier.size(17.dp))
                }
                if (percent != null) Text("\${(percent * 100).toInt()}%", color = tint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(title, color = SecondaryText, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text(value, color = White, fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(SurfaceC)) {
                if (percent != null) Box(Modifier.fillMaxWidth(progress).height(4.dp).clip(CircleShape).background(Brush.horizontalGradient(listOf(tint, Cyan))))
            }
            Text(
                if (expanded) detail else "TAP FOR DETAILS  ↗",
                color = if (expanded) SecondaryText else tint,
                fontSize = if (expanded) 9.sp else 8.sp,
                lineHeight = 13.sp
            )
        }
    }
}

@Composable
private fun NetworkTile(value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp))
            .background(SurfaceA).border(1.dp, Hairline, RoundedCornerShape(19.dp)).padding(15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(39.dp).clip(RoundedCornerShape(13.dp)).background(Cyan.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Wifi, null, tint = Cyan, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("NETWORK LINK", color = SecondaryText, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text(value, color = White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Box(Modifier.size(7.dp).clip(CircleShape).background(if (value.contains("validated", true)) Green else Color(0xFFFFB86B)))
    }
}

@Composable
private fun ActiveSessionCard(name: String, elapsed: Long, onEnd: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceB),
        border = androidx.compose.foundation.BorderStroke(1.dp, Cyan.copy(alpha = 0.3f))
    ) {
        Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Box(Modifier.size(37.dp).clip(RoundedCornerShape(12.dp)).background(Cyan.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Gamepad, null, tint = Cyan)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(name, color = White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("SESSION ACTIVE", color = Green, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                }
                Text("LIVE", color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
            }
            Text(duration(elapsed), color = White, fontSize = 29.sp, fontWeight = FontWeight.Light, letterSpacing = 0.5.sp)
            Button(
                onClick = onEnd,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(13.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFCE1DA), contentColor = Color(0xFFB43D32))
            ) {
                Icon(Icons.Filled.Stop, null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(7.dp))
                Text("END SESSION", fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            }
        }
    }
}

@Composable
private fun GameLibrary(
    games: List<Pair<String, String>>,
    prefs: android.content.SharedPreferences,
    activeSession: Boolean,
    onRefresh: () -> Unit,
    onLaunch: (String) -> Unit,
    onStart: (Pair<String, String>) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var favoritesOnly by remember { mutableStateOf(false) }
    var favorites by remember {
        mutableStateOf(prefs.getStringSet("saved_games", emptySet())?.toSet() ?: emptySet())
    }
    val visibleGames = games
        .filter { it.first.contains(query, ignoreCase = true) || it.second.contains(query, ignoreCase = true) }
        .filter { !favoritesOnly || favorites.contains(it.second) }
        .sortedWith(compareByDescending<Pair<String, String>> { favorites.contains(it.second) }
            .thenBy { it.first.lowercase(Locale.getDefault()) })

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        PageIntro("YOUR GAME SHELF", "Pick a game and get in.", "\${games.size} GAMES DISCOVERED")
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            placeholder = { Text("Search games or package names", color = SecondaryText, fontSize = 12.sp) },
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = Cyan) },
            trailingIcon = {
                if (query.isNotEmpty()) Icon(
                    Icons.Filled.Close, contentDescription = "Clear search", tint = SecondaryText,
                    modifier = Modifier.clickable { query = "" }
                )
            },
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Cyan, unfocusedBorderColor = Hairline,
                focusedTextColor = White, unfocusedTextColor = White, cursorColor = Cyan
            )
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !favoritesOnly, onClick = { favoritesOnly = false }, label = { Text("All games", fontSize = 11.sp) })
                FilterChip(selected = favoritesOnly, onClick = { favoritesOnly = true }, label = { Text("★ Favorites", fontSize = 11.sp) })
            }
            Text("\${visibleGames.size} SHOWN", color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
        Button(
            onClick = onRefresh, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Night)
        ) {
            Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(7.dp))
            Text("SCAN INSTALLED GAMES", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.7.sp)
        }
        if (visibleGames.isEmpty()) {
            EmptyState(
                if (games.isEmpty()) "Your vault is waiting" else "No matching games",
                if (games.isEmpty()) "Scan your installed apps. Games recognized by Android will appear here."
                else "Try another search or switch back to All games."
            )
        } else {
            visibleGames.forEach { game ->
                val saved = favorites.contains(game.second)
                val profile = prefs.getString("profile_\${game.second}", "Balanced") ?: "Balanced"
                GameCard(
                    game = game, saved = saved, profile = profile, activeSession = activeSession,
                    onProfile = { selected -> prefs.edit().putString("profile_\${game.second}", selected).apply() },
                    onSave = {
                        val updated = favorites.toMutableSet()
                        if (saved) updated.remove(game.second) else updated.add(game.second)
                        favorites = updated
                        prefs.edit().putStringSet("saved_games", updated).apply()
                    },
                    onLaunch = { onLaunch(game.second) },
                    onStart = { onStart(game) }
                )
            }
        }
    }
}

@Composable
private fun GameCard(
    game: Pair<String, String>, saved: Boolean, profile: String, activeSession: Boolean,
    onProfile: (String) -> Unit, onSave: () -> Unit, onLaunch: () -> Unit, onStart: () -> Unit
) {
    var profileMenu by remember { mutableStateOf(false) }
    var selectedProfile by remember(game.second, profile) { mutableStateOf(profile) }
    val profileTint = when (selectedProfile) {
        "Performance" -> Cyan
        "Battery saver" -> Green
        else -> Violet
    }
    Card(
        modifier = Modifier.fillMaxWidth().animateContentSize(),
        shape = RoundedCornerShape(23.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceA),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (saved) Violet.copy(alpha = 0.65f) else Hairline)
    ) {
        Column(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().height(5.dp).background(Brush.horizontalGradient(listOf(Cyan, Violet, Color(0xFFFF8FB1)))))
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier.size(51.dp).clip(RoundedCornerShape(16.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFFFFC29E), Color(0xFF6256B8)))),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Filled.Gamepad, null, tint = Cyan, modifier = Modifier.size(27.dp)) }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(game.first, color = White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(game.second, color = SecondaryText, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Surface(
                        color = if (saved) Color(0xFFFFE1B8) else SurfaceB,
                        shape = RoundedCornerShape(11.dp), modifier = Modifier.clickable(onClick = onSave)
                    ) {
                        Icon(
                            Icons.Filled.Star, contentDescription = if (saved) "Remove favorite" else "Add favorite",
                            tint = if (saved) Color(0xFFB87518) else SecondaryText,
                            modifier = Modifier.padding(9.dp).size(18.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SurfaceB)
                        .clickable { profileMenu = true }.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("GAME PROFILE", color = SecondaryText, fontSize = 8.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold)
                        Text(selectedProfile.uppercase(), color = profileTint, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Text("CHANGE  ▾", color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    DropdownMenu(expanded = profileMenu, onDismissRequest = { profileMenu = false }) {
                        listOf("Balanced", "Performance", "Battery saver").forEach { option ->
                            DropdownMenuItem(text = { Text(option) }, onClick = {
                                selectedProfile = option
                                onProfile(option)
                                profileMenu = false
                            })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Button(
                        onClick = onLaunch, modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Night)
                    ) {
                        Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("PLAY NOW", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    OutlinedButton(
                        onClick = onStart, enabled = !activeSession,
                        modifier = Modifier.weight(1f).height(46.dp), shape = RoundedCornerShape(13.dp)
                    ) { Text(if (activeSession) "SESSION RUNNING" else "TRACK TIME", fontSize = 9.sp, fontWeight = FontWeight.Bold) }
                }
                Text(
                    "Profile is a saved preference; it does not change device CPU/GPU limits.",
                    color = SecondaryText, fontSize = 9.sp, lineHeight = 13.sp
                )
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
        SettingRow("LOCAL STORAGE", "Game profiles, favorites, active session, and history stay on this device.")
        SettingRow("GAME PROFILES", "Balanced, Performance, and Battery saver are labels saved per game. They do not alter CPU or GPU limits.")
        SettingRow("LIVE MONITORING", "Memory, battery, storage, thermal severity, and network validation use Android system APIs.")
        SettingRow("TRANSPARENT METRICS", "NEXORA does not invent FPS, ping, CPU temperature, or RAM-cleaning results.")
        Button(
            onClick = onRefresh, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(13.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Night)
        ) {
            Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(7.dp))
            Text("RESCAN GAME LIBRARY", fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        OutlinedButton(onClick = onClear, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(13.dp)) {
            Text("CLEAR SESSION HISTORY", fontSize = 10.sp)
        }
        Text("NEXORA 1.1.0", color = SecondaryText, fontSize = 10.sp, letterSpacing = 1.5.sp)
    }
}

@Composable
private fun PageIntro(title: String, subtitle: String, meta: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.7.sp)
        Text(subtitle, color = White, fontSize = 25.sp, lineHeight = 30.sp, fontWeight = FontWeight.ExtraBold)
        Text(meta, color = SecondaryText, fontSize = 9.sp, letterSpacing = 1.1.sp)
    }
}

@Composable
private fun EmptyState(title: String, message: String) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(21.dp))
            .background(SurfaceA).border(1.dp, Hairline, RoundedCornerShape(21.dp)).padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(Violet.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Gamepad, null, tint = Violet, modifier = Modifier.size(23.dp))
        }
        Text(title, color = White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(message, color = SecondaryText, fontSize = 11.sp, lineHeight = 16.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun SettingRow(title: String, detail: String) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(SurfaceA).border(1.dp, Hairline, RoundedCornerShape(18.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(title, color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
        Text(detail, color = White, fontSize = 12.sp, lineHeight = 18.sp)
    }
}

private fun discoverGames(context: Context, prefs: android.content.SharedPreferences): List<Pair<String, String>> {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val saved = prefs.getStringSet("saved_games", emptySet()) ?: emptySet()
    return context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        .mapNotNull { item ->
            val app = item.activityInfo?.applicationInfo ?: return@mapNotNull null
            val packageName = app.packageName
            if (packageName == context.packageName) return@mapNotNull null
            if (app.category != ApplicationInfo.CATEGORY_GAME && !saved.contains(packageName)) return@mapNotNull null
            item.loadLabel(context.packageManager).toString() to packageName
        }
        .distinctBy { it.second }
        .sortedBy { it.first.lowercase(Locale.getDefault()) }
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
