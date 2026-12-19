package com.example.data.repository

import com.example.data.MadarNetworkMonitor
import com.example.data.MadarOfflineCache
import com.example.data.MadarOfflineOutbox
import com.example.data.SupabaseClientProvider
import com.example.data.cachedRemoteSnapshot
import com.example.domain.model.AccountRole
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID

@Serializable
data class StudentChatGroupDto(
    @SerialName("group_id") val groupId: String,
    val name: String,
    val description: String? = null,
    @SerialName("teacher_id") val teacherId: String,
    @SerialName("posting_policy") val postingPolicy: String,
    @SerialName("member_count") val memberCount: Long = 0,
    @SerialName("last_message_preview") val lastMessagePreview: String? = null,
    @SerialName("last_message_at") val lastMessageAt: String? = null,
    @SerialName("last_read_at") val lastReadAt: String? = null,
)

@Serializable
data class StudentChatGroupMessageDto(
    @SerialName("message_id") val messageId: String,
    @SerialName("group_id") val groupId: String,
    @SerialName("sender_user_id") val senderUserId: String,
    @SerialName("sender_role") val senderRole: String,
    @SerialName("sender_student_id") val senderStudentId: String? = null,
    @SerialName("sender_name") val senderName: String,
    val body: String,
    @SerialName("message_type") val messageType: String = "text",
    @SerialName("created_at") val createdAt: String,
    val isPendingSync: Boolean = false,
)

class StudentChatGroupsRepository {
    private val client get() = SupabaseClientProvider.client

    private suspend fun requireStudentSession(): com.example.domain.model.VerifiedAccountSession {
        val user = client.auth.currentUserOrNull()
            ?: error("يجب تسجيل الدخول بحساب الطالب أولاً.")
        if (!SupabaseClientProvider.isConfigured || user.id.isBlank()) {
            error("خدمة مجموعات الطلاب غير متاحة حاليًا.")
        }
        val session = SupabaseAuthRepository().restoreVerifiedSession()
            ?: error("تعذر استعادة جلسة الطالب المحفوظة على الجهاز.")
        check(session.userId == user.id && session.role == AccountRole.STUDENT && !session.boundStudentId.isNullOrBlank()) {
            "مجموعات الدردشة متاحة لحساب الطالب المرتبط فقط."
        }
        return session
    }

    suspend fun getGroups(): List<StudentChatGroupDto> {
        val session = requireStudentSession()
        return cachedRemoteSnapshot(
            role = "STUDENT",
            cacheKey = "student_chat_groups:${session.boundStudentId}",
        ) {
            client.postgrest.rpc("get_student_chat_groups").decodeList<StudentChatGroupDto>()
        }.value
    }

    suspend fun getMessages(groupId: String): List<StudentChatGroupMessageDto> {
        UUID.fromString(groupId)
        val session = requireStudentSession()
        val knownGroups = getGroups()
        check(knownGroups.any { it.groupId == groupId }) {
            "المجموعة غير موجودة ضمن مجموعات حسابك المحفوظة."
        }
        val snapshot = cachedRemoteSnapshot(
            role = "STUDENT",
            cacheKey = "student_chat_group_messages:${session.boundStudentId}:$groupId",
        ) {
            client.postgrest.rpc(
                function = "get_teacher_chat_group_messages",
                parameters = buildJsonObject {
                    put("p_group_id", groupId)
                    put("p_limit", 100)
                    put("p_before", null as String?)
                },
            ).decodeList<StudentChatGroupMessageDto>().reversed()
        }
        val pending = MadarOfflineCache.pendingMutations(session.userId, "STUDENT")
        return com.example.data.overlayPendingStudentChatGroupMessages(
            serverMessages = snapshot.value,
            pendingMutations = pending,
            boundStudentId = session.boundStudentId.orEmpty(),
            groupId = groupId,
            senderUserId = session.userId,
        )
    }

    suspend fun sendMessage(groupId: String, body: String): String {
        val session = requireStudentSession()
        UUID.fromString(groupId)
        val cleanBody = body.trim()
        require(cleanBody.isNotEmpty()) { "اكتب رسالتك أولاً." }
        require(cleanBody.length <= 4000) { "الرسالة أطول من الحد المسموح." }
        val group = getGroups().firstOrNull { it.groupId == groupId }
            ?: error("المجموعة غير موجودة ضمن مجموعات حسابك.")
        check(group.postingPolicy != "TEACHER_ONLY") {
            "هذه المجموعة مخصصة لإعلانات المدرس فقط."
        }

        // The same id is sent to the server and stored locally. If the server committed
        // the message but the response was lost, replay returns the original message id.
        val requestId = UUID.randomUUID().toString()
        if (MadarNetworkMonitor.isOnline.value == false) {
            MadarOfflineOutbox.enqueue(
                id = requestId,
                role = "STUDENT",
                operationType = MadarOfflineOutbox.OP_SEND_STUDENT_CHAT_GROUP_MESSAGE,
                boundStudentId = session.boundStudentId,
                chatGroupId = groupId,
                body = cleanBody,
            )
            return requestId
        }
        return try {
            client.postgrest.rpc(
                function = "send_teacher_chat_group_message",
                parameters = buildJsonObject {
                    put("p_group_id", groupId)
                    put("p_body", cleanBody)
                    put("p_client_request_id", requestId)
                    put("p_message_type", "text")
                },
            ).decodeAs<String>()
        } catch (error: Throwable) {
            if (error is kotlinx.coroutines.CancellationException) throw error
            if (!MadarOfflineCache.isConnectivityFailure(error)) throw error
            MadarOfflineOutbox.enqueue(
                id = requestId,
                role = "STUDENT",
                operationType = MadarOfflineOutbox.OP_SEND_STUDENT_CHAT_GROUP_MESSAGE,
                boundStudentId = session.boundStudentId,
                chatGroupId = groupId,
                body = cleanBody,
            )
            requestId
        }
    }

    suspend fun markRead(groupId: String) {
        UUID.fromString(groupId)
        val session = requireStudentSession()
        if (MadarNetworkMonitor.isOnline.value == false) {
            MadarOfflineOutbox.enqueue(
                id = UUID.randomUUID().toString(),
                role = "STUDENT",
                operationType = MadarOfflineOutbox.OP_MARK_STUDENT_CHAT_GROUP_READ,
                boundStudentId = session.boundStudentId,
                chatGroupId = groupId,
            )
            return
        }
        try {
            client.postgrest.rpc(
                function = "mark_teacher_chat_group_read",
                parameters = buildJsonObject { put("p_group_id", groupId) },
            )
        } catch (error: Throwable) {
            if (error is kotlinx.coroutines.CancellationException) throw error
            if (!MadarOfflineCache.isConnectivityFailure(error)) throw error
            MadarOfflineOutbox.enqueue(
                id = UUID.randomUUID().toString(),
                role = "STUDENT",
                operationType = MadarOfflineOutbox.OP_MARK_STUDENT_CHAT_GROUP_READ,
                boundStudentId = session.boundStudentId,
                chatGroupId = groupId,
            )
        }
    }
}
