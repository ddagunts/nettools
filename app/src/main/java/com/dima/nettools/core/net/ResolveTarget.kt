package com.dima.nettools.core.net

import com.dima.nettools.core.AddressFamily
import java.net.InetAddress
import java.net.UnknownHostException

object ResolveTarget {
    /**
     * Resolve a hostname or literal address to a single address of the requested family.
     * For [AddressFamily.Auto] the first address the system returns wins (RFC 6724 ordering).
     * Accepts bracketed IPv6 literals ("[2001:db8::1]").
     */
    suspend fun resolve(host: String, family: AddressFamily): InetAddress {
        val clean = host.trim().removePrefix("[").removeSuffix("]")
        require(clean.isNotEmpty()) { "empty host" }
        val all = interruptibleIo(onCancel = {}) { InetAddress.getAllByName(clean).toList() }
        return family.filter(all).firstOrNull()
            ?: throw UnknownHostException("no ${family.label} address for $clean")
    }
}
