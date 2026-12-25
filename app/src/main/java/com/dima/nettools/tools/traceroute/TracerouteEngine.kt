package com.dima.nettools.tools.traceroute

import com.dima.nettools.core.AddressFamily
import com.dima.nettools.core.fmt
import com.dima.nettools.core.net.ResolveTarget
import com.dima.nettools.core.net.SystemPing
import com.dima.nettools.R
import com.dima.nettools.core.result.LineEvent
import com.dima.nettools.core.result.Stat
import com.dima.nettools.core.result.Tone
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import java.net.Inet6Address
import java.net.InetAddress

data class TracerouteInput(
    val host: String,
    val maxHops: Int = 30,
    val probesPerHop: Int = 3,
    val timeoutSeconds: Int = 2,
    val resolveNames: Boolean = true,
    val family: AddressFamily = AddressFamily.Auto,
)

/**
 * Traceroute built on the device's `ping` binary: one `ping -c 1 -t <ttl>` per probe.
 *
 * Apps can't read ICMP "Time to live exceeded" errors from an unprivileged socket, but the system
 * ping can. Times for intermediate hops are measured around the ping process (minus a calibrated
 * process start-up overhead) and are marked "~"; times from the destination come from ping itself.
 */
object TracerouteEngine {

    private data class Probe(val from: String?, val rttMs: Double?, val approximate: Boolean, val reached: Boolean, val annotation: String?)

    suspend fun run(input: TracerouteInput, emit: (LineEvent) -> Unit) = coroutineScope {
        val target = ResolveTarget.resolve(input.host, input.family)
        val v6 = target is Inet6Address
        val bin = SystemPing.binary(v6)
        if (bin == null) {
            emit(LineEvent.Err("No ${if (v6) "ping6" else "ping"} binary found on this device; traceroute is unavailable."))
            return@coroutineScope
        }
        val targetIp = target.hostAddress ?: input.host
        emit(LineEvent.Info("traceroute to ${input.host} ($targetIp), ${input.maxHops} hops max"))

        val overheadMs = calibrate(bin, v6)
        val names = mutableMapOf<String, String?>()

        for (ttl in 1..input.maxHops) {
            val probes = (1..input.probesPerHop).map {
                async { probe(bin, ttl, targetIp, input.timeoutSeconds, overheadMs) }
            }.awaitAll()

            val sources = probes.mapNotNull { it.from }.distinct()
            if (input.resolveNames) {
                sources.filter { it !in names }.map { ip -> async { ip to reverseLookup(ip) } }
                    .awaitAll().forEach { (ip, name) -> names[ip] = name }
            }
            val who = if (sources.isEmpty()) "*" else sources.joinToString(" / ") { ip ->
                names[ip]?.let { "$it ($ip)" } ?: ip
            }
            val times = probes.joinToString("  ") { p ->
                when {
                    p.rttMs == null && p.annotation == null -> "*"
                    p.rttMs == null -> p.annotation!!
                    else -> (if (p.approximate) "~" else "") + fmt("%.1f ms", p.rttMs) + (p.annotation?.let { " $it" } ?: "")
                }
            }
            val line = fmt("%2d  %s  %s", ttl, who, times)
            emit(if (sources.isEmpty()) LineEvent.Warn(line) else LineEvent.Output(line))

            val reached = probes.any { it.reached }
            val bestRtt = probes.filter { it.reached }.mapNotNull { it.rttMs }.minOrNull()
            emit(
                LineEvent.Summary(
                    listOf(
                        Stat(ttl.toString(), R.string.stat_hops),
                        Stat(
                            if (reached) "✓" else "…",
                            if (reached) R.string.stat_reached else R.string.stat_destination,
                            if (reached) Tone.Good else Tone.Neutral,
                        ),
                        Stat(bestRtt?.let { fmt("%.1f ms", it) } ?: "–", R.string.stat_time),
                    )
                )
            )
            if (reached) {
                emit(LineEvent.Info(""))
                emit(LineEvent.Info("~ = approximate (measured around the system ping); destination times are exact"))
                emit(LineEvent.Done("reached $targetIp in $ttl hops"))
                return@coroutineScope
            }
            if (probes.isNotEmpty() && probes.all { it.annotation != null }) {
                emit(LineEvent.Warn("stopped: destination unreachable"))
                emit(LineEvent.Done())
                return@coroutineScope
            }
        }
        emit(LineEvent.Summary(listOf(Stat(input.maxHops.toString(), R.string.stat_hops), Stat("✗", R.string.stat_not_reached, Tone.Bad))))
        emit(LineEvent.Warn("max hops (${input.maxHops}) reached without a reply from the destination"))
    }

    private suspend fun probe(bin: String, ttl: Int, ip: String, timeoutSeconds: Int, overheadMs: Double): Probe {
        val started = System.nanoTime()
        var result: Probe? = null
        SystemPing.run(listOf(bin, "-n", "-c", "1", "-t", ttl.toString(), "-W", timeoutSeconds.toString(), ip)) { line, at ->
            if (result == null) when (val event = PingOutputParser.parse(line)) {
                is PingOutputParser.Event.Reply ->
                    result = Probe(event.from, event.rttMs, approximate = false, reached = true, annotation = null)
                is PingOutputParser.Event.IcmpError -> {
                    val measured = ((at - started) / 1_000_000.0 - overheadMs).coerceAtLeast(0.0)
                    result = Probe(event.from, measured, approximate = true, reached = false, annotation = event.annotation)
                }
                null -> Unit
            }
        }
        return result ?: Probe(null, null, approximate = false, reached = false, annotation = null)
    }

    /** Process start-up cost of the ping binary, measured against loopback. */
    private suspend fun calibrate(bin: String, v6: Boolean): Double {
        val loopback = if (v6) "::1" else "127.0.0.1"
        var best = Double.MAX_VALUE
        repeat(2) {
            val started = System.nanoTime()
            SystemPing.run(listOf(bin, "-n", "-c", "1", "-W", "1", loopback)) { line, at ->
                PingOutputParser.replyRtt(line)?.let { rtt ->
                    best = minOf(best, (at - started) / 1_000_000.0 - rtt)
                }
            }
        }
        return if (best == Double.MAX_VALUE) 0.0 else best.coerceAtLeast(0.0)
    }

    /**
     * Reverse DNS with a hard 1.5 s budget. The resolver call is blocking and cannot be
     * interrupted, so it runs detached: a structured child would keep the hop waiting for the
     * full resolver timeout even after [withTimeoutOrNull] gave up — neither
     * `coroutineScope { async; withTimeoutOrNull(await) }` nor `withTimeoutOrNull { withContext
     * { blocking } }` returns early while a blocking block runs (verified empirically). An
     * abandoned lookup finishes on its own and its result is discarded.
     */
    @OptIn(DelicateCoroutinesApi::class)
    private suspend fun reverseLookup(ip: String): String? = withTimeoutOrNull(1500) {
        GlobalScope.async(Dispatchers.IO) {
            runCatching { InetAddress.getByName(ip).canonicalHostName }.getOrNull()?.takeIf { it != ip }
        }.await()
    }
}
