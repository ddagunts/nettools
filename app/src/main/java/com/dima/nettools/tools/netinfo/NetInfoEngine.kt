package com.dima.nettools.tools.netinfo

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkAddress
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import com.dima.nettools.core.result.LineEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.NetworkInterface

object NetInfoEngine {

    suspend fun run(context: Context, emit: (LineEvent) -> Unit) = withContext(Dispatchers.IO) {
        dumpActive(context, emit)
        emit(LineEvent.Info(""))
        dumpInterfaces(emit)
        emit(LineEvent.Done("done"))
    }

    private fun dumpActive(context: Context, emit: (LineEvent) -> Unit) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val active: Network? = cm.activeNetwork
        if (active == null) {
            emit(LineEvent.Warn("No active network"))
            return
        }
        emit(LineEvent.Info("Active network:"))
        val caps: NetworkCapabilities? = cm.getNetworkCapabilities(active)
        val link: LinkProperties? = cm.getLinkProperties(active)

        val transport = listOf(
            NetworkCapabilities.TRANSPORT_WIFI to "Wi-Fi",
            NetworkCapabilities.TRANSPORT_CELLULAR to "Cellular",
            NetworkCapabilities.TRANSPORT_ETHERNET to "Ethernet",
            NetworkCapabilities.TRANSPORT_VPN to "VPN",
            NetworkCapabilities.TRANSPORT_BLUETOOTH to "Bluetooth",
        ).filter { caps?.hasTransport(it.first) == true }.map { it.second }
        emit(LineEvent.Output("  transport : ${transport.joinToString(", ").ifEmpty { "?" }}"))

        if (caps != null) {
            caps.linkDownstreamBandwidthKbps.takeIf { it > 0 }?.let {
                emit(LineEvent.Output("  downlink  : ${it / 1000} Mbps"))
            }
            caps.linkUpstreamBandwidthKbps.takeIf { it > 0 }?.let {
                emit(LineEvent.Output("  uplink    : ${it / 1000} Mbps"))
            }
        }

        if (link != null) {
            emit(LineEvent.Output("  interface : ${link.interfaceName ?: "?"}"))
            link.domains?.let { emit(LineEvent.Output("  domain    : $it")) }
            val dns = link.dnsServers.joinToString(", ") { it.hostAddress ?: "?" }
            emit(LineEvent.Output("  dns       : $dns"))
            link.linkAddresses.forEach { addr: LinkAddress ->
                emit(LineEvent.Output("  addr      : ${addr.address.hostAddress}/${addr.prefixLength}"))
            }
            link.routes.forEach { route ->
                emit(LineEvent.Output("  route     : $route"))
            }
            link.httpProxy?.let { emit(LineEvent.Output("  proxy     : $it")) }
        }
    }

    private fun dumpInterfaces(emit: (LineEvent) -> Unit) {
        emit(LineEvent.Info("All interfaces:"))
        val interfaces = NetworkInterface.getNetworkInterfaces().toList()
        for (nif in interfaces) {
            if (!nif.isUp && nif.interfaceAddresses.isEmpty()) continue
            val flags = buildList {
                if (nif.isUp) add("UP")
                if (nif.isLoopback) add("LOOPBACK")
                if (nif.isPointToPoint) add("P2P")
                if (nif.supportsMulticast()) add("MCAST")
                if (nif.isVirtual) add("VIRTUAL")
            }.joinToString(",")
            emit(LineEvent.Output("  ${nif.name}  [${flags}]  mtu=${runCatching { nif.mtu }.getOrDefault(-1)}"))
            nif.interfaceAddresses.forEach { ia ->
                val addr = ia.address
                val label = when (addr) {
                    is Inet4Address -> "v4"
                    is Inet6Address -> "v6"
                    else -> "?"
                }
                emit(LineEvent.Output("      $label  ${addr.hostAddress}/${ia.networkPrefixLength}"))
            }
        }
    }
}
