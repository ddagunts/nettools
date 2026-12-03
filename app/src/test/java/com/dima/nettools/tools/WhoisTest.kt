package com.dima.nettools.tools

import com.dima.nettools.tools.whois.WhoisEngine
import com.dima.nettools.tools.whois.WhoisEngine.Kind
import com.dima.nettools.tools.whois.WhoisEngine.Referral
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WhoisTest {
    @Test fun `follows IANA refer line`() {
        val body = "% IANA WHOIS server\n\nrefer:        whois.verisign-grs.com\n\ndomain:       COM\n"
        assertEquals(Referral("whois.verisign-grs.com"), WhoisEngine.extractReferral(body, "whois.iana.org"))
    }

    @Test fun `follows registrar whois server from Verisign`() {
        val body = "   Domain Name: GOOGLE.COM\n   Registrar WHOIS Server: whois.markmonitor.com\n   Registrar URL: http://www.markmonitor.com\n"
        assertEquals(Referral("whois.markmonitor.com"), WhoisEngine.extractReferral(body, "whois.verisign-grs.com"))
    }

    @Test fun `keeps rwhois port`() {
        val body = "ReferralServer:  rwhois://rwhois.example.net:4321/\n"
        assertEquals(Referral("rwhois.example.net", 4321), WhoisEngine.extractReferral(body))
    }

    @Test fun `ignores self referral, blank and http values`() {
        assertNull(WhoisEngine.extractReferral("whois: whois.iana.org\n", "whois.iana.org"))
        assertNull(WhoisEngine.extractReferral("Registrar WHOIS Server: \n"))
        assertNull(WhoisEngine.parseReferral("https://rdap.example.net/"))
    }

    @Test fun `classifies queries`() {
        assertEquals(Kind.Ip, WhoisEngine.classify("8.8.8.8"))
        assertEquals(Kind.Ip, WhoisEngine.classify("2001:4860:4860::8888"))
        assertEquals(Kind.Ip, WhoisEngine.classify("10.0.0.0/8"))
        assertEquals(Kind.Asn, WhoisEngine.classify("AS15169"))
        assertEquals(Kind.Asn, WhoisEngine.classify("15169"))
        assertEquals(Kind.Domain, WhoisEngine.classify("example.com"))
    }
}
