package com.dima.nettools.tools.ping

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Process
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.system.StructTimeval
import com.dima.nettools.core.AddressFamily
import com.dima.nettools.core.net.ResolveTarget
import com.dima.nettools.core.result.LineEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.FileDescriptor
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class PingInput(
    val target: String,
    val count: Int = 5,
    val packetSizeBytes: Int = 56,
    val intervalSeconds: Double = 1.0,
    val timeoutSeconds: Int = 5,
    val family: AddressFamily = AddressFamily.Auto,
    val audibleReply: Boolean = false,
    val audibleTimeout: Boolean = false,
)

object PingEngine {

    private const val ICMP_ECHO_REQUEST_V4 = 8
    private const val ICMP_ECHO_REPLY_V4 = 0
    private const val ICMP_ECHO_REQUEST_V6 = 128
    private const val ICMP_ECHO_REPLY_V6 = 129

    suspend fun run(input: PingInput, emit: (LineEvent) -> Unit) = withContext(Dispatchers.IO) {
        val addr = ResolveTarget.resolve(input.target, input.family)
        val isV6 = addr is Inet6Address
        val af = if (isV6) OsConstants.AF_INET6 else OsConstants.AF_INET
        val proto = if (isV6) OsConstants.IPPROTO_ICMPV6 else OsConstants.IPPROTO_ICMP
        val echoRequest = if (isV6) ICMP_ECHO_REQUEST_V6 else ICMP_ECHO_REQUEST_V4
        val echoReply = if (isV6) ICMP_ECHO_REPLY_V6 else ICMP_ECHO_REPLY_V4

        val payloadSize = input.packetSizeBytes.coerceIn(0, 1400)
        emit(LineEvent.Info("PING ${input.target} (${addr.hostAddress}) ${payloadSize}(${payloadSize + 8}) bytes of data."))

        val fd: FileDescriptor = try {
            Os.socket(af, OsConstants.SOCK_DGRAM, proto)
        } catch (e: ErrnoException) {
            emit(LineEvent.Err("Unable to open unprivileged ICMP socket (${errnoName(e)})."))
            emit(LineEvent.Info("This device's kernel disallows IPPROTO_ICMP datagram sockets for apps."))
            return@withContext
        }

        val timeoutMs = (input.timeoutSeconds * 1000L).coerceAtLeast(100L)
        val intervalMs = (input.intervalSeconds * 1000).roundToInt().coerceAtLeast(0)

        val rtts = mutableListOf<Double>()
        var sent = 0
        var received = 0
        val identifier = (Process.myPid() and 0xFFFF)

        val tone = if (input.audibleReply || input.audibleTimeout) {
            runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 100) }
                .onFailure { emit(LineEvent.Warn("audio: ToneGenerator unavailable (${it.message})")) }
                .getOrNull()
        } else null

        try {
            Os.setsockoptTimeval(
                fd, OsConstants.SOL_SOCKET, OsConstants.SO_RCVTIMEO,
                StructTimeval.fromMillis(timeoutMs),
            )

            for (seq in 1..input.count) {
                val payload = buildPayload(payloadSize)
                val packet = buildEcho(echoRequest, identifier, seq, payload)
                val sentAt = System.nanoTime()
                sent++

                try {
                    Os.sendto(fd, packet, 0, packet.size, 0, addr, 0)
                } catch (e: ErrnoException) {
                    emit(LineEvent.Warn("seq=$seq send failed: ${errnoName(e)}"))
                    if (seq < input.count && intervalMs > 0) delay(intervalMs.toLong())
                    continue
                }

                val deadline = sentAt + timeoutMs * 1_000_000L
                var matched = false

                // Drain until we match our seq or time out. Multiple Echo Replies may be queued
                // on the socket if earlier probes' replies arrived after their timeout window.
                while (System.nanoTime() < deadline && !matched) {
                    val remainingMs = ((deadline - System.nanoTime()) / 1_000_000L).coerceAtLeast(1L)
                    runCatching {
                        Os.setsockoptTimeval(
                            fd, OsConstants.SOL_SOCKET, OsConstants.SO_RCVTIMEO,
                            StructTimeval.fromMillis(remainingMs),
                        )
                    }

                    val buf = ByteArray(2048)
                    val src = InetSocketAddress(0)
                    val n = try {
                        Os.recvfrom(fd, buf, 0, buf.size, 0, src)
                    } catch (e: ErrnoException) {
                        break // EAGAIN / timeout
                    }
                    if (n < 8) continue

                    val replyType = buf[0].toInt() and 0xFF
                    // Unprivileged ICMP sockets deliver the ICMP header starting at buf[0].
                    // The kernel rewrites our identifier to a kernel-chosen one, so we trust the
                    // sequence number at offset 6..7 to correlate.
                    val replySeq = ((buf[6].toInt() and 0xFF) shl 8) or (buf[7].toInt() and 0xFF)

                    if (replyType == echoReply && replySeq == seq) {
                        val elapsed = (System.nanoTime() - sentAt) / 1_000_000.0
                        rtts += elapsed
                        received++
                        val ip = src.address?.hostAddress ?: addr.hostAddress
                        emit(LineEvent.Output(
                            "${n} bytes from $ip: icmp_seq=$seq time=${"%.2f".format(elapsed)} ms"
                        ))
                        if (input.audibleReply) tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 80)
                        matched = true
                    }
                    // Anything else: stale reply or error reply — keep draining until deadline.
                }

                if (!matched) {
                    emit(LineEvent.Warn("seq=$seq timeout"))
                    if (input.audibleTimeout) tone?.startTone(ToneGenerator.TONE_PROP_NACK, 350)
                }

                if (seq < input.count && intervalMs > 0) delay(intervalMs.toLong())
            }
        } finally {
            runCatching { Os.close(fd) }
            tone?.release()
        }

        emit(LineEvent.Info(""))
        emit(LineEvent.Info("--- ${input.target} ping statistics ---"))
        val loss = if (sent == 0) 0 else ((sent - received) * 100.0 / sent).roundToInt()
        emit(LineEvent.Info("$sent packets transmitted, $received received, $loss% packet loss"))
        if (rtts.isNotEmpty()) {
            val min = rtts.min()
            val max = rtts.max()
            val avg = rtts.average()
            val variance = rtts.map { (it - avg) * (it - avg) }.average()
            val mdev = sqrt(variance)
            emit(LineEvent.Info(
                "rtt min/avg/max/mdev = %.2f/%.2f/%.2f/%.2f ms".format(min, avg, max, mdev)
            ))
        }
        emit(LineEvent.Done("done"))
    }

    private fun buildPayload(size: Int): ByteArray {
        val out = ByteArray(size)
        // Timestamp-like pattern helps when reading packet dumps; kernel doesn't care.
        for (i in out.indices) out[i] = (0x10 + (i and 0x3F)).toByte()
        return out
    }

    private fun buildEcho(type: Int, id: Int, seq: Int, payload: ByteArray): ByteArray {
        val buf = ByteArray(8 + payload.size)
        buf[0] = type.toByte()
        buf[1] = 0
        // checksum [2..3] — kernel computes for IPPROTO_ICMP/IPPROTO_ICMPV6 DGRAM sockets
        buf[4] = (id ushr 8).toByte()
        buf[5] = (id and 0xFF).toByte()
        buf[6] = (seq ushr 8).toByte()
        buf[7] = (seq and 0xFF).toByte()
        payload.copyInto(buf, 8)
        return buf
    }

    private fun errnoName(e: ErrnoException): String =
        runCatching { OsConstants.errnoName(e.errno) }.getOrDefault(e.errno.toString())
}
