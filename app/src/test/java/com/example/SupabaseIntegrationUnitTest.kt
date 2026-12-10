package com.example

import com.example.data.remote.*
import com.example.data.repository.MadarDtoMappers
import com.example.domain.model.*
import com.example.presentation.state.ParentSessionViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SupabaseIntegrationUnitTest {

    @Test
    fun `error mapper maps backend codes to safe user states without exposing internals`() {
        assertTrue(MadarErrorMapper.mapException<Unit>(RuntimeException("UNAUTHENTICATED"), "err") is ScreenUiState.Error)
        assertTrue(MadarErrorMapper.mapException<Unit>(RuntimeException("INVALID_ROLE"), "err") is ScreenUiState.NoPermission)
        assertTrue(MadarErrorMapper.mapException<Unit>(RuntimeException("NO_PERMISSION"), "err") is ScreenUiState.NoPermission)
        assertTrue(MadarErrorMapper.mapException<Unit>(RuntimeException("NOT_LINKED"), "err") is ScreenUiState.Empty)
        assertTrue(MadarErrorMapper.mapException<Unit>(java.net.UnknownHostException("offline"), "err") is ScreenUiState.NoInternet)

        assertTrue(MadarErrorMapper.mapCodeErrorMessage("EXPIRED").contains("انتهت"))
        assertTrue(MadarErrorMapper.mapCodeErrorMessage("INVITATION_REDEEMED").contains("مسبقاً"))
        assertTrue(MadarErrorMapper.mapCodeErrorMessage("RATE_LIMITED").contains("15 دقيقة"))
    }

    @Test
    fun `dto mappers convert multi-teacher progress, schedule, and notifications cleanly`() {
        val progress = MadarDtoMappers.mapProgressSeries(
            listOf(
                AcademicProgressDto("t1", "أ. محمد", "رياضيات", "e1", "اختبار 1", "2026-12-01", 90.0),
                AcademicProgressDto("t2", "أ. سارة", "فيزياء", "e2", "اختبار 1", "2026-12-02", 85.0),
            ),
        )
        assertEquals(2, progress.size)
        assertEquals("t1", progress[0].teacherId)
        assertEquals(90f, progress[0].points.first().second)

        val sched = MadarDtoMappers.mapSchedule(
            ScheduleDto(
                sourceId = "g1",
                familyStudentId = "fs1",
                teacherStudentId = "ts1",
                teacherId = "t1",
                groupId = "g1",
                teacherName = "أ. محمد",
                subjectName = "رياضيات",
                groupName = "مجموعة أ",
                dayOfWeek = "SATURDAY",
                startTime = "16:00:00",
                endTime = "18:00:00",
            ),
        )
        assertEquals(6, sched.dayOfWeekIndex)
        assertEquals("السبت", sched.dayLabel)
        assertEquals("16:00", sched.startTime)

        val notif = MadarDtoMappers.mapNotification(
            FamilyNotificationDto(
                id = "n1",
                familyStudentId = "fs1",
                teacherId = "t1",
                eventType = "LESSON_PAYMENT_RECORDED",
                title = "تحديث في سجل المصروفات",
                body = "يرجى فتح تطبيق مدار للأسرة",
                deliveryStatus = "QUEUED",
                createdAt = "2026-12-10T10:00:00Z",
            ),
        )
        assertEquals(NotificationType.PAYMENT, notif.type)
        assertEquals(NotificationDestination.PAYMENTS, notif.destination)
        assertFalse(notif.isRead)
    }

    @Test
    fun `student session cannot switch to parent or select sibling child`() {
        val vm = ParentSessionViewModel(
            initialPreviewMode = true,
            initialPreviewRole = AccountRole.STUDENT,
            initialPreviewStudentId = "child_ahmed",
        )
        assertEquals(AccountRole.STUDENT, vm.sessionState.value.activeRole)
        vm.selectChild("child_mohammed")
        assertEquals(null, vm.sessionState.value.selectedChildId)
        vm.switchVerifiedRole(AccountRole.PARENT)
        assertEquals(AccountRole.STUDENT, vm.sessionState.value.activeRole)
    }
}
