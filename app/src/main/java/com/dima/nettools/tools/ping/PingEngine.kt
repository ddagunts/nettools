package com.dima.nettools.tools.ping

import com.dima.nettools.core.AddressFamily
import com.dima.nettools.core.fmt
import com.dima.nettools.core.net.IcmpSocket
import com.dima.nettools.core.net.ResolveTarget
import com.dima.nettools.core.net.SystemPing
import com.dima.nettools.R
import com.dima.nettools.core.result.LineEvent
import com.dima.nettools.core.result.Stat
import com.dima.nettools.core.result.Tone
import kotlinx.coroutines.delay
import java.net.Inet6Address
import java.net.InetAddress
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class PingInput(
    val target: String,
    val count: Int = 5,
    val payloadBytes: Int = 56,
    val intervalMs: Long = 1000,
    val timeoutMs: Long = 2000,
    val family: AddressFamily = AddressFamily.Auto,
    val audibleReply: Boolean = false,
    val audibleTimeout: Boolean = false,
)

/** Round-trip statistics in the same shape iputils prints. */
data class PingStats(val sent: Int, val received: Int, val rttsMs: List<Double>) {
    val lossPercent: Int get() = if (sent == 0) 0 else ((sent - received) * 100.0 / sent).roundToInt()
    val min: Double? get() = rttsMs.minOrNull()
    val max: Double? get() = rttsMs.maxOrNull()
    val avg: Double? get() = if (rttsMs.isEmpty()) null else rttsMs.average()
    val mdev: Double?
        get() = avg?.let { a -> sqrt(rttsMs.sumOf { (it - a) * (it - a) } / rttsMs.size) }

    fun summary(): LineEvent.Summary = LineEvent.Summary(
        listOf(
            Stat("$received/$sent", R.string.stat_received, if (received == sent) Tone.Good else if (received == 0) Tone.Bad else Tone.Warn),
            Stat(avg?.let { fmt("%.1f ms", it) } ?: "–", R.string.stat_average),
            Stat("$lossPercent%", R.string.stat_loss, when (lossPercent) { 0 -> Tone.Good; 100 -> Tone.Bad; else -> Tone.Warn }),
        )
    )

    fun lines(target: String): List<String> = buildList {
        add("--- $target ping statistics ---")
        add("$sent packets transmitted, $received received, $lossPercent% packet loss")
        if (rttsMs.isNotEmpty()) {
            add(fmt("rtt min/avg/max/mdev = %.3f/%.3f/%.3f/%.3f ms", min, avg, max, mdev))
        }
    }
}

object PingEngine {

    suspend fun run(input: PingInput, emit: (LineEvent) -> Unit) {
        val addr = ResolveTarget.resolve(input.target, input.family)
        val payloadSize = input.payloadBytes.coerceIn(0, 1400)
        val socket = IcmpSocket.openFor(addr)
        if (socket == null) {
            emit(LineEvent.Info("Unprivileged ICMP sockets are blocked on this device; using the system ping."))
            runSystemPing(input, addr, payloadSize, emit)
            return
        }
        emit(LineEvent.Info("PING ${input.target} (${addr.hostAddress}) $payloadSize(${payloadSize + 8}) bytes of data."))

        val rtts = mutableListOf<Double>()
        var sent = 0
        val sounds = openSounds(input, emit)

        try {
            val payload = ByteArray(payloadSize) { (0x10 + (it and 0x3F)).toByte() }
            val buffer = ByteArray(2048)
            for (seq in 1..input.count) {
                val packet = IcmpSocket.buildEcho(socket.echoRequestType, seq, payload)
                val sentAt = System.nanoTime()
                sent++
                try {
                    socket.send(packet, addr)
                } catch (e: android.system.ErrnoException) {
                    emit(LineEvent.Warn("icmp_seq=$seq send failed: ${e.message}"))
                    if (seq < input.count) delay(input.intervalMs)
                    continue
                }

                var matched = false
                val deadline = sentAt + input.timeoutMs * 1_000_000L
                while (!matched) {
                    val remaining = (deadline - System.nanoTime()) / 1_000_000L
                    if (remaining <= 0) break
                    val got = socket.receive(buffer, remaining) ?: break
                    if (got.length < 8) continue
                    val type = buffer[0].toInt() and 0xFF
                    // Replies to earlier, timed-out probes may still be queued: match on sequence.
                    if (type == socket.echoReplyType && IcmpSocket.sequenceOf(buffer) == seq) {
                        val rtt = (got.atNanos - sentAt) / 1_000_000.0
                        rtts += rtt
                        val from = got.from?.hostAddress ?: addr.hostAddress
                        emit(LineEvent.Output(fmt("%d bytes from %s: icmp_seq=%d time=%.2f ms", got.length, from, seq, rtt)))
                        sounds?.playReply()
                        matched = true
                    }
                }
                if (!matched) {
                    emit(LineEvent.Warn("icmp_seq=$seq timeout"))
                    sounds?.playTimeout()
                }
                emit(PingStats(sent, rtts.size, rtts).summary())
                if (seq < input.count) {
                    val wait = input.intervalMs - (System.nanoTime() - sentAt) / 1_000_000L
                    if (wait > 0) delay(wait)
                }
            }
        } finally {
            socket.close()
            sounds?.release()
        }

        val stats = PingStats(sent, rtts.size, rtts)
        emit(LineEvent.Info(""))
        stats.lines(input.target).forEach { emit(LineEvent.Info(it)) }
        if (stats.received == 0) emit(LineEvent.Warn("no replies"))
        emit(LineEvent.Done())
    }

    private suspend fun runSystemPing(input: PingInput, addr: InetAddress, payloadSize: Int, emit: (LineEvent) -> Unit) {
        val v6 = addr is Inet6Address
        val bin = SystemPing.binary(v6) ?: run {
            emit(LineEvent.Err("No ping binary found on this device."))
            return
        }
        val args = listOf(
            bin, "-n",
            "-c", input.count.toString(),
            "-i", fmt("%.1f", (input.intervalMs / 1000.0).coerceAtLeast(0.2)),
            "-W", ((input.timeoutMs + 999) / 1000).coerceAtLeast(1).toString(),
            "-s", payloadSize.toString(),
            addr.hostAddress ?: input.target,
        )
        var statsSection = false
        val sounds = openSounds(input, emit)
        val exit = try {
            SystemPing.run(args) { line, _ ->
                if (line.startsWith("---")) statsSection = true
                emit(if (statsSection || line.startsWith("PING")) LineEvent.Info(line) else LineEvent.Output(line))
                // The system ping doesn't report individual timeouts, so only replies can sound here.
                if (!statsSection && " bytes from " in line) sounds?.playReply()
            }
        } finally {
            sounds?.release()
        }
        if (exit != 0) emit(LineEvent.Warn("no replies"))
        emit(LineEvent.Done())
    }

    private fun openSounds(input: PingInput, emit: (LineEvent) -> Unit): PingSounds? {
        if (!input.audibleReply && !input.audibleTimeout) return null
        return try {
            PingSounds.create(reply = input.audibleReply, timeout = input.audibleTimeout)
        } catch (e: RuntimeException) {
            emit(LineEvent.Warn("audio unavailable: ${e.message}"))
            null
        }
    }
}
