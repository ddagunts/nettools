package com.dima.nettools.tools.dns

import com.dima.nettools.core.fmt
import com.dima.nettools.core.net.interruptibleIo
import com.dima.nettools.R
import com.dima.nettools.core.result.LineEvent
import com.dima.nettools.core.result.Stat
import com.dima.nettools.core.result.Tone
import kotlinx.coroutines.future.await
import okhttp3.Call
import okhttp3.Connection
import okhttp3.EventListener
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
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
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.time.Duration
import java.util.concurrent.TimeUnit

data class DnsInput(
    val name: String,
    val type: String,
    /**
     * "1.1.1.1", "1.1.1.1:5353", "[2606:4700::1111]:53", "dns.google"; an https:// URL for DNS over
     * HTTPS; blank = system servers.
     */
    val server: String,
    val tcp: Boolean = false,
    /** dig +short: only the answer data, one record per line. */
    val short: Boolean = true,
    val timeoutMs: Long = 5000,
)

/**
 * dig-style DNS queries with dnsjava. Each query goes straight to one server with no cache, so
 * what you see is what that server answered right now. Plain DNS goes over UDP or TCP; an https://
 * resolver is queried with DNS over HTTPS (RFC 8484, wire format POST).
 */
object DnsEngine {

    private val typeMap = linkedMapOf(
        "A" to Type.A, "AAAA" to Type.AAAA, "CNAME" to Type.CNAME, "MX" to Type.MX,
        "TXT" to Type.TXT, "NS" to Type.NS, "SOA" to Type.SOA, "PTR" to Type.PTR,
        "SRV" to Type.SRV, "CAA" to Type.CAA, "HTTPS" to Type.HTTPS, "DS" to Type.DS,
        "DNSKEY" to Type.DNSKEY, "ANY" to Type.ANY,
    )

    val supportedTypes: List<String> get() = typeMap.keys.toList()

    private const val DNS_MESSAGE = "application/dns-message"
    private val dnsMessageType = DNS_MESSAGE.toMediaType()

    /** Shared so repeated DoH queries reuse the TLS connection, as a real DoH client would. */
    private val dohClient by lazy { OkHttpClient() }

    /** True when [server] names a DNS-over-HTTPS endpoint rather than a plain DNS server. */
    fun isDoh(server: String): Boolean = server.trim().startsWith("https://", ignoreCase = true)

    suspend fun query(
        input: DnsInput,
        systemServers: () -> List<InetAddress>,
        emit: (LineEvent) -> Unit,
        httpClient: OkHttpClient = dohClient,
    ) {
        val qtype = typeMap[input.type] ?: Type.A
        val qname = queryName(input.name.trim(), qtype)
        val query = Message.newQuery(Record.newRecord(qname, qtype, DClass.IN))
        val doh = isDoh(input.server)

        val exchange: suspend () -> Answer
        val target: String
        if (doh) {
            val url = input.server.trim().toHttpUrlOrNull()
                ?: throw IllegalArgumentException("bad DNS-over-HTTPS URL")
            target = url.toString()
            exchange = { dohExchange(httpClient, url, query, input.timeoutMs) }
        } else {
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
            target = "${server.address.hostAddress}#${server.port}"
            exchange = { Answer(resolver.sendAsync(query).await(), "$target (${if (input.tcp) "TCP" else "UDP"})") }
        }

        if (!input.short) {
            val transport = when {
                doh -> " +https"
                input.tcp -> " +tcp"
                else -> ""
            }
            emit(LineEvent.Info("; <<>> NetTools DNS <<>> ${input.type} $qname @$target$transport"))
        }
        val started = System.nanoTime()
        val (response, serverLine) = exchange()
        val elapsedMs = (System.nanoTime() - started) / 1_000_000.0

        (if (input.short) formatShort(response) else format(response)).forEach(emit)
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
        if (!input.short) {
            emit(LineEvent.Info(""))
            emit(LineEvent.Info(fmt(";; Query time: %.1f ms", elapsedMs)))
            emit(LineEvent.Info(";; SERVER: $serverLine"))
        }
        emit(LineEvent.Done(Rcode.string(response.rcode)))
    }

    internal data class Answer(val message: Message, val serverLine: String)

    /**
     * One RFC 8484 exchange: the wire-format query POSTed as application/dns-message. The message ID
     * is 0, as the RFC recommends, since HTTP already pairs request and response.
     */
    internal suspend fun dohExchange(client: OkHttpClient, url: HttpUrl, query: Message, timeoutMs: Long): Answer {
        query.header.setID(0)
        var peer: InetSocketAddress? = null
        val call = client.newBuilder()
            .callTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .eventListener(object : EventListener() {
                override fun connectionAcquired(call: Call, connection: Connection) {
                    peer = connection.route().socketAddress
                }
            })
            .build()
            .newCall(
                Request.Builder()
                    .url(url)
                    .header("Accept", DNS_MESSAGE)
                    .post(query.toWire().toRequestBody(dnsMessageType))
                    .build()
            )
        return interruptibleIo(onCancel = { call.cancel() }) {
            call.execute().use { response ->
                if (!response.isSuccessful) throw IOException("DoH server answered HTTP ${response.code}")
                val contentType = response.body.contentType()?.let { "${it.type}/${it.subtype}" }
                if (contentType != DNS_MESSAGE) {
                    throw IOException("DoH server sent ${contentType ?: "no content type"}, not $DNS_MESSAGE")
                }
                val source = response.body.source()
                if (source.request(MAX_DNS_MESSAGE + 1L)) throw IOException("DoH answer larger than a DNS message")
                val message = Message(source.readByteArray())
                val via = listOfNotNull(peer?.address?.hostAddress, "HTTPS", response.protocol.toString().uppercase())
                Answer(message, "$url (${via.joinToString(", ")})")
            }
        }
    }

    private const val MAX_DNS_MESSAGE = 65_535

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

    /**
     * dig +short: each answer's data on its own line. When there is no answer, one line saying why,
     * so an empty result never looks like nothing happened.
     */
    fun formatShort(msg: Message): List<LineEvent> = buildList {
        if (msg.header.getFlag(Flags.TC.toInt())) add(LineEvent.Warn(";; truncated answer; try TCP"))
        val answer = msg.getSection(Section.ANSWER)
        if (answer.isNotEmpty()) {
            answer.forEach { add(LineEvent.Output(it.rdataToString())) }
            return@buildList
        }
        add(
            when (msg.rcode) {
                Rcode.NOERROR -> LineEvent.Warn(";; NODATA: no records of this type")
                Rcode.NXDOMAIN -> LineEvent.Warn(";; NXDOMAIN: no such name")
                else -> LineEvent.Err(";; status: ${Rcode.string(msg.rcode)}")
            }
        )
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
