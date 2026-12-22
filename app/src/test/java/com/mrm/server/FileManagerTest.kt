package com.mrm.server

import com.mrm.server.model.FileConflictMode
import com.mrm.server.model.FileManager
import com.mrm.server.model.PersianFormat
import com.mrm.server.model.RemoteEntryKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.Base64

class FileManagerTest {
    private fun b64(value: String): String =
        Base64.getEncoder().encodeToString(value.toByteArray(Charsets.UTF_8))

    @Test fun pathsNormalizeJoinAndBreadcrumbs() {
        assertEquals("/opt/pasarguard", FileManager.normalizePath("//opt/./pasarguard/"))
        assertEquals("/etc", FileManager.normalizePath("/opt/../etc"))
        assertEquals("~", FileManager.normalizePath("~/"))
        assertEquals("~/backups", FileManager.joinPath("~", "backups"))
        assertEquals("/a b/c'd", FileManager.joinPath("/a b", "c'd"))
        assertEquals("/opt", FileManager.parentPath("/opt/pasarguard"))
        assertEquals("/", FileManager.parentPath("/opt"))
        assertNull(FileManager.parentPath("/"))
        assertEquals(
            listOf("خانه" to "/root", "opt" to "/root/opt", "x" to "/root/opt/x"),
            FileManager.breadcrumbs("/root/opt/x", "/root")
        )
        assertEquals(
            listOf("ریشه" to "/", "etc" to "/etc"),
            FileManager.breadcrumbs("/etc", "/root")
        )
        assertEquals("/etc/ foo", FileManager.joinExistingPath("/etc", " foo"))
        assertTrue(FileManager.isProtectedPath("/etc"))
        assertFalse(FileManager.isProtectedPath("/etc/passwd"))
        assertTrue(FileManager.isInside("/opt/app/data", "/opt/app"))
        assertFalse(FileManager.isInside("/opt/application", "/opt/app"))
    }

    @Test fun namesAreValidated() {
        assertNull(FileManager.validateName("گزارش نهایی.tar.gz"))
        assertTrue(FileManager.validateName("") != null)
        assertTrue(FileManager.validateName("a/b") != null)
        assertTrue(FileManager.validateName("..") != null)
        assertTrue(FileManager.validateName(" name") != null)
    }

    @Test fun listingParsesWeirdNamesAndAccess() {
        val output = buildString {
            append("MRM_FILES_V1\n")
            append("path_b64=${b64("/root/my dir")}\n")
            append("home_b64=${b64("/root")}\n")
            append("uid=1000\ngroups=1000 27\nsudo=1\n")
            append("disk_total_kb=1000\ndisk_used_kb=630\ndisk_available_kb=370\n")
            append("ENTRIES\n")
            append("d\t4096\t1760000000.5\t755\troot\troot\t0\t0\tpasarguard\u0000")
            append("f\t1234\t1760000100.0\t640\tuser\tuser\t1000\t1000\tconfig.json\u0000")
            append("f\t42\t1760000200.0\t600\troot\troot\t0\t0\tname\twith\nnewline.txt\u0000")
            append("l\t11\t1760000300.0\t777\troot\troot\t0\t0\tlatest\u0000")
        }
        val listing = FileManager.parseListing(output)!!
        assertEquals("/root/my dir", listing.path)
        assertEquals(63, listing.diskPercent)
        assertTrue(listing.sudoAvailable)
        assertEquals(
            listOf("pasarguard", "config.json", "latest", "name\twith\nnewline.txt"),
            listing.entries.map { it.name }
        )
        assertEquals(RemoteEntryKind.DIRECTORY, listing.entries[0].kind)
        assertFalse(listing.entries[0].writable)
        assertTrue(listing.entries[1].readable)
        assertTrue(listing.entries[1].writable)
        assertFalse(listing.entries[3].readable)
        assertEquals(RemoteEntryKind.SYMLINK, listing.entries[2].kind)
        val privileged = FileManager.parseListing(output, privileged = true)!!
        assertFalse(privileged.currentWritable)
    }

    @Test fun propertiesParsePersianKindAndTarget() {
        val output = """
            MRM_PROPERTIES_V1
            path_b64=${b64("/root/latest")}
            kind=symbolic link
            size=11
            mode=777
            symbolic=lrwxrwxrwx
            owner=root
            group=root
            inode=42
            links=1
            modified=1760000000
            accessed=1760000100
            changed=1760000200
            target_b64=${b64("/opt/app")}
            filesystem=/dev/sda1
            disk_total_kb=1000
            disk_available_kb=370
        """.trimIndent()
        val properties = FileManager.parseProperties(output)!!
        assertEquals("پیوند نمادین", properties.kindLabel)
        assertEquals("/opt/app", properties.symlinkTarget)
        assertEquals(11L, properties.sizeBytes)
    }

    @Test fun commandsQuotePathsAndGuardRoot() {
        val list = FileManager.listCommand("/root/a'b;id")
        // The path is quoted inside the script, then the whole script is
        // quoted again for bash -c, so its quote is escaped twice.
        assertTrue(list.contains("dir='\\''/root/a'\\''\\'\\'''\\''b;id'\\''"))
        assertTrue(list.contains("find . -mindepth 1 -maxdepth 1"))
        val copy = FileManager.copyMoveCommand(
            "/root/a'b", "/opt", move = false,
            conflict = FileConflictMode.KEEP_BOTH, useSudo = true
        )
        assertTrue(copy.startsWith("sudo -n /bin/bash -c "))
        assertTrue(copy.contains("cp -a"))
        assertTrue(copy.contains("(کپی)"))
        assertTrue(copy.contains(".mrm-stage-"))
        assertTrue(copy.contains(".mrm-backup-"))
        val move = FileManager.copyMoveCommand(
            "/root/a", "/opt", move = true,
            conflict = FileConflictMode.REPLACE, useSudo = false
        )
        assertTrue(move.contains("mv --"))
        assertTrue(move.contains("rm -rf"))
        try {
            FileManager.deleteCommand("/", useSudo = true)
            fail("root delete must be blocked")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
        try {
            FileManager.deleteCommand("/etc", useSudo = true)
            fail("protected system path delete must be blocked")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
        try {
            FileManager.renameCommand("/root/a", "../b", useSudo = false)
            fail("rename escape must be blocked")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
    }

    @Test fun transferChunksValidateBase64AndTempNames() {
        val download = FileManager.downloadChunkCommand("/root/a b", 2, useSudo = true)
        assertTrue(download.contains("dd if="))
        assertTrue(download.contains("skip=2"))
        val upload = FileManager.uploadChunkCommand(
            "/root/.mrm-upload-test", "QUJD", first = true, useSudo = false
        )
        assertTrue(upload.contains("base64 -d >"))
        try {
            FileManager.uploadChunkCommand("/root/.mrm-upload-test", "A;id", true, false)
            fail("base64 injection must be blocked")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
        try {
            FileManager.removeTempCommand("/root/important", useSudo = true)
            fail("non-temp removal must be blocked")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
    }

    @Test fun persianBytesAndUptimeParts() {
        assertTrue(PersianFormat.bytes(512).contains("بایت"))
        assertTrue(PersianFormat.bytes(1536).contains("۱·۵"))
        assertTrue(PersianFormat.bytes(1536).contains("کیلوبایت"))
        assertTrue(PersianFormat.bytes(5L * 1024 * 1024).contains("مگابایت"))
        val parts = PersianFormat.uptimeParts(17 * 86_400L + 43 * 60L)
        assertTrue(parts.first.contains("۱۷"))
        assertTrue(parts.first.contains("روز"))
        assertTrue(parts.second.contains("۴۳"))
        assertTrue(parts.second.contains("روشن است"))
    }
}
