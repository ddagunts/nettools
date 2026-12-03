package com.dima.nettools.core.result

sealed interface LineEvent {
    val text: String

    data class Info(override val text: String) : LineEvent
    data class Output(override val text: String) : LineEvent
    data class Warn(override val text: String) : LineEvent
    data class Err(override val text: String) : LineEvent
    data class Done(override val text: String = "") : LineEvent
}
