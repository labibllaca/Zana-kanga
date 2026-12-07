package com.labix

import com.labix.navirom.data.api.ConnectionMonitor
import com.labix.navirom.data.api.UrlRedaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkSafetyTest {

    @Test
    fun urlRedactionStripsSubsonicTokenAndSalt() {
        val url = "http://192.168.1.10:4533/rest/stream.view?id=77&u=labix&t=deadbeef&s=cafe"
        val redacted = UrlRedaction.redact(url)
        assertTrue(redacted.endsWith("/rest/stream.view"))
        assertTrue(!redacted.contains("deadbeef"))
        assertTrue(!redacted.contains("cafe"))
    }

    @Test
    fun urlRedactionKeepsUrlsWithoutQuery() {
        assertEquals("https://music.example.com", UrlRedaction.redact("https://music.example.com"))
        assertEquals("", UrlRedaction.redact(""))
    }

    @Test
    fun failoverBackoffDoublesUpToMax() {
        assertEquals(2_000L, ConnectionMonitor.backoffMs(0))
        assertEquals(2_000L, ConnectionMonitor.backoffMs(1))
        assertEquals(4_000L, ConnectionMonitor.backoffMs(2))
        assertEquals(8_000L, ConnectionMonitor.backoffMs(3))
        assertEquals(60_000L, ConnectionMonitor.backoffMs(20))
    }

    @Test
    fun pingLabelIsParsedForTheStatusChip() {
        assertEquals(
            "Navidrome 0.54.2",
            ConnectionMonitor.parseServerLabel("Connected (v1.16.1, Navidrome 0.54.2)")
        )
        assertEquals("", ConnectionMonitor.parseServerLabel("Connected"))
    }
}
