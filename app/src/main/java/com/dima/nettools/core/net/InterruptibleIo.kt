package com.dima.nettools.core.net

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Runs a blocking I/O [block] on [Dispatchers.IO] and makes it respond to coroutine cancellation.
 *
 * Blocking socket/process reads ignore Thread.interrupt(), so cancelling the coroutine alone leaves
 * them running until their own timeout. When the caller is cancelled, [onCancel] is invoked to
 * close the underlying resource (socket, process, OkHttp call), which unblocks [block] at once.
 * [onCancel] is NOT invoked when [block] finishes normally.
 */
suspend fun <T> interruptibleIo(onCancel: () -> Unit, block: () -> T): T = coroutineScope {
    val finished = AtomicBoolean(false)
    val watcher = launch(start = CoroutineStart.UNDISPATCHED) {
        try {
            awaitCancellation()
        } finally {
            if (!finished.get()) runCatchingSilently(onCancel)
        }
    }
    try {
        withContext(Dispatchers.IO) { block() }
    } finally {
        finished.set(true)
        watcher.cancel()
    }
}

private inline fun runCatchingSilently(block: () -> Unit) {
    try {
        block()
    } catch (_: Exception) {
        // Closing an already-broken resource may throw; nothing useful to report.
    }
}
