package com.example.data

import android.util.Base64
import com.example.domain.model.MessageAttachment
import io.github.jan.supabase.auth.auth
import java.util.UUID
import java.security.MessageDigest

/**
 * Durable client outbox for idempotent, user-owned writes.
 *
 * Payloads (including message text and attachment bytes) are encrypted before Room storage.
 * The authenticated Supabase user and role are captured at enqueue time and rechecked by the
 * worker before dispatch. Server-side RPC/RLS checks remain authoritative.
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
            ),
        ) { "Unsupported offline operation." }

        when (operationType) {
            OP_MARK_NOTIFICATION_READ -> {
                require(!notificationId.isNullOrBlank())
                if (role == "STUDENT") require(!boundStudentId.isNullOrBlank())
            }
            OP_UPDATE_NOTIFICATION_PREFERENCES -> {
                require(role == "PARENT")
                require(preferenceAttendanceEnabled != null)
                require(preferenceHomeworkEnabled != null)
                require(preferenceExamsEnabled != null)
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

    private val ONLINE_ASSESSMENT_ALLOWED_TYPES = setOf(
        "application/pdf", "image/jpeg", "image/png", "image/webp",
    )
    private const val ONLINE_ASSESSMENT_MAX_TOTAL_BYTES = 50L * 1024L * 1024L

    private fun isUuid(value: String?): Boolean =
        !value.isNullOrBlank() && runCatching { UUID.fromString(value) }.isSuccess
}
