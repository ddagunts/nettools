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
) {
    Ping("Ping", "ping", R.string.tool_ping),
    Traceroute("Traceroute", "traceroute", R.string.tool_traceroute),
    Dns("DNS", "dns", R.string.tool_dns),
    Whois("Whois", "whois", R.string.tool_whois),
    Http("HTTP", "http", R.string.tool_http),
    Port("Port", "port", R.string.tool_port),
    MyIp("MyIP", "myip", R.string.tool_myip),
    NetInfo("NetInfo", "netinfo", R.string.tool_netinfo);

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
