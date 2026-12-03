package com.dima.nettools.tools

import com.dima.nettools.core.result.LineEvent
import com.dima.nettools.tools.http.HttpEngine
import com.dima.nettools.tools.http.HttpInput
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class HttpEngineTest {
    private val server = MockWebServer()

    @Before fun setUp() = server.start()
    @After fun tearDown() = server.close()

    private fun run(input: HttpInput): List<LineEvent> {
        val out = mutableListOf<LineEvent>()
        runTest { HttpEngine.run(input, { synchronized(out) { out += it } }) }
        return out
    }

    @Test fun `normalizes urls and parses headers`() {
        assertEquals("https://example.com", HttpEngine.normalizeUrl(" example.com "))
        assertEquals("http://10.0.0.1/", HttpEngine.normalizeUrl("http://10.0.0.1/"))
        assertEquals(
            listOf("Accept" to "a", "X-Dup" to "1", "X-Dup" to "2"),
            HttpEngine.parseHeaders("Accept: a\nX-Dup: 1\nbad line\nX-Dup: 2"),
        )
    }

    @Test fun `sends user agent and shows status, headers and body`() {
        server.enqueue(MockResponse.Builder().code(200).addHeader("Content-Type", "text/plain").body("hello\nworld").build())
        val lines = run(HttpInput(url = server.url("/x").toString(), userAgent = "TestUA/1"))
        assertEquals("TestUA/1", server.takeRequest().headers["User-Agent"])
        val text = lines.map { it.text }
        assertTrue(text.any { it.contains("200") && it.startsWith("←") })
        assertTrue(text.contains("hello"))
        assertTrue(text.contains("world"))
        assertTrue(lines.last() is LineEvent.Done)
    }

    @Test fun `caps large bodies instead of loading them whole`() {
        server.enqueue(MockResponse.Builder().addHeader("Content-Type", "text/plain").body("x".repeat(100_000)).build())
        val lines = run(HttpInput(url = server.url("/big").toString(), userAgent = "t", maxBodyBytes = 1000))
        assertTrue(lines.any { it is LineEvent.Warn && it.text.contains("truncated") })
        assertEquals(1000, lines.filterIsInstance<LineEvent.Output>().first { it.text.startsWith("xxx") }.text.length)
    }

    @Test fun `shows the redirect chain`() {
        server.enqueue(MockResponse.Builder().code(301).addHeader("Location", "/final").build())
        server.enqueue(MockResponse.Builder().body("ok").build())
        val lines = run(HttpInput(url = server.url("/start").toString(), userAgent = "t"))
        assertTrue(lines.any { it.text.startsWith("← 301") && it.text.contains("/final") })
    }

    @Test fun `hex dump is aligned`() {
        val dump = HttpEngine.hexDump(ByteArray(18) { it.toByte() })
        assertEquals(2, dump.size)
        assertTrue(dump[0].startsWith("0000  00 01 02"))
        assertTrue(dump[1].startsWith("0010  10 11"))
    }
}
