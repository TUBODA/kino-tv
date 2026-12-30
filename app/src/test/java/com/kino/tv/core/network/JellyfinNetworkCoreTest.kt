package com.kino.tv.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JellyfinNetworkCoreTest {

    @Test
    fun `auth header sanitizes quotes control chars and non-ascii cleanly`() {
        val header = JellyfinAuthHeader.build(
            deviceName = "TV Salon \"OLED\"\nÉtage",
            deviceId = "dev-123",
            version = "0.1.0",
            accessToken = "tok_abc"
        )
        assertTrue(header.startsWith("MediaBrowser "))
        assertTrue(header.contains("Client=\"Kino\""))
        assertTrue(header.contains("DeviceId=\"dev-123\""))
        assertTrue(header.contains("Token=\"tok_abc\""))
        // Must not contain unescaped inner quotes or raw newlines
        assertFalse(header.contains("\n"))
        assertFalse(header.contains("\"\""))
        assertTrue(header.contains("%C3%89tage"))
    }

    @Test
    fun `url normalizer prioritizes LAN port 8096 for IP and preserves reverse proxy subpath`() {
        val ipCandidates = ServerUrlNormalizer.candidateUrls("192.168.1.50")
        assertEquals("http://192.168.1.50:8096", ipCandidates.first())
        assertTrue("https://192.168.1.50:8920" in ipCandidates)

        val proxyCandidates = ServerUrlNormalizer.candidateUrls("media.mondomaine.fr/jellyfin/")
        assertEquals("https://media.mondomaine.fr/jellyfin", proxyCandidates.first())
        assertFalse(proxyCandidates.any { it.contains("//jellyfin") || it.endsWith("/") })

        val explicitPort = ServerUrlNormalizer.candidateUrls("192.168.1.50:8097")
        assertEquals("http://192.168.1.50:8097", explicitPort.first())
    }

    @Test
    fun `resolvePath avoids duplicate slashes and preserves absolute URLs`() {
        assertEquals(
            "https://jf.home.arpa/jellyfin/Videos/123/main.m3u8",
            ServerUrlNormalizer.resolvePath("https://jf.home.arpa/jellyfin/", "/Videos/123/main.m3u8")
        )
        assertEquals(
            "https://cdn.example.com/hls/master.m3u8",
            ServerUrlNormalizer.resolvePath("http://192.168.1.5:8096", "https://cdn.example.com/hls/master.m3u8")
        )
    }

    @Test
    fun `udp discovery parses valid response and falls back to sender host when address missing`() {
        val discovery = UdpServerDiscovery()
        val parsed = discovery.parseDiscoveryResponse(
            """{"Id":"srv-1","Name":"Salon NAS","Address":"http://192.168.1.20:8096/"}"""
        )
        assertNotNull(parsed)
        assertEquals("srv-1", parsed!!.id)
        assertEquals("Salon NAS", parsed.name)
        assertEquals("http://192.168.1.20:8096", parsed.resolvedAddress)

        val fallback = discovery.parseDiscoveryResponse(
            """{"Id":"srv-2","Name":"MiniPC"}""",
            senderHost = "10.0.0.15"
        )
        assertEquals("http://10.0.0.15:8096", fallback?.resolvedAddress)

        assertNull(discovery.parseDiscoveryResponse("not-json-at-all"))
    }
}
