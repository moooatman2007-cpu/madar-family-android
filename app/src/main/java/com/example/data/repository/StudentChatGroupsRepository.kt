package com.example.data.repository

import com.example.data.SupabaseClientProvider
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
)

class StudentChatGroupsRepository {
    private val client get() = SupabaseClientProvider.client

    private suspend fun requireStudentSession() {
        val user = client.auth.currentUserOrNull()
            ?: error("يجب تسجيل الدخول بحساب الطالب أولاً.")
        if (!SupabaseClientProvider.isConfigured || user.id.isBlank()) {
            error("خدمة مجموعات الطلاب غير متاحة حاليًا.")
        }
    }

    suspend fun getGroups(): List<StudentChatGroupDto> {
        requireStudentSession()
        return client.postgrest.rpc("get_student_chat_groups").decodeList()
    }

    suspend fun getMessages(groupId: String): List<StudentChatGroupMessageDto> {
        requireStudentSession()
        UUID.fromString(groupId)
        return client.postgrest.rpc(
            function = "get_teacher_chat_group_messages",
            parameters = buildJsonObject {
                put("p_group_id", groupId)
                put("p_limit", 100)
                put("p_before", null as String?)
            },
        ).decodeList<StudentChatGroupMessageDto>().reversed()
    }

    suspend fun sendMessage(groupId: String, body: String): String {
        requireStudentSession()
        UUID.fromString(groupId)
        require(body.trim().isNotEmpty()) { "اكتب رسالتك أولاً." }
        require(body.trim().length <= 4000) { "الرسالة أطول من الحد المسموح." }
        return client.postgrest.rpc(
            function = "send_teacher_chat_group_message",
            parameters = buildJsonObject {
                put("p_group_id", groupId)
                put("p_body", body.trim())
                put("p_client_request_id", UUID.randomUUID().toString())
                put("p_message_type", "text")
            },
        ).decodeAs<String>()
    }

    suspend fun markRead(groupId: String) {
        requireStudentSession()
        UUID.fromString(groupId)
        client.postgrest.rpc(
            function = "mark_teacher_chat_group_read",
            parameters = buildJsonObject { put("p_group_id", groupId) },
        )
    }
}
