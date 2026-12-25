package com.dima.nettools.tools.whois

import com.dima.nettools.core.net.NetTargets
import com.dima.nettools.core.net.interruptibleIo
import com.dima.nettools.core.result.LineEvent
import java.io.ByteArrayOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets

data class WhoisInput(
    val query: String,
    val server: String = DEFAULT_SERVER,
    val followReferrals: Boolean = true,
    val useRdap: Boolean = true,
    val maxReferrals: Int = 3,
    val includeAsn: Boolean = true,
    val timeoutMs: Int = 10_000,
) {
    companion object {
        const val DEFAULT_SERVER = "whois.iana.org"
    }
}

/**
 * Domains go to RDAP first (most gTLD registrars no longer run port-43 whois since ICANN dropped the
 * requirement in January 2025). IPs and ASNs use classic whois: IANA → RIR, plus Team Cymru for
 * the origin ASN of an IP.
 */
object WhoisEngine {

    data class Referral(val host: String, val port: Int = 43)

    enum class Kind { Ip, Asn, Domain }

    private const val MAX_RESPONSE_BYTES = 512 * 1024

    suspend fun run(input: WhoisInput, emit: (LineEvent) -> Unit) {
        val query = input.query.trim()
        val kind = classify(query)

        if (kind == Kind.Domain && input.useRdap) {
            when (RdapClient.lookupDomain(query, emit)) {
                RdapClient.Outcome.Done -> {
                    emit(LineEvent.Done())
                    return
                }
                RdapClient.Outcome.NoService ->
                    emit(LineEvent.Info("No RDAP service for this TLD; falling back to whois."))
                RdapClient.Outcome.Failed ->
                    emit(LineEvent.Info("RDAP lookup failed; falling back to whois."))
            }
            emit(LineEvent.Info(""))
        }

        var referral = Referral(input.server.trim().ifEmpty { WhoisInput.DEFAULT_SERVER })
        val visited = mutableSetOf<String>()
        var hops = 0
        while (visited.add(referral.host.lowercase())) {
            emit(LineEvent.Info("--- ${if (hops == 0) "whois" else "referral"}: $query @ ${referral.host}${if (referral.port != 43) ":${referral.port}" else ""} ---"))
            val body = query(referral, query, input.timeoutMs)
            body.lineSequence().forEach { emit(LineEvent.Output(it)) }

            if (!input.followReferrals || hops >= input.maxReferrals) break
            val next = extractReferral(body, current = referral.host) ?: break
            emit(LineEvent.Info("→ referral to ${next.host}"))
            referral = next
            hops++
        }

        if (input.includeAsn && kind == Kind.Ip) {
            emit(LineEvent.Info(""))
            emit(LineEvent.Info("--- origin ASN: $query @ whois.cymru.com ---"))
            query(Referral("whois.cymru.com"), " -v $query", input.timeoutMs)
                .lineSequence().forEach { emit(LineEvent.Output(it)) }
        }
        emit(LineEvent.Done())
    }

    private suspend fun query(server: Referral, q: String, timeoutMs: Int): String {
        val socket = Socket()
        return interruptibleIo(onCancel = { socket.close() }) {
            socket.use { s ->
                s.connect(InetSocketAddress(server.host, server.port), timeoutMs)
                s.soTimeout = timeoutMs
                s.getOutputStream().apply {
                    write("$q\r\n".toByteArray(StandardCharsets.UTF_8))
                    flush()
                }
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                val input = s.getInputStream()
                var truncated = false
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    if (out.size() + n > MAX_RESPONSE_BYTES) {
                        out.write(buf, 0, MAX_RESPONSE_BYTES - out.size())
                        truncated = true
                        break
                    }
                    out.write(buf, 0, n)
                }
                out.toString(StandardCharsets.UTF_8.name()) + if (truncated) "\n… (response truncated at 512 KB)" else ""
            }
        }
    }

    private val referralKeys = listOf("refer", "whois", "ReferralServer", "Registrar WHOIS Server", "whois server")

    /** Finds the next whois server in a response, or null. Ignores self-referrals. */
    fun extractReferral(body: String, current: String = ""): Referral? {
        for (line in body.lineSequence()) {
            val trimmed = line.trim()
            val key = referralKeys.firstOrNull { trimmed.startsWith("$it:", ignoreCase = true) } ?: continue
            val value = trimmed.substring(key.length + 1).trim()
            if (value.isEmpty()) continue
            val referral = parseReferral(value) ?: continue
            if (referral.host.equals(current, ignoreCase = true)) continue
            return referral
        }
        return null
    }

    /** "whois.ripe.net", "whois://whois.ripe.net", "rwhois://rwhois.example.net:4321/" → host + port. */
    fun parseReferral(value: String): Referral? {
        val scheme = value.substringBefore("://", missingDelimiterValue = "").lowercase()
        if (scheme == "http" || scheme == "https") return null
        val rest = value.substringAfter("://").substringBefore('/').trim()
        if (rest.isEmpty() || rest.contains(' ')) return null
        val host = rest.substringBefore(':')
        val port = rest.substringAfter(':', "").toIntOrNull() ?: 43
        return Referral(host, port)
    }

    fun classify(q: String): Kind {
        // The shape regexes accept near-misses ("999.1.1.1", "1:2"); validate the literal too,
        // so anything that isn't a real IP goes down the domain path instead.
        val base = q.substringBefore('/')
        return when {
            Regex("""^(AS)?\d{1,10}$""", RegexOption.IGNORE_CASE).matches(q) -> Kind.Asn
            Regex("""^\d{1,3}(\.\d{1,3}){3}(/\d{1,2})?$""").matches(q) && NetTargets.isIpv4(base) -> Kind.Ip
            q.contains(':') && Regex("""^[0-9a-fA-F:.]+(/\d{1,3})?$""").matches(q) && NetTargets.isIpv6(base) -> Kind.Ip
            else -> Kind.Domain
        }
    }
}
