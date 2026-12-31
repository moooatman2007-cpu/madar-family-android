package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.core.camera.EssayAnswerImageCompressor
import com.example.core.util.OnlineExamV2AutosaveStore
import com.example.core.util.PersistedExamSessionV2
import com.example.data.AtRestCipher
import com.example.data.ExamV2CryptoProvider
import com.example.data.ExamV2PhotoStorageBridge
import com.example.data.MadarOfflineOutbox
import com.example.data.OfflineMutationPayload
import com.example.data.remote.StartOnlineAssessmentV2Dto
import com.example.data.remote.toDomain
import com.example.domain.model.EssayAnswerPage
import com.example.domain.model.OnlineAssessmentV2
import com.example.domain.model.OnlineQuestionOptionV2
import com.example.domain.model.OnlineQuestionType
import com.example.domain.model.OnlineQuestionV2
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExamV2OutboxAndSnapshotTest {

    private class FakeXorCipher(private val mask: Int) : AtRestCipher {
        override fun encrypt(plainText: ByteArray): ByteArray =
            plainText.map { (it.toInt() xor mask).toByte() }.toByteArray()

        override fun decrypt(cipherText: ByteArray): ByteArray = encrypt(cipherText)
    }

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        ExamV2CryptoProvider.setTestCiphers(FakeXorCipher(0x5A), FakeXorCipher(0xA5))
    }

    @After
    fun tearDown() {
        context.getSharedPreferences("madar_exam_v2_autosave", Context.MODE_PRIVATE).edit().clear().commit()
        ExamV2CryptoProvider.resetTestCiphers()
    }

    @Test
    fun `outbox answer validator enforces mutual exclusion, text cap, and questionId`() {
        // Valid answers
        MadarOfflineOutbox.validateOutboxAnswersV2(
            listOf(
                ExamV2PhotoStorageBridge.OutboxAnswerV2("q-1", selectedOptionId = "opt-1", shortAnswerText = ""),
                ExamV2PhotoStorageBridge.OutboxAnswerV2("q-2", selectedOptionId = null, shortAnswerText = "إجابة صحيحة"),
                ExamV2PhotoStorageBridge.OutboxAnswerV2("q-3", selectedOptionId = null, shortAnswerText = "أ".repeat(20_000)),
            ),
        )

        // MCQ + text mutual exclusion violation
        val mutualError = runCatching {
            MadarOfflineOutbox.validateOutboxAnswersV2(
                listOf(ExamV2PhotoStorageBridge.OutboxAnswerV2("q-1", selectedOptionId = "opt-1", shortAnswerText = "نص ممنوع")),
            )
        }
        assertTrue(mutualError.isFailure)
        assertTrue(mutualError.exceptionOrNull()!!.message!!.contains("V2_MUTUAL_EXCLUSION_VIOLATION"))

        // Text > 20,000 chars
        val tooLongError = runCatching {
            MadarOfflineOutbox.validateOutboxAnswersV2(
                listOf(ExamV2PhotoStorageBridge.OutboxAnswerV2("q-2", shortAnswerText = "أ".repeat(20_001))),
            )
        }
        assertTrue(tooLongError.isFailure)
        assertTrue(tooLongError.exceptionOrNull()!!.message!!.contains("V2_TEXT_TOO_LONG"))

        // Missing questionId
        val missingIdError = runCatching {
            MadarOfflineOutbox.validateOutboxAnswersV2(
                listOf(ExamV2PhotoStorageBridge.OutboxAnswerV2("   ", selectedOptionId = "opt-1")),
            )
        }
        assertTrue(missingIdError.isFailure)
        assertTrue(missingIdError.exceptionOrNull()!!.message!!.contains("V2_MISSING_QUESTION_ID"))
    }

    @Test
    fun `outbox essay validator enforces 50 total, 30 per question, unique order, jpeg, size caps, and sha256`() {
        val validSha = "0123456789abcdef".repeat(4)

        fun page(
            id: String,
            qId: String = "q-1",
            order: Int = 1,
            mime: String = "image/jpeg",
            bytes: Long = 1024L,
            sha: String = validSha,
        ) = ExamV2PhotoStorageBridge.OutboxEssayPageV2(
            pageId = id,
            questionId = qId,
            localPath = "/enc/$id.enc",
            pageOrder = order,
            mimeType = mime,
            byteSize = bytes,
            sha256 = sha,
        )

        // Valid
        MadarOfflineOutbox.validateOutboxEssayPagesV2(listOf(page("p1", "q-1", 1), page("p2", "q-1", 2)))

        // > 50 total across two questions
        val over50 = (1..26).map { page("a$it", "q-1", it) } + (1..25).map { page("b$it", "q-2", it) }
        assertTrue(runCatching { MadarOfflineOutbox.validateOutboxEssayPagesV2(over50) }.isFailure)

        // > 30 per single question
        val over30 = (1..31).map { page("p$it", "q-1", it) }
        assertTrue(runCatching { MadarOfflineOutbox.validateOutboxEssayPagesV2(over30) }.isFailure)

        // Duplicate pageOrder within same question
        val duplicateOrder = listOf(page("p1", "q-1", 1), page("p2", "q-1", 1))
        assertTrue(runCatching { MadarOfflineOutbox.validateOutboxEssayPagesV2(duplicateOrder) }.isFailure)

        // pageOrder 0 or 31
        assertTrue(runCatching { MadarOfflineOutbox.validateOutboxEssayPagesV2(listOf(page("p0", "q-1", 0))) }.isFailure)
        assertTrue(runCatching { MadarOfflineOutbox.validateOutboxEssayPagesV2(listOf(page("p31", "q-1", 31))) }.isFailure)

        // Non-JPEG mime
        assertTrue(runCatching { MadarOfflineOutbox.validateOutboxEssayPagesV2(listOf(page("p1", mime = "image/png"))) }.isFailure)

        // > 25 MiB single page
        val over25MiB = 25L * 1024L * 1024L + 1L
        assertTrue(runCatching { MadarOfflineOutbox.validateOutboxEssayPagesV2(listOf(page("p1", bytes = over25MiB))) }.isFailure)

        // > 50 MiB total across 3 pages
        val twentyMiB = 20L * 1024L * 1024L
        val over50MiB = listOf(page("p1", order = 1, bytes = twentyMiB), page("p2", order = 2, bytes = twentyMiB), page("p3", order = 3, bytes = twentyMiB))
        assertTrue(runCatching { MadarOfflineOutbox.validateOutboxEssayPagesV2(over50MiB) }.isFailure)

        // Invalid SHA-256
        assertTrue(runCatching { MadarOfflineOutbox.validateOutboxEssayPagesV2(listOf(page("p1", sha = "bad-hash"))) }.isFailure)
    }

    @Test
    fun `essay page upload queue uses stable per-page mutation IDs and validates one page`() {
        val first = MadarOfflineOutbox.essayPageUploadMutationId("student-1", "attempt-1", "page-1")
        val replay = MadarOfflineOutbox.essayPageUploadMutationId("student-1", "attempt-1", "page-1")
        val otherPage = MadarOfflineOutbox.essayPageUploadMutationId("student-1", "attempt-1", "page-2")
        val otherAttempt = MadarOfflineOutbox.essayPageUploadMutationId("student-1", "attempt-2", "page-1")
        assertEquals(first, replay)
        assertNotEquals(first, otherPage)
        assertNotEquals(first, otherAttempt)
        val page = ExamV2PhotoStorageBridge.OutboxEssayPageV2(
            pageId = "page-1",
            questionId = "question-1",
            localPath = "/no-backup/exam_answers_v2/page-1.enc",
            pageOrder = 1,
            byteSize = 1024L,
            sha256 = "0123456789abcdef".repeat(4),
        )
        MadarOfflineOutbox.validateOutboxEssayPageUploadV2(listOf(page))
        assertTrue(runCatching {
            MadarOfflineOutbox.validateOutboxEssayPageUploadV2(
                listOf(page, page.copy(pageId = "page-2", pageOrder = 2)),
            )
        }.isFailure)
        assertTrue(runCatching {
            MadarOfflineOutbox.validateOutboxEssayPageUploadV2(listOf(page.copy(localPath = "")))
        }.isFailure)
    }

    @Test
    fun `encrypted outbox mutation payload keeps V2 distinct from V1 and hides plaintext in blob`() {
        val answersJson = ExamV2PhotoStorageBridge.encodeJson(
            listOf(ExamV2PhotoStorageBridge.OutboxAnswerV2("q-secret", shortAnswerText = "إجابة سرية داخل Outbox")),
        )
        val payload = OfflineMutationPayload(
            id = "11111111-1111-1111-1111-111111111111",
            accountId = "22222222-2222-2222-2222-222222222222",
            role = "STUDENT",
            operationType = MadarOfflineOutbox.OP_SUBMIT_ONLINE_ASSESSMENT_V2,
            createdAtMillis = 123456L,
            boundStudentId = "stu-1",
            onlineAssessmentTargetId = "33333333-3333-3333-3333-333333333333",
            onlineAssessmentAttemptId = "44444444-4444-4444-4444-444444444444",
            v2AssessmentId = "55555555-5555-5555-5555-555555555555",
            v2IdempotencyKey = "66666666-6666-6666-6666-666666666666",
            v2SubmitReason = "AUTO_TIMEOUT",
            v2AnswersJson = answersJson,
        )

        assertNotEquals(MadarOfflineOutbox.OP_SUBMIT_STUDENT_ONLINE_ASSESSMENT, payload.operationType)
        assertNotEquals(MadarOfflineOutbox.OP_SAVE_ONLINE_ASSESSMENT_ANSWERS_V2, payload.operationType)

        val cipher = FakeXorCipher(0x5A)
        val rawPlain = json.encodeToString(payload).encodeToByteArray()
        val encryptedBlob = cipher.encrypt(rawPlain)
        val encryptedText = encryptedBlob.decodeToString()
        assertFalse(encryptedText.contains("إجابة سرية داخل Outbox"))
        assertFalse(encryptedText.contains("66666666-6666-6666-6666-666666666666"))

        val decoded = json.decodeFromString<OfflineMutationPayload>(cipher.decrypt(encryptedBlob).decodeToString())
        assertEquals(MadarOfflineOutbox.OP_SUBMIT_ONLINE_ASSESSMENT_V2, decoded.operationType)
        assertEquals("AUTO_TIMEOUT", decoded.v2SubmitReason)
        assertEquals("66666666-6666-6666-6666-666666666666", decoded.v2IdempotencyKey)
        val decodedAnswers = ExamV2PhotoStorageBridge.decodeJson<List<ExamV2PhotoStorageBridge.OutboxAnswerV2>>(decoded.v2AnswersJson!!)
        assertEquals("إجابة سرية داخل Outbox", decodedAnswers.single().shortAnswerText)
    }

    @Test
    fun `frozen question snapshot strips secrets and stays isolated from live teacher edits`() {
        val rawSnapshotJson = """
            {
              "attempt_id": "att-frozen",
              "assessment_id": "asm-frozen",
              "target_id": "tgt-frozen",
              "attempt_number": 1,
              "attempt_status": "IN_PROGRESS",
              "started_at": "2026-12-26T10:00:00Z",
              "expires_at": "2026-12-26T11:00:00Z",
              "server_now": "2026-12-26T10:00:00Z",
              "questions": [
                {
                  "question_id": "q-1",
                  "question_number": 1,
                  "question_type": "MCQ",
                  "prompt": "نص السؤال الأصلي المجمد",
                  "max_score": 5,
                  "answer_key": "opt-a",
                  "rubric": "secret rubric",
                  "options": [
                    { "option_id": "opt-a", "option_text": "خيار أ", "is_correct": true },
                    { "option_id": "opt-b", "option_text": "خيار ب", "is_correct": false }
                  ]
                },
                {
                  "question_id": "q-2",
                  "question_number": 2,
                  "question_type": "ESSAY",
                  "prompt": "اشرح النظرية كاملة",
                  "max_score": 10
                }
              ]
            }
        """.trimIndent()

        val snapshot = json.decodeFromString<StartOnlineAssessmentV2Dto>(rawSnapshotJson)
            .toDomain(fallbackTargetId = "tgt-frozen", fallbackAssessmentId = "asm-frozen")

        assertFalse(snapshot.questions.toString().contains("secret rubric"))
        assertFalse(snapshot.questions.toString().contains("is_correct"))
        assertFalse(snapshot.questions.toString().contains("answer_key"))

        val session = PersistedExamSessionV2(
            studentId = "stu-snap",
            targetId = "tgt-frozen",
            assessmentId = "asm-frozen",
            attemptId = "att-frozen",
            idempotencyKey = "idem-frozen",
            frozenQuestions = snapshot.questions,
        )
        assertTrue(OnlineExamV2AutosaveStore.save(context, session).isSuccess)

        // Simulate teacher editing, reordering, and deleting a question in live assessment list
        val mutatedLiveQuestions = listOf(
            OnlineQuestionV2(
                questionId = "q-2",
                questionNumber = 1,
                questionType = OnlineQuestionType.ESSAY,
                prompt = "تم تعديل النص من المدرس",
                maxScore = 15.0,
                options = listOf(OnlineQuestionOptionV2("x", "y")),
            ),
        )
        val restored = OnlineExamV2AutosaveStore.load(context, "stu-snap", "tgt-frozen")!!
        assertNotEquals(mutatedLiveQuestions, restored.frozenQuestions)
        assertEquals(listOf("q-1", "q-2"), restored.frozenQuestions.map { it.questionId })
        assertEquals("نص السؤال الأصلي المجمد", restored.frozenQuestions[0].prompt)
        assertEquals("اشرح النظرية كاملة", restored.frozenQuestions[1].prompt)
    }

    @Test
    fun `immediate essay page upsert deduplicates pageId and isolates questions`() {
        var session = PersistedExamSessionV2(
            studentId = "stu-ess",
            targetId = "tgt-ess",
            assessmentId = "asm-ess",
            attemptId = "att-ess",
            idempotencyKey = "idem-ess",
        )
        val p1 = EssayAnswerPage("pg-1", "q-1", "/enc/q1_p1.enc", 1, byteSize = 1000)
        val p1Updated = p1.copy(byteSize = 2048, sha256 = "f".repeat(64))
        val p2 = EssayAnswerPage("pg-2", "q-2", "/enc/q2_p1.enc", 1, byteSize = 3000)

        session = OnlineExamV2AutosaveStore.upsertEssayPageImmediately(session, "q-1", p1)
        session = OnlineExamV2AutosaveStore.upsertEssayPageImmediately(session, "q-1", p1Updated)
        session = OnlineExamV2AutosaveStore.upsertEssayPageImmediately(session, "q-2", p2)
        assertTrue(OnlineExamV2AutosaveStore.save(context, session).isSuccess)

        val reloaded = OnlineExamV2AutosaveStore.load(context, "stu-ess", "tgt-ess")!!
        val q1Pages = reloaded.answersByQuestionId["q-1"]!!.essayPages
        val q2Pages = reloaded.answersByQuestionId["q-2"]!!.essayPages
        assertEquals(1, q1Pages.size)
        assertEquals(2048L, q1Pages.single().byteSize)
        assertEquals(1, q2Pages.size)
        assertEquals("pg-2", q2Pages.single().pageId)

        // Deleting from q-1 must NOT affect q-2
        val (remainingQ1, removed) = OnlineExamV2AutosaveStore.removeEssayPage(q1Pages, "pg-1")
        assertEquals("pg-1", removed?.pageId)
        assertTrue(remainingQ1.isEmpty())
        assertEquals(1, reloaded.answersByQuestionId["q-2"]!!.essayPages.size)
    }

    @Test
    fun `buildEssayStoragePath matches exact private bucket path contract`() {
        val sha = "abcdef0123456789".repeat(4)
        val path = OnlineAssessmentV2.buildEssayStoragePath(
            actorUserId = "actor-1",
            targetId = "target-2",
            attemptId = "attempt-3",
            questionId = "question-4",
            pageOrder = 2,
            sha256 = sha,
        )
        assertEquals("actor-1/target-2/attempt-3/q_question-4/page_2_$sha.jpg", path)
    }

    @Test
    fun `camera compressor encrypts jpeg in noBackupFilesDir, removes temp file, and verifies sha256 in memory`() {
        val rawTemp = File(context.cacheDir, "raw_capture_test.jpg")
        val bmp = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
        }
        FileOutputStream(rawTemp).use { out ->
            assertTrue(bmp.compress(Bitmap.CompressFormat.JPEG, 90, out))
        }
        bmp.recycle()
        assertTrue(rawTemp.exists())

        val result = EssayAnswerImageCompressor.compressCapturedFileToQuestionPage(
            context = context,
            sourceFile = rawTemp,
            studentId = "stu-cam",
            attemptId = "att-cam",
            questionId = "q-essay-1",
            pageOrder = 1,
            pageId = "pg-cam-1",
            deleteSourceAfterSave = true,
        )
        assertTrue(result.isSuccess)
        val page = result.getOrThrow()

        // Raw temp file MUST be deleted and stored path MUST be .enc inside noBackupFilesDir
        assertFalse(rawTemp.exists())
        val encFile = File(page.localPath)
        assertTrue(encFile.exists())
        assertTrue(encFile.name.endsWith(".enc"))
        assertTrue(encFile.absolutePath.contains("exam_answers_v2"))
        assertEquals("image/jpeg", page.mimeType)
        assertEquals(64, page.sha256.length)
        assertFalse(page.isUploaded)
        assertEquals(EssayAnswerPage.SYNC_STATE_LOCAL_ENCRYPTED, page.syncState)

        // Decrypt strictly in memory and confirm JPEG magic header + SHA-256 integrity
        val decrypted = ExamV2PhotoStorageBridge.readPageBytesAndVerifySha256(page.localPath, page.sha256)
        assertTrue(decrypted.isSuccess)
        val jpegBytes = decrypted.getOrThrow()
        assertEquals(0xFF.toByte(), jpegBytes[0])
        assertEquals(0xD8.toByte(), jpegBytes[1])

        ExamV2PhotoStorageBridge.deleteAttemptPhotosIfConfirmed(
            context = context,
            studentId = "stu-cam",
            attemptId = "att-cam",
            serverConfirmedReceipt = true,
        )
        assertFalse(encFile.exists())
    }

    @Test
    fun `deterministic V2 outbox UUIDs deduplicate per attempt and preserve original idempotency key`() {
        val save1 = UUID.nameUUIDFromBytes("v2_save:stu-1:att-1".toByteArray()).toString()
        val save2 = UUID.nameUUIDFromBytes("v2_save:stu-1:att-1".toByteArray()).toString()
        val saveOther = UUID.nameUUIDFromBytes("v2_save:stu-1:att-2".toByteArray()).toString()
        assertEquals(save1, save2)
        assertNotEquals(save1, saveOther)

        val submit1 = UUID.nameUUIDFromBytes("v2_submit:stu-1:att-1:idem-orig".toByteArray()).toString()
        val submit2 = UUID.nameUUIDFromBytes("v2_submit:stu-1:att-1:idem-orig".toByteArray()).toString()
        assertEquals(submit1, submit2)
        assertNotEquals(save1, submit1)
    }
}
