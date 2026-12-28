package com.onewave.onekey.service

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore (StrongBox / TEE) key wrapper.
 * Wraps a 256-bit random seed for the Rust ChaCha20-Poly1305 Vault so encrypted clips
 * are cryptographically bound to the device's secure hardware element.
 */
object HardwareKeystoreManager {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "onekey_vault_master_wrapping_key_v1"
    private const val PREFS_NAME = "onekey_keystore_sealed_v1"
    private const val KEY_WRAPPED_SEED = "wrapped_seed_b64"
    private const val KEY_IV = "wrapped_iv_b64"

    fun getOrCreateVaultSeed(context: Context): ByteArray {
        return runCatching {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val key = getOrCreateHardwareKey()
            val wrappedB64 = prefs.getString(KEY_WRAPPED_SEED, null)
            val ivB64 = prefs.getString(KEY_IV, null)

            if (wrappedB64 != null && ivB64 != null) {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                val spec = GCMParameterSpec(128, Base64.decode(ivB64, Base64.NO_WRAP))
                cipher.init(Cipher.DECRYPT_MODE, key, spec)
                cipher.doFinal(Base64.decode(wrappedB64, Base64.NO_WRAP))
            } else {
                val freshSeed = ByteArray(32).also { SecureRandom().nextBytes(it) }
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, key)
                val encrypted = cipher.doFinal(freshSeed)
                prefs.edit()
                    .putString(KEY_WRAPPED_SEED, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                    .putString(KEY_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
                    .apply()
                freshSeed
            }
        }.getOrElse {
            // Safe ephemeral fallback if Keystore is unavailable on an emulator
            ByteArray(32).also { SecureRandom().nextBytes(it) }
        }
    }

    private fun getOrCreateHardwareKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val builder = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { builder.setIsStrongBoxBacked(true) }
        }

        return try {
            generator.init(builder.build())
            generator.generateKey()
        } catch (_: Exception) {
            // Retry without StrongBox on devices that only have TEE
            val teeBuilder = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
            generator.init(teeBuilder.build())
            generator.generateKey()
        }
    }
}
