package com.dima.nettools.tools

import com.dima.nettools.tools.port.PortEngine
import com.dima.nettools.tools.port.PortParser
import com.dima.nettools.tools.port.PortState
import org.junit.Assert.assertEquals
import org.junit.Test

class PortTest {
    @Test fun `parses lists and ranges, sorted and de-duplicated`() {
        assertEquals(listOf(22, 80, 443, 8000, 8001, 8002), PortParser.parse("443, 22,80 8000-8002;80"))
    }

    @Test fun `drops invalid tokens and out-of-range ports`() {
        assertEquals(listOf(1, 65535), PortParser.parse("0,1,65535,65536,abc,10-5,-3"))
    }

    @Test fun `caps at max ports`() {
        assertEquals(PortParser.MAX_PORTS, PortParser.parse("1-65535").size)
    }

    @Test fun `compacts consecutive ports into ranges`() {
        assertEquals("22, 80-82, 443", PortEngine.compactRanges(listOf(22, 80, 81, 82, 443)))
        assertEquals("7", PortEngine.compactRanges(listOf(7)))
        assertEquals("", PortEngine.compactRanges(emptyList()))
    }

    @Test fun `classifies Android connect errors by errno`() {
        assertEquals(PortState.Closed, PortEngine.classify("failed to connect to /10.0.0.1 (port 22): connect failed: ECONNREFUSED (Connection refused)").first)
        assertEquals(PortState.Unreachable, PortEngine.classify("connect failed: EHOSTUNREACH (No route to host)").first)
        assertEquals(PortState.Unreachable, PortEngine.classify("connect failed: ENETUNREACH (Network is unreachable)").first)
        assertEquals(PortState.Error, PortEngine.classify("weird").first)
    }
}
