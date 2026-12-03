package com.dima.nettools.tools.myip

import com.dima.nettools.core.AddressFamily
import com.dima.nettools.core.net.FamilyDns
import com.dima.nettools.core.result.LineEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

object MyIpEngine {

    private val endpoints = listOf(
        AddressFamily.V4 to "https://ipv4.icanhazip.com/",
        AddressFamily.V6 to "https://ipv6.icanhazip.com/",
    )

    suspend fun run(emit: (LineEvent) -> Unit) = withContext(Dispatchers.IO) {
        endpoints.forEach { (family, url) ->
            val client = OkHttpClient.Builder()
                .dns(FamilyDns(family))
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(5, TimeUnit.SECONDS)
                .build()
            emit(LineEvent.Info("${family.label}: $url"))
            try {
                client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        emit(LineEvent.Warn("  HTTP ${resp.code}"))
                        return@forEach
                    }
                    val ip = resp.body?.string()?.trim().orEmpty()
                    emit(LineEvent.Output("  $ip"))
                }
            } catch (e: Exception) {
                emit(LineEvent.Warn("  unreachable (${e.message})"))
            }
        }
        emit(LineEvent.Done("done"))
    }
}
