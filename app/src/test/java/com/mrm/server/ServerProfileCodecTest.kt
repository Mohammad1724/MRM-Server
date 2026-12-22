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

    @Test fun persianDecimalUsesMiddleDot() {
        assertEquals("\u200F\u2066۷·۸\u2069 گیگ", PersianFormat.gib(8_189_768))
        assertFalse(PersianFormat.gib(8_189_768).contains('٫'))
        assertFalse(PersianFormat.gib(8_189_768).contains(','))
    }
}
