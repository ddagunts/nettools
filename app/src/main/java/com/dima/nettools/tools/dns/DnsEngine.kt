package com.dima.nettools.tools.dns

import com.dima.nettools.core.result.LineEvent
import org.xbill.DNS.DClass
import org.xbill.DNS.Lookup
import org.xbill.DNS.Name
import org.xbill.DNS.Record
import org.xbill.DNS.ReverseMap
import org.xbill.DNS.SimpleResolver
import org.xbill.DNS.Type

object DnsEngine {

    private val typeMap = linkedMapOf(
        "A" to Type.A,
        "AAAA" to Type.AAAA,
        "CNAME" to Type.CNAME,
        "MX" to Type.MX,
        "TXT" to Type.TXT,
        "NS" to Type.NS,
        "SOA" to Type.SOA,
        "PTR" to Type.PTR,
        "SRV" to Type.SRV,
        "CAA" to Type.CAA,
        "ANY" to Type.ANY,
    )

    val supportedTypes: List<String> get() = typeMap.keys.toList()

    suspend fun query(
        host: String,
        type: String,
        resolver: String,
        emit: (LineEvent) -> Unit,
    ) {
        val dnsType = typeMap[type] ?: Type.A
        val target = if (dnsType == Type.PTR) {
            // Allow PTR-by-ip-literal: convert "1.2.3.4" to "4.3.2.1.in-addr.arpa"
            runCatching { ReverseMap.fromAddress(host).toString(false) }.getOrNull()
                ?: host
        } else host

        val lookup = Lookup(Name.fromString(ensureAbsolute(target)), dnsType, DClass.IN)
        if (resolver.isNotBlank()) {
            lookup.setResolver(SimpleResolver(resolver))
        }

        emit(LineEvent.Info("; <<>> NetTools DNS <<>> $type $target ${if (resolver.isNotBlank()) "@$resolver" else ""}"))
        val started = System.nanoTime()
        val records: Array<Record>? = lookup.run()
        val elapsedMs = (System.nanoTime() - started) / 1_000_000.0

        when (lookup.result) {
            Lookup.SUCCESSFUL -> {
                emit(LineEvent.Info(";; ANSWER SECTION:"))
                records?.forEach { emit(LineEvent.Output(it.toString())) }
            }
            Lookup.HOST_NOT_FOUND -> emit(LineEvent.Warn(";; NXDOMAIN: $target"))
            Lookup.TYPE_NOT_FOUND -> emit(LineEvent.Warn(";; NODATA: no $type records for $target"))
            Lookup.TRY_AGAIN -> emit(LineEvent.Err(";; SERVFAIL: ${lookup.errorString}"))
            Lookup.UNRECOVERABLE -> emit(LineEvent.Err(";; UNRECOVERABLE: ${lookup.errorString}"))
            else -> emit(LineEvent.Err(";; ${lookup.errorString}"))
        }

        emit(LineEvent.Info(";; Query time: ${"%.1f".format(elapsedMs)} ms"))
        if (resolver.isNotBlank()) emit(LineEvent.Info(";; SERVER: $resolver#53"))
        emit(LineEvent.Done("done"))
    }

    private fun ensureAbsolute(name: String): String =
        if (name.endsWith(".")) name else "$name."
}
