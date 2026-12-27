package com.mrm.server

import com.mrm.server.model.MaintenanceFeedback
import com.mrm.server.model.MaintenanceFocus
import com.mrm.server.model.MaintenanceProbe
import com.mrm.server.model.MaintenanceRun
import com.mrm.server.model.MaintenanceState
import com.mrm.server.model.PendingUpdate
import com.mrm.server.model.UpdateDisposition
import com.mrm.server.model.UpdateOverview
import com.mrm.server.model.UpdateOverviewKind
import com.mrm.server.model.UpdateTaskHint
import com.mrm.server.model.updateHint
import com.mrm.server.model.UpdateCountSnapshot
import com.mrm.server.model.MaintenanceTask
import com.mrm.server.model.isUpdateTask
import com.mrm.server.model.needsUpdateConfirmation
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
        mrmBbrApplied = false,
        swapTotalKb = 0,
        diskFreeKb = 50L * 1024 * 1024,
        fail2banInstalled = false,
        fail2banActive = false,
        ufwInstalled = false,
        ufwActive = false,
        mrmSshHardening = false,
        unattendedActive = false,
        timeSyncActive = false,
        journalUsage = "1.2G",
        mrmJournalLimit = false,
        dockerVersion = "Docker version 27.0.0",
        listeningTcpPorts = setOf(22, 8000, 2097)
    )

    @Test
    fun catalogCoversWholeStageWithHonestRisks() {
        assertEquals(15, MaintenanceTask.entries.size)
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
            mrm_bbr=0
            swap_kb=0
            disk_free_kb=52428800
            f2b_installed=0
            f2b_active=0
            ufw_installed=1
            ufw_active=0
            mrm_ssh=0
            unattended=0
            ntp=no
            tz=Europe/Berlin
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
        assertEquals(false, state.timeSyncActive)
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
            MaintenanceTask.TIME_SYNC.blocker(state.copy(timeSyncActive = true))
        )
        assertNotNull(
            MaintenanceTask.UPDATE.blocker(state.copy(packageManager = null))
        )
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
        assertTrue(
            MaintenanceRun.script(MaintenanceTask.BBR, applied, 22)
                .contains("rm -f /etc/sysctl.d/99-mrm-bbr.conf")
        )
        assertTrue(
            MaintenanceRun.script(MaintenanceTask.BBR, rootState(), 22)
                .contains("tcp_available_congestion_control")
        )
        assertTrue(
            MaintenanceRun.script(MaintenanceTask.JOURNAL, applied, 22)
                .contains("rm -f /etc/systemd/journald.conf.d/99-mrm.conf")
        )
        assertEquals("خاموش کردن BBR", MaintenanceTask.BBR.actionLabel(applied))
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
        assertTrue(launch.command.contains("[ ! -L /tmp/.mrm-maint-update.sh ]"))
        assertTrue(launch.command.contains(": > /tmp/.mrm-maint-update.status"))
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
        val f2b = MaintenanceRun.script(MaintenanceTask.FAIL2BAN, rootState(), sshPort = 2222)
        assertTrue(f2b.contains("port = %s"))
        assertTrue(f2b.contains("\"2222\""))
        assertTrue(f2b.contains("jail.local.mrm-backup"))
        assertTrue(f2b.contains("/etc/fail2ban/jail.d/mrm-sshd.local"))
        assertFalse(f2b.contains("> /etc/fail2ban/jail.local"))
        assertTrue(swap.contains("[ -L /swapfile ]"))
        assertTrue(swap.contains("not a swap file"))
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
}
