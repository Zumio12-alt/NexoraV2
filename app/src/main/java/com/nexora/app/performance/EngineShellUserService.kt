package com.nexora.app.performance

import android.os.SystemClock
import java.util.concurrent.TimeUnit

class EngineShellUserService : IEngineShell.Stub() {
    override fun runReadOnlyProbe(): String {
        val sections = listOf(
            "ANDROID GAME MANAGER" to "cmd game help 2>&1 | head -n 32",
            "GAME SERVICE REGISTRATION" to "service list 2>/dev/null | grep -i game | head -n 12",
            "THERMAL SERVICE" to "dumpsys thermalservice 2>&1 | head -n 32",
            "MEMORY SNAPSHOT" to "grep -E 'MemTotal|MemAvailable|MemFree|SwapTotal|SwapFree' /proc/meminfo",
            "DEVICE BUILD" to "echo Android: \$(getprop ro.build.version.release); echo Model: \$(getprop ro.product.model); echo Device: \$(getprop ro.product.device)"
        )
        return buildString {
            appendLine("NEXORA READ-ONLY SYSTEM PROBE")
            appendLine("Identity UID: ${android.os.Process.myUid()}")
            appendLine("Elapsed: ${SystemClock.elapsedRealtime()} ms")
            sections.forEach { (title, command) ->
                appendLine()
                appendLine("=== $title ===")
                appendLine(runCommand(command))
            }
        }.take(12000)
    }

    override fun queryGameModes(packageName: String): String {
        if (!validPackage(packageName)) return "Rejected: invalid package name"
        return runCommand("cmd game list-modes $packageName 2>&1")
    }

    override fun queryGameConfigs(packageName: String): String {
        if (!validPackage(packageName)) return "Rejected: invalid package name"
        val current = runCommand("cmd game list-configs $packageName 2>&1")
        val options = runCommand("cmd game help 2>&1")
        return "CURRENT CONFIGURATION\\n$current\\n\\nANDROID GAME MANAGER HELP\\n$options"
    }

    override fun applyGameMode(packageName: String, mode: String): String {
        if (!validPackage(packageName)) return "Rejected: invalid package name"
        if (mode !in setOf("standard", "performance", "battery", "custom")) return "Rejected: unsupported mode"
        return runCommand("cmd game mode $mode $packageName 2>&1")
    }

    override fun resetGameMode(packageName: String): String {
        if (!validPackage(packageName)) return "Rejected: invalid package name"
        return runCommand("cmd game reset $packageName 2>&1")
    }

    private fun validPackage(value: String): Boolean =
        value.length in 3..255 && value.matches(Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+"))

    private fun runCommand(command: String): String {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
            val finished = process.waitFor(8, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return "Timed out"
            }
            val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
            val error = process.errorStream.bufferedReader().use { it.readText() }.trim()
            val details = when {
                output.isNotBlank() && error.isNotBlank() -> "$output\n$error"
                output.isNotBlank() -> output
                error.isNotBlank() -> error
                process.exitValue() == 0 -> "Command completed • no output"
                else -> "Command unavailable"
            }
            "Exit code: ${process.exitValue()}\n$details".take(3500)
        } catch (error: Exception) {
            "Command failed: ${error.javaClass.simpleName}: ${error.message ?: "unknown error"}"
        }
    }
}
