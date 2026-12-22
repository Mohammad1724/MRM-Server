package com.mrm.server.security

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
 * Field-level AES-256-GCM encryption with a non-exportable Android Keystore
 * key. Only ciphertext+IV is stored in private SharedPreferences; plaintext
 * passwords/keys never touch disk. The app lock (PIN/biometric) gates
 * the UI; this key is deliberately not auth-bound so background health
 * checks keep working while the phone is locked. allowBackup=false.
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

 fun put(id: String, secret: String) {
  val cipher = Cipher.getInstance(TRANSFORM).apply { init(Cipher.ENCRYPT_MODE, key()) }
  val data = cipher.doFinal(secret.toByteArray(Charsets.UTF_8))
  prefs.edit()
   .putString("$id.iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
   .putString("$id.data", Base64.encodeToString(data, Base64.NO_WRAP))
   .apply()
 }

 fun get(id: String): String? = runCatching {
  val iv = prefs.getString("$id.iv", null) ?: return null
  val data = prefs.getString("$id.data", null) ?: return null
  val cipher = Cipher.getInstance(TRANSFORM)
  cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
  String(cipher.doFinal(Base64.decode(data, Base64.NO_WRAP)), Charsets.UTF_8)
 }.getOrNull()

 fun remove(id: String) { prefs.edit().remove("$id.iv").remove("$id.data").apply() }

 companion object {
  private const val ALIAS = "mrm_server_vault_key"
  private const val TRANSFORM = "AES/GCM/NoPadding"
 }
}
