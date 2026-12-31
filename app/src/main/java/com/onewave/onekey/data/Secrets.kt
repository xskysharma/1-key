package com.onewave.onekey.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Service keys, encrypted with a key that never leaves the phone's secure hardware. */
class Secrets(context: Context) {
    private val store = context.getSharedPreferences("secrets", Context.MODE_PRIVATE)

    operator fun get(name: String): String = runCatching {
        val saved = Base64.decode(store.getString(name, null) ?: return "", Base64.NO_WRAP)
        val cipher = Cipher.getInstance(MODE)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, saved, 0, 12))
        String(cipher.doFinal(saved, 12, saved.size - 12))
    }.getOrDefault("")

    operator fun set(name: String, value: String) {
        if (value.isBlank()) return store.edit().remove(name).apply()
        val cipher = Cipher.getInstance(MODE)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        store.edit().putString(name, Base64.encodeToString(cipher.iv + cipher.doFinal(value.trim().toByteArray()), Base64.NO_WRAP)).apply()
    }

    private fun key(): SecretKey {
        val keys = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keys.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build(),
            )
            generateKey()
        }
    }

    private companion object {
        const val ALIAS = "service-keys"
        const val MODE = "AES/GCM/NoPadding"
    }
}
