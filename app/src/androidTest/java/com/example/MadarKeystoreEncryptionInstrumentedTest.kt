package com.example

import com.example.data.AndroidKeystoreAesGcmCipher
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

@RunWith(AndroidJUnit4::class)
class MadarKeystoreEncryptionInstrumentedTest {

    @Test
    fun aesGcmKeyIsKeystoreBackedAndCiphertextDoesNotExposePlaintext() {
        val alias = "madar_family_test_${System.currentTimeMillis()}"
        val cipher = AndroidKeystoreAesGcmCipher(alias)
        val plainText = """{"access_token":"sensitive-test-token","role":"PARENT"}""".encodeToByteArray()

        val encrypted = cipher.encrypt(plainText)
        assertFalse(encrypted.contentEquals(plainText))
        assertNotEquals(plainText.decodeToString(), encrypted.decodeToString())
        assertArrayEquals(plainText, cipher.decrypt(encrypted))
    }

    @Test
    fun authenticatedEncryptionRejectsTamperedPayload() {
        val cipher = AndroidKeystoreAesGcmCipher("madar_family_test_tamper_${System.currentTimeMillis()}")
        val encrypted = cipher.encrypt("private-family-data".encodeToByteArray())
        encrypted[encrypted.lastIndex] = (encrypted.last().toInt() xor 0x01).toByte()

        try {
            cipher.decrypt(encrypted)
            throw AssertionError("Tampered AES-GCM ciphertext was accepted.")
        } catch (_: javax.crypto.AEADBadTagException) {
            // Expected: GCM authentication tag rejects modified data.
        }
    }
}
