package com.dima.nettools.tools.myip

import com.dima.nettools.core.AddressFamily
import com.dima.nettools.core.describeError
import com.dima.nettools.core.net.FamilyDns
import com.dima.nettools.core.net.interruptibleIo
import com.dima.nettools.core.result.LineEvent
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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
        emit(LineEvent.Info(""))
        emit(LineEvent.Info("source: icanhazip.com"))
        emit(LineEvent.Done("done"))
    }

    private suspend fun lookup(family: AddressFamily, url: String): Result<String> = runCatching {
        val client = OkHttpClient.Builder()
            .dns(FamilyDns(family))
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()
        val call = client.newCall(Request.Builder().url(url).build())
        interruptibleIo(onCancel = { call.cancel() }) {
            call.execute().use { resp ->
                check(resp.isSuccessful) { "HTTP ${resp.code}" }
                resp.body.string().trim().take(64)
            }
        }
    }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
}
