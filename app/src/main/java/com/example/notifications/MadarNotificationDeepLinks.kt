package com.example.notifications

import java.net.URI

/**
 * Converts the server-approved notification destination into a navigation URI.
 * Only the app's own scheme and known parent/student destinations are accepted.
 */
object MadarNotificationDeepLinks {
    private val uuidPattern = Regex(
        "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-8][0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$",
    )

    fun fromData(data: Map<String, String>): String? {
        val role = data["recipient_role"]?.uppercase() ?: return null
        val destination = data["destination"]?.uppercase().orEmpty()
        val studentId = data["family_student_id"]
        val teacherId = data["teacher_id"]
        val threadId = data["thread_id"]
        val groupId = data["group_id"]

        val path = when (role) {
            "PARENT" -> when (destination) {
                // Group chat is a student-only destination; do not silently route parent pushes.
                "CHAT_GROUP" -> return null
                "ATTENDANCE" -> if (studentId.isUuid()) "/attendance/$studentId" else "/notifications"
                "HOMEWORK" -> "/homework"
                "EXAMS" -> if (studentId.isUuid()) "/exams/$studentId" else "/notifications"
                "ANNOUNCEMENTS" -> "/announcements"
                "PAYMENTS" -> "/payments"
                "TEACHER_DETAILS" -> when {
                    threadId.isUuid() -> "/messages/$threadId"
                    studentId.isUuid() && teacherId.isUuid() -> "/teacher/$studentId/$teacherId"
                    else -> "/messages"
                }
                else -> "/notifications"
            }
            "STUDENT" -> when (destination) {
                "ATTENDANCE" -> "/attendance"
                "HOMEWORK" -> "/homework"
                "EXAMS" -> "/exams"
                "ONLINE_EXAMS" -> "/online-exams"
                "ONLINE_RECITATIONS" -> "/online-question-recitations"
                "ANNOUNCEMENTS" -> "/announcements"
                "CHAT_GROUP" -> if (groupId.isUuid()) "/chat-groups/$groupId" else "/chat-groups"
                "TEACHER_DETAILS" -> when {
                    threadId.isUuid() -> "/messages/$threadId"
                    teacherId.isUuid() -> "/teacher/$teacherId"
                    else -> "/messages"
                }
                else -> "/notifications"
            }
            else -> return null
        }

        val uri = "madar://${role.lowercase()}$path"
        return uri.takeIf(::isSafeDeepLink)
    }

    fun isSafeDeepLink(raw: String): Boolean {
        val uri = runCatching { URI(raw) }.getOrNull() ?: return false
        if (uri.scheme != "madar" || uri.rawUserInfo != null || uri.port != -1) return false
        if (uri.rawQuery != null || uri.rawFragment != null) return false

        val segments = uri.path.split('/').filter(String::isNotEmpty)
        return when (uri.host) {
            "parent" -> when {
                segments.size == 1 && segments[0] in PARENT_STATIC_PATHS -> true
                segments.size == 2 && segments[0] in PARENT_STUDENT_PATHS && segments[1].isUuid() -> true
                segments.size == 3 && segments[0] == "teacher" &&
                    segments[1].isUuid() && segments[2].isUuid() -> true
                else -> false
            }
            "student" -> when {
                segments.size == 1 && segments[0] in STUDENT_STATIC_PATHS -> true
                segments.size == 2 && segments[0] in STUDENT_ID_PATHS && segments[1].isUuid() -> true
                else -> false
            }
            else -> false
        }
    }

    private fun String?.isUuid(): Boolean = this != null && uuidPattern.matches(this)

    private val PARENT_STATIC_PATHS = setOf(
        "home", "children", "teachers", "schedule", "notifications", "account",
        "homework", "payments", "announcements", "notification-settings",
        "messages", "family", "link-child",
    )
    private val PARENT_STUDENT_PATHS = setOf("attendance", "exams", "reports", "child", "messages")
    private val STUDENT_STATIC_PATHS = setOf(
        "home", "teachers", "schedule", "attendance", "homework", "exams",
        "online-exams", "online-question-recitations",
        "announcements", "notifications", "notification-settings", "messages",
        "join-teacher", "account", "planner", "chat-groups",
    )
    private val STUDENT_ID_PATHS = setOf("teacher", "messages", "chat-groups")
}
