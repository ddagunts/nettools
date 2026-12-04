package com.dima.nettools.tools.dns

/**
 * Well-known public DNS resolvers offered as presets. Each answers plain DNS on port 53 (UDP and
 * TCP) at its [Provider.addresses] and DNS over HTTPS (RFC 8484) at its [Provider.doh] URL.
 */
object PublicResolvers {
    data class Provider(val name: String, val addresses: List<String>, val doh: String)

    val providers = listOf(
        Provider(
            "Cloudflare",
            listOf("1.1.1.1", "1.0.0.1", "2606:4700:4700::1111", "2606:4700:4700::1001"),
            doh = "https://cloudflare-dns.com/dns-query",
        ),
        Provider(
            "Google",
            listOf("8.8.8.8", "8.8.4.4", "2001:4860:4860::8888", "2001:4860:4860::8844"),
            doh = "https://dns.google/dns-query",
        ),
        Provider(
            "Quad9",
            listOf("9.9.9.9", "149.112.112.112", "2620:fe::fe", "2620:fe::9"),
            doh = "https://dns.quad9.net/dns-query",
        ),
        Provider(
            "AdGuard",
            listOf("94.140.14.14", "94.140.15.15", "2a10:50c0::ad1:ff", "2a10:50c0::ad2:ff"),
            doh = "https://dns.adguard-dns.com/dns-query",
        ),
    )

    /** The provider whose preset list (plain addresses or DoH URL) contains [address], if any. */
    fun providerOf(address: String): Provider? {
        val a = address.trim()
        return providers.firstOrNull { a in it.addresses || a == it.doh }
    }
}
