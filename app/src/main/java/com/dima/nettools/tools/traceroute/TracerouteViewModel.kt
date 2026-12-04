package com.dima.nettools.tools.traceroute

import androidx.lifecycle.SavedStateHandle
import com.dima.nettools.core.AddressFamily
import com.dima.nettools.core.Tool
import com.dima.nettools.core.ToolViewModel
import com.dima.nettools.core.result.LineEvent
import com.dima.nettools.settings.AppSettings

class TracerouteViewModel(state: SavedStateHandle) : ToolViewModel(Tool.Traceroute, state) {
    val host = state.getMutableStateFlow("host", "")
    val maxHops = state.getMutableStateFlow("maxHops", "30")
    val resolveNames = state.getMutableStateFlow("resolveNames", true)
    val family = state.getMutableStateFlow("family", AddressFamily.Auto)

    override val primaryInput get() = host

    override fun canRun() = host.value.isNotBlank()
    override fun targetLabel() = host.value.trim()
    override fun summaryLabel() = "traceroute ${host.value.trim()} (${family.value.label})"
    override fun favoriteLabel() = "traceroute ${host.value.trim()}"

    override fun applySettings(settings: AppSettings) {
        family.value = settings.defaultFamily
    }

    fun selectFamily(value: AddressFamily) {
        family.value = value
        rememberChoice { setDefaultFamily(value) }
    }

    override suspend fun execute(emit: (LineEvent) -> Unit) {
        TracerouteEngine.run(
            TracerouteInput(
                host = host.value.trim(),
                maxHops = maxHops.value.toIntOrNull()?.coerceIn(1, 64) ?: 30,
                resolveNames = resolveNames.value,
                family = family.value,
            ),
            emit,
        )
    }

    override fun captureParams() = mapOf(
        "host" to host.value,
        "maxHops" to maxHops.value,
        "resolveNames" to resolveNames.value.toString(),
        "family" to family.value.name,
    )

    override fun restoreParams(params: Map<String, String>) {
        params["host"]?.let { host.value = it }
        params["maxHops"]?.let { maxHops.value = it }
        params["resolveNames"]?.let { resolveNames.value = it.toBoolean() }
        params["family"]?.let { AddressFamily.parse(it)?.let { f -> family.value = f } }
    }
}
