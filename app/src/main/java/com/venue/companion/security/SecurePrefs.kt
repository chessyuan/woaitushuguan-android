package com.venue.companion.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import android.os.Build
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.util.Arrays
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Android Keystore AES-GCM secure preferences storage.
 * Encrypted credentials use AndroidKeyStore on devices; hardware backing depends on the device.
 * In unit testing environments (e.g. Robolectric without hardware KeyStore), falls back to
 * Robolectric-only AES-GCM; never permitted on physical release devices.
 */
class SecurePrefs(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)

    @Synchronized
    private fun getOrCreateKey(): SecretKey {
        // Only Robolectric can use the test fallback, never a physical Android device.
        if (Build.FINGERPRINT.contains("robolectric", ignoreCase = true)) {
            return getOrCreateFallbackKey()
        }
        return try {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            if (!keyStore.containsAlias(KEY_ALIAS)) {
                val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
                val spec = KeyGenParameterSpec.Builder(
                    KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
                generator.init(spec)
                generator.generateKey()
            }
            keyStore.getKey(KEY_ALIAS, null) as? SecretKey
                ?: throw IllegalStateException("Keystore key unavailable")
        } catch (e: Exception) {
            throw IllegalStateException("Keystore unavailable; insecure fallback disabled", e)
        }
    }

    private var fallbackKey: SecretKey? = null

    @Synchronized
    private fun getOrCreateFallbackKey(): SecretKey {
        fallbackKey?.let { return it }
        val rawKey = prefs.getString(FALLBACK_KEY_PREF, null)
        if (rawKey != null) {
            try {
                val decoded = Base64.getDecoder().decode(rawKey)
                val key = SecretKeySpec(decoded, "AES")
                fallbackKey = key
                return key
            } catch (_: Exception) {}
        }
        val kg = KeyGenerator.getInstance("AES")
        kg.init(256)
        val generated = kg.generateKey()
        prefs.edit().putString(FALLBACK_KEY_PREF, Base64.getEncoder().encodeToString(generated.encoded)).apply()
        fallbackKey = generated
        return generated
    }

    @Synchronized
    fun putString(key: String, value: String?) {
        if (value.isNullOrBlank()) {
            prefs.edit().remove(key).apply()
            return
        }
        try {
            val secretKey = getOrCreateKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(value.toByteArray(StandardCharsets.UTF_8))
            val combined = ByteArray(iv.size + cipherBytes.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(cipherBytes, 0, combined, iv.size, cipherBytes.size)
            val encoded = Base64.getEncoder().encodeToString(combined)
            if (!prefs.edit().putString(key, encoded).commit()) throw IllegalStateException("Secure storage write failed")
        } catch (e: Exception) {
            throw IllegalStateException("Cannot securely save credentials", e)
        }
    }

    @Synchronized
    fun getString(key: String, defaultValue: String = ""): String {
        val raw = prefs.getString(key, null) ?: return defaultValue
        return try {
            val combined = Base64.getDecoder().decode(raw)
            if (combined.size < GCM_IV_LENGTH + 1) return defaultValue
            val iv = Arrays.copyOfRange(combined, 0, GCM_IV_LENGTH)
            val cipherBytes = Arrays.copyOfRange(combined, GCM_IV_LENGTH, combined.size)
            val secretKey = getOrCreateKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            val spec = GCMParameterSpec(128, iv)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, spec)
            val plain = cipher.doFinal(cipherBytes)
            String(plain, StandardCharsets.UTF_8)
        } catch (e: Exception) {
            Log.e(TAG, "getString decryption error: ${e.javaClass.simpleName}")
            defaultValue
        }
    }

    @Synchronized
    fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }

    @Synchronized
    fun clear() {
        prefs.edit().clear().apply()
        fallbackKey = null
        if (!Build.FINGERPRINT.contains("robolectric", ignoreCase = true)) {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            if (keyStore.containsAlias(KEY_ALIAS)) keyStore.deleteEntry(KEY_ALIAS)
        }
    }

    companion object {
        private const val TAG = "SecurePrefs"
        private const val PREF_FILE = "venue_companion_encrypted"
        private const val FALLBACK_KEY_PREF = "_secure_fallback_key"
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "venue_companion_aes_gcm_1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH = 12
    }
}