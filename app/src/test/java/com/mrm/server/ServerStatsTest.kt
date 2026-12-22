package com.mrm.server

import com.mrm.server.model.PersianFormat
import com.mrm.server.model.ServerStatsParser
import com.mrm.server.model.ServerStatsProbe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerStatsTest {
    @Test fun parsesRealSnapshot() {
        val stats = ServerStatsParser.parse(
            """
            os=Ubuntu 24.04.5 LTS
            kernel=6.8.0-51-generic
            cores=4
            uptime=395300
            load=0.46
            cpu=7
            mem_total_kb=8189768
            mem_available_kb=4094884
            disk_total_kb=78643200
            disk_used_kb=31457280
            disk_percent=42%
            panel=PasarGuard
            panel_checked=1
            """.trimIndent(),
            latencyMs = 82
        )
        assertEquals(7, stats.cpuPercent)
        assertEquals(50, stats.ramPercent)
        assertEquals(42, stats.diskPercent)
        assertEquals(82, stats.latencyMs)
        assertEquals(395300L, stats.uptimeSeconds)
        assertEquals("Ubuntu 24.04.5 LTS", stats.osName)
        assertEquals(4, stats.cpuCores)
        assertEquals("PasarGuard", stats.panel)
        assertTrue(stats.panelChecked)
    }

    @Test fun unknownStaysUnknown() {
        val stats = ServerStatsParser.parse("os=Debian GNU/Linux 12\npanel=\npanel_checked=1\n")
        assertNull(stats.cpuPercent)
        assertNull(stats.ramPercent)
        assertNull(stats.panel)
        assertTrue(stats.panelChecked)
        assertFalse(ServerStatsParser.parse("").panelChecked)
    }

    @Test fun probeIsReadOnly() {
        val cmd = ServerStatsProbe.command
        for (banned in listOf("rm ", "mv ", "cp ", "mkdir", "touch", "systemctl restart",
            "systemctl start", "systemctl stop", "apt", "yum", "dnf", "kill", "reboot",
            "shutdown", "> /", ">>", "sed -i", "chmod", "chown")) {
            assertFalse("probe must stay read-only, found: $banned", cmd.contains(banned))
        }
        assertTrue(cmd.contains("/proc/stat"))
        assertTrue(cmd.contains("pasarguard"))
    }

    @Test fun boundsDiskAndLoad() {
        val stats = ServerStatsParser.parse(
            "disk_total_kb=100\ndisk_used_kb=900\ndisk_percent=NaN%\n" +
                "load=Infinity\ncores=99999\n",
            latencyMs = -5
        )
        assertEquals(100L, stats.diskUsedKb)
        assertEquals(null, stats.diskPercent)
        assertEquals(null, stats.loadAverage)
        assertEquals(4096, stats.cpuCores)
        assertEquals(0, stats.latencyMs)
        // x-ui paths are one ambiguous entry, consistent with precheck.
        assertTrue(ServerStatsProbe.command.contains("3x-ui/TX-UI"))
    }

    @Test fun persianUptimeAndSize() {
        assertEquals("\u200F\u2066۴\u2069 روز و \u2066۱۳\u2069 ساعت", PersianFormat.uptime(395_300))
        assertEquals("\u200F\u2066۵\u2069 ساعت و \u2066۱۲\u2069 دقیقه", PersianFormat.uptime(18_720))
        assertEquals("بررسی نشده", PersianFormat.uptime(null))
        assertEquals("\u200F\u2066۷·۸\u2069 گیگ", PersianFormat.gib(8_189_768))
        assertEquals("۰۹", PersianFormat.digits("09"))
    }
}
