package com.dima.nettools.core

/**
 * Every tool in the app. [key] is persisted in history/favorites rows, so it must never change.
 */
enum class Tool(val key: String, val route: String, val title: String) {
    Ping("Ping", "ping", "Ping"),
    Traceroute("Traceroute", "traceroute", "Traceroute"),
    Dns("DNS", "dns", "DNS"),
    Whois("Whois", "whois", "Whois"),
    Http("HTTP", "http", "HTTP"),
    Port("Port", "port", "Port check"),
    MyIp("MyIP", "myip", "My IP"),
    NetInfo("NetInfo", "netinfo", "Network info");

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
