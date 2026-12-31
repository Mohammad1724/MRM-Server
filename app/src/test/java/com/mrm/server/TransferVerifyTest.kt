package com.mrm.server

import com.mrm.server.model.BackupNames
import com.mrm.server.model.BackupRun
import com.mrm.server.model.FileManager
import com.mrm.server.model.parseSizeLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Phase 2 (CR-01) server-side transfer verification.
 *
 * The upload path must prove the staged byte count before renaming the temp
 * file into the final name; these tests pin the command shape and the parser
 * so a short transfer can never be finalized silently.
 */
class TransferVerifyTest {

    @Test
    fun sizeLineIsParsedStrictly() {
        assertEquals(1_234L, parseSizeLine("size=1234"))
        assertEquals(0L, parseSizeLine("size=0"))
        assertEquals(42L, parseSizeLine("noise\nsize=42\nmore noise"))
        assertNull(parseSizeLine("size=abc"))
        assertNull(parseSizeLine("size=-5"))
        assertNull(parseSizeLine("missing"))
        assertNull(parseSizeLine(""))
    }

    @Test
    fun backupTempSizeCommandReadsTheStagedFile() {
        val name = "mrm-backup-upload-20260101-101010.tar.gz"
        assertTrue(BackupNames.isValid(name))
        val command = BackupRun.tempSizeCommand(name)
        assertTrue(command.contains("/tmp/$name.part"))
        assertTrue(command.contains("stat -c %s"))
        assertTrue(command.contains("printf 'size=%s\\n'"))
        // A symlinked or missing staging file is refused, never measured.
        assertTrue(command.contains("[ -L /tmp/$name.part ]"))
        assertTrue(command.contains("[ ! -f /tmp/$name.part ]"))
    }

    @Test
    fun backupCleanupCommandOnlyTouchesTheStagedFile() {
        val name = "mrm-backup-upload-20260101-101010.tar.gz"
        val command = BackupRun.cleanupUploadCommand(name)
        assertEquals("rm -f /tmp/$name.part && echo cleaned", command)
    }

    @Test
    fun backupCommandsRejectAnUnsafeName() {
        try {
            BackupRun.tempSizeCommand("../../etc/passwd")
            fail("path traversal must be rejected")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
        try {
            BackupRun.cleanupUploadCommand("mrm-backup-..tar.gz")
            fail("dot-dot must be rejected")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun fileManagerTempSizeOnlyMeasuresUploadTemps() {
        val command = FileManager.tempSizeCommand("/root/site/.mrm-upload-abc", useSudo = false)
        assertTrue(".mrm-upload-abc must be measured", command.contains(".mrm-upload-abc"))
        assertTrue("size must come from stat", command.contains("stat -c %s"))
        // The script is wrapped by privileged() -> shellQuote(), so inner single
        // quotes are re-escaped; assert the marker, not the original quoting.
        assertTrue("probe must print a size= line", command.contains("size=%s"))
        assertTrue("probe must be a printf", command.contains("printf "))
        try {
            FileManager.tempSizeCommand("/root/important.txt", useSudo = false)
            fail("a non-temp file must never be measured by this path")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun fileManagerTempSizeQuotesThePath() {
        // A quote inside the temp name must be escaped, never left to break out.
        val hostile = "/root/.mrm-upload-a'; touch pwned; echo '"
        val command = FileManager.tempSizeCommand(hostile, useSudo = true)
        assertTrue(command.contains("sudo -n"))
        assertTrue(command.contains("'\\''"))
        assertTrue(command.contains(".mrm-upload-a"))
        assertNull(FileManager.normalizePath(""))
        assertEquals(hostile, FileManager.normalizePath(hostile))
    }
}
