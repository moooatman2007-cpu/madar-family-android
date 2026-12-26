package com.example

import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import com.example.core.util.OnlineAttemptPersistence
import com.example.core.util.OnlineExamFocusController
import com.example.core.util.PersistedExamDraft
import com.example.core.util.PersistedRecitationDraft
import com.example.data.remote.OnlineRecitationDto
import com.example.data.remote.OnlineRecitationResultDto
import com.example.data.repository.MadarDtoMappers
import com.example.domain.model.OnlineRecitation
import com.example.domain.model.OnlineRecitationStatus
import com.example.domain.model.OnlineRecitationValidation
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OnlineRecitationUnitTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        OnlineExamFocusController.deactivate(context)
        OnlineAttemptPersistence.clearAllForStudent(context, "student-1")
    }

    @After
    fun tearDown() {
        OnlineExamFocusController.deactivate(context)
        OnlineAttemptPersistence.clearAllForStudent(context, "student-1")
    }

    @Test
    fun `audio validation accepts supported formats within limits`() {
        val allowedMimes = listOf("audio/mp4", "audio/m4a", "audio/x-m4a", "audio/aac", "audio/mpeg", "audio/ogg", "audio/webm")
        allowedMimes.forEach { mime ->
            assertNull(
                "Expected $mime to be valid",
                OnlineRecitationValidation.validateAudio(
                    mimeType = mime,
                    byteSize = 2L * 1024 * 1024,
                    durationSeconds = 120,
                ),
            )
        }
        // MIME with codec suffix should also normalize cleanly
        assertNull(
            OnlineRecitationValidation.validateAudio(
                mimeType = "audio/mp4; codecs=mp4a.40.2",
                byteSize = 1024L,
                durationSeconds = 15,
            ),
        )
    }

    @Test
    fun `audio validation rejects oversized overlong empty and unsupported files`() {
        // Empty file
        assertNotNull(OnlineRecitationValidation.validateAudio("audio/mp4", 0L, 10))
        // Exceeds 25 MiB
        assertNotNull(
            OnlineRecitationValidation.validateAudio(
                "audio/mp4",
                OnlineRecitationValidation.MAX_FILE_BYTES + 1L,
                60,
            ),
        )
        // Exceeds 15 minutes
        assertNotNull(
            OnlineRecitationValidation.validateAudio(
                "audio/mp4",
                1024L,
                OnlineRecitationValidation.MAX_DURATION_SECONDS + 1,
            ),
        )
        // Unsupported MIME type
        assertNotNull(OnlineRecitationValidation.validateAudio("application/pdf", 2048L, 30))
        assertNotNull(OnlineRecitationValidation.validateAudio("video/mp4", 2048L, 30))
    }

    @Test
    fun `score and teacher note stay strictly hidden unless APPROVED`() {
        val nonApprovedStatuses = listOf("NOT_RECORDED", "IN_PROGRESS", "RECORDED", "VOID", "SUBMITTED", "PENDING_REVIEW")
        nonApprovedStatuses.forEach { rawStatus ->
            val rec = OnlineRecitation(
                targetId = "t-$rawStatus",
                recitationId = "r-1",
                teacherId = "teacher-1",
                subjectName = "القرآن الكريم",
                title = "تسميع سورة الملك",
                maxScore = 20.0,
                targetStatus = rawStatus,
                lastAttemptStatus = rawStatus,
                approvedScore = 18.5,
                teacherNote = "ملاحظة سرية قبل الاعتماد",
            )
            assertNull("Score must be hidden for $rawStatus", rec.visibleScore)
            assertNull("Note must be hidden for $rawStatus", rec.visibleTeacherNote)
        }

        val approved = OnlineRecitation(
            targetId = "t-APPROVED",
            recitationId = "r-1",
            teacherId = "teacher-1",
            subjectName = "القرآن الكريم",
            title = "تسميع سورة الملك",
            maxScore = 20.0,
            targetStatus = "APPROVED",
            lastAttemptStatus = "APPROVED",
            approvedScore = 19.0,
            teacherNote = "ممتاز وتجويد متقن",
        )
        assertEquals(19.0, approved.visibleScore!!, 0.001)
        assertEquals("ممتاز وتجويد متقن", approved.visibleTeacherNote)
    }

    @Test
    fun `DTO mappers filter unapproved recitation scores notes and results`() {
        val pendingDto = OnlineRecitationDto(
            targetId = "t-1",
            recitationId = "r-1",
            teacherId = "tch-1",
            subjectName = "اللغة العربية",
            title = "تسميع قصيدة",
            maxScore = 10.0,
            lastAttemptStatus = "RECORDED",
            score = 9.0,
            teacherNote = "لا يجب أن تظهر",
        )
        val mappedPending = MadarDtoMappers.mapOnlineRecitation(pendingDto)
        assertEquals(OnlineRecitationStatus.RECORDED, mappedPending.effectiveStatus)
        assertNull(mappedPending.approvedScore)
        assertNull(mappedPending.teacherNote)

        val unapprovedResultDto = OnlineRecitationResultDto(
            attemptId = "a-1",
            targetId = "t-1",
            recitationId = "r-1",
            subjectName = "اللغة العربية",
            title = "تسميع قصيدة",
            score = 8.0,
            maxScore = 10.0,
            status = "RECORDED",
        )
        assertNull(MadarDtoMappers.mapOnlineRecitationResult(unapprovedResultDto))

        val approvedResultDto = unapprovedResultDto.copy(
            attemptId = "a-2",
            status = "APPROVED",
            teacherNote = "أداء رائع",
        )
        val mappedApproved = MadarDtoMappers.mapOnlineRecitationResult(approvedResultDto)
        assertNotNull(mappedApproved)
        assertTrue(mappedApproved!!.isApproved)
        assertEquals(8.0, mappedApproved.score, 0.001)
        assertEquals("أداء رائع", mappedApproved.teacherNote)
    }

    @Test
    fun `idempotency keys and drafts persist across reloads and preserve local audio`() {
        val examKey1 = OnlineAttemptPersistence.getOrCreateExamIdempotencyKey(context, "student-1", "target-exam", 0)
        val examKey2 = OnlineAttemptPersistence.getOrCreateExamIdempotencyKey(context, "student-1", "target-exam", 0)
        assertEquals(examKey1, examKey2)

        val nextSeqKey = OnlineAttemptPersistence.getOrCreateExamIdempotencyKey(context, "student-1", "target-exam", 1)
        assertNotEquals(examKey1, nextSeqKey)

        OnlineAttemptPersistence.saveExamDraft(
            context,
            "student-1",
            "target-exam",
            PersistedExamDraft(
                idempotencyKey = examKey1,
                attemptId = "srv-attempt-1",
                startedAtMillis = 1000L,
                expiresAtMillis = 5000L,
            ),
        )
        val loadedExam = OnlineAttemptPersistence.loadExamDraft(context, "student-1", "target-exam")
        assertNotNull(loadedExam)
        assertEquals("srv-attempt-1", loadedExam!!.attemptId)
        assertEquals(5000L, loadedExam.expiresAtMillis)

        val audioFile = File(OnlineAttemptPersistence.pendingAudioDirectory(context), "test_rec.m4a")
        audioFile.writeBytes(byteArrayOf(1, 2, 3, 4))
        val recKey = OnlineAttemptPersistence.getOrCreateRecitationIdempotencyKey(context, "student-1", "target-rec", 0)
        OnlineAttemptPersistence.saveRecitationDraft(
            context,
            "student-1",
            "target-rec",
            PersistedRecitationDraft(
                idempotencyKey = recKey,
                attemptId = "rec-attempt-1",
                storagePrefix = "tenant/student/rec-attempt-1",
                localAudioPath = audioFile.absolutePath,
                originalFileName = "recording.m4a",
                mimeType = "audio/mp4",
                durationSeconds = 42,
            ),
        )
        val loadedRec = OnlineAttemptPersistence.loadRecitationDraft(context, "student-1", "target-rec")
        assertNotNull(loadedRec)
        assertEquals(audioFile.absolutePath, loadedRec!!.localAudioPath)
        assertEquals("rec-attempt-1", loadedRec.attemptId)
        assertTrue(audioFile.exists())

        // Clearing ONLY after server confirms deletes file cleanly
        OnlineAttemptPersistence.clearRecitationDraft(context, "student-1", "target-rec", deleteLocalAudio = true)
        assertNull(OnlineAttemptPersistence.loadRecitationDraft(context, "student-1", "target-rec"))
        assertFalse(audioFile.exists())
    }

    @Test
    fun `exam focus controller routes notifications silently during exam and restores after exit`() {
        assertEquals(OnlineExamFocusController.DEFAULT_CHANNEL_ID, OnlineExamFocusController.resolveChannelId(context))
        assertEquals(NotificationCompat.PRIORITY_HIGH, OnlineExamFocusController.resolveNotificationPriority(context))

        OnlineExamFocusController.activate(
            context = context,
            studentId = "student-1",
            targetId = "exam-99",
            attemptId = "attempt-99",
            title = "اختبار الرياضيات",
        )
        assertTrue(OnlineExamFocusController.isExamFocusActive(context))
        assertEquals(OnlineExamFocusController.SILENT_CHANNEL_ID, OnlineExamFocusController.resolveChannelId(context))
        assertEquals(NotificationCompat.PRIORITY_LOW, OnlineExamFocusController.resolveNotificationPriority(context))

        // Survives restore (simulated Activity recreation)
        val restored = OnlineExamFocusController.restore(context)
        assertTrue(restored.isActive)
        assertEquals("exam-99", restored.targetId)
        assertEquals("attempt-99", restored.attemptId)

        // Restores normal channel on submit/exit
        OnlineExamFocusController.deactivate(context)
        assertFalse(OnlineExamFocusController.isExamFocusActive(context))
        assertEquals(OnlineExamFocusController.DEFAULT_CHANNEL_ID, OnlineExamFocusController.resolveChannelId(context))
        assertEquals(NotificationCompat.PRIORITY_HIGH, OnlineExamFocusController.resolveNotificationPriority(context))
    }

    @Test
    fun `sha256Hex matches standard SHA-256 digest`() {
        val hex = OnlineAttemptPersistence.sha256Hex("abc".toByteArray(Charsets.UTF_8))
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hex)
    }
}
