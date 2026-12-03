package com.dima.nettools.core.net

import android.content.Context
import android.net.ConnectivityManager
import java.net.InetAddress

/** DNS servers of the active network, as the system resolver would use them. */
object SystemDns {
    fun servers(context: Context): List<InetAddress> {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return emptyList()
        val network = cm.activeNetwork ?: return emptyList()
        return cm.getLinkProperties(network)?.dnsServers.orEmpty()
    }
}
