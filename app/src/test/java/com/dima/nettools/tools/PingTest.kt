package com.dima.nettools.tools

import com.dima.nettools.tools.ping.PingSounds
import com.dima.nettools.tools.ping.PingStats
import com.dima.nettools.tools.traceroute.PingOutputParser
import com.dima.nettools.tools.traceroute.PingOutputParser.Event
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class PingTest {
    @Test fun `ping sounds are short, unclipped and click-free`() {
        for ((samples, ms) in listOf(PingSounds.replySamples() to PingSounds.REPLY_MS, PingSounds.timeoutSamples() to PingSounds.TIMEOUT_MS)) {
            assertEquals(PingSounds.SAMPLE_RATE * ms / 1000, samples.size)
            val peak = samples.maxOf { kotlin.math.abs(it.toInt()) }
            assertTrue("audible, peak=$peak", peak > Short.MAX_VALUE / 10)
            assertTrue("not clipped, peak=$peak", peak < Short.MAX_VALUE * 0.9)
            assertTrue("starts silent", kotlin.math.abs(samples.first().toInt()) < 50)
            assertTrue("ends silent", kotlin.math.abs(samples.last().toInt()) < 50)
        }
        // Both fit between pings sent once a second.
        assertTrue(PingSounds.REPLY_MS + PingSounds.TIMEOUT_MS < 1000)
    }

    @Test fun `stats match iputils`() {
        val s = PingStats(sent = 4, received = 3, rttsMs = listOf(10.0, 20.0, 30.0))
        assertEquals(25, s.lossPercent)
        assertEquals(20.0, s.avg!!, 1e-9)
        assertEquals(8.165, s.mdev!!, 1e-3)
        assertEquals("rtt min/avg/max/mdev = 10.000/20.000/30.000/8.165 ms", s.lines("x")[2])
    }

    @Test fun `stats are locale independent`() {
        val saved = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            val line = PingStats(1, 1, listOf(1.5)).lines("x")[2]
            assertTrue(line, line.contains("1.500/1.500"))
        } finally {
            Locale.setDefault(saved)
        }
    }

    @Test fun `no replies means 100 percent loss and no rtt line`() {
        val s = PingStats(3, 0, emptyList())
        assertEquals(100, s.lossPercent)
        assertEquals(2, s.lines("x").size)
    }

    @Test fun `parses echo reply lines`() {
        assertEquals(Event.Reply("1.1.1.1", 10.2), PingOutputParser.parse("64 bytes from 1.1.1.1: icmp_seq=1 ttl=57 time=10.2 ms"))
        assertEquals(Event.Reply("2606:4700::1111", 9.87), PingOutputParser.parse("64 bytes from 2606:4700::1111: icmp_seq=1 ttl=57 time=9.87 ms"))
        assertEquals(Event.Reply("127.0.0.1", 0.045), PingOutputParser.parse("64 bytes from 127.0.0.1: icmp_seq=1 ttl=64 time=0.045 ms"))
    }

    @Test fun `parses ttl exceeded with and without colon`() {
        val a = PingOutputParser.parse("From 192.168.1.1: icmp_seq=1 Time to live exceeded") as Event.IcmpError
        assertEquals("192.168.1.1", a.from)
        assertTrue(a.isTtlExceeded)
        assertNull(a.annotation)
        val b = PingOutputParser.parse("From 10.0.0.1 icmp_seq=1 Time to live exceeded") as Event.IcmpError
        assertEquals("10.0.0.1", b.from)
        val v6 = PingOutputParser.parse("From fe80::1%wlan0 icmp_seq=1 Time exceeded: Hop limit") as Event.IcmpError
        assertEquals("fe80::1%wlan0", v6.from)
    }

    @Test fun `annotates unreachable messages`() {
        val e = PingOutputParser.parse("From 10.0.0.1 icmp_seq=1 Destination Host Unreachable") as Event.IcmpError
        assertEquals("!H", e.annotation)
        val x = PingOutputParser.parse("From 10.0.0.1 icmp_seq=1 Packet filtered") as Event.IcmpError
        assertEquals("!X", x.annotation)
    }

    @Test fun `ignores headers and statistics`() {
        assertNull(PingOutputParser.parse("PING 1.1.1.1 (1.1.1.1) 56(84) bytes of data."))
        assertNull(PingOutputParser.parse("1 packets transmitted, 1 received, 0% packet loss, time 0ms"))
    }
}
