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

    /**
     * Canonical fingerprint for comparison: whitespace removed, the
     * SHA256: prefix case-normalised and base64 padding stripped, so a
     * pin stored with padding or stray spaces still matches the same
     * key instead of raising a false CHANGED alarm.
     */
    fun normalize(fingerprint: String): String {
        val compact = fingerprint.filter { !it.isWhitespace() }
        val body = if (compact.startsWith("SHA256:", ignoreCase = true)) {
            compact.substring(7)
        } else {
            compact
        }
        return "SHA256:" + body.trimEnd('=')
    }

    fun verdict(pinnedFingerprint: String?, presentedFingerprint: String): HostKeyVerdict =
        when {
            pinnedFingerprint.isNullOrBlank() -> HostKeyVerdict.FIRST_USE
            presentedFingerprint.isBlank() -> HostKeyVerdict.CHANGED
            normalize(pinnedFingerprint) == normalize(presentedFingerprint) ->
                HostKeyVerdict.MATCH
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
    val lockedUntilEpochSeconds: Long = 0,
    /** Invalid stored security must not silently turn off a previously enabled lock. */
    val requiresRecovery: Boolean = false
) {
    /** True only for real PIN material: base64 salt of 16 bytes and
     *  hash of 32 bytes, exactly what [PinLock.hash] produces. A
     *  corrupt/truncated value must never count as a set PIN. */
    val hasPin: Boolean
        get() = PinLock.isValidMaterial(pinSalt, pinHash)

    /** Only real PIN material can unlock; corrupt claims require explicit recovery. */
    val effectiveLockEnabled: Boolean get() = lockEnabled && hasPin && !requiresRecovery

    fun sanitized(): SecuritySettings {
        val pinOk = hasPin
        val hasMaterial = !pinSalt.isNullOrEmpty() || !pinHash.isNullOrEmpty()
        val invalidClaim = (lockEnabled || biometricEnabled) && !pinOk
        val recovery = requiresRecovery || invalidClaim || (hasMaterial && !pinOk) ||
            failedAttempts < 0 || lockedUntilEpochSeconds < 0
        return copy(
            // Do not treat corrupt material as a set PIN, but never silently
            // turn a claimed lock off: the recovery screen remains mandatory.
            lockEnabled = lockEnabled && pinOk,
            biometricEnabled = biometricEnabled && pinOk,
            pinSalt = if (pinOk) pinSalt else null,
            pinHash = if (pinOk) pinHash else null,
            autoLockMinutes = autoLockMinutes.coerceIn(AUTO_LOCK_CHOICES),
            failedAttempts = failedAttempts.coerceIn(0, 100),
            lockedUntilEpochSeconds = lockedUntilEpochSeconds.coerceAtLeast(0),
            flagSecure = flagSecure || recovery,
            requiresRecovery = recovery
        )
    }

    companion object {
        val AUTO_LOCK_CHOICES = listOf(0, 1, 5, 15, 30)
        const val VAULT_ID = "security_settings_v1"
        fun recovery() = SecuritySettings(flagSecure = true, requiresRecovery = true)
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
        if (text == null) return SecuritySettings() // only callers without a stored entry
        if (text.isBlank()) return SecuritySettings.recovery()
        val raw = text.split("|")
        if (raw.size < 2 || raw.size > 9 || raw[0] != "v1") return SecuritySettings.recovery()
        // Old v1 records can omit trailing optional fields. Reject malformed
        // values rather than silently disabling a lock or screenshot protection.
        val defaults = listOf("v1", "false", "false", "5", "false", "", "", "0", "0")
        val f = List(9) { i -> raw.getOrElse(i) { defaults[i] } }
        fun boolean(index: Int): Boolean? = f[index].toBooleanStrictOrNull()
        fun integer(index: Int): Int? = f[index].toIntOrNull()
        val lock = boolean(1) ?: return SecuritySettings.recovery()
        val biometric = boolean(2) ?: return SecuritySettings.recovery()
        val auto = integer(3) ?: return SecuritySettings.recovery()
        val flag = boolean(4) ?: return SecuritySettings.recovery()
        val attempts = integer(7) ?: return SecuritySettings.recovery()
        val until = f[8].toLongOrNull() ?: return SecuritySettings.recovery()
        if (attempts < 0 || until < 0) return SecuritySettings.recovery()
        return SecuritySettings(
            lockEnabled = lock, biometricEnabled = biometric, autoLockMinutes = auto,
            flagSecure = flag, pinSalt = f[5].takeIf { it.isNotEmpty() },
            pinHash = f[6].takeIf { it.isNotEmpty() }, failedAttempts = attempts,
            lockedUntilEpochSeconds = until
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

    /** Stored material shape check: 16-byte salt, 32-byte hash, base64. */
    fun isValidMaterial(saltBase64: String?, hashBase64: String?): Boolean {
        if (saltBase64.isNullOrBlank() || hashBase64.isNullOrBlank()) return false
        val salt = runCatching { Base64.getDecoder().decode(saltBase64.trim()) }
            .getOrNull() ?: return false
        val hash = runCatching { Base64.getDecoder().decode(hashBase64.trim()) }
            .getOrNull() ?: return false
        return salt.size == 16 && hash.size == KEY_BITS / 8
    }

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
        val salt = runCatching { Base64.getDecoder().decode(saltBase64.trim()) }.getOrNull()
            ?: return false
        val expected = runCatching { Base64.getDecoder().decode(hashBase64.trim()) }.getOrNull()
            ?: return false
        if (salt.size != 16 || expected.size != KEY_BITS / 8) return false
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

    fun failedAttempt(settings: SecuritySettings, nowEpochSeconds: Long): SecuritySettings {
        val failed = (settings.failedAttempts.coerceIn(0, 100) + 1).coerceAtMost(100)
        val wait = lockoutSeconds(failed)
        return settings.copy(
            failedAttempts = failed,
            lockedUntilEpochSeconds = if (wait > 0) nowEpochSeconds + wait else 0
        )
    }

    fun clearAttempts(settings: SecuritySettings): SecuritySettings =
        settings.copy(failedAttempts = 0, lockedUntilEpochSeconds = 0)

    /** Rate-limit state can still protect this process if disk persistence fails. */
    fun onlyAttemptsChanged(previous: SecuritySettings, updated: SecuritySettings): Boolean =
        updated.copy(
            failedAttempts = previous.failedAttempts,
            lockedUntilEpochSeconds = previous.lockedUntilEpochSeconds
        ) == previous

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
