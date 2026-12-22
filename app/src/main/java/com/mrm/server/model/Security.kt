package com.mrm.server.model

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Security stage pure logic: SSH host-key pinning (TOFU), app-lock PIN
 * hashing, auto-lock timing and attempt lockout. No Android types here so
 * every rule is unit-testable; Android glue (BiometricPrompt, FLAG_SECURE,
 * JSch repository) lives in the activity/ssh layers.
 */

// ---------------------------------------------------------------- host keys

enum class HostKeyVerdict { FIRST_USE, MATCH, CHANGED }

object HostKeys {
    /** Vault entry holding one server's pinned fingerprint. */
    fun vaultId(serverId: String) = "hostkey_$serverId"

    /**
     * OpenSSH-style fingerprint of the raw host-key blob:
     * `SHA256:<base64 without padding>`, identical to `ssh-keygen -lf`.
     */
    fun fingerprint(keyBlob: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(keyBlob)
        return "SHA256:" + Base64.getEncoder().withoutPadding().encodeToString(digest)
    }

    /** Algorithm name is the first length-prefixed string in the blob. */
    fun algorithm(keyBlob: ByteArray): String? {
        if (keyBlob.size < 4) return null
        val len = ((keyBlob[0].toInt() and 0xff) shl 24) or
            ((keyBlob[1].toInt() and 0xff) shl 16) or
            ((keyBlob[2].toInt() and 0xff) shl 8) or
            (keyBlob[3].toInt() and 0xff)
        if (len <= 0 || len > 64 || 4 + len > keyBlob.size) return null
        return String(keyBlob, 4, len, Charsets.US_ASCII)
            .takeIf { name -> name.all { it.code in 33..126 } }
    }

    fun verdict(pinnedFingerprint: String?, presentedFingerprint: String): HostKeyVerdict =
        when {
            pinnedFingerprint.isNullOrBlank() -> HostKeyVerdict.FIRST_USE
            pinnedFingerprint == presentedFingerprint -> HostKeyVerdict.MATCH
            else -> HostKeyVerdict.CHANGED
        }
}

/** Raised instead of connecting when a pinned host key changes. */
class HostKeyChangedException(
    val serverName: String,
    val pinnedFingerprint: String,
    val presentedFingerprint: String
) : Exception(
    "کلید SSH سرور «$serverName» عوض شده و اتصال برای امنیت قطع شد. " +
        "اگر خودت سرور را عوض یا سیستم‌عاملش را تازه نصب کرده‌ای، از ویرایش سرور پین کلید را پاک کن تا کلید تازه ثبت شود؛ " +
        "وگرنه ممکن است کسی وسط راه باشد. کلید قبلی: $pinnedFingerprint — کلید تازه: $presentedFingerprint"
)

// ---------------------------------------------------------------- app lock

data class SecuritySettings(
    val lockEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    /** Minutes in background before re-lock; 0 = immediately. */
    val autoLockMinutes: Int = 5,
    val flagSecure: Boolean = false,
    val pinSalt: String? = null,
    val pinHash: String? = null,
    val failedAttempts: Int = 0,
    val lockedUntilEpochSeconds: Long = 0
) {
    val hasPin: Boolean get() = !pinSalt.isNullOrBlank() && !pinHash.isNullOrBlank()

    /** A lock without a PIN would brick the app; never honour it. */
    val effectiveLockEnabled: Boolean get() = lockEnabled && hasPin

    fun sanitized(): SecuritySettings = copy(
        autoLockMinutes = autoLockMinutes.coerceIn(AUTO_LOCK_CHOICES),
        failedAttempts = failedAttempts.coerceIn(0, 100),
        lockedUntilEpochSeconds = lockedUntilEpochSeconds.coerceAtLeast(0)
    )

    companion object {
        val AUTO_LOCK_CHOICES = listOf(0, 1, 5, 15, 30)
        const val VAULT_ID = "security_settings_v1"
    }
}

private fun Int.coerceIn(choices: List<Int>): Int =
    if (this in choices) this else choices.minByOrNull { kotlin.math.abs(it - this) } ?: 5

object SecuritySettingsCodec {
    fun encode(s: SecuritySettings): String = listOf(
        "v1", s.lockEnabled, s.biometricEnabled, s.autoLockMinutes, s.flagSecure,
        s.pinSalt.orEmpty(), s.pinHash.orEmpty(), s.failedAttempts,
        s.lockedUntilEpochSeconds
    ).joinToString("|")

    fun decode(text: String?): SecuritySettings {
        if (text.isNullOrBlank()) return SecuritySettings()
        val f = text.split("|")
        if (f.size != 9 || f[0] != "v1") return SecuritySettings()
        return SecuritySettings(
            lockEnabled = f[1].toBooleanStrictOrNull() ?: false,
            biometricEnabled = f[2].toBooleanStrictOrNull() ?: false,
            autoLockMinutes = f[3].toIntOrNull() ?: 5,
            flagSecure = f[4].toBooleanStrictOrNull() ?: false,
            pinSalt = f[5].takeIf { it.isNotEmpty() },
            pinHash = f[6].takeIf { it.isNotEmpty() },
            failedAttempts = f[7].toIntOrNull() ?: 0,
            lockedUntilEpochSeconds = f[8].toLongOrNull() ?: 0
        ).sanitized()
    }
}

object PinLock {
    const val MIN_LENGTH = 4
    const val MAX_LENGTH = 8
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256

    fun isValidPin(pin: String): Boolean =
        pin.length in MIN_LENGTH..MAX_LENGTH && pin.all { it.isDigit() }

    /** Returns salt to hash, both base64; the PIN itself is never stored. */
    fun hash(pin: String, salt: ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }):
        Pair<String, String> {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_BITS)
        val hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(spec).encoded
        val enc = Base64.getEncoder()
        return enc.encodeToString(salt) to enc.encodeToString(hash)
    }

    fun verify(pin: String, saltBase64: String?, hashBase64: String?): Boolean {
        if (saltBase64.isNullOrBlank() || hashBase64.isNullOrBlank()) return false
        val salt = runCatching { Base64.getDecoder().decode(saltBase64) }.getOrNull()
            ?: return false
        val expected = runCatching { Base64.getDecoder().decode(hashBase64) }.getOrNull()
            ?: return false
        val actual = Base64.getDecoder().decode(hash(pin, salt).second)
        return MessageDigest.isEqual(expected, actual)
    }

    /** Escalating lockout after repeated wrong PINs, in seconds. */
    fun lockoutSeconds(failedAttempts: Int): Long = when {
        failedAttempts < 5 -> 0
        failedAttempts < 8 -> 30
        failedAttempts < 11 -> 120
        else -> 600
    }

    fun isLockedOut(settings: SecuritySettings, nowEpochSeconds: Long): Boolean =
        settings.lockedUntilEpochSeconds > nowEpochSeconds

    /** True when background time exceeded the chosen auto-lock timeout. */
    fun shouldAutoLock(
        backgroundedAtElapsedMs: Long?,
        nowElapsedMs: Long,
        autoLockMinutes: Int
    ): Boolean {
        if (backgroundedAtElapsedMs == null) return false
        if (autoLockMinutes <= 0) return true
        return nowElapsedMs - backgroundedAtElapsedMs >= autoLockMinutes * 60_000L
    }
}
