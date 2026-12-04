package com.dima.nettools.tools.http

import androidx.lifecycle.SavedStateHandle
import com.dima.nettools.core.AddressFamily
import com.dima.nettools.core.Tool
import com.dima.nettools.core.ToolViewModel
import com.dima.nettools.core.result.LineEvent
import com.dima.nettools.settings.AppSettings

class HttpViewModel(state: SavedStateHandle) : ToolViewModel(Tool.Http, state) {
    val url = state.getMutableStateFlow("url", "")
    val method = state.getMutableStateFlow("method", "GET")
    val headers = state.getMutableStateFlow("headers", "")
    val body = state.getMutableStateFlow("body", "")
    val family = state.getMutableStateFlow("family", AddressFamily.Auto)
    val followRedirects = state.getMutableStateFlow("followRedirects", true)
    private val userAgent = state.getMutableStateFlow("userAgent", AppSettings.DEFAULT_USER_AGENT)

    override val primaryInput get() = url

    override fun canRun() = url.value.isNotBlank()
    override fun targetLabel() = url.value.trim()
    override fun summaryLabel() = "${method.value} ${url.value.trim()}"

    override fun applySettings(settings: AppSettings) {
        family.value = settings.defaultFamily
        userAgent.value = settings.httpUserAgent
    }

    fun selectFamily(value: AddressFamily) {
        family.value = value
        rememberChoice { setDefaultFamily(value) }
    }

    override suspend fun execute(emit: (LineEvent) -> Unit) {
        HttpEngine.run(
            HttpInput(
                url = url.value,
                method = method.value,
                headers = HttpEngine.parseHeaders(headers.value),
                body = body.value,
                followRedirects = followRedirects.value,
                family = family.value,
                userAgent = userAgent.value,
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
        params["method"]?.let { if (it in HttpEngine.methods) method.value = it }
        params["headers"]?.let { headers.value = it }
        params["body"]?.let { body.value = it }
        params["family"]?.let { AddressFamily.parse(it)?.let { f -> family.value = f } }
        params["followRedirects"]?.let { followRedirects.value = it.toBoolean() }
    }
}
