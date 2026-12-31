package com.mrm.server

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
 * Phase 2.2 (R9) cross-family safety tests.
 *
 * These are pure-JVM tests of the state machine: no Android, no SSH. They pin
 * the rule the app needs — an unresolved or still-running *destructive or
 * irreversible* operation on a server blocks another such operation of a
 * **different** family on the same server, while read-only recovery work always
 * stays usable — and they pin that neither the TTL nor a review ever rewrites
 * the outcome of the previous operation.
 */
class OperationServerLockTest {

    private var now = 1_000L
    private fun registry() = OperationRegistry(clock = { now })

    private fun OperationRegistry.start(
        id: String,
        family: String,
        // Must match the id shape used everywhere below (`maint:1:...`): the
        // resolveUnknown* calls take the same server id, and a mismatch made
        // three tests resolve nothing and then fail on the still-locked server.
        server: String? = "1",
        impact: OperationImpact
    ) = begin(id, family, "title", server, false, true, impact)

    @Test
    fun onlyReadOnlyIsExemptFromTheCleanServerRule() {
        assertFalse(OperationImpact.READ_ONLY.isSensitive)
        assertFalse(OperationImpact.REVERSIBLE.isSensitive)
        assertTrue(OperationImpact.DESTRUCTIVE.isSensitive)
        assertTrue(OperationImpact.IRREVERSIBLE.isSensitive)
        // Phase 2.2.1: every mutating class needs a clean server, not only the
        // irreversible one; read-only work is the only exemption.
        assertFalse(OperationImpact.READ_ONLY.requiresCleanServer)
        assertTrue(OperationImpact.REVERSIBLE.requiresCleanServer)
        assertTrue(OperationImpact.DESTRUCTIVE.requiresCleanServer)
        assertTrue(OperationImpact.IRREVERSIBLE.requiresCleanServer)
    }

    @Test
    fun unknownSensitiveOperationBlocksAnotherFamilyOnTheSameServer() {
        val registry = registry()
        registry.start("maint:1:run:update", "maint-run", impact = OperationImpact.IRREVERSIBLE)
        registry.finish("maint:1:run:update", OperationPhase.UNKNOWN, detail = "link lost")

        val blocked = registry.start(
            "backup:1:op:restore", "backup-op", impact = OperationImpact.IRREVERSIBLE
        )
        assertTrue(blocked is OperationStart.FamilyBusy)
        assertEquals(OperationPhase.UNKNOWN, (blocked as OperationStart.FamilyBusy).snapshot.phase)
        assertEquals("maint-run", blocked.snapshot.family)
    }

    @Test
    fun aRunningSensitiveOperationBlocksAnotherFamilyToo() {
        val registry = registry()
        registry.start("panel:1:install", "wizard:pasarguard", impact = OperationImpact.IRREVERSIBLE)

        val blocked = registry.start(
            "backup:1:op:restore", "backup-op", impact = OperationImpact.IRREVERSIBLE
        )
        assertTrue(blocked is OperationStart.FamilyBusy)
        assertEquals(OperationPhase.RUNNING, (blocked as OperationStart.FamilyBusy).snapshot.phase)
    }

    @Test
    fun reversibleWorkIsRefusedUntilTheServerStateIsChecked() {
        val registry = registry()
        registry.start("maint:1:run:update", "maint-run", impact = OperationImpact.IRREVERSIBLE)
        registry.finish("maint:1:run:update", OperationPhase.UNKNOWN)

        // A restart is undoable, but "undoable" says nothing about the unknown
        // command it might collide with, so non-conflict cannot be proven.
        assertTrue(
            registry.start("services:1:act", "services", impact = OperationImpact.REVERSIBLE)
                is OperationStart.FamilyBusy
        )
        // After a trustworthy read of the server the reversible work is allowed.
        registry.resolveUnknownForServer("1")
        assertTrue(
            registry.start("services:1:act", "services", impact = OperationImpact.REVERSIBLE)
                is OperationStart.Started
        )
    }

    @Test
    fun readOnlyRecoveryPathsAreNeverBlocked() {
        val registry = registry()
        registry.start("maint:1:run:update", "maint-run", impact = OperationImpact.IRREVERSIBLE)
        registry.finish("maint:1:run:update", OperationPhase.UNKNOWN)

        // The user must be able to re-check: probe, health, logs, listings.
        for ((id, family) in listOf(
            "maint:1:probe" to "maint-probe",
            "backup:1:probe" to "backup-probe",
            "health:1:check" to "health",
            "files:1:load" to "files-read",
            "services:1:log" to "services-read"
        )) {
            assertTrue(
                "recovery path must stay usable: $family",
                registry.start(id, family, impact = OperationImpact.READ_ONLY)
                    is OperationStart.Started
            )
            registry.finish(id, OperationPhase.SUCCEEDED)
        }
    }

    @Test
    fun readOnlyOperationsNeverBlockSensitiveWork() {
        val registry = registry()
        registry.start("files:1:load", "files-read", impact = OperationImpact.READ_ONLY)
        // A running listing is not a reason to refuse an install.
        assertTrue(
            registry.start("wizard:A:install", "wizard:pasarguard", impact = OperationImpact.IRREVERSIBLE)
                is OperationStart.Started
        )
    }

    @Test
    fun destructiveWorkIsRefusedByAnUnknownSensitiveOperation() {
        val registry = registry()
        registry.start("maint:1:run:update", "maint-run", impact = OperationImpact.IRREVERSIBLE)
        registry.finish("maint:1:run:update", OperationPhase.UNKNOWN)

        // Phase 2.2 allowed this; a delete on top of a possibly running upgrade
        // is the unrecoverable combination R9 exists to prevent.
        assertTrue(
            registry.start("files:1:op", "files-op", impact = OperationImpact.DESTRUCTIVE)
                is OperationStart.FamilyBusy
        )
        assertTrue(
            registry.start("terminal:1:exec", "terminal", impact = OperationImpact.DESTRUCTIVE)
                is OperationStart.FamilyBusy
        )
    }

    @Test
    fun destructiveWorkIsRefusedWhileASensitiveOperationIsRunning() {
        val registry = registry()
        registry.start("panel:1:install", "wizard:pasarguard", impact = OperationImpact.IRREVERSIBLE)

        assertTrue(
            registry.start("files:1:op", "files-op", impact = OperationImpact.DESTRUCTIVE)
                is OperationStart.FamilyBusy
        )
        // A read-only listing is still allowed while the install runs.
        assertTrue(
            registry.start("files:1:load", "files-read", impact = OperationImpact.READ_ONLY)
                is OperationStart.Started
        )
    }

    @Test
    fun nonSensitiveRecordsNeverHoldTheServer() {
        val registry = registry()
        registry.start("services:1:act", "services", impact = OperationImpact.REVERSIBLE)
        // A reversible operation of another family does not block mutating work:
        // only sensitive records hold the server lock.
        assertTrue(
            registry.start("files:1:op", "files-op", impact = OperationImpact.DESTRUCTIVE)
                is OperationStart.Started
        )
    }

    @Test
    fun anotherServerIsNotAffected() {
        val registry = registry()
        registry.start("maint:A:run:update", "maint-run", server = "A", impact = OperationImpact.IRREVERSIBLE)
        registry.finish("maint:A:run:update", OperationPhase.UNKNOWN)

        assertTrue(
            registry.start("backup:B:op:restore", "backup-op", server = "B", impact = OperationImpact.IRREVERSIBLE)
                is OperationStart.Started
        )
    }

    @Test
    fun aFreshCheckReleasesTheServerLockWithoutRewritingTheOutcome() {
        val registry = registry()
        registry.start("maint:1:run:update", "maint-run", impact = OperationImpact.IRREVERSIBLE)
        registry.finish("maint:1:run:update", OperationPhase.UNKNOWN, detail = "link lost")
        assertTrue(
            registry.start("backup:1:op:restore", "backup-op", impact = OperationImpact.IRREVERSIBLE)
                is OperationStart.FamilyBusy
        )

        assertEquals(1, registry.resolveUnknownForServer("1"))

        assertTrue(
            registry.start("backup:1:op:restore", "backup-op", impact = OperationImpact.IRREVERSIBLE)
                is OperationStart.Started
        )
        // The record is kept and still says UNKNOWN: a check proves the current
        // state, not that the old command succeeded.
        val previous = registry.snapshot("maint:1:run:update")!!
        assertEquals(OperationPhase.UNKNOWN, previous.phase)
        assertNotNull(previous.reviewedAtMillis)
        assertFalse(previous.keepsServerLocked(now, OperationRegistry.DEFAULT_UNKNOWN_TTL_MILLIS))
    }

    @Test
    fun theTtlStopsBlockingButNeverCountsAsProof() {
        val registry = registry()
        registry.start("maint:1:run:update", "maint-run", impact = OperationImpact.IRREVERSIBLE)
        registry.finish("maint:1:run:update", OperationPhase.UNKNOWN)

        // Still locked just before the window closes.
        now += OperationRegistry.DEFAULT_UNKNOWN_TTL_MILLIS - 1
        assertTrue(
            registry.start("backup:1:op:restore", "backup-op", impact = OperationImpact.IRREVERSIBLE)
                is OperationStart.FamilyBusy
        )

        // The lock cannot last forever, but the outcome stays unknown: the TTL
        // is not evidence and nothing is marked reviewed or successful.
        now += 2
        val previous = registry.snapshot("maint:1:run:update")!!
        assertEquals(OperationPhase.UNKNOWN, previous.phase)
        assertNull(previous.reviewedAtMillis)
        assertTrue(
            registry.start("backup:1:op:restore", "backup-op", impact = OperationImpact.IRREVERSIBLE)
                is OperationStart.Started
        )
    }

    @Test
    fun aFailedOrSucceededOperationNeverLocksTheServer() {
        val registry = registry()
        registry.start("maint:1:run:update", "maint-run", impact = OperationImpact.IRREVERSIBLE)
        registry.finish("maint:1:run:update", OperationPhase.FAILED, error = "exit 1")
        assertTrue(
            registry.start("backup:1:op:restore", "backup-op", impact = OperationImpact.IRREVERSIBLE)
                is OperationStart.Started
        )
    }

    @Test
    fun reviewedUnknownStopsBlockingItsOwnFamilyAsWell() {
        val registry = registry()
        registry.start("maint:1:run:update", "maint-run", impact = OperationImpact.IRREVERSIBLE)
        registry.finish("maint:1:run:update", OperationPhase.UNKNOWN)
        assertEquals(1, registry.resolveUnknown("maint-run", "1"))
        assertTrue(
            registry.start("maint:1:run:reboot", "maint-run", impact = OperationImpact.IRREVERSIBLE)
                is OperationStart.Started
        )
    }

    @Test
    fun aFamilyLockNeverLeaksToAnotherServer() {
        // H6: the same family on a *different* server must stay startable. The
        // lock exists because server A's state is unknown; that says nothing
        // about server B, and the refusal message already speaks per server.
        val registry = registry()
        registry.start("maint:A:run:update", "maint-run", server = "A", impact = OperationImpact.IRREVERSIBLE)
        registry.finish("maint:A:run:update", OperationPhase.UNKNOWN)

        val otherServer = registry.start(
            "maint:B:run:update", "maint-run", server = "B", impact = OperationImpact.IRREVERSIBLE
        )
        assertTrue(otherServer is OperationStart.Started)

        // The server whose state is unknown still refuses the same family.
        val sameServer = registry.start(
            "maint:A:run:reboot", "maint-run", server = "A", impact = OperationImpact.IRREVERSIBLE
        )
        assertTrue(sameServer is OperationStart.FamilyBusy)
    }

    @Test
    fun operationsWithoutAServerStillLockTheirOwnFamily() {
        // serverId is nullable; two local operations must keep excluding each
        // other instead of silently becoming independent.
        val registry = registry()
        registry.start("local:run", "local-run", server = null, impact = OperationImpact.IRREVERSIBLE)
        registry.finish("local:run", OperationPhase.UNKNOWN)

        val again = registry.start(
            "local:run:2", "local-run", server = null, impact = OperationImpact.IRREVERSIBLE
        )
        assertTrue(again is OperationStart.FamilyBusy)
    }

    @Test
    fun theSameOperationIdCannotBeStartedTwiceUnderAServerLock() {
        val registry = registry()
        registry.start("backup:1:op:restore", "backup-op", impact = OperationImpact.IRREVERSIBLE)
        val again = registry.start(
            "backup:1:op:restore", "backup-op", impact = OperationImpact.IRREVERSIBLE
        )
        assertTrue(again is OperationStart.AlreadyRunning)
    }

    @Test
    fun keepsServerLockedIgnoresNonSensitiveRecords() {
        val readOnly = OperationSnapshot(
            id = "x", family = "files-read", title = "t", serverId = "1",
            phase = OperationPhase.RUNNING, startedAtMillis = 0L,
            impact = OperationImpact.READ_ONLY
        )
        assertFalse(readOnly.keepsServerLocked(5_000L, 1_000L))
        assertTrue(readOnly.copy(impact = OperationImpact.DESTRUCTIVE).keepsServerLocked(5_000L, 1_000L))
        // A finished, resolved sensitive operation never blocks.
        assertFalse(
            readOnly.copy(impact = OperationImpact.DESTRUCTIVE, phase = OperationPhase.SUCCEEDED,
                finishedAtMillis = 1L).keepsServerLocked(5_000L, 1_000L)
        )
    }
}
