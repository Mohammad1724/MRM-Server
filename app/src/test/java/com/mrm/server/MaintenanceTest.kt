package com.mrm.server

import com.mrm.server.model.MaintenanceFeedback
import com.mrm.server.model.MaintenanceFocus
import com.mrm.server.model.MaintenanceProbe
import com.mrm.server.model.MaintenanceRun
import com.mrm.server.model.MaintenanceState
import com.mrm.server.model.OperationHistoryCodec
import com.mrm.server.model.OperationHistoryRecord
import com.mrm.server.model.PendingUpdate
import com.mrm.server.model.UpdateDisposition
import com.mrm.server.model.UpdateOverview
import com.mrm.server.model.UpdateOverviewKind
import com.mrm.server.model.UpdateTaskHint
import com.mrm.server.model.updateHint
import com.mrm.server.model.UpdateCountSnapshot
import com.mrm.server.model.MaintenanceTask
import com.mrm.server.model.DnsProviders
import com.mrm.server.model.OptimizeStageTwo
import com.mrm.server.model.TelegramAlertConfig
import com.mrm.server.model.FirewallActionConfig
import com.mrm.server.model.UfwRule
import com.mrm.server.model.isFirewallTask
import com.mrm.server.model.needsFirewallConfirmation
import com.mrm.server.model.isDnsTask
import com.mrm.server.model.OptimizationHint
import com.mrm.server.model.OptimizationOutcome
import com.mrm.server.model.isOptimizeTask
import com.mrm.server.model.needsOptimizeConfirmation
import com.mrm.server.model.optimizationHint
import com.mrm.server.model.isMirrorTask
import com.mrm.server.model.isUpdateTask
import com.mrm.server.model.needsMirrorConfirmation
import com.mrm.server.model.needsUpdateConfirmation
import java.io.File
import java.nio.file.Files
import org.junit.Assume.assumeTrue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MaintenanceTest {

    private fun rootState() = MaintenanceState(
        osName = "Ubuntu 24.04.5 LTS",
        packageManager = "apt",
        isRoot = true,
        passwordlessSudo = true,
        updatesAvailable = 12,
        rebootRequired = true,
        congestionControl = "cubic",
        defaultQdisc = "fq_codel",
        bbrAvailable = true,
        mrmBbrApplied = false,
        bbrBackupPresent = false,
        bbrConfigUnsafe = false,
        swapTotalKb = 0,
        diskFreeKb = 50L * 1024 * 1024,
        fail2banInstalled = false,
        fail2banActive = false,
        ufwInstalled = false,
        ufwActive = false,
        mrmSshHardening = false,
        unattendedActive = false,
        timeSyncActive = false,
        ntpEnabled = false,
        timeSyncAvailable = true,
        timezone = "Europe/Berlin",
        journalUsage = "1.2G",
        mrmJournalLimit = false,
        dockerVersion = "Docker version 27.0.0",
        listeningTcpPorts = setOf(22, 8000, 2097)
    )

    @Test
    fun catalogCoversWholeStageWithHonestRisks() {
        assertEquals(56, MaintenanceTask.entries.size)
        for (task in MaintenanceTask.entries) {
            assertTrue(task.description.isNotBlank())
            assertTrue(task.risk.isNotBlank())
            assertTrue(task.reversible.isNotBlank())
        }
    }

    @Test
    fun focusDistinguishesExplicitStartFromViewingAndReopening() {
        val initial = MaintenanceFocus()
        assertNull(initial.task)
        assertFalse(initial.startPending)
        val start = initial.start(MaintenanceTask.UPDATE)
        assertEquals(MaintenanceTask.UPDATE, start.task)
        assertEquals(1, start.request)
        assertTrue(start.startPending)
        val consumed = start.consume(start.request)
        assertFalse(consumed.startPending)
        assertEquals(start.request, consumed.request)
        assertEquals(consumed, consumed.consume(start.request - 1))
        val view = consumed.view(MaintenanceTask.UPDATE)
        assertFalse(view.startPending)
        assertEquals(start.request, view.request)
        val sameTaskRetry = view.start(MaintenanceTask.UPDATE)
        assertEquals(start.request + 1, sameTaskRetry.request)
        assertTrue(sameTaskRetry.startPending)
        val reopened = view.clear()
        assertNull(reopened.task)
        assertFalse(reopened.startPending)
        val retry = reopened.start(MaintenanceTask.UPDATE)
        assertEquals(start.request + 1, retry.request)
        assertTrue(retry.startPending)
    }

    @Test
    fun packageRefreshIsDirectButEveryInstallRequiresConfirmation() {
        assertTrue(MaintenanceTask.PACKAGE_REFRESH.isUpdateTask)
        assertFalse(MaintenanceTask.PACKAGE_REFRESH.needsUpdateConfirmation)
        for (task in listOf(MaintenanceTask.UPDATE, MaintenanceTask.UPDATE_AND_UPGRADE, MaintenanceTask.FULL_UPGRADE)) {
            assertTrue(task.isUpdateTask)
            assertTrue(task.needsUpdateConfirmation)
        }
        assertFalse(MaintenanceTask.BBR.isUpdateTask)
        assertFalse(MaintenanceTask.BBR.needsUpdateConfirmation)
    }

    @Test
    fun updateOverviewSeparatesFreshCachedUnknownAndDeferredCounts() {
        val cached = UpdateCountSnapshot(23, 1_700_000_000L)
        val state = rootState().copy(updatesAvailable = 6, updateSimulationKnown = true,
            installableUpdates = 0, phasedUpdates = 4, keptBackUpdates = 2,
            securityUpdates = 1, updateDownloadBytes = 1234)
        val fresh = UpdateOverview.from(state, UpdateCountSnapshot(6, 1_700_000_001L), false, false, false)
        assertEquals(UpdateOverviewKind.AVAILABLE, fresh.kind)
        assertEquals(6, fresh.count)
        assertEquals(0, fresh.installable)
        assertEquals(6, fresh.deferred)
        assertEquals(1, fresh.security)
        assertEquals(1234L, fresh.downloadBytes)
        assertEquals(true, fresh.rebootRequired)
        assertEquals(1_700_000_001L, fresh.checkedAt)
        assertFalse(fresh.canUpgrade)
        val unknownInstallable = UpdateOverview.from(state.copy(updateSimulationKnown = false, installableUpdates = null), null, false, false, false)
        assertFalse(unknownInstallable.canUpgrade)
        val stale = UpdateOverview.from(state, cached, false, true, true)
        assertEquals(UpdateOverviewKind.STALE, stale.kind)
        assertEquals(23, stale.count)
        assertNull(stale.installable)
        assertNull(stale.security)
        assertNull(stale.downloadBytes)
        assertEquals(UpdateOverviewKind.FAILED, UpdateOverview.from(null, null, false, true, false).kind)
        assertEquals(UpdateOverviewKind.UNKNOWN, UpdateOverview.from(null, null, false, false, false).kind)
        val checking = UpdateOverview.from(null, cached, true, false, true)
        assertEquals(UpdateOverviewKind.CHECKING, checking.kind)
        assertEquals(23, checking.count)
        val upToDate = UpdateOverview.from(state.copy(updatesAvailable = 0, installableUpdates = null), null, false, false, false)
        assertEquals(UpdateOverviewKind.UP_TO_DATE, upToDate.kind)
        assertEquals(0, upToDate.installable)
        assertFalse(upToDate.canUpgrade)
    }

    @Test
    fun updateResultsDistinguishRefreshNoOpSuccessAndUnknown() {
        val before = rootState().copy(updatesAvailable = 3)
        val after = rootState().copy(updatesAvailable = 0)
        val refresh = MaintenanceFeedback.result(MaintenanceTask.PACKAGE_REFRESH, true, before, after, 11)
        assertEquals("آپدیت انجام شد", MaintenanceFeedback.updateResultTitle(MaintenanceTask.PACKAGE_REFRESH, refresh, ""))
        assertEquals("در حال آپدیت؛ بدون نصب یا آپگرید", MaintenanceFeedback.phase(MaintenanceTask.PACKAGE_REFRESH, ""))
        assertEquals("آپدیت انجام شد؛ چیزی نصب نشد", MaintenanceFeedback.phase(MaintenanceTask.PACKAGE_REFRESH, "[mrm] package lists refreshed; nothing installed"))
        val upgraded = MaintenanceFeedback.result(MaintenanceTask.UPDATE, true, before, after, 11)
        assertEquals("سرور به‌روز است", MaintenanceFeedback.updateResultTitle(MaintenanceTask.UPDATE, upgraded, "0 upgraded"))
        val noOp = MaintenanceFeedback.result(MaintenanceTask.UPDATE, true, before, before, 11)
        assertEquals("بسته‌ای برای نصب نبود", MaintenanceFeedback.updateResultTitle(MaintenanceTask.UPDATE, noOp, "0 upgraded, 0 newly installed"))
        val changedButNoInstall = MaintenanceFeedback.result(MaintenanceTask.UPDATE, true,
            before.copy(updatePackages = listOf(PendingUpdate("old")), updatesAvailable = 1),
            before.copy(updatePackages = listOf(PendingUpdate("new")), updatesAvailable = 1), 11)
        assertEquals("بسته‌ای برای نصب نبود", MaintenanceFeedback.updateResultTitle(MaintenanceTask.UPDATE, changedButNoInstall, "0 upgraded, 0 newly installed"))
        val unknown = MaintenanceFeedback.result(MaintenanceTask.UPDATE, false, before, null, 11, unknown = true)
        assertTrue(unknown.unknown)
        assertEquals("نتیجه هنوز معلوم نیست", MaintenanceFeedback.updateResultTitle(MaintenanceTask.UPDATE, unknown, ""))
        val failed = MaintenanceFeedback.result(MaintenanceTask.UPDATE, false, before, null, 11, 100)
        assertEquals("عملیات ناموفق بود", MaintenanceFeedback.updateResultTitle(MaintenanceTask.UPDATE, failed, ""))
    }

    @Test
    fun probeParsesSnapshot() {
        val state = MaintenanceProbe.parse(
            """
            os=Ubuntu 24.04.5 LTS
            pkg=apt
            uid=0
            sudo=1
            updates=3
            update_security=1
            update_download_bytes=123456
            update_package=openssl|noble-security|3.0.13-0ubuntu3.5|1
            update_package=nginx|noble-updates|1.24.0-2ubuntu7.1|0
            update_package=linux-image-generic|noble-updates|6.8.0-51.52|0
            failed_services=2
            tunnel_units=3
            active_tunnel_units=2
            backup_epoch=1766000000
            backup_checked=1
            reboot=1
            cc=cubic
            qdisc=fq_codel
            bbr_available=1
            mrm_bbr=0
            mrm_bbr_backup=0
            mrm_bbr_unsafe=0
            swap_kb=0
            disk_free_kb=52428800
            f2b_installed=0
            f2b_active=0
            ufw_installed=1
            ufw_active=0
            mrm_ssh=0
            unattended=0
            ntp=no
            ntp_enabled=0
            time_available=1
            tz=Europe/Berlin
            server_epoch=1766003600
            journal=1.2G
            mrm_journal=0
            docker=Docker version 27.0.0
            ports=22,8000,2097,
            """.trimIndent()
        )
        assertEquals("apt", state.packageManager)
        assertTrue(state.canElevate)
        assertEquals(3, state.updatesAvailable)
        assertEquals(1, state.securityUpdates)
        assertEquals(123456L, state.updateDownloadBytes)
        assertEquals(
            listOf("openssl", "nginx", "linux-image-generic"),
            state.updatePackages.map { it.name }
        )
        assertEquals(true, state.updatePackages.first().security)
        assertEquals("noble-security", state.updatePackages.first().suite)
        assertEquals(2, state.failedServiceCount)
        assertEquals(3, state.tunnelUnitCount)
        assertEquals(2, state.activeTunnelUnitCount)
        assertEquals(1766000000L, state.newestBackupEpochSeconds)
        assertTrue(state.backupChecked)
        assertEquals(true, state.rebootRequired)
        assertEquals("cubic", state.congestionControl)
        assertEquals("fq_codel", state.defaultQdisc)
        assertEquals(true, state.bbrAvailable)
        assertEquals(false, state.bbrBackupPresent)
        assertEquals(false, state.bbrConfigUnsafe)
        assertEquals(false, state.timeSyncActive)
        assertEquals(false, state.ntpEnabled)
        assertEquals(true, state.timeSyncAvailable)
        assertEquals("Europe/Berlin", state.timezone)
        assertEquals(1766003600L, state.serverClockEpochSeconds)
        assertEquals(setOf(22, 8000, 2097), state.listeningTcpPorts)
    }

    @Test
    fun unknownUpdateDetailsStayUnknown() {
        val state = MaintenanceProbe.parse(
            """
            pkg=apt
            updates=29
            update_security=
            update_download_bytes=
            update_package=bad name|noble-security|1.0|1
            """.trimIndent()
        )
        assertEquals(29, state.updatesAvailable)
        assertNull(state.securityUpdates)
        assertNull(state.updateDownloadBytes)
        assertTrue(state.updatePackages.isEmpty())
        assertTrue(MaintenanceProbe.command.contains("apt list --upgradable"))
        assertTrue(MaintenanceProbe.command.contains("apt-cache show"))
    }

    @Test
    fun probeIsReadOnly() {
        val cmd = MaintenanceProbe.command
        for (banned in listOf(
            "apt-get update", "apt-get install", "dnf -y", "systemctl restart",
            "systemctl enable", "ufw enable", "rm -", "sed -i", "sysctl -w"
        )) {
            assertFalse("probe must stay read-only: $banned", cmd.contains(banned))
        }
    }

    @Test
    fun updateHintsSeparateKnownNoOpsFromUnknownStateAndCombinedRefresh() {
        val empty = rootState().copy(updatesAvailable = 0, installableUpdates = 0, keptBackUpdates = 0, phasedUpdates = 0)
        assertEquals(UpdateTaskHint.NO_PACKAGES, MaintenanceTask.UPDATE.updateHint(empty))
        assertNotNull(MaintenanceTask.UPDATE.blocker(empty))
        assertEquals(UpdateTaskHint.NONE, MaintenanceTask.UPDATE.updateHint(rootState()))
        assertEquals(UpdateTaskHint.NONE, MaintenanceTask.UPDATE.updateHint(null))
        val unknown = rootState().copy(updatesAvailable = null)
        assertEquals(UpdateTaskHint.NONE, MaintenanceTask.UPDATE.updateHint(unknown))
        assertTrue(MaintenanceTask.UPDATE.blocker(unknown)?.contains("معلوم نیست") == true)
        assertNull(MaintenanceTask.UPDATE_AND_UPGRADE.blocker(unknown))
        assertEquals(UpdateTaskHint.NONE, MaintenanceTask.UPDATE.updateHint(empty.copy(packageManager = null)))
        assertEquals(UpdateTaskHint.NONE, MaintenanceTask.UPDATE.updateHint(empty.copy(isRoot = false, passwordlessSudo = false)))
        assertEquals(UpdateTaskHint.NONE, MaintenanceTask.UPDATE_AND_UPGRADE.updateHint(empty))
        assertNull(MaintenanceTask.UPDATE_AND_UPGRADE.blocker(empty))
        assertEquals(UpdateTaskHint.FULL_NOT_NEEDED, MaintenanceTask.FULL_UPGRADE.updateHint(empty))
        assertEquals(UpdateTaskHint.FULL_NOT_NEEDED, MaintenanceTask.FULL_UPGRADE.updateHint(empty.copy(keptBackUpdates = null)))
        assertEquals(UpdateTaskHint.NONE, MaintenanceTask.FULL_UPGRADE.updateHint(rootState()))
        assertEquals("نامعلوم", MaintenanceTask.FULL_UPGRADE.stateLabel(rootState()))
        assertTrue(MaintenanceTask.FULL_UPGRADE.blocker(rootState())?.contains("معلوم نیست") == true)
        assertEquals(UpdateTaskHint.NONE, MaintenanceTask.FULL_UPGRADE.updateHint(empty.copy(updatesAvailable = 2, keptBackUpdates = null, phasedUpdates = 2)))
        assertEquals(UpdateTaskHint.NONE, MaintenanceTask.FULL_UPGRADE.updateHint(empty.copy(keptBackUpdates = 2)))
        assertEquals(UpdateTaskHint.NONE, MaintenanceTask.FULL_UPGRADE.updateHint(empty.copy(packageManager = "dnf")))
        assertEquals(UpdateTaskHint.NONE, MaintenanceTask.FULL_UPGRADE.updateHint(empty.copy(packageManager = null)))
        assertEquals("نامعلوم", MaintenanceTask.FULL_UPGRADE.stateLabel(empty.copy(packageManager = null)))
        assertEquals(UpdateTaskHint.NONE, MaintenanceTask.FULL_UPGRADE.updateHint(empty.copy(isRoot = false, passwordlessSudo = false)))
        val deferred = rootState().copy(updateSimulationKnown = true, installableUpdates = 0, phasedUpdates = 2, keptBackUpdates = 0)
        assertEquals(UpdateTaskHint.DEFERRED_ONLY, MaintenanceTask.UPDATE.updateHint(deferred))
        assertNotNull(MaintenanceTask.UPDATE.blocker(deferred))
        assertEquals(UpdateTaskHint.NONE, MaintenanceTask.UPDATE_AND_UPGRADE.updateHint(deferred))
        assertNull(MaintenanceTask.UPDATE_AND_UPGRADE.blocker(deferred))
        assertEquals(UpdateTaskHint.FULL_PHASED, MaintenanceTask.FULL_UPGRADE.updateHint(deferred))
        assertNotNull(MaintenanceTask.FULL_UPGRADE.blocker(deferred))
    }

    @Test
    fun optimizationTasksRequireConfirmationAndDoNotOverwriteExternalBbr() {
        assertTrue(MaintenanceTask.BBR.isOptimizeTask)
        assertTrue(MaintenanceTask.TIME_SYNC.isOptimizeTask)
        assertTrue(MaintenanceTask.BBR.needsOptimizeConfirmation)
        assertTrue(MaintenanceTask.TIME_SYNC.needsOptimizeConfirmation)
        assertFalse(MaintenanceTask.UPDATE.needsOptimizeConfirmation)
        val state = rootState()
        assertEquals(OptimizationHint.NONE, MaintenanceTask.BBR.optimizationHint(state))
        assertNull(MaintenanceTask.BBR.blocker(state))
        val external = state.copy(congestionControl = "bbr", mrmBbrApplied = false)
        assertEquals(OptimizationHint.BBR_EXTERNAL, MaintenanceTask.BBR.optimizationHint(external))
        assertEquals("وضعیت BBR", MaintenanceTask.BBR.actionLabel(external))
        assertTrue(MaintenanceTask.BBR.blocker(external)?.contains("تنظیمش مال این اپ نیست") == true)
        val owned = external.copy(mrmBbrApplied = true)
        assertEquals(OptimizationHint.NONE, MaintenanceTask.BBR.optimizationHint(owned))
        assertNull(MaintenanceTask.BBR.blocker(owned))
        assertEquals("خاموش کردن BBR", MaintenanceTask.BBR.actionLabel(owned))
        assertEquals("حذف تنظیم BBR", MaintenanceTask.BBR.actionLabel(owned.copy(congestionControl = "cubic")))
        assertEquals("تنظیم اپ هست؛ وضعیت فعال بودن نامعلوم", MaintenanceTask.BBR.stateLabel(owned.copy(congestionControl = null)))
        val unsupported = state.copy(bbrAvailable = false)
        assertEquals(OptimizationHint.BBR_UNSUPPORTED, MaintenanceTask.BBR.optimizationHint(unsupported))
        assertNotNull(MaintenanceTask.BBR.blocker(unsupported))
        val unsafe = owned.copy(bbrConfigUnsafe = true)
        assertEquals(OptimizationHint.BBR_UNSAFE, MaintenanceTask.BBR.optimizationHint(unsafe))
        assertNotNull(MaintenanceTask.BBR.blocker(unsafe))
        assertEquals(OptimizationHint.NONE, MaintenanceTask.BBR.optimizationHint(state.copy(bbrAvailable = null, congestionControl = null)))
        assertNull(MaintenanceTask.BBR.blocker(state.copy(bbrAvailable = null)))
        assertEquals(OptimizationHint.NONE, MaintenanceTask.BBR.optimizationHint(state.copy(isRoot = false, passwordlessSudo = false)))
    }

    @Test
    fun timeSyncSeparatesEnabledSynchronizedUnsupportedAndUnknown() {
        val state = rootState()
        assertEquals("NTP خاموش است", MaintenanceTask.TIME_SYNC.stateLabel(state))
        assertEquals(OptimizationHint.NONE, MaintenanceTask.TIME_SYNC.optimizationHint(state))
        assertNull(MaintenanceTask.TIME_SYNC.blocker(state))
        val enabled = state.copy(ntpEnabled = true)
        assertEquals("NTP روشن است؛ هنوز همگام نیست", MaintenanceTask.TIME_SYNC.stateLabel(enabled))
        assertNull(MaintenanceTask.TIME_SYNC.blocker(enabled))
        val synced = enabled.copy(timeSyncActive = true)
        assertEquals(OptimizationHint.TIME_SYNCED, MaintenanceTask.TIME_SYNC.optimizationHint(synced))
        assertNotNull(MaintenanceTask.TIME_SYNC.blocker(synced))
        assertEquals("همگام است", MaintenanceTask.TIME_SYNC.stateLabel(synced))
        val syncedButDisabled = state.copy(timeSyncActive = true, ntpEnabled = false)
        assertEquals(OptimizationHint.NONE, MaintenanceTask.TIME_SYNC.optimizationHint(syncedButDisabled))
        assertNull(MaintenanceTask.TIME_SYNC.blocker(syncedButDisabled))
        assertEquals("همگام است؛ NTP خاموش است", MaintenanceTask.TIME_SYNC.stateLabel(syncedButDisabled))
        assertEquals(OptimizationOutcome.UNCHANGED, MaintenanceFeedback.result(MaintenanceTask.TIME_SYNC, true, state, syncedButDisabled, 8).optimizationOutcome)
        val unsupported = state.copy(timeSyncAvailable = false)
        assertEquals(OptimizationHint.TIME_UNSUPPORTED, MaintenanceTask.TIME_SYNC.optimizationHint(unsupported))
        assertNotNull(MaintenanceTask.TIME_SYNC.blocker(unsupported))
        assertEquals("ابزار همگام‌سازی پیدا نشد", MaintenanceTask.TIME_SYNC.stateLabel(unsupported))
        assertEquals(OptimizationHint.NONE, MaintenanceTask.TIME_SYNC.optimizationHint(state.copy(ntpEnabled = null, timeSyncActive = null, timeSyncAvailable = null)))
        assertEquals("نامعلوم", MaintenanceTask.TIME_SYNC.stateLabel(state.copy(ntpEnabled = null, timeSyncActive = null, timeSyncAvailable = null)))
        assertTrue(MaintenanceTask.TIME_SYNC.confirmationDetails(enabled)?.contains("Europe/Berlin") == true)
        assertTrue(MaintenanceTask.TIME_SYNC.risk.contains("منطقهٔ زمانی عوض نمی‌شود"))
        val parsed = MaintenanceProbe.parse("cc=not valid!\nqdisc=bad value\nntp=true\nntp_enabled=1\ntime_available=0")
        assertNull(parsed.congestionControl)
        assertNull(parsed.defaultQdisc)
        assertEquals(true, parsed.timeSyncActive)
        assertEquals(true, parsed.ntpEnabled)
        assertEquals(false, parsed.timeSyncAvailable)
    }

    @Test
    fun optimizationProbeAndScriptsHaveValidBashSyntax() {
        assumeTrue(File("/bin/bash").exists())
        for (script in listOf(MaintenanceProbe.command,
            MaintenanceRun.script(MaintenanceTask.BBR, rootState(), 22),
            MaintenanceRun.script(MaintenanceTask.BBR, rootState().copy(mrmBbrApplied = true), 22),
            MaintenanceRun.script(MaintenanceTask.TIME_SYNC, rootState(), 22),
            // 1.4.44: mirror/restore/ayeneh bodies use the § shell
            // placeholder; syntax-check the generated scripts too,
            // not only their expected marker strings.
            MaintenanceRun.script(MaintenanceTask.APT_MIRROR, rootState(), 22),
            MaintenanceRun.script(MaintenanceTask.APT_MIRROR_RESTORE, rootState(), 22),
            MaintenanceRun.script(MaintenanceTask.AYENEH, rootState(), 22),
            // 1.4.52 optimize stage 1 bodies.
            MaintenanceRun.script(MaintenanceTask.DNS_SHECAN, rootState(), 22),
            MaintenanceRun.script(MaintenanceTask.DNS_SPEED_TEST, rootState(), 22),
            MaintenanceRun.script(MaintenanceTask.DNS_RESTORE, rootState(), 22),
            MaintenanceRun.script(MaintenanceTask.NET_PROFILE, rootState(), 22),
            MaintenanceRun.script(
                MaintenanceTask.NET_PROFILE,
                rootState().copy(mrmNetProfileApplied = true), 22
            ),
            MaintenanceRun.script(MaintenanceTask.NOFILE_LIMIT, rootState(), 22),
            MaintenanceRun.script(
                MaintenanceTask.NOFILE_LIMIT,
                rootState().copy(mrmNofileApplied = true), 22
            ),
            MaintenanceRun.script(MaintenanceTask.ZRAM, rootState(), 22),
            MaintenanceRun.script(
                MaintenanceTask.ZRAM,
                rootState().copy(mrmZramApplied = true), 22
            ))) {
            val process = ProcessBuilder("bash", "-n").redirectErrorStream(true).start()
            process.outputStream.bufferedWriter().use { it.write(script) }
            val output = process.inputStream.bufferedReader().readText()
            assertEquals(output, 0, process.waitFor())
        }
    }

    @Test
    fun optimizationFeedbackDoesNotCallEnabledSynchronizedOrLegacyUndoComplete() {
        val state = rootState()
        val applied = state.copy(congestionControl = "bbr", mrmBbrApplied = true, bbrBackupPresent = true)
        val verified = MaintenanceFeedback.result(MaintenanceTask.BBR, true, state, applied, 8)
        assertEquals(OptimizationOutcome.VERIFIED, verified.optimizationOutcome)
        assertEquals("BBR فعال شد", MaintenanceFeedback.optimizationTitle(MaintenanceTask.BBR, verified, state))
        val restored = MaintenanceFeedback.result(MaintenanceTask.BBR, true, applied, state, 8)
        assertEquals(OptimizationOutcome.VERIFIED, restored.optimizationOutcome)
        assertEquals("BBR خاموش شد", MaintenanceFeedback.optimizationTitle(MaintenanceTask.BBR, restored, applied))
        val legacy = MaintenanceFeedback.result(MaintenanceTask.BBR, true, applied, state.copy(congestionControl = "bbr"), 8)
        assertEquals(OptimizationOutcome.PENDING, legacy.optimizationOutcome)
        assertEquals("تنظیم حذف شد؛ BBR هنوز فعال است", MaintenanceFeedback.optimizationTitle(MaintenanceTask.BBR, legacy, applied))
        val bbrUnchanged = MaintenanceFeedback.result(MaintenanceTask.BBR, true, state, state, 8)
        assertEquals(OptimizationOutcome.UNCHANGED, bbrUnchanged.optimizationOutcome)
        val noProbe = MaintenanceFeedback.result(MaintenanceTask.BBR, true, state, null, 8)
        assertEquals(OptimizationOutcome.UNVERIFIED, noProbe.optimizationOutcome)
        val timeout = MaintenanceFeedback.result(MaintenanceTask.TIME_SYNC, false, state, null, 8, unknown = true)
        assertEquals(OptimizationOutcome.UNVERIFIED, timeout.optimizationOutcome)
        assertEquals("نتیجه هنوز معلوم نیست", MaintenanceFeedback.optimizationTitle(MaintenanceTask.TIME_SYNC, timeout, state))
        val failed = MaintenanceFeedback.result(MaintenanceTask.TIME_SYNC, false, state, state, 8, 11)
        assertEquals(OptimizationOutcome.FAILED, failed.optimizationOutcome)
        val pending = MaintenanceFeedback.result(MaintenanceTask.TIME_SYNC, true, state, state.copy(ntpEnabled = true), 8)
        assertEquals(OptimizationOutcome.PENDING, pending.optimizationOutcome)
        assertEquals("NTP روشن شد؛ هنوز همگام نیست", MaintenanceFeedback.optimizationTitle(MaintenanceTask.TIME_SYNC, pending, state))
        val synced = MaintenanceFeedback.result(MaintenanceTask.TIME_SYNC, true, state, state.copy(ntpEnabled = true, timeSyncActive = true), 8)
        assertEquals(OptimizationOutcome.VERIFIED, synced.optimizationOutcome)
        assertEquals("ساعت همگام شد", MaintenanceFeedback.optimizationTitle(MaintenanceTask.TIME_SYNC, synced, state))
        assertEquals(OptimizationOutcome.UNCHANGED, MaintenanceFeedback.result(MaintenanceTask.TIME_SYNC, true, state, state, 8).optimizationOutcome)
        assertEquals("NTP روشن شد؛ در انتظار همگام شدن ساعت", MaintenanceFeedback.phase(MaintenanceTask.TIME_SYNC, "[mrm] NTP enabled; waiting for synchronization"))
        assertEquals("ساعت با NTP همگام شد", MaintenanceFeedback.phase(MaintenanceTask.TIME_SYNC, "[mrm] clock synchronized"))
        assertEquals(0.65f, MaintenanceFeedback.progress(MaintenanceTask.TIME_SYNC, "[mrm] NTP enabled; waiting for synchronization"))
        assertEquals("BBR فعال و تأیید شد", MaintenanceFeedback.phase(MaintenanceTask.BBR, "[mrm] BBR enabled and verified\nbbr"))
    }

    @Test
    fun blockersAreHonest() {
        val noAccess = rootState().copy(isRoot = false, passwordlessSudo = false)
        for (task in MaintenanceTask.entries) {
            assertNotNull("$task must block without root/sudo", task.blocker(noAccess))
        }
        val state = rootState()
        assertNull(MaintenanceTask.UPDATE.blocker(state))
        assertNull(MaintenanceTask.DOCKER_CLEANUP.blocker(state))
        assertNotNull(
            MaintenanceTask.DOCKER_CLEANUP.blocker(state.copy(dockerVersion = null))
        )
        assertNotNull(
            MaintenanceTask.SWAP.blocker(state.copy(swapTotalKb = 2L * 1024 * 1024))
        )
        assertNotNull(
            MaintenanceTask.SWAP.blocker(state.copy(diskFreeKb = 1024))
        )
        assertNotNull(
            MaintenanceTask.TIME_SYNC.blocker(state.copy(timeSyncActive = true, ntpEnabled = true))
        )
        assertNotNull(
            MaintenanceTask.UPDATE.blocker(state.copy(packageManager = null))
        )
    }

    @Test
    fun timeScriptChecksRealSyncAndUsesOnlyAvailableServices() {
        val script = MaintenanceRun.script(MaintenanceTask.TIME_SYNC, rootState(), 22)
        assertTrue(script.contains("timedatectl set-ntp true"))
        assertTrue(script.contains("chronyd.service chrony.service systemd-timesyncd.service ntp.service ntpd.service openntpd.service"))
        assertTrue(script.contains("systemctl cat"))
        assertTrue(script.contains("systemctl enable --now"))
        assertTrue(script.contains("NTPSynchronized"))
        assertTrue(script.contains("NTP enabled but clock not synchronized yet"))
        assertTrue(script.contains("clock synchronized"))
        assertFalse(script.contains("timedatectl set-timezone"))
        assertFalse(script.contains("apt-get install"))
        assertTrue(MaintenanceProbe.command.contains("ntp_enabled="))
        assertTrue(MaintenanceProbe.command.contains("time_available="))
        assertTrue(MaintenanceProbe.command.contains("System clock synchronized"))
        assertTrue(MaintenanceProbe.command.contains("|| [ \"${'$'}ntp_sync\" = no ]"))
    }

    @Test
    fun scriptsAreDetachedAndSafe() {
        val state = rootState()
        for (task in MaintenanceTask.entries) {
            val script = MaintenanceRun.script(task, state, sshPort = 22)
            assertTrue(script.contains("echo running >"))
            assertTrue(script.contains("failed:"))
            assertFalse(script.contains("rm -rf /"))
            val launch = MaintenanceRun.launchSpec(task, state, sshPort = 22)
            assertTrue(launch.command.contains("nohup"))
            assertTrue(launch.stdin.isEmpty())
            assertTrue(MaintenanceRun.pollCommand(task).contains("---LOG---"))
        }
        val update = MaintenanceRun.script(MaintenanceTask.UPDATE, state, 22)
        assertTrue(update.contains("DEBIAN_FRONTEND=noninteractive"))
        assertTrue(update.contains("--force-confold"))
        assertFalse(update.contains("dist-upgrade"))
        // Drawer split (2026-12-25): upgrade alone is apt upgrade only;
        // the combined task refreshes lists first, then upgrades.
        assertFalse(update.contains("apt-get update"))
        val combined = MaintenanceRun.script(
            MaintenanceTask.UPDATE_AND_UPGRADE, state, 22
        )
        assertTrue(combined.indexOf("apt-get update") in
            0 until combined.indexOf("apt-get -y"))
    }

    @Test
    fun ufwAllowsSshAndListeningPortsBeforeEnabling() {
        val script = MaintenanceRun.script(MaintenanceTask.UFW, rootState(), sshPort = 2222)
        val allowSsh = script.indexOf("ufw allow 2222/tcp")
        val enable = script.indexOf("ufw --force enable")
        assertTrue(allowSsh in 0 until enable)
        assertTrue(script.contains("ss -tlnH"))
        assertTrue(script.contains("ss -ulnH"))
        // Undo path only disables; rules stay.
        val undo = MaintenanceRun.script(
            MaintenanceTask.UFW, rootState().copy(ufwActive = true), sshPort = 22
        )
        assertTrue(undo.contains("ufw --force disable"))
        assertFalse(undo.contains("--force enable"))
    }

    @Test
    fun sshHardeningNeverLocksOutPasswordLogin() {
        val script = MaintenanceRun.script(MaintenanceTask.SSH_HARDEN, rootState(), 22)
        assertFalse(script.contains("PasswordAuthentication"))
        assertFalse(script.contains("PermitRootLogin"))
        assertTrue(script.contains("00-mrm-hardening.conf"))
        assertTrue(script.contains("sshd -T"))
        assertTrue(script.contains("sshd -t"))
        assertTrue(script.contains("rolled back"))
    }

    @Test
    fun togglesAreReversibleDropIns() {
        val applied = rootState().copy(
            mrmBbrApplied = true, congestionControl = "bbr",
            mrmSshHardening = true, mrmJournalLimit = true
        )
        val undo = MaintenanceRun.script(MaintenanceTask.BBR, applied, 22)
        assertTrue(undo.contains("rm -f /etc/sysctl.d/99-mrm-bbr.conf"))
        assertTrue(undo.contains("net.ipv4.tcp_congestion_control=${'$'}old_cc"))
        assertTrue(undo.contains("previous network values unknown; no live value changed"))
        assertFalse(undo.contains("net.ipv4.tcp_congestion_control=cubic"))
        assertFalse(undo.contains("net.core.default_qdisc=fq_codel"))
        val apply = MaintenanceRun.script(MaintenanceTask.BBR, rootState(), 22)
        assertTrue(apply.contains("tcp_available_congestion_control"))
        assertTrue(apply.contains("99-mrm-bbr.conf.mrm-backup"))
        assertTrue(apply.contains("BBR already active outside our config; nothing changed"))
        assertTrue(apply.contains("rolled back"))
        assertTrue(apply.contains("[ -L /etc/sysctl.d ]"))
        assertTrue(
            MaintenanceRun.script(MaintenanceTask.JOURNAL, applied, 22)
                .contains("rm -f /etc/systemd/journald.conf.d/99-mrm.conf")
        )
        assertEquals("خاموش کردن BBR", MaintenanceTask.BBR.actionLabel(applied))
    }

    @Test
    fun optimizeStageOneDnsProvidersAndCustomParsing() {
        assertEquals(8, DnsProviders.providers.size)
        assertEquals(
            listOf("178.22.122.100", "185.51.200.2"),
            DnsProviders.serversFor(MaintenanceTask.DNS_SHECAN)
        )
        assertEquals(
            listOf("9.9.9.9", "149.112.112.112"),
            DnsProviders.serversFor(MaintenanceTask.DNS_QUAD9)
        )
        assertEquals(
            MaintenanceTask.DNS_CLOUDFLARE,
            DnsProviders.matchingTask(listOf("1.1.1.1", "1.0.0.1"))
        )
        assertNull(DnsProviders.matchingTask(listOf("8.8.8.8", "1.1.1.1")))
        assertEquals(
            listOf("1.1.1.1", "1.0.0.1"),
            DnsProviders.parseCustom("1.1.1.1, 1.0.0.1")
        )
        assertTrue(DnsProviders.parseCustom("999.1.1.1").isEmpty())
        assertTrue(DnsProviders.parseCustom("example.com").isEmpty())
        assertTrue(DnsProviders.parseCustom("1.1.1.1 8.8.8.8 9.9.9.9").isEmpty())
        assertTrue(MaintenanceTask.DNS_SHECAN.isDnsTask)
        assertTrue(MaintenanceTask.DNS_SHECAN.isOptimizeTask)
        assertTrue(MaintenanceTask.NET_PROFILE.needsOptimizeConfirmation)
        assertTrue(MaintenanceTask.ZRAM.needsOptimizeConfirmation)
        // Already on that DNS: explained, no pointless confirmation.
        val onShecan = rootState().copy(
            dnsServers = listOf("178.22.122.100", "185.51.200.2")
        )
        assertEquals(
            OptimizationHint.DNS_ALREADY,
            MaintenanceTask.DNS_SHECAN.optimizationHint(onShecan)
        )
        assertEquals(
            OptimizationHint.NONE,
            MaintenanceTask.DNS_GOOGLE.optimizationHint(onShecan)
        )
        // Custom DNS with nothing entered fails closed.
        DnsProviders.customServers = emptyList()
        assertNotNull(MaintenanceTask.DNS_CUSTOM.blocker(rootState()))
        assertNotNull(MaintenanceTask.DNS_RESTORE.blocker(rootState()))
        assertNull(
            MaintenanceTask.DNS_RESTORE.blocker(
                rootState().copy(mrmDnsBackup = true)
            )
        )
    }

    @Test
    fun optimizeStageOneScriptsAreReversibleAndVerified() {
        val dns = MaintenanceRun.script(MaintenanceTask.DNS_SHECAN, rootState(), 22)
        assertTrue(dns.contains("178.22.122.100 185.51.200.2"))
        assertTrue(dns.contains("/var/backups/mrm/dns-original"))
        assertTrue(dns.contains("dns test failed; rolling back"))
        assertTrue(dns.contains("99-mrm-dns.conf"))
        val speed = MaintenanceRun.script(
            MaintenanceTask.DNS_SPEED_TEST, rootState(), 22
        )
        assertTrue(speed.contains("dns speed shecan 178.22.122.100"))
        assertTrue(speed.contains("dns speed quad9 9.9.9.9"))
        assertFalse(speed.contains("resolv.conf.mrm-applied"))
        val net = MaintenanceRun.script(MaintenanceTask.NET_PROFILE, rootState(), 22)
        assertTrue(net.contains("net.core.rmem_max=67108864"))
        assertTrue(net.contains("net.ipv4.tcp_keepalive_time=600"))
        assertTrue(net.contains("99-mrm-netprofile.conf.mrm-backup"))
        val netUndo = MaintenanceRun.script(
            MaintenanceTask.NET_PROFILE,
            rootState().copy(mrmNetProfileApplied = true), 22
        )
        assertTrue(netUndo.contains("previous values restored"))
        val nofile = MaintenanceRun.script(
            MaintenanceTask.NOFILE_LIMIT, rootState(), 22
        )
        assertTrue(nofile.contains("DefaultLimitNOFILE=1048576"))
        assertTrue(nofile.contains("fs.file-max=2097152"))
        val zram = MaintenanceRun.script(MaintenanceTask.ZRAM, rootState(), 22)
        assertTrue(zram.contains("swapon -p 100 /dev/zram0"))
        assertTrue(zram.contains("mrm-zram.service"))
        assertTrue(zram.contains("zram already active outside our config"))
        val zramUndo = MaintenanceRun.script(
            MaintenanceTask.ZRAM,
            rootState().copy(mrmZramApplied = true), 22
        )
        assertTrue(zramUndo.contains("swapoff /dev/zram0"))
        assertTrue(zramUndo.contains("rm -f /etc/systemd/system/mrm-zram.service"))
        // External zram is never touched, like external BBR.
        val external = rootState().copy(zramActive = true, mrmZramApplied = false)
        assertEquals(
            OptimizationHint.ZRAM_EXTERNAL,
            MaintenanceTask.ZRAM.optimizationHint(external)
        )
        assertNotNull(MaintenanceTask.ZRAM.blocker(external))
    }

    @Test
    fun optimizeStageOneOutcomesUseFreshProbeEvidence() {
        val before = rootState().copy(dnsServers = listOf("8.8.8.8"))
        val afterDns = before.copy(
            dnsServers = listOf("178.22.122.100", "185.51.200.2"),
            mrmDnsApplied = true
        )
        assertEquals(
            OptimizationOutcome.VERIFIED,
            MaintenanceFeedback.result(
                MaintenanceTask.DNS_SHECAN, true, before, afterDns, 5
            ).optimizationOutcome
        )
        assertEquals(
            OptimizationOutcome.UNCHANGED,
            MaintenanceFeedback.result(
                MaintenanceTask.DNS_SHECAN, true, before, before, 5
            ).optimizationOutcome
        )
        val afterNet = before.copy(
            mrmNetProfileApplied = true, tcpRmemMax = 67_108_864L
        )
        assertEquals(
            OptimizationOutcome.VERIFIED,
            MaintenanceFeedback.result(
                MaintenanceTask.NET_PROFILE, true, before, afterNet, 5
            ).optimizationOutcome
        )
        val afterZram = before.copy(mrmZramApplied = true, zramActive = true)
        assertEquals(
            OptimizationOutcome.VERIFIED,
            MaintenanceFeedback.result(
                MaintenanceTask.ZRAM, true, before, afterZram, 5
            ).optimizationOutcome
        )
        // Probe parses the new stage-1 fields.
        val parsed = MaintenanceProbe.parse(
            "dns_servers=1.1.1.1,1.0.0.1,\ndns_resolved=1\nmrm_dns=1\n" +
                "mrm_dns_backup=1\ntcp_rmem_max=67108864\nsomaxconn=8192\n" +
                "tcp_keepalive=600\nmrm_netprofile=1\nnofile_soft=1048576\n" +
                "file_max=2097152\nmrm_nofile=1\nmem_total_kb=4194304\n" +
                "zram_available=1\nzram_active=1\nzram_size_kb=2097152\n" +
                "zram_algo=lz4\nmrm_zram=1\n"
        )
        assertEquals(listOf("1.1.1.1", "1.0.0.1"), parsed.dnsServers)
        assertEquals(true, parsed.mrmDnsApplied)
        assertEquals(67_108_864L, parsed.tcpRmemMax)
        assertEquals(8192, parsed.somaxconn)
        assertEquals(1_048_576L, parsed.nofileSoftLimit)
        assertEquals(true, parsed.zramActive)
        assertEquals("lz4", parsed.zramAlgorithm)
        assertEquals(true, parsed.mrmZramApplied)
    }

    @Test
    fun optimizeStageTwoBlockersAreHonest() {
        val state = rootState()
        // Deep cleanup never runs without a fresh preview.
        assertNotNull(MaintenanceTask.DEEP_CLEANUP.blocker(state))
        assertNull(
            MaintenanceTask.DEEP_CLEANUP.blocker(
                state.copy(
                    diskPreviewEpochSeconds = 1_700_000_000,
                    diskPreviewTotalKb = 1024,
                    serverClockEpochSeconds = 1_700_000_100
                )
            )
        )
        assertNotNull(
            MaintenanceTask.DEEP_CLEANUP.blocker(
                state.copy(
                    diskPreviewEpochSeconds = 1_700_000_000,
                    serverClockEpochSeconds = 1_700_200_000
                )
            )
        )
        assertNotNull(
            MaintenanceTask.DOCKER_LOG_LIMIT.blocker(
                state.copy(dockerVersion = null)
            )
        )
        TelegramAlertConfig.clear()
        assertNotNull(MaintenanceTask.TELEGRAM_ALERTS.blocker(state))
        assertNotNull(MaintenanceTask.TELEGRAM_ALERT_TEST.blocker(state))
        assertNull(
            MaintenanceTask.TELEGRAM_ALERT_TEST.blocker(
                state.copy(mrmTelegramApplied = true)
            )
        )
        // Qdisc choice must not fight the app's BBR + fq pairing.
        assertNotNull(
            MaintenanceTask.QDISC_CAKE.blocker(
                state.copy(mrmBbrApplied = true, defaultInterface = "eth0")
            )
        )
        assertNull(
            MaintenanceTask.QDISC_FQ_CODEL.blocker(
                state.copy(defaultInterface = "eth0")
            )
        )
        assertNotNull(
            MaintenanceTask.RPS.blocker(
                state.copy(cpuCount = 1, defaultInterface = "eth0")
            )
        )
        assertEquals(
            OptimizationHint.RPS_SINGLE_CORE,
            MaintenanceTask.RPS.optimizationHint(
                state.copy(cpuCount = 1, defaultInterface = "eth0")
            )
        )
        // Conntrack ceiling scales with RAM and is clamped.
        assertEquals(65_536L, OptimizeStageTwo.conntrackTarget(512L * 1024))
        assertEquals(262_144L, OptimizeStageTwo.conntrackTarget(4L * 1024 * 1024))
        assertEquals(1_048_576L, OptimizeStageTwo.conntrackTarget(64L * 1024 * 1024))
        assertEquals(100, OptimizeStageTwo.swappinessTarget(true))
        assertEquals(10, OptimizeStageTwo.swappinessTarget(false))
        for (task in listOf(
            MaintenanceTask.SERVER_HEALTH_REPORT,
            MaintenanceTask.DISK_ANALYSIS,
            MaintenanceTask.DEEP_CLEANUP,
            MaintenanceTask.DOCKER_LOG_LIMIT,
            MaintenanceTask.CONNTRACK,
            MaintenanceTask.MONITORING,
            MaintenanceTask.TELEGRAM_ALERTS,
            MaintenanceTask.TELEGRAM_ALERT_TEST,
            MaintenanceTask.EARLYOOM,
            MaintenanceTask.NETWORK_DIAGNOSTICS,
            MaintenanceTask.RPS,
            MaintenanceTask.MSS_CLAMP,
            MaintenanceTask.QDISC_FQ_CODEL,
            MaintenanceTask.QDISC_CAKE,
            MaintenanceTask.QDISC_RESTORE
        )) {
            assertTrue("$task must be an optimize task", task.isOptimizeTask)
            assertTrue(
                "$task must need confirmation",
                task.needsOptimizeConfirmation
            )
        }
    }

    @Test
    fun optimizeStageTwoScriptsAreReversibleAndVerified() {
        val state = rootState().copy(
            memTotalKb = 4L * 1024 * 1024,
            defaultInterface = "eth0",
            cpuCount = 4
        )
        val health = MaintenanceRun.script(
            MaintenanceTask.SERVER_HEALTH_REPORT, state, 22
        )
        assertTrue(health.contains("health report complete"))
        assertTrue(health.contains("systemctl --failed"))
        assertTrue(health.contains("openssl x509"))
        assertTrue(health.contains("docker ps"))
        val analysis = MaintenanceRun.script(
            MaintenanceTask.DISK_ANALYSIS, state, 22
        )
        assertTrue(analysis.contains("disk-preview.env"))
        assertTrue(analysis.contains("deleted_open_kb"))
        assertFalse(analysis.contains("-delete"))
        val cleanup = MaintenanceRun.script(
            MaintenanceTask.DEEP_CLEANUP, state, 22
        )
        assertTrue(cleanup.contains("disk preview is stale"))
        assertTrue(cleanup.contains("autoremove --purge"))
        assertTrue(cleanup.contains("journalctl --vacuum-size=200M"))
        assertFalse(cleanup.contains("--volumes"))
        assertFalse(cleanup.contains("volume prune"))
        assertFalse(cleanup.contains("docker system prune"))
        val dockerLog = MaintenanceRun.script(
            MaintenanceTask.DOCKER_LOG_LIMIT, state, 22
        )
        assertTrue(dockerLog.contains("\"max-size\""))
        assertTrue(dockerLog.contains("10m"))
        assertTrue(dockerLog.contains("rolling back"))
        assertTrue(dockerLog.contains("docker-daemon-original.json"))
        val dockerUndo = MaintenanceRun.script(
            MaintenanceTask.DOCKER_LOG_LIMIT,
            state.copy(mrmDockerLogLimit = true), 22
        )
        assertTrue(dockerUndo.contains("previous daemon config restored"))
        val conntrack = MaintenanceRun.script(
            MaintenanceTask.CONNTRACK, state, 22
        )
        assertTrue(conntrack.contains("99-mrm-conntrack.conf"))
        assertTrue(conntrack.contains("conntrack ceiling enabled and verified"))
        val monitoring = MaintenanceRun.script(
            MaintenanceTask.MONITORING, state, 22
        )
        assertTrue(monitoring.contains("install vnstat"))
        assertTrue(monitoring.contains("mrm-monitor.timer"))
        assertTrue(monitoring.contains("OnUnitActiveSec=5min"))
        val monitoringUndo = MaintenanceRun.script(
            MaintenanceTask.MONITORING,
            state.copy(mrmMonitorApplied = true), 22
        )
        assertTrue(monitoringUndo.contains("vnstat data and history kept"))
        val earlyoom = MaintenanceRun.script(
            MaintenanceTask.EARLYOOM, state, 22
        )
        assertTrue(earlyoom.contains("install earlyoom"))
        assertTrue(earlyoom.contains("--avoid"))
        assertTrue(earlyoom.contains("sshd"))
        assertTrue(earlyoom.contains("99-mrm-swappiness.conf"))
        assertTrue(earlyoom.contains("systemd-oomd"))
        val diagnostics = MaintenanceRun.script(
            MaintenanceTask.NETWORK_DIAGNOSTICS, state, 22
        )
        assertTrue(diagnostics.contains("network diagnostics complete"))
        assertTrue(diagnostics.contains("speed.cloudflare.com"))
        assertTrue(diagnostics.contains("-M do"))
        assertTrue(diagnostics.contains("rx_dropped"))
        val rps = MaintenanceRun.script(MaintenanceTask.RPS, state, 22)
        assertTrue(rps.contains("mrm-rps.service"))
        assertTrue(rps.contains("rps-previous.txt"))
        assertTrue(rps.contains("RPS enabled and verified"))
        val mss = MaintenanceRun.script(MaintenanceTask.MSS_CLAMP, state, 22)
        assertTrue(mss.contains("MRM_MSS"))
        assertTrue(mss.contains("TCPMSS"))
        assertTrue(mss.contains("--clamp-mss-to-pmtu"))
        val mssUndo = MaintenanceRun.script(
            MaintenanceTask.MSS_CLAMP,
            state.copy(mrmMssApplied = true), 22
        )
        assertTrue(mssUndo.contains("app chain removed"))
        val cake = MaintenanceRun.script(MaintenanceTask.QDISC_CAKE, state, 22)
        assertTrue(cake.contains("qdisc replace"))
        assertTrue(cake.contains("cake"))
        assertTrue(cake.contains("qdisc-previous.env"))
        assertTrue(cake.contains("qdisc enabled and verified kind=cake"))
        val fqCodel = MaintenanceRun.script(
            MaintenanceTask.QDISC_FQ_CODEL, state, 22
        )
        assertTrue(fqCodel.contains("qdisc enabled and verified kind=fq_codel"))
        val qdiscRestore = MaintenanceRun.script(
            MaintenanceTask.QDISC_RESTORE,
            state.copy(qdiscBackupPresent = true), 22
        )
        assertTrue(qdiscRestore.contains("qdisc restored to previous state"))
    }

    @Test
    fun telegramTokenTravelsOnlyOnStdin() {
        val state = rootState()
        TelegramAlertConfig.botToken = "123456789:AAEabcdefghijklmnopqrstuvwxyz0123456789"
        TelegramAlertConfig.chatId = "-1001234567890"
        assertTrue(TelegramAlertConfig.isReady)
        assertNull(MaintenanceTask.TELEGRAM_ALERTS.blocker(state))
        val script = MaintenanceRun.script(
            MaintenanceTask.TELEGRAM_ALERTS, state, 22
        )
        assertFalse(script.contains("AAEabcdefghijklmnopqrstuvwxyz"))
        assertFalse(script.contains("-1001234567890"))
        assertTrue(script.contains("telegram alerts enabled and verified"))
        val launch = MaintenanceRun.launchSpec(
            MaintenanceTask.TELEGRAM_ALERTS, state, sshPort = 22
        )
        assertFalse(launch.command.contains("AAEabcdefghijklmnopqrstuvwxyz"))
        assertTrue(launch.command.contains("set -C; cat > \"\$run_dir/secret\""))
        assertFalse(launch.command.contains(".mrm-telegram-secret"))
        assertTrue(
            launch.stdinText.contains(
                "MRM_TELEGRAM_TOKEN=123456789:AAEabcdefghijklmnopqrstuvwxyz0123456789"
            )
        )
        // Holder is cleared as soon as the launch captures it.
        assertFalse(TelegramAlertConfig.isReady)
        assertEquals("", TelegramAlertConfig.botToken)
        // Anti-spam and test path live in the installed script,
        // which the setup script carries base64-encoded.
        val decoded = String(
            java.util.Base64.getDecoder().decode(
                Regex("printf '%s' '([A-Za-z0-9+/=]+)' \\| base64 -d > /usr/local/lib/mrm/telegram-alert.sh")
                    .find(script)!!.groupValues[1]
            ),
            Charsets.UTF_8
        )
        assertTrue(decoded.contains("21600"))
        assertTrue(decoded.contains("--test"))
        assertTrue(decoded.contains("api.telegram.org"))
        assertTrue(decoded.contains("curl"))
        assertFalse(decoded.contains("AAEabcdefghijklmnopqrstuvwxyz"))
        val test = MaintenanceRun.script(
            MaintenanceTask.TELEGRAM_ALERT_TEST,
            state.copy(mrmTelegramApplied = true), 22
        )
        assertTrue(test.contains("telegram test message sent"))
        TelegramAlertConfig.clear()
    }

    @Test
    fun optimizeStageTwoOutcomesUseFreshProbeEvidence() {
        val before = rootState().copy(
            memTotalKb = 4L * 1024 * 1024,
            defaultInterface = "eth0"
        )
        assertEquals(
            OptimizationOutcome.VERIFIED,
            MaintenanceFeedback.result(
                MaintenanceTask.DISK_ANALYSIS, true, before,
                before.copy(
                    diskPreviewEpochSeconds = 1_700_000_000,
                    diskPreviewTotalKb = 2048
                ), 5
            ).optimizationOutcome
        )
        assertEquals(
            OptimizationOutcome.VERIFIED,
            MaintenanceFeedback.result(
                MaintenanceTask.DEEP_CLEANUP, true,
                before.copy(diskPreviewEpochSeconds = 1_700_000_000),
                before, 5
            ).optimizationOutcome
        )
        assertEquals(
            OptimizationOutcome.VERIFIED,
            MaintenanceFeedback.result(
                MaintenanceTask.DOCKER_LOG_LIMIT, true, before,
                before.copy(
                    mrmDockerLogLimit = true,
                    dockerLogMaxSize = "10m",
                    dockerLogMaxFile = 3
                ), 5
            ).optimizationOutcome
        )
        assertEquals(
            OptimizationOutcome.VERIFIED,
            MaintenanceFeedback.result(
                MaintenanceTask.CONNTRACK, true, before,
                before.copy(
                    mrmConntrackApplied = true,
                    conntrackMax = 262_144
                ), 5
            ).optimizationOutcome
        )
        assertEquals(
            OptimizationOutcome.VERIFIED,
            MaintenanceFeedback.result(
                MaintenanceTask.MONITORING, true, before,
                before.copy(
                    mrmMonitorApplied = true,
                    monitorLastEpochSeconds = 1_700_000_000
                ), 5
            ).optimizationOutcome
        )
        assertEquals(
            OptimizationOutcome.VERIFIED,
            MaintenanceFeedback.result(
                MaintenanceTask.TELEGRAM_ALERTS, true, before,
                before.copy(
                    mrmTelegramApplied = true,
                    telegramTimerActive = true
                ), 5
            ).optimizationOutcome
        )
        assertEquals(
            OptimizationOutcome.VERIFIED,
            MaintenanceFeedback.result(
                MaintenanceTask.EARLYOOM, true, before,
                before.copy(
                    mrmEarlyoomApplied = true,
                    earlyoomActive = true,
                    swappiness = 10,
                    zramActive = false
                ), 5
            ).optimizationOutcome
        )
        assertEquals(
            OptimizationOutcome.VERIFIED,
            MaintenanceFeedback.result(
                MaintenanceTask.QDISC_CAKE, true, before,
                before.copy(qdiscKind = "cake", mrmQdiscApplied = true), 5
            ).optimizationOutcome
        )
        // Probe parses the new stage-2 fields.
        val parsed = MaintenanceProbe.parse(
            "failed_service_names=docker.service,xray.service,\n" +
                "cert_nearest_days=9\ncert_nearest_name=example.com\n" +
                "oom_kills_7d=2\nssh_failed_24h=17\nexposed_port_count=1\n" +
                "docker_published_ports=2097,8000,\ndisk_used_percent=91\n" +
                "disk_preview_epoch=1700000000\ndisk_preview_total_kb=204800\n" +
                "disk_preview_old_kernels_kb=102400\n" +
                "disk_preview_rotated_logs_kb=51200\n" +
                "disk_preview_coredump_kb=1024\n" +
                "disk_preview_package_cache_kb=40960\n" +
                "disk_preview_tmp_kb=2048\ndisk_preview_cache_kb=7168\n" +
                "disk_preview_deleted_open_kb=8192\n" +
                "mrm_docker_log=1\ndocker_log_max_size=10m\ndocker_log_max_file=3\n" +
                "conntrack_max=262144\nconntrack_count=1234\nmrm_conntrack=1\n" +
                "vnstat_installed=1\nvnstat_active=1\nmrm_monitor=1\n" +
                "monitor_last_epoch=1700000000\ntraffic_today_bytes=1073741824\n" +
                "traffic_month_bytes=10737418240\nmrm_telegram=1\ntelegram_timer=1\n" +
                "earlyoom_installed=1\nearlyoom_active=1\nmrm_earlyoom=1\n" +
                "swappiness=10\ndefault_interface=eth0\ninterface_mtu=1500\n" +
                "interface_rx_errors=0\ninterface_tx_errors=0\n" +
                "interface_rx_drops=3\ninterface_tx_drops=0\n" +
                "tcp_retrans_segs=42\ncpu_count=4\nrps_mask=f\nmrm_rps=1\n" +
                "mrm_mss=1\nqdisc_kind=cake\nmrm_qdisc=1\nqdisc_backup=1\n"
        )
        assertEquals(listOf("docker.service", "xray.service"), parsed.failedServiceNames)
        assertEquals(9, parsed.certNearestDays)
        assertEquals(2, parsed.oomKills7d)
        assertEquals(17, parsed.sshFailed24h)
        assertEquals(setOf(2097, 8000), parsed.dockerPublishedPorts)
        assertEquals(204_800L, parsed.diskPreviewTotalKb)
        assertEquals(true, parsed.mrmDockerLogLimit)
        assertEquals(262_144L, parsed.conntrackMax)
        assertEquals(10_737_418_240L, parsed.trafficMonthBytes)
        assertEquals(true, parsed.mrmTelegramApplied)
        assertEquals(true, parsed.earlyoomActive)
        assertEquals("eth0", parsed.defaultInterface)
        assertEquals(3L, parsed.interfaceRxDrops)
        assertEquals("cake", parsed.qdiscKind)
        assertEquals(true, parsed.qdiscBackupPresent)
    }

    @Test
    fun ufwInactiveIsNotActiveAndEnableIsLoopbackSafe() {
        // "Status: inactive" contains "active": the probe must match
        // the exact active line only.
        assertTrue(MaintenanceProbe.command.contains("\"Status: active\"*"))
        assertFalse(MaintenanceProbe.command.contains("in *active*)"))
        val script = MaintenanceRun.script(MaintenanceTask.UFW, rootState(), sshPort = 22)
        assertTrue(script.contains("ufw default deny incoming"))
        assertTrue(script.contains("grep -vE '^(127"))
        assertTrue(
            script.indexOf("ufw default deny incoming") <
                script.indexOf("ufw --force enable")
        )
        // Unknown state is labelled unknown, never guessed.
        val unknown = MaintenanceState()
        assertEquals("نامعلوم", MaintenanceTask.REBOOT.stateLabel(unknown))
        assertEquals("نامعلوم", MaintenanceTask.UFW.stateLabel(unknown))
        assertEquals("نامعلوم", MaintenanceTask.SWAP.stateLabel(unknown))
        assertEquals("نامعلوم", MaintenanceTask.SSH_HARDEN.stateLabel(unknown))
    }

    @Test
    fun launchSetupIsSynchronousAndClearsStatus() {
        val launch = MaintenanceRun.launchSpec(
            MaintenanceTask.UPDATE, rootState(), sshPort = 22
        )
        assertTrue(launch.command.startsWith("umask 077 &&"))
        // F-02: unique private run directory, no fixed script path,
        // status replaced fail-closed instead of truncated.
        assertTrue(launch.command.contains("mktemp -d /tmp/.mrm-run.XXXXXX"))
        assertTrue(launch.command.contains("install -m 700 /dev/stdin"))
        assertTrue(launch.command.contains("(set -C; : > /tmp/.mrm-maint-update.status)"))
        assertTrue(launch.command.contains("trap '[ -n"))
        assertFalse(launch.command.contains(".mrm-maint-update.sh"))
        assertFalse(launch.command.contains("install -m 600 /dev/null"))
        assertTrue(launch.command.contains("{ nohup bash"))
        assertFalse(launch.command.contains("2>&1 & echo launched"))
    }

    @Test
    fun dockerCleanupNeverPrunesVolumesOrTaggedImages() {
        val script = MaintenanceRun.script(MaintenanceTask.DOCKER_CLEANUP, rootState(), 22)
        assertTrue(script.contains("docker system prune -f"))
        assertFalse(script.contains("--volumes"))
        assertFalse(script.contains("prune -a"))
        assertFalse(script.contains("volume prune"))
    }

    @Test
    fun swapAndFail2banAreGuarded() {
        val swap = MaintenanceRun.script(MaintenanceTask.SWAP, rootState(), 22)
        assertTrue(swap.contains("chmod 600 /swapfile"))
        assertTrue(swap.contains("fstab.mrm-backup"))
        val f2b = MaintenanceRun.script(
            MaintenanceTask.FAIL2BAN,
            rootState().copy(sshConnectionPort = 2222), sshPort = 22
        )
        assertTrue(f2b.contains("port = %s"))
        assertTrue(f2b.contains("\"2222\""))
        assertTrue(f2b.contains("jail.local.mrm-backup"))
        assertTrue(f2b.contains("/etc/fail2ban/jail.d/mrm-sshd.local"))
        assertFalse(f2b.contains("> /etc/fail2ban/jail.local"))
        assertTrue(swap.contains("[ -L /swapfile ]"))
        assertTrue(swap.contains("not a swap file"))
    }

    @Test
    fun firewallStageOneProbeBlockersScriptsAndOutcomes() {
        FirewallActionConfig.clear()
        TelegramAlertConfig.clear()
        val parsed = MaintenanceProbe.parse(
            "ssh_client_ip=203.0.113.10\nssh_connection_port=2222\n" +
                "ufw_installed=1\nufw_active=1\nufw_default_incoming=deny\n" +
                "ufw_rule=[ 1] 2222/tcp ALLOW IN Anywhere\n" +
                "ufw_rule=[ 2] 8000/tcp ALLOW IN Anywhere\n" +
                "ufw_rule=[ 3] 2097/tcp DENY IN Anywhere\n" +
                "f2b_installed=1\nf2b_active=1\nmrm_fail2ban=1\n" +
                "fail2ban_jails=sshd,recidive\n" +
                "fail2ban_banned=198.51.100.7 2001:db8::7\n" +
                "fail2ban_recidive_banned=198.51.100.8\n" +
                "recidive_active=1\nmrm_recidive=1\n" +
                "fail2ban_ignore=127.0.0.0/8 ::1 203.0.113.10\n" +
                "mrm_fail2ban_ignore=127.0.0.0/8 ::1 203.0.113.10\n" +
                "telegram_config=1\nmrm_ssh_login_alert=1\n" +
                "ssh_login_alert_timer=1\ndocker_published_ports=8000,\n" +
                "ports=2222,443,8000,2097,\n"
        )
        assertEquals(3, parsed.ufwRules.size)
        assertEquals(2222, parsed.sshConnectionPort)
        assertEquals("203.0.113.10", parsed.sshClientIp)
        assertEquals(
            listOf("198.51.100.7", "2001:db8::7", "198.51.100.8"),
            parsed.allBannedIps
        )
        assertEquals(listOf("203.0.113.10"), parsed.mrmFail2banIgnoreIps)
        assertTrue(2222 in parsed.protectedFirewallPorts)
        assertTrue(8000 in parsed.protectedFirewallPorts)
        assertTrue(443 in parsed.protectedFirewallPorts)
        assertFalse(2097 in parsed.protectedFirewallPorts)
        assertEquals(true, parsed.mrmSshLoginAlertApplied)

        val state = rootState().copy(
            ufwInstalled = true,
            ufwActive = true,
            fail2banInstalled = true,
            fail2banActive = true,
            fail2banJails = parsed.fail2banJails,
            mrmFail2banApplied = true,
            sshConnectionPort = 2222,
            sshClientIp = "203.0.113.10",
            listeningTcpPorts = setOf(2222, 443, 8000, 2097),
            dockerPublishedPorts = setOf(8000),
            ufwRules = parsed.ufwRules,
            fail2banBannedIps = listOf("198.51.100.7"),
            fail2banRecidiveBannedIps = listOf("198.51.100.8"),
            mrmFail2banIgnoreIps = listOf("203.0.113.10"),
            fail2banIgnoreIps = listOf("127.0.0.0/8", "::1", "203.0.113.10")
        )
        for (task in listOf(
            MaintenanceTask.FAIL2BAN, MaintenanceTask.UFW,
            MaintenanceTask.UFW_RULE_ALLOW, MaintenanceTask.UFW_RULE_DENY,
            MaintenanceTask.UFW_RULE_DELETE, MaintenanceTask.SSH_RATE_LIMIT,
            MaintenanceTask.FAIL2BAN_RECIDIVE, MaintenanceTask.FAIL2BAN_UNBAN,
            MaintenanceTask.FAIL2BAN_IGNORE_IP,
            MaintenanceTask.SSH_LOGIN_ALERT,
            MaintenanceTask.SSH_LOGIN_ALERT_TEST
        )) {
            assertTrue("$task must be a firewall task", task.isFirewallTask)
            assertTrue(
                "$task must need confirmation",
                task.needsFirewallConfirmation
            )
        }
        // Protected SSH/panel ports and invalid dynamic input fail closed.
        FirewallActionConfig.rulePort = 2222
        FirewallActionConfig.ruleProtocol = "tcp"
        assertNotNull(MaintenanceTask.UFW_RULE_DENY.blocker(state))
        FirewallActionConfig.rulePort = 8000
        assertNotNull(MaintenanceTask.UFW_RULE_DENY.blocker(state))
        FirewallActionConfig.clear()
        assertNotNull(MaintenanceTask.UFW_RULE_ALLOW.blocker(state))
        FirewallActionConfig.selectedRule = parsed.ufwRules[0]
        assertNotNull(MaintenanceTask.UFW_RULE_DELETE.blocker(state))
        FirewallActionConfig.unbanIp = "not-an-ip"
        assertNotNull(MaintenanceTask.FAIL2BAN_UNBAN.blocker(state))
        FirewallActionConfig.ignoreIp = "0.0.0.0/0"
        assertNotNull(MaintenanceTask.FAIL2BAN_IGNORE_IP.blocker(state))
        assertFalse(FirewallActionConfig.isValidIgnoreEntry("203.0.113.0/8"))
        assertTrue(FirewallActionConfig.isValidIgnoreEntry("203.0.113.0/24"))
        assertTrue(FirewallActionConfig.isValidIp("2001:db8::7"))
        assertNotNull(
            MaintenanceTask.FAIL2BAN_RECIDIVE.blocker(
                state.copy(recidiveActive = true, mrmRecidiveApplied = false)
            )
        )
        assertNotNull(
            MaintenanceTask.SSH_LOGIN_ALERT.blocker(
                state.copy(
                    telegramConfigPresent = false,
                    mrmSshLoginAlertApplied = false
                )
            )
        )

        FirewallActionConfig.rulePort = 2098
        FirewallActionConfig.ruleProtocol = "tcp"
        val allow = MaintenanceRun.script(
            MaintenanceTask.UFW_RULE_ALLOW, state, 2222
        )
        assertTrue(allow.contains("ufw allow 2098/tcp"))
        assertTrue(allow.contains("ufw rule allowed"))
        val deny = MaintenanceRun.script(
            MaintenanceTask.UFW_RULE_DENY, state, 2222
        )
        assertTrue(deny.contains("ufw insert 1 deny 2098/tcp"))
        assertTrue(deny.contains("protected port"))
        FirewallActionConfig.selectedRule = parsed.ufwRules[2]
        val delete = MaintenanceRun.script(
            MaintenanceTask.UFW_RULE_DELETE, state, 2222
        )
        assertTrue(delete.contains("ufw rule changed since selection"))
        assertTrue(delete.contains("ufw --force delete 3"))
        val rate = MaintenanceRun.script(
            MaintenanceTask.SSH_RATE_LIMIT, state, 2222
        )
        assertTrue(rate.contains("ufw insert 1 limit 2222/tcp"))
        assertTrue(rate.contains("ssh rate limit enabled and verified"))
        val rateOff = MaintenanceRun.script(
            MaintenanceTask.SSH_RATE_LIMIT,
            state.copy(
                ufwRules = listOf(
                    UfwRule(
                        1, "LIMIT", "IN", 2222, "tcp", "Anywhere",
                        "[ 1] 2222/tcp LIMIT IN Anywhere"
                    ),
                    UfwRule(
                        2, "ALLOW", "IN", 2222, "tcp", "Anywhere",
                        "[ 2] 2222/tcp ALLOW IN Anywhere"
                    )
                )
            ),
            2222
        )
        assertTrue(rateOff.contains("ssh rate limit disabled and verified"))

        val fail2ban = MaintenanceRun.script(
            MaintenanceTask.FAIL2BAN, state, 2222
        )
        assertTrue(fail2ban.contains("mrm-sshd.local"))
        assertTrue(fail2ban.contains("fail2ban-client status sshd"))
        assertTrue(fail2ban.contains("rolled back"))
        val recidive = MaintenanceRun.script(
            MaintenanceTask.FAIL2BAN_RECIDIVE, state, 2222
        )
        assertTrue(recidive.contains("mrm-recidive.local"))
        assertTrue(recidive.contains("bantime = 1w"))
        assertTrue(recidive.contains("recidive enabled and verified"))
        FirewallActionConfig.unbanIp = "198.51.100.7"
        val unban = MaintenanceRun.script(
            MaintenanceTask.FAIL2BAN_UNBAN, state, 2222
        )
        assertTrue(unban.contains("unbanip"))
        assertTrue(unban.contains("unbanned and verified"))
        FirewallActionConfig.ignoreIp = "203.0.113.11"
        val ignore = MaintenanceRun.script(
            MaintenanceTask.FAIL2BAN_IGNORE_IP, state, 2222
        )
        assertTrue(ignore.contains("mrm-ignore.local"))
        assertTrue(ignore.contains("ignoreip added and verified"))

        TelegramAlertConfig.botToken =
            "123456789:AAEabcdefghijklmnopqrstuvwxyz0123456789"
        TelegramAlertConfig.chatId = "-1001234567890"
        val alert = MaintenanceRun.script(
            MaintenanceTask.SSH_LOGIN_ALERT, state, 2222
        )
        assertFalse(alert.contains("AAEabcdefghijklmnopqrstuvwxyz"))
        assertFalse(alert.contains("-1001234567890"))
        assertTrue(alert.contains("Accepted (password|publickey"))
        assertTrue(alert.contains("ssh login alert enabled and verified"))
        val launch = MaintenanceRun.launchSpec(
            MaintenanceTask.SSH_LOGIN_ALERT, state, 2222
        )
        assertFalse(launch.command.contains("AAEabcdefghijklmnopqrstuvwxyz"))
        assertTrue(launch.stdinText.contains("MRM_TELEGRAM_TOKEN="))
        assertFalse(TelegramAlertConfig.isReady)
        // Stage 1 deliberately does not close the Docker bypass
        // or build an SSH/panel IP whitelist.
        for (script in listOf(allow, deny, delete, rate, fail2ban, alert)) {
            assertFalse(script.contains("DOCKER-USER"))
            assertFalse(script.contains("ufw-docker"))
            assertFalse(script.contains("allow from"))
        }

        FirewallActionConfig.rulePort = 2098
        FirewallActionConfig.ruleProtocol = "tcp"
        assertEquals(
            OptimizationOutcome.VERIFIED,
            MaintenanceFeedback.result(
                MaintenanceTask.UFW_RULE_ALLOW, true, state,
                state.copy(
                    ufwRules = state.ufwRules + UfwRule(
                        4, "ALLOW", "IN", 2098, "tcp", "Anywhere",
                        "[ 4] 2098/tcp ALLOW IN Anywhere"
                    )
                ), 5
            ).optimizationOutcome
        )
        FirewallActionConfig.unbanIp = "198.51.100.7"
        assertEquals(
            OptimizationOutcome.VERIFIED,
            MaintenanceFeedback.result(
                MaintenanceTask.FAIL2BAN_UNBAN, true, state,
                state.copy(fail2banBannedIps = emptyList()), 5
            ).optimizationOutcome
        )
        FirewallActionConfig.clear()
        TelegramAlertConfig.clear()
    }

    private fun shellBody(task: MaintenanceTask, state: MaintenanceState): String {
        val lines = MaintenanceRun.script(task, state, 22).lines()
        val start = lines.indexOfFirst { it.trim() == "(" }
        val end = if (start >= 0) lines.drop(start + 1).indexOfFirst { it.trim() == ")" } + start + 1 else -1
        assertTrue("generated shell body missing for $task", start >= 0 && end > start)
        return lines.subList(start + 1, end).joinToString("\n")
    }

    private fun mockCommand(dir: File, name: String, body: String) {
        File(dir, name).apply {
            writeText("#!/bin/bash\n$body\n")
            assertTrue(setExecutable(true))
        }
    }

    private fun runShell(body: String, bin: File, env: Map<String, String> = emptyMap()): Pair<Int, String> {
        val process = ProcessBuilder("bash", "-c", body).redirectErrorStream(true)
        process.environment()["PATH"] = "${bin.absolutePath}:${System.getenv("PATH")}"
        process.environment().putAll(env)
        val started = process.start()
        val output = started.inputStream.bufferedReader().readText()
        return started.waitFor() to output
    }

    @Test
    fun bbrShellRestoresActualPreviousValuesAndLeavesLegacyValueAlone() {
        assumeTrue(File("/bin/bash").exists())
        val dir = Files.createTempDirectory("mrm-bbr-test").toFile()
        try {
            val bin = File(dir, "bin").apply { mkdirs() }
            val configDir = File(dir, "sysctl.d").apply { mkdirs() }
            val config = File(configDir, "99-mrm-bbr.conf")
            val backup = File(configDir, "99-mrm-bbr.conf.mrm-backup")
            val cc = File(dir, "cc").apply { writeText("reno") }
            val qdisc = File(dir, "qdisc").apply { writeText("cake") }
            mockCommand(bin, "modprobe", "exit 0")
            mockCommand(bin, "sysctl", """
                case "${'$'}1" in
                  -n) case "${'$'}2" in
                    net.ipv4.tcp_congestion_control) cat "${'$'}MRM_TEST_DIR/cc";;
                    net.core.default_qdisc) cat "${'$'}MRM_TEST_DIR/qdisc";;
                    net.ipv4.tcp_available_congestion_control) printf 'reno cubic bbr\n';;
                  esac;;
                  -w) key=${'$'}{2%%=*}; value=${'$'}{2#*=}; case "${'$'}key" in
                    net.ipv4.tcp_congestion_control) printf '%s' "${'$'}value" > "${'$'}MRM_TEST_DIR/cc";;
                    net.core.default_qdisc) if [ "${'$'}value" = fq ] && [ "${'$'}MRM_FAIL_QDISC" = 1 ]; then exit 1; fi; printf '%s' "${'$'}value" > "${'$'}MRM_TEST_DIR/qdisc";;
                  esac;;
                  -p) while IFS='=' read -r key value; do [ -z "${'$'}key" ] || "${'$'}0" -w "${'$'}key=${'$'}value" || exit 1; done < "${'$'}2";;
                esac
            """.trimIndent())
            fun body(state: MaintenanceState) = shellBody(MaintenanceTask.BBR, state)
                .replace("/etc/sysctl.d/99-mrm-bbr.conf", config.absolutePath)
                .replace("/etc/sysctl.d", configDir.absolutePath)
            val env = mapOf("MRM_TEST_DIR" to dir.absolutePath)
            val applied = runShell(body(rootState()), bin, env)
            assertEquals(applied.second, 0, applied.first)
            assertEquals("bbr", cc.readText())
            assertEquals("fq", qdisc.readText())
            assertTrue(config.exists())
            assertTrue(backup.readText().contains("net.ipv4.tcp_congestion_control=reno"))
            assertTrue(backup.readText().contains("net.core.default_qdisc=cake"))
            val undone = runShell(body(rootState().copy(mrmBbrApplied = true)), bin, env)
            assertEquals(undone.second, 0, undone.first)
            assertEquals("reno", cc.readText())
            assertEquals("cake", qdisc.readText())
            assertFalse(config.exists())
            assertFalse(backup.exists())
            config.writeText("net.ipv4.tcp_congestion_control=bbr\n")
            cc.writeText("bbr")
            qdisc.writeText("fq")
            val legacy = runShell(body(rootState().copy(mrmBbrApplied = true)), bin, env)
            assertEquals(legacy.second, 0, legacy.first)
            assertTrue(legacy.second.contains("previous network values unknown"))
            assertEquals("bbr", cc.readText())
            assertEquals("fq", qdisc.readText())
            assertFalse(config.exists())
            val external = runShell(body(rootState()), bin, env)
            assertEquals(external.second, 15, external.first)
            assertTrue(external.second.contains("already active outside"))
            assertFalse(config.exists())
            assertFalse(backup.exists())
            cc.writeText("reno")
            qdisc.writeText("cake")
            val failed = runShell(body(rootState()), bin, env + ("MRM_FAIL_QDISC" to "1"))
            assertEquals(failed.second, 12, failed.first)
            assertEquals("reno", cc.readText())
            assertEquals("cake", qdisc.readText())
            assertFalse(config.exists())
            assertFalse(backup.exists())
            val target = File(dir, "external.conf").apply { writeText("external") }
            Files.createSymbolicLink(config.toPath(), target.toPath())
            val unsafe = runShell(body(rootState()), bin, env)
            assertEquals(unsafe.second, 14, unsafe.first)
            assertEquals("external", target.readText())
            assertFalse(backup.exists())
        } finally { dir.deleteRecursively() }
    }

    @Test
    fun timeShellDistinguishesPendingFromActualSyncAndFallsBackToChrony() {
        assumeTrue(File("/bin/bash").exists())
        val dir = Files.createTempDirectory("mrm-time-test").toFile()
        try {
            val bin = File(dir, "bin").apply { mkdirs() }
            mockCommand(bin, "sleep", "exit 0")
            mockCommand(bin, "chronyc", "exit 1")
            mockCommand(bin, "timedatectl", """
                case "${'$'}1" in
                  set-ntp) if [ "${'$'}MRM_TIME_FAIL" = 1 ]; then exit 1; fi; printf yes > "${'$'}MRM_TEST_DIR/enabled";;
                  show) if [ "${'$'}2" = -p ] && [ "${'$'}3" = NTP ]; then cat "${'$'}MRM_TEST_DIR/enabled" 2>/dev/null; elif [ "${'$'}3" = NTPSynchronized ]; then
                    n=${'$'}(cat "${'$'}MRM_TEST_DIR/attempt" 2>/dev/null); n=${'$'}{n:-0}; n=${'$'}((n+1)); printf '%s' "${'$'}n" > "${'$'}MRM_TEST_DIR/attempt";
                    if [ "${'$'}MRM_SYNC_AFTER" -gt 0 ] && [ "${'$'}n" -ge "${'$'}MRM_SYNC_AFTER" ]; then printf yes; else printf no; fi
                  fi;;
                  status) exit 1;;
                esac
            """.trimIndent())
            mockCommand(bin, "systemctl", """
                case "${'$'}1" in
                  cat) [ "${'$'}2" = chrony.service ];;
                  enable) printf '%s' "${'$'}3" > "${'$'}MRM_TEST_DIR/unit"; printf yes > "${'$'}MRM_TEST_DIR/enabled";;
                esac
            """.trimIndent())
            val body = shellBody(MaintenanceTask.TIME_SYNC, rootState())
            val env = mapOf("MRM_TEST_DIR" to dir.absolutePath, "MRM_SYNC_AFTER" to "2", "MRM_TIME_FAIL" to "0")
            val synced = runShell(body, bin, env)
            assertEquals(synced.second, 0, synced.first)
            assertTrue(synced.second.contains("clock synchronized"))
            File(dir, "attempt").delete()
            val pending = runShell(body, bin, env + ("MRM_SYNC_AFTER" to "0"))
            assertEquals(pending.second, 0, pending.first)
            assertTrue(pending.second.contains("not synchronized yet"))
            assertFalse(pending.second.contains("[mrm] clock synchronized"))
            File(dir, "attempt").delete()
            val fallback = runShell(body, bin, env + ("MRM_TIME_FAIL" to "1") + ("MRM_SYNC_AFTER" to "0"))
            assertEquals(fallback.second, 0, fallback.first)
            assertEquals("chrony.service", File(dir, "unit").readText())
            assertTrue(fallback.second.contains("not synchronized yet"))
        } finally { dir.deleteRecursively() }
    }

    @Test
    fun operationFeedbackShowsPhaseAndBeforeAfterPackages() {
        assertTrue(
            MaintenanceFeedback.phase(
                MaintenanceTask.PACKAGE_REFRESH,
                "Hit:1 https://example.invalid noble InRelease"
            ).contains("گرفتن فهرست")
        )
        assertTrue(
            MaintenanceFeedback.phase(
                MaintenanceTask.UPDATE,
                "Setting up openssl (3.0.13) ..."
            ).contains("openssl")
        )
        val before = rootState().copy(
            updatesAvailable = 3,
            updatePackages = listOf(
                PendingUpdate("openssl"), PendingUpdate("nginx"),
                PendingUpdate("tmux")
            )
        )
        val after = rootState().copy(
            updatesAvailable = 2,
            updatePackages = listOf(
                PendingUpdate("nginx"), PendingUpdate("curl")
            )
        )
        val downgrades = rootState().copy(
            keptBackUpdates = 1,
            fullUpgradeSimulationKnown = true,
            fullUpgradeDowngradedPackages = listOf("openssl")
        )
        assertTrue(
            MaintenanceTask.FULL_UPGRADE.blocker(downgrades)
                ?.contains("openssl") == true
        )
        val result = MaintenanceFeedback.result(
            MaintenanceTask.UPDATE, true, before, after, 75
        )
        assertEquals(3, result.beforeUpdates)
        assertEquals(2, result.afterUpdates)
        assertEquals(listOf("openssl", "tmux"), result.changedPackages)
        assertEquals(listOf("curl"), result.newlyPendingPackages)
        // Same package still pending under a different suite (seen
        // after apt update on the phone): it neither left nor
        // entered, so it appears in neither list.
        val suiteChanged = MaintenanceFeedback.result(
            MaintenanceTask.PACKAGE_REFRESH, true,
            rootState().copy(
                updatesAvailable = 1,
                updatePackages = listOf(PendingUpdate("curl", suite = "noble-updates"))
            ),
            rootState().copy(
                updatesAvailable = 1,
                updatePackages = listOf(PendingUpdate("curl", suite = "noble-security"))
            ),
            22
        )
        assertTrue(suiteChanged.changedPackages.isEmpty())
        assertTrue(suiteChanged.newlyPendingPackages.isEmpty())
        assertEquals("1 دقیقه و 15 ثانیه", MaintenanceFeedback.elapsedLabel(75))
        // Progress comes from real log markers only.
        assertEquals(
            0.25f,
            MaintenanceFeedback.progress(
                com.mrm.server.model.MaintenanceTask.PACKAGE_REFRESH,
                "Hit:1 http://archive.ubuntu.com/ubuntu noble InRelease"
            )
        )
        assertEquals(
            0.88f,
            MaintenanceFeedback.progress(
                com.mrm.server.model.MaintenanceTask.UPDATE,
                "Unpacking foo\nSetting up foo (1.0)"
            )
        )
        assertEquals(
            null,
            MaintenanceFeedback.progress(
                com.mrm.server.model.MaintenanceTask.BBR, "some output"
            )
        )
        val incomplete = MaintenanceFeedback.result(
            MaintenanceTask.UPDATE, true,
            before.copy(updatesAvailable = 29),
            after.copy(updatesAvailable = 23, updatePackages = emptyList()),
            10
        )
        assertTrue(incomplete.changedPackages.isEmpty())
        assertTrue(incomplete.newlyPendingPackages.isEmpty())
        assertTrue(MaintenanceRun.pollCommand(MaintenanceTask.UPDATE).contains("tail -n 160"))
    }

    @Test
    fun radarParsesOnlyRealLogEvidence() {
        val log = """
            [mrm] started
            Get:1 http://archive.ubuntu.com/ubuntu noble InRelease [256 kB]
            Get:2 http://archive.ubuntu.com/ubuntu noble-updates/main amd64 Packages [1,234 kB]
            Hit:3 http://security.ubuntu.com/ubuntu noble-security InRelease
            Fetched 7.1 MB in 4s (1,800 kB/s)
            Reading package lists... Done
        """.trimIndent()
        val radar = MaintenanceFeedback.radar(MaintenanceTask.PACKAGE_REFRESH, log, finished = false, failed = false)
        assertEquals(3, radar.sourceCount)
        assertEquals(listOf("noble", "main", "security"), radar.suites)
        assertEquals("7.1 MB", radar.fetchedLabel)
        assertEquals(0.8f, radar.progress)
        assertEquals(
            listOf("شروع", "مخزن‌ها", "دریافت", "خواندن", "پایان"),
            radar.stages.map { it.label }
        )
        assertEquals(
            MaintenanceFeedback.RadarStageState.CURRENT, radar.stages[3].state
        )
        assertEquals(
            MaintenanceFeedback.RadarStageState.PENDING, radar.stages[4].state
        )
        // Stages advance one at a time from real lines: started only
        // is stage 0, first source line is stage 1, nothing ahead.
        val startedOnly = MaintenanceFeedback.radar(
            MaintenanceTask.PACKAGE_REFRESH, "[mrm] package_refresh started",
            finished = false, failed = false
        )
        assertEquals(
            MaintenanceFeedback.RadarStageState.CURRENT, startedOnly.stages[0].state
        )
        assertEquals(
            MaintenanceFeedback.RadarStageState.PENDING, startedOnly.stages[1].state
        )
        val firstSource = MaintenanceFeedback.radar(
            MaintenanceTask.PACKAGE_REFRESH,
            "[mrm] package_refresh started\n" +
                "Hit:1 http://archive.ubuntu.com/ubuntu noble InRelease",
            finished = false, failed = false
        )
        assertEquals(
            MaintenanceFeedback.RadarStageState.DONE, firstSource.stages[0].state
        )
        assertEquals(
            MaintenanceFeedback.RadarStageState.CURRENT, firstSource.stages[1].state
        )
        assertEquals(
            MaintenanceFeedback.RadarStageState.PENDING, firstSource.stages[2].state
        )
        // Upgrade order is check -> download -> install.
        val checking = MaintenanceFeedback.radar(
            MaintenanceTask.UPDATE,
            "[mrm] update started\nReading package lists... Done\n" +
                "Building dependency tree... Done",
            finished = false, failed = false
        )
        assertEquals(
            listOf("شروع", "بررسی", "دریافت", "نصب", "پایان"),
            checking.stages.map { it.label }
        )
        assertEquals(
            MaintenanceFeedback.RadarStageState.CURRENT, checking.stages[1].state
        )
        assertEquals(
            MaintenanceFeedback.RadarStageState.PENDING, checking.stages[2].state
        )
        val empty = MaintenanceFeedback.radar(MaintenanceTask.UPDATE, "", finished = false, failed = false)
        assertEquals(
            MaintenanceFeedback.RadarStageState.CURRENT, empty.stages[0].state
        )
        assertEquals(null, empty.sourceCount)
        assertEquals(null, empty.fetchedLabel)
        assertEquals(null, empty.progress)
        assertTrue(empty.suites.isEmpty())
        val done = MaintenanceFeedback.radar(MaintenanceTask.UPDATE, log, finished = true, failed = false)
        assertEquals(1f, done.progress)
        assertTrue(done.stages.all { it.state == MaintenanceFeedback.RadarStageState.DONE })
    }

    @Test
    fun phasedAndKeptBackUpdatesAreSeparated() {
        val state = MaintenanceProbe.parse(
            """
            pkg=apt
            uid=0
            sudo=1
            updates=6
            update_security=0
            update_download_bytes=1000
            update_package=openssl|noble-updates|3.0|0|amd64
            update_package=linux-headers-generic|noble-updates|6.8.0-163.163|0|amd64
            update_package=linux-headers-virtual|noble-updates|6.8.0-163.163|0|amd64
            update_package=linux-image-virtual|noble-updates|6.8.0-163.163|0|amd64
            update_package=linux-virtual|noble-updates|6.8.0-163.163|0|amd64
            update_package=tmux|noble-updates|3.4|0|amd64
            update_deferred=linux-headers-generic|phased
            update_deferred=linux-headers-virtual|phased
            update_deferred=linux-image-virtual|kept
            update_deferred=linux-virtual|kept
            update_sim_known=1
            update_installable=2
            update_phased=2
            update_kept=2
            full_sim_known=1
            full_new_package=linux-image-6.8.0-163-generic
            full_new_package=linux-modules-6.8.0-163-generic
            full_upgraded_package=linux-image-virtual
            full_upgraded_package=linux-virtual
            full_not_upgraded=2
            """.trimIndent()
        )
        assertEquals(2, state.installableUpdates)
        assertEquals(2, state.phasedUpdates)
        assertEquals(2, state.keptBackUpdates)
        assertEquals(4, state.deferredUpdates)
        assertEquals(
            UpdateDisposition.INSTALLABLE,
            state.updatePackages.first { it.name == "openssl" }.disposition
        )
        assertEquals(
            UpdateDisposition.PHASED,
            state.updatePackages.first { it.name == "linux-virtual" }
                .let { state.updatePackages.first { p -> p.name == "linux-headers-generic" }.disposition }
        )
        assertEquals(
            UpdateDisposition.KEPT_BACK,
            state.updatePackages.first { it.name == "linux-virtual" }.disposition
        )
        assertNull(MaintenanceTask.UPDATE.blocker(state))
        assertNull(MaintenanceTask.FULL_UPGRADE.blocker(state))
        assertTrue(
            MaintenanceTask.FULL_UPGRADE.confirmationDetails(state)
                ?.contains("هشدار صریح") == true
        )
        assertTrue(
            MaintenanceTask.FULL_UPGRADE.confirmationDetails(state)
                ?.contains("linux-image-6.8.0-163-generic") == true
        )
        val full = MaintenanceRun.script(MaintenanceTask.FULL_UPGRADE, state, 22)
        assertTrue(full.contains("full-upgrade"))
        assertTrue(full.contains("simulation now removes or downgrades packages; refusing"))
        assertTrue(MaintenanceProbe.command.contains("timeout 8 apt-get -s -o Debug::NoLocking=true upgrade"))
        assertTrue(MaintenanceProbe.command.contains("deferred due to phasing"))
        assertTrue(MaintenanceProbe.command.contains("packages have been kept back"))

        val onlyDeferred = state.copy(installableUpdates = 0)
        assertNotNull(MaintenanceTask.UPDATE.blocker(onlyDeferred))
        assertEquals("۴ نگه‌داشته‌شده", MaintenanceTask.UPDATE.stateLabel(onlyDeferred))

        val phasedOnly = state.copy(
            installableUpdates = 0, phasedUpdates = 4, keptBackUpdates = 0
        )
        assertTrue(
            MaintenanceTask.FULL_UPGRADE.blocker(phasedOnly)
                ?.contains("مرحله‌بندی اوبونتو را دور نمی‌زند") == true
        )
        val removals = state.copy(
            fullUpgradeRemovedPackages = listOf("old-kernel")
        )
        assertTrue(
            MaintenanceTask.FULL_UPGRADE.blocker(removals)
                ?.contains("old-kernel") == true
        )
        val downgrades = state.copy(
            fullUpgradeDowngradedPackages = listOf("openssl")
        )
        assertTrue(
            MaintenanceTask.FULL_UPGRADE.blocker(downgrades)
                ?.contains("openssl") == true
        )
        val result = MaintenanceFeedback.result(
            MaintenanceTask.UPDATE, true, state, state, 10
        )
        assertEquals(2, result.remainingPhasedPackages.size)
        assertEquals(2, result.remainingKeptBackPackages.size)
    }

    @Test
    fun operationHistoryCodecRoundTripsAndCaps() {
        val records = listOf(
            OperationHistoryRecord(MaintenanceTask.PACKAGE_REFRESH, true, 1_700_000_100),
            OperationHistoryRecord(MaintenanceTask.UPDATE, false, 1_700_000_000),
            OperationHistoryRecord(MaintenanceTask.FULL_UPGRADE, null, 1_699_999_900)
        )
        assertEquals(records, OperationHistoryCodec.decode(
            OperationHistoryCodec.encode(records)
        ))
        assertEquals(emptyList<OperationHistoryRecord>(),
            OperationHistoryCodec.decode(null))
        assertEquals(emptyList<OperationHistoryRecord>(),
            OperationHistoryCodec.decode("garbage|line"))
        var history = records
        repeat(12) { index ->
            history = OperationHistoryCodec.append(
                history,
                OperationHistoryRecord(
                    MaintenanceTask.UPDATE, true, 1_700_001_000L + index
                )
            )
        }
        assertEquals(OperationHistoryCodec.MAX_RECORDS, history.size)
        assertEquals(1_700_001_011L, history.first().finishedAtEpochSeconds)
    }
    @Test
    fun mirrorTasksConfirmAndScriptsAreReversible() {
        for (task in listOf(
            MaintenanceTask.APT_MIRROR,
            MaintenanceTask.APT_MIRROR_RESTORE,
            MaintenanceTask.AYENEH
        )) {
            assertTrue(task.isMirrorTask)
            assertTrue(task.needsMirrorConfirmation)
            assertFalse(task.isUpdateTask)
        }
        val state = rootState().copy(
            aptMirror = "https://archive.ubuntu.com/ubuntu",
            aptMirrorCount = 3,
            aptMirrorBackup = true,
            ayenehInstalled = false,
            cargoAvailable = true,
            gitAvailable = true
        )
        assertNull(MaintenanceTask.APT_MIRROR.blocker(state))
        assertNull(MaintenanceTask.APT_MIRROR_RESTORE.blocker(state))
        assertNull(MaintenanceTask.AYENEH.blocker(state))
        assertTrue(
            MaintenanceTask.AYENEH.blocker(
                state.copy(cargoAvailable = false)
            )?.contains("چک‌سام") == true
        )
        assertTrue(
            MaintenanceTask.APT_MIRROR.blocker(
                state.copy(packageManager = "dnf")
            )?.contains("dnf") == true
        )
        val parsed = MaintenanceProbe.parse(
            "pkg=apt\napt_mirror=https://archive.ubuntu.com/ubuntu\n" +
                "apt_mirror_count=3\napt_mirror_backup=1\n" +
                "apt_mirror_backup_epoch=1700000000\nayeneh_installed=0\n" +
                "cargo_available=1\ngit_available=1"
        )
        assertEquals("https://archive.ubuntu.com/ubuntu", parsed.aptMirror)
        assertEquals(3, parsed.aptMirrorCount)
        assertEquals(true, parsed.aptMirrorBackup)
        assertEquals(false, parsed.ayenehInstalled)
        assertTrue(MaintenanceProbe.command.contains("apt_mirror="))
        assertTrue(MaintenanceProbe.command.contains("sources.list.d"))
        val mirror = MaintenanceRun.script(MaintenanceTask.APT_MIRROR, state, 22)
        assertTrue(mirror.contains("mirror candidate"))
        assertTrue(mirror.contains("dists/"))
        assertTrue(mirror.contains("InRelease"))
        assertTrue(mirror.contains("snapshot_sources"))
        assertTrue(mirror.contains("apt-mirror-latest"))
        assertTrue(mirror.contains("mirror rollback done"))
        assertFalse(mirror.contains("§"))
        val restore = MaintenanceRun.script(
            MaintenanceTask.APT_MIRROR_RESTORE, state, 22
        )
        assertTrue(restore.contains("mirror restored"))
        assertTrue(restore.contains("before-restore"))
        assertFalse(restore.contains("§"))
        val ayeneh = MaintenanceRun.script(MaintenanceTask.AYENEH, state, 22)
        assertTrue(ayeneh.contains("pasta-engineers/ayeneh"))
        assertTrue(ayeneh.contains("e39f1f066f5f30c761d2180a8c8b7b1f6ad823e7"))
        assertTrue(ayeneh.contains("build --release --locked -p ayeneh-cli"))
        assertTrue(ayeneh.contains("ayeneh-cli run"))
        assertFalse(ayeneh.contains("releases/download"))
        assertFalse(ayeneh.contains("§"))
    }

    @Test
    fun stage1aFirewallSafetyF03ToF07() {
        FirewallActionConfig.clear()
        // F-05: (v6) and app-profile rules parse; OpenSSH guards 22.
        val v6 = UfwRule.parse("[ 4] 2222/tcp (v6) ALLOW IN Anywhere (v6)")
        assertEquals(2222, v6?.port)
        assertEquals("Anywhere", v6?.from)
        assertEquals(true, v6?.ipv6)
        // Bare port, range, interface and FWD forms stay visible
        // and guarded semantically, never invisible.
        assertEquals(22, UfwRule.parse("[ 1] 22 ALLOW IN Anywhere")?.port)
        val range = UfwRule.parse("[ 2] 8000:8010/tcp ALLOW IN Anywhere")
        assertTrue(8005 in (range?.guardedPorts ?: emptySet()))
        assertEquals(
            22,
            UfwRule.parse("[ 3] 22/tcp on eth0 ALLOW IN Anywhere")?.port
        )
        assertEquals(
            "FWD",
            UfwRule.parse("[ 6] 53/udp ALLOW FWD Anywhere")?.direction
        )
        val unknown = UfwRule.parse("[ 7] something ALLOW IN Anywhere extra")
        assertEquals("something", unknown?.appProfile)
        val openssh = UfwRule.parse("[ 5] OpenSSH ALLOW IN Anywhere")
        assertEquals("OpenSSH", openssh?.appProfile)
        assertTrue(22 in (openssh?.guardedPorts ?: emptySet()))
        val state = rootState().copy(
            ufwInstalled = true, ufwActive = true,
            fail2banInstalled = true, fail2banActive = true,
            fail2banJails = listOf("sshd"),
            sshConnectionPort = 22,
            dockerPublishedPorts = setOf(8000),
            ufwRules = listOfNotNull(openssh)
        )
        FirewallActionConfig.selectedRule = openssh
        assertNotNull(MaintenanceTask.UFW_RULE_DELETE.blocker(state))
        val deleteOpenssh = MaintenanceRun.script(
            MaintenanceTask.UFW_RULE_DELETE, state, 22
        )
        assertTrue(deleteOpenssh.contains("protected or ununderstood rule refused"))
        FirewallActionConfig.clear()
        // Probe and parser no longer cap rules at all.
        assertFalse(MaintenanceProbe.command.contains("head -n 200"))
        assertFalse(MaintenanceProbe.command.contains("head -n 1000"))

        // F-06: real port wins over profile port; unknown fails closed.
        val nat = state.copy(sshConnectionPort = 2222)
        val rate = MaintenanceRun.script(MaintenanceTask.SSH_RATE_LIMIT, nat, 22)
        assertTrue(rate.contains("limit 2222/tcp"))
        assertFalse(rate.contains("limit 22/tcp"))
        val f2bNat = MaintenanceRun.script(MaintenanceTask.FAIL2BAN, nat, 22)
        assertTrue(f2bNat.contains("\"2222\""))
        val noPort = state.copy(sshConnectionPort = null)
        assertNotNull(MaintenanceTask.FAIL2BAN.blocker(noPort))
        assertNotNull(MaintenanceTask.SSH_RATE_LIMIT.blocker(noPort))
        assertNotNull(
            MaintenanceTask.UFW.blocker(noPort.copy(ufwActive = false))
        )
        val f2bNoPort = MaintenanceRun.script(MaintenanceTask.FAIL2BAN, noPort, 22)
        assertTrue(f2bNoPort.contains("real ssh port unknown; nothing changed"))
        assertFalse(f2bNoPort.contains("mrm-sshd.local"))

        // F-07 caps and preservation.
        assertFalse(FirewallActionConfig.isValidIgnoreEntry("203.0.113.0/23"))
        assertTrue(FirewallActionConfig.isValidIgnoreEntry("203.0.113.0/24"))
        assertFalse(FirewallActionConfig.isValidIgnoreEntry("2001:db8::/63"))
        assertTrue(FirewallActionConfig.isValidIgnoreEntry("2001:db8::/64"))
        assertTrue(FirewallActionConfig.isPreservableIgnoreEntry("10.0.0.0/8"))
        val parsed = MaintenanceProbe.parse(
            "fail2ban_ignore=127.0.0.0/8 ::1 10.0.0.0/8 2001:db8::/32\n" +
                "f2b_manual_sshd=1\n"
        )
        assertTrue("10.0.0.0/8" in parsed.fail2banIgnoreIps)
        assertTrue("2001:db8::/32" in parsed.fail2banIgnoreIps)
        assertEquals(true, parsed.fail2banManualSshd)
        assertNotNull(
            MaintenanceTask.FAIL2BAN.blocker(
                state.copy(
                    fail2banManualSshd = true,
                    mrmFail2banApplied = false
                )
            )
        )
        // Merge keeps manual entries; superset verification present.
        val mergeState = state.copy(
            fail2banIgnoreIps = listOf("127.0.0.0/8", "::1", "198.51.100.0/24"),
            mrmFail2banIgnoreIps = listOf("203.0.113.10")
        )
        FirewallActionConfig.ignoreIp = "203.0.113.11"
        val ignore = MaintenanceRun.script(
            MaintenanceTask.FAIL2BAN_IGNORE_IP, mergeState, 22
        )
        assertTrue(ignore.contains("198.51.100.0/24"))
        assertTrue(ignore.contains("203.0.113.10"))
        assertTrue(ignore.contains("203.0.113.11"))
        assertTrue(ignore.contains("for want in"))
        // Legacy broad app entry stays removable.
        val legacy = mergeState.copy(
            mrmFail2banIgnoreIps = listOf("203.0.113.0/16")
        )
        FirewallActionConfig.ignoreIp = "203.0.113.0/16"
        assertNull(MaintenanceTask.FAIL2BAN_IGNORE_IP.blocker(legacy))
        // Ignore change refused when the jail is not readable.
        FirewallActionConfig.ignoreIp = "203.0.113.12"
        assertNotNull(
            MaintenanceTask.FAIL2BAN_IGNORE_IP.blocker(
                mergeState.copy(fail2banActive = false)
            )
        )
        FirewallActionConfig.clear()
        // Backend is evidence-chosen and verified, never hardcoded.
        assertTrue(f2bNat.contains("no verifiable sshd log source"))
        assertTrue(f2bNat.contains("Journal matches"))
        assertTrue(f2bNat.contains("File list"))
        assertTrue(f2bNat.contains("fail2ban-regex"))
        assertTrue(f2bNat.contains("manual sshd jail exists"))

        // F-04: enable is fail-closed and direction is server-real.
        val enable = MaintenanceRun.script(
            MaintenanceTask.UFW,
            rootState().copy(sshConnectionPort = 2222), 22
        )
        assertTrue(enable.contains("ufw already active; nothing changed"))
        assertTrue(enable.contains("ss tcp failed; ufw not enabled"))
        assertTrue(enable.contains("not registered; ufw not enabled"))
        assertTrue(enable.contains("rolled back to disabled"))
        assertTrue(enable.contains("missing after enable"))
        assertTrue(enable.contains("ufw allow 2222/tcp"))
        assertFalse(enable.contains("|| true\n                ufw --force enable"))

        // F-03: probe counting separates proto/action/source,
        // excludes loopback Docker publishes, expands Docker
        // ranges, and stays unknown on probe failure.
        assertTrue(MaintenanceProbe.command.contains("decision_list="))
        assertTrue(MaintenanceProbe.command.contains("source-restricted"))
        assertTrue(MaintenanceProbe.command.contains("docker_unknown"))
        assertTrue(MaintenanceProbe.command.contains("docker_proto_ports"))
        assertTrue(MaintenanceProbe.command.contains("grep -vE '^(127"))
        assertTrue(
            MaintenanceTask.SERVER_HEALTH_REPORT.confirmationDetails(
                state.copy(exposedPortCount = 1)
            )?.contains("Docker") == true
        )
    }
}
