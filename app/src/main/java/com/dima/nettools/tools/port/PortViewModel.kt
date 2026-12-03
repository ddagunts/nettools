package com.dima.nettools.tools.port

import com.dima.nettools.core.AddressFamily
import com.dima.nettools.core.ToolViewModel
import com.dima.nettools.core.result.LineEvent
import kotlinx.coroutines.flow.MutableStateFlow

class PortViewModel : ToolViewModel(toolName = "Port") {
    val host = MutableStateFlow("example.com")
    val ports = MutableStateFlow("22,80,443")
    val family = MutableStateFlow(AddressFamily.Auto)

    fun runProbe() {
        val h = host.value.trim().ifEmpty { return }
        run(target = h, summary = "ports ${ports.value} on $h")
    }

    override suspend fun execute(emit: (LineEvent) -> Unit) {
        val parsed = PortParser.parse(ports.value)
        if (parsed.isEmpty()) {
            emit(LineEvent.Err("no valid ports in input"))
            return
        }
        PortEngine.run(
            PortInput(host = host.value.trim(), ports = parsed, family = family.value),
            emit,
        )
    }

    override fun captureParams() = mapOf(
        "host" to host.value,
        "ports" to ports.value,
        "family" to family.value.name,
    )

    override fun restoreParams(params: Map<String, String>) {
        params["host"]?.let { host.value = it }
        params["ports"]?.let { ports.value = it }
        params["family"]?.let { runCatching { AddressFamily.valueOf(it) }.getOrNull()?.also { f -> family.value = f } }
    }

    override fun favoriteLabel(): String = "ports ${ports.value} on ${host.value}".trim()
}
