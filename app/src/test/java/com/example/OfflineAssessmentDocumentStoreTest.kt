package com.example.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OfflineAssessmentDocumentStoreTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private class TestCipher : AtRestCipher {
        override fun encrypt(plainText: ByteArray): ByteArray =
            plainText.map { (it.toInt() xor 0x5A).toByte() }.toByteArray()

        override fun decrypt(cipherText: ByteArray): ByteArray = encrypt(cipherText)
    }

    @Test
    fun `queued assessment files are encrypted and survive reopening the store`() {
        val root = temporaryFolder.newFolder("assessment-documents")
        val attemptId = "00000000-0000-4000-8000-000000000091"
        val first = "private student answer page one".encodeToByteArray()
        val second = "private student answer page two".encodeToByteArray()
        val store = EncryptedAssessmentDocumentStore(root, TestCipher())

        store.save(attemptId, 1, first)
        store.save(attemptId, 2, second)

        val encryptedFile = java.io.File(root, "$attemptId/1.enc")
        assertTrue(encryptedFile.isFile)
        assertFalse(encryptedFile.readBytes().contentEquals(first))
        assertFalse(encryptedFile.readBytes().decodeToString().contains("private student answer"))

        val reopened = EncryptedAssessmentDocumentStore(root, TestCipher())
        assertArrayEquals(first, reopened.read(attemptId, 1))
        assertArrayEquals(second, reopened.read(attemptId, 2))
    }

    @Test
    fun `retrying the same attempt reuses identical stored bytes and rejects changed content`() {
        val root = temporaryFolder.newFolder("assessment-retry")
        val attemptId = "00000000-0000-4000-8000-000000000092"
        val original = "same deterministic document".encodeToByteArray()
        val store = EncryptedAssessmentDocumentStore(root, TestCipher())

        store.save(attemptId, 1, original)
        store.save(attemptId, 1, original)

        var rejected = false
        try {
            store.save(attemptId, 1, "different content".encodeToByteArray())
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
        assertArrayEquals(original, store.read(attemptId, 1))
    }

    @Test
    fun `deleting a completed or failed attempt removes only its own encrypted documents`() {
        val root = temporaryFolder.newFolder("assessment-cleanup")
        val firstAttempt = "00000000-0000-4000-8000-000000000093"
        val secondAttempt = "00000000-0000-4000-8000-000000000094"
        val store = EncryptedAssessmentDocumentStore(root, TestCipher())
        store.save(firstAttempt, 1, byteArrayOf(1, 2, 3))
        store.save(secondAttempt, 1, byteArrayOf(4, 5, 6))

        store.delete(firstAttempt)

        assertFalse(java.io.File(root, firstAttempt).exists())
        assertArrayEquals(byteArrayOf(4, 5, 6), store.read(secondAttempt, 1))
    }
}
