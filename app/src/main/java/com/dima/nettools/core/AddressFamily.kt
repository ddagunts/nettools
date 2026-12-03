package com.dima.nettools.core

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

enum class AddressFamily(val label: String) {
    Auto("Auto"),
    V4("IPv4"),
    V6("IPv6");

    fun matches(address: InetAddress): Boolean = when (this) {
        Auto -> true
        V4 -> address is Inet4Address
        V6 -> address is Inet6Address
    }

    fun filter(addresses: List<InetAddress>): List<InetAddress> =
        addresses.filter { matches(it) }

    companion object {
        fun parse(name: String): AddressFamily? = entries.firstOrNull { it.name == name }
    }
}
