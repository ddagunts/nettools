package com.dima.nettools.tools.whois

import com.dima.nettools.core.ToolViewModel
import com.dima.nettools.core.result.LineEvent
import kotlinx.coroutines.flow.MutableStateFlow

class WhoisViewModel : ToolViewModel(toolName = "Whois") {
    val query = MutableStateFlow("example.com")
    val server = MutableStateFlow("whois.iana.org")
    val followReferrals = MutableStateFlow(true)

    fun runWhois() {
        val q = query.value.trim().ifEmpty { return }
        run(target = q, summary = "whois $q")
    }

    override suspend fun execute(emit: (LineEvent) -> Unit) {
        WhoisEngine.run(
            WhoisInput(
                query = query.value.trim(),
                server = server.value.trim().ifEmpty { "whois.iana.org" },
                followReferrals = followReferrals.value,
            ),
            emit,
        )
    }

    override fun captureParams() = mapOf(
        "query" to query.value,
        "server" to server.value,
        "followReferrals" to followReferrals.value.toString(),
    )

    override fun restoreParams(params: Map<String, String>) {
        params["query"]?.let { query.value = it }
        params["server"]?.let { server.value = it }
        params["followReferrals"]?.let { followReferrals.value = it.toBoolean() }
    }

    override fun favoriteLabel(): String = "whois ${query.value}".trim()
}
