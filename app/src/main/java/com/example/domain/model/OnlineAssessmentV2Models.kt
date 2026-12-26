package com.example.domain.model

import kotlinx.serialization.Serializable
import java.time.Instant

/**
 * Unified V2 Online Examination domain models for MADAR Family Android.
 *
 * Security invariant: Student models NEVER contain `answer_key`, `rubric`, or `is_correct`.
 */
@Serializable
enum class OnlineQuestionType(val labelAr: String) {
    MCQ("اختيار من متعدد"),
    ESSAY("مقالي"),
    SHORT_ANSWER("إجابة قصيرة"),
    ;

    companion object {
        fun fromRaw(raw: String?): OnlineQuestionType = when (raw?.trim()?.uppercase()) {
            "MCQ", "MULTIPLE_CHOICE", "SINGLE_CHOICE" -> MCQ
            "SHORT_ANSWER", "SHORT", "TEXT" -> SHORT_ANSWER
            else -> ESSAY
        }
    }
}

/**
 * The 10 canonical Arabic display statuses required on the student "امتحاناتي" screen.
 */
enum class OnlineAssessmentDisplayStatus(val labelAr: String) {
    NOT_STARTED("لم يبدأ"),
    AVAILABLE_NOW("متاح الآن"),
    STARTED("بدأ بالفعل"),
    DRAFT_SAVED("مسودة إجابة محفوظة"),
    SUBMITTED("تم التسليم"),
    PENDING_REVIEW("بانتظار التصحيح"),
    PROVISIONAL_RESULT("نتيجة مبدئية"),
    APPROVED_RESULT("نتيجة معتمدة"),
    TIME_EXPIRED("انتهى الوقت"),
    ATTEMPTS_EXHAUSTED("انتهت المحاولات"),
}

enum class StudentQuestionNavStatus(val labelAr: String) {
    UNANSWERED("لم يُجب"),
    ANSWERED("تمت الإجابة"),
    HAS_IMAGES("يحتوي على صور"),
    NEEDS_REVIEW("يحتاج مراجعة"),
}

@Serializable
data class OnlineQuestionOptionV2(
    val optionId: String,
    val optionText: String,
)

@Serializable
data class OnlineQuestionMediaV2(
    val mediaId: String,
    val urlOrPath: String? = null,
    val mimeType: String? = null,
    val caption: String? = null,
)

@Serializable
data class OnlineQuestionV2(
    val questionId: String,
    val questionNumber: Int,
    val questionType: OnlineQuestionType,
    val prompt: String,
    val maxScore: Double,
    val isRequired: Boolean = true,
    val options: List<OnlineQuestionOptionV2> = emptyList(),
    val media: List<OnlineQuestionMediaV2> = emptyList(),
)

/**
 * A single photographed page for an ESSAY question, strictly scoped by [questionId].
 * Local file at [localPath] is NEVER deleted until [uploadConfirmed] is true after server confirmation.
 */
@Serializable
data class EssayAnswerPage(
    val pageId: String,
    val questionId: String,
    val localPath: String,
    val pageOrder: Int,
    val mimeType: String = "image/jpeg",
    val byteSize: Long = 0L,
    val sha256: String = "",
    val originalFileName: String = "",
    val uploadedStoragePath: String? = null,
    val uploadConfirmed: Boolean = false,
)

@Serializable
data class QuestionAnswerDraft(
    val questionId: String,
    val selectedOptionId: String? = null,
    val shortAnswerText: String = "",
    val essayPages: List<EssayAnswerPage> = emptyList(),
    val flaggedForReview: Boolean = false,
) {
    fun hasAnswer(): Boolean =
        !selectedOptionId.isNullOrBlank() ||
            shortAnswerText.trim().isNotEmpty() ||
            essayPages.isNotEmpty()

    fun navStatus(): StudentQuestionNavStatus = when {
        flaggedForReview -> StudentQuestionNavStatus.NEEDS_REVIEW
        essayPages.isNotEmpty() -> StudentQuestionNavStatus.HAS_IMAGES
        !selectedOptionId.isNullOrBlank() || shortAnswerText.trim().isNotEmpty() -> StudentQuestionNavStatus.ANSWERED
        else -> StudentQuestionNavStatus.UNANSWERED
    }
}

data class OnlineAssessmentV2(
    val targetId: String,
    val assessmentId: String,
    val teacherId: String,
    val teacherName: String = "",
    val subject: String = "",
    val gradeId: String? = null,
    val title: String,
    val instructions: String = "",
    val startsAt: String,
    val endsAt: String? = null,
    val timeLimitMinutes: Int? = null,
    val maxScore: Double,
    val maxAttempts: Int = 1,
    val publicationStatus: String = "PUBLISHED",
    val retakesAllowed: Boolean = false,
    val retakeStartsAt: String? = null,
    val retakeEndsAt: String? = null,
    val attemptsCount: Int = 0,
    val attemptSequence: Int = 0,
    val lastAttemptId: String? = null,
    val lastAttemptStatus: String? = null,
    val lastSubmittedAt: String? = null,
    val provisionalScore: Double? = null,
    val finalScore: Double? = null,
    val serverNowAt: String? = null,
    val questions: List<OnlineQuestionV2> = emptyList(),
    val isLegacyV1: Boolean = false,
) {
    /** Hard business rule: students can never have more than 2 attempts per assessment. */
    val effectiveMaxAttempts: Int
        get() = maxAttempts.coerceIn(1, MAX_ALLOWED_ATTEMPTS)

    val isDraft: Boolean
        get() = publicationStatus.trim().equals("DRAFT", ignoreCase = true)

    val hasFinalApprovedScore: Boolean
        get() = lastAttemptStatus.equals("APPROVED", ignoreCase = true) && finalScore != null

    val hasProvisionalScore: Boolean
        get() = !hasFinalApprovedScore && provisionalScore != null &&
            lastAttemptStatus?.uppercase() in setOf("PROVISIONAL_RESULT", "SUBMITTED", "PENDING_REVIEW", "GRADED")

    fun resolveDisplayStatus(
        hasLocalDraftAnswers: Boolean = false,
        hasActiveLocalAttempt: Boolean = false,
        nowMillis: Long = System.currentTimeMillis(),
    ): OnlineAssessmentDisplayStatus {
        val lastSt = lastAttemptStatus?.trim()?.uppercase().orEmpty()
        val pubSt = publicationStatus.trim().uppercase()
        val startsMs = parseIsoSafe(startsAt)
        val endsMs = parseIsoSafe(endsAt)

        return when {
            lastSt == "APPROVED" -> OnlineAssessmentDisplayStatus.APPROVED_RESULT
            lastSt == "PROVISIONAL_RESULT" || (provisionalScore != null && lastSt in setOf("SUBMITTED", "PENDING_REVIEW")) ->
                OnlineAssessmentDisplayStatus.PROVISIONAL_RESULT
            lastSt == "PENDING_REVIEW" || lastSt == "GRADED" -> OnlineAssessmentDisplayStatus.PENDING_REVIEW
            lastSt == "SUBMITTED" -> OnlineAssessmentDisplayStatus.SUBMITTED
            lastSt == "EXPIRED" || lastSt == "TIMED_OUT" -> OnlineAssessmentDisplayStatus.TIME_EXPIRED
            hasLocalDraftAnswers || lastSt == "DRAFT_SAVED" -> OnlineAssessmentDisplayStatus.DRAFT_SAVED
            hasActiveLocalAttempt || lastSt == "IN_PROGRESS" -> OnlineAssessmentDisplayStatus.STARTED
            attemptsCount >= effectiveMaxAttempts -> OnlineAssessmentDisplayStatus.ATTEMPTS_EXHAUSTED
            pubSt in setOf("CLOSED", "LOCKED", "EXPIRED") || (endsMs != null && nowMillis > endsMs) ->
                OnlineAssessmentDisplayStatus.TIME_EXPIRED
            startsMs != null && nowMillis < startsMs -> OnlineAssessmentDisplayStatus.NOT_STARTED
            else -> OnlineAssessmentDisplayStatus.AVAILABLE_NOW
        }
    }

    /**
     * Enforces:
     * - Never start a DRAFT assessment.
     * - Active IN_PROGRESS attempt can always be resumed.
     * - Second attempt is strictly blocked until the first attempt is APPROVED/VOID/CLOSED
     *   AND `effectiveMaxAttempts == 2` AND retakes are allowed.
     */
    fun canStartNewAttempt(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (isDraft) return false
        val pubSt = publicationStatus.trim().uppercase()
        if (pubSt in setOf("CLOSED", "LOCKED", "EXPIRED", "ARCHIVED")) return false
        val startsMs = parseIsoSafe(startsAt)
        val endsMs = parseIsoSafe(endsAt)
        if (startsMs != null && nowMillis < startsMs) return false
        val lastSt = lastAttemptStatus?.trim()?.uppercase().orEmpty()
        if (lastSt == "IN_PROGRESS" || lastSt == "DRAFT_SAVED") return true
        if (attemptsCount >= effectiveMaxAttempts) return false
        if (attemptsCount == 0) {
            return endsMs == null || nowMillis <= endsMs
        }
        // Attempt 2 requires attempt 1 to be closed/approved/voided and maxAttempts == 2.
        if (effectiveMaxAttempts < 2 || !retakesAllowed) return false
        val attempt1Closed = lastSt in setOf("APPROVED", "VOID", "VOIDED", "CLOSED", "EXPIRED", "TIMED_OUT")
        if (!attempt1Closed) return false
        val retakeStart = parseIsoSafe(retakeStartsAt)
        val retakeEnd = parseIsoSafe(retakeEndsAt) ?: endsMs
        if (retakeStart != null && nowMillis < retakeStart) return false
        if (retakeEnd != null && nowMillis > retakeEnd) return false
        return true
    }

    companion object {
        const val MAX_ALLOWED_ATTEMPTS = 2
        const val PRIVATE_SUBMISSION_BUCKET = "madar-assessment-submissions"

        internal fun parseIsoSafe(raw: String?): Long? =
            raw?.takeIf { it.isNotBlank() }?.let {
                runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
            }
    }
}

data class OnlineAssessmentAttemptSnapshotV2(
    val attemptId: String,
    val assessmentId: String,
    val targetId: String,
    val attemptNumber: Int = 1,
    val attemptStatus: String = "IN_PROGRESS",
    val startedAt: String? = null,
    val expiresAt: String? = null,
    val serverNowAt: String? = null,
    val questions: List<OnlineQuestionV2> = emptyList(),
)

data class OnlineAssessmentAttemptResultV2(
    val attemptId: String,
    val status: String,
    val submittedAt: String? = null,
    val provisionalMcqScore: Double? = null,
    val finalApprovedScore: Double? = null,
    val maxScore: Double = 0.0,
    val approvedAt: String? = null,
) {
    val isApproved: Boolean
        get() = status.trim().equals("APPROVED", ignoreCase = true) && finalApprovedScore != null
}

enum class ExamSubmitReason(val wireValue: String) {
    MANUAL("MANUAL"),
    AUTO_TIMEOUT("AUTO_TIMEOUT"),
}

/**
 * Safe bridge converting a V1 [OnlineAssessment] to [OnlineAssessmentV2] so existing
 * live V1 server payloads work seamlessly inside the single-question mobile session UI.
 * Generates deterministic synthetic `optionId`s for V1 string options.
 */
fun OnlineAssessment.toV2Model(): OnlineAssessmentV2 {
    val approved = lastAttemptStatus.equals("APPROVED", ignoreCase = true)
    return OnlineAssessmentV2(
        targetId = targetId,
        assessmentId = assessmentId,
        teacherId = teacherId,
        teacherName = teacherName,
        subject = subject,
        title = title,
        instructions = instructions,
        startsAt = startsAt,
        endsAt = endsAt,
        timeLimitMinutes = timeLimitMinutes,
        maxScore = maxScore,
        maxAttempts = maxAttempts.coerceIn(1, OnlineAssessmentV2.MAX_ALLOWED_ATTEMPTS),
        publicationStatus = targetStatus.ifBlank { "PUBLISHED" },
        retakesAllowed = retakesAllowed,
        retakeStartsAt = retakeStartsAt,
        retakeEndsAt = retakeEndsAt,
        attemptsCount = attemptsCount,
        attemptSequence = attemptSequence,
        lastAttemptId = lastAttemptId,
        lastAttemptStatus = lastAttemptStatus,
        lastSubmittedAt = lastSubmittedAt,
        provisionalScore = null,
        finalScore = if (approved) lastScore else null,
        questions = questions.sortedBy { it.questionNumber }.map { q ->
            OnlineQuestionV2(
                questionId = q.id,
                questionNumber = q.questionNumber,
                questionType = OnlineQuestionType.fromRaw(q.questionType),
                prompt = q.prompt,
                maxScore = q.maxScore,
                isRequired = q.isRequired,
                options = q.options.mapIndexed { idx, optText ->
                    OnlineQuestionOptionV2(
                        optionId = "v1_opt_${q.id}_$idx",
                        optionText = optText,
                    )
                },
            )
        },
        isLegacyV1 = true,
    )
}
