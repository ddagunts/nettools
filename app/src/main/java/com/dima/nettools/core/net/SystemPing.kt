package com.dima.nettools.core.net

import java.io.File

/**
 * Runs the device's own iputils `ping` binary. Used for traceroute (it can read ICMP errors such as
 * "Time to live exceeded", which an app's unprivileged ICMP socket cannot) and as a fallback for
 * ping on kernels that forbid unprivileged ICMP sockets.
 */
object SystemPing {

    private val v4Candidates = listOf("/system/bin/ping", "/system/xbin/ping")
    private val v6Candidates = listOf("/system/bin/ping6", "/system/xbin/ping6")

    fun binary(v6: Boolean): String? =
        (if (v6) v6Candidates else v4Candidates).firstOrNull { File(it).canExecute() }

    /**
     * Starts [args], calls [onLine] with each output line and the time it arrived (System.nanoTime),
     * and returns the exit code. Cancelling the coroutine kills the process.
     */
    suspend fun run(args: List<String>, onLine: (line: String, atNanos: Long) -> Unit): Int {
        val process = ProcessBuilder(args).redirectErrorStream(true).start()
        return interruptibleIo(onCancel = { process.destroy() }) {
            try {
                process.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach { onLine(it, System.nanoTime()) }
                }
                process.waitFor()
            } finally {
                process.destroy()
            }
        }
    }
}
