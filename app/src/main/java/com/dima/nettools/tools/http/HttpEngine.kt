package com.dima.nettools.tools.http

import com.dima.nettools.core.AddressFamily
import com.dima.nettools.core.fmt
import com.dima.nettools.core.formatBytes
import com.dima.nettools.core.net.FamilyDns
import com.dima.nettools.core.net.interruptibleIo
import com.dima.nettools.R
import com.dima.nettools.core.result.LineEvent
import com.dima.nettools.core.result.Stat
import com.dima.nettools.core.result.Tone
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
import okio.Buffer
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.security.MessageDigest
import java.security.cert.X509Certificate
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

data class HttpInput(
    val url: String,
    val method: String = "GET",
    val headers: List<Pair<String, String>> = emptyList(),
    val body: String = "",
    val followRedirects: Boolean = true,
    val family: AddressFamily = AddressFamily.Auto,
    val userAgent: String,
    val timeoutSeconds: Long = 20,
    val maxBodyBytes: Long = 256 * 1024,
)

object HttpEngine {

    val methods = listOf("GET", "HEAD", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
    private val methodsWithoutBody = setOf("GET", "HEAD")
    private val optionalBody = setOf("DELETE", "OPTIONS")

    /** Adds https:// when the user typed a bare host or path. */
    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        return if (Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://").containsMatchIn(trimmed)) trimmed else "https://$trimmed"
    }

    /** Parses "Name: Value" lines, keeping duplicates and order. */
    fun parseHeaders(text: String): List<Pair<String, String>> = text.lines().mapNotNull { line ->
        val idx = line.indexOf(':')
        if (idx <= 0) null else line.substring(0, idx).trim() to line.substring(idx + 1).trim()
    }

    suspend fun run(input: HttpInput, emit: (LineEvent) -> Unit) {
        val method = input.method.uppercase()
        val url = normalizeUrl(input.url)
        val timings = Timings()

        val client = OkHttpClient.Builder()
            .dns(FamilyDns(input.family))
            .followRedirects(input.followRedirects)
            .followSslRedirects(input.followRedirects)
            .connectTimeout(input.timeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(input.timeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(input.timeoutSeconds, TimeUnit.SECONDS)
            .eventListener(TimingListener(timings, emit))
            .build()

        val headers = Headers.Builder().apply {
            input.headers.forEach { (k, v) -> add(k, v) }
            if (input.headers.none { it.first.equals("User-Agent", ignoreCase = true) }) {
                add("User-Agent", input.userAgent)
            }
        }.build()

        val body = if (method in methodsWithoutBody || (input.body.isEmpty() && method in optionalBody)) null else {
            val type = input.headers.firstOrNull { it.first.equals("Content-Type", true) }?.second?.toMediaTypeOrNull()
                ?: "text/plain; charset=utf-8".toMediaTypeOrNull()
            input.body.toRequestBody(type)
        }

        val request = Request.Builder().url(url).method(method, body).headers(headers).build()
        emit(LineEvent.Info("→ $method $url"))

        val call: Call = client.newCall(request)
        timings.callStart = System.nanoTime()
        val response: Response = interruptibleIo(onCancel = { call.cancel() }) { call.execute() }
        var bodySize: Long = -1
        response.use {
            // Redirect chain, oldest first.
            val chain = generateSequence(response) { it.priorResponse }.toList().reversed()
            chain.dropLast(1).forEach { hop ->
                emit(LineEvent.Info("← ${hop.code} ${hop.request.url} → ${hop.header("Location") ?: "?"}"))
            }

            // What was actually sent on the wire for the final request.
            val sent = response.networkResponse?.request ?: response.request
            emit(LineEvent.Info(""))
            emit(LineEvent.Info("Request: ${sent.method} ${sent.url}"))
            sent.headers.forEach { (name, value) -> emit(LineEvent.Output("  $name: $value")) }
            if (body != null && input.body.isNotEmpty()) {
                emit(LineEvent.Output(""))
                input.body.take(2048).lines().forEach { emit(LineEvent.Output("  $it")) }
            }

            emit(LineEvent.Info(""))
            val statusLine = "← HTTP/${protocolLabel(response.protocol)} ${response.code} ${response.message}".trimEnd()
            emit(if (response.code >= 400) LineEvent.Warn(statusLine) else LineEvent.Info(statusLine))
            response.headers.forEach { (name, value) -> emit(LineEvent.Output("  $name: $value")) }

            if (method != "HEAD") {
                val read = interruptibleIo(onCancel = { call.cancel() }) { readCapped(response, input.maxBodyBytes) }
                timings.responseEnd = System.nanoTime()
                bodySize = read.bytes.size.toLong()
                emit(LineEvent.Info(""))
                emitBody(read, response, emit)
            }

            response.handshake?.let { emitHandshake(it, emit) }
        }
        timings.callEnd = System.nanoTime()

        emit(LineEvent.Info(""))
        emit(LineEvent.Info("Timings:"))
        listOf(
            "dns" to timings.span(timings.dnsStart, timings.dnsEnd),
            "connect" to timings.span(timings.connectStart, timings.connectEnd),
            "tls" to timings.span(timings.secureStart, timings.secureEnd),
            "ttfb" to timings.span(timings.requestEnd, timings.responseStart),
            "download" to timings.span(timings.responseStart, timings.responseEnd),
            "total" to timings.span(timings.callStart, timings.callEnd),
        ).forEach { (name, value) -> emit(LineEvent.Output(fmt("  %-9s %s", name, value))) }
        val codeTone = when (response.code) {
            in 200..299 -> Tone.Good
            in 300..399 -> Tone.Neutral
            else -> Tone.Bad
        }
        emit(
            LineEvent.Summary(
                listOf(
                    Stat(response.code.toString(), R.string.stat_status, codeTone),
                    Stat(timings.span(timings.callStart, timings.callEnd), R.string.stat_total),
                    Stat(if (bodySize >= 0) formatBytes(bodySize) else "–", R.string.stat_size),
                )
            )
        )
        emit(LineEvent.Done("HTTP ${response.code}"))
    }

    private class BodyRead(val bytes: ByteArray, val truncated: Boolean)

    private fun readCapped(response: Response, max: Long): BodyRead {
        val source = response.body.source()
        val buffer = Buffer()
        while (buffer.size <= max) {
            if (source.read(buffer, 8192) == -1L) break
        }
        val truncated = buffer.size > max
        return BodyRead(buffer.readByteArray(minOf(buffer.size, max)), truncated)
    }

    private fun emitBody(read: BodyRead, response: Response, emit: (LineEvent) -> Unit) {
        val contentType = response.body.contentType()
        val size = formatBytes(read.bytes.size.toLong())
        if (read.bytes.isEmpty()) {
            emit(LineEvent.Info("(empty body)"))
            return
        }
        val mime = contentType?.toString()?.lowercase().orEmpty()
        val isText = mime.startsWith("text/") || listOf("json", "xml", "javascript", "html", "x-www-form-urlencoded")
            .any { it in mime } || (mime.isEmpty() && read.bytes.none { it == 0.toByte() })
        if (!isText) {
            emit(LineEvent.Info("Body: $size of ${contentType ?: "binary"}; first 256 bytes:"))
            hexDump(read.bytes.copyOf(minOf(256, read.bytes.size))).forEach { emit(LineEvent.Output(it)) }
        } else {
            val charset = contentType?.charset() ?: Charsets.UTF_8
            val text = String(read.bytes, charset)
            val pretty = if ("json" in mime && !read.truncated) prettyJson(text) ?: text else text
            emit(LineEvent.Info("Body: $size${if (read.truncated) " (first ${formatBytes(read.bytes.size.toLong())} shown)" else ""}"))
            val lines = pretty.lines()
            lines.take(MAX_BODY_LINES).forEach { emit(LineEvent.Output(it)) }
            if (lines.size > MAX_BODY_LINES) emit(LineEvent.Info("… ${lines.size - MAX_BODY_LINES} more lines"))
        }
        if (read.truncated) {
            val len = response.body.contentLength()
            emit(LineEvent.Warn("body truncated" + if (len > 0) " (Content-Length: ${formatBytes(len)})" else ""))
        }
    }

    private const val MAX_BODY_LINES = 2000

    private fun prettyJson(text: String): String? = try {
        val t = text.trim()
        when {
            t.startsWith("{") -> JSONObject(t).toString(2)
            t.startsWith("[") -> JSONArray(t).toString(2)
            else -> null
        }
    } catch (_: Exception) {
        null
    }

    fun hexDump(bytes: ByteArray): List<String> = bytes.toList().chunked(16).mapIndexed { i, row ->
        val hex = row.joinToString(" ") { fmt("%02x", it) }
        val ascii = row.joinToString("") { b -> if (b in 0x20..0x7e) b.toInt().toChar().toString() else "." }
        fmt("%04x  %-47s  %s", i * 16, hex, ascii)
    }

    private fun emitHandshake(hs: Handshake, emit: (LineEvent) -> Unit) {
        emit(LineEvent.Info(""))
        emit(LineEvent.Info("TLS:"))
        emit(LineEvent.Output("  protocol  ${hs.tlsVersion.javaName}"))
        emit(LineEvent.Output("  cipher    ${hs.cipherSuite.javaName}"))
        val now = Instant.now()
        hs.peerCertificates.filterIsInstance<X509Certificate>().forEachIndexed { i, cert ->
            emit(LineEvent.Output("  cert[$i]   ${cert.subjectX500Principal.name}"))
            emit(LineEvent.Output("    issuer   ${cert.issuerX500Principal.name}"))
            val notAfter = cert.notAfter.toInstant()
            val daysLeft = ChronoUnit.DAYS.between(now, notAfter)
            val validity = "    valid    ${cert.notBefore.toInstant()} → $notAfter ($daysLeft days left)"
            emit(if (daysLeft < 14) LineEvent.Warn(validity) else LineEvent.Output(validity))
            if (i == 0) {
                val sans = runCatching { cert.subjectAlternativeNames }.getOrNull().orEmpty()
                    .filter { it.size >= 2 && (it[0] == 2 || it[0] == 7) }
                    .map { it[1].toString() }
                if (sans.isNotEmpty()) {
                    emit(LineEvent.Output("    SANs     ${sans.take(20).joinToString(", ")}${if (sans.size > 20) " (+${sans.size - 20})" else ""}"))
                }
            }
            val sha = MessageDigest.getInstance("SHA-256").digest(cert.encoded).joinToString(":") { fmt("%02X", it) }
            emit(LineEvent.Output("    sha256   $sha"))
        }
    }

    private fun protocolLabel(p: Protocol): String = when (p) {
        Protocol.HTTP_1_0 -> "1.0"
        Protocol.HTTP_1_1 -> "1.1"
        Protocol.HTTP_2, Protocol.H2_PRIOR_KNOWLEDGE -> "2"
        else -> p.toString()
    }
}

private class Timings {
    @Volatile var callStart = 0L
    @Volatile var dnsStart = 0L
    @Volatile var dnsEnd = 0L
    @Volatile var connectStart = 0L
    @Volatile var connectEnd = 0L
    @Volatile var secureStart = 0L
    @Volatile var secureEnd = 0L
    @Volatile var requestEnd = 0L
    @Volatile var responseStart = 0L
    @Volatile var responseEnd = 0L
    @Volatile var callEnd = 0L

    fun span(a: Long, b: Long): String =
        if (a == 0L || b == 0L || b < a) "-" else fmt("%.1f ms", (b - a) / 1_000_000.0)
}

private class TimingListener(
    private val t: Timings,
    private val emit: (LineEvent) -> Unit,
) : EventListener() {
    override fun dnsStart(call: Call, domainName: String) { t.dnsStart = System.nanoTime() }
    override fun dnsEnd(call: Call, domainName: String, inetAddressList: List<InetAddress>) {
        t.dnsEnd = System.nanoTime()
        emit(LineEvent.Info("resolved $domainName → ${inetAddressList.joinToString { it.hostAddress ?: "?" }}"))
    }
    override fun connectStart(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy) {
        t.connectStart = System.nanoTime()
        emit(LineEvent.Info("connecting to ${inetSocketAddress.address?.hostAddress}:${inetSocketAddress.port}"))
    }
    override fun connectEnd(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy, protocol: Protocol?) {
        t.connectEnd = System.nanoTime()
    }
    override fun connectFailed(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy, protocol: Protocol?, ioe: java.io.IOException) {
        emit(LineEvent.Warn("connect to ${inetSocketAddress.address?.hostAddress}:${inetSocketAddress.port} failed: ${ioe.message}"))
    }
    override fun secureConnectStart(call: Call) { t.secureStart = System.nanoTime() }
    override fun secureConnectEnd(call: Call, handshake: Handshake?) { t.secureEnd = System.nanoTime() }
    override fun requestHeadersEnd(call: Call, request: Request) { t.requestEnd = System.nanoTime() }
    override fun responseHeadersStart(call: Call) { t.responseStart = System.nanoTime() }
}
