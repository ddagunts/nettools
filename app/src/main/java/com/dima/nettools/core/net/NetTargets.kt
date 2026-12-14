package com.dima.nettools.core.net

import com.dima.nettools.core.AddressFamily

/**
 * An IP address or host name found in a line of output, with where it sits in that line.
 *
 * [family] is the address's own IP version for an IP literal, and [AddressFamily.Auto] for a host
 * name, which can be reached over either.
 */
data class NetTarget(val value: String, val family: AddressFamily, val start: Int, val end: Int) {
    val isName: Boolean get() = family == AddressFamily.Auto
}

/**
 * Finds IP addresses and host names in free text (tool output), so they can be tapped.
 *
 * Pure string work, no lookups. Built to skip the near-misses tool output is full of: version
 * numbers ("1.2.3.4.5"), times ("12:34:56"), MAC addresses, prefix lengths ("2001:db8::/32" finds
 * the address, not "/32"), Java class names ("java.net.UnknownHostException"), abbreviations
 * ("e.g.") and file names in URL paths.
 */
object NetTargets {
    // Maximal runs of characters an address can be made of, not glued to a word on either side.
    private val v4Candidate = Regex("""(?<![\w.])\d{1,3}(?:\.\d{1,3}){3}(?![\w]|\.\w)""")
    private val v6Candidate = Regex("""(?<![\w:.%])[0-9A-Fa-f:.]*:[0-9A-Fa-f:.]*""")
    private val zone = Regex("""%[\w.-]+""")

    // Two or more dot-separated labels ending in an alphabetic (or punycode) top-level label.
    // Underscores are allowed: they are common in DNS (_sip._tcp.example.com, _spf.google.com).
    private val nameCandidate = Regex(
        """(?<![\w.-])(?:[A-Za-z0-9_](?:[A-Za-z0-9_-]{0,61}[A-Za-z0-9_])?\.)+(?:[A-Za-z]{2,63}|xn--[A-Za-z0-9-]{1,59})(?![\w-]|\.[\w-])"""
    )

    /** Common file extensions that are not top-level domains: "report.pdf" is not a host. */
    private val fileExtensions = setOf(
        "htm", "html", "php", "asp", "aspx", "jsp", "json", "xml", "txt", "js", "css", "csv",
        "png", "jpg", "jpeg", "gif", "svg", "ico", "webp", "pdf", "zip", "gz", "tgz", "tar", "apk",
        "jar", "kt", "java", "log", "conf", "cfg", "ini", "yaml", "yml", "toml", "exe", "dll",
        "bin", "iso", "mp3", "mp4", "wav",
    )

    /** IP addresses and host names in [text], in order. Where they overlap, the IP wins. */
    fun find(text: String): List<NetTarget> {
        val ips = findIps(text)
        val names = findNames(text).filter { n -> ips.none { n.start < it.end && it.start < n.end } }
        return (ips + names).sortedBy { it.start }
    }

    fun findIps(text: String): List<NetTarget> {
        if (text.isEmpty()) return emptyList()
        val found = mutableListOf<NetTarget>()
        for (m in v6Candidate.findAll(text)) {
            // A sentence-ending dot or colon is punctuation, not part of the address.
            var value = m.value
            while (value.endsWith('.') || (value.endsWith(':') && !value.endsWith("::"))) value = value.dropLast(1)
            if (!isIpv6(value)) continue
            val start = m.range.first
            var end = start + value.length
            // Keep a scope id (fe80::1%wlan0): link-local addresses need it to be reachable.
            if (end == m.range.last + 1) zone.find(text, end)?.takeIf { it.range.first == end }?.let { end = it.range.last + 1 }
            found += NetTarget(text.substring(start, end), AddressFamily.V6, start, end)
        }
        for (m in v4Candidate.findAll(text)) {
            if (!isIpv4(m.value)) continue
            if (found.any { m.range.first < it.end && it.start <= m.range.last }) continue // inside ::ffff:1.2.3.4
            found += NetTarget(m.value, AddressFamily.V4, m.range.first, m.range.last + 1)
        }
        return found.sortedBy { it.start }
    }

    fun findNames(text: String): List<NetTarget> {
        if ('.' !in text) return emptyList()
        return nameCandidate.findAll(text).mapNotNull { m ->
            val start = m.range.first
            // After a slash, only a URL's host counts (https://host/…), not a path (…/index.html).
            if (start > 0 && text[start - 1] == '/' && (start < 2 || text[start - 2] != '/')) return@mapNotNull null
            if (!isHostName(m.value)) return@mapNotNull null
            NetTarget(m.value, AddressFamily.Auto, start, m.range.last + 1)
        }.toList()
    }

    /** A plausible host name: [nameCandidate]'s shape, plus the checks a regex can't do well. */
    fun isHostName(name: String): Boolean {
        if (name.length > 253) return false
        val tld = name.substringAfterLast('.')
        // One case throughout the top-level label: "java.net.SocketException" is a class, not a host.
        val oneCase = tld == tld.lowercase() || tld == tld.uppercase()
        return oneCase && tld.lowercase() !in fileExtensions
    }

    fun isIpv4(s: String): Boolean {
        val parts = s.split('.')
        return parts.size == 4 && parts.all { p ->
            p.isNotEmpty() && p.length <= 3 && p.all(Char::isDigit) && (p.length == 1 || p[0] != '0') && p.toInt() <= 255
        }
    }

    fun isIpv6(s: String): Boolean {
        if (s.count { it == ':' } < 2 || s.none { it.isLetterOrDigit() }) return false
        var body = s
        // An embedded IPv4 tail (::ffff:192.0.2.1) counts as two groups.
        val lastColon = s.lastIndexOf(':')
        val tail = s.substring(lastColon + 1)
        if ('.' in tail) {
            if (!isIpv4(tail)) return false
            body = s.substring(0, lastColon + 1) + "0:0"
        }
        if (":::" in body) return false
        val halves = body.split("::")
        if (halves.size > 2) return false
        val groups = halves.map { half -> if (half.isEmpty()) emptyList() else half.split(':') }
        if (groups.flatten().any { g -> g.isEmpty() || g.length > 4 || !g.all { it.isHexDigit() } }) return false
        val count = groups.sumOf { it.size }
        return if (halves.size == 2) count <= 7 else count == 8
    }

    private fun Char.isHexDigit() = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'
}
