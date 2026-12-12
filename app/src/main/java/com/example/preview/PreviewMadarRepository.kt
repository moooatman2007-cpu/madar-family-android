package com.example.preview

import com.example.domain.model.*
import com.example.domain.repository.ParentDataRepository

/**
 * Preview-only repository implementation backed by MadarPreviewData.
 * Used exclusively when the user enters Preview Mode or in Compose Previews / UI tests.
 */
class PreviewMadarRepository : ParentDataRepository {
    override val isPreviewSource: Boolean = true

    override suspend fun getParentAccount(): ScreenUiState<ParentAccount> =
        ScreenUiState.Success(MadarPreviewData.parentAccount)

    override suspend fun getChildren(): ScreenUiState<List<ChildStudent>> =
        ScreenUiState.Success(MadarPreviewData.children)

    override suspend fun getTeachersForStudent(studentId: String): ScreenUiState<List<TeacherLink>> =
        ScreenUiState.Success(MadarPreviewData.teachers.filter { it.studentId == studentId })

    override suspend fun getAllTeachers(): ScreenUiState<List<TeacherLink>> =
        ScreenUiState.Success(MadarPreviewData.teachers)

    override suspend fun getRecentActivities(studentId: String): ScreenUiState<List<ActivityEvent>> =
        ScreenUiState.Success(MadarPreviewData.activities.filter { it.studentId == studentId })

    override suspend fun getUpcomingScheduleItems(studentId: String): ScreenUiState<List<UpcomingScheduleItem>> =
        ScreenUiState.Success(MadarPreviewData.upcomingItems.filter { it.studentId == studentId })

    override suspend fun getAttendanceRecords(studentId: String): ScreenUiState<List<AttendanceRecord>> =
        ScreenUiState.Success(MadarPreviewData.attendanceRecords.filter { it.studentId == studentId })

    override suspend fun getHomeworkTasks(studentId: String?): ScreenUiState<List<HomeworkTask>> =
        ScreenUiState.Success(
            if (studentId == null) MadarPreviewData.homeworkTasks
            else MadarPreviewData.homeworkTasks.filter { it.studentId == studentId },
        )

    override suspend fun getExamResults(studentId: String): ScreenUiState<List<ExamResult>> =
        ScreenUiState.Success(MadarPreviewData.examResults.filter { it.studentId == studentId })

    override suspend fun getSubjectProgressSeries(studentId: String): ScreenUiState<List<SubjectProgressSeries>> {
        val teacherIds = MadarPreviewData.teachers.filter { it.studentId == studentId }.map { it.id }.toSet()
        return ScreenUiState.Success(MadarPreviewData.progressSeries.filter { it.teacherId in teacherIds })
    }

    override suspend fun getTeacherEvaluations(studentId: String): ScreenUiState<List<TeacherEvaluation>> =
        ScreenUiState.Success(MadarPreviewData.evaluations.filter { it.studentId == studentId })

    override suspend fun getAcademicReports(studentId: String): ScreenUiState<List<AcademicReport>> =
        ScreenUiState.Success(MadarPreviewData.reports.filter { it.studentId == studentId })

    override suspend fun getPaymentRecords(studentId: String?): ScreenUiState<List<PaymentRecord>> =
        ScreenUiState.Success(
            if (studentId == null) MadarPreviewData.payments
            else MadarPreviewData.payments.filter { it.studentId == studentId },
        )

    override suspend fun getWeeklySchedule(): ScreenUiState<List<ScheduleSession>> =
        ScreenUiState.Success(MadarPreviewData.weeklySchedule)

    override suspend fun getAnnouncements(studentId: String?): ScreenUiState<List<AnnouncementItem>> =
        ScreenUiState.Success(
            if (studentId == null) MadarPreviewData.announcements
            else MadarPreviewData.announcements.filter { it.studentId == studentId },
        )

    override suspend fun getNotifications(): ScreenUiState<List<NotificationItem>> =
        ScreenUiState.Success(MadarPreviewData.notifications)

    override suspend fun getMessageThreads(studentId: String?): ScreenUiState<List<MessageThread>> =
        ScreenUiState.Success(
            if (studentId == null) MadarPreviewData.messageThreads
            else MadarPreviewData.messageThreads.filter { it.studentId == studentId },
        )

    override suspend fun getPendingLinkRequests(): ScreenUiState<List<PendingLinkRequest>> =
        ScreenUiState.Success(MadarPreviewData.pendingLinkRequests)

    override suspend fun getFamilyRelations(): ScreenUiState<List<FamilyRelation>> =
        ScreenUiState.Success(MadarPreviewData.familyRelations)

    override suspend fun evaluateLinkCode(code: String): LinkCodePreviewResult {
        return when (code.trim().uppercase()) {
            "MADAR-VALID", "123456" -> LinkCodePreviewResult(
                validationState = LinkCodeValidationState.VALID,
                studentName = "أحمد المنصور",
                teacherName = "أ. فهد الزهراني",
                subjectName = "الفيزياء",
                message = "كود الدعوة صالح وجاهز لربط أ. فهد الزهراني بحساب الطالب أحمد دون إنشاء حساب جديد.",
            )
            "MADAR-EXPIRED" -> LinkCodePreviewResult(
                validationState = LinkCodeValidationState.EXPIRED,
                message = "انتهت صلاحية كود الدعوة. اطلب من المعلم إصدار كود جديد.",
            )
            "MADAR-LINKED" -> LinkCodePreviewResult(
                validationState = LinkCodeValidationState.ALREADY_LINKED,
                studentName = "أحمد المنصور",
                teacherName = "أ. طارق السالم",
                subjectName = "الرياضيات",
                message = "هذا الطالب مرتبط بالفعل بهذا المدرس في حسابك الموحد.",
            )
            "MADAR-APPROVAL" -> LinkCodePreviewResult(
                validationState = LinkCodeValidationState.NEEDS_APPROVAL,
                studentName = "محمد المنصور",
                teacherName = "أ. يوسف الغامدي",
                subjectName = "الحاسب الآلي",
                message = "الطلب مرسل وبانتظار موافقة المعلم لتأكيد الانضمام للمجموعة.",
            )
            "MADAR-SUCCESS" -> LinkCodePreviewResult(
                validationState = LinkCodeValidationState.LINK_SUCCESS,
                studentName = "سارة المنصور",
                teacherName = "أ. ريم القحطاني",
                subjectName = "الرياضيات التأسيسية",
                message = "تم ربط المعلم بنجاح ضمن حساب ولي الأمر الموحد.",
                familyStudentId = "child_ahmed",
                studentTeacherLinkId = "preview_link_new_teacher",
            )
            else -> LinkCodePreviewResult(
                validationState = LinkCodeValidationState.INVALID,
                message = "كود الدعوة غير صالح. تأكد من كتابة الرمز الذي أرسله المدرس.",
            )
        }
    }
}

/**
 * Preview-only repository strictly scoped to ONE authenticated student identity ([boundStudentId]).
 * Never returns sibling data, parent-only financial/payment records, or family relations.
 */
class PreviewStudentRepository(
    override val boundStudentId: String = "child_ahmed",
) : com.example.domain.repository.StudentDataRepository {
    override val isPreviewSource: Boolean = true

    override suspend fun getStudentProfile(): ScreenUiState<StudentProfileSummary> {
        val profile = MadarPreviewData.studentProfiles[boundStudentId]
        return if (profile != null) {
            ScreenUiState.Success(profile)
        } else {
            ScreenUiState.DataUnavailable(
                title = "ملف الطالب غير متوفر",
                description = "تعذر العثور على ملف الطالب المرتبط بهذه الجلسة.",
            )
        }
    }

    override suspend fun getLinkedTeachers(): ScreenUiState<List<TeacherLink>> =
        ScreenUiState.Success(MadarPreviewData.teachers.filter { it.studentId == boundStudentId })

    override suspend fun getRecentActivities(): ScreenUiState<List<ActivityEvent>> =
        ScreenUiState.Success(
            MadarPreviewData.activities.filter {
                it.studentId == boundStudentId && it.destination != NotificationDestination.PAYMENTS
            },
        )

    override suspend fun getUpcomingScheduleItems(): ScreenUiState<List<UpcomingScheduleItem>> =
        ScreenUiState.Success(MadarPreviewData.upcomingItems.filter { it.studentId == boundStudentId })

    override suspend fun getAttendanceRecords(): ScreenUiState<List<AttendanceRecord>> =
        ScreenUiState.Success(MadarPreviewData.attendanceRecords.filter { it.studentId == boundStudentId })

    override suspend fun getHomeworkTasks(): ScreenUiState<List<HomeworkTask>> =
        ScreenUiState.Success(MadarPreviewData.homeworkTasks.filter { it.studentId == boundStudentId })

    override suspend fun getExamResults(): ScreenUiState<List<ExamResult>> =
        ScreenUiState.Success(MadarPreviewData.examResults.filter { it.studentId == boundStudentId })

    override suspend fun getSubjectProgressSeries(): ScreenUiState<List<SubjectProgressSeries>> {
        val myTeacherIds = MadarPreviewData.teachers
            .filter { it.studentId == boundStudentId }
            .map { it.id }
            .toSet()
        return ScreenUiState.Success(MadarPreviewData.progressSeries.filter { it.teacherId in myTeacherIds })
    }

    override suspend fun getTeacherEvaluations(): ScreenUiState<List<TeacherEvaluation>> =
        ScreenUiState.Success(MadarPreviewData.evaluations.filter { it.studentId == boundStudentId })

    override suspend fun getAcademicReports(): ScreenUiState<List<AcademicReport>> =
        ScreenUiState.Success(MadarPreviewData.reports.filter { it.studentId == boundStudentId })

    override suspend fun getWeeklySchedule(): ScreenUiState<List<ScheduleSession>> =
        ScreenUiState.Success(MadarPreviewData.weeklySchedule.filter { it.studentId == boundStudentId })

    override suspend fun getAnnouncements(): ScreenUiState<List<AnnouncementItem>> =
        ScreenUiState.Success(MadarPreviewData.announcements.filter { it.studentId == boundStudentId })

    override suspend fun getNotifications(): ScreenUiState<List<NotificationItem>> =
        ScreenUiState.Success(
            MadarPreviewData.notifications.filter {
                it.studentId == boundStudentId &&
                    it.type != NotificationType.PAYMENT &&
                    it.destination != NotificationDestination.PAYMENTS
            },
        )

    override suspend fun getMessageThreads(): ScreenUiState<List<MessageThread>> =
        ScreenUiState.Success(MadarPreviewData.messageThreads.filter { it.studentId == boundStudentId })

    override suspend fun evaluateTeacherJoinCode(code: String): LinkCodePreviewResult {
        val myName = MadarPreviewData.studentProfiles[boundStudentId]?.fullName ?: "الطالب"
        return when (code.trim().uppercase()) {
            "MADAR-VALID", "123456" -> LinkCodePreviewResult(
                validationState = LinkCodeValidationState.VALID,
                studentName = myName,
                teacherName = "أ. فهد الزهراني",
                subjectName = "الفيزياء",
                message = "كود الانضمام صالح وجاهز لربطك مع أ. فهد الزهراني ضمن حسابك الدراسي الواحد.",
            )
            "MADAR-EXPIRED" -> LinkCodePreviewResult(
                validationState = LinkCodeValidationState.EXPIRED,
                message = "انتهت صلاحية كود الدعوة. اطلب من المعلم كودًا محدثًا.",
            )
            "MADAR-LINKED" -> LinkCodePreviewResult(
                validationState = LinkCodeValidationState.ALREADY_LINKED,
                studentName = myName,
                teacherName = "أ. طارق السالم",
                subjectName = "الرياضيات",
                message = "أنت منضم بالفعل إلى مجموعة هذا المعلم.",
            )
            "MADAR-APPROVAL" -> LinkCodePreviewResult(
                validationState = LinkCodeValidationState.NEEDS_APPROVAL,
                studentName = myName,
                teacherName = "أ. يوسف الغامدي",
                subjectName = "الحاسب الآلي",
                message = "تم إرسال طلب الانضمام وبانتظار موافقة المعلم.",
            )
            "MADAR-SUCCESS" -> LinkCodePreviewResult(
                validationState = LinkCodeValidationState.LINK_SUCCESS,
                studentName = myName,
                teacherName = "أ. ريم القحطاني",
                subjectName = "مهارات التفكير",
                message = "تم الانضمام للمجموعة بنجاح ضمن حسابك الحالي.",
            )
            else -> LinkCodePreviewResult(
                validationState = LinkCodeValidationState.INVALID,
                message = "كود الانضمام غير صالح. جرب: MADAR-VALID",
            )
        }
    }
}
