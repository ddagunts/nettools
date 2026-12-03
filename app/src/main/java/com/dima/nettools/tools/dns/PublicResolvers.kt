package com.dima.nettools.tools.dns

/** Well-known public DNS resolvers offered as presets. All answer plain DNS on port 53, UDP and TCP. */
object PublicResolvers {
    data class Provider(val name: String, val addresses: List<String>)

    val providers = listOf(
        Provider("Cloudflare", listOf("1.1.1.1", "1.0.0.1", "2606:4700:4700::1111", "2606:4700:4700::1001")),
        Provider("Google", listOf("8.8.8.8", "8.8.4.4", "2001:4860:4860::8888", "2001:4860:4860::8844")),
        Provider("Quad9", listOf("9.9.9.9", "149.112.112.112", "2620:fe::fe", "2620:fe::9")),
        Provider("AdGuard", listOf("94.140.14.14", "94.140.15.15", "2a10:50c0::ad1:ff", "2a10:50c0::ad2:ff")),
    )

    /** The provider whose preset list contains [address], if any. */
    fun providerOf(address: String): Provider? = providers.firstOrNull { address.trim() in it.addresses }
}
