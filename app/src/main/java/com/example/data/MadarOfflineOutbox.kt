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
        threadId: String? = null,
        body: String? = null,
        homeworkId: String? = null,
        attachment: MessageAttachment? = null,
    ): String {
        require(runCatching { UUID.fromString(id) }.isSuccess) { "Invalid offline mutation id." }
        require(role == "PARENT" || role == "STUDENT") { "Unsupported offline account role." }
        require(
            operationType in setOf(
                OP_MARK_NOTIFICATION_READ,
                OP_SEND_FAMILY_MESSAGE,
                OP_SUBMIT_STUDENT_HOMEWORK,
            ),
        ) { "Unsupported offline operation." }

        when (operationType) {
            OP_MARK_NOTIFICATION_READ -> {
                require(!notificationId.isNullOrBlank())
                if (role == "STUDENT") require(!boundStudentId.isNullOrBlank())
            }
            OP_SEND_FAMILY_MESSAGE -> {
                require(!threadId.isNullOrBlank() && !body.isNullOrBlank())
                require(role == "PARENT" || (!boundStudentId.isNullOrBlank() && role == "STUDENT"))
            }
            OP_SUBMIT_STUDENT_HOMEWORK -> {
                require(role == "STUDENT" && !boundStudentId.isNullOrBlank())
                require(!homeworkId.isNullOrBlank() && attachment?.isAllowedForHomework() == true)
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
            threadId = threadId,
            body = body?.trim(),
            homeworkId = homeworkId,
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
    const val OP_SEND_FAMILY_MESSAGE = "SEND_FAMILY_MESSAGE"
    const val OP_SUBMIT_STUDENT_HOMEWORK = "SUBMIT_STUDENT_HOMEWORK"
}
