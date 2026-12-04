package com.nexora.app.performance

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.suspendCancellableCoroutine
import rikka.shizuku.Shizuku
import kotlin.coroutines.resume

private val GamePanel = Color(0xFF14191F)
private val GameLine = Color(0xFF29323B)
private val GameLime = Color(0xFFC8F36A)
private val GameText = Color(0xFFF2F5F0)
private val GameMuted = Color(0xFF8D98A2)
private const val GARENA_CODM = "com.garena.game.codm"
private const val GLOBAL_CODM = "com.activision.callofduty.shooter"

private data class DetectedGame(val packageName: String, val label: String)

@Composable
fun GameModeController(bridgeReady: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val detectedGames = remember { detectCodmPackages(context) }
    var selectedGame by remember { mutableStateOf(detectedGames.firstOrNull()) }
    var modeOutput by remember { mutableStateOf<String?>(null) }
    var actionOutput by remember { mutableStateOf<String?>(null) }
    var configOutput by remember { mutableStateOf<String?>(null) }
    var selectedFps by remember { mutableStateOf("60") }
    var selectedDownscale by remember { mutableStateOf("disable") }
    var busy by remember { mutableStateOf(false) }
    var status by remember {
        mutableStateOf(
            if (detectedGames.isEmpty()) "Call of Duty: Mobile was not detected. Install the game and reopen NEXORA."
            else "Check Android's available modes before applying any change."
        )
    }

    fun perform(action: (IEngineShell) -> String, updateModes: Boolean = false, updateConfig: Boolean = false) {
        if (!bridgeReady || selectedGame == null || busy) return
        busy = true
        status = "Connecting to Shizuku game-mode service…"
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { runGameServiceAction(context, action) }
            }
            result.onSuccess {
                actionOutput = it
                if (updateModes) modeOutput = it
                if (updateConfig) configOutput = it
                status = "Command returned. Review the result below."
            }.onFailure {
                actionOutput = it.message ?: it.javaClass.simpleName
                status = "Game-mode request failed."
            }
            busy = false
        }
    }

    fun refreshModes() {
        val game = selectedGame ?: return
        actionOutput = null
        perform({ it.queryGameModes(game.packageName) }, updateModes = true)
    }

    fun refreshCustomConfig() {
        val game = selectedGame ?: return
        configOutput = "Reading Android custom configuration…"
        perform({ it.queryGameConfigs(game.packageName) }, updateConfig = true)
    }

    fun applyCustomConfig() {
        val game = selectedGame ?: return
        actionOutput = null
        perform({
            it.applyGameConfig(game.packageName, selectedFps, selectedDownscale)
        })
    }

    fun applyMode(mode: String) {
        val game = selectedGame ?: return
        actionOutput = null
        perform({
            val applied = it.applyGameMode(game.packageName, mode)
            val verified = it.queryGameModes(game.packageName)
            "$applied\n\nVERIFIED MODE LIST\n$verified"
        }, updateModes = true)
    }

    val output = modeOutput.orEmpty()
    val hasStandard = output.containsMode("standard")
    val hasPerformance = output.containsMode("performance")
    val hasBattery = output.containsMode("battery")
    val hasCustom = output.containsMode("custom")
    val hasModes = hasStandard || hasPerformance || hasBattery || hasCustom

    Column(
        modifier = Modifier.fillMaxWidth().background(GamePanel, RoundedCornerShape(18.dp))
            .border(1.dp, GameLine, RoundedCornerShape(18.dp)).padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("CALL OF DUTY: MOBILE", color = GameLime, fontSize = 9.sp,
            fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
        Text("ANDROID GAME MODE", color = GameText, fontSize = 14.sp, fontWeight = FontWeight.Black)
        Text(
            "Uses Android Game Manager through Shizuku. This changes the platform game-mode setting only; it does not modify game files or guarantee higher FPS.",
            color = GameMuted, fontSize = 9.sp, lineHeight = 14.sp
        )

        if (detectedGames.isEmpty()) {
            Text("Supported package IDs: $GARENA_CODM or $GLOBAL_CODM",
                color = GameMuted, fontSize = 9.sp)
        } else {
            detectedGames.forEach { game ->
                OutlinedButton(
                    onClick = {
                        selectedGame = game
                        modeOutput = null
                        actionOutput = null
                        configOutput = null
                        status = "Selected ${game.label}. Check available modes."
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (selectedGame?.packageName == game.packageName) GameLime else GameText
                    )
                ) {
                    Text(
                        "${if (selectedGame?.packageName == game.packageName) "● " else ""}${game.label}  •  ${game.packageName}",
                        fontSize = 9.sp, fontWeight = FontWeight.Bold
                    )
                }
            }

            Text(status, color = GameMuted, fontSize = 10.sp, lineHeight = 14.sp)
            Button(
                onClick = { refreshModes() },
                enabled = bridgeReady && !busy && selectedGame != null,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = GameLime, contentColor = Color(0xFF090B0E)),
                shape = RoundedCornerShape(11.dp)
            ) {
                Text(if (busy) "WORKING…" else "CHECK AVAILABLE GAME MODES",
                    fontSize = 9.sp, fontWeight = FontWeight.Black)
            }

            OutlinedButton(
                onClick = { refreshCustomConfig() },
                enabled = bridgeReady && !busy && selectedGame != null,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(if (busy) "READING…" else "READ CUSTOM FPS / RESOLUTION CONFIG",
                    fontSize = 9.sp, fontWeight = FontWeight.Black)
            }
            Text("CUSTOM FPS OVERRIDE", color = GameLime, fontSize = 8.sp, fontWeight = FontWeight.Black)
            Text("Select a target FPS. Android applies it only if the game/device supports the intervention.", color = GameMuted, fontSize = 9.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("30", "45", "60", "90", "120", "disable").forEach { value ->
                    ModeActionButton(Modifier.weight(1f), if (selectedFps == value) "[$value]" else value, busy) {
                        selectedFps = value
                    }
                }
            }
            Text("RESOLUTION SCALE", color = GameLime, fontSize = 8.sp, fontWeight = FontWeight.Black)
            Text("Lower scaling reduces render resolution and may improve GPU headroom, at the cost of image clarity.", color = GameMuted, fontSize = 9.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("0.9", "0.85", "0.8", "0.75", "disable").forEach { value ->
                    ModeActionButton(Modifier.weight(1f), if (selectedDownscale == value) "[$value]" else value, busy) {
                        selectedDownscale = value
                    }
                }
            }
            Button(
                onClick = { applyCustomConfig() },
                enabled = bridgeReady && !busy && selectedGame != null,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = GameLime, contentColor = Color(0xFF090B0E)),
                shape = RoundedCornerShape(11.dp)
            ) {
                Text(if (busy) "APPLYING…" else "APPLY CUSTOM GAME CONFIG",
                    fontSize = 9.sp, fontWeight = FontWeight.Black)
            }
            Text("Selected: ${selectedFps} FPS • scale ${selectedDownscale}. Applying changes Android's Game Manager override for this game.", color = GameMuted, fontSize = 9.sp)
            configOutput?.let {
                Text("CUSTOM CONFIGURATION", color = GameLime, fontSize = 8.sp, fontWeight = FontWeight.Black)
                Text(it, color = GameText, fontSize = 9.sp, lineHeight = 13.sp)
            }

            if (modeOutput != null) {
                Text("ANDROID RESPONSE", color = GameLime, fontSize = 8.sp, fontWeight = FontWeight.Black)
                Text(modeOutput!!, color = GameText, fontSize = 9.sp, lineHeight = 13.sp)
            }

            if (hasModes) {
                Text("SUPPORTED MODES", color = GameMuted, fontSize = 8.sp, fontWeight = FontWeight.Black)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    if (hasStandard) ModeActionButton(Modifier.weight(1f), "STANDARD", busy) {
                        applyMode("standard")
                    }
                    if (hasPerformance) ModeActionButton(Modifier.weight(1f), "PERFORMANCE", busy) {
                        applyMode("performance")
                    }
                    if (hasBattery) ModeActionButton(Modifier.weight(1f), "BATTERY", busy) {
                        applyMode("battery")
                    }
                    if (hasCustom) ModeActionButton(Modifier.weight(1f), "CUSTOM", busy) {
                        applyMode("custom")
                    }
                }
                OutlinedButton(
                    onClick = {
                        val game = selectedGame ?: return@OutlinedButton
                        perform({ it.resetGameMode(game.packageName) })
                    },
                    enabled = bridgeReady && !busy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("RESET TO DEVICE DEFAULT", fontSize = 9.sp, fontWeight = FontWeight.Black)
                }
            } else if (modeOutput != null) {
                Text("No supported standard/performance/battery mode was identified in this response. No mode buttons are enabled.",
                    color = GameMuted, fontSize = 9.sp, lineHeight = 14.sp)
            }

            actionOutput?.let {
                Text("LAST ACTION RESULT", color = GameLime, fontSize = 8.sp, fontWeight = FontWeight.Black)
                Text(it, color = GameText, fontSize = 9.sp, lineHeight = 13.sp)
            }
        }

        if (!bridgeReady) {
            Text("Connect Shizuku and grant NEXORA permission to use this controller.",
                color = GameMuted, fontSize = 9.sp)
        }
    }

}

@Composable
private fun ModeActionButton(modifier: Modifier, label: String, busy: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = !busy,
        modifier = modifier,
        colors = ButtonDefaults.buttonColors(containerColor = GameLime, contentColor = Color(0xFF090B0E)),
        shape = RoundedCornerShape(9.dp)
    ) {
        Text(label, fontSize = 8.sp, fontWeight = FontWeight.Black)
    }
}

private fun String.containsMode(mode: String): Boolean =
    Regex("(?i)(?<![A-Z_])${Regex.escape(mode)}(?![A-Z_])").containsMatchIn(this)

private fun detectCodmPackages(context: Context): List<DetectedGame> {
    val candidates = listOf(
        GARENA_CODM to "Call of Duty: Mobile • Garena",
        GLOBAL_CODM to "Call of Duty: Mobile • Global"
    )
    return candidates.mapNotNull { (packageName, fallbackLabel) ->
        runCatching {
            val info = context.packageManager.getApplicationInfo(packageName, 0)
            val label = context.packageManager.getApplicationLabel(info).toString()
                .ifBlank { fallbackLabel }
            DetectedGame(packageName, label)
        }.getOrNull()
    }
}

private suspend fun runGameServiceAction(
    context: Context,
    action: (IEngineShell) -> String
): String = suspendCancellableCoroutine { continuation ->
    val args = Shizuku.UserServiceArgs(
        ComponentName(context, EngineShellUserService::class.java)
    ).daemon(false).tag("nexora-engine-shell").processNameSuffix("nexora_engine_shell").version(6)

    lateinit var connection: ServiceConnection
    fun cleanup() {
        runCatching { Shizuku.unbindUserService(args, connection, true) }
    }
    connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val remote = IEngineShell.Stub.asInterface(binder)
            Thread {
                val result = runCatching { action(remote) }
                    .getOrElse { "Remote game-mode request failed: ${it.message ?: it.javaClass.simpleName}" }
                cleanup()
                if (continuation.isActive) continuation.resume(result)
            }.start()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            cleanup()
            if (continuation.isActive) continuation.resume("Shizuku game-mode service disconnected.")
        }
    }
    continuation.invokeOnCancellation { cleanup() }
    try {
        Shizuku.bindUserService(args, connection)
    } catch (error: Exception) {
        cleanup()
        if (continuation.isActive) {
            continuation.resume("Unable to start game-mode service: ${error.message ?: error.javaClass.simpleName}")
        }
    }
}
