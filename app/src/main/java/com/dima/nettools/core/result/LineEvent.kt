package com.dima.nettools.core.result

import androidx.annotation.StringRes

/** One unit of streamed tool output. */
sealed interface LineEvent {
    val text: String

    data class Info(override val text: String) : LineEvent
    data class Output(override val text: String) : LineEvent
    data class Warn(override val text: String) : LineEvent
    data class Err(override val text: String) : LineEvent
    /** End of a run. Shown only when [text] says something the output doesn't already. */
    data class Done(override val text: String = "") : LineEvent

    /**
     * Headline numbers for the summary strip above the output. Replaces any previous summary;
     * never shown as an output line.
     */
    data class Summary(val stats: List<Stat>) : LineEvent {
        override val text: String get() = stats.joinToString("  ") { it.value }
    }
}

enum class Tone { Neutral, Good, Warn, Bad }

data class Stat(val value: String, @param:StringRes val label: Int, val tone: Tone = Tone.Neutral)
