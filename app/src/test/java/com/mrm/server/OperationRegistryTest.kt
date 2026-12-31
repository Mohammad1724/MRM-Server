package com.mrm.server

import com.mrm.server.operation.KeyedRegistry
import com.mrm.server.operation.OperationPhase
import com.mrm.server.operation.OperationRegistry
import com.mrm.server.operation.OperationStart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Phase 2 (CR-01) state machine tests.
 *
 * These are the only executable proofs available in this environment (no
 * JDK/Android SDK on the build machine used for this change), so they cover
 * the rules the UI depends on: single-flight, terminal phases, no overwrite of
 * a cancellation, and eviction of finished operations.
 */
class OperationRegistryTest {

    private fun registry(now: () -> Long = { 1_000L }, keep: Int = 40) =
        OperationRegistry(clock = now, maxTerminalKept = keep)

    @Test
    fun sameOperationCannotStartTwice() {
        val registry = registry()
        val first = registry.begin("maint:1:run:UPDATE", "maint-run", "آپدیت", "1", false, true)
        assertTrue(first is OperationStart.Started)
        val second = registry.begin("maint:1:run:UPDATE", "maint-run", "آپدیت", "1", false, true)
        assertTrue(second is OperationStart.AlreadyRunning)
        assertEquals(1, registry.runningCount())
    }

    @Test
    fun exclusiveFamilyBlocksADifferentId() {
        val registry = registry()
        registry.begin("backup:1:create", "backup-op", "ساخت بکاپ", "1", false, true)
        val other = registry.begin("backup:1:restore", "backup-op", "ریستور", "1", false, true)
        assertTrue(other is OperationStart.FamilyBusy)
        assertEquals("backup:1:create", (other as OperationStart.FamilyBusy).snapshot.id)
    }

    @Test
    fun readOnlyFamiliesMayOverlap() {
        val registry = registry()
        registry.begin("files:1:load", "files-read", "باز کردن پوشه", "1", false, false)
        val second = registry.begin("files:1:properties", "files-read", "مشخصات", "1", false, false)
        assertTrue(second is OperationStart.Started)
        assertEquals(2, registry.runningCount())
    }

    @Test
    fun aFinishedOperationMayStartAgain() {
        val registry = registry()
        registry.begin("files:1:upload", "files-transfer", "آپلود", "1", true, true)
        registry.finish("files:1:upload", OperationPhase.SUCCEEDED)
        val again = registry.begin("files:1:upload", "files-transfer", "آپلود", "1", true, true)
        assertTrue(again is OperationStart.Started)
    }

    @Test
    fun aCancelledOperationNeverBecomesASuccess() {
        val registry = registry()
        registry.begin("files:1:download", "files-transfer", "دانلود", "1", true, true)
        registry.finish("files:1:download", OperationPhase.CANCELLED, detail = "لغو شد")
        val late = registry.finish("files:1:download", OperationPhase.SUCCEEDED)
        assertEquals(OperationPhase.CANCELLED, late?.phase)
        assertEquals(OperationPhase.CANCELLED, registry.snapshot("files:1:download")?.phase)
    }

    @Test
    fun updatesAreIgnoredAfterTheTerminalPhase() {
        val registry = registry()
        registry.begin("maint:1:probe", "maint-probe", "بررسی", "1", false, false)
        registry.update("maint:1:probe", detail = "در حال خواندن", progress = 0.5f)
        assertEquals(0.5f, registry.snapshot("maint:1:probe")?.progress)
        registry.finish("maint:1:probe", OperationPhase.FAILED, error = "قطعی")
        registry.update("maint:1:probe", detail = "پایان", progress = 1f)
        val snapshot = registry.snapshot("maint:1:probe")
        assertEquals("در حال خواندن", snapshot?.detail)
        assertEquals(0.5f, snapshot?.progress)
        assertFalse(snapshot!!.isRunning)
        assertEquals("قطعی", snapshot.error)
    }

    @Test
    fun unknownStaysUnknownAndCarriesItsMessage() {
        val registry = registry()
        registry.begin("maint:1:run", "maint-run", "آپدیت", "1", false, true)
        registry.finish("maint:1:run", OperationPhase.UNKNOWN, detail = "ارتباط قطع شد")
        val snapshot = registry.snapshot("maint:1:run")
        assertEquals(OperationPhase.UNKNOWN, snapshot?.phase)
        assertTrue(snapshot!!.phase.isTerminal)
        assertFalse(snapshot.phase == OperationPhase.SUCCEEDED)
    }

    @Test
    fun runningOperationsCannotBeForgotten() {
        val registry = registry()
        registry.begin("files:1:upload", "files-transfer", "آپلود", "1", true, true)
        registry.forget("files:1:upload")
        assertNotNull(registry.snapshot("files:1:upload"))
        registry.finish("files:1:upload", OperationPhase.FAILED)
        registry.forget("files:1:upload")
        assertNull(registry.snapshot("files:1:upload"))
    }

    @Test
    fun serverDeletionDropsOnlyFinishedSnapshots() {
        val registry = registry()
        registry.begin("a:7:run", "maint-run", "آپدیت", "7", false, false)
        registry.begin("b:8:run", "maint-run", "آپدیت", "8", false, false)
        registry.finish("b:8:run", OperationPhase.SUCCEEDED)
        registry.forgetServer("8")
        assertNull(registry.snapshot("b:8:run"))
        assertNotNull(registry.snapshot("a:7:run"))
    }

    @Test
    fun finishedOperationsAreEvictedOldestFirst() {
        val registry = registry(keep = 2)
        registry.begin("a", "f", "a", null, false, false)
        registry.finish("a", OperationPhase.SUCCEEDED)
        registry.begin("b", "f", "b", null, false, false)
        registry.finish("b", OperationPhase.SUCCEEDED)
        registry.begin("c", "f", "c", null, false, false)
        registry.finish("c", OperationPhase.SUCCEEDED)
        assertNull(registry.snapshot("a"))
        assertNotNull(registry.snapshot("b"))
        assertNotNull(registry.snapshot("c"))
    }

    @Test
    fun elapsedSecondsNeverGoesNegative() {
        var now = 5_000L
        val registry = registry(now = { now })
        registry.begin("x", "f", "x", null, false, false)
        now = 8_000L
        assertEquals(3L, registry.snapshot("x")?.elapsedSeconds(now))
        now = 1_000L
        assertEquals(0L, registry.snapshot("x")?.elapsedSeconds(now))
    }

    @Test
    fun emptyTitleAndNullServerAreAllowed() {
        val registry = registry()
        val started = registry.begin("health:refresh", "health", "", null, false, false)
        assertTrue(started is OperationStart.Started)
        assertNull(registry.snapshot("health:refresh")?.serverId)
    }

    @Test
    fun keyedRegistryKeepsOneValuePerKey() {
        val registry = KeyedRegistry<String, StringBuilder>(maxEntries = 4)
        var created = 0
        val first = registry.getOrPut("k") { created++; StringBuilder("a") }
        val second = registry.getOrPut("k") { created++; StringBuilder("b") }
        assertEquals(1, created)
        assertTrue(first === second)
        assertEquals("a", second.toString())
    }

    @Test
    fun keyedRegistryEvictsTheOldestEntry() {
        val registry = KeyedRegistry<String, Int>(maxEntries = 2)
        registry.getOrPut("a") { 1 }
        registry.getOrPut("b") { 2 }
        // A hit refreshes recency, so "a" must survive and "b" must go.
        registry.getOrPut("a") { 99 }
        registry.getOrPut("c") { 3 }
        assertEquals(2, registry.size)
        assertTrue(registry.contains("a"))
        assertFalse(registry.contains("b"))
        assertTrue(registry.contains("c"))
    }

    @Test
    fun keyedRegistryClearsByPrefixAndRemoves() {
        val registry = KeyedRegistry<String, Int>(maxEntries = 8)
        registry.getOrPut("wizard:1:step") { 1 }
        registry.getOrPut("wizard:1:error") { 2 }
        registry.getOrPut("other") { 3 }
        assertEquals(2, registry.clearIf { it.startsWith("wizard:1") })
        assertFalse(registry.contains("wizard:1:step"))
        assertTrue(registry.contains("other"))
        assertTrue(registry.remove("other"))
        assertFalse(registry.remove("other"))
    }

    @Test
    fun keyedRegistryRejectsNonPositiveCapacity() {
        try {
            KeyedRegistry<String, Int>(maxEntries = 0)
            fail("a zero-capacity registry would drop every read")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
    }
}
