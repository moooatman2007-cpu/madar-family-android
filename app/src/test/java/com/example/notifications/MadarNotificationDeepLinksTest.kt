package com.example.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MadarNotificationDeepLinksTest {
    private val studentId = "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa"
    private val teacherId = "bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb"
    private val threadId = "cccccccc-cccc-4ccc-8ccc-cccccccccccc"
    private val groupId = "dddddddd-dddd-4ddd-8ddd-dddddddddddd"

    @Test
    fun parentDestinationsMapToTheCorrectScreens() {
        assertEquals(
            "madar://parent/attendance/$studentId",
            link("PARENT", "ATTENDANCE", studentId),
        )
        assertEquals("madar://parent/homework", link("PARENT", "HOMEWORK"))
        assertEquals("madar://parent/exams/$studentId", link("PARENT", "EXAMS", studentId))
        assertEquals("madar://parent/announcements", link("PARENT", "ANNOUNCEMENTS"))
        assertEquals("madar://parent/payments", link("PARENT", "PAYMENTS"))
    }

    @Test
    fun studentDestinationsNeverExposePayments() {
        assertEquals("madar://student/attendance", link("STUDENT", "ATTENDANCE"))
        assertEquals("madar://student/homework", link("STUDENT", "HOMEWORK"))
        assertEquals("madar://student/exams", link("STUDENT", "EXAMS"))
        assertEquals("madar://student/announcements", link("STUDENT", "ANNOUNCEMENTS"))
        assertEquals("madar://student/notifications", link("STUDENT", "PAYMENTS"))
    }

    @Test
    fun questionAssessmentNotificationsOpenTheCorrectStudentSections() {
        assertEquals(
            "madar://student/online-exams",
            link("STUDENT", "ONLINE_EXAMS"),
        )
        assertEquals(
            "madar://student/online-question-recitations",
            link("STUDENT", "ONLINE_RECITATIONS"),
        )
        assertTrue(MadarNotificationDeepLinks.isSafeDeepLink("madar://student/online-exams"))
        assertTrue(MadarNotificationDeepLinks.isSafeDeepLink("madar://student/online-question-recitations"))
    }

    @Test
    fun studentGroupNotificationsOpenOnlyTheValidatedGroupRoute() {
        assertEquals(
            "madar://student/chat-groups/$groupId",
            MadarNotificationDeepLinks.fromData(
                mapOf(
                    "recipient_role" to "STUDENT",
                    "destination" to "CHAT_GROUP",
                    "group_id" to groupId,
                ),
            ),
        )
        assertNull(
            MadarNotificationDeepLinks.fromData(
                mapOf(
                    "recipient_role" to "PARENT",
                    "destination" to "CHAT_GROUP",
                    "group_id" to groupId,
                ),
            ),
        )
        assertFalse(MadarNotificationDeepLinks.isSafeDeepLink("madar://student/chat-groups/not-a-uuid"))
    }

    @Test
    fun messagesOpenTheirOwnThread() {
        assertEquals(
            "madar://parent/messages/$threadId",
            link("PARENT", "TEACHER_DETAILS", threadId = threadId),
        )
        assertEquals(
            "madar://student/messages/$threadId",
            link("STUDENT", "TEACHER_DETAILS", threadId = threadId),
        )
    }

    @Test
    fun teacherUpdatesOpenTeacherDetailsForTheCorrectRole() {
        assertEquals(
            "madar://parent/teacher/$studentId/$teacherId",
            link("PARENT", "TEACHER_DETAILS", studentId, teacherId),
        )
        assertEquals(
            "madar://student/teacher/$teacherId",
            link("STUDENT", "TEACHER_DETAILS", teacherId = teacherId),
        )
    }

    @Test
    fun studentPlannerReminderOpensOnlyTheApprovedPlannerRoute() {
        assertTrue(MadarNotificationDeepLinks.isSafeDeepLink("madar://student/planner"))
        assertFalse(MadarNotificationDeepLinks.isSafeDeepLink("madar://student/planner/other"))
        assertFalse(MadarNotificationDeepLinks.isSafeDeepLink("madar://parent/planner"))
    }

    @Test
    fun unknownRolesAndUnsafeUrisAreRejected() {
        assertNull(link("ADMIN", "ATTENDANCE", studentId))
        assertFalse(MadarNotificationDeepLinks.isSafeDeepLink("https://example.com"))
        assertFalse(MadarNotificationDeepLinks.isSafeDeepLink("madar://parent/payments?redirect=https://evil.example"))
        assertFalse(MadarNotificationDeepLinks.isSafeDeepLink("madar://parent/attendance/../payments"))
        assertFalse(MadarNotificationDeepLinks.isSafeDeepLink("madar://student/payments"))
        assertTrue(MadarNotificationDeepLinks.isSafeDeepLink("madar://parent/payments"))
    }

    private fun link(
        role: String,
        destination: String,
        studentId: String? = null,
        teacherId: String? = null,
        threadId: String? = null,
    ): String? = MadarNotificationDeepLinks.fromData(
        buildMap {
            put("recipient_role", role)
            put("destination", destination)
            studentId?.let { put("family_student_id", it) }
            teacherId?.let { put("teacher_id", it) }
            threadId?.let { put("thread_id", it) }
        },
    )
}
