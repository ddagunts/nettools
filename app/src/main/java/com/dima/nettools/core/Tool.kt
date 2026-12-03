package com.dima.nettools.core

import androidx.annotation.StringRes
import com.dima.nettools.R

/**
 * Every tool in the app. [key] is persisted in history/favorites rows, so it must never change.
 */
enum class Tool(
    val key: String,
    val route: String,
    @param:StringRes val title: Int,
    @param:StringRes val description: Int,
) {
    Ping("Ping", "ping", R.string.tool_ping, R.string.tool_ping_desc),
    Traceroute("Traceroute", "traceroute", R.string.tool_traceroute, R.string.tool_traceroute_desc),
    Dns("DNS", "dns", R.string.tool_dns, R.string.tool_dns_desc),
    Whois("Whois", "whois", R.string.tool_whois, R.string.tool_whois_desc),
    Http("HTTP", "http", R.string.tool_http, R.string.tool_http_desc),
    Port("Port", "port", R.string.tool_port, R.string.tool_port_desc),
    MyIp("MyIP", "myip", R.string.tool_myip, R.string.tool_myip_desc),
    NetInfo("NetInfo", "netinfo", R.string.tool_netinfo, R.string.tool_netinfo_desc);

    /** Navigation route pattern registered in the NavHost. */
    val routePattern: String
        get() = "tool/$route?$ARG_FAV={$ARG_FAV}&$ARG_HIST={$ARG_HIST}&$ARG_AUTORUN={$ARG_AUTORUN}"

    /** A concrete destination, optionally pre-filled from a favorite or a history entry. */
    fun destination(favoriteId: Long = -1, historyId: Long = -1, autorun: Boolean = false): String =
        "tool/$route?$ARG_FAV=$favoriteId&$ARG_HIST=$historyId&$ARG_AUTORUN=$autorun"

    companion object {
        const val ARG_FAV = "favId"
        const val ARG_HIST = "histId"
        const val ARG_AUTORUN = "autorun"

        fun fromKey(key: String): Tool? = entries.firstOrNull { it.key == key }
    }
}
