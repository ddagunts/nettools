package com.dima.nettools.core.net

import com.dima.nettools.core.AddressFamily
import okhttp3.Dns
import java.net.InetAddress

class FamilyDns(private val family: AddressFamily) : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        val all = Dns.SYSTEM.lookup(hostname)
        val filtered = family.filter(all)
        return filtered.ifEmpty {
            if (family == AddressFamily.Auto) all else throw java.net.UnknownHostException(
                "No ${family.label} addresses for $hostname"
            )
        }
    }
}
