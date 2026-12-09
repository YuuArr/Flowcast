package io.github.yuuarr.flowcast.security

import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** Reversible stand-in for the Android Keystore cipher (Robolectric has no AndroidKeyStore). */
private class FakeCipher : KeyCipher {
    override fun encrypt(plain: ByteArray) = byteArrayOf(7) + plain.map { (it.toInt() xor 0x5A).toByte() }
    override fun decrypt(blob: ByteArray) = blob.drop(1).map { (it.toInt() xor 0x5A).toByte() }.toByteArray()
}

@RunWith(RobolectricTestRunner::class)
class KeyVaultTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val key = "test-gemini-key-0123456789-abcdefghijk"

    @Test fun stores_only_ciphertext_and_roundtrips() = runTest {
        val vault = KeyVault(context, FakeCipher())
        vault.put(AiProviderId.GEMINI, key)
        assertEquals(key, vault.get(AiProviderId.GEMINI))
        assertEquals(setOf(AiProviderId.GEMINI), vault.configured.first())
        val onDisk = context.filesDir.parentFile!!.walkTopDown().filter { it.isFile }.map(File::readBytes)
            .map { String(it, Charsets.ISO_8859_1) }
        assertFalse(onDisk.any { it.contains(key) })
        assertFalse(vault.toString().contains(key))

        vault.put(AiProviderId.GEMINI, null)
        assertNull(vault.get(AiProviderId.GEMINI))
    }
}
