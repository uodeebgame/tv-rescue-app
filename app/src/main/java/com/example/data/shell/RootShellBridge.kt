package com.example.data.shell

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

class RootShellBridge {

    fun isSuBinaryPresent(): Boolean {
        return SU_PATHS.any { path ->
            runCatching { File(path).exists() }.getOrDefault(false)
        }
    }

    suspend fun probeRoot(): Boolean = withContext(Dispatchers.IO) {
        if (!isSuBinaryPresent()) return@withContext false
        val res = execute("id")
        res.success && res.stdout.contains("uid=0")
    }

    suspend fun execute(command: String, timeoutMs: Long = 1200L): ShellCommandResult =
        withContext(Dispatchers.IO) {
            if (!isSuBinaryPresent()) {
                return@withContext ShellCommandResult(
                    success = false,
                    stderr = "su binary unavailable",
                    transportUsed = ShellTransport.NONE,
                )
            }
            var process: Process? = null
            try {
                process = ProcessBuilder("su", "-c", command)
                    .redirectErrorStream(false)
                    .start()
                val finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
                if (!finished) {
                    process.destroyForcibly()
                    return@withContext ShellCommandResult(
                        success = false,
                        exitCode = -1,
                        stderr = "Root shell timed out",
                        transportUsed = ShellTransport.ROOT_SU,
                    )
                }
                val stdout = process.inputStream.bufferedReader().use { it.readText() }.trim()
                val stderr = process.errorStream.bufferedReader().use { it.readText() }.trim()
                val code = process.exitValue()
                ShellCommandResult(
                    success = code == 0,
                    exitCode = code,
                    stdout = stdout,
                    stderr = stderr,
                    transportUsed = ShellTransport.ROOT_SU,
                )
            } catch (t: Throwable) {
                runCatching { process?.destroyForcibly() }
                ShellCommandResult(
                    success = false,
                    stderr = t.message ?: "Root execution error",
                    transportUsed = ShellTransport.NONE,
                )
            }
        }

    private companion object {
        val SU_PATHS = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/su/bin/su",
            "/vendor/bin/su",
        )
    }
}
