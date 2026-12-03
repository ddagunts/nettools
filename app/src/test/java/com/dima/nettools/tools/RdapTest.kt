package com.dima.nettools.tools

import com.dima.nettools.tools.whois.RdapClient
import com.dima.nettools.tools.whois.RdapFormatter
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RdapTest {
    private val bootstrap = """
        {"services":[
          [["com","net"],["https://rdap.verisign.com/com/v1/"]],
          [["uk"],["http://insecure.example/","https://rdap.nominet.uk/uk/"]]
        ]}
    """.trimIndent()

    @Test fun `parses bootstrap preferring https`() {
        val map = RdapClient.parseBootstrap(bootstrap)
        assertEquals("https://rdap.verisign.com/com/v1/", map["net"])
        assertEquals("https://rdap.nominet.uk/uk/", map["uk"])
    }

    @Test fun `matches longest suffix`() {
        val map = RdapClient.parseBootstrap(bootstrap)
        assertEquals("https://rdap.nominet.uk/uk/", RdapClient.baseUrlFor("bbc.co.uk", map))
        assertNull(RdapClient.baseUrlFor("example.zz", map))
    }

    @Test fun `formats a registry record`() {
        val json = JSONObject(
            """
            {"objectClassName":"domain","ldhName":"EXAMPLE.COM","handle":"2336799_DOMAIN_COM-VRSN",
             "status":["client delete prohibited","client transfer prohibited"],
             "events":[{"eventAction":"registration","eventDate":"1995-08-14T04:00:00Z"},
                       {"eventAction":"expiration","eventDate":"2026-08-13T04:00:00Z"},
                       {"eventAction":"last update of RDAP database","eventDate":"2026-12-03T00:00:00Z"}],
             "entities":[{"roles":["registrar"],"publicIds":[{"type":"IANA Registrar ID","identifier":"376"}],
                          "vcardArray":["vcard",[["version",{},"text","4.0"],["fn",{},"text","RESERVED-Internet Assigned Numbers Authority"]]],
                          "entities":[{"roles":["abuse"],"vcardArray":["vcard",[["email",{},"text","abuse@example.net"]]]}]}],
             "nameservers":[{"ldhName":"A.IANA-SERVERS.NET"},{"ldhName":"B.IANA-SERVERS.NET"}],
             "secureDNS":{"delegationSigned":true},
             "links":[{"rel":"related","type":"application/rdap+json","href":"https://rdap.registrar.example/domain/example.com"}]}
            """.trimIndent()
        )
        val text = RdapFormatter.domain(json).map { it.text }
        assertTrue(text.any { it.startsWith("Domain:") && it.endsWith("example.com") })
        assertTrue(text.any { it.startsWith("Registered:") && it.contains("1995-08-14") })
        assertTrue(text.any { it.startsWith("Expires:") })
        assertTrue(text.none { it.contains("RDAP database") })
        assertTrue(text.any { it.startsWith("Registrar:") && it.contains("Internet Assigned Numbers Authority") })
        assertTrue(text.any { it.startsWith("IANA ID:") && it.endsWith("376") })
        assertTrue(text.any { it.startsWith("Abuse email:") && it.endsWith("abuse@example.net") })
        assertTrue(text.any { it.contains("b.iana-servers.net") })
        assertTrue(text.any { it.startsWith("DNSSEC:") && it.endsWith("signed") })
        assertEquals("https://rdap.registrar.example/domain/example.com", RdapFormatter.relatedLink(json, "https://rdap.verisign.com/com/v1/domain/example.com"))
    }
}
