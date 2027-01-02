package com.mrm.server

import com.mrm.server.model.BackupCatalog
import com.mrm.server.model.BackupFile
import com.mrm.server.model.BackupFormat
import com.mrm.server.model.BackupKind
import com.mrm.server.model.BackupNames
import com.mrm.server.model.BackupOp
import com.mrm.server.model.BackupProbe
import com.mrm.server.model.BackupRun
import com.mrm.server.model.BackupSchedule
import com.mrm.server.model.BackupState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {

    @Test
    fun catalogCoversPanelsAndTunnelsWithHonestNotes() {
        assertEquals(12, BackupCatalog.targets.size)
        assertEquals(11, BackupCatalog.targets.count { it.kind == BackupKind.PANEL })
        assertEquals(1, BackupCatalog.targets.count { it.kind == BackupKind.TUNNEL })
        for (target in BackupCatalog.targets) {
            assertTrue(target.paths.isNotEmpty())
            assertTrue(target.note.isNotBlank())
            for (path in target.paths) {
                assertFalse(path.startsWith("/"))
                assertFalse(path.contains(".."))
            }
        }
        // Docker-volume limits must stay explicit, never implied covered.
        assertTrue(BackupCatalog.byId("pasarguard")!!.note.contains("Volume"))
        assertTrue(BackupCatalog.byId("remnawave")!!.note.contains("Volume"))
        assertTrue(BackupCatalog.byId("wg-easy")!!.note.contains("Volume"))
        assertTrue(BackupCatalog.byId("netbird")!!.note.contains("Volume"))
    }

    @Test
    fun probeParsesSnapshot() {
        val state = BackupProbe.parse(
            """
            uid=0
            sudo=1
            disk_free_kb=52428800
            openssl=1
            target=pasarguard
            target=tunnels
            target=bogus
            file=mrm-backup-20261222-033000.tar.gz.enc|1048576|1798000000
            file=mrm-backup-20261221-033000.tar.gz|524288|1797913600
            file=evil.sh|10|1797913600
            file=mrm-backup-../escape.tar.gz|10|1797913600
            schedule=daily
            keep=14
            sched_enc=1
            """.trimIndent()
        )
        assertEquals(true, state.isRoot)
        assertTrue(state.canElevate)
        assertEquals(true, state.opensslAvailable)
        assertEquals(setOf("pasarguard", "tunnels"), state.presentTargetIds)
        assertEquals(2, state.presentTargets.size)
        assertEquals(2, state.files.size)
        assertEquals("mrm-backup-20261222-033000.tar.gz.enc", state.files[0].name)
        assertTrue(state.files[0].encrypted)
        assertFalse(state.files[1].encrypted)
        assertEquals(BackupSchedule.DAILY, state.schedule)
        assertEquals(14, state.keepCount)
        assertTrue(state.scheduledEncrypted)
    }

    @Test
    fun probeIsReadOnly() {
        val command = BackupProbe.command
        for (banned in listOf(
            "mkdir", "rm -", "tar -c", "systemctl enable", "systemctl disable",
            "openssl enc", "chmod", "mv ", "cp "
        )) {
            assertFalse("probe must stay read-only: $banned", command.contains(banned))
        }
        assertTrue(command.contains("/var/backups/mrm"))
        assertTrue(command.contains("mrm-backup.timer"))
    }

    @Test
    fun createScriptIsDetachedEncryptedAndPassphraseFree() {
        val targets = listOf(
            BackupCatalog.byId("pasarguard")!!,
            BackupCatalog.byId("tunnels")!!
        )
        val body = BackupRun.createBody(targets, encrypted = true)
        assertTrue(body.contains("add_path opt/pasarguard"))
        assertTrue(body.contains("add_path etc/mrm-tunnels"))
        assertTrue(body.contains("mrm-tunnel-*.service"))
        assertTrue(body.contains("--exclude='var/lib/pasarguard/backups'"))
        assertTrue(body.contains("openssl enc -aes-256-cbc -pbkdf2 -iter 200000"))
        assertTrue(body.contains("sha256sum"))
        assertTrue(body.contains("chmod 700"))
        assertTrue(body.contains("chmod 600"))
        assertTrue(body.contains("mrm-backup-manifest.txt"))

        val launch = BackupRun.launchSpec(BackupOp.CREATE, body, "correct horse battery")
        assertTrue(launch.command.contains("nohup bash"))
        // F-02: passphrase lands only inside the private run
        // directory, exclusively created; no fixed secret path.
        assertTrue(
            launch.command.contains("set -C; cat > \"$run_dir/pass\"")
        )
        assertFalse(launch.command.contains(".mrm-backup-pass"))
        // The passphrase travels only on stdin: never in the launch
        // command (plaintext or base64; remote ps argv) or the script.
        assertFalse(launch.command.contains("correct horse"))
        assertFalse(
            launch.command.contains(
                java.util.Base64.getEncoder().encodeToString(
                    "correct horse battery".toByteArray(Charsets.UTF_8)
                )
            )
        )
        assertEquals("correct horse battery", launch.stdinText)
        assertFalse(BackupRun.script(BackupOp.CREATE, body).contains("correct horse"))
        // No passphrase: stdin empty and no passphrase file at all
        // (the run directory is fresh, so nothing stale exists).
        val plain = BackupRun.launchSpec(BackupOp.CREATE, body, null)
        assertTrue(plain.stdin.isEmpty())
        assertFalse(plain.command.contains("run_dir/pass"))
        assertFalse(plain.command.contains("install -m 600 /dev/stdin"))
        assertTrue(BackupRun.script(BackupOp.CREATE, body).contains("trap finish EXIT"))
        assertTrue(BackupRun.script(BackupOp.CREATE, body).contains("sudo -n bash"))
    }

    @Test
    fun createScriptUnencryptedSkipsOpenssl() {
        val body = BackupRun.createBody(
            listOf(BackupCatalog.byId("x-ui")!!), encrypted = false
        )
        assertFalse(body.contains("openssl enc"))
        assertTrue(body.contains("add_path etc/x-ui"))
    }

    @Test
    fun restoreValidatesPathsAndTakesSafetyBackupFirst() {
        val file = BackupFile("mrm-backup-20261222-033000.tar.gz.enc", 1024, 1798000000)
        val body = BackupRun.restoreBody(file)
        // Checksum verified before anything is written.
        assertTrue(body.contains("sha256sum -c"))
        assertTrue(body.contains("checksum sidecar missing or symlink"))
        assertTrue(body.contains("[ ! -L \"\$SRC\" ]"))
        assertTrue(body.contains("[ \"\${actual%% *}\" = \"\$hash\" ]"))
        assertTrue(body.indexOf("sha256sum -c") < body.indexOf("tar -xzf"))
        // Decrypt with the temp passphrase file, never inline.
        assertTrue(body.contains("openssl enc -d -aes-256-cbc -pbkdf2"))
        assertTrue(body.contains("-pass \"file:$MRM_PASS_FILE\""))
        // Entry validation: traversal and outside-allowed-paths rejected.
        assertTrue(body.contains("*..*|/*)"))
        assertTrue(body.contains("entry outside allowed paths"))
        assertTrue(body.contains("unsafe symlink target"))
        assertTrue(body.contains("opt/pasarguard|opt/pasarguard/*"))
        assertTrue(body.contains("etc/mrm-tunnels|etc/mrm-tunnels/*"))
        assertTrue(body.indexOf("entry outside allowed paths") < body.indexOf("tar -xzf"))
        // Automatic pre-restore safety backup before extraction.
        assertTrue(body.contains("mrm-backup-prerestore-"))
        assertTrue(body.contains("safety backup checksum failed"))
        assertTrue(body.indexOf("mrm-backup-prerestore-") < body.indexOf("tar -xzf"))
        // F-01: only previously running services restart, explicitly.
        assertFalse(body.contains("try-restart"))
        assertTrue(body.contains("systemctl restart \"$svc\""))
        assertTrue(body.contains("ACTIVE_SERVICES"))
        assertTrue(body.contains("docker compose up -d"))
        assertTrue(body.contains("Docker volumes were not restored"))
    }

    @Test
    fun restoreScript_usesStagedUpload_andGuardsEmpty() {
        // Phase 2.1 rewrite: /tmp and /var/backups/mrm are usually different
        // filesystems, so a direct install() is a *copy* that an interruption
        // could truncate under the final backup name. The archive is staged
        // inside the destination, its byte count is verified there, and only
        // then atomically renamed. These assertions pin exactly that contract.
        val finalize = BackupRun.finalizeUploadCommand("mrm-backup-a.tar.gz")
        assertTrue(
            "staging name must live in the destination directory",
            finalize.contains("stage=/var/backups/mrm/.mrm-backup-a.tar.gz.staging")
        )
        assertTrue("symlink probe", finalize.contains("if [ -L \"\$part\" ]"))
        assertTrue("empty staged file is refused", finalize.contains("if [ ! -s \"\$part\" ]"))
        assertTrue(
            "guards run before anything is installed",
            finalize.indexOf("if [ ! -s \"\$part\" ]") < finalize.indexOf("install -m 600")
        )
        assertTrue(
            "the staged copy must never be installed straight to the final name",
            !finalize.contains("install -m 600 \"\$part\" \"\$final\"")
        )
        assertTrue(
            "byte count is compared before promotion",
            finalize.contains("if [ \"\$want\" != \"\$got\" ]")
        )
        assertTrue(
            "verification happens before the rename",
            finalize.indexOf("if [ \"\$want\" != \"\$got\" ]") <
                finalize.indexOf("mv -f \"\$stage\" \"\$final\"")
        )
        assertTrue("promotion is an atomic rename", finalize.contains("mv -f \"\$stage\" \"\$final\""))
        assertTrue("checksum is written for the final name", finalize.contains("sha256sum \"mrm-backup-a.tar.gz\""))
        assertTrue("sidecar is chmod 600", finalize.contains("chmod 600 \"\$side\""))
        assertTrue("a rejected staging file is removed", finalize.contains("rm -f \"\$stage\""))
        // Restore likewise refuses an empty source file and an archive
        // with no entries, before any safety backup or service stop.
        val body = BackupRun.restoreBody(
            BackupFile("mrm-backup-20261222-033000.tar.gz", 1024, 1798000000)
        )
        assertTrue(body.contains("[ -s \"\$SRC\" ]"))
        assertTrue(body.contains("backup file is empty"))
        assertTrue(body.contains("[ -s \"\$TMP/list.txt\" ]"))
        assertTrue(body.contains("archive is empty"))
        assertTrue(body.indexOf("archive is empty") < body.indexOf("mrm-backup-prerestore-"))
        assertTrue(body.indexOf("archive is empty") < body.indexOf("systemctl stop"))
    }

    @Test
    fun restoreRejectsShellMetacharactersInFilename() {
        try {
            BackupRun.restoreBody(BackupFile("mrm-backup-evil';id.tar.gz", 1, 0))
            org.junit.Assert.fail("invalid restore filename must be rejected")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun restorePlainArchiveSkipsDecrypt() {
        val body = BackupRun.restoreBody(
            BackupFile("mrm-backup-20261222-033000.tar.gz", 1024, 1798000000)
        )
        assertFalse(body.contains("openssl enc -d"))
    }

    @Test
    fun scheduleInstallsTimerRetentionAndStoredPassphrase() {
        val body = BackupRun.scheduleBody(BackupSchedule.DAILY, 7, encrypted = true)
        assertTrue(body.contains("/usr/local/lib/mrm/backup.sh"))
        assertTrue(body.contains("KEEP=%s"))
        assertTrue(body.contains("'7'"))
        assertTrue(body.contains("install -m 600 \"$MRM_PASS_FILE\" /etc/mrm-backup.pass"))
        assertTrue(body.contains("OnCalendar=*-*-* 03:30:00"))
        assertTrue(body.contains("Persistent=true"))
        assertTrue(body.contains("systemctl enable --now mrm-backup.timer"))
        // The embedded backup script is base64, not a nested heredoc mess.
        assertTrue(body.contains("base64 -d > /usr/local/lib/mrm/backup.sh"))

        val weekly = BackupRun.scheduleBody(BackupSchedule.WEEKLY, 14, encrypted = false)
        assertTrue(weekly.contains("OnCalendar=Sun *-*-* 03:30:00"))
        assertTrue(weekly.contains("rm -f /etc/mrm-backup.pass"))

        val off = BackupRun.scheduleBody(BackupSchedule.OFF, 7, encrypted = false)
        assertTrue(off.contains("systemctl disable --now mrm-backup.timer"))
        assertTrue(off.contains("rm -f /etc/mrm-backup.pass"))
        assertTrue(off.contains("existing archives kept"))
    }

    @Test
    fun scheduledCreatePrunesBeyondRetention() {
        val body = BackupRun.createBody(
            BackupCatalog.targets, encrypted = false,
            passFile = "/etc/mrm-backup.pass", pruneFromConf = true
        )
        assertTrue(body.contains("/etc/mrm-backup.conf"))
        assertTrue(body.contains("tail -n +"))
        assertTrue(body.contains("prune"))
    }

    @Test
    fun namesAreStrictlyValidated() {
        assertTrue(BackupNames.isValid("mrm-backup-20261222-033000.tar.gz"))
        assertTrue(BackupNames.isValid("mrm-backup-upload-20261222-120000.tar.gz.enc"))
        assertFalse(BackupNames.isValid("../mrm-backup-x.tar.gz"))
        assertFalse(BackupNames.isValid("mrm-backup-x.tar.gz; rm -rf /"))
        assertFalse(BackupNames.isValid("other.tar.gz"))
        assertFalse(BackupNames.isValid("mrm-backup-x.zip"))
        assertEquals(
            "mrm-backup-upload-20261222-120000.tar.gz.enc",
            BackupNames.uploadName("My Backup.tar.gz.enc", "20261222-120000")
        )
        assertEquals(
            "mrm-backup-upload-20261222-120000.tar.gz",
            BackupNames.uploadName("backup.tgz", "20261222-120000")
        )
        assertNull(BackupNames.uploadName("backup.zip", "20261222-120000"))
    }

    @Test
    fun chunkedTransferCommandsAreSafe() {
        assertEquals(0, BackupRun.chunkCount(0))
        assertEquals(1, BackupRun.chunkCount(1))
        assertEquals(2, BackupRun.chunkCount(BackupRun.DOWNLOAD_CHUNK_BYTES + 1L))
        val download = BackupRun.downloadChunkCommand("mrm-backup-a.tar.gz", 3)
        assertTrue(download.contains("dd if=/var/backups/mrm/mrm-backup-a.tar.gz"))
        assertTrue(download.contains("skip=3"))
        assertTrue(download.contains("base64 -w0"))
        val upload = BackupRun.uploadChunkCommand("mrm-backup-a.tar.gz", "aGVsbG8=", first = true)
        assertTrue(upload.contains("base64 -d > /tmp/mrm-backup-a.tar.gz.part"))
        val append = BackupRun.uploadChunkCommand("mrm-backup-a.tar.gz", "aGVsbG8=", first = false)
        assertTrue(append.contains("base64 -d >> /tmp/mrm-backup-a.tar.gz.part"))
        assertTrue(
            BackupRun.finalizeUploadCommand("mrm-backup-a.tar.gz")
                .contains("install -m 600")
        )
        assertTrue(BackupRun.deleteCommand("mrm-backup-a.tar.gz").contains("rm -f"))
    }

    @Test
    fun passphraseAndBlockerRules() {
        assertNotNull(BackupRun.passphraseError("short", "short"))
        // New archives need 12+; old 8-char passphrases still restore.
        assertNotNull(BackupRun.passphraseError("longenough", "longenough"))
        assertNull(BackupRun.passphraseError("longenough12", "longenough12"))
        assertNull(BackupRun.passphraseError("oldpass8"))
        assertNotNull(BackupRun.passphraseError(""))
        val noElevate = BackupState(isRoot = false, passwordlessSudo = false)
        assertNotNull(BackupRun.blocker(noElevate, encrypted = false))
        val noOpenssl = BackupState(isRoot = true, opensslAvailable = false)
        assertNotNull(BackupRun.blocker(noOpenssl, encrypted = true))
        assertNull(BackupRun.blocker(noOpenssl, encrypted = false))
    }

    @Test
    fun pruneExclusionsKeepClampAndPublishAtomicity() {
        val body = BackupRun.createBody(
            BackupCatalog.targets, encrypted = true,
            passFile = "/etc/mrm-backup.pass", pruneFromConf = true
        )
        assertTrue(body.contains("grep -v 'mrm-backup-prerestore-'"))
        assertTrue(body.contains("grep -v 'mrm-backup-upload-'"))
        // Encrypted archive publishes via temp + rename.
        assertTrue(body.contains(".${'$'}NAME.part"))
        assertTrue(body.contains("mv \"${'$'}BDIR/.${'$'}NAME.part\""))
        // Unique names beyond the second.
        assertTrue(body.contains("/dev/urandom"))
        // keepCount clamped in the schedule body itself.
        val clamped = BackupRun.scheduleBody(BackupSchedule.DAILY, 500, false)
        assertTrue(clamped.contains("'90'"))
        assertFalse(clamped.contains("'500'"))
        val clampedLow = BackupRun.scheduleBody(BackupSchedule.DAILY, 0, false)
        assertTrue(clampedLow.contains("'1'"))
        // chunkCount cannot overflow.
        assertEquals(
            Int.MAX_VALUE, BackupRun.chunkCount(Long.MAX_VALUE)
        )
        // Restore rejects link/device/setuid entries, safe extract,
        // fuller service set; tunnels target covers overlay state.
        val restore = BackupRun.restoreBody(
            BackupFile("mrm-backup-a.tar.gz", 10, 1)
        )
        assertTrue(restore.contains("unsafe entry type"))
        // F-01: owner/mode preserved; the old flags root-owned
        // every restored file.
        assertTrue(restore.contains("--same-owner"))
        assertTrue(restore.contains("--same-permissions"))
        assertFalse(restore.contains("--no-same-owner"))
        assertFalse(restore.contains("--no-same-permissions"))
        assertTrue(restore.contains("cloudflared tailscaled zerotier-one"))
        assertTrue(restore.contains("etc/cloudflared"))
        val tunnels = BackupCatalog.byId("tunnels")!!
        assertTrue("etc/cloudflared" in tunnels.paths)
        assertTrue("var/lib/tailscale" in tunnels.paths)
        assertTrue("var/lib/zerotier-one" in tunnels.paths)
        // F-02 launch: unique private run directory, status/log
        // replaced fail-closed, never a fixed script path.
        val launch = BackupRun.launchSpec(
            BackupOp.CREATE, body, "longenough12"
        )
        assertTrue(launch.command.contains("mktemp -d /tmp/.mrm-run.XXXXXX"))
        assertTrue(launch.command.contains("install -m 700 /dev/stdin"))
        assertTrue(launch.command.contains("install -m 600 /dev/null /tmp/.mrm-backup-create.status"))
        assertFalse(launch.command.contains(".mrm-backup-create.sh"))
        assertFalse(launch.command.contains(": > /tmp/.mrm-backup-create.status"))
        assertFalse(launch.command.contains("2>&1 & echo launched"))
    }

    @Test
    fun sizeLabelsUsePersianDigits() {
        assertTrue(BackupFormat.bytes(512).contains("بایت"))
        assertTrue(BackupFormat.bytes(5L * 1024 * 1024).contains("مگابایت"))
        assertTrue(BackupFormat.bytes(5L * 1024 * 1024).contains("۵"))
        assertTrue(BackupFormat.bytes(3L * 1024 * 1024 * 1024).contains("گیگابایت"))
        assertTrue(
            BackupFormat.bytes(3L * 1024 * 1024 * 1024 * 1024).contains("ترابایت")
        )
        // Half-up: 1.25 MiB shows ۱·۳, not truncated ۱·۲.
        assertTrue(BackupFormat.bytes(1310720).contains("۱·۳"))
    }

    @Test
    fun restoreFailureRollsBackAndTarExitOneFails() {
        val body = BackupRun.restoreBody(
            BackupFile("mrm-backup-a.tar.gz", 10, 1)
        )
        // Any nonzero tar exit is failure, including exit 1.
        assertTrue(body.contains("if [ \"$tar_code\" -ne 0 ]"))
        assertFalse(body.contains("-gt 1 ]; then echo \"[mrm] extract failed"))
        // Rollback uses the checksum-verified safety backup and
        // restarts the previously running services/compose stacks.
        assertTrue(body.contains("rolling back from the pre-restore safety backup"))
        assertTrue(body.contains("sha256sum -c \"$PRE.sha256\""))
        assertTrue(body.contains("rollback extract finished"))
        assertTrue(body.contains("exit 20"))
        // Compose failure is a failure exit, never a silent warning.
        assertTrue(body.contains("compose up failed in"))
        assertTrue(body.contains("exit 22"))
        assertFalse(body.contains("warning: compose up failed"))
        // Only compose stacks that were running come back.
        assertTrue(body.contains("docker compose ps -q"))
        assertTrue(body.contains("COMPOSE_DIRS"))
        // Safety backup tar exit 1 aborts before anything changes;
        // owner is numeric; absent roots are removed on rollback;
        // running compose stacks stop before extract; restart is
        // verified active; restart/compose failure rolls back.
        assertTrue(body.contains("if [ \"$pre_code\" -ne 0 ]"))
        assertTrue(body.contains("--numeric-owner"))
        assertTrue(body.contains("--delay-directory-restore"))
        assertTrue(body.contains("ABSENT_PATHS"))
        assertTrue(body.contains("docker compose stop"))
        assertTrue(body.contains("service not active after restart"))
        assertTrue(body.contains("exit 21"))
        assertTrue(body.contains("exit 23"))
    }
}
