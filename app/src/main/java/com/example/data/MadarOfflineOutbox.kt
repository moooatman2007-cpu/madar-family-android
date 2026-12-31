package com.example.data

import android.util.Base64
import com.example.domain.model.MessageAttachment
import com.example.domain.model.OnlineAssessmentV2
import io.github.jan.supabase.auth.auth
import java.security.MessageDigest
import java.util.UUID

/**
 * Durable client outbox for idempotent, user-owned writes.
 *
 * Payloads (including message text, attachment bytes, and V2 exam answers/metadata) are encrypted
 * via Android Keystore AES-256-GCM before Room storage. The authenticated Supabase user and role
 * are captured at enqueue time and rechecked by the worker before dispatch. Server-side RPC/RLS
 * checks remain authoritative.
 *
 * V2 Online Essay Exam operations (`OP_SAVE_ONLINE_ASSESSMENT_ANSWERS_V2` and
 * `OP_SUBMIT_ONLINE_ASSESSMENT_V2`) are strictly separate from V1
 * (`OP_SUBMIT_STUDENT_ONLINE_ASSESSMENT`) and are NEVER converted between versions.
 */
internal object MadarOfflineOutbox {

    suspend fun enqueue(
        id: String,
        role: String,
        operationType: String,
        boundStudentId: String? = null,
        notificationId: String? = null,
        preferenceAttendanceEnabled: Boolean? = null,
        preferenceHomeworkEnabled: Boolean? = null,
        preferenceExamsEnabled: Boolean? = null,
        preferenceRecitationsEnabled: Boolean? = true,
        preferenceAnnouncementsEnabled: Boolean? = null,
        preferencePaymentsEnabled: Boolean? = null,
        preferenceImportantAlertsEnabled: Boolean? = null,
        threadId: String? = null,
        body: String? = null,
        homeworkId: String? = null,
        attachment: MessageAttachment? = null,
        personalItemId: String? = null,
        personalItemType: String? = null,
        personalItemTitle: String? = null,
        personalItemDetails: String? = null,
        personalItemSubjectName: String? = null,
        personalItemDueAt: String? = null,
        personalItemRemindAt: String? = null,
        personalItemCompleted: Boolean? = null,
        chatGroupId: String? = null,
        onlineAssessmentTargetId: String? = null,
        onlineAssessmentAttemptId: String? = null,
        onlineAssessmentAttachments: List<MessageAttachment> = emptyList(),
        v2AssessmentId: String? = null,
        v2IdempotencyKey: String? = null,
        v2SubmitReason: String? = null,
        v2CurrentQuestionIndex: Int? = null,
        v2AnswersJson: String? = null,
        v2EssayPagesJson: String? = null,
    ): String {
        require(runCatching { UUID.fromString(id) }.isSuccess) { "Invalid offline mutation id." }
        require(role == "PARENT" || role == "STUDENT") { "Unsupported offline account role." }
        require(
            operationType in setOf(
                OP_MARK_NOTIFICATION_READ,
                OP_UPDATE_NOTIFICATION_PREFERENCES,
                OP_MARK_FAMILY_THREAD_READ,
                OP_MARK_STUDENT_CHAT_GROUP_READ,
                OP_SEND_FAMILY_MESSAGE,
                OP_SUBMIT_STUDENT_HOMEWORK,
                OP_SAVE_STUDENT_PERSONAL_ITEM,
                OP_SET_STUDENT_PERSONAL_ITEM_COMPLETED,
                OP_DELETE_STUDENT_PERSONAL_ITEM,
                OP_SEND_STUDENT_CHAT_GROUP_MESSAGE,
                OP_SUBMIT_STUDENT_ONLINE_ASSESSMENT,
                OP_SAVE_ONLINE_ASSESSMENT_ANSWERS_V2,
                OP_UPLOAD_ONLINE_ASSESSMENT_ESSAY_PAGE_V2,
                OP_SUBMIT_ONLINE_ASSESSMENT_V2,
            ),
        ) { "Unsupported offline operation." }

        when (operationType) {
            OP_MARK_NOTIFICATION_READ -> {
                require(!notificationId.isNullOrBlank())
                if (role == "STUDENT") require(!boundStudentId.isNullOrBlank())
            }
            OP_UPDATE_NOTIFICATION_PREFERENCES -> {
                require(role == "PARENT" || role == "STUDENT")
                if (role == "STUDENT") require(!boundStudentId.isNullOrBlank())
                require(preferenceAttendanceEnabled != null)
                require(preferenceHomeworkEnabled != null)
                require(preferenceExamsEnabled != null)
                require(preferenceRecitationsEnabled != null)
                require(preferenceAnnouncementsEnabled != null)
                require(preferencePaymentsEnabled != null)
                require(preferenceImportantAlertsEnabled != null)
            }
            OP_MARK_FAMILY_THREAD_READ -> {
                require(!threadId.isNullOrBlank())
                if (role == "STUDENT") require(!boundStudentId.isNullOrBlank())
            }
            OP_MARK_STUDENT_CHAT_GROUP_READ -> {
                require(role == "STUDENT" && !boundStudentId.isNullOrBlank())
                require(isUuid(chatGroupId))
            }
            OP_SEND_FAMILY_MESSAGE -> {
                require(!threadId.isNullOrBlank() && !body.isNullOrBlank())
                require(role == "PARENT" || (!boundStudentId.isNullOrBlank() && role == "STUDENT"))
            }
            OP_SUBMIT_STUDENT_HOMEWORK -> {
                require(role == "STUDENT" && !boundStudentId.isNullOrBlank())
                require(!homeworkId.isNullOrBlank() && attachment?.isAllowedForHomework() == true)
            }
            OP_SAVE_STUDENT_PERSONAL_ITEM -> {
                require(role == "STUDENT" && !boundStudentId.isNullOrBlank())
                require(isUuid(personalItemId) && !personalItemType.isNullOrBlank())
                require(!personalItemTitle.isNullOrBlank() && personalItemTitle.length <= 160)
                require(
                    personalItemType == "NOTE" ||
                        personalItemType == "TASK" ||
                        personalItemType == "REMINDER" ||
                        personalItemType == "FLASHCARD"
                )
                require(personalItemDetails == null || personalItemDetails.length <= 4000)
                require(personalItemSubjectName == null || personalItemSubjectName.length <= 100)
                require(personalItemRemindAt == null || personalItemDueAt != null)
            }
            OP_SET_STUDENT_PERSONAL_ITEM_COMPLETED,
            OP_DELETE_STUDENT_PERSONAL_ITEM -> {
                require(role == "STUDENT" && !boundStudentId.isNullOrBlank())
                require(isUuid(personalItemId))
            }
            OP_SEND_STUDENT_CHAT_GROUP_MESSAGE -> {
                require(role == "STUDENT" && !boundStudentId.isNullOrBlank())
                require(isUuid(chatGroupId))
                require(!body.isNullOrBlank() && body.trim().length <= 4000)
            }
            OP_SUBMIT_STUDENT_ONLINE_ASSESSMENT -> {
                require(role == "STUDENT" && isUuid(boundStudentId))
                require(isUuid(onlineAssessmentTargetId) && isUuid(onlineAssessmentAttemptId))
                require(onlineAssessmentAttachments.size in 1..20)
                require(onlineAssessmentAttachments.all {
                    it.mimeType.lowercase() in ONLINE_ASSESSMENT_ALLOWED_TYPES &&
                        it.byteSize in 1..MessageAttachment.MAX_BYTES &&
                        it.content.size == it.byteSize
                })
                require(onlineAssessmentAttachments.sumOf { it.byteSize.toLong() } <= ONLINE_ASSESSMENT_MAX_TOTAL_BYTES)
            }
            OP_SAVE_ONLINE_ASSESSMENT_ANSWERS_V2 -> {
                require(role == "STUDENT" && !boundStudentId.isNullOrBlank())
                require(isUuid(onlineAssessmentAttemptId))
                require(!v2AnswersJson.isNullOrBlank())
                val answers = ExamV2PhotoStorageBridge.decodeJson<List<ExamV2PhotoStorageBridge.OutboxAnswerV2>>(v2AnswersJson)
                validateOutboxAnswersV2(answers)
            }
            OP_UPLOAD_ONLINE_ASSESSMENT_ESSAY_PAGE_V2 -> {
                require(role == "STUDENT" && !boundStudentId.isNullOrBlank())
                require(isUuid(onlineAssessmentTargetId) && isUuid(onlineAssessmentAttemptId))
                val pages = ExamV2PhotoStorageBridge.decodeJson<List<ExamV2PhotoStorageBridge.OutboxEssayPageV2>>(
                    v2EssayPagesJson ?: error("Missing V2 essay page upload payload."),
                )
                validateOutboxEssayPageUploadV2(pages)
            }
            OP_SUBMIT_ONLINE_ASSESSMENT_V2 -> {
                require(role == "STUDENT" && !boundStudentId.isNullOrBlank())
                require(isUuid(onlineAssessmentTargetId) && isUuid(onlineAssessmentAttemptId))
                require(isUuid(v2IdempotencyKey))
                require(v2SubmitReason == "MANUAL" || v2SubmitReason == "AUTO_TIMEOUT")
                require(!v2AnswersJson.isNullOrBlank())
                val answers = ExamV2PhotoStorageBridge.decodeJson<List<ExamV2PhotoStorageBridge.OutboxAnswerV2>>(v2AnswersJson)
                validateOutboxAnswersV2(answers)
                if (!v2EssayPagesJson.isNullOrBlank()) {
                    val pages = ExamV2PhotoStorageBridge.decodeJson<List<ExamV2PhotoStorageBridge.OutboxEssayPageV2>>(v2EssayPagesJson)
                    validateOutboxEssayPagesV2(pages)
                }
            }
        }

        val accountId = SupabaseClientProvider.client.auth.currentUserOrNull()?.id
            ?: error("An authenticated account is required to queue an offline action.")
        val queuedAssessmentDocuments = if (operationType == OP_SUBMIT_STUDENT_ONLINE_ASSESSMENT) {
            try {
                onlineAssessmentAttachments.mapIndexed { index, attachment ->
                    val bytes = attachment.content
                    MadarOfflineCache.persistPendingAssessmentDocument(id, index + 1, bytes)
                    OfflineAssessmentDocument(
                        fileName = attachment.fileName.take(255),
                        mimeType = attachment.mimeType.lowercase(),
                        byteSize = attachment.byteSize,
                        sha256 = MessageDigest.getInstance("SHA-256")
                            .digest(bytes)
                            .joinToString("") { byte -> "%02x".format(byte) },
                    )
                }
            } catch (error: Throwable) {
                MadarOfflineCache.deletePendingAssessmentDocuments(id)
                throw error
            }
        } else {
            emptyList()
        }
        val payload = OfflineMutationPayload(
            id = id,
            accountId = accountId,
            role = role,
            operationType = operationType,
            createdAtMillis = System.currentTimeMillis(),
            boundStudentId = boundStudentId,
            notificationId = notificationId,
            preferenceAttendanceEnabled = preferenceAttendanceEnabled,
            preferenceHomeworkEnabled = preferenceHomeworkEnabled,
            preferenceExamsEnabled = preferenceExamsEnabled,
            preferenceRecitationsEnabled = preferenceRecitationsEnabled
                ?: error("Missing recitation notification preference."),
            preferenceAnnouncementsEnabled = preferenceAnnouncementsEnabled,
            preferencePaymentsEnabled = preferencePaymentsEnabled,
            preferenceImportantAlertsEnabled = preferenceImportantAlertsEnabled,
            threadId = threadId,
            body = body?.trim(),
            homeworkId = homeworkId,
            personalItemId = personalItemId,
            personalItemType = personalItemType,
            personalItemTitle = personalItemTitle?.trim(),
            personalItemDetails = personalItemDetails?.trim()?.takeIf { it.isNotEmpty() },
            personalItemSubjectName = personalItemSubjectName?.trim()?.takeIf { it.isNotEmpty() },
            personalItemDueAt = personalItemDueAt,
            personalItemRemindAt = personalItemRemindAt,
            personalItemCompleted = personalItemCompleted,
            chatGroupId = chatGroupId,
            onlineAssessmentTargetId = onlineAssessmentTargetId,
            onlineAssessmentAttemptId = onlineAssessmentAttemptId,
            onlineAssessmentDocuments = queuedAssessmentDocuments,
            v2AssessmentId = v2AssessmentId,
            v2IdempotencyKey = v2IdempotencyKey,
            v2SubmitReason = v2SubmitReason,
            v2CurrentQuestionIndex = v2CurrentQuestionIndex,
            v2AnswersJson = v2AnswersJson,
            v2EssayPagesJson = v2EssayPagesJson,
            fileName = attachment?.fileName,
            mimeType = attachment?.mimeType,
            fileContentBase64 = attachment?.let {
                Base64.encodeToString(it.content, Base64.NO_WRAP)
            },
        )
        try {
            MadarOfflineCache.enqueueMutation(payload)
        } catch (error: Throwable) {
            if (operationType == OP_SUBMIT_STUDENT_ONLINE_ASSESSMENT) {
                MadarOfflineCache.deletePendingAssessmentDocuments(id)
            }
            throw error
        }
        return id
    }

    /**
     * Queues one encrypted essay page independently of submission. The deterministic mutation ID
     * prevents duplicate WorkManager requests for the same student/attempt/page.
     */
    suspend fun enqueueEssayPageUploadV2(
        studentId: String,
        targetId: String,
        attemptId: String,
        page: com.example.domain.model.EssayAnswerPage,
    ): String {
        require(studentId.isNotBlank() && targetId.isNotBlank() && attemptId.isNotBlank())
        require(page.pageId.isNotBlank() && page.questionId.isNotBlank() && page.localPath.isNotBlank())
        val queuedPage = ExamV2PhotoStorageBridge.OutboxEssayPageV2(
            pageId = page.pageId,
            questionId = page.questionId,
            localPath = page.localPath,
            pageOrder = page.pageOrder,
            mimeType = "image/jpeg",
            byteSize = page.byteSize,
            sha256 = page.sha256,
            originalFileName = page.originalFileName,
            storagePath = page.uploadedStoragePath.orEmpty(),
            isUploaded = page.isUploaded,
            uploadConfirmed = page.uploadConfirmed,
        )
        return enqueue(
            id = essayPageUploadMutationId(studentId, attemptId, page.pageId),
            role = "STUDENT",
            operationType = OP_UPLOAD_ONLINE_ASSESSMENT_ESSAY_PAGE_V2,
            boundStudentId = studentId,
            onlineAssessmentTargetId = targetId,
            onlineAssessmentAttemptId = attemptId,
            v2EssayPagesJson = ExamV2PhotoStorageBridge.encodeJson(listOf(queuedPage)),
        )
    }

    internal fun essayPageUploadMutationId(studentId: String, attemptId: String, pageId: String): String {
        require(studentId.isNotBlank() && attemptId.isNotBlank() && pageId.isNotBlank())
        return UUID.nameUUIDFromBytes(
            "v2_essay_page_upload:$studentId:$attemptId:$pageId".toByteArray(),
        ).toString()
    }

    internal fun validateOutboxEssayPageUploadV2(
        pages: List<ExamV2PhotoStorageBridge.OutboxEssayPageV2>,
    ) {
        validateOutboxEssayPagesV2(pages)
        require(pages.size == 1) { "V2_ESSAY_PAGE_UPLOAD_REQUIRES_ONE_PAGE" }
        require(pages.single().pageId.isNotBlank() && pages.single().questionId.isNotBlank()) {
            "V2_ESSAY_PAGE_IDENTITY_MISSING"
        }
        require(pages.single().localPath.isNotBlank()) { "V2_ESSAY_PAGE_LOCAL_PATH_MISSING" }
    }

    internal fun validateOutboxAnswersV2(answers: List<ExamV2PhotoStorageBridge.OutboxAnswerV2>) {
        answers.forEach { a ->
            require(a.questionId.isNotBlank()) { "V2_MISSING_QUESTION_ID" }
            require(a.shortAnswerText.length <= OnlineAssessmentV2.MAX_SHORT_ANSWER_LENGTH) {
                "V2_TEXT_TOO_LONG"
            }
            require(a.selectedOptionId.isNullOrBlank() || a.shortAnswerText.isBlank()) {
                "V2_MUTUAL_EXCLUSION_VIOLATION"
            }
        }
    }

    internal fun validateOutboxEssayPagesV2(pages: List<ExamV2PhotoStorageBridge.OutboxEssayPageV2>) {
        require(pages.size <= OnlineAssessmentV2.MAX_ESSAY_PAGES_PER_SUBMISSION) {
            "V2_TOO_MANY_ESSAY_PAGES"
        }
        require(pages.sumOf { it.byteSize } <= OnlineAssessmentV2.MAX_ESSAY_TOTAL_BYTES) {
            "V2_ESSAY_TOTAL_BYTES_EXCEEDED"
        }
        pages.groupBy { it.questionId }.forEach { (_, qPages) ->
            require(qPages.size <= OnlineAssessmentV2.MAX_ESSAY_PAGES_PER_QUESTION) {
                "V2_TOO_MANY_PAGES_PER_QUESTION"
            }
            val orders = qPages.map { it.pageOrder }
            require(orders.size == orders.toSet().size) { "V2_DUPLICATE_PAGE_ORDER" }
            qPages.forEach { p ->
                require(p.pageOrder in 1..OnlineAssessmentV2.MAX_ESSAY_PAGES_PER_QUESTION) {
                    "V2_INVALID_PAGE_ORDER"
                }
                require(p.mimeType.lowercase() == "image/jpeg") { "V2_INVALID_MIME_TYPE" }
                require(p.byteSize in 1L..OnlineAssessmentV2.MAX_ESSAY_PAGE_BYTES) {
                    "V2_INVALID_PAGE_SIZE"
                }
                if (p.sha256.isNotBlank()) {
                    require(p.sha256.matches(Regex("^[0-9a-fA-F]{64}$"))) {
                        "V2_INVALID_SHA256"
                    }
                }
            }
        }
    }

    const val OP_MARK_NOTIFICATION_READ = "MARK_NOTIFICATION_READ"
    const val OP_UPDATE_NOTIFICATION_PREFERENCES = "UPDATE_NOTIFICATION_PREFERENCES"
    const val OP_MARK_FAMILY_THREAD_READ = "MARK_FAMILY_THREAD_READ"
    const val OP_MARK_STUDENT_CHAT_GROUP_READ = "MARK_STUDENT_CHAT_GROUP_READ"
    const val OP_SEND_FAMILY_MESSAGE = "SEND_FAMILY_MESSAGE"
    const val OP_SUBMIT_STUDENT_HOMEWORK = "SUBMIT_STUDENT_HOMEWORK"
    const val OP_SAVE_STUDENT_PERSONAL_ITEM = "SAVE_STUDENT_PERSONAL_ITEM"
    const val OP_SET_STUDENT_PERSONAL_ITEM_COMPLETED = "SET_STUDENT_PERSONAL_ITEM_COMPLETED"
    const val OP_DELETE_STUDENT_PERSONAL_ITEM = "DELETE_STUDENT_PERSONAL_ITEM"
    const val OP_SEND_STUDENT_CHAT_GROUP_MESSAGE = "SEND_STUDENT_CHAT_GROUP_MESSAGE"
    const val OP_SUBMIT_STUDENT_ONLINE_ASSESSMENT = "SUBMIT_STUDENT_ONLINE_ASSESSMENT"
    const val OP_SAVE_ONLINE_ASSESSMENT_ANSWERS_V2 = "SAVE_ONLINE_ASSESSMENT_ANSWERS_V2"
    const val OP_UPLOAD_ONLINE_ASSESSMENT_ESSAY_PAGE_V2 = "UPLOAD_ONLINE_ASSESSMENT_ESSAY_PAGE_V2"
    const val OP_SUBMIT_ONLINE_ASSESSMENT_V2 = "SUBMIT_ONLINE_ASSESSMENT_V2"

    private val ONLINE_ASSESSMENT_ALLOWED_TYPES = setOf(
        "application/pdf", "image/jpeg", "image/png", "image/webp",
    )
    private const val ONLINE_ASSESSMENT_MAX_TOTAL_BYTES = 50L * 1024L * 1024L

    private fun isUuid(value: String?): Boolean =
        !value.isNullOrBlank() && runCatching { UUID.fromString(value) }.isSuccess
}
