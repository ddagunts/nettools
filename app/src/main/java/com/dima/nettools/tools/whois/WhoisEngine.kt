package com.dima.nettools.tools.whois

import com.dima.nettools.core.result.LineEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.Socket
import java.nio.charset.StandardCharsets

data class WhoisInput(
    val query: String,
    val server: String = "whois.iana.org",
    val followReferrals: Boolean = true,
    val maxReferrals: Int = 3,
    val includeAsn: Boolean = true,
    val timeoutMs: Int = 10_000,
)

object WhoisEngine {

    private val referralPrefixes = listOf("refer:", "whois:", "ReferralServer:")

    suspend fun run(input: WhoisInput, emit: (LineEvent) -> Unit) = withContext(Dispatchers.IO) {
        val visited = mutableSetOf<String>()
        var server = input.server
        var query = input.query.trim()
        var hops = 0

        while (true) {
            if (server in visited) break
            visited += server
            emit(LineEvent.Info("--- ${if (hops == 0) "whois" else "referral"}: $query @ $server ---"))
            val body = query(server, query, input.timeoutMs)
            body.lineSequence().forEach { emit(LineEvent.Output(it)) }

            if (!input.followReferrals || hops >= input.maxReferrals) break
            val referral = extractReferral(body) ?: break
            emit(LineEvent.Info("→ referral to $referral"))
            server = referral
            hops++
        }

        if (input.includeAsn && isIpLiteral(input.query)) {
            emit(LineEvent.Info("--- asn: ${input.query} @ whois.cymru.com ---"))
            val asn = query("whois.cymru.com", " -v ${input.query}", input.timeoutMs)
            asn.lineSequence().forEach { emit(LineEvent.Output(it)) }
        }

        emit(LineEvent.Done("done"))
    }

    private fun query(server: String, q: String, timeoutMs: Int): String {
        Socket().use { socket ->
            socket.connect(java.net.InetSocketAddress(server, 43), timeoutMs)
            socket.soTimeout = timeoutMs
            OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8).use { out ->
                out.write(q)
                out.write("\r\n")
                out.flush()
                return BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8)).readText()
            }
        }
    }

    private fun extractReferral(body: String): String? {
        val line = body.lineSequence().firstOrNull { line ->
            referralPrefixes.any { prefix -> line.trimStart().startsWith(prefix, ignoreCase = true) }
        } ?: return null
        val value = line.substringAfter(':').trim()
        return value
            .removePrefix("rwhois://")
            .removePrefix("whois://")
            .substringBefore('/')
            .substringBefore(':')
            .ifBlank { null }
    }

    private fun isIpLiteral(s: String): Boolean {
        if (s.isBlank()) return false
        return try {
            val addr = InetAddress.getByName(s)
            addr is Inet4Address || addr is Inet6Address
        } catch (e: Exception) {
            false
        }
    }
}
