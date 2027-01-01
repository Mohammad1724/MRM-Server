package com.mrm.server.security

import android.annotation.SuppressLint
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Result of reading one vault entry. [Missing] (never written) and
 * [Corrupt] (present but undecryptable: key rotated/lost, truncated
 * write, tampering) must never be conflated — security settings and
 * host-key pins fail closed on [Corrupt] instead of silently resetting
 * to "no lock / trust on first use".
 */
sealed interface VaultRead {
 object Missing : VaultRead
 data class Ok(val value: String) : VaultRead
 object Corrupt : VaultRead
}

/**
 * Field-level AES-256-GCM encryption with a non-exportable Android Keystore
 * key. Only ciphertext+IV is stored in private SharedPreferences; plaintext
 * passwords/keys never touch disk. The app lock (PIN/biometric) gates
 * the UI; this key is deliberately not auth-bound so background health
 * checks keep working while the phone is locked. allowBackup=false.
 *
 * Writes use commit(), not apply(): a process death right after saving
 * a password, pin or security setting must not lose it silently.
 */
class CredentialVault(context: Context) {
 private val prefs = context.getSharedPreferences("credential_vault", Context.MODE_PRIVATE)

 private fun key(): SecretKey {
  val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
  (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
  val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
  gen.init(
   KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
    .setKeySize(256)
    .build()
  )
  return gen.generateKey()
 }

 /** Stores [secret] under [id]; returns whether the write committed. */
@SuppressLint("UseKtx") // ktx `edit {}` drops commit()'s Boolean, which this API returns
 fun put(id: String, secret: String): Boolean {
  val cipher = Cipher.getInstance(TRANSFORM).apply { init(Cipher.ENCRYPT_MODE, key()) }
  val data = cipher.doFinal(secret.toByteArray(Charsets.UTF_8))
  return prefs.edit()
   .putString("$id.iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
   .putString("$id.data", Base64.encodeToString(data, Base64.NO_WRAP))
   .commit()
 }

 /** True when any part of an entry is present, decryptable or not. */
 fun exists(id: String): Boolean =
  prefs.contains("$id.iv") || prefs.contains("$id.data")

 fun readState(id: String): VaultRead {
  val iv = prefs.getString("$id.iv", null)
  val data = prefs.getString("$id.data", null)
  if (iv == null && data == null) return VaultRead.Missing
  if (iv == null || data == null) return VaultRead.Corrupt
  return runCatching {
   val cipher = Cipher.getInstance(TRANSFORM)
   cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
   VaultRead.Ok(String(cipher.doFinal(Base64.decode(data, Base64.NO_WRAP)), Charsets.UTF_8))
  }.getOrElse { VaultRead.Corrupt }
 }

 fun get(id: String): String? = (readState(id) as? VaultRead.Ok)?.value

 fun getOrNull(id: String): String? = get(id)

 /** Removes one entry; returns whether the removal committed. */
@SuppressLint("UseKtx") // ktx `edit {}` drops commit()'s Boolean, which this API returns
 fun remove(id: String): Boolean =
  prefs.edit().remove("$id.iv").remove("$id.data").commit()

 /** All entry ids (without the .iv/.data suffix) ending in [suffix]. */
 fun keysWithSuffix(suffix: String): List<String> =
  prefs.all.keys
   .mapNotNull { key ->
    when {
     key.endsWith(".iv") -> key.removeSuffix(".iv")
     key.endsWith(".data") -> key.removeSuffix(".data")
     else -> null
    }
   }
   .filter { it.endsWith(suffix) }
   .distinct()

 /**
  * Deletes every per-server secret whose id is not derivable from the
  * server id alone (panel admin handovers `panel_admin_*_<id>` and
  * tunnel handovers `tunnel_*_<id>`), so deleting a server leaves no
  * orphaned credentials behind. One commit for the whole purge.
  */
@SuppressLint("UseKtx") // ktx `edit {}` drops commit()'s Boolean, which this API returns
 fun purgeServerSecrets(serverId: String): Boolean {
  val orphans = keysWithSuffix("_$serverId").filter { id ->
   id.startsWith("panel_admin_") || id.startsWith("tunnel_")
  }
  if (orphans.isEmpty()) return true
  val editor = prefs.edit()
  orphans.forEach { id -> editor.remove("$id.iv").remove("$id.data") }
  return editor.commit()
 }

 companion object {
  private const val ALIAS = "mrm_server_vault_key"
  private const val TRANSFORM = "AES/GCM/NoPadding"
 }
}
