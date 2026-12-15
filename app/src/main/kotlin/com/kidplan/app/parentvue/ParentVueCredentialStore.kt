package com.kidplan.app.parentvue

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface ParentVueCredentialStore {
  fun savePassword(username: String, password: String)
  fun getPassword(username: String): String?
  fun hasPassword(username: String): Boolean
  fun clearPassword()
}

/**
 * Encrypts the LCPS ParentVUE password locally using Android Keystore (AES-256-GCM)
 * so credentials stay strictly on-device and are never written to plaintext JSON.
 */
class AndroidKeystoreParentVueCredentialStore(context: Context) : ParentVueCredentialStore {
  private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  override fun savePassword(username: String, password: String) {
    val cleanUser = username.trim().lowercase()
    val cleanPassword = password.trim()
    if (cleanUser.isBlank() || cleanPassword.isBlank()) return

    val encrypted = runCatching { encrypt(cleanPassword) }.getOrNull() ?: return
    prefs.edit()
      .putString(KEY_USERNAME, cleanUser)
      .putString(KEY_CIPHERTEXT, encrypted)
      .apply()
  }

  override fun getPassword(username: String): String? {
    val storedUser = prefs.getString(KEY_USERNAME, null) ?: return null
    if (!storedUser.equals(username.trim(), ignoreCase = true)) return null
    val ciphertext = prefs.getString(KEY_CIPHERTEXT, null) ?: return null
    return runCatching { decrypt(ciphertext) }.getOrNull()
  }

  override fun hasPassword(username: String): Boolean {
    return !getPassword(username).isNullOrBlank()
  }

  override fun clearPassword() {
    prefs.edit()
      .remove(KEY_USERNAME)
      .remove(KEY_CIPHERTEXT)
      .apply()
  }

  private fun getOrCreateKey(): SecretKey {
    val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
    if (existing != null) return existing

    val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val spec = KeyGenParameterSpec.Builder(
      KEY_ALIAS,
      KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
    )
      .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
      .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
      .setKeySize(256)
      .build()
    keyGen.init(spec)
    return keyGen.generateKey()
  }

  private fun encrypt(plainText: String): String {
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
    val iv = cipher.iv
    val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
    val combined = ByteArray(1 + iv.size + cipherBytes.size)
    combined[0] = iv.size.toByte()
    System.arraycopy(iv, 0, combined, 1, iv.size)
    System.arraycopy(cipherBytes, 0, combined, 1 + iv.size, cipherBytes.size)
    return Base64.encodeToString(combined, Base64.NO_WRAP)
  }

  private fun decrypt(encoded: String): String {
    val combined = Base64.decode(encoded, Base64.NO_WRAP)
    val ivLen = combined[0].toInt() and 0xFF
    val iv = combined.copyOfRange(1, 1 + ivLen)
    val cipherBytes = combined.copyOfRange(1 + ivLen, combined.size)
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
    return String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
  }

  companion object {
    private const val PREFS_NAME = "kidplan_secure_parentvue_prefs"
    private const val KEY_USERNAME = "stored_parentvue_username"
    private const val KEY_CIPHERTEXT = "stored_parentvue_password_enc"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "kidplan_parentvue_password_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
  }
}
