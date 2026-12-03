package com.dima.nettools.tools.http

import com.dima.nettools.core.AddressFamily
import com.dima.nettools.core.net.FamilyDns
import com.dima.nettools.core.result.LineEvent
import okhttp3.Call
import okhttp3.EventListener
import okhttp3.Handshake
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.net.InetSocketAddress
import java.net.Proxy
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import kotlin.math.max

data class HttpInput(
    val url: String,
    val method: String = "GET",
    val headers: Map<String, String> = emptyMap(),
    val body: String = "",
    val followRedirects: Boolean = true,
    val family: AddressFamily = AddressFamily.Auto,
    val userAgent: String = "NetTools/0.1 (Android)",
    val timeoutSeconds: Int = 20,
)

object HttpEngine {

    suspend fun run(input: HttpInput, emit: (LineEvent) -> Unit) {
        val timings = Timings()

        val client = OkHttpClient.Builder()
            .dns(FamilyDns(input.family))
            .followRedirects(input.followRedirects)
            .followSslRedirects(input.followRedirects)
            .connectTimeout(input.timeoutSeconds.toLong(), TimeUnit.SECONDS)
            .readTimeout(input.timeoutSeconds.toLong(), TimeUnit.SECONDS)
            .writeTimeout(input.timeoutSeconds.toLong(), TimeUnit.SECONDS)
            .eventListener(TimingListener(timings, emit))
            .build()

        val headers = Headers.Builder().apply {
            input.headers.forEach { (k, v) -> add(k.trim(), v.trim()) }
            if (input.headers.keys.none { it.equals("User-Agent", ignoreCase = true) }) {
                add("User-Agent", input.userAgent)
            }
        }.build()

        val body = when (input.method.uppercase()) {
            "GET", "HEAD", "DELETE" -> null
            else -> input.body.toRequestBody(
                input.headers.entries.firstOrNull { it.key.equals("Content-Type", true) }?.value?.toMediaTypeOrNull()
                    ?: "text/plain; charset=utf-8".toMediaTypeOrNull()
            )
        }

        val request = Request.Builder()
            .url(input.url)
            .method(input.method.uppercase(), body)
            .headers(headers)
            .build()

        emit(LineEvent.Info("→ ${input.method.uppercase()} ${input.url}"))
        input.headers.forEach { (k, v) -> emit(LineEvent.Output("  $k: $v")) }
        if (input.body.isNotEmpty() && body != null) {
            emit(LineEvent.Output(""))
            emit(LineEvent.Output(input.body.take(2048)))
        }

        val call: Call = client.newCall(request)
        val response: Response = call.execute()
        response.use {
            emit(LineEvent.Info(""))
            emit(LineEvent.Info("← HTTP/${protocolLabel(response.protocol)} ${response.code} ${response.message}"))
            response.headers.forEach { (name, value) ->
                emit(LineEvent.Output("  $name: $value"))
            }
            emit(LineEvent.Output(""))
            val bodyText = response.body?.string().orEmpty()
            if (bodyText.isNotEmpty()) {
                bodyText.lineSequence().take(400).forEach { emit(LineEvent.Output(it)) }
                if (bodyText.lineSequence().count() > 400) {
                    emit(LineEvent.Info("… (truncated)"))
                }
            }

            response.handshake?.let { hs -> emitHandshake(hs, emit) }
        }

        emit(LineEvent.Info(""))
        emit(LineEvent.Info("Timings (ms):"))
        emit(LineEvent.Output("  dns       ${timings.dns()}"))
        emit(LineEvent.Output("  connect   ${timings.connect()}"))
        emit(LineEvent.Output("  tls       ${timings.tls()}"))
        emit(LineEvent.Output("  ttfb      ${timings.ttfb()}"))
        emit(LineEvent.Output("  download  ${timings.download()}"))
        emit(LineEvent.Output("  total     ${timings.total()}"))
        emit(LineEvent.Done("done"))
    }

    private fun emitHandshake(hs: Handshake, emit: (LineEvent) -> Unit) {
        emit(LineEvent.Info(""))
        emit(LineEvent.Info("TLS:"))
        emit(LineEvent.Output("  protocol  ${hs.tlsVersion.javaName}"))
        emit(LineEvent.Output("  cipher    ${hs.cipherSuite.javaName}"))
        hs.peerCertificates.forEachIndexed { i, cert ->
            if (cert is X509Certificate) {
                emit(LineEvent.Output("  cert[$i]   ${cert.subjectX500Principal.name}"))
                emit(LineEvent.Output("    issuer: ${cert.issuerX500Principal.name}"))
                emit(LineEvent.Output("    valid : ${cert.notBefore} → ${cert.notAfter}"))
            }
        }
    }

    private fun protocolLabel(p: Protocol): String = when (p) {
        Protocol.HTTP_1_0 -> "1.0"
        Protocol.HTTP_1_1 -> "1.1"
        Protocol.HTTP_2 -> "2"
        else -> p.toString()
    }
}

private class Timings {
    var callStart: Long = 0
    var dnsStart: Long = 0
    var dnsEnd: Long = 0
    var connectStart: Long = 0
    var connectEnd: Long = 0
    var secureStart: Long = 0
    var secureEnd: Long = 0
    var requestEnd: Long = 0
    var responseStart: Long = 0
    var responseEnd: Long = 0
    var callEnd: Long = 0

    private fun ms(a: Long, b: Long) = if (a == 0L || b == 0L) "-" else "${max(0, (b - a) / 1_000_000)}"

    fun dns() = ms(dnsStart, dnsEnd)
    fun connect() = ms(connectStart, connectEnd)
    fun tls() = ms(secureStart, secureEnd)
    fun ttfb() = ms(requestEnd, responseStart)
    fun download() = ms(responseStart, responseEnd)
    fun total() = ms(callStart, callEnd.takeIf { it != 0L } ?: System.nanoTime())
}

private class TimingListener(
    private val t: Timings,
    private val emit: (LineEvent) -> Unit,
) : EventListener() {
    override fun callStart(call: Call) { t.callStart = System.nanoTime() }
    override fun dnsStart(call: Call, domainName: String) { t.dnsStart = System.nanoTime() }
    override fun dnsEnd(call: Call, domainName: String, inetAddressList: List<java.net.InetAddress>) {
        t.dnsEnd = System.nanoTime()
        emit(LineEvent.Info("resolved $domainName → ${inetAddressList.joinToString { it.hostAddress ?: "?" }}"))
    }
    override fun connectStart(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy) {
        t.connectStart = System.nanoTime()
        emit(LineEvent.Info("connecting ${inetSocketAddress.address.hostAddress}:${inetSocketAddress.port}"))
    }
    override fun connectEnd(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy, protocol: Protocol?) {
        t.connectEnd = System.nanoTime()
    }
    override fun secureConnectStart(call: Call) { t.secureStart = System.nanoTime() }
    override fun secureConnectEnd(call: Call, handshake: Handshake?) { t.secureEnd = System.nanoTime() }
    override fun requestHeadersEnd(call: Call, request: Request) { t.requestEnd = System.nanoTime() }
    override fun responseHeadersStart(call: Call) { t.responseStart = System.nanoTime() }
    override fun responseBodyEnd(call: Call, byteCount: Long) { t.responseEnd = System.nanoTime() }
    override fun callEnd(call: Call) { t.callEnd = System.nanoTime() }
    override fun callFailed(call: Call, ioe: java.io.IOException) { t.callEnd = System.nanoTime() }
}
