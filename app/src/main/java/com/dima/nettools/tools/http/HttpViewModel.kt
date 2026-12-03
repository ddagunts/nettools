package com.dima.nettools.tools.http

import com.dima.nettools.core.AddressFamily
import com.dima.nettools.core.ToolViewModel
import com.dima.nettools.core.result.LineEvent
import kotlinx.coroutines.flow.MutableStateFlow

class HttpViewModel : ToolViewModel(toolName = "HTTP") {
    val url = MutableStateFlow("https://example.com/")
    val method = MutableStateFlow("GET")
    val headers = MutableStateFlow("")
    val body = MutableStateFlow("")
    val family = MutableStateFlow(AddressFamily.Auto)
    val followRedirects = MutableStateFlow(true)

    fun runRequest() {
        val u = url.value.trim().ifEmpty { return }
        run(target = "${method.value.uppercase()} $u", summary = "${method.value} $u")
    }

    override suspend fun execute(emit: (LineEvent) -> Unit) {
        val parsedHeaders = headers.value
            .lines()
            .mapNotNull { line ->
                val idx = line.indexOf(':')
                if (idx <= 0) null else line.substring(0, idx).trim() to line.substring(idx + 1).trim()
            }
            .toMap()

        HttpEngine.run(
            HttpInput(
                url = url.value.trim(),
                method = method.value,
                headers = parsedHeaders,
                body = body.value,
                followRedirects = followRedirects.value,
                family = family.value,
                userAgent = "NetTools/0.1 (Android)",
            ),
            emit,
        )
    }

    override fun captureParams() = mapOf(
        "url" to url.value,
        "method" to method.value,
        "headers" to headers.value,
        "body" to body.value,
        "family" to family.value.name,
        "followRedirects" to followRedirects.value.toString(),
    )

    override fun restoreParams(params: Map<String, String>) {
        params["url"]?.let { url.value = it }
        params["method"]?.let { method.value = it }
        params["headers"]?.let { headers.value = it }
        params["body"]?.let { body.value = it }
        params["family"]?.let { runCatching { AddressFamily.valueOf(it) }.getOrNull()?.also { f -> family.value = f } }
        params["followRedirects"]?.let { followRedirects.value = it.toBoolean() }
    }

    override fun favoriteLabel(): String = "${method.value} ${url.value}".trim()
}
