package com.dima.nettools.tools.dns

import androidx.lifecycle.SavedStateHandle
import com.dima.nettools.AppContainer
import com.dima.nettools.core.Tool
import com.dima.nettools.core.ToolViewModel
import com.dima.nettools.core.net.SystemDns
import com.dima.nettools.core.result.LineEvent
import com.dima.nettools.settings.AppSettings

class DnsViewModel(state: SavedStateHandle) : ToolViewModel(Tool.Dns, state) {
    val host = state.getMutableStateFlow("host", "")
    val type = state.getMutableStateFlow("type", "A")
    val resolver = state.getMutableStateFlow("resolver", "")
    val tcp = state.getMutableStateFlow("tcp", false)
    val short = state.getMutableStateFlow("short", true)

    override val primaryInput get() = host

    override fun canRun() = host.value.isNotBlank()
    override fun targetLabel() = host.value.trim()
    override fun summaryLabel(): String {
        val r = resolver.value.trim()
        return "${type.value} ${host.value.trim()}${if (r.isNotEmpty()) " @$r" else ""}"
    }

    override fun applySettings(settings: AppSettings) {
        resolver.value = settings.defaultDnsResolver
        if (settings.defaultDnsType in DnsEngine.supportedTypes) type.value = settings.defaultDnsType
    }

    fun selectType(value: String) {
        type.value = value
        rememberChoice { setDefaultDnsType(value) }
    }

    fun selectResolver(value: String) {
        resolver.value = value
        rememberChoice { setDefaultDnsResolver(value) }
    }

    override suspend fun execute(emit: (LineEvent) -> Unit) {
        DnsEngine.query(
            DnsInput(
                name = host.value,
                type = type.value,
                server = resolver.value,
                tcp = tcp.value,
                short = short.value,
            ),
            systemServers = { SystemDns.servers(AppContainer.appContext) },
            emit = emit,
        )
    }

    override fun captureParams() = mapOf(
        "host" to host.value,
        "type" to type.value,
        "resolver" to resolver.value,
        "tcp" to tcp.value.toString(),
        "short" to short.value.toString(),
    )

    override fun restoreParams(params: Map<String, String>) {
        params["host"]?.let { host.value = it }
        params["type"]?.let { if (it in DnsEngine.supportedTypes) type.value = it }
        params["resolver"]?.let { resolver.value = it }
        params["tcp"]?.let { tcp.value = it.toBoolean() }
        params["short"]?.let { short.value = it.toBoolean() }
    }
}
