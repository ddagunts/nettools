package com.dima.nettools.core.net

import com.dima.nettools.core.AddressFamily
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

object ResolveTarget {
    /**
     * Resolve a hostname or literal address to a single InetAddress honoring the requested family.
     * Prefers IPv6 for Auto when both families are available? No — prefer the first entry the system
     * returns, which reflects Happy Eyeballs ordering set by the kernel.
     */
    fun resolve(host: String, family: AddressFamily): InetAddress {
        val addrs = InetAddress.getAllByName(host).toList()
        val filtered = when (family) {
            AddressFamily.Auto -> addrs
            AddressFamily.V4 -> addrs.filterIsInstance<Inet4Address>()
            AddressFamily.V6 -> addrs.filterIsInstance<Inet6Address>()
        }
        return filtered.firstOrNull()
            ?: throw java.net.UnknownHostException("No ${family.label} address for $host")
    }
}
