package com.dima.nettools.tools.whois

import com.dima.nettools.core.net.interruptibleIo
import com.dima.nettools.core.result.LineEvent
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.IDN
import java.util.concurrent.TimeUnit

/**
 * Minimal RDAP (RFC 9082/9083) domain client. Finds the registry's RDAP server from IANA's
 * bootstrap file (RFC 9224), then follows the registry's "related" link to the registrar.
 */
object RdapClient {

    enum class Outcome { Done, NoService, Failed }

    private const val BOOTSTRAP_URL = "https://data.iana.org/rdap/dns.json"
    private const val BOOTSTRAP_TTL_MS = 24 * 60 * 60 * 1000L

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    @Volatile private var bootstrap: Map<String, String>? = null
    @Volatile private var bootstrapLoadedAt = 0L

    suspend fun lookupDomain(domain: String, emit: (LineEvent) -> Unit): Outcome {
        val ascii = try {
            IDN.toASCII(domain.trim().trimEnd('.'), IDN.ALLOW_UNASSIGNED).lowercase()
        } catch (_: IllegalArgumentException) {
            return Outcome.Failed
        }
        val services = try {
            loadBootstrap()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            emit(LineEvent.Warn("RDAP bootstrap unavailable: ${e.message}"))
            return Outcome.Failed
        }
        val base = baseUrlFor(ascii, services) ?: return Outcome.NoService

        val url = base.trimEnd('/') + "/domain/" + ascii
        emit(LineEvent.Info("--- RDAP: $url ---"))
        val registry = try {
            getJson(url)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            emit(LineEvent.Warn("RDAP query failed: ${e.message}"))
            return Outcome.Failed
        }
        if (registry == null) {
            emit(LineEvent.Warn("Not found: $ascii"))
            return Outcome.Done
        }
        RdapFormatter.domain(registry).forEach(emit)

        val related = RdapFormatter.relatedLink(registry, selfUrl = url)
        if (related != null) {
            emit(LineEvent.Info(""))
            emit(LineEvent.Info("--- registrar RDAP: $related ---"))
            try {
                getJson(related)?.let { RdapFormatter.domain(it).forEach(emit) }
                    ?: emit(LineEvent.Warn("registrar has no record"))
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                emit(LineEvent.Warn("registrar RDAP failed: ${e.message}"))
            }
        }
        return Outcome.Done
    }

    /** Longest-suffix match of [domain] against the bootstrap service map. */
    fun baseUrlFor(domain: String, services: Map<String, String>): String? {
        val labels = domain.split('.')
        for (i in labels.indices) {
            services[labels.drop(i).joinToString(".")]?.let { return it }
        }
        return null
    }

    fun parseBootstrap(json: String): Map<String, String> {
        val out = mutableMapOf<String, String>()
        val services = JSONObject(json).optJSONArray("services") ?: return out
        for (i in 0 until services.length()) {
            val entry = services.optJSONArray(i) ?: continue
            val tlds = entry.optJSONArray(0) ?: continue
            val urls = entry.optJSONArray(1) ?: continue
            // https only: a bootstrap entry must never downgrade a lookup to cleartext.
            val url = (0 until urls.length()).map { urls.optString(it) }
                .firstOrNull { it.startsWith("https://") }
            if (url.isNullOrEmpty()) continue
            for (j in 0 until tlds.length()) out[tlds.optString(j).lowercase()] = url
        }
        return out
    }

    private suspend fun loadBootstrap(): Map<String, String> {
        val cached = bootstrap
        if (cached != null && System.currentTimeMillis() - bootstrapLoadedAt < BOOTSTRAP_TTL_MS) return cached
        val body = getText(BOOTSTRAP_URL) ?: throw IllegalStateException("empty bootstrap")
        return parseBootstrap(body).also {
            bootstrap = it
            bootstrapLoadedAt = System.currentTimeMillis()
        }
    }

    /** Returns parsed JSON, or null on HTTP 404. */
    private suspend fun getJson(url: String): JSONObject? = getText(url, rdap = true)?.let { JSONObject(it) }

    private suspend fun getText(url: String, rdap: Boolean = false): String? {
        val request = Request.Builder().url(url)
            .header("Accept", if (rdap) "application/rdap+json, application/json" else "application/json")
            .build()
        val call = client.newCall(request)
        return interruptibleIo(onCancel = { call.cancel() }) {
            call.execute().use { resp ->
                when {
                    resp.code == 404 -> null
                    !resp.isSuccessful -> throw IllegalStateException("HTTP ${resp.code}")
                    else -> resp.body.string()
                }
            }
        }
    }
}

/** Turns RDAP JSON into readable lines. */
object RdapFormatter {

    fun domain(obj: JSONObject): List<LineEvent> = buildList {
        fun row(label: String, value: String?) {
            if (!value.isNullOrBlank()) add(LineEvent.Output(String.format(java.util.Locale.ROOT, "%-14s %s", "$label:", value)))
        }
        row("Domain", obj.optString("ldhName").ifEmpty { null }?.lowercase())
        obj.optString("unicodeName").takeIf { it.isNotEmpty() && !it.equals(obj.optString("ldhName"), true) }
            ?.let { row("Unicode name", it) }
        row("Handle", obj.optString("handle").ifEmpty { null })
        strings(obj.optJSONArray("status")).takeIf { it.isNotEmpty() }?.let { row("Status", it.joinToString(", ")) }

        objects(obj.optJSONArray("events")).forEach { e ->
            val action = e.optString("eventAction")
            val label = when (action) {
                "registration" -> "Registered"
                "expiration" -> "Expires"
                "last changed" -> "Last changed"
                "last update of RDAP database" -> null
                else -> action.replaceFirstChar { it.uppercase() }
            }
            if (label != null) row(label, e.optString("eventDate"))
        }

        objects(obj.optJSONArray("entities")).forEach { entity ->
            val roles = strings(entity.optJSONArray("roles"))
            val name = vcardValue(entity, "fn") ?: vcardValue(entity, "org")
            if ("registrar" in roles) {
                row("Registrar", name)
                objects(entity.optJSONArray("publicIds"))
                    .firstOrNull { it.optString("type").contains("IANA", true) }
                    ?.let { row("IANA ID", it.optString("identifier")) }
                objects(entity.optJSONArray("entities")).filter { "abuse" in strings(it.optJSONArray("roles")) }
                    .forEach { abuse ->
                        row("Abuse email", vcardValue(abuse, "email"))
                        row("Abuse phone", vcardValue(abuse, "tel"))
                    }
            } else if (name != null && roles.isNotEmpty()) {
                row(roles.joinToString("/").replaceFirstChar { it.uppercase() }, name)
            }
        }

        val ns = objects(obj.optJSONArray("nameservers")).map { it.optString("ldhName").lowercase() }.filter { it.isNotEmpty() }
        ns.forEachIndexed { i, n -> row(if (i == 0) "Name servers" else "", n) }
        obj.optJSONObject("secureDNS")?.let { sec ->
            if (sec.has("delegationSigned")) row("DNSSEC", if (sec.optBoolean("delegationSigned")) "signed" else "unsigned")
        }
        if (isEmpty()) add(LineEvent.Warn("(empty RDAP record)"))
    }

    /** The registry's pointer to the registrar's own RDAP record, if any. */
    fun relatedLink(obj: JSONObject, selfUrl: String): String? =
        objects(obj.optJSONArray("links")).firstOrNull {
            it.optString("rel") == "related" &&
                it.optString("type").contains("rdap+json") &&
                it.optString("href").startsWith("https://") &&
                !it.optString("href").equals(selfUrl, ignoreCase = true)
        }?.optString("href")

    private fun vcardValue(entity: JSONObject, field: String): String? {
        val props = entity.optJSONArray("vcardArray")?.optJSONArray(1) ?: return null
        for (i in 0 until props.length()) {
            val p = props.optJSONArray(i) ?: continue
            if (p.optString(0) == field) {
                return when (val v = p.opt(3)) {
                    is JSONArray -> (0 until v.length()).map { v.optString(it) }.filter { it.isNotBlank() }.joinToString(", ")
                    else -> v?.toString()
                }?.removePrefix("tel:")?.removePrefix("mailto:")?.takeIf { it.isNotBlank() }
            }
        }
        return null
    }

    private fun strings(arr: JSONArray?): List<String> =
        if (arr == null) emptyList() else (0 until arr.length()).map { arr.optString(it) }

    private fun objects(arr: JSONArray?): List<JSONObject> =
        if (arr == null) emptyList() else (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
}
