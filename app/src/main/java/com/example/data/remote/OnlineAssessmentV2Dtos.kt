package com.example.data.remote

import com.example.domain.model.OnlineAssessmentAttemptResultV2
import com.example.domain.model.OnlineAssessmentAttemptLifecycleStateV1
import com.example.domain.model.OnlineAssessmentAttemptSnapshotV2
import com.example.domain.model.OnlineAssessmentActivityType
import com.example.domain.model.OnlineAssessmentV2
import com.example.domain.model.OnlineQuestionMediaV2
import com.example.domain.model.OnlineQuestionOptionV2
import com.example.domain.model.OnlineQuestionType
import com.example.domain.model.OnlineQuestionV2
import com.example.domain.model.StudentQuestionProcessingStatusV1
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * Student-facing V2 Online Assessment DTOs.
 *
 * Security invariant: `answer_key`, `rubric`, and `is_correct` are INTENTIONALLY omitted.
 * When decoded with `Json { ignoreUnknownKeys = true }`, those fields are structurally discarded.
 */
@Serializable
data class OnlineQuestionOptionV2Dto(
    @SerialName("option_id") val optionId: String = "",
    @SerialName("option_text") val optionText: String = "",
)

@Serializable
data class OnlineQuestionMediaV2Dto(
    @SerialName("media_id") val mediaId: String = "",
    val url: String? = null,
    @SerialName("storage_path") val storagePath: String? = null,
    @SerialName("mime_type") val mimeType: String? = null,
    val caption: String? = null,
)

@Serializable
data class OnlineQuestionV2Dto(
    @SerialName("question_id") val questionId: String = "",
    @SerialName("question_number") val questionNumber: Int = 1,
    @SerialName("question_type") val questionType: String = "ESSAY",
    val prompt: String = "",
    @SerialName("max_score") val maxScore: Double = 0.0,
    @SerialName("is_required") val isRequired: Boolean = true,
    val options: List<OnlineQuestionOptionV2Dto> = emptyList(),
    val media: List<OnlineQuestionMediaV2Dto> = emptyList(),
    @SerialName("diagram_data") val diagramData: JsonObject? = null,
)

@Serializable
data class StudentOnlineAssessmentV2Dto(
    @SerialName("target_id") val targetId: String = "",
    @SerialName("assessment_id") val assessmentId: String,
    @SerialName("activity_type") val activityType: String? = null,
    @SerialName("teacher_id") val teacherId: String = "",
    @SerialName("teacher_name") val teacherName: String? = null,
    val title: String,
    val subject: String = "",
    @SerialName("grade_id") val gradeId: String? = null,
    val instructions: String? = null,
    @SerialName("starts_at") val startsAt: String = "",
    @SerialName("ends_at") val endsAt: String? = null,
    @SerialName("time_limit_minutes") val timeLimitMinutes: Int? = null,
    @SerialName("max_score") val maxScore: Double = 0.0,
    @SerialName("max_attempts") val maxAttempts: Int = 1,
    @SerialName("publication_status") val publicationStatus: String = "PUBLISHED",
    @SerialName("retakes_allowed") val retakesAllowed: Boolean = false,
    @SerialName("retake_starts_at") val retakeStartsAt: String? = null,
    @SerialName("retake_ends_at") val retakeEndsAt: String? = null,
    @SerialName("attempts_count") val attemptsCount: Int = 0,
    @SerialName("attempt_sequence") val attemptSequence: Int = 0,
    @SerialName("last_attempt_id") val lastAttemptId: String? = null,
    @SerialName("last_attempt_status") val lastAttemptStatus: String? = null,
    @SerialName("last_submitted_at") val lastSubmittedAt: String? = null,
    @SerialName("provisional_score") val provisionalScore: Double? = null,
    @SerialName("mcq_auto_score") val mcqAutoScore: Double? = null,
    @SerialName("final_score") val finalScore: Double? = null,
    @SerialName("server_now") val serverNow: String? = null,
    val questions: List<OnlineQuestionV2Dto> = emptyList(),
)

@Serializable
data class StartOnlineAssessmentV2Dto(
    @SerialName("attempt_id") val attemptId: String,
    @SerialName("assessment_id") val assessmentId: String? = null,
    @SerialName("target_id") val targetId: String? = null,
    @SerialName("attempt_number") val attemptNumber: Int = 1,
    @SerialName("attempt_status") val attemptStatus: String? = "IN_PROGRESS",
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("server_now") val serverNow: String? = null,
    val questions: List<OnlineQuestionV2Dto> = emptyList(),
)

@Serializable
data class StudentEssayUploadIntentV1Dto(
    @SerialName("intent_id") val intentId: String,
    @SerialName("storage_path") val storagePath: String,
    @SerialName("transfer_expires_at") val transferExpiresAt: String,
    val confirmed: Boolean = false,
    @SerialName("document_id") val documentId: String? = null,
)

@Serializable
data class StudentEssayUploadReceiptV1Dto(
    @SerialName("intent_id") val intentId: String,
    @SerialName("storage_path") val storagePath: String,
    val confirmed: Boolean = false,
    @SerialName("document_id") val documentId: String? = null,
    @SerialName("document_linked") val documentLinked: Boolean = false,
    @SerialName("server_now") val serverNow: String? = null,
)

@Serializable
data class StudentOnlineAssessmentQuestionPageManifestV1Dto(
    @SerialName("group_id") val groupId: String = "",
    val status: String = "MANIFEST_INCOMPLETE",
    @SerialName("manifest_complete") val manifestComplete: Boolean = false,
    @SerialName("expected_page_count") val expectedPageCount: Int = 0,
    @SerialName("uploaded_page_count") val uploadedPageCount: Int = 0,
    @SerialName("missing_page_orders") val missingPageOrders: List<Int> = emptyList(),
    val replayed: Boolean = false,
) {
    /** A successful RPC response is not sufficient: the server must confirm every expected page. */
    fun isCompleteFor(expectedCount: Int): Boolean =
        expectedCount in 1..30 &&
            manifestComplete &&
            expectedPageCount == expectedCount &&
            uploadedPageCount == expectedCount &&
            missingPageOrders.isEmpty()
}


@Serializable
data class StudentOnlineAssessmentAttemptLifecycleStateV1Dto(
    @SerialName("attempt_id") val attemptId: String,
    val status: String = "IN_PROGRESS",
    @SerialName("explicit_exit_count") val explicitExitCount: Int = 0,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("server_now") val serverNow: String? = null,
    @SerialName("deadline_expired") val deadlineExpired: Boolean = false,
    @SerialName("closed_at") val closedAt: String? = null,
    @SerialName("close_reason") val closeReason: String? = null,
    @SerialName("can_return") val canReturn: Boolean = false,
    @SerialName("return_recorded") val returnRecorded: Boolean = false,
)

internal fun StudentOnlineAssessmentAttemptLifecycleStateV1Dto.toDomain() =
    OnlineAssessmentAttemptLifecycleStateV1(
        attemptId = attemptId,
        status = status,
        explicitExitCount = explicitExitCount.coerceIn(0, 2),
        startedAt = startedAt,
        expiresAt = expiresAt,
        serverNowAt = serverNow,
        deadlineExpired = deadlineExpired,
        closedAt = closedAt,
        closeReason = closeReason,
        canReturn = canReturn,
        returnRecorded = returnRecorded,
    )

@Serializable
data class StudentOnlineAssessmentQuestionProcessingStatusV1Dto(
    @SerialName("question_id") val questionId: String,
    @SerialName("question_number") val questionNumber: Int = 0,
    val status: String = "WAITING_FOR_PAGES",
    @SerialName("expected_page_count") val expectedPageCount: Int = 0,
    @SerialName("expected_page_orders") val expectedPageOrders: List<Int> = emptyList(),
    @SerialName("uploaded_page_count") val uploadedPageCount: Int = 0,
    @SerialName("page_orders") val pageOrders: List<Int> = emptyList(),
    @SerialName("needs_teacher_review") val needsTeacherReview: Boolean = true,
    @SerialName("handwriting_status") val handwritingStatus: String = "WAITING",
    @SerialName("ocr_status") val ocrStatus: String = "PENDING_OCR",
    @SerialName("htr_status") val htrStatus: String = "PENDING",
    @SerialName("updated_at") val updatedAt: String? = null,
) {
    fun toDomain(): StudentQuestionProcessingStatusV1 = StudentQuestionProcessingStatusV1(
        questionId = questionId,
        questionNumber = questionNumber.coerceIn(0, 1000),
        status = status,
        expectedPageCount = expectedPageCount.coerceIn(0, 30),
        expectedPageOrders = expectedPageOrders.filter { it in 1..30 }.sorted(),
        uploadedPageCount = uploadedPageCount.coerceIn(0, 30),
        pageOrders = pageOrders.filter { it in 1..30 }.sorted(),
        needsTeacherReview = needsTeacherReview,
        handwritingStatus = handwritingStatus.trim().uppercase().take(40).ifBlank { "WAITING" },
        ocrStatus = ocrStatus.trim().uppercase().take(40).ifBlank { "PENDING_OCR" },
        htrStatus = htrStatus.trim().uppercase().take(40).ifBlank { "PENDING" },
        updatedAt = updatedAt,
    )
}

@Serializable
data class StudentOnlineAssessmentAttemptResultV2Dto(
    @SerialName("attempt_id") val attemptId: String,
    val status: String = "PENDING_REVIEW",
    @SerialName("submitted_at") val submittedAt: String? = null,
    @SerialName("provisional_score") val provisionalScore: Double? = null,
    @SerialName("mcq_auto_score") val mcqAutoScore: Double? = null,
    @SerialName("final_score") val finalScore: Double? = null,
    @SerialName("max_score") val maxScore: Double = 0.0,
    @SerialName("approved_at") val approvedAt: String? = null,
    @SerialName("grading_status") val gradingStatus: String = "PENDING",
    @SerialName("mcq_key_valid") val mcqKeyValid: Boolean? = null,
    @SerialName("mcq_correct_count") val mcqCorrectCount: Int? = null,
    @SerialName("mcq_incorrect_count") val mcqIncorrectCount: Int? = null,
    @SerialName("mcq_unanswered_count") val mcqUnansweredCount: Int? = null,
    @SerialName("unanswered_count") val unansweredCount: Int? = null,
    @SerialName("pending_manual_count") val pendingManualCount: Int = 0,
    @SerialName("graded_max_score") val gradedMaxScore: Double? = null,
)

internal fun OnlineQuestionV2Dto.toDomain(): OnlineQuestionV2 = OnlineQuestionV2(
    questionId = questionId,
    questionNumber = questionNumber,
    questionType = OnlineQuestionType.fromRaw(questionType),
    prompt = prompt,
    maxScore = maxScore,
    isRequired = isRequired,
    options = options.mapIndexed { idx, opt ->
        OnlineQuestionOptionV2(
            optionId = opt.optionId.ifBlank { "opt_${questionId}_$idx" },
            optionText = opt.optionText,
        )
    },
    diagramData = diagramData,
    media = media.map { m ->
        OnlineQuestionMediaV2(
            mediaId = m.mediaId,
            urlOrPath = m.url ?: m.storagePath,
            mimeType = m.mimeType,
            caption = m.caption,
        )
    },
)

/**
 * Defensively maps V2 DTO to domain:
 * - Excludes drafts via [toDomainOrNull].
 * - Clamps `maxAttempts` to `1..2`.
 * - Gates `finalScore` strictly on `APPROVED` status.
 */
internal fun StudentOnlineAssessmentV2Dto.toDomainOrNull(): OnlineAssessmentV2? {
    if (publicationStatus.trim().equals("DRAFT", ignoreCase = true)) return null
    val isApproved = lastAttemptStatus.equals("APPROVED", ignoreCase = true)
    return OnlineAssessmentV2(
        targetId = targetId.ifBlank { assessmentId },
        assessmentId = assessmentId,
        activityType = OnlineAssessmentActivityType.fromRaw(activityType),
        teacherId = teacherId,
        teacherName = teacherName.orEmpty(),
        subject = subject,
        gradeId = gradeId,
        title = title,
        instructions = instructions.orEmpty(),
        startsAt = startsAt,
        endsAt = endsAt,
        timeLimitMinutes = timeLimitMinutes,
        maxScore = maxScore,
        maxAttempts = maxAttempts.coerceIn(1, OnlineAssessmentV2.MAX_ALLOWED_ATTEMPTS),
        publicationStatus = publicationStatus.ifBlank { "PUBLISHED" },
        retakesAllowed = retakesAllowed,
        retakeStartsAt = retakeStartsAt,
        retakeEndsAt = retakeEndsAt,
        attemptsCount = attemptsCount,
        attemptSequence = attemptSequence,
        lastAttemptId = lastAttemptId,
        lastAttemptStatus = lastAttemptStatus,
        lastSubmittedAt = lastSubmittedAt,
        provisionalScore = provisionalScore ?: mcqAutoScore,
        finalScore = if (isApproved) finalScore else null,
        serverNowAt = serverNow,
        questions = questions.map { it.toDomain() }.sortedBy { it.questionNumber },
        isLegacyV1 = false,
    )
}

internal fun StartOnlineAssessmentV2Dto.toDomain(
    fallbackTargetId: String,
    fallbackAssessmentId: String,
): OnlineAssessmentAttemptSnapshotV2 = OnlineAssessmentAttemptSnapshotV2(
    attemptId = attemptId,
    assessmentId = assessmentId ?: fallbackAssessmentId,
    targetId = targetId ?: fallbackTargetId,
    attemptNumber = attemptNumber.coerceIn(1, OnlineAssessmentV2.MAX_ALLOWED_ATTEMPTS),
    attemptStatus = attemptStatus ?: "IN_PROGRESS",
    startedAt = startedAt,
    expiresAt = expiresAt,
    serverNowAt = serverNow,
    questions = questions.map { it.toDomain() }.sortedBy { it.questionNumber },
)

internal fun StudentOnlineAssessmentAttemptResultV2Dto.toDomain(): OnlineAssessmentAttemptResultV2 {
    val approved = status.trim().equals("APPROVED", ignoreCase = true)
    return OnlineAssessmentAttemptResultV2(
        attemptId = attemptId,
        status = status,
        submittedAt = submittedAt,
        provisionalMcqScore = if (mcqKeyValid == false) null else provisionalScore ?: mcqAutoScore,
        finalApprovedScore = if (approved) finalScore else null,
        maxScore = maxScore,
        approvedAt = approvedAt,
        gradingStatus = gradingStatus,
        mcqKeyValid = mcqKeyValid,
        mcqCorrectCount = if (mcqKeyValid == false) null else mcqCorrectCount,
        mcqIncorrectCount = if (mcqKeyValid == false) null else mcqIncorrectCount,
        mcqUnansweredCount = if (mcqKeyValid == false) null else mcqUnansweredCount,
        unansweredCount = unansweredCount,
        pendingManualCount = pendingManualCount,
        gradedMaxScore = if (mcqKeyValid == false) null else gradedMaxScore,
    )
}

/**
 * Parent-facing DTO for `get_parent_online_assessment_results`.
 *
 * Security invariant: `provisional_score`, `mcq_auto_score`, and any non-approved metadata are
 * INTENTIONALLY omitted — structurally discarded when decoded with `ignoreUnknownKeys = true`.
 * Production has NO `show_preliminary_to_parent` column.
 */
@Serializable
data class ParentOnlineAssessmentResultDto(
    @SerialName("attempt_id") val attemptId: String = "",
    @SerialName("target_id") val targetId: String = "",
    @SerialName("assessment_id") val assessmentId: String = "",
    @SerialName("family_student_id") val familyStudentId: String = "",
    @SerialName("teacher_id") val teacherId: String = "",
    @SerialName("teacher_name") val teacherName: String? = null,
    val subject: String = "",
    val title: String = "",
    @SerialName("final_score") val finalScore: Double? = null,
    @SerialName("max_score") val maxScore: Double = 0.0,
    @SerialName("approved_at") val approvedAt: String? = null,
    val status: String = "",
)

/**
 * Defensively gates parent results strictly to `APPROVED` / `FINAL` with non-blank `approved_at`
 * and non-null `final_score` scoped to [expectedStudentId].
 */
internal fun ParentOnlineAssessmentResultDto.toApprovedDomainOrNull(
    expectedStudentId: String,
): com.example.domain.model.ParentOnlineAssessmentResult? {
    val normalizedStatus = status.trim().uppercase()
    if (normalizedStatus !in setOf("APPROVED", "FINAL")) return null
    val approvedTimestamp = approvedAt?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val score = finalScore ?: return null
    if (attemptId.isBlank()) return null
    if (familyStudentId.isNotBlank() && expectedStudentId.isNotBlank() && familyStudentId != expectedStudentId) {
        return null
    }
    return com.example.domain.model.ParentOnlineAssessmentResult(
        attemptId = attemptId,
        targetId = targetId,
        assessmentId = assessmentId,
        studentId = familyStudentId.ifBlank { expectedStudentId },
        teacherId = teacherId,
        teacherName = teacherName.orEmpty(),
        subject = subject,
        title = title.ifBlank { "امتحان أونلاين" },
        finalScore = score,
        maxScore = maxScore,
        approvedAt = approvedTimestamp,
        status = if (normalizedStatus == "FINAL") {
            com.example.domain.model.OnlineAssessmentResultState.FINAL
        } else {
            com.example.domain.model.OnlineAssessmentResultState.APPROVED
        },
    )
}

