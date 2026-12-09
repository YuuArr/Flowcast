package io.github.yuuarr.flowcast.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class AiProviderId { GEMINI, CLAUDE }

/** Encrypts small secrets. The real one keeps its key inside the Android Keystore. */
interface KeyCipher {
    fun encrypt(plain: ByteArray): ByteArray
    fun decrypt(blob: ByteArray): ByteArray
}

/** AES-256-GCM with a non-exportable Keystore key; output is IV (12 bytes) + ciphertext. */
class KeystoreCipher(private val alias: String = "flowcast_api_keys") : KeyCipher {
    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
        }.generateKey()
    }

    override fun encrypt(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        return cipher.iv + cipher.doFinal(plain)
    }

    override fun decrypt(blob: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            .apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, blob, 0, 12)) }
        return cipher.doFinal(blob, 12, blob.size - 12)
    }
}

private val Context.vault by preferencesDataStore("vault")

/** API keys, encrypted at rest; only ciphertext reaches disk. Never log what [get] returns. */
class KeyVault(private val context: Context, private val cipher: KeyCipher = KeystoreCipher()) {
    private fun prefKey(id: AiProviderId) = stringPreferencesKey("key_${id.name.lowercase()}")

    /** Providers that have a key saved. */
    val configured: Flow<Set<AiProviderId>> =
        context.vault.data.map { prefs -> AiProviderId.entries.filter { prefs[prefKey(it)] != null }.toSet() }

    suspend fun put(id: AiProviderId, apiKey: String?) {
        context.vault.edit { prefs ->
            val clean = apiKey?.trim()
            if (clean.isNullOrEmpty()) prefs.remove(prefKey(id))
            else prefs[prefKey(id)] = Base64.encodeToString(cipher.encrypt(clean.toByteArray()), Base64.NO_WRAP)
        }
    }

    /** Null when not set or when it can no longer be decrypted (e.g. Keystore reset): ask again. */
    suspend fun get(id: AiProviderId): String? {
        val stored = context.vault.data.first()[prefKey(id)] ?: return null
        return runCatching { String(cipher.decrypt(Base64.decode(stored, Base64.NO_WRAP))) }.getOrNull()
    }

    override fun toString() = "KeyVault"
}
