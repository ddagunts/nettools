package com.dima.nettools.tools.dns

import com.dima.nettools.core.fmt
import com.dima.nettools.core.net.interruptibleIo
import com.dima.nettools.R
import com.dima.nettools.core.result.LineEvent
import com.dima.nettools.core.result.Stat
import com.dima.nettools.core.result.Tone
import kotlinx.coroutines.future.await
import org.xbill.DNS.DClass
import org.xbill.DNS.Flags
import org.xbill.DNS.Message
import org.xbill.DNS.Name
import org.xbill.DNS.Opcode
import org.xbill.DNS.Rcode
import org.xbill.DNS.Record
import org.xbill.DNS.ReverseMap
import org.xbill.DNS.Section
import org.xbill.DNS.SimpleResolver
import org.xbill.DNS.Type
import java.net.InetAddress
import java.net.InetSocketAddress
import java.time.Duration

data class DnsInput(
    val name: String,
    val type: String,
    /** "1.1.1.1", "1.1.1.1:5353", "[2606:4700::1111]:53", "dns.google"; blank = system servers. */
    val server: String,
    val tcp: Boolean = false,
    val timeoutMs: Long = 5000,
)

/**
 * dig-style DNS queries with dnsjava. Each query goes straight to one server with no cache, so
 * what you see is what that server answered right now.
 */
object DnsEngine {

    private val typeMap = linkedMapOf(
        "A" to Type.A, "AAAA" to Type.AAAA, "CNAME" to Type.CNAME, "MX" to Type.MX,
        "TXT" to Type.TXT, "NS" to Type.NS, "SOA" to Type.SOA, "PTR" to Type.PTR,
        "SRV" to Type.SRV, "CAA" to Type.CAA, "HTTPS" to Type.HTTPS, "DS" to Type.DS,
        "DNSKEY" to Type.DNSKEY, "ANY" to Type.ANY,
    )

    val supportedTypes: List<String> get() = typeMap.keys.toList()

    suspend fun query(input: DnsInput, systemServers: () -> List<InetAddress>, emit: (LineEvent) -> Unit) {
        val qtype = typeMap[input.type] ?: Type.A
        val qname = queryName(input.name.trim(), qtype)

        val server: InetSocketAddress = if (input.server.isBlank()) {
            val sys = systemServers().firstOrNull()
                ?: throw IllegalStateException("the active network reports no DNS servers; enter a resolver")
            InetSocketAddress(sys, 53)
        } else {
            val (host, port) = parseServer(input.server)
            val addr = interruptibleIo(onCancel = {}) { InetAddress.getByName(host) }
            InetSocketAddress(addr, port)
        }

        val resolver = SimpleResolver(server).apply {
            setTimeout(Duration.ofMillis(input.timeoutMs))
            setTCP(input.tcp)
        }
        val query = Message.newQuery(Record.newRecord(qname, qtype, DClass.IN))
        val serverLabel = "${server.address.hostAddress}#${server.port}"

        emit(LineEvent.Info("; <<>> NetTools DNS <<>> ${input.type} $qname @$serverLabel${if (input.tcp) " +tcp" else ""}"))
        val started = System.nanoTime()
        val response = resolver.sendAsync(query).await()
        val elapsedMs = (System.nanoTime() - started) / 1_000_000.0

        format(response).forEach(emit)
        val tone = when (response.rcode) {
            Rcode.NOERROR -> if (response.getSection(Section.ANSWER).isEmpty()) Tone.Warn else Tone.Good
            Rcode.NXDOMAIN -> Tone.Warn
            else -> Tone.Bad
        }
        emit(
            LineEvent.Summary(
                listOf(
                    Stat(Rcode.string(response.rcode), R.string.stat_status, tone),
                    Stat(response.getSection(Section.ANSWER).size.toString(), R.string.stat_answers),
                    Stat(fmt("%.0f ms", elapsedMs), R.string.stat_time),
                )
            )
        )
        emit(LineEvent.Info(""))
        emit(LineEvent.Info(fmt(";; Query time: %.1f ms", elapsedMs)))
        emit(LineEvent.Info(";; SERVER: $serverLabel (${if (input.tcp) "TCP" else "UDP"})"))
        emit(LineEvent.Done(Rcode.string(response.rcode)))
    }

    /** PTR queries accept a plain IP literal and turn it into the reverse name. */
    fun queryName(name: String, qtype: Int): Name {
        require(name.isNotEmpty()) { "empty name" }
        if (qtype == Type.PTR) {
            val reverse = runCatching { ReverseMap.fromAddress(name) }.getOrNull()
            if (reverse != null) return reverse
        }
        return Name.fromString(if (name.endsWith(".")) name else "$name.")
    }

    /** Splits "host", "host:port", "[v6]:port" or a bare IPv6 literal into host and port. */
    fun parseServer(spec: String): Pair<String, Int> {
        val s = spec.trim()
        if (s.startsWith("[")) {
            val end = s.indexOf(']')
            require(end > 0) { "unterminated [ in resolver" }
            val port = s.substring(end + 1).removePrefix(":").toIntOrNull() ?: 53
            return s.substring(1, end) to port
        }
        val colons = s.count { it == ':' }
        if (colons == 1) {
            val port = s.substringAfter(':').toIntOrNull()
            require(port != null && port in 1..65535) { "bad resolver port" }
            return s.substringBefore(':') to port
        }
        return s to 53 // hostname, IPv4, or bare IPv6
    }

    fun format(msg: Message): List<LineEvent> = buildList {
        val h = msg.header
        val rcode = msg.rcode
        val status = Rcode.string(rcode)
        val headerLine = ";; ->>HEADER<<- opcode: ${Opcode.string(h.opcode)}, status: $status, id: ${h.id}"
        add(
            when (rcode) {
                Rcode.NOERROR -> LineEvent.Info(headerLine)
                Rcode.NXDOMAIN -> LineEvent.Warn(headerLine)
                else -> LineEvent.Err(headerLine)
            }
        )
        val flags = listOf(Flags.QR, Flags.AA, Flags.TC, Flags.RD, Flags.RA, Flags.AD, Flags.CD).map { it.toInt() }
            .filter { h.getFlag(it) }
            .joinToString(" ") { Flags.string(it).lowercase() }
        add(
            LineEvent.Info(
                ";; flags: $flags; QUERY: ${h.getCount(Section.QUESTION)}, ANSWER: ${h.getCount(Section.ANSWER)}, " +
                    "AUTHORITY: ${h.getCount(Section.AUTHORITY)}, ADDITIONAL: ${h.getCount(Section.ADDITIONAL)}"
            )
        )
        if (h.getFlag(Flags.TC.toInt())) add(LineEvent.Warn(";; truncated answer; try TCP"))

        val answer = msg.getSection(Section.ANSWER)
        if (rcode == Rcode.NOERROR && answer.isEmpty()) {
            add(LineEvent.Warn(";; NODATA: no records of this type"))
        }
        section(";; ANSWER SECTION:", answer)
        section(";; AUTHORITY SECTION:", msg.getSection(Section.AUTHORITY))
        section(";; ADDITIONAL SECTION:", msg.getSection(Section.ADDITIONAL).filter { it.type != Type.OPT })
    }

    private fun MutableList<LineEvent>.section(title: String, records: List<Record>) {
        if (records.isEmpty()) return
        add(LineEvent.Info(""))
        add(LineEvent.Info(title))
        records.forEach { add(LineEvent.Output(it.toString())) }
    }
}
