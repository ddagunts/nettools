package com.dima.nettools.tools.traceroute

import com.dima.nettools.core.AddressFamily
import com.dima.nettools.core.ToolViewModel
import com.dima.nettools.core.result.LineEvent
import kotlinx.coroutines.flow.MutableStateFlow

class TracerouteViewModel : ToolViewModel(toolName = "Traceroute") {
    val host = MutableStateFlow("1.1.1.1")
    val maxHops = MutableStateFlow("30")
    val resolveNames = MutableStateFlow(true)
    val family = MutableStateFlow(AddressFamily.Auto)

    fun runTrace() {
        val h = host.value.trim().ifEmpty { return }
        run(target = h, summary = "traceroute $h")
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
        params["family"]?.let { runCatching { AddressFamily.valueOf(it) }.getOrNull()?.also { f -> family.value = f } }
    }

    override fun favoriteLabel(): String = "traceroute ${host.value}".trim()
}
