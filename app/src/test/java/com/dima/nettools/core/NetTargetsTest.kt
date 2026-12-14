package com.dima.nettools.core

import com.dima.nettools.core.net.NetTargets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetTargetsTest {
    private fun found(text: String) = NetTargets.find(text).map { it.value to it.family }
    private fun values(text: String) = NetTargets.find(text).map { it.value }

    @Test fun `finds dig short answers`() {
        assertEquals(listOf("142.250.80.46" to AddressFamily.V4), found("142.250.80.46"))
        assertEquals(listOf("2607:f8b0:4006:80f::200e" to AddressFamily.V6), found("2607:f8b0:4006:80f::200e"))
        assertEquals(listOf("www.google.com" to AddressFamily.Auto), found("www.google.com."))
    }

    @Test fun `finds addresses and names inside full output`() {
        assertEquals(listOf("1.1.1.1", "1.1.1.1"), values(";; SERVER: 1.1.1.1#53(1.1.1.1)"))
        assertEquals(listOf("google.com", "142.250.80.46"), values("google.com.\t\t300\tIN\tA\t142.250.80.46"))
        assertEquals(listOf("router.lan", "192.168.1.1"), values(" 1  router.lan (192.168.1.1)  1.234 ms"))
        assertEquals(listOf("smtp.google.com"), values("10 smtp.google.com."))
        assertEquals(listOf("_spf.google.com"), values("\"v=spf1 include:_spf.google.com ~all\""))
        assertEquals(listOf("markmonitor.com"), values("Abuse Email: abuse@markmonitor.com"))
        assertEquals(listOf("NS1.GOOGLE.COM"), values("Name Server: NS1.GOOGLE.COM"))
        assertEquals(listOf("8.8.8.8.in-addr.arpa"), values("8.8.8.8.in-addr.arpa. 300 IN PTR"))
        assertEquals(
            listOf("google.com", "ns1.google.com", "dns-admin.google.com"),
            values("google.com.\t3600\tIN\tSOA\tns1.google.com. dns-admin.google.com. 1 900 900 1800 60"),
        )
        assertEquals(listOf("_sip._tcp.example.com", "sip.example.com"), values("_sip._tcp.example.com. 0 5 5060 sip.example.com."))
    }

    @Test fun `takes the host from a URL, not the path`() {
        assertEquals(listOf("www.google.com"), values("location: https://www.google.com/index.html"))
        assertEquals(listOf("cloudflare-dns.com"), values("@https://cloudflare-dns.com/dns-query"))
    }

    @Test fun `reports positions`() {
        val ip = NetTargets.find("to 8.8.8.8.").single()
        assertEquals(3, ip.start)
        assertEquals(10, ip.end)
        val name = NetTargets.find("see example.com.").single()
        assertEquals(4, name.start)
        assertEquals(15, name.end)
    }

    @Test fun `handles bracketed, prefixed and scoped IPv6`() {
        assertEquals(listOf("2001:db8::1"), values("[2001:db8::1]:443"))
        assertEquals(listOf("2001:db8::"), values("prefix 2001:db8::/32"))
        assertEquals(listOf("fe80::1%wlan0"), values("gateway fe80::1%wlan0"))
        assertEquals(listOf("::1"), values("ping ::1"))
        assertEquals(listOf("::ffff:192.0.2.1" to AddressFamily.V6), found("mapped ::ffff:192.0.2.1"))
        assertEquals(listOf("2001:db8::1"), values("reply from 2001:db8::1: time=3 ms"))
    }

    @Test fun `skips near misses`() {
        val none = emptyList<String>()
        assertEquals(none, values("version 1.2.3.4.5"))
        assertEquals(none, values("at 12:34:56"))
        assertEquals(none, values("mac aa:bb:cc:dd:ee:ff"))
        assertEquals(none, values("300.1.1.1 and 01.2.3.4"))
        assertEquals(none, values("Server: nginx/1.18.0"))
        assertEquals(none, values("HTTP/1.1 200 OK"))
        assertEquals(none, values(";; ->>HEADER<<- opcode: QUERY, status: NOERROR"))
        assertEquals(none, values("x::y and ::"))
        assertEquals(none, values("error: java.net.SocketTimeoutException"))
        assertEquals(none, values("e.g. this, i.e. that"))
        assertEquals(none, values("Registrar: MarkMonitor, Inc."))
        assertEquals(none, values("saved to report.pdf and index.html"))
        assertEquals(none, values(";; Query time: 12.3 ms"))
    }

    @Test fun `validates IPv6`() {
        assertTrue(NetTargets.isIpv6("1:2:3:4:5:6:7:8"))
        assertTrue(NetTargets.isIpv6("1::8"))
        assertFalse(NetTargets.isIpv6("1:2:3:4:5:6:7:8:9"))
        assertFalse(NetTargets.isIpv6("1::2::3"))
        assertFalse(NetTargets.isIpv6("12345::1"))
        assertFalse(NetTargets.isIpv6("1:2:3:4:5:6:7::8"))
        assertFalse(NetTargets.isIpv6(":1:2:3:4:5:6:7"))
    }
}
