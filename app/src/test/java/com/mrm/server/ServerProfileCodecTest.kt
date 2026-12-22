package com.mrm.server

import com.mrm.server.model.*
import org.junit.Assert.*
import org.junit.Test

class ServerProfileCodecTest {
    @Test fun roundTripKeepsProfileProxyAndStats() {
        val profile = ServerProfile(
            id = "id-1", name = "سرور | اصلی", host = "example.com", port = 2222,
            username = "root",
            proxy = ProxyConfig(ProxyType.SOCKS5, "127.0.0.1", 1080, "u", "p|%"),
            status = ServerStatus.ONLINE, cpuPercent = 2, ramPercent = 18,
            diskPercent = 10, latencyMs = 2136, panel = "PasarGuard",
            panelChecked = true, osName = "Ubuntu 24.04.5 LTS",
            kernel = "6.8.0-147-generic", uptimeSeconds = 1_400_000,
            cpuCores = 4, loadAverage = 0.25, ramUsedKb = 100, ramTotalKb = 200,
            diskUsedKb = 300, diskTotalKb = 400, lastCheckedLabel = "آخرین بررسی ۰۷:۵۱"
        )
        assertEquals(listOf(profile), ServerProfileCodec.decode(ServerProfileCodec.encode(listOf(profile))))
    }

    @Test fun corruptOrOldDataDecodesToEmpty() {
        assertTrue(ServerProfileCodec.decode(null).isEmpty())
        assertTrue(ServerProfileCodec.decode("garbage").isEmpty())
        assertTrue(ServerProfileCodec.decode("v1\nbroken").isEmpty())
    }

    @Test fun proxyTypeWithoutHostDecodesAsOff() {
        val profile = ServerProfile(
            id = "id-2", name = "x", host = "example.com",
            proxy = ProxyConfig(ProxyType.SOCKS5, "", 1080)
        )
        val decoded = ServerProfileCodec.decode(
            ServerProfileCodec.encode(listOf(profile))
        ).single()
        assertFalse(decoded.proxy.enabled)
        assertEquals(ProxyType.NONE, decoded.proxy.type)
    }

    @Test fun selectionFallsBackToFirstPersistedServer() {
        val world = ServerProfile(id = "id-world", name = "world", host = "example.com")
        val other = ServerProfile(id = "id-other", name = "other", host = "example.org")
        val servers = listOf(world, other)
        // Nothing tapped yet (fresh start / terminal tab): the saved
        // server must be selected, not an empty state.
        assertEquals(world, servers.resolveSelected(null))
        assertEquals(other, servers.resolveSelected("id-other"))
        // After deleting the selected server, selection moves on.
        assertEquals(other, listOf(other).resolveSelected("id-world"))
        assertNull(emptyList<ServerProfile>().resolveSelected(null))
    }

    @Test fun tolerantDecodePadsClampsAndDedupes() {
        // Older short record: trailing fields pad with defaults.
        val short = ServerProfileCodec.decode(
            "v1\nid-9|old|example.com|2222|root"
        ).single()
        assertEquals("id-9", short.id)
        assertEquals(2222, short.port)
        assertEquals(ServerStatus.UNKNOWN, short.status)
        // Out-of-range values clamp; NaN load drops; blank/duplicate
        // ids drop (first wins).
        val good = ServerProfile(
            id = "id-1", name = "a", host = "example.com", port = 70000,
            cpuPercent = 250, ramPercent = -5, latencyMs = -10,
            uptimeSeconds = -3, loadAverage = Double.NaN,
            diskUsedKb = 900, diskTotalKb = 100
        )
        val dupe = good.copy(name = "dupe")
        val blank = good.copy(id = " ")
        val decoded = ServerProfileCodec.decode(
            ServerProfileCodec.encode(listOf(good, dupe, blank))
        )
        assertEquals(1, decoded.size)
        assertEquals("a", decoded.single().name)
        assertEquals(22, decoded.single().port)
        assertEquals(100, decoded.single().cpuPercent)
        assertEquals(0, decoded.single().ramPercent)
        assertEquals(0, decoded.single().latencyMs)
        assertEquals(null, decoded.single().uptimeSeconds)
        assertEquals(null, decoded.single().loadAverage)
        assertEquals(100L, decoded.single().diskUsedKb)
    }

    @Test fun persianDecimalUsesMiddleDot() {
        assertEquals("\u200F\u2066۷·۸\u2069 گیگ", PersianFormat.gib(8_189_768))
        assertFalse(PersianFormat.gib(8_189_768).contains('٫'))
        assertFalse(PersianFormat.gib(8_189_768).contains(','))
    }
}
