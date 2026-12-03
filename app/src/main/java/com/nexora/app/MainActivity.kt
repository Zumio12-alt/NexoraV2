
package com.nexora.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nexora.app.monitoring.DeviceMonitor
import com.nexora.app.monitoring.RamInfo
import com.nexora.app.monitoring.BatteryInfo
import com.nexora.app.monitoring.StorageInfo

private val NexoraBackground = Color(0xFF090D16)
private val NexoraSurface = Color(0xFF141B2A)
private val NexoraPrimary = Color(0xFF6C8CFF)
private val NexoraText = Color(0xFFF2F5FF)
private val NexoraMuted = Color(0xFF929DB3)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val colors = darkColorScheme(
                primary = NexoraPrimary,
                background = NexoraBackground,
                surface = NexoraSurface,
                onBackground = NexoraText,
                onSurface = NexoraText
            )

            MaterialTheme(colorScheme = colors) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = NexoraBackground
                ) {
                    NexoraDashboard()
                }
            }
        }
    }
}

@Composable
fun NexoraDashboard() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val deviceMonitor = remember(context) {
        DeviceMonitor(context)
    }

    var ramInfo by remember {
        mutableStateOf<RamInfo?>(null)
    }

    var batteryInfo by remember {
        mutableStateOf<BatteryInfo?>(null)
    }

    var storageInfo by remember {
        mutableStateOf<StorageInfo?>(null)
    }

    DisposableEffect(lifecycleOwner, deviceMonitor) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                ramInfo = deviceMonitor.getRamInfo()
                batteryInfo = deviceMonitor.getBatteryInfo()
                storageInfo = deviceMonitor.getStorageInfo()
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        ramInfo = deviceMonitor.getRamInfo()
        batteryInfo = deviceMonitor.getBatteryInfo()
        storageInfo = deviceMonitor.getStorageInfo()

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val ramValue = ramInfo?.let {
        "${it.usagePercent}%"
    } ?: "—"

    val ramDetails = ramInfo?.let {
        "${it.usedRamMb} MB used / ${it.totalRamMb} MB total"
    } ?: "Reading memory information..."

    val batteryValue = batteryInfo?.let {
        if (it.levelPercent >= 0) "${it.levelPercent}%" else "—"
    } ?: "—"

    val batteryDetails = batteryInfo?.let {
        val temperature = if (it.temperatureCelsius >= 0f) {
            "${it.temperatureCelsius}°C"
        } else {
            "Temperature unavailable"
        }

        "${it.chargingStatus} • $temperature"
    } ?: "Reading battery information..."

    val storageValue = storageInfo?.let {
        "${it.usagePercent}%"
    } ?: "—"

    val storageDetails = storageInfo?.let {
        String.format(
            java.util.Locale.US,
            "%.1f GB used / %.1f GB total",
            it.usedStorageGb,
            it.totalStorageGb
        )
    } ?: "Reading storage information..."

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NexoraBackground)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Column {
            Text(
                text = "NEXORA",
                color = NexoraPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 4.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Gaming Dashboard",
                color = NexoraText,
                fontSize = 27.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Your gaming environment, in one place.",
                color = NexoraMuted,
                fontSize = 13.sp
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = NexoraSurface
            )
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "DEVICE STATUS",
                    color = NexoraPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )

                Text(
                    text = "Ready to play?",
                    color = NexoraText,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "Live RAM, battery, and storage information is now available.",
                    color = NexoraMuted,
                    fontSize = 14.sp,
                    lineHeight = 21.sp
                )
            }
        }

        Text(
            text = "PERFORMANCE OVERVIEW",
            color = NexoraText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricCard(
                title = "RAM",
                value = ramValue,
                detail = ramDetails,
                modifier = Modifier.weight(1f)
            )

            MetricCard(
                title = "BATTERY",
                value = batteryValue,
                detail = batteryDetails,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricCard(
                title = "STORAGE",
                value = storageValue,
                detail = storageDetails,
                modifier = Modifier.weight(1f)
            )

            MetricCard(
                title = "THERMAL",
                value = "—",
                detail = "Not connected yet",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "GAME LIBRARY",
            color = NexoraText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = NexoraSurface
            )
        ) {
            Column(
                modifier = Modifier.padding(18.dp)
            ) {
                Text(
                    text = "Your games will appear here",
                    color = NexoraText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Game discovery and launcher features are coming in a later stage.",
                    color = NexoraMuted,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Text(
            text = "NEXORA • VERSION 1.0.0",
            modifier = Modifier.align(Alignment.CenterHorizontally),
            color = NexoraMuted,
            fontSize = 11.sp,
            letterSpacing = 1.sp
        )
    }
}

@Composable
fun MetricCard(
    title: String,
    value: String,
    detail: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = NexoraSurface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                color = NexoraMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = value,
                color = NexoraText,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = detail,
                color = NexoraMuted,
                fontSize = 10.sp,
                lineHeight = 14.sp
            )
        }
    }
}
