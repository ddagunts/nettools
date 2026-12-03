package com.dima.nettools.tools.traceroute

/** Parses single lines of iputils `ping -n` output into traceroute probe results. */
object PingOutputParser {

    sealed interface Event {
        /** An echo reply: the destination answered. [rttMs] comes from ping itself (exact). */
        data class Reply(val from: String, val rttMs: Double) : Event

        /** An ICMP error from a router: "Time to live exceeded", "Destination Host Unreachable", … */
        data class IcmpError(val from: String, val message: String) : Event {
            val isTtlExceeded: Boolean get() = message.contains("Time to live exceeded", ignoreCase = true)

            /** Traditional traceroute annotation (!H, !N, !P, !X) for unreachable messages, else null. */
            val annotation: String?
                get() = when {
                    isTtlExceeded -> null
                    message.contains("Host Unreachable", true) -> "!H"
                    message.contains("Net Unreachable", true) -> "!N"
                    message.contains("Port Unreachable", true) -> "!P"
                    message.contains("prohibited", true) || message.contains("filtered", true) -> "!X"
                    message.contains("Unreachable", true) -> "!U"
                    else -> "!?"
                }
        }
    }

    private val reply = Regex("""^\d+ bytes from (\S+?):?\s+icmp_seq=\d+.*?\btime[=<]\s*([\d.]+)\s*ms""")
    private val error = Regex("""^From (\S+?):?\s+icmp_seq=\d+\s+(.+)$""")

    fun parse(line: String): Event? {
        val trimmed = line.trim()
        reply.find(trimmed)?.let { m ->
            val rtt = m.groupValues[2].toDoubleOrNull() ?: return null
            return Event.Reply(m.groupValues[1].trimEnd(':'), rtt)
        }
        error.find(trimmed)?.let { m ->
            return Event.IcmpError(m.groupValues[1].trimEnd(':'), m.groupValues[2].trim())
        }
        return null
    }

    /** Extracts the reported RTT from an echo-reply line, used for overhead calibration. */
    fun replyRtt(line: String): Double? = (parse(line) as? Event.Reply)?.rttMs
}
