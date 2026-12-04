package com.dima.nettools.tools

import com.dima.nettools.core.result.LineEvent
import com.dima.nettools.tools.dns.DnsEngine
import com.dima.nettools.tools.dns.PublicResolvers
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import java.io.IOException
import java.net.InetAddress

class DnsTest {
    @Test fun `parses resolver specs`() {
        assertEquals("1.1.1.1" to 53, DnsEngine.parseServer("1.1.1.1"))
        assertEquals("1.1.1.1" to 5353, DnsEngine.parseServer("1.1.1.1:5353"))
        assertEquals("2606:4700::1111" to 53, DnsEngine.parseServer("2606:4700::1111"))
        assertEquals("2606:4700::1111" to 853, DnsEngine.parseServer("[2606:4700::1111]:853"))
        assertEquals("dns.google" to 53, DnsEngine.parseServer(" dns.google "))
    }

    @Test fun `every public resolver preset is an IP literal on port 53 or an https DoH URL`() {
        PublicResolvers.providers.flatMap { it.addresses }.forEach { address ->
            assertEquals(address to 53, DnsEngine.parseServer(address))
            assertTrue(address, address.contains(':') || address.matches(Regex("""\d+\.\d+\.\d+\.\d+""")))
            assertFalse(address, DnsEngine.isDoh(address))
        }
        PublicResolvers.providers.forEach { assertTrue(it.doh, DnsEngine.isDoh(it.doh)) }
        assertEquals("Quad9", PublicResolvers.providerOf(" 9.9.9.9 ")?.name)
        assertEquals("Google", PublicResolvers.providerOf("https://dns.google/dns-query")?.name)
        assertEquals(null, PublicResolvers.providerOf("10.0.0.1"))
        assertFalse(DnsEngine.isDoh(""))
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

    @Test fun `short output is just the answer data, like dig +short`() {
        val lines = DnsEngine.formatShort(answer("93.184.215.14", "93.184.215.15"))
        assertEquals(listOf("93.184.215.14", "93.184.215.15"), lines.map { it.text })
        assertTrue(lines.all { it is LineEvent.Output })
    }

    @Test fun `short output still says why there is no answer`() {
        val q = Record.newRecord(Name.fromString("nope.example."), Type.A, DClass.IN)
        val nx = Message.newQuery(q).apply { header.rcode = Rcode.NXDOMAIN }
        assertEquals(listOf(";; NXDOMAIN: no such name"), DnsEngine.formatShort(nx).map { it.text })
        assertTrue(DnsEngine.formatShort(Message.newQuery(q)).single().text.contains("NODATA"))
    }

    @Test fun `queries DNS over HTTPS with an RFC 8484 POST`() {
        MockWebServer().use { server ->
            server.start()
            server.enqueue(
                MockResponse.Builder()
                    .addHeader("Content-Type", "application/dns-message")
                    .body(Buffer().write(answer("93.184.215.14").toWire()))
                    .build()
            )
            val query = Message.newQuery(Record.newRecord(Name.fromString("example.com."), Type.A, DClass.IN))
            val result = runBlocking { DnsEngine.dohExchange(OkHttpClient(), server.url("/dns-query"), query, 5000) }

            val request = server.takeRequest()
            assertEquals("POST", request.method)
            assertEquals("application/dns-message", request.headers["Content-Type"])
            assertEquals("application/dns-message", request.headers["Accept"])
            val sent = Message(request.body!!.toByteArray())
            assertEquals(0, sent.header.id)
            assertEquals("example.com.", sent.question.name.toString())
            assertEquals("93.184.215.14", DnsEngine.formatShort(result.message).single().text)
            assertTrue(result.serverLine, result.serverLine.contains("HTTPS"))
        }
    }

    @Test fun `DoH rejects answers that are not DNS messages`() {
        MockWebServer().use { server ->
            server.start()
            server.enqueue(MockResponse.Builder().addHeader("Content-Type", "text/html").body("<html>").build())
            val query = Message.newQuery(Record.newRecord(Name.fromString("example.com."), Type.A, DClass.IN))
            val error = runCatching {
                runBlocking { DnsEngine.dohExchange(OkHttpClient(), server.url("/dns-query"), query, 5000) }
            }.exceptionOrNull()
            assertTrue(error.toString(), error is IOException && error.message!!.contains("text/html"))
        }
    }

    private fun answer(vararg ips: String): Message {
        val name = Name.fromString("example.com.")
        return Message.newQuery(Record.newRecord(name, Type.A, DClass.IN)).apply {
            header.setFlag(Flags.QR.toInt())
            ips.forEach { addRecord(ARecord(name, DClass.IN, 300, InetAddress.getByName(it)), Section.ANSWER) }
        }
    }

    @Test fun `flags NXDOMAIN and NODATA`() {
        val q = Record.newRecord(Name.fromString("nope.example."), Type.A, DClass.IN)
        val nx = Message.newQuery(q).apply { header.rcode = Rcode.NXDOMAIN }
        assertTrue(DnsEngine.format(nx).first() is LineEvent.Warn)
        val nodata = Message.newQuery(q)
        assertTrue(DnsEngine.format(nodata).any { it.text.contains("NODATA") })
    }
}
