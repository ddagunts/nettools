package com.dima.nettools.tools.traceroute

import android.os.Process
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.system.StructTimeval
import com.dima.nettools.core.AddressFamily
import com.dima.nettools.core.net.ResolveTarget
import com.dima.nettools.core.result.LineEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileDescriptor
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress

data class TracerouteInput(
    val host: String,
    val maxHops: Int = 30,
    val probesPerHop: Int = 3,
    val timeoutMs: Int = 2000,
    val resolveNames: Boolean = true,
    val family: AddressFamily = AddressFamily.Auto,
)

object TracerouteEngine {

    suspend fun run(input: TracerouteInput, emit: (LineEvent) -> Unit) = withContext(Dispatchers.IO) {
        val target = ResolveTarget.resolve(input.host, input.family)
        val isV6 = target is Inet6Address
        val family = if (isV6) OsConstants.AF_INET6 else OsConstants.AF_INET
        val proto = if (isV6) OsConstants.IPPROTO_ICMPV6 else OsConstants.IPPROTO_ICMP
        val ttlOptLevel = if (isV6) OsConstants.IPPROTO_IPV6 else OsConstants.IPPROTO_IP
        // IPV6_UNICAST_HOPS is the IPv6 equivalent of IP_TTL.
        val ttlOptName = if (isV6) ipv6UnicastHops() else OsConstants.IP_TTL
        val echoRequestType: Int = if (isV6) 128 else 8
        val echoReplyType: Int = if (isV6) 129 else 0
        val timeExceededType: Int = if (isV6) 3 else 11

        emit(LineEvent.Info("traceroute to ${input.host} (${target.hostAddress}), ${input.maxHops} hops max"))

        val fd: FileDescriptor = try {
            Os.socket(family, OsConstants.SOCK_DGRAM, proto)
        } catch (e: ErrnoException) {
            emit(LineEvent.Err("Unprivileged ICMP socket not permitted on this device (${errnoName(e)})."))
            emit(LineEvent.Info("Traceroute requires ICMP socket support. Try ping instead."))
            return@withContext
        }

        try {
            Os.setsockoptTimeval(
                fd, OsConstants.SOL_SOCKET, OsConstants.SO_RCVTIMEO,
                StructTimeval.fromMillis(input.timeoutMs.toLong()),
            )

            val identifier = (Process.myPid() and 0xFFFF)
            var seq = 1

            for (ttl in 1..input.maxHops) {
                Os.setsockoptInt(fd, ttlOptLevel, ttlOptName, ttl)

                val rtts = mutableListOf<String>()
                val sources = linkedSetOf<String>()
                var reached = false

                repeat(input.probesPerHop) {
                    val packet = buildEcho(echoRequestType, identifier, seq, "nettools".toByteArray())
                    val start = System.nanoTime()
                    try {
                        Os.sendto(fd, packet, 0, packet.size, 0, target, 0)

                        val src = InetSocketAddress(0)
                        val buf = ByteArray(1500)
                        Os.recvfrom(fd, buf, 0, buf.size, 0, src)
                        val elapsed = (System.nanoTime() - start) / 1_000_000.0

                        val replyType = buf[0].toInt() and 0xFF
                        sources += src.address?.hostAddress ?: "?"
                        rtts += "%.2f ms".format(elapsed)

                        if (replyType == echoReplyType) reached = true
                        else if (replyType != timeExceededType) {
                            rtts[rtts.lastIndex] = "${rtts.last()} (icmp $replyType)"
                        }
                    } catch (e: ErrnoException) {
                        rtts += "*"
                    }
                    seq++
                }

                val hopLine = buildHopLine(ttl, sources, rtts, input.resolveNames)
                emit(if (sources.isEmpty()) LineEvent.Warn(hopLine) else LineEvent.Output(hopLine))

                if (reached) {
                    emit(LineEvent.Done("reached ${target.hostAddress}"))
                    return@withContext
                }
            }
            emit(LineEvent.Warn("max hops (${input.maxHops}) reached without response from destination"))
        } finally {
            runCatching { Os.close(fd) }
        }
    }

    private fun buildHopLine(
        ttl: Int,
        sources: Set<String>,
        rtts: List<String>,
        resolveNames: Boolean,
    ): String {
        val sourceLabel = when {
            sources.isEmpty() -> "* * *"
            else -> sources.joinToString(" / ") { ip ->
                if (resolveNames) {
                    val host = runCatching { InetAddress.getByName(ip).canonicalHostName }.getOrNull()
                    if (host != null && host != ip) "$host ($ip)" else ip
                } else ip
            }
        }
        return "%2d  %-40s  %s".format(ttl, sourceLabel, rtts.joinToString("  "))
    }

    private fun buildEcho(type: Int, id: Int, seq: Int, payload: ByteArray): ByteArray {
        // Unprivileged ICMP datagram sockets have the kernel fill in the identifier
        // and compute the checksum. We still lay out a valid-looking header so the
        // payload alignment matches what standard utilities produce.
        val buf = ByteArray(8 + payload.size)
        buf[0] = type.toByte()
        buf[1] = 0 // code
        // checksum bytes [2..3] left as 0 — kernel overwrites on IPPROTO_ICMP/IPPROTO_ICMPV6 DGRAM
        buf[4] = (id ushr 8).toByte()
        buf[5] = (id and 0xFF).toByte()
        buf[6] = (seq ushr 8).toByte()
        buf[7] = (seq and 0xFF).toByte()
        payload.copyInto(buf, 8)
        return buf
    }

    private fun ipv6UnicastHops(): Int {
        // IPV6_UNICAST_HOPS = 16 on Linux. OsConstants may not expose it by name on older APIs.
        return runCatching { OsConstants::class.java.getField("IPV6_UNICAST_HOPS").getInt(null) }
            .getOrDefault(16)
    }

    private fun errnoName(e: ErrnoException): String =
        runCatching { OsConstants.errnoName(e.errno) }.getOrDefault(e.errno.toString())
}
