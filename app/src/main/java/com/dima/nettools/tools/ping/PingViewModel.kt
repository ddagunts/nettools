package com.dima.nettools.tools.ping

import androidx.lifecycle.SavedStateHandle
import com.dima.nettools.core.AddressFamily
import com.dima.nettools.core.Tool
import com.dima.nettools.core.ToolViewModel
import com.dima.nettools.core.result.LineEvent
import com.dima.nettools.settings.AppSettings

class PingViewModel(state: SavedStateHandle) : ToolViewModel(Tool.Ping, state) {
    val host = state.getMutableStateFlow("host", "")
    val count = state.getMutableStateFlow("count", "5")
    val family = state.getMutableStateFlow("family", AddressFamily.Auto)
    val audibleReply = state.getMutableStateFlow("audibleReply", false)
    val audibleTimeout = state.getMutableStateFlow("audibleTimeout", false)

    override val primaryInput get() = host

    override fun canRun() = host.value.isNotBlank()
    override fun targetLabel() = host.value.trim()
    override fun summaryLabel() = "ping ${host.value.trim()} (${family.value.label})"
    override fun favoriteLabel() = "ping ${host.value.trim()}"

    override fun applySettings(settings: AppSettings) {
        family.value = settings.defaultFamily
        audibleReply.value = settings.pingSoundReply
        audibleTimeout.value = settings.pingSoundTimeout
    }

    fun setReplySound(on: Boolean) {
        audibleReply.value = on
        rememberSounds()
    }

    fun setTimeoutSound(on: Boolean) {
        audibleTimeout.value = on
        rememberSounds()
    }

    private fun rememberSounds() {
        val reply = audibleReply.value
        val timeout = audibleTimeout.value
        rememberChoice { setPingSounds(reply, timeout) }
    }

    fun selectFamily(value: AddressFamily) {
        family.value = value
        rememberChoice { setDefaultFamily(value) }
    }

    override suspend fun execute(emit: (LineEvent) -> Unit) {
        PingEngine.run(
            PingInput(
                target = host.value.trim(),
                count = count.value.toIntOrNull()?.coerceIn(1, MAX_COUNT) ?: 5,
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
        params["family"]?.let { AddressFamily.parse(it)?.let { f -> family.value = f } }
        params["audibleReply"]?.let { audibleReply.value = it.toBoolean() }
        params["audibleTimeout"]?.let { audibleTimeout.value = it.toBoolean() }
    }

    companion object {
        const val MAX_COUNT = 1000
    }
}
