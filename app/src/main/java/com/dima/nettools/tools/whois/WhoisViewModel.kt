package com.dima.nettools.tools.whois

import androidx.lifecycle.SavedStateHandle
import com.dima.nettools.core.Tool
import com.dima.nettools.core.ToolViewModel
import com.dima.nettools.core.result.LineEvent

class WhoisViewModel(state: SavedStateHandle) : ToolViewModel(Tool.Whois, state) {
    val query = state.getMutableStateFlow("query", "")
    val server = state.getMutableStateFlow("server", WhoisInput.DEFAULT_SERVER)
    val followReferrals = state.getMutableStateFlow("followReferrals", true)
    val useRdap = state.getMutableStateFlow("useRdap", true)

    override val primaryInput get() = query

    override fun canRun() = query.value.isNotBlank()
    override fun targetLabel() = query.value.trim()
    override fun summaryLabel() = "whois ${query.value.trim()}"

    override suspend fun execute(emit: (LineEvent) -> Unit) {
        WhoisEngine.run(
            WhoisInput(
                query = query.value.trim(),
                server = server.value.trim(),
                followReferrals = followReferrals.value,
                useRdap = useRdap.value,
            ),
            emit,
        )
    }

    override fun captureParams() = mapOf(
        "query" to query.value,
        "server" to server.value,
        "followReferrals" to followReferrals.value.toString(),
        "useRdap" to useRdap.value.toString(),
    )

    override fun restoreParams(params: Map<String, String>) {
        params["query"]?.let { query.value = it }
        params["server"]?.let { server.value = it }
        params["followReferrals"]?.let { followReferrals.value = it.toBoolean() }
        params["useRdap"]?.let { useRdap.value = it.toBoolean() }
    }
}
