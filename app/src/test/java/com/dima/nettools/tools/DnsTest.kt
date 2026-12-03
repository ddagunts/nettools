package com.dima.nettools.tools

import com.dima.nettools.core.result.LineEvent
import com.dima.nettools.tools.dns.DnsEngine
import com.dima.nettools.tools.dns.PublicResolvers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.xbill.DNS.ARecord
import org.xbill.DNS.DClass
import org.xbill.DNS.Flags
import org.xbill.DNS.Message
import org.xbill.DNS.Name
import org.xbill.DNS.Rcode
import org.xbill.DNS.Record
import org.xbill.DNS.Section
import org.xbill.DNS.Type
import java.net.InetAddress

class DnsTest {
    @Test fun `parses resolver specs`() {
        assertEquals("1.1.1.1" to 53, DnsEngine.parseServer("1.1.1.1"))
        assertEquals("1.1.1.1" to 5353, DnsEngine.parseServer("1.1.1.1:5353"))
        assertEquals("2606:4700::1111" to 53, DnsEngine.parseServer("2606:4700::1111"))
        assertEquals("2606:4700::1111" to 853, DnsEngine.parseServer("[2606:4700::1111]:853"))
        assertEquals("dns.google" to 53, DnsEngine.parseServer(" dns.google "))
    }

    @Test fun `every public resolver preset is an IP literal on port 53`() {
        PublicResolvers.providers.flatMap { it.addresses }.forEach { address ->
            assertEquals(address to 53, DnsEngine.parseServer(address))
            assertTrue(address, address.contains(':') || address.matches(Regex("""\d+\.\d+\.\d+\.\d+""")))
        }
        assertEquals("Quad9", PublicResolvers.providerOf(" 9.9.9.9 ")?.name)
        assertEquals(null, PublicResolvers.providerOf("10.0.0.1"))
    }

    @Test fun `PTR accepts ip literals`() {
        assertEquals("8.8.8.8.in-addr.arpa.", DnsEngine.queryName("8.8.8.8", Type.PTR).toString())
        assertEquals("example.com.", DnsEngine.queryName("example.com", Type.A).toString())
    }

    @Test fun `formats an answer like dig`() {
        val q = Record.newRecord(Name.fromString("example.com."), Type.A, DClass.IN)
        val msg = Message.newQuery(q).apply {
            header.setFlag(Flags.QR.toInt())
            header.setFlag(Flags.RA.toInt())
            addRecord(ARecord(Name.fromString("example.com."), DClass.IN, 300, InetAddress.getByName("93.184.215.14")), Section.ANSWER)
        }
        val lines = DnsEngine.format(msg)
        assertTrue(lines.first().text.contains("status: NOERROR"))
        assertTrue(lines[1].text.contains("flags: qr rd ra"))
        assertTrue(lines.any { it is LineEvent.Output && it.text.contains("93.184.215.14") })
    }

    @Test fun `flags NXDOMAIN and NODATA`() {
        val q = Record.newRecord(Name.fromString("nope.example."), Type.A, DClass.IN)
        val nx = Message.newQuery(q).apply { header.rcode = Rcode.NXDOMAIN }
        assertTrue(DnsEngine.format(nx).first() is LineEvent.Warn)
        val nodata = Message.newQuery(q)
        assertTrue(DnsEngine.format(nodata).any { it.text.contains("NODATA") })
    }
}
