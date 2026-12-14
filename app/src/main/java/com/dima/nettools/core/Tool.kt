package com.dima.nettools.core

import android.net.Uri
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
        get() = "tool/$route?$ARG_FAV={$ARG_FAV}&$ARG_HIST={$ARG_HIST}&$ARG_AUTORUN={$ARG_AUTORUN}&$ARG_PREFILL={$ARG_PREFILL}"

    /**
     * A concrete destination, optionally pre-filled from a favorite, a history entry, or [prefill]:
     * input values in the tool's own params format (see [ToolViewModel.restoreParams]).
     */
    fun destination(
        favoriteId: Long = -1,
        historyId: Long = -1,
        autorun: Boolean = false,
        prefill: Map<String, String> = emptyMap(),
    ): String {
        val base = "tool/$route?$ARG_FAV=$favoriteId&$ARG_HIST=$historyId&$ARG_AUTORUN=$autorun"
        return if (prefill.isEmpty()) base else "$base&$ARG_PREFILL=${Uri.encode(ParamsCodec.encode(prefill))}"
    }

    companion object {
        const val ARG_FAV = "favId"
        const val ARG_HIST = "histId"
        const val ARG_AUTORUN = "autorun"
        const val ARG_PREFILL = "prefill"

        fun fromKey(key: String): Tool? = entries.firstOrNull { it.key == key }
    }
}
