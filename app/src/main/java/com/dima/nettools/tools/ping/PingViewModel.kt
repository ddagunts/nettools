package com.dima.nettools.tools.ping

import com.dima.nettools.core.AddressFamily
import com.dima.nettools.core.ToolViewModel
import com.dima.nettools.core.result.LineEvent
import kotlinx.coroutines.flow.MutableStateFlow

class PingViewModel : ToolViewModel(toolName = "Ping") {
    val host = MutableStateFlow("8.8.8.8")
    val count = MutableStateFlow("5")
    val family = MutableStateFlow(AddressFamily.Auto)
    val audibleReply = MutableStateFlow(false)
    val audibleTimeout = MutableStateFlow(false)

    fun runPing() {
        val h = host.value.trim().ifEmpty { return }
        run(target = h, summary = "ping $h (${family.value.label})")
    }

    override suspend fun execute(emit: (LineEvent) -> Unit) {
        val n = count.value.toIntOrNull()?.coerceIn(1, 100) ?: 5
        PingEngine.run(
            PingInput(
                target = host.value.trim(),
                count = n,
                family = family.value,
                audibleReply = audibleReply.value,
                audibleTimeout = audibleTimeout.value,
            ),
            emit,
        )
    }

    override fun captureParams() = mapOf(
        "host" to host.value,
        "count" to count.value,
        "family" to family.value.name,
        "audibleReply" to audibleReply.value.toString(),
        "audibleTimeout" to audibleTimeout.value.toString(),
    )

    override fun restoreParams(params: Map<String, String>) {
        params["host"]?.let { host.value = it }
        params["count"]?.let { count.value = it }
        params["family"]?.let { runCatching { AddressFamily.valueOf(it) }.getOrNull()?.also { f -> family.value = f } }
        params["audibleReply"]?.let { audibleReply.value = it.toBoolean() }
        params["audibleTimeout"]?.let { audibleTimeout.value = it.toBoolean() }
    }

    override fun favoriteLabel(): String = "ping ${host.value}".trim()
}
