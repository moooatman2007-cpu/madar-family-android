package com.example.data

import android.util.Base64
import com.example.domain.model.MessageAttachment
import io.github.jan.supabase.auth.auth
import java.util.UUID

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
        }

        val accountId = SupabaseClientProvider.client.auth.currentUserOrNull()?.id
            ?: error("An authenticated account is required to queue an offline action.")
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
            fileName = attachment?.fileName,
            mimeType = attachment?.mimeType,
            fileContentBase64 = attachment?.let {
                Base64.encodeToString(it.content, Base64.NO_WRAP)
            },
        )
        MadarOfflineCache.enqueueMutation(payload)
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

    private fun isUuid(value: String?): Boolean =
        !value.isNullOrBlank() && runCatching { UUID.fromString(value) }.isSuccess
}
