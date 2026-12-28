package com.mrm.server

import com.mrm.server.model.HostKeyVerdict
import com.mrm.server.model.HostKeys
import com.mrm.server.model.PinLock
import com.mrm.server.model.SecuritySettings
import com.mrm.server.model.SecuritySettingsCodec
import com.mrm.server.ssh.HostKeyPinStorageException
import com.mrm.server.ssh.HostKeyPins
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityTest {
    @Test
    fun fingerprintMatchesOpenSshFormat() {
        // SHA-256("abc"), base64 without padding, SHA256: prefix.
        assertEquals(
            "SHA256:ungWv48Bz+pBQUDeXa4iI7ADYaOWF3qctBD/YfIAFa0",
            HostKeys.fingerprint("abc".toByteArray())
        )
        assertFalse(HostKeys.fingerprint("abc".toByteArray()).endsWith("="))
    }

    @Test
    fun algorithmParsedFromKeyBlob() {
        val name = "ssh-ed25519".toByteArray()
        val blob = byteArrayOf(0, 0, 0, name.size.toByte()) + name + ByteArray(32)
        assertEquals("ssh-ed25519", HostKeys.algorithm(blob))
        assertNull(HostKeys.algorithm(byteArrayOf(0, 0)))
        assertNull(HostKeys.algorithm(ByteArray(0)))
        assertNull(HostKeys.algorithm(byteArrayOf(0, 0, 1, 0) + ByteArray(4)))
    }

    @Test
    fun tofuVerdicts() {
        assertEquals(
            HostKeyVerdict.FIRST_USE, HostKeys.verdict(null, "SHA256:aaa")
        )
        assertEquals(
            HostKeyVerdict.FIRST_USE, HostKeys.verdict("", "SHA256:aaa")
        )
        assertEquals(
            HostKeyVerdict.MATCH, HostKeys.verdict("SHA256:aaa", "SHA256:aaa")
        )
        assertEquals(
            HostKeyVerdict.CHANGED, HostKeys.verdict("SHA256:aaa", "SHA256:bbb")
        )
    }

    @Test
    fun hostKeyStoreRequiresRegistrationAndRejectsFailedCommits() {
        val missing = runCatching { HostKeyPins.current(null) }.exceptionOrNull()
        assertTrue(missing is HostKeyPinStorageException)
        assertTrue(missing!!.message!!.contains("آماده نیست"))

        val calls = mutableListOf<Triple<String, String, String?>>()
        val failing = HostKeyPins.Store(
            provider = { null },
            learner = { id, fingerprint, algorithm ->
                calls += Triple(id, fingerprint, algorithm)
                false
            }
        )
        assertNull(failing.lookup("server"))
        assertEquals(failing, HostKeyPins.current(failing))
        val failed = runCatching {
            failing.commit("server", "SHA256:key", "ssh-ed25519")
        }.exceptionOrNull()
        assertTrue(failed is HostKeyPinStorageException)
        assertTrue(failed!!.message!!.contains("ذخیره نشد"))
        assertEquals(listOf(Triple("server", "SHA256:key", "ssh-ed25519")), calls)

        val exception = IllegalStateException("disk failed")
        val throwing = HostKeyPins.Store(provider = { null }, learner = { _, _, _ -> throw exception })
        val thrown = runCatching { throwing.commit("server", "SHA256:key", null) }.exceptionOrNull()
        assertTrue(thrown is HostKeyPinStorageException)
        assertEquals(exception, thrown!!.cause)

        val saved = mutableMapOf<String, String>()
        val working = HostKeyPins.Store(
            provider = { saved[it] },
            learner = { id, fingerprint, _ -> saved[id] = fingerprint; true }
        )
        working.commit("server", "SHA256:key", null)
        assertEquals("SHA256:key", working.lookup("server"))
    }

    @Test
    fun hostKeyStoreNeverTreatsBlankOrUnreadablePinsAsFirstUse() {
        val blank = HostKeyPins.Store(provider = { "  " }, learner = { _, _, _ -> true })
        assertTrue(runCatching { blank.lookup("server") }.exceptionOrNull() is HostKeyPinStorageException)

        val cause = IllegalStateException("read failed")
        val unreadable = HostKeyPins.Store(provider = { throw cause }, learner = { _, _, _ -> true })
        val failure = runCatching { unreadable.lookup("server") }.exceptionOrNull()
        assertTrue(failure is HostKeyPinStorageException)
        assertEquals(cause, failure!!.cause)
    }

    @Test
    fun pinHashVerifiesAndRejects() {
        val (salt, hash) = PinLock.hash("1234")
        assertTrue(PinLock.verify("1234", salt, hash))
        assertFalse(PinLock.verify("1235", salt, hash))
        assertFalse(PinLock.verify("1234", null, hash))
        assertFalse(PinLock.verify("1234", salt, null))
        assertFalse(PinLock.verify("1234", "not-base64!!", hash))
        // Same PIN, different salt -> different stored hash.
        val (salt2, hash2) = PinLock.hash("1234")
        assertFalse(salt == salt2 && hash == hash2)
    }

    @Test
    fun hasPinRequiresRealMaterialAndVerdictNormalizes() {
        val (salt, hash) = PinLock.hash("1234")
        assertTrue(SecuritySettings(pinSalt = salt, pinHash = hash).hasPin)
        // Garbage / truncated material is not a PIN.
        assertFalse(SecuritySettings(pinSalt = "x", pinHash = "y").hasPin)
        assertFalse(
            SecuritySettings(
                pinSalt = java.util.Base64.getEncoder()
                    .encodeToString(ByteArray(8)),
                pinHash = hash
            ).hasPin
        )
        assertFalse(
            SecuritySettings(
                pinSalt = salt,
                pinHash = java.util.Base64.getEncoder()
                    .encodeToString(ByteArray(16))
            ).hasPin
        )
        // Sanitized drops invalid material, but a claimed lock must require recovery.
        val cleaned = SecuritySettings(
            lockEnabled = true, pinSalt = "junk", pinHash = "junk"
        ).sanitized()
        assertFalse(cleaned.lockEnabled)
        assertTrue(cleaned.requiresRecovery)
        assertTrue(cleaned.flagSecure)
        assertEquals(null, cleaned.pinSalt)
        assertEquals(null, cleaned.pinHash)
        // Fingerprint padding/whitespace/case differences still match.
        assertEquals(
            HostKeyVerdict.MATCH,
            HostKeys.verdict("SHA256:abc=", " sha256:abc ")
        )
        assertEquals(
            HostKeyVerdict.CHANGED,
            HostKeys.verdict("SHA256:abc", "")
        )
        // Codec pads missing trailing fields.
        val padded = SecuritySettingsCodec.decode("v1|true|false|15")
        assertEquals(15, padded.autoLockMinutes)
        assertFalse(padded.effectiveLockEnabled)
        assertTrue(padded.requiresRecovery)
        assertFalse(SecuritySettingsCodec.decode("v1|false|false|15").requiresRecovery)
    }

    @Test
    fun pinValidation() {
        assertTrue(PinLock.isValidPin("1234"))
        assertTrue(PinLock.isValidPin("12345678"))
        assertFalse(PinLock.isValidPin("123"))
        assertFalse(PinLock.isValidPin("123456789"))
        assertFalse(PinLock.isValidPin("12a4"))
        assertFalse(PinLock.isValidPin(""))
    }

    @Test
    fun lockoutEscalates() {
        assertEquals(0L, PinLock.lockoutSeconds(0))
        assertEquals(0L, PinLock.lockoutSeconds(4))
        assertEquals(30L, PinLock.lockoutSeconds(5))
        assertEquals(120L, PinLock.lockoutSeconds(8))
        assertEquals(600L, PinLock.lockoutSeconds(11))
        assertEquals(600L, PinLock.lockoutSeconds(50))
    }

    @Test
    fun failedAttemptsAreSharedAndCanBeKeptInMemoryWhenStorageFails() {
        val base = SecuritySettings(lockEnabled = true, flagSecure = true,
            pinSalt = "salt", pinHash = "hash")
        val four = base.copy(failedAttempts = 4)
        val fifth = PinLock.failedAttempt(four, 100)
        assertEquals(5, fifth.failedAttempts)
        assertEquals(130L, fifth.lockedUntilEpochSeconds)
        assertTrue(PinLock.isLockedOut(fifth, 129))
        assertFalse(PinLock.isLockedOut(fifth, 130))
        assertTrue(PinLock.onlyAttemptsChanged(four, fifth))
        assertFalse(PinLock.onlyAttemptsChanged(four, fifth.copy(flagSecure = false)))
        assertFalse(PinLock.onlyAttemptsChanged(four, fifth.copy(lockEnabled = false)))
        assertEquals(0, PinLock.clearAttempts(fifth).failedAttempts)
        assertEquals(0L, PinLock.clearAttempts(fifth).lockedUntilEpochSeconds)
        assertEquals(100, PinLock.failedAttempt(four.copy(failedAttempts = Int.MAX_VALUE), 100).failedAttempts)
        assertEquals(700L, PinLock.failedAttempt(four.copy(failedAttempts = 10), 100).lockedUntilEpochSeconds)
    }

    @Test
    fun autoLockTiming() {
        assertFalse(PinLock.shouldAutoLock(null, 1_000_000, 0))
        assertTrue(PinLock.shouldAutoLock(1_000, 1_001, 0))
        assertFalse(PinLock.shouldAutoLock(0, 4 * 60_000, 5))
        assertTrue(PinLock.shouldAutoLock(0, 5 * 60_000, 5))
        assertTrue(PinLock.shouldAutoLock(0, 31 * 60_000, 30))
    }

    @Test
    fun settingsCodecRoundTripAndMigrationDefaults() {
        // Existing installs have no settings entry: defaults must keep
        // the app unlocked and screenshot-able exactly as before.
        val defaults = SecuritySettingsCodec.decode(null)
        assertFalse(defaults.effectiveLockEnabled)
        assertFalse(defaults.flagSecure)
        assertEquals(5, defaults.autoLockMinutes)

        val (salt, hash) = PinLock.hash("9876")
        val settings = SecuritySettings(
            lockEnabled = true, biometricEnabled = true, autoLockMinutes = 15,
            flagSecure = true, pinSalt = salt, pinHash = hash,
            failedAttempts = 3, lockedUntilEpochSeconds = 12345
        )
        assertEquals(settings, SecuritySettingsCodec.decode(
            SecuritySettingsCodec.encode(settings)
        ))
        // Present corrupt text must require recovery, never silently unlock.
        assertTrue(SecuritySettingsCodec.decode("garbage").requiresRecovery)
        assertTrue(SecuritySettingsCodec.decode("").requiresRecovery)
        assertTrue(SecuritySettingsCodec.decode("v1|invalid|false|5").requiresRecovery)
        assertTrue(SecuritySettingsCodec.decode("v1|false|false|bad").requiresRecovery)
        assertTrue(SecuritySettingsCodec.decode("v1|false|false|5|invalid").requiresRecovery)
        assertTrue(SecuritySettingsCodec.decode("v1|true|false|5|false|bad|bad").requiresRecovery)
        assertTrue(SecuritySettingsCodec.decode("v1|false|false|5|false|||bad").requiresRecovery)
        assertTrue(SecuritySettingsCodec.decode("v1|false|false|5|false|||-1").requiresRecovery)
        assertTrue(SecuritySettingsCodec.decode("v1|false|false|5|false|||0|-1").requiresRecovery)
        assertTrue(SecuritySettingsCodec.decode("garbage").flagSecure)
        // Lock flag without a PIN is never honoured.
        assertFalse(
            SecuritySettings(lockEnabled = true).effectiveLockEnabled
        )
        // Unknown auto-lock values snap to a real choice.
        assertTrue(
            SecuritySettings(autoLockMinutes = 7).sanitized().autoLockMinutes
                in SecuritySettings.AUTO_LOCK_CHOICES
        )
    }
}
