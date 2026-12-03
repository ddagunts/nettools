package com.dima.nettools.tools.port

import com.dima.nettools.core.AddressFamily
import com.dima.nettools.core.fmt
import com.dima.nettools.core.net.ResolveTarget
import com.dima.nettools.core.net.interruptibleIo
import com.dima.nettools.R
import com.dima.nettools.core.result.LineEvent
import com.dima.nettools.core.result.Stat
import com.dima.nettools.core.result.Tone
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NoRouteToHostException
import java.net.Socket
import java.net.SocketTimeoutException

data class PortInput(
    val host: String,
    val ports: List<Int>,
    val timeoutMs: Int = 2_500,
    val family: AddressFamily = AddressFamily.Auto,
    val concurrency: Int = 32,
)

enum class PortState(val label: String) { Open("open"), Closed("closed"), Filtered("filtered"), Unreachable("unreachable"), Error("error") }

object PortEngine {

    /** Above this many ports, only open ports are listed individually. */
    private const val LIST_ALL_LIMIT = 32

    suspend fun run(input: PortInput, emit: (LineEvent) -> Unit) = coroutineScope {
        val target = ResolveTarget.resolve(input.host, input.family)
        val listAll = input.ports.size <= LIST_ALL_LIMIT
        emit(LineEvent.Info("probing ${input.host} (${target.hostAddress}) · ${input.ports.size} TCP port(s)"))
        if (!listAll) emit(LineEvent.Info("listing open ports only; totals at the end"))

        val gate = Semaphore(input.concurrency)
        val results = input.ports.map { port ->
            async {
                gate.withPermit {
                    val (state, ms, detail) = probe(target, port, input.timeoutMs)
                    if (listAll || state == PortState.Open) emit(line(port, state, ms, detail))
                    port to state
                }
            }
        }.awaitAll()

        val byState = results.groupBy({ it.second }, { it.first })
        emit(LineEvent.Info(""))
        val open = byState[PortState.Open].orEmpty().sorted()
        emit(LineEvent.Info("open: ${if (open.isEmpty()) "none" else compactRanges(open)}"))
        emit(
            LineEvent.Info(
                PortState.entries.filter { byState[it] != null }
                    .joinToString(", ") { "${byState.getValue(it).size} ${it.label}" }
            )
        )
        val openCount = open.size
        emit(
            LineEvent.Summary(
                listOf(
                    Stat(openCount.toString(), R.string.stat_open, if (openCount > 0) Tone.Good else Tone.Neutral),
                    Stat(byState[PortState.Closed].orEmpty().size.toString(), R.string.stat_closed),
                    Stat((byState[PortState.Filtered].orEmpty().size + byState[PortState.Unreachable].orEmpty().size).toString(), R.string.stat_filtered),
                )
            )
        )
        emit(LineEvent.Done("done"))
    }

    private fun line(port: Int, state: PortState, ms: Long, detail: String?): LineEvent {
        val text = fmt("%5d/tcp  %-11s %s", port, state.label, detail ?: "$ms ms")
        return when (state) {
            PortState.Open -> LineEvent.Output(text)
            PortState.Closed, PortState.Filtered, PortState.Unreachable -> LineEvent.Warn(text)
            PortState.Error -> LineEvent.Err(text)
        }
    }

    private suspend fun probe(target: InetAddress, port: Int, timeoutMs: Int): Triple<PortState, Long, String?> {
        val socket = Socket()
        val start = System.nanoTime()
        val (state, detail) = try {
            interruptibleIo(onCancel = { socket.close() }) {
                socket.use { it.connect(InetSocketAddress(target, port), timeoutMs) }
            }
            PortState.Open to null
        } catch (e: SocketTimeoutException) {
            PortState.Filtered to null
        } catch (e: NoRouteToHostException) {
            PortState.Unreachable to null
        } catch (e: java.io.IOException) {
            classify(e.message)
        }
        return Triple(state, (System.nanoTime() - start) / 1_000_000, detail)
    }

    /** Android reports most connect failures as ConnectException with the errno in the message. */
    fun classify(message: String?): Pair<PortState, String?> {
        val m = message.orEmpty()
        return when {
            "ECONNREFUSED" in m -> PortState.Closed to null
            "EHOSTUNREACH" in m || "ENETUNREACH" in m -> PortState.Unreachable to null
            "ETIMEDOUT" in m -> PortState.Filtered to null
            else -> PortState.Error to m.ifEmpty { "unknown error" }
        }
    }

    /** [22, 80, 81, 82, 443] → "22, 80-82, 443". */
    fun compactRanges(sorted: List<Int>): String {
        if (sorted.isEmpty()) return ""
        val out = mutableListOf<String>()
        var start = sorted.first()
        var prev = start
        for (p in sorted.drop(1) + Int.MIN_VALUE) {
            if (p == prev + 1) {
                prev = p
                continue
            }
            out += if (start == prev) "$start" else "$start-$prev"
            start = p
            prev = p
        }
        return out.joinToString(", ")
    }
}

object PortParser {
    const val MAX_PORTS = 1024

    /** Parses "22,80,443,8000-8010" into a sorted, de-duplicated list (at most [MAX_PORTS]). */
    fun parse(spec: String): List<Int> {
        val out = sortedSetOf<Int>()
        spec.split(',', ' ', ';').map { it.trim() }.filter { it.isNotEmpty() }.forEach { token ->
            if ('-' in token) {
                val a = token.substringBefore('-').trim().toIntOrNull()
                val b = token.substringAfter('-').trim().toIntOrNull()
                if (a != null && b != null && a in 1..65535 && b in 1..65535 && a <= b) {
                    for (p in a..b) {
                        if (out.size >= MAX_PORTS) break
                        out += p
                    }
                }
            } else {
                token.toIntOrNull()?.takeIf { it in 1..65535 }?.let { out += it }
            }
        }
        return out.take(MAX_PORTS)
    }
}
