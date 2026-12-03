package com.dima.nettools.tools.port

import com.dima.nettools.core.AddressFamily
import com.dima.nettools.core.net.ResolveTarget
import com.dima.nettools.core.result.LineEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.ConnectException
import java.net.InetSocketAddress
import java.net.NoRouteToHostException
import java.net.Socket
import java.net.SocketTimeoutException

data class PortInput(
    val host: String,
    val ports: List<Int>,
    val timeoutMs: Int = 2_500,
    val family: AddressFamily = AddressFamily.Auto,
)

object PortEngine {

    suspend fun run(input: PortInput, emit: (LineEvent) -> Unit) = withContext(Dispatchers.IO) {
        val target = ResolveTarget.resolve(input.host, input.family)
        emit(LineEvent.Info("probing ${input.host} (${target.hostAddress}) · ${input.ports.size} port(s)"))
        for (port in input.ports) {
            val start = System.nanoTime()
            val state = try {
                Socket().use { s ->
                    s.connect(InetSocketAddress(target, port), input.timeoutMs)
                    "open"
                }
            } catch (e: SocketTimeoutException) {
                "filtered"
            } catch (e: ConnectException) {
                "closed"
            } catch (e: NoRouteToHostException) {
                "unreachable"
            } catch (e: Exception) {
                "error: ${e.message}"
            }
            val ms = (System.nanoTime() - start) / 1_000_000
            val event = when (state) {
                "open" -> LineEvent.Output("%5d/tcp  %-10s  %d ms".format(port, state, ms))
                "closed", "filtered" -> LineEvent.Warn("%5d/tcp  %-10s  %d ms".format(port, state, ms))
                else -> LineEvent.Err("%5d/tcp  %s".format(port, state))
            }
            emit(event)
        }
        emit(LineEvent.Done("done"))
    }
}

object PortParser {
    /**
     * Parses "22,80,443,8000-8010" into a flat list of ports. Caps at 1024 entries.
     */
    fun parse(spec: String): List<Int> {
        val out = mutableListOf<Int>()
        spec.split(',').map { it.trim() }.filter { it.isNotEmpty() }.forEach { token ->
            if ('-' in token) {
                val (a, b) = token.split('-', limit = 2).map { it.trim().toIntOrNull() ?: return@forEach }
                if (a in 1..65535 && b in 1..65535 && a <= b) out += (a..b)
            } else {
                token.toIntOrNull()?.takeIf { it in 1..65535 }?.let { out += it }
            }
        }
        return out.distinct().take(1024)
    }
}
