package com.example.domain.model

import com.example.core.util.MadarDateTimeFormatter
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import java.text.Normalizer
import java.util.Locale

/**
 * Unified V2 Online Examination domain models for MADAR Family Android.
 *
 * Security invariant: Student models NEVER contain `answer_key`, `rubric`, or `is_correct`.
 */
@Serializable
enum class OnlineAssessmentActivityType(
    val wireValue: String,
    val labelAr: String,
) {
    EXAM("EXAM", "امتحان"),
    RECITATION("RECITATION", "تسميع"),
    UNKNOWN("UNKNOWN", "نشاط غير معروف");

    companion object {
        /**
         * Null/blank is the legacy V2 payload shape and therefore defaults to EXAM.
         * An explicit unfamiliar value remains UNKNOWN and must never be treated as EXAM.
         */
        fun fromRaw(raw: String?): OnlineAssessmentActivityType = when (raw?.trim()?.uppercase()) {
            null, "" -> EXAM
            "EXAM" -> EXAM
            "RECITATION" -> RECITATION
            else -> UNKNOWN
        }
    }
}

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
    val diagramData: JsonObject? = null,
)

/**
 * True only when the student-facing stem contains an actual question/prompt.
 * Instruction-only placeholders are rejected so students are not asked to guess
 * from answer choices when the source assessment omitted its question text.
 */
fun OnlineQuestionV2.hasCompleteStudentPrompt(): Boolean {
    val normalized = Normalizer.normalize(prompt, Normalizer.Form.NFKC)
        .lowercase(Locale.ROOT)
        .replace(Regex("[\\u064B-\\u065F\\u0670\\u0640]"), "")
        .replace(Regex("[أإآٱ]"), "ا")
        .replace(Regex("[^\\p{L}\\p{N}]"), "")

    if (normalized.isBlank()) return false
    val looksLikeTruncatedOptionFragment =
        normalized.matches(Regex("^[0-9]+[ابجد]$")) ||
            normalized.matches(Regex("^[0-9]+السؤال$"))
    return normalized !in INCOMPLETE_STUDENT_QUESTION_PROMPTS && !looksLikeTruncatedOptionFragment
}

private val INCOMPLETE_STUDENT_QUESTION_PROMPTS = setOf(
    "اخترالاجابةالصحيحة",
    "اخترالاجابهالصحيحه",
    "سؤال",
    "السؤال",
    "سؤالمقالي",
    "سؤالاختيارمنمتعدد",
    "اكتباجابتك",
    "اجب",
    "اجبعنالسؤال",
    "اجبعماريلي",
    "حددالاجابةالصحيحة",
    "حددالاجابهالصحيحه",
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
    // Stable idempotency key persisted with the encrypted page before any network request.
    val uploadRequestKey: String = pageId,
    val uploadIntentId: String? = null,
    val uploadTransferExpiresAt: String? = null,
    val mimeType: String = "image/jpeg",
    val byteSize: Long = 0L,
    val sha256: String = "",
    val originalFileName: String = "",
    val uploadedStoragePath: String? = null,
    val isUploaded: Boolean = false,
    val uploadConfirmed: Boolean = false,
    val syncState: String = SYNC_STATE_LOCAL_ENCRYPTED,
    val localImageQuality: String = "UNCLEAR",
    val localBrightnessMean: Float? = null,
    val localContrastStdDev: Float? = null,
    val localLaplacianVariance: Float? = null,
    val localClippedPixelRatio: Float? = null,
) {
    companion object {
        const val SYNC_STATE_LOCAL_ENCRYPTED = "LOCAL_ENCRYPTED"
        const val SYNC_STATE_UPLOADING = "UPLOADING"
        const val SYNC_STATE_UPLOADED = "UPLOADED"
        const val SYNC_STATE_CONFIRMED = "CONFIRMED"
        const val SYNC_STATE_PENDING_RETRY = "PENDING_RETRY"
        const val SYNC_STATE_FAILED = "FAILED"
    }
}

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

    /**
     * Enforces server V2 mutual-exclusion rules:
     * - MCQ cannot carry `short_answer_text` or essay pages.
     * - Non-MCQ cannot carry `selected_option_id`.
     * - Text is clamped to 20,000 characters.
     */
    fun sanitizedForQuestionType(type: OnlineQuestionType): QuestionAnswerDraft = when (type) {
        OnlineQuestionType.MCQ -> copy(
            shortAnswerText = "",
            essayPages = emptyList(),
        )
        OnlineQuestionType.SHORT_ANSWER -> copy(
            selectedOptionId = null,
            shortAnswerText = shortAnswerText.take(OnlineAssessmentV2.MAX_SHORT_ANSWER_LENGTH),
            essayPages = emptyList(),
        )
        OnlineQuestionType.ESSAY -> copy(
            selectedOptionId = null,
            shortAnswerText = shortAnswerText.take(OnlineAssessmentV2.MAX_SHORT_ANSWER_LENGTH),
        )
    }
}

/**
 * Prevents an instruction-only MCQ from receiving an automatic score when an
 * old/local selection exists from before the incomplete-prompt guard was added.
 *
 * This only changes the outbound timeout payload. The encrypted local draft is
 * not mutated, and all other question types keep their saved work for review.
 */
fun OnlineQuestionV2.prepareAnswerForSubmission(
    draft: QuestionAnswerDraft,
    reason: ExamSubmitReason,
): QuestionAnswerDraft {
    val sanitized = draft.sanitizedForQuestionType(questionType)
    return if (
        reason == ExamSubmitReason.AUTO_TIMEOUT &&
        questionType == OnlineQuestionType.MCQ &&
        !hasCompleteStudentPrompt()
    ) {
        sanitized.copy(selectedOptionId = null, flaggedForReview = true)
    } else {
        sanitized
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
    val activityType: OnlineAssessmentActivityType = OnlineAssessmentActivityType.EXAM,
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
        const val MAX_SHORT_ANSWER_LENGTH = 20_000
        const val MAX_ESSAY_PAGES_PER_SUBMISSION = 50
        const val MAX_ESSAY_PAGES_PER_QUESTION = 30
        const val MAX_ESSAY_PAGE_BYTES = 25L * 1024L * 1024L
        const val MAX_ESSAY_TOTAL_BYTES = 50L * 1024L * 1024L
        const val AUTO_TIMEOUT_GRACE_MILLIS = 15L * 60L * 1000L
        const val PRIVATE_SUBMISSION_BUCKET = "madar-assessment-submissions"

        fun buildEssayStoragePath(
            actorUserId: String,
            targetId: String,
            attemptId: String,
            questionId: String,
            pageOrder: Int,
            sha256: String,
        ): String = "$actorUserId/$targetId/$attemptId/q_$questionId/page_${pageOrder}_$sha256.jpg"

        fun isPastAutoTimeoutGraceWindow(serverNowMs: Long, serverExpiresAtMs: Long): Boolean =
            (serverNowMs - serverExpiresAtMs) > AUTO_TIMEOUT_GRACE_MILLIS

        internal fun parseIsoSafe(raw: String?): Long? =
            MadarDateTimeFormatter.parseInstantEpochMillis(raw)
    }
}

/**
 * Distinct lifecycle states preventing submitted/pending attempts from ever being mapped to UPCOMING.
 */
enum class OnlineAssessmentResultState(val labelAr: String) {
    UPCOMING("قادم"),
    IN_PROGRESS("قيد الحل"),
    SUBMITTED("تم التسليم"),
    PENDING_REVIEW("بانتظار المراجعة"),
    PRELIMINARY_RESULT("نتيجة مبدئية"),
    APPROVED("معتمد"),
    FINAL("نهائي"),
}

/**
 * Parent-facing approved final result returned strictly by `get_parent_online_assessment_results`.
 *
 * Security invariant: NO `provisional_score` or `show_preliminary_to_parent` field exists here.
 */
data class ParentOnlineAssessmentResult(
    val attemptId: String,
    val targetId: String,
    val assessmentId: String,
    val studentId: String,
    val teacherId: String,
    val teacherName: String = "",
    val subject: String = "",
    val title: String,
    val finalScore: Double,
    val maxScore: Double,
    val approvedAt: String,
    val status: OnlineAssessmentResultState = OnlineAssessmentResultState.APPROVED,
) {
    val isApprovedAndFinal: Boolean
        get() = approvedAt.isNotBlank() &&
            (status == OnlineAssessmentResultState.APPROVED || status == OnlineAssessmentResultState.FINAL)
}

sealed interface ExamTimerState {
    data object NoLimit : ExamTimerState
    data class Active(val remainingSeconds: Int) : ExamTimerState
    data object Expired : ExamTimerState
    data class NeedsServerResync(val reason: String) : ExamTimerState
}

/**
 * Client-side contract validator matching `save_student_online_assessment_answers_v2` and
 * `submit_student_online_assessment_v2` server rules.
 */
object OnlineAssessmentV2Validation {
    private val SHA256_REGEX = Regex("^[0-9a-fA-F]{64}$")

    fun validateAnswersForSave(
        frozenQuestions: List<OnlineQuestionV2>,
        answers: List<QuestionAnswerDraft>,
    ): Result<List<QuestionAnswerDraft>> = runCatching {
        if (frozenQuestions.isEmpty()) {
            // Still enforce max text cap & basic mutual exclusion even without snapshot.
            return@runCatching answers.map { draft ->
                require(draft.shortAnswerText.length <= OnlineAssessmentV2.MAX_SHORT_ANSWER_LENGTH) {
                    "نص الإجابة يتجاوز الحد المسموح (20,000 حرف)."
                }
                require(draft.selectedOptionId.isNullOrBlank() || draft.shortAnswerText.isBlank()) {
                    "لا يمكن إرسال اختيار من متعدد مع نص إجابة في نفس السؤال."
                }
                draft
            }
        }
        val questionById = frozenQuestions.associateBy { it.questionId }
        answers.map { draft ->
            val q = questionById[draft.questionId]
                ?: throw IllegalArgumentException("السؤال غير موجود ضمن لقطة المحاولة المجمدة.")
            require(draft.shortAnswerText.length <= OnlineAssessmentV2.MAX_SHORT_ANSWER_LENGTH) {
                "نص الإجابة للسؤال ${q.questionNumber} يتجاوز الحد المسموح (20,000 حرف)."
            }
            when (q.questionType) {
                OnlineQuestionType.MCQ -> {
                    require(draft.shortAnswerText.isBlank()) {
                        "لا يُسمح بنص إجابة في سؤال اختيار من متعدد."
                    }
                    if (!draft.selectedOptionId.isNullOrBlank() && q.options.isNotEmpty()) {
                        require(q.options.any { it.optionId == draft.selectedOptionId }) {
                            "الاختيار المحدد لا ينتمي للسؤال ${q.questionNumber}."
                        }
                    }
                }
                OnlineQuestionType.SHORT_ANSWER,
                OnlineQuestionType.ESSAY -> {
                    require(draft.selectedOptionId.isNullOrBlank()) {
                        "لا يُسمح بخيار اختيار من متعدد في سؤال نصي أو مقالي."
                    }
                }
            }
            draft
        }
    }

    fun validateEssayPagesForSubmit(essayPages: List<EssayAnswerPage>): Result<Unit> = runCatching {
        require(essayPages.size <= OnlineAssessmentV2.MAX_ESSAY_PAGES_PER_SUBMISSION) {
            "عدد صفحات المقال يتجاوز الحد الأقصى للتسليم (${OnlineAssessmentV2.MAX_ESSAY_PAGES_PER_SUBMISSION})."
        }
        val totalBytes = essayPages.sumOf { it.byteSize }
        require(totalBytes <= OnlineAssessmentV2.MAX_ESSAY_TOTAL_BYTES) {
            "الحجم الإجمالي لصور الإجابة يتجاوز 50 ميجابايت."
        }
        val byQuestion = essayPages.groupBy { it.questionId }
        byQuestion.forEach { (_, pages) ->
            require(pages.size <= OnlineAssessmentV2.MAX_ESSAY_PAGES_PER_QUESTION) {
                "عدد صفحات السؤال الواحد يتجاوز الحد الأقصى (${OnlineAssessmentV2.MAX_ESSAY_PAGES_PER_QUESTION})."
            }
            val orders = pages.map { it.pageOrder }
            require(orders.size == orders.toSet().size) {
                "يوجد تكرار في ترتيب صفحات أحد الأسئلة المقالية."
            }
            pages.forEach { p ->
                require(p.pageOrder in 1..OnlineAssessmentV2.MAX_ESSAY_PAGES_PER_QUESTION) {
                    "ترتيب الصفحة خارج النطاق المسموح (1..30)."
                }
                require(p.mimeType.lowercase() == "image/jpeg") {
                    "صيغة صورة المقال يجب أن تكون image/jpeg فقط."
                }
                require(p.byteSize in 1L..OnlineAssessmentV2.MAX_ESSAY_PAGE_BYTES) {
                    "حجم إحدى صور الإجابة غير صالح أو يتجاوز 25 ميجابايت."
                }
                if (p.sha256.isNotBlank()) {
                    require(SHA256_REGEX.matches(p.sha256)) {
                        "بصمة التحقق (SHA-256) لإحدى الصور غير صالحة."
                    }
                }
            }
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

data class OnlineAssessmentAttemptLifecycleStateV1(
    val attemptId: String,
    val status: String,
    val explicitExitCount: Int = 0,
    val startedAt: String? = null,
    val expiresAt: String? = null,
    val serverNowAt: String? = null,
    val deadlineExpired: Boolean = false,
    val closedAt: String? = null,
    val closeReason: String? = null,
    val canReturn: Boolean = false,
    val returnRecorded: Boolean = false,
) {
    val isClosedByExit: Boolean
        get() = status.equals("CLOSED_BY_EXIT", ignoreCase = true)

    val canExplicitlyExit: Boolean
        get() = status.equals("IN_PROGRESS", ignoreCase = true) &&
            explicitExitCount < 2 && !deadlineExpired &&
            (explicitExitCount == 0 || returnRecorded)
}

data class OnlineAssessmentAttemptResultV2(
    val attemptId: String,
    val status: String,
    val submittedAt: String? = null,
    val provisionalMcqScore: Double? = null,
    val finalApprovedScore: Double? = null,
    val maxScore: Double = 0.0,
    val approvedAt: String? = null,
    val gradingStatus: String = "PENDING",
    val mcqKeyValid: Boolean? = null,
    val mcqCorrectCount: Int? = null,
    val mcqIncorrectCount: Int? = null,
    val mcqUnansweredCount: Int? = null,
    val unansweredCount: Int? = null,
    val pendingManualCount: Int = 0,
    val gradedMaxScore: Double? = null,
) {
    val isApproved: Boolean
        get() = status.trim().equals("APPROVED", ignoreCase = true) && finalApprovedScore != null

    val isAnswerKeyIncomplete: Boolean
        get() = gradingStatus.equals("ANSWER_KEY_INCOMPLETE", ignoreCase = true) ||
            (mcqKeyValid == false && !isApproved)

    val isPendingManualGrading: Boolean
        get() = gradingStatus.equals("PENDING_MANUAL_GRADING", ignoreCase = true) ||
            (!isApproved && pendingManualCount > 0)

    val displayedScore: Double?
        get() = if (isApproved) finalApprovedScore else provisionalMcqScore

    val displayedMaxScore: Double?
        get() = if (isApproved) maxScore else gradedMaxScore

    val percentage: Double?
        get() {
            val score = displayedScore ?: return null
            val denominator = displayedMaxScore?.takeIf { it > 0.0 } ?: return null
            return (score / denominator * 100.0).coerceIn(0.0, 100.0)
        }
}

data class StudentQuestionProcessingStatusV1(
    val questionId: String,
    val questionNumber: Int = 0,
    val status: String,
    val expectedPageCount: Int,
    val expectedPageOrders: List<Int>,
    val uploadedPageCount: Int,
    val pageOrders: List<Int>,
    val needsTeacherReview: Boolean,
    /** Sanitized handwriting classification; never includes answer text. */
    val handwritingStatus: String = "WAITING",
    /** Per-document OCR lifecycle state, aggregated for the question. */
    val ocrStatus: String = "PENDING_OCR",
    /** Per-page Arabic HTR worker state, aggregated for the question. */
    val htrStatus: String = "PENDING",
    val updatedAt: String? = null,
) {
    val handwritingStatusLabelAr: String
        get() = when (handwritingStatus.trim().uppercase()) {
            "HANDWRITTEN" -> "خط يد"
            "MIXED" -> "خط مختلط"
            "PRINTED_ONLY" -> "طباعة فقط"
            "BLANK" -> "صفحة فارغة"
            "UNCLEAR" -> "غير واضح"
            "WAITING", "PENDING", "PROCESSING" -> "بانتظار تحليل الخط"
            else -> "غير متاح"
        }

    val ocrStatusLabelAr: String
        get() = when (ocrStatus.trim().uppercase()) {
            "PENDING_OCR", "WAITING_FOR_PAGES" -> "بانتظار بدء قراءة الصور"
            "PROCESSING" -> "OCR قيد المعالجة"
            "OCR_COMPLETED", "READY_FOR_REVIEW" -> "اكتمل OCR الأولي • بانتظار المراجعة"
            "NEEDS_STUDENT_REVIEW", "NEEDS_TEACHER_REVIEW" -> "OCR يحتاج مراجعة"
            "READY_FOR_GRADING" -> "اكتملت مراجعة النص"
            "RETAKE_REQUIRED" -> "جودة الصورة تتطلب إعادة التصوير"
            "FAILED" -> "تعذر OCR • الصفحات محفوظة"
            "PROVIDER_NOT_CONFIGURED" -> "مزود OCR غير مهيأ"
            "PROVIDER_DISABLED" -> "OCR متوقف حاليًا"
            else -> "حالة OCR غير متاحة"
        }

    val htrStatusLabelAr: String
        get() = when (htrStatus.trim().uppercase()) {
            "COMPLETED", "PRELIMINARY_READY" -> "اكتمل استخراج النص الأولي • بانتظار مراجعة المدرس"
            "NEEDS_TEACHER_REVIEW" -> "النص يحتاج مراجعة المدرس"
            "RETAKE_REQUIRED" -> "جودة الصفحة تتطلب إعادة التصوير"
            "FAILED" -> "تعذر استخراج النص • الصفحات محفوظة"
            "PROVIDER_NOT_CONFIGURED" -> "مزود HTR غير مهيأ"
            "PROVIDER_DISABLED" -> "HTR متوقف حاليًا"
            "PENDING" -> "بانتظار بدء HTR"
            "PROCESSING" -> "استخراج النص قيد المعالجة"
            "RETRY_WAIT" -> "إعادة محاولة HTR"
            "WAITING_FOR_PAGES", "WAITING_FOR_MANIFEST" -> "بانتظار اكتمال رفع الصفحات"
            else -> "حالة HTR غير متاحة"
        }

    val isPageManifestComplete: Boolean
        get() = expectedPageOrders.isNotEmpty() &&
            expectedPageOrders.size == expectedPageCount &&
            expectedPageOrders == expectedPageOrders.distinct().sorted() &&
            pageOrders.size == uploadedPageCount &&
            pageOrders.distinct().size == pageOrders.size &&
            uploadedPageCount == expectedPageCount &&
            pageOrders.sorted() == expectedPageOrders

    val statusLabelAr: String
        get() = if (!isPageManifestComplete) {
            // A status enum alone must never make missing/unconfirmed page sets look processed.
            "بانتظار رفع جميع الصفحات"
        } else {
            when (status.trim().uppercase()) {
                "MANIFEST_INCOMPLETE", "WAITING_FOR_PAGES" -> "بانتظار رفع جميع الصفحات"
                "PENDING", "PROCESSING", "RETRY_WAIT" -> "جارٍ تحليل صفحات السؤال"
                "PROVIDER_NOT_CONFIGURED" -> "الصفحات محفوظة • المعالجة بانتظار إعداد الخدمة"
                "PROVIDER_DISABLED" -> "المعالجة الآلية متوقفة حاليًا"
                "COMPLETED" -> "اكتملت القراءة الأولية • بانتظار مراجعة المدرس"
                "NEEDS_TEACHER_REVIEW" -> "الإجابة تحتاج مراجعة المدرس"
                "RETAKE_REQUIRED" -> "مطلوب إعادة تصوير إجابة السؤال"
                "FAILED" -> "تعذرت المعالجة • الصفحات محفوظة للمراجعة"
                "GRADING_SUGGESTED" -> "اقتراح درجة جاهز للمدرس • غير معتمد"
                else -> "حالة المعالجة غير معروفة • ستظل الإجابة محفوظة"
            }
        }

    val shouldShowRetakeRequest: Boolean
        get() = status.equals("RETAKE_REQUIRED", ignoreCase = true)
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
