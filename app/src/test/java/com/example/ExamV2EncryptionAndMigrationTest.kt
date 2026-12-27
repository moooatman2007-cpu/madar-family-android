package com.example

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyPermanentlyInvalidatedException
import androidx.test.core.app.ApplicationProvider
import com.example.core.util.ExamSessionLoadResult
import com.example.core.util.OnlineExamV2AutosaveStore
import com.example.core.util.PersistedExamSessionV2
import com.example.data.AtRestCipher
import com.example.data.EncryptedEssayPhotoStore
import com.example.data.EncryptedExamV2SessionStore
import com.example.data.EncryptedSessionReadOutcome
import com.example.data.ExamV2CryptoProvider
import com.example.data.ExamV2PhotoStorageBridge
import com.example.domain.model.EssayAnswerPage
import com.example.domain.model.OnlineQuestionOptionV2
import com.example.domain.model.OnlineQuestionType
import com.example.domain.model.OnlineQuestionV2
import com.example.domain.model.QuestionAnswerDraft
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.security.KeyStoreException
import java.security.MessageDigest
import javax.crypto.AEADBadTagException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExamV2EncryptionAndMigrationTest {

    private class FakeXorCipher(private val mask: Int) : AtRestCipher {
        override fun encrypt(plainText: ByteArray): ByteArray =
            plainText.map { (it.toInt() xor mask).toByte() }.toByteArray()

        override fun decrypt(cipherText: ByteArray): ByteArray = encrypt(cipherText)
    }

    private class FailingEncryptCipher : AtRestCipher {
        override fun encrypt(plainText: ByteArray): ByteArray =
            throw KeyStoreException("Simulated Keystore failure")

        override fun decrypt(cipherText: ByteArray): ByteArray = cipherText
    }

    private class FailingDecryptCipher : AtRestCipher {
        override fun encrypt(plainText: ByteArray): ByteArray =
            plainText.map { (it.toInt() xor 0x33).toByte() }.toByteArray()

        override fun decrypt(cipherText: ByteArray): ByteArray =
            throw AEADBadTagException("Simulated key invalidation / tampered tag")
    }

    private class CorruptingRoundTripCipher : AtRestCipher {
        override fun encrypt(plainText: ByteArray): ByteArray =
            plainText.map { (it.toInt() xor 0x77).toByte() }.toByteArray()

        override fun decrypt(cipherText: ByteArray): ByteArray =
            cipherText.map { (it.toInt() xor 0x11).toByte() }.toByteArray()
    }

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private lateinit var context: Context
    private lateinit var prefs: SharedPreferences

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        prefs = context.getSharedPreferences("madar_exam_v2_autosave", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        ExamV2CryptoProvider.setTestCiphers(FakeXorCipher(0x5A), FakeXorCipher(0xA5))
    }

    @After
    fun tearDown() {
        ExamV2PhotoStorageBridge.rootDir(context).deleteRecursively()
        prefs.edit().clear().commit()
        ExamV2CryptoProvider.resetTestCiphers()
    }

    private fun richSession(): PersistedExamSessionV2 = PersistedExamSessionV2(
        studentId = "stu-sec-1",
        targetId = "tgt-sec-1",
        assessmentId = "asm-sec-1",
        attemptId = "att-sec-1",
        idempotencyKey = "idem-sec-1",
        serverStartedAtIso = "2026-12-26T10:00:00Z",
        serverExpiresAtIso = "2026-12-26T11:00:00Z",
        serverNowIso = "2026-12-26T10:05:00Z",
        serverRemainingAtAnchorMs = 55 * 60_000L,
        monotonicAnchorElapsedMs = 42_000L,
        bootCount = 7,
        frozenQuestions = listOf(
            OnlineQuestionV2(
                questionId = "q-1",
                questionNumber = 1,
                questionType = OnlineQuestionType.MCQ,
                prompt = "سؤال مجمد سري لا يتغير",
                maxScore = 5.0,
                options = listOf(OnlineQuestionOptionV2("opt-secret", "إجابة سرية")),
            ),
        ),
        currentQuestionIndex = 0,
        answersByQuestionId = mapOf(
            "q-1" to QuestionAnswerDraft("q-1", selectedOptionId = "opt-secret", flaggedForReview = true),
            "q-2" to QuestionAnswerDraft("q-2", shortAnswerText = "إجابة مقالية خاصة جدا"),
            "q-3" to QuestionAnswerDraft(
                "q-3",
                essayPages = listOf(
                    EssayAnswerPage("pg-1", "q-3", "/secure/pg-1.enc", 1, byteSize = 4096, sha256 = "a".repeat(64)),
                ),
            ),
        ),
    )

    @Test
    fun `saved session is encrypted with ENC_V2 prefix and stores zero plaintext answers`() {
        val original = richSession()
        val saveResult = OnlineExamV2AutosaveStore.save(context, original)
        assertTrue(saveResult.isSuccess)

        val rawEntry = prefs.getString("enc_v2_session_stu-sec-1_tgt-sec-1", null)
        assertNotNull(rawEntry)
        assertTrue(rawEntry!!.startsWith(EncryptedExamV2SessionStore.ENCRYPTED_PREFIX))
        assertFalse(rawEntry.contains("opt-secret"))
        assertFalse(rawEntry.contains("إجابة مقالية خاصة جدا"))
        assertFalse(rawEntry.contains("سؤال مجمد سري"))
        assertFalse(rawEntry.contains("idem-sec-1"))

        val loaded = OnlineExamV2AutosaveStore.loadSessionResult(context, "stu-sec-1", "tgt-sec-1")
        assertTrue(loaded is ExamSessionLoadResult.Loaded)
        val restored = (loaded as ExamSessionLoadResult.Loaded).session
        assertFalse(loaded.migratedFromLegacy)
        assertEquals("opt-secret", restored.answersByQuestionId["q-1"]?.selectedOptionId)
        assertEquals("إجابة مقالية خاصة جدا", restored.answersByQuestionId["q-2"]?.shortAnswerText)
        assertEquals(1, restored.frozenQuestions.size)
        assertEquals("idem-sec-1", restored.idempotencyKey)
        assertEquals(7, restored.bootCount)
    }

    @Test
    fun `seven step migration deletes legacy plaintext only after verified encrypted round trip`() {
        val legacyKey = "v2_session_stu-sec-1_tgt-sec-1"
        val encKey = "enc_v2_session_stu-sec-1_tgt-sec-1"
        val legacyJson = json.encodeToString(richSession())
        assertTrue(prefs.edit().putString(legacyKey, legacyJson).commit())

        val result = OnlineExamV2AutosaveStore.loadSessionResult(context, "stu-sec-1", "tgt-sec-1")
        assertTrue(result is ExamSessionLoadResult.Loaded)
        val loaded = result as ExamSessionLoadResult.Loaded
        assertTrue(loaded.migratedFromLegacy)
        assertEquals("إجابة مقالية خاصة جدا", loaded.session.answersByQuestionId["q-2"]?.shortAnswerText)

        // Legacy plaintext key MUST be deleted AFTER successful verified migration
        assertFalse(prefs.contains(legacyKey))
        // Encrypted key MUST exist and hold no plaintext
        val encVal = prefs.getString(encKey, null)
        assertNotNull(encVal)
        assertTrue(encVal!!.startsWith(EncryptedExamV2SessionStore.ENCRYPTED_PREFIX))
        assertFalse(encVal.contains("opt-secret"))
    }

    @Test
    fun `migration failure during encrypt preserves legacy plaintext and returns Corrupted`() {
        val legacyKey = "v2_session_stu-sec-1_tgt-sec-1"
        val encKey = "enc_v2_session_stu-sec-1_tgt-sec-1"
        val legacyJson = json.encodeToString(richSession())
        assertTrue(prefs.edit().putString(legacyKey, legacyJson).commit())

        val store = EncryptedExamV2SessionStore(prefs, FailingEncryptCipher())
        val outcome = store.loadOrMigrate(encKey, legacyKey) { true }

        assertTrue(outcome is EncryptedSessionReadOutcome.Corrupted)
        val corrupted = outcome as EncryptedSessionReadOutcome.Corrupted
        assertEquals("LEGACY_MIGRATION_ENCRYPT_FAILED", corrupted.errorCode)
        assertTrue(corrupted.legacyPreserved)
        assertTrue(prefs.contains(legacyKey))
        assertEquals(legacyJson, prefs.getString(legacyKey, null))
        assertFalse(prefs.contains(encKey))
    }

    @Test
    fun `migration failure during decrypt verification removes unverified copy and preserves legacy`() {
        val legacyKey = "v2_session_stu-sec-1_tgt-sec-1"
        val encKey = "enc_v2_session_stu-sec-1_tgt-sec-1"
        val legacyJson = json.encodeToString(richSession())
        assertTrue(prefs.edit().putString(legacyKey, legacyJson).commit())

        val store = EncryptedExamV2SessionStore(prefs, CorruptingRoundTripCipher())
        val outcome = store.loadOrMigrate(encKey, legacyKey) { true }

        assertTrue(outcome is EncryptedSessionReadOutcome.Corrupted)
        val corrupted = outcome as EncryptedSessionReadOutcome.Corrupted
        assertEquals("LEGACY_MIGRATION_VERIFY_FAILED", corrupted.errorCode)
        assertTrue(corrupted.legacyPreserved)
        // Unverified encrypted copy MUST be cleaned up, legacy MUST stay intact
        assertFalse(prefs.contains(encKey))
        assertEquals(legacyJson, prefs.getString(legacyKey, null))
    }

    @Test
    fun `corrupt ciphertext or invalidated keystore key returns Corrupted and never Missing`() {
        val encKey = "enc_v2_session_stu-sec-1_tgt-sec-1"
        val legacyKey = "v2_session_stu-sec-1_tgt-sec-1"

        // Case 1: Invalid prefix
        prefs.edit().putString(encKey, "UNENCRYPTED_GARBAGE").commit()
        val badPrefix = EncryptedExamV2SessionStore(prefs, FakeXorCipher(0x5A))
            .loadOrMigrate(encKey, legacyKey) { true }
        assertTrue(badPrefix is EncryptedSessionReadOutcome.Corrupted)
        assertEquals("ENCRYPTED_PREFIX_INVALID", (badPrefix as EncryptedSessionReadOutcome.Corrupted).errorCode)

        // Case 2: Valid prefix with truncated Base64
        prefs.edit().putString(encKey, "ENC_V2:!!!not-base64!!!").commit()
        val badBase64 = EncryptedExamV2SessionStore(prefs, FakeXorCipher(0x5A))
            .loadOrMigrate(encKey, legacyKey) { true }
        assertTrue(badBase64 is EncryptedSessionReadOutcome.Corrupted)

        // Case 3: Keystore key invalidated / AEADBadTagException
        val validStore = EncryptedExamV2SessionStore(prefs, FakeXorCipher(0x5A))
        assertTrue(validStore.saveEncrypted(encKey, json.encodeToString(richSession())).isSuccess)
        val invalidatedStore = EncryptedExamV2SessionStore(prefs, FailingDecryptCipher())
        val invalidatedOutcome = invalidatedStore.loadOrMigrate(encKey, legacyKey) { true }
        assertTrue(invalidatedOutcome is EncryptedSessionReadOutcome.Corrupted)
        assertEquals("SESSION_DECRYPTION_FAILED", (invalidatedOutcome as EncryptedSessionReadOutcome.Corrupted).errorCode)
    }

    @Test
    fun `encrypted essay photo store writes atomic enc file, verifies sha256, and protects until confirmed`() {
        val root = File(context.noBackupFilesDir, "test_encrypted_essay_store").apply { deleteRecursively() }
        val photoStore = EncryptedEssayPhotoStore(root, FakeXorCipher(0xA5))
        val plainJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3, 4, 5, 6)
        val expectedSha = MessageDigest.getInstance("SHA-256")
            .digest(plainJpeg)
            .joinToString("") { "%02x".format(it.toInt() and 0xFF) }

        val saved = photoStore.saveEncryptedAtomic("stu-1", "att-1", "q-1", "pg-1", plainJpeg)
        assertTrue(saved.isSuccess)
        val encFile = saved.getOrThrow()
        assertTrue(encFile.name.endsWith(".enc"))
        assertTrue(encFile.exists())
        // Disk bytes MUST NOT match plaintext JPEG header
        assertFalse(encFile.readBytes().contentEquals(plainJpeg))
        // No leftover .tmp files or plaintext .jpg files
        val allFiles = root.walkTopDown().filter { it.isFile }.toList()
        assertEquals(listOf(encFile), allFiles)

        // Decrypt strictly in memory and verify exact bytes & SHA-256
        val decrypted = photoStore.readDecryptedAndVerifySha256(encFile.absolutePath, expectedSha)
        assertTrue(decrypted.isSuccess)
        assertArrayEquals(plainJpeg, decrypted.getOrThrow())

        // Wrong SHA-256 MUST fail integrity verification
        val badSha = photoStore.readDecryptedAndVerifySha256(encFile.absolutePath, "0".repeat(64))
        assertTrue(badSha.isFailure)

        // MUST NOT delete without server confirmation
        photoStore.deleteAttemptAfterConfirmation("stu-1", "att-1", serverConfirmedReceipt = false)
        assertTrue(encFile.exists())

        // Deletes cleanly once server confirms receipt
        photoStore.deleteAttemptAfterConfirmation("stu-1", "att-1", serverConfirmedReceipt = true)
        assertFalse(encFile.exists())
    }

    @Test
    fun `corrupt round-trip cipher rejects essay photo save and leaves zero files`() {
        val root = File(context.noBackupFilesDir, "test_corrupt_essay_store").apply { deleteRecursively() }
        val photoStore = EncryptedEssayPhotoStore(root, CorruptingRoundTripCipher())
        val saved = photoStore.saveEncryptedAtomic("stu-1", "att-2", "q-1", "pg-1", byteArrayOf(10, 20, 30))
        assertTrue(saved.isFailure)
        val leftoverFiles = root.walkTopDown().filter { it.isFile }.toList()
        assertTrue(leftoverFiles.isEmpty())
    }

    @Test
    fun `KeyPermanentlyInvalidatedException returns Corrupted and never turns into empty session`() {
        val encKey = "enc_v2_session_stu-sec-1_tgt-sec-1"
        val legacyKey = "v2_session_stu-sec-1_tgt-sec-1"
        val validStore = EncryptedExamV2SessionStore(prefs, FakeXorCipher(0x5A))
        assertTrue(validStore.saveEncrypted(encKey, json.encodeToString(richSession())).isSuccess)

        val keyLostCipher = object : AtRestCipher {
            override fun encrypt(plainText: ByteArray): ByteArray = plainText
            override fun decrypt(cipherText: ByteArray): ByteArray =
                throw KeyPermanentlyInvalidatedException("Biometric/Keystore key permanently invalidated")
        }
        val outcome = EncryptedExamV2SessionStore(prefs, keyLostCipher)
            .loadOrMigrate(encKey, legacyKey) { true }

        assertTrue(outcome is EncryptedSessionReadOutcome.Corrupted)
        assertEquals("SESSION_DECRYPTION_FAILED", (outcome as EncryptedSessionReadOutcome.Corrupted).errorCode)
        // Encrypted payload MUST remain intact until recovery/server check
        assertTrue(prefs.contains(encKey))
    }

    @Test
    fun `write commit failure during save and migration preserves legacy plaintext intact`() {
        val encKey = "enc_v2_session_stu-sec-1_tgt-sec-1"
        val legacyKey = "v2_session_stu-sec-1_tgt-sec-1"
        val legacyJson = json.encodeToString(richSession())
        assertTrue(prefs.edit().putString(legacyKey, legacyJson).commit())

        val failingWritePrefs = object : SharedPreferences by prefs {
            override fun edit(): SharedPreferences.Editor {
                val real = prefs.edit()
                return object : SharedPreferences.Editor by real {
                    override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                        real.putString(key, value)
                        return this
                    }
                    override fun remove(key: String?): SharedPreferences.Editor {
                        real.remove(key)
                        return this
                    }
                    override fun clear(): SharedPreferences.Editor {
                        real.clear()
                        return this
                    }
                    override fun commit(): Boolean = false
                }
            }
        }
        val store = EncryptedExamV2SessionStore(failingWritePrefs, FakeXorCipher(0x5A))

        assertTrue(store.saveEncrypted(encKey, legacyJson).isFailure)

        val migrationOutcome = store.loadOrMigrate(encKey, legacyKey) { true }
        assertTrue(migrationOutcome is EncryptedSessionReadOutcome.Corrupted)
        val corrupted = migrationOutcome as EncryptedSessionReadOutcome.Corrupted
        assertEquals("LEGACY_MIGRATION_WRITE_FAILED", corrupted.errorCode)
        assertTrue(corrupted.legacyPreserved)
        assertEquals(legacyJson, prefs.getString(legacyKey, null))
        assertFalse(prefs.contains(encKey))
    }

    @Test
    fun `read back null after commit triggers verify failure and removes unverified enc copy`() {
        val encKey = "enc_v2_session_stu-sec-1_tgt-sec-1"
        val legacyKey = "v2_session_stu-sec-1_tgt-sec-1"
        val legacyJson = json.encodeToString(richSession())
        assertTrue(prefs.edit().putString(legacyKey, legacyJson).commit())

        var readsAfterWrite = 0
        val vanishingReadPrefs = object : SharedPreferences by prefs {
            override fun getString(key: String?, defValue: String?): String? {
                if (key == encKey) {
                    readsAfterWrite++
                    // 1st read checks whether encKey already exists (null -> proceed to migrate)
                    // 2nd read is Step 5 read-back verification -> simulate vanishing write!
                    return null
                }
                return prefs.getString(key, defValue)
            }
        }
        val store = EncryptedExamV2SessionStore(vanishingReadPrefs, FakeXorCipher(0x5A))
        val outcome = store.loadOrMigrate(encKey, legacyKey) { true }

        assertTrue(readsAfterWrite >= 2)
        assertTrue(outcome is EncryptedSessionReadOutcome.Corrupted)
        val corrupted = outcome as EncryptedSessionReadOutcome.Corrupted
        assertEquals("LEGACY_MIGRATION_VERIFY_FAILED", corrupted.errorCode)
        assertTrue(corrupted.legacyPreserved)
        assertFalse(prefs.contains(encKey))
        assertEquals(legacyJson, prefs.getString(legacyKey, null))
    }

    @Test
    fun `app restart after interrupted migration preserves legacy plaintext alongside corrupt encKey`() {
        val encKey = "enc_v2_session_stu-sec-1_tgt-sec-1"
        val legacyKey = "v2_session_stu-sec-1_tgt-sec-1"
        val legacyJson = json.encodeToString(richSession())
        // Simulate crash mid-migration leaving a truncated encrypted copy and intact legacy copy
        assertTrue(
            prefs.edit()
                .putString(legacyKey, legacyJson)
                .putString(encKey, "ENC_V2:AAAA")
                .commit(),
        )

        val restartOutcome = OnlineExamV2AutosaveStore.loadSessionResult(context, "stu-sec-1", "tgt-sec-1")
        assertTrue(restartOutcome is ExamSessionLoadResult.Corrupted)
        val corrupted = restartOutcome as ExamSessionLoadResult.Corrupted
        assertTrue(corrupted.legacyPreserved)
        assertEquals(legacyJson, prefs.getString(legacyKey, null))
    }
}
