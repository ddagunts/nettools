package com.dima.nettools.tools.port

import androidx.lifecycle.SavedStateHandle
import com.dima.nettools.core.AddressFamily
import com.dima.nettools.core.Tool
import com.dima.nettools.core.ToolViewModel
import com.dima.nettools.core.result.LineEvent
import com.dima.nettools.settings.AppSettings

class PortViewModel(state: SavedStateHandle) : ToolViewModel(Tool.Port, state) {
    val host = state.getMutableStateFlow("host", "")
    val ports = state.getMutableStateFlow("ports", "22,80,443")
    val family = state.getMutableStateFlow("family", AddressFamily.Auto)

    override val primaryInput get() = host

    override fun canRun() = host.value.isNotBlank() && PortParser.parse(ports.value).isNotEmpty()
    override fun targetLabel() = host.value.trim()
    override fun summaryLabel() = "ports ${ports.value.trim()} on ${host.value.trim()}"

    override fun applySettings(settings: AppSettings) {
        family.value = settings.defaultFamily
    }

    fun selectFamily(value: AddressFamily) {
        family.value = value
        rememberChoice { setDefaultFamily(value) }
    }

    override suspend fun execute(emit: (LineEvent) -> Unit) {
        val parsed = PortParser.parse(ports.value)
        if (parsed.isEmpty()) {
            emit(LineEvent.Err("no valid ports (1–65535) in input"))
            return
        }
        PortEngine.run(PortInput(host = host.value.trim(), ports = parsed, family = family.value), emit)
    }

    override fun captureParams() = mapOf(
        "host" to host.value,
        "ports" to ports.value,
        "family" to family.value.name,
    )

    override fun restoreParams(params: Map<String, String>) {
        params["host"]?.let { host.value = it }
        params["ports"]?.let { ports.value = it }
        params["family"]?.let { AddressFamily.parse(it)?.let { f -> family.value = f } }
    }
}
