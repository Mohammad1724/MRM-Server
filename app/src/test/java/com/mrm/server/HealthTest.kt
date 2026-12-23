package com.mrm.server

import com.mrm.server.model.HealthDiagnosis
import com.mrm.server.model.HealthHistoryCodec
import com.mrm.server.model.HealthLatestCodec
import com.mrm.server.model.HealthProbe
import com.mrm.server.model.HealthSettings
import com.mrm.server.model.HealthSettingsCodec
import com.mrm.server.model.HealthSeverity
import com.mrm.server.model.HealthSnapshot
import com.mrm.server.model.ServerStats
import com.mrm.server.model.ServiceState
import com.mrm.server.model.UpdateCountCodec
import com.mrm.server.model.UpdateCountSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthTest {
    private val now = 1_800_000_000L

    private fun healthy() = HealthSnapshot(
        stats = ServerStats(
            cpuPercent = 10, ramPercent = 40, diskPercent = 30,
            cpuCores = 4, loadAverage = 0.5, panel = "PasarGuard", panelChecked = true
        ),
        serverEpochSeconds = now,
        failedServices = emptyList(),
        updatesAvailable = 0,
        rebootRequired = false,
        newestBackupEpochSeconds = now - 3600,
        backupChecked = true,
        panelServices = listOf(ServiceState("pasarguard", "active", "پنل")),
        tunnelServices = listOf(ServiceState("mrm-tunnel-frp", "active", "تانل")),
        timeSyncActive = true,
        swapTotalKb = 2_000_000,
        tunnelChecked = true
    )

    @Test
    fun healthyServerScores100WithFullCoverage() {
        val report = HealthDiagnosis.evaluate(healthy(), HealthSettings(), now)
        assertEquals(100, report.score)
        assertEquals(100, report.coveragePercent)
        assertTrue(report.issues.isEmpty())
    }

    @Test
    fun diagnosisFindsRealProblemsWithRecommendations() {
        val snapshot = healthy().copy(
            stats = healthy().stats.copy(cpuPercent = 99, ramPercent = 90, diskPercent = 96),
            failedServices = listOf("xray.service"),
            updatesAvailable = 40,
            rebootRequired = true,
            newestBackupEpochSeconds = now - 30 * 86_400,
            panelServices = listOf(ServiceState("pasarguard", "failed", "پنل")),
            tunnelServices = listOf(ServiceState("mrm-tunnel-frp", "inactive", "تانل")),
            containers = listOf(ServiceState("remnawave", "Exited (1) 2 hours ago", "کانتینر")),
            timeSyncActive = false,
            swapTotalKb = 0
        )
        val report = HealthDiagnosis.evaluate(snapshot, HealthSettings(), now)
        val ids = report.issues.map { it.id }.toSet()
        assertTrue(
            ids.containsAll(
                setOf(
                    "cpu", "ram", "disk", "failed-services", "panel-down",
                    "tunnel-down", "containers-down", "updates", "reboot",
                    "backup-old", "time-sync", "no-swap"
                )
            )
        )
        assertTrue(report.score < 60)
        assertEquals(HealthSeverity.CRITICAL, report.worst)
        assertTrue(report.issues.all { it.recommendation.isNotBlank() })
        // Critical issues sort before warnings and info.
        assertEquals(
            report.issues.map { it.severity.ordinal },
            report.issues.map { it.severity.ordinal }.sorted()
        )
    }

    @Test
    fun thresholdsAreRespected() {
        val snapshot = healthy().copy(
            stats = healthy().stats.copy(cpuPercent = 75, diskPercent = 84)
        )
        val relaxed = HealthDiagnosis.evaluate(
            snapshot, HealthSettings(cpuWarnPercent = 85, diskWarnPercent = 85), now
        )
        assertTrue(relaxed.issues.none { it.id == "cpu" || it.id == "disk" })
        val strict = HealthDiagnosis.evaluate(
            snapshot, HealthSettings(cpuWarnPercent = 70, diskWarnPercent = 70), now
        )
        assertTrue(strict.issues.any { it.id == "cpu" && it.severity == HealthSeverity.WARNING })
        assertTrue(strict.issues.any { it.id == "disk" && it.severity == HealthSeverity.CRITICAL })
    }

    @Test
    fun unknownDataLowersCoverageInsteadOfInventing() {
        val report = HealthDiagnosis.evaluate(
            HealthSnapshot(stats = ServerStats()), HealthSettings(), now
        )
        assertTrue(report.coveragePercent < 50)
        assertTrue(report.issues.none { it.id in setOf("cpu", "ram", "disk", "backup-missing") })
    }

    @Test
    fun missingBackupIsWarning() {
        val report = HealthDiagnosis.evaluate(
            healthy().copy(newestBackupEpochSeconds = null), HealthSettings(), now
        )
        assertTrue(report.issues.any { it.id == "backup-missing" })
    }

    @Test
    fun extremeNumericValuesStayBounded() {
        val report = HealthDiagnosis.evaluate(
            healthy().copy(
                stats = healthy().stats.copy(
                    cpuPercent = Int.MAX_VALUE,
                    ramPercent = Int.MAX_VALUE,
                    diskPercent = Int.MIN_VALUE,
                    cpuCores = Int.MAX_VALUE,
                    loadAverage = Double.POSITIVE_INFINITY
                ),
                newestBackupEpochSeconds = 1L,
                swapTotalKb = -1L
            ),
            HealthSettings(),
            now
        )
        assertTrue(report.score in 0..100)
        assertTrue(report.coveragePercent in 0..100)
        assertTrue(report.issues.any { it.id == "cpu" && it.severity == HealthSeverity.CRITICAL })
        assertTrue(report.issues.none { it.id == "load" || it.id == "no-swap" })
        assertTrue(report.issues.any { it.id == "backup-old" })
    }

    @Test
    fun unreachableScoresZero() {
        val report = HealthDiagnosis.unreachable("timeout", now)
        assertEquals(0, report.score)
        assertEquals("unreachable", report.issues.single().id)
    }

    @Test
    fun alertsDeduplicateAndRecover() {
        val bad = HealthDiagnosis.evaluate(
            healthy().copy(failedServices = listOf("xray.service")), HealthSettings(), now
        )
        val first = HealthDiagnosis.newIssues(emptySet(), bad)
        assertEquals(1, first.size)
        val fingerprints = bad.issues.map { it.fingerprint }.toSet()
        assertTrue(HealthDiagnosis.newIssues(fingerprints, bad).isEmpty())
        val good = HealthDiagnosis.evaluate(healthy(), HealthSettings(), now)
        assertTrue(HealthDiagnosis.recovered(fingerprints, good))
        assertFalse(HealthDiagnosis.recovered(emptySet(), good))
        // Info issues never notify.
        val infoOnly = HealthDiagnosis.evaluate(
            healthy().copy(updatesAvailable = 3), HealthSettings(), now
        )
        assertTrue(HealthDiagnosis.newIssues(emptySet(), infoOnly).isEmpty())
    }

    @Test
    fun probeIsReadOnlyAndParses() {
        val command = HealthProbe.command
        for (banned in listOf(
            "systemctl restart", "systemctl start", "systemctl stop",
            "apt-get update", "apt-get install", "rm -", "mkdir", "chmod"
        )) {
            assertFalse("probe must stay read-only: $banned", command.contains(banned))
        }
        val output = """
            os=Ubuntu 24.04 LTS
            kernel=6.8.0
            cores=4
            uptime=100000
            load=0.50
            cpu=12
            mem_total_kb=8000000
            mem_available_kb=4000000
            disk_total_kb=80000000
            disk_used_kb=24000000
            disk_percent=30%
            panel=PasarGuard
            panel_checked=1
            now=$now
            failed=xray.service,foo.service
            failed_checked=1
            updates=7
            reboot=1
            backup_epoch=${now - 7200}
            backup_checked=1
            swap_kb=2000000
            ntp=yes
            panel_unit=pasarguard:active
            tunnel_unit=mrm-tunnel-frp:inactive
            container=remnawave=Up 2 hours (healthy)
            container=old=Exited (0) 3 days ago
        """.trimIndent()
        val snapshot = HealthProbe.parse(output, latencyMs = 120)
        assertEquals(12, snapshot.stats.cpuPercent)
        assertEquals(listOf("xray.service", "foo.service"), snapshot.failedServices)
        assertEquals(7, snapshot.updatesAvailable)
        assertEquals(true, snapshot.rebootRequired)
        assertEquals(now - 7200, snapshot.newestBackupEpochSeconds)
        assertEquals("active", snapshot.panelServices.single().state)
        assertEquals("inactive", snapshot.tunnelServices.single().state)
        assertEquals(2, snapshot.containers.size)
        assertEquals(true, snapshot.timeSyncActive)
    }

    @Test
    fun fingerprintIncludesSubjectsAndCodecsAreTolerant() {
        val one = HealthDiagnosis.evaluate(
            healthy().copy(
                panelServices = listOf(
                    ServiceState("pasarguard", "failed", "پنل")
                )
            ), HealthSettings(), now
        )
        val two = HealthDiagnosis.evaluate(
            healthy().copy(
                panelServices = listOf(
                    ServiceState("pasarguard", "failed", "پنل"),
                    ServiceState("x-ui", "inactive", "پنل")
                )
            ), HealthSettings(), now
        )
        val fpOne = one.issues.map { it.fingerprint }.toSet()
        // Second panel down re-notifies instead of deduping away.
        assertTrue(HealthDiagnosis.newIssues(fpOne, two).isNotEmpty())
        assertTrue(one.issues.single { it.id == "panel-down" }
            .fingerprint.contains("pasarguard"))
        // Malformed % in stored latest must not crash.
        assertEquals(null, HealthLatestCodec.decode("100%zz|50|50"))
        assertEquals(null, HealthLatestCodec.decode("%"))
        // v1 latest records still decode.
        val v1 = HealthLatestCodec.decode("$now|90|100")
        assertEquals(90, v1?.score)
        // Settings pad missing trailing fields.
        val padded = HealthSettingsCodec.decode("true|60")
        assertEquals(true, padded.enabled)
        assertEquals(60, padded.intervalMinutes)
        assertEquals(85, padded.cpuWarnPercent)
        // History decode caps and bounds.
        val many = (1..500).joinToString("\n") { "$it|50|99999|200|||BOGUS" }
        val decoded = HealthHistoryCodec.decode(many)
        assertEquals(HealthHistoryCodec.MAX_RECORDS, decoded.size)
        assertTrue(decoded.all { it.issueCount <= 10_000 })
        assertTrue(decoded.all { it.worstSeverity == "OK" })
        // Probe counts only real MRM archives and enumerates tunnels.
        assertTrue(HealthProbe.command.contains("mrm-backup-*.tar.gz.enc"))
        assertTrue(HealthProbe.command.contains("wg-quick@mrmwg0"))
        assertTrue(HealthProbe.command.contains("zerotier-one"))
        assertTrue(HealthProbe.command.contains("tunnel_checked"))
    }

    @Test
    fun settingsHistoryAndLatestRoundTrip() {
        val settings = HealthSettings(
            enabled = true, intervalMinutes = 60, cpuWarnPercent = 70,
            backupMaxAgeDays = 3, notifyRecovery = false
        )
        assertEquals(settings, HealthSettingsCodec.decode(HealthSettingsCodec.encode(settings)))
        // Interval below the WorkManager floor is clamped to 15.
        assertEquals(15, HealthSettings(intervalMinutes = 5).sanitized().intervalMinutes)

        val report = HealthDiagnosis.evaluate(
            healthy().copy(failedServices = listOf("xray.service")), HealthSettings(), now
        )
        assertEquals(report, HealthLatestCodec.decode(HealthLatestCodec.encode(report)))

        var history = emptyList<com.mrm.server.model.HealthHistoryRecord>()
        repeat(250) { i ->
            history = HealthHistoryCodec.append(
                history,
                HealthHistoryCodec.recordOf(
                    report.copy(checkedAtEpochSeconds = now + i), healthy()
                )
            )
        }
        assertEquals(HealthHistoryCodec.MAX_RECORDS, history.size)
        assertEquals(
            history, HealthHistoryCodec.decode(HealthHistoryCodec.encode(history))
        )
    }

    @Test
    fun sharedUpdateCountReconcilesStoredReport() {
        // The phone defect: home said 29 updates, the older stored
        // health report still said 17. One shared count must win.
        val stored = HealthDiagnosis.evaluate(
            healthy().copy(updatesAvailable = 17), HealthSettings(), now
        )
        assertTrue(stored.issues.any {
            it.id == "updates" && it.severity == HealthSeverity.INFO
        })
        val reconciled = HealthDiagnosis.withUpdateCount(
            stored, 29, HealthSettings()
        )
        val issue = reconciled.issues.single { it.id == "updates" }
        assertEquals(HealthSeverity.WARNING, issue.severity)
        assertTrue(issue.title.contains("۲۹"))
        // Warning deduction replaces the old info deduction.
        assertEquals(stored.score - 7, reconciled.score)

        val cleared = HealthDiagnosis.withUpdateCount(
            reconciled, 0, HealthSettings()
        )
        assertTrue(cleared.issues.none { it.id == "updates" })
        assertEquals(100, cleared.score)

        // Unreachable reports are about the connection, not packages.
        val unreachable = HealthDiagnosis.unreachable("timeout", now)
        assertEquals(
            unreachable,
            HealthDiagnosis.withUpdateCount(unreachable, 29, HealthSettings())
        )

        val snapshot = UpdateCountSnapshot(29, now)
        assertEquals(snapshot, UpdateCountCodec.decode(UpdateCountCodec.encode(snapshot)))
        assertEquals(null, UpdateCountCodec.decode("29"))
        assertEquals(null, UpdateCountCodec.decode("-1|$now"))
        assertEquals(null, UpdateCountCodec.decode("999999999|$now"))
        assertEquals(null, UpdateCountCodec.decode("garbage"))
        // A probe that started earlier cannot overwrite a fresher count
        // just by finishing later.
        val fresh = UpdateCountSnapshot(0, now + 100)
        val stale = UpdateCountSnapshot(29, now)
        assertEquals(fresh, UpdateCountCodec.newer(fresh, stale))
        assertEquals(stale, UpdateCountCodec.newer(null, stale))
    }
}
