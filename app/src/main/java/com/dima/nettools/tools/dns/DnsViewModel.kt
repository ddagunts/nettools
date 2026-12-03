package com.dima.nettools.tools.dns

import com.dima.nettools.core.ToolViewModel
import com.dima.nettools.core.result.LineEvent
import kotlinx.coroutines.flow.MutableStateFlow

class DnsViewModel : ToolViewModel(toolName = "DNS") {
    val host = MutableStateFlow("example.com")
    val type = MutableStateFlow("A")
    val resolver = MutableStateFlow("")

    fun runQuery() {
        val h = host.value.trim()
        val t = type.value
        val r = resolver.value.trim()
        run(target = "$t $h", summary = "$t $h${if (r.isNotEmpty()) " @$r" else ""}")
    }

    override suspend fun execute(emit: (LineEvent) -> Unit) {
        DnsEngine.query(
            host = host.value.trim(),
            type = type.value,
            resolver = resolver.value.trim(),
            emit = emit,
        )
    }

    override fun captureParams() = mapOf(
        "host" to host.value,
        "type" to type.value,
        "resolver" to resolver.value,
    )

    override fun restoreParams(params: Map<String, String>) {
        params["host"]?.let { host.value = it }
        params["type"]?.let { type.value = it }
        params["resolver"]?.let { resolver.value = it }
    }

    override fun favoriteLabel(): String = "${type.value} ${host.value}".trim()
}
