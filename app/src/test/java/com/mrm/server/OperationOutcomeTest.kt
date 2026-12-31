package com.mrm.server

import com.mrm.server.model.BackupNames
import com.mrm.server.model.BackupRun
import com.mrm.server.model.FileManager
import com.mrm.server.model.FileConflictMode
import com.mrm.server.operation.OperationImpact
import com.mrm.server.operation.OperationPhase
import com.mrm.server.operation.OperationRegistry
import com.mrm.server.operation.OperationSnapshot
import com.mrm.server.operation.OperationStart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 2.1 outcome/lock tests (D3, D5, R9).
 *
 * Scope, stated honestly: these are pure-JVM tests of the state machine and of
 * the generated server-side scripts. They do **not** exercise Android
 * `startForeground()` (D1), the notification action, or a real SSH transfer,
 * because this environment has no JDK/Android SDK and therefore no way to run
 * either a unit-test task or an instrumented test. Everything below is written
 * to run under the project's existing JUnit 4 setup as soon as a build machine
 * is available.
 */
class OperationOutcomeTest {

    private fun registry(now: () -> Long = { 1_000L }) =
        OperationRegistry(clock = now)

    // ---------------------------------------------------------------- D3 ----

    @Test
    fun finishRecordsTheRealTerminalPhase() {
        val registry = registry()
        assertTrue(registry.begin("op", "fam", "title", "srv", false, true) is OperationStart.Started)
        registry.finish("op", OperationPhase.SUCCEEDED, detail = "ok")
        assertEquals(OperationPhase.SUCCEEDED, registry.snapshot("op")?.phase)
        assertFalse(registry.snapshot("op")!!.isRunning)
    }

    @Test
    fun failedStaysFailedAndIsNeverGreen() {
        val registry = registry()
        registry.begin("op", "fam", "title", "srv", false, true)
        registry.finish("op", OperationPhase.FAILED, error = "exit 1")
        assertEquals(OperationPhase.FAILED, registry.snapshot("op")?.phase)
        // A late success callback must not repaint a failure.
        registry.finish("op", OperationPhase.SUCCEEDED, detail = "late")
        assertEquals(OperationPhase.FAILED, registry.snapshot("op")?.phase)
        assertEquals("exit 1", registry.snapshot("op")?.error)
    }

    @Test
    fun aLateResultNeverOverwritesACancellation() {
        val registry = registry()
        registry.begin("op", "fam", "title", "srv", false, true)
        registry.finish("op", OperationPhase.CANCELLED, detail = "لغو شد")
        registry.finish("op", OperationPhase.SUCCEEDED, detail = "done")
        assertEquals(OperationPhase.CANCELLED, registry.snapshot("op")?.phase)
    }

    @Test
    fun unknownIsNotSuccessAndIsNotOverwritten() {
        val registry = registry()
        registry.begin("op", "fam", "title", "srv", false, true)
        registry.finish("op", OperationPhase.UNKNOWN, detail = "نتیجه معلوم نیست")
        val snapshot = registry.snapshot("op")!!
        assertEquals(OperationPhase.UNKNOWN, snapshot.phase)
        assertTrue(snapshot.phase.isTerminal)
        registry.finish("op", OperationPhase.SUCCEEDED, detail = "late")
        assertEquals(OperationPhase.UNKNOWN, registry.snapshot("op")?.phase)
    }

    @Test
    fun progressUpdatesAreIgnoredOnceTerminal() {
        val registry = registry()
        registry.begin("op", "fam", "title", "srv", false, true)
        registry.finish("op", OperationPhase.UNKNOWN, detail = "base")
        registry.update("op", detail = "overwrite?", progress = 1f)
        assertEquals("base", registry.snapshot("op")?.detail)
        assertNull(registry.snapshot("op")?.progress)
    }

    @Test
    fun finishedOperationLeavesTheRunningSet() {
        val registry = registry()
        registry.begin("op", "fam", "title", "srv", false, true)
        assertEquals(1, registry.runningCount())
        registry.finish("op", OperationPhase.SUCCEEDED)
        assertEquals(0, registry.runningCount())
    }

    // ---------------------------------------------------------------- R9 ----

    @Test
    fun unknownRecordKeepsItsFamilyLocked() {
        var now = 10_000L
        val registry = registry(now = { now })
        registry.begin("run:UPDATE", "maint-run", "آپدیت", "1", false, true)
        registry.finish("run:UPDATE", OperationPhase.UNKNOWN, detail = "link lost")

        // A different id of the same family must be refused while UNKNOWN holds.
        val blocked = registry.begin("run:RESTART", "maint-run", "ری‌استارت", "1", false, true)
        assertTrue(blocked is OperationStart.FamilyBusy)
        assertEquals(OperationPhase.UNKNOWN, (blocked as OperationStart.FamilyBusy).snapshot.phase)

        // The lock is bounded: after the TTL the family is usable again.
        now += OperationRegistry.DEFAULT_UNKNOWN_TTL_MILLIS + 1
        val afterTtl = registry.begin("run:RESTART", "maint-run", "ری‌استارت", "1", false, true)
        assertTrue(afterTtl is OperationStart.Started)
    }

    @Test
    fun aFreshCheckReleasesTheUnknownLock() {
        val registry = registry()
        registry.begin("run:UPDATE", "maint-run", "آپدیت", "1", false, true)
        registry.finish("run:UPDATE", OperationPhase.UNKNOWN, detail = "link lost")
        assertTrue(
            registry.begin("run:RESTART", "maint-run", "ری‌استارت", "1", false, true)
                is OperationStart.FamilyBusy
        )
        assertEquals(1, registry.resolveUnknown("maint-run", "1"))
        assertTrue(
            registry.begin("run:RESTART", "maint-run", "ری‌استارت", "1", false, true)
                is OperationStart.Started
        )
    }

    @Test
    fun resolvingUnknownIgnoresOtherServersAndFamilies() {
        val registry = registry()
        // Fixture only: these three records must coexist so the filter below is
        // what is under test. Since 2.2.1 a mutating operation needs a clean
        // server, so seeding them as exclusive mutating work would be refused
        // by the registry itself (that rule is covered by OperationServerLockTest).
        registry.begin("a", "maint-run", "آپدیت", "1", false, false, OperationImpact.READ_ONLY)
        registry.finish("a", OperationPhase.UNKNOWN)
        registry.begin("b", "maint-run", "آپدیت", "2", false, false, OperationImpact.READ_ONLY)
        registry.finish("b", OperationPhase.UNKNOWN)
        registry.begin("c", "backup-op", "ری‌استور", "1", false, false, OperationImpact.READ_ONLY)
        registry.finish("c", OperationPhase.UNKNOWN)

        assertEquals(1, registry.resolveUnknown("maint-run", "1"))
        // Phase 2.2: a fresh check releases the lock but keeps the record, so
        // the unresolved outcome is not silently erased.
        val reviewed = registry.snapshot("a")
        assertNotNull(reviewed)
        assertEquals(OperationPhase.UNKNOWN, reviewed!!.phase)
        assertNotNull(reviewed.reviewedAtMillis)
        assertEquals(OperationPhase.UNKNOWN, registry.snapshot("b")?.phase)
        assertNull(registry.snapshot("b")?.reviewedAtMillis)
        assertEquals(OperationPhase.UNKNOWN, registry.snapshot("c")?.phase)
        assertNull(registry.snapshot("c")?.reviewedAtMillis)
    }

    @Test
    fun resolvingWithNothingUnknownIsANoop() {
        val registry = registry()
        assertEquals(0, registry.resolveUnknown("maint-run", "1"))
    }

    // ---------------------------------------------------------------- D5 ----

    @Test
    fun backupFinalizeStagesInsideTheDestinationDirectory() {
        val script = BackupRun.finalizeUploadCommand("mrm-backup-20260101-120000.tar.gz")
        // Stage name lives beside the final name, so the rename cannot cross a
        // filesystem boundary and lose atomicity.
        assertTrue(
            "staging name must be inside BACKUP_DIR",
            script.contains(
                "stage=" + BackupRun.BACKUP_DIR + "/.mrm-backup-20260101-120000.tar.gz.staging"
            )
        )
        assertTrue(script.contains("mv -f \"\$stage\" \"\$final\""))
        // The temp file is copied into the staging name, never straight to the
        // final name.
        assertTrue(script.contains("install -m 600 \"\$part\" \"\$stage\""))
        assertFalse(script.contains("install -m 600 \"\$part\" \"\$final\""))
    }

    @Test
    fun backupFinalizeVerifiesSizeBeforeTheRename() {
        val script = BackupRun.finalizeUploadCommand("mrm-backup-20260101-120000.tar.gz")
        val sizeCheck = script.indexOf("echo partial")
        val rename = script.indexOf("mv -f \"\$stage\" \"\$final\"")
        assertTrue("size verification must exist", sizeCheck > 0)
        assertTrue("size verification must precede the rename", sizeCheck < rename)
        assertTrue(script.contains("want=\$(size_of \"\$part\")"))
        assertTrue(script.contains("got=\$(size_of \"\$stage\")"))
    }

    @Test
    fun backupFinalizeCleansStagingOnEveryFailurePath() {
        val script = BackupRun.finalizeUploadCommand("mrm-backup-20260101-120000.tar.gz")
        // symlink/empty/exists pre-checks, size mismatch, user-path move
        // failure and sudo-path failure all remove the staging file.
        assertTrue(
            "staging must be removed on failure paths",
            script.split("rm -f \"\$stage\"").size - 1 >= 3
        )
        assertTrue(script.contains("sudo -n rm -f \"\$stage\""))
        // A partial file must never appear under the final name: nothing is
        // ever redirected straight onto $final, the only way in is the mv of a
        // verified stage.
        assertEquals(0, script.split("> \"\$final\"").size - 1)
    }

    @Test
    fun backupFinalizeDeletesTheTempFileOnlyAfterSuccess() {
        val script = BackupRun.finalizeUploadCommand("mrm-backup-20260101-120000.tar.gz")
        val rmPart = script.indexOf("rm -f \"\$part\"")
        assertTrue(rmPart > 0)
        // The temp file is removed after the rename produced the final file.
        assertTrue(rmPart > script.indexOf("mv -f \"\$stage\" \"\$final\""))
        assertTrue(script.contains("echo done"))
        assertTrue(script.contains("exit 15"))
    }

    @Test
    fun backupFinalizeRejectsUnsafeNames() {
        for (bad in listOf("", "..", "../etc/passwd", "a b.tar.gz", "-rf.tar.gz")) {
            val rejected = try {
                BackupRun.finalizeUploadCommand(bad)
                false
            } catch (expected: IllegalArgumentException) {
                true
            }
            assertTrue("name must be rejected: '$bad'", rejected)
            assertFalse(BackupNames.isValid(bad))
        }
    }

    @Test
    fun fileManagerFinalizeKeepsTheSameAtomicShape() {
        val script = FileManager.finalizeUploadCommand(
            tempPath = "/tmp/.mrm-upload-1",
            destinationDirectory = "/srv/data",
            fileName = "notes.txt",
            conflict = FileConflictMode.REPLACE,
            useSudo = false
        )
        // Reference pattern: a staging name inside the destination directory,
        // an EXIT trap that removes it, and a rename as the only way in.
        assertTrue(script.contains(".mrm-stage-"))
        assertTrue(script.contains("trap cleanup_stage EXIT"))
        assertTrue(script.contains("cleanup_stage() { rm -rf -- \"\$staging\"; }"))
        assertTrue(script.contains("mv -- \"\$staging\" \"\$dest\""))
    }

    @Test
    fun snapshotKeepsFamilyLockedIsExplicitAboutRunning() {
        val running = OperationSnapshot(
            id = "x", family = "f", title = "t", serverId = "1",
            phase = OperationPhase.RUNNING, startedAtMillis = 0L
        )
        assertTrue(running.keepsFamilyLocked(5_000L, 1_000L))

        val succeeded = running.copy(
            phase = OperationPhase.SUCCEEDED, finishedAtMillis = 0L
        )
        assertFalse(succeeded.keepsFamilyLocked(5_000L, 1_000L))

        val unknownFresh = running.copy(
            phase = OperationPhase.UNKNOWN, finishedAtMillis = 0L
        )
        assertTrue(unknownFresh.keepsFamilyLocked(999L, 1_000L))
        assertFalse(unknownFresh.keepsFamilyLocked(1_000L, 1_000L))
    }
}
