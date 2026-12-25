package com.dima.nettools.tools.netinfo

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.NetworkCapabilities
import android.net.RouteInfo
import android.os.Build
import com.dima.nettools.core.result.LineEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.NetworkInterface

object NetInfoEngine {

    suspend fun run(context: Context, emit: (LineEvent) -> Unit) = withContext(Dispatchers.IO) {
        dumpActive(context, emit)
        emit(LineEvent.Info(""))
        dumpInterfaces(emit)
        emit(LineEvent.Done())
    }

    private fun row(label: String, value: String) = LineEvent.Output(String.format(java.util.Locale.ROOT, "  %-12s %s", label, value))

    private fun dumpActive(context: Context, emit: (LineEvent) -> Unit) {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val active = cm?.activeNetwork
        if (cm == null || active == null) {
            emit(LineEvent.Warn("No active network"))
            return
        }
        emit(LineEvent.Info("Active network"))
        val caps = cm.getNetworkCapabilities(active)
        val link: LinkProperties? = cm.getLinkProperties(active)

        val transport = listOf(
            NetworkCapabilities.TRANSPORT_WIFI to "Wi-Fi",
            NetworkCapabilities.TRANSPORT_CELLULAR to "Cellular",
            NetworkCapabilities.TRANSPORT_ETHERNET to "Ethernet",
            NetworkCapabilities.TRANSPORT_VPN to "VPN",
            NetworkCapabilities.TRANSPORT_BLUETOOTH to "Bluetooth",
        ).filter { caps?.hasTransport(it.first) == true }.map { it.second }
        emit(row("transport", transport.joinToString(", ").ifEmpty { "unknown" }))

        if (caps != null) {
            val flags = buildList {
                add(if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) "internet validated" else "internet NOT validated")
                if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)) add("captive portal")
                add(if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)) "unmetered" else "metered")
            }
            val line = row("status", flags.joinToString(", "))
            emit(if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) line else LineEvent.Warn(line.text))
            // Both bandwidth getters were added in API 29; minSdk is 26.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                caps.linkDownstreamBandwidthKbps.takeIf { it > 0 }?.let { emit(row("downlink", "~${it / 1000} Mbps (estimate)")) }
                caps.linkUpstreamBandwidthKbps.takeIf { it > 0 }?.let { emit(row("uplink", "~${it / 1000} Mbps (estimate)")) }
            }
        }

        if (link != null) {
            emit(row("interface", link.interfaceName ?: "?"))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) emit(row("mtu", link.mtu.takeIf { it > 0 }?.toString() ?: "default"))
            link.linkAddresses.forEach { emit(row("address", "${it.address.hostAddress}/${it.prefixLength}  ${scope(it.address)}")) }
            link.routes.filter { it.isDefaultRoute && it.gateway != null }.forEach {
                emit(row("gateway", "${it.gateway?.hostAddress}  (${if (it.gateway is Inet6Address) "IPv6" else "IPv4"})"))
            }
            emit(row("dns", link.dnsServers.joinToString(", ") { it.hostAddress ?: "?" }.ifEmpty { "none" }))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val privateDns = when {
                    !link.isPrivateDnsActive -> "off"
                    link.privateDnsServerName != null -> "on (${link.privateDnsServerName})"
                    else -> "automatic"
                }
                emit(row("private dns", privateDns))
            }
            link.domains?.takeIf { it.isNotBlank() }?.let { emit(row("search", it)) }
            link.httpProxy?.let { emit(row("proxy", "${it.host}:${it.port}")) }
            link.routes.forEach { emit(row("route", formatRoute(it))) }
        }
    }

    private fun formatRoute(r: RouteInfo): String {
        val dest = if (r.isDefaultRoute) "default" else r.destination.toString()
        val via = r.gateway?.takeUnless { it.isAnyLocalAddress }?.let { " via ${it.hostAddress}" } ?: ""
        return "$dest$via${r.`interface`?.let { " dev $it" } ?: ""}"
    }

    fun scope(addr: InetAddress): String = when {
        addr.isLoopbackAddress -> "loopback"
        addr.isLinkLocalAddress -> "link-local"
        addr is Inet6Address && (addr.address[0].toInt() and 0xFE) == 0xFC -> "ULA"
        addr is Inet4Address && addr.isSiteLocalAddress -> "private"
        addr is Inet4Address && isCgnat(addr) -> "CGNAT"
        else -> "global"
    }

    private fun isCgnat(a: Inet4Address): Boolean {
        val b = a.address
        return (b[0].toInt() and 0xFF) == 100 && (b[1].toInt() and 0xC0) == 64
    }

    private fun dumpInterfaces(emit: (LineEvent) -> Unit) {
        emit(LineEvent.Info("All interfaces"))
        val interfaces = runCatching { NetworkInterface.getNetworkInterfaces()?.toList() }.getOrNull().orEmpty()
        if (interfaces.isEmpty()) {
            emit(LineEvent.Warn("  interface list unavailable"))
            return
        }
        for (nif in interfaces.sortedBy { it.name }) {
            val up = runCatching { nif.isUp }.getOrDefault(false)
            if (!up && nif.interfaceAddresses.isEmpty()) continue
            val flags = buildList {
                if (up) add("UP")
                if (runCatching { nif.isLoopback }.getOrDefault(false)) add("LOOPBACK")
                if (runCatching { nif.isPointToPoint }.getOrDefault(false)) add("P2P")
                if (nif.isVirtual) add("VIRTUAL")
            }.joinToString(",")
            val mtu = runCatching { nif.mtu }.getOrDefault(-1)
            emit(LineEvent.Output("  ${nif.name}  <$flags>  mtu ${if (mtu > 0) mtu else "?"}"))
            nif.interfaceAddresses.forEach { ia ->
                val addr = ia.address
                val fam = if (addr is Inet6Address) "inet6" else "inet "
                emit(LineEvent.Output("      $fam ${addr.hostAddress?.substringBefore('%')}/${ia.networkPrefixLength}  ${scope(addr)}"))
            }
        }
    }
}
