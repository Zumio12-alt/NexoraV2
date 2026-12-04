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

    private fun runCommand(command: String): String {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
            val finished = process.waitFor(6, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return "Timed out"
            }
            val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
            val error = process.errorStream.bufferedReader().use { it.readText() }.trim()
            when {
                output.isNotBlank() -> output.take(1800)
                error.isNotBlank() -> error.take(1000)
                process.exitValue() == 0 -> "Completed • no output"
                else -> "Command unavailable (exit ${process.exitValue()})"
            }
        } catch (error: Exception) {
            "Unavailable: ${error.javaClass.simpleName}: ${error.message ?: "unknown error"}"
        }
    }
}
