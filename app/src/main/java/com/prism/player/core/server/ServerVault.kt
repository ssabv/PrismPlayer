package com.prism.player.core.server

import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Device-bound protection for the private server list. Never export this ciphertext. */
internal class ServerVault(private val prefs: SharedPreferences) {
    private companion object {
        const val ALIAS = "prism.servers.v1"
        const val RECORD = "servers_encrypted_v1"
        const val LEGACY = "servers_json"
        const val TRANSFORM = "AES/GCM/NoPadding"
    }

    private val key: SecretKey by lazy {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        store.getKey(ALIAS, null) as? SecretKey ?: run {
            check(!prefs.contains(RECORD)) { "Missing server key" }
            val spec = KeyGenParameterSpec.Builder(ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build()
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                .apply { init(spec) }.generateKey()
        }
    }

    private fun decrypt(encoded: String): String {
        val parts = encoded.split('.', limit = 2)
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)))
        return cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)).decodeToString()
    }

    fun read(): String? = prefs.getString(RECORD, null)?.let(::decrypt) ?: prefs.getString(LEGACY, null)

    fun migrateIfNeeded(raw: String) {
        if (!prefs.contains(RECORD) && prefs.contains(LEGACY)) write(raw)
    }

    fun write(raw: String) {
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val encrypted = cipher.doFinal(raw.encodeToByteArray())
        val record = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + "." +
            Base64.encodeToString(encrypted, Base64.NO_WRAP)
        // Confirm a round trip before atomically replacing an existing plaintext record.
        if (prefs.contains(LEGACY)) check(decrypt(record) == raw)
        prefs.edit().putString(RECORD, record).remove(LEGACY).apply()
    }
}
