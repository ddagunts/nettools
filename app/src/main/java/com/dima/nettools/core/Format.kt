package com.dima.nettools.core

import java.util.Locale

/**
 * Locale-independent formatting for tool output. Network output must read the same on every
 * device ("12.34 ms", never "12,34 ms"), and stay copy/paste-friendly.
 */
fun fmt(pattern: String, vararg args: Any?): String = String.format(Locale.ROOT, pattern, *args)

fun formatMs(value: Double, decimals: Int = 2): String = fmt("%.${decimals}f ms", value)

fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> fmt("%.1f KB", bytes / 1024.0)
    else -> fmt("%.1f MB", bytes / (1024.0 * 1024.0))
}
