package com.dima.nettools.tools.myip

import com.dima.nettools.core.AddressFamily
import com.dima.nettools.core.describeError
import com.dima.nettools.core.net.FamilyDns
import com.dima.nettools.core.net.interruptibleIo
import com.dima.nettools.R
import com.dima.nettools.core.result.LineEvent
import com.dima.nettools.core.result.Stat
import com.dima.nettools.core.result.Tone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** Public IPv4 and IPv6 addresses, as seen by icanhazip.com (run by Cloudflare). */
object MyIpEngine {

    private val endpoints = listOf(
        AddressFamily.V4 to "https://ipv4.icanhazip.com/",
        AddressFamily.V6 to "https://ipv6.icanhazip.com/",
    )

    suspend fun run(emit: (LineEvent) -> Unit) = coroutineScope {
        val results = endpoints.map { (family, url) -> async { family to lookup(family, url) } }.awaitAll()
        results.forEach { (family, result) ->
            result.fold(
                onSuccess = { emit(LineEvent.Output(String.format(java.util.Locale.ROOT, "%-5s %s", family.label, it))) },
                onFailure = { emit(LineEvent.Warn(String.format(java.util.Locale.ROOT, "%-5s unavailable (%s)", family.label, describeError(it)))) },
            )
        }
        emit(
            LineEvent.Summary(
                results.map { (family, result) ->
                    val label = if (family == AddressFamily.V4) R.string.family_v4 else R.string.family_v6
                    result.fold(
                        onSuccess = { Stat(it, label, Tone.Good) },
                        onFailure = { Stat("–", label, Tone.Neutral) },
                    )
                }
            )
        )
        emit(LineEvent.Info(""))
        emit(LineEvent.Info("source: icanhazip.com"))
        emit(LineEvent.Done())
    }

    private suspend fun lookup(family: AddressFamily, url: String): Result<String> {
        val client = OkHttpClient.Builder()
            .dns(FamilyDns(family))
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()
        val call = client.newCall(Request.Builder().url(url).build())
        return try {
            Result.success(
                interruptibleIo(onCancel = { call.cancel() }) {
                    call.execute().use { resp ->
                        check(resp.isSuccessful) { "HTTP ${resp.code}" }
                        resp.body.string().trim().take(64)
                    }
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Stopping the run cancels the call, which surfaces here as an ordinary IOException
            // (or a CancellationException) — not a failed lookup. Let the cancellation through.
            if (!currentCoroutineContext().isActive) throw CancellationException("cancelled")
            Result.failure(e)
        }
    }
}
