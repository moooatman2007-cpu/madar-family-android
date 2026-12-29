package com.example.domain.repository

import com.example.domain.model.*

interface AuthContract {
    suspend fun signIn(identifier: String, password: String): ScreenUiState<ParentAccount>
    suspend fun signInStudent(identifier: String, password: String): ScreenUiState<VerifiedAccountSession>
    suspend fun registerParent(fullName: String, email: String, phone: String, password: String): ScreenUiState<ParentAccount>
    suspend fun requestPasswordReset(identifier: String): ScreenUiState<String>
    suspend fun resendOtpCode(email: String): ScreenUiState<String>
    suspend fun verifyOtpCode(email: String, code: String): ScreenUiState<Boolean>
    suspend fun requestLoginOtp(email: String): ScreenUiState<String> = resendOtpCode(email)
    suspend fun setPasswordForCurrentUser(password: String): ScreenUiState<Unit> =
        ScreenUiState.DataUnavailable(
            title = "تعيين كلمة المرور غير متاح",
            description = "تعذر تعيين كلمة مرور لهذا الحساب في وضع الاتصال الحالي.",
        )

    suspend fun changePasswordForCurrentUser(
        currentPassword: String,
        newPassword: String,
    ): ScreenUiState<Unit> = setPasswordForCurrentUser(newPassword)

    suspend fun registerStudentWithInvite(email: String, password: String, inviteCode: String): ScreenUiState<String> =
        ScreenUiState.DataUnavailable(
            title = "تسجيل الطالب غير متصل",
            description = "يلزم الاتصال بالخادم لتفعيل كود دعوة الطالب وإنشاء حسابه.",
        )
    suspend fun resendStudentSignupOtpCode(email: String): ScreenUiState<String> = resendOtpCode(email)
    suspend fun completeStudentRegistrationWithInvite(
        email: String,
        inviteCode: String,
    ): ScreenUiState<VerifiedAccountSession> = ScreenUiState.DataUnavailable(
        title = "إكمال تسجيل الطالب غير متاح",
        description = "يلزم تأكيد البريد الإلكتروني للطالب أولاً.",
    )
}

interface ParentDataRepository {
    val isPreviewSource: Boolean
    suspend fun getParentAccount(): ScreenUiState<ParentAccount>
    suspend fun getChildren(): ScreenUiState<List<ChildStudent>>
    suspend fun getTeachersForStudent(studentId: String): ScreenUiState<List<TeacherLink>>
    suspend fun getAllTeachers(): ScreenUiState<List<TeacherLink>>
    suspend fun getRecentActivities(studentId: String): ScreenUiState<List<ActivityEvent>>
    suspend fun getUpcomingScheduleItems(studentId: String): ScreenUiState<List<UpcomingScheduleItem>>
    suspend fun getAttendanceRecords(studentId: String): ScreenUiState<List<AttendanceRecord>>
    suspend fun getHomeworkTasks(studentId: String?): ScreenUiState<List<HomeworkTask>>
    suspend fun getExamResults(studentId: String): ScreenUiState<List<ExamResult>>
    suspend fun getParentOnlineRecitationResults(studentId: String): ScreenUiState<List<OnlineRecitationResult>> =
        ScreenUiState.Empty("لا توجد نتائج تسميع معتمدة", "ستظهر نتائج التسميع المعتمدة من المدرس هنا.")
    suspend fun getParentOnlineAssessmentResults(
        studentId: String,
        limit: Int = 50,
        offset: Int = 0,
    ): ScreenUiState<List<ParentOnlineAssessmentResult>> =
        ScreenUiState.Empty("لا توجد نتائج امتحانات أونلاين معتمدة", "ستظهر النتائج النهائية المعتمدة من المدرس هنا.")
    suspend fun getSubjectProgressSeries(studentId: String): ScreenUiState<List<SubjectProgressSeries>>
    suspend fun getTeacherEvaluations(studentId: String): ScreenUiState<List<TeacherEvaluation>>
    suspend fun getAcademicReports(studentId: String): ScreenUiState<List<AcademicReport>>
    suspend fun getPaymentRecords(studentId: String?): ScreenUiState<List<PaymentRecord>>
    suspend fun getPaymentReceipts(studentId: String?): ScreenUiState<List<PaymentReceipt>> =
        ScreenUiState.Empty("لا توجد إيصالات", "ستظهر هنا الإيصالات المؤكدة التي يمكن لولي الأمر الاطلاع عليها.")
    suspend fun getWeeklySchedule(): ScreenUiState<List<ScheduleSession>>
    suspend fun getStudentLearningMaterials(): ScreenUiState<List<StudentLearningMaterial>> =
        ScreenUiState.Empty("مكتبة المواد فارغة", "ستظهر هنا المحتويات التعليمية التي ينشرها معلموك.")
    suspend fun getAnnouncements(studentId: String?): ScreenUiState<List<AnnouncementItem>>
    suspend fun getNotifications(): ScreenUiState<List<NotificationItem>>
    suspend fun getMessageThreads(studentId: String?): ScreenUiState<List<MessageThread>>
    suspend fun getPendingLinkRequests(): ScreenUiState<List<PendingLinkRequest>>
    suspend fun getFamilyRelations(): ScreenUiState<List<FamilyRelation>>
    suspend fun createStudentAccountInvitation(familyStudentId: String): Result<StudentAccountInvitation> =
        Result.failure(UnsupportedOperationException("إنشاء حساب الطالب غير متاح في هذا المستودع."))
    suspend fun evaluateLinkCode(code: String): LinkCodePreviewResult
}

/**
 * Strictly student-scoped repository contract.
 * Never exposes sibling records, parent financial/payment records, or family relations.
 */
interface StudentDataRepository {
    val isPreviewSource: Boolean
    val boundStudentId: String
    suspend fun getStudentProfile(): ScreenUiState<StudentProfileSummary>
    suspend fun getLinkedTeachers(): ScreenUiState<List<TeacherLink>>
    suspend fun getRecentActivities(): ScreenUiState<List<ActivityEvent>>
    suspend fun getUpcomingScheduleItems(): ScreenUiState<List<UpcomingScheduleItem>>
    suspend fun getAttendanceRecords(): ScreenUiState<List<AttendanceRecord>>
    suspend fun getHomeworkTasks(): ScreenUiState<List<HomeworkTask>>
    suspend fun getStudentHomeworkSubmissions(): ScreenUiState<List<StudentHomeworkSubmission>> =
        ScreenUiState.Empty("لا توجد تسليمات بعد", "ستظهر حالة التسليم والتصحيح هنا بعد رفع الواجبات.")
    suspend fun getStudentOnlineAssessments(): ScreenUiState<List<OnlineAssessment>> =
        ScreenUiState.Empty("لا توجد امتحانات إلكترونية", "ستظهر هنا الاختبارات المنشورة من مدرسيك.")
    suspend fun startStudentOnlineAssessment(targetId: String, idempotencyKey: String): Result<OnlineAssessmentStartResult> =
        Result.failure(IllegalStateException("بدء الامتحان الإلكتروني غير متاح في هذا الوضع."))
    suspend fun submitStudentOnlineAssessment(targetId: String, attachments: List<MessageAttachment>, attemptId: String): Result<String> =
        Result.failure(IllegalStateException("تسليم الامتحانات الإلكترونية غير متاح في هذا الوضع."))
    suspend fun getStudentOnlineAssessmentsV2(): ScreenUiState<List<OnlineAssessmentV2>> =
        when (val v1 = getStudentOnlineAssessments()) {
            is ScreenUiState.Success -> ScreenUiState.Success(
                data = v1.data.map { it.toV2Model() }.filterNot { it.isDraft },
                isPartial = v1.isPartial,
                partialNotice = v1.partialNotice,
            )
            is ScreenUiState.Empty -> v1
            is ScreenUiState.Loading -> v1
            is ScreenUiState.Error -> v1
            is ScreenUiState.NoInternet -> v1
            is ScreenUiState.NoPermission -> v1
            is ScreenUiState.DataUnavailable -> v1
        }
    suspend fun startStudentOnlineAssessmentV2(
        targetId: String,
        assessmentId: String,
        idempotencyKey: String,
    ): Result<OnlineAssessmentAttemptSnapshotV2> =
        startStudentOnlineAssessment(targetId, idempotencyKey).map { res ->
            OnlineAssessmentAttemptSnapshotV2(
                attemptId = res.attemptId,
                assessmentId = assessmentId,
                targetId = targetId,
                attemptStatus = res.attemptStatus,
                startedAt = res.startedAt,
                expiresAt = res.expiresAt,
            )
        }
    suspend fun saveStudentOnlineAssessmentAnswersV2(
        attemptId: String,
        currentQuestionIndex: Int,
        answers: List<QuestionAnswerDraft>,
    ): Result<Unit> =
        Result.failure(IllegalStateException("مزامنة مسودة الإجابات غير متاحة في هذا الوضع."))
    suspend fun submitStudentOnlineAssessmentV2(
        targetId: String,
        attemptId: String,
        idempotencyKey: String,
        reason: ExamSubmitReason,
        answers: List<QuestionAnswerDraft>,
        essayPages: List<EssayAnswerPage>,
    ): Result<String> =
        Result.failure(IllegalStateException("تسليم الامتحان V2 غير متاح في هذا الوضع."))
 
    suspend fun uploadStudentOnlineAssessmentEssayPageV1(
        targetId: String,
        attemptId: String,
        page: EssayAnswerPage,
    ): Result<EssayAnswerPage> =
        Result.failure(IllegalStateException("رفع صور المقالات غير متاح في هذا الوضع."))
    suspend fun getStudentOnlineAssessmentAttemptResultsV2(
        attemptId: String,
    ): Result<OnlineAssessmentAttemptResultV2> =
        Result.failure(IllegalStateException("نتائج المحاولة غير متاحة في هذا الوضع."))

    suspend fun getStudentOnlineAssessmentQuestionProcessingStatusV1(
        attemptId: String,
    ): Result<List<StudentQuestionProcessingStatusV1>> =
        Result.success(emptyList())

    suspend fun finalizeStudentOnlineAssessmentQuestionPageManifestsV1(
        attemptId: String,
        pages: List<EssayAnswerPage>,
    ): Result<Unit> = Result.success(Unit)
    suspend fun getStudentOnlineAssessmentAttemptLifecycleStateV1(
        attemptId: String,
    ): Result<OnlineAssessmentAttemptLifecycleStateV1> =
        Result.failure(IllegalStateException("حالة المحاولة غير متاحة في هذا الوضع."))

    suspend fun recordStudentOnlineAssessmentExitV1(
        attemptId: String,
        exitRequestKey: String,
        expectedExitCount: Int,
    ): Result<OnlineAssessmentAttemptLifecycleStateV1> =
        Result.failure(IllegalStateException("تسجيل مغادرة المحاولة غير متاح في هذا الوضع."))

    suspend fun recordStudentOnlineAssessmentReturnV1(
        attemptId: String,
        returnRequestKey: String,
        expectedExitCount: Int,
    ): Result<OnlineAssessmentAttemptLifecycleStateV1> =
        Result.failure(IllegalStateException("تسجيل العودة للمحاولة غير متاح في هذا الوضع."))
    suspend fun getStudentOnlineRecitations(): ScreenUiState<List<OnlineRecitation>> =
        ScreenUiState.Empty("لا توجد مهام تسميع", "ستظهر هنا مهام التسميع الأونلاين المسندة من مدرسيك.")
    suspend fun startStudentOnlineRecitation(targetId: String, idempotencyKey: String): Result<OnlineRecitationStartResult> =
        Result.failure(IllegalStateException("بدء التسميع الأونلاين غير متاح في هذا الوضع."))
    suspend fun submitStudentOnlineRecitation(
        attemptId: String,
        storagePrefix: String,
        fileBytes: ByteArray,
        fileName: String,
        mimeType: String,
        durationSeconds: Int,
        studentNote: String?,
        onProgress: (Float) -> Unit = {},
    ): Result<String> =
        Result.failure(IllegalStateException("رفع التسميع غير متاح في هذا الوضع."))
    suspend fun getStudentOnlineRecitationResults(): ScreenUiState<List<OnlineRecitationResult>> =
        ScreenUiState.Empty("لا توجد نتائج تسميع معتمدة", "ستظهر الدرجات المعتمدة فقط بعد مراجعة المدرس.")
    suspend fun getExamResults(): ScreenUiState<List<ExamResult>>
    suspend fun getSubjectProgressSeries(): ScreenUiState<List<SubjectProgressSeries>>
    suspend fun getTeacherEvaluations(): ScreenUiState<List<TeacherEvaluation>>
    suspend fun getAcademicReports(): ScreenUiState<List<AcademicReport>>
    suspend fun getWeeklySchedule(): ScreenUiState<List<ScheduleSession>>
    suspend fun getStudentLearningMaterials(): ScreenUiState<List<StudentLearningMaterial>> =
        ScreenUiState.Empty("مكتبة المواد فارغة", "ستظهر هنا المحتويات التعليمية التي ينشرها معلموك.")
    suspend fun getAnnouncements(): ScreenUiState<List<AnnouncementItem>>
    suspend fun getNotifications(): ScreenUiState<List<NotificationItem>>
    suspend fun getPaymentReceipts(): ScreenUiState<List<PaymentReceipt>> =
        ScreenUiState.Empty("لا توجد إيصالات", "ستظهر إيصالات الدفعات الخاصة بحسابك هنا.")
    suspend fun getMessageThreads(): ScreenUiState<List<MessageThread>>
    suspend fun getStudentPersonalItems(): ScreenUiState<List<StudentPersonalItem>> =
        ScreenUiState.Empty("جدولك الشخصي فاضي", "أضف ملاحظة أو مهمة أو تذكيرًا لتنظيم يومك.")

    suspend fun saveStudentPersonalItem(item: StudentPersonalItem): Result<StudentPersonalItem> =
        Result.failure(IllegalStateException("حفظ الجدول الشخصي غير متاح في هذا الوضع."))

    suspend fun setStudentPersonalItemCompleted(itemId: String, completed: Boolean): Result<Unit> =
        Result.failure(IllegalStateException("تحديث المهمة غير متاح في هذا الوضع."))

    suspend fun deleteStudentPersonalItem(itemId: String): Result<Unit> =
        Result.failure(IllegalStateException("حذف العنصر غير متاح في هذا الوضع."))

    suspend fun evaluateTeacherJoinCode(code: String): LinkCodePreviewResult
}

/**
 * Production-safe repository contract implementation when Backend/Supabase integration is not connected.
 * Never returns fake/mock student records in production paths.
 */
class UnconfiguredProductionRepository : ParentDataRepository {
    override val isPreviewSource: Boolean = false

    private fun notConnected(title: String): ScreenUiState.DataUnavailable =
        ScreenUiState.DataUnavailable(
            title = title,
            description = "هذه النسخة واجهة أمامية جاهزة للربط بالخلفية المعتمدة. يمكنك التبديل إلى وضع المعاينة من صفحة الحساب أو شاشة الترحيب لاستعراض تجربة ولي الأمر الكاملة.",
        )

    override suspend fun getParentAccount(): ScreenUiState<ParentAccount> =
        notConnected("حساب ولي الأمر غير متصل بالخادم")

    override suspend fun getChildren(): ScreenUiState<List<ChildStudent>> =
        ScreenUiState.Empty(
            title = "لا يوجد أبناء مرتبطون بعد",
            description = "أضف طالبًا باستخدام كود الدعوة أو رمز QR من المعلم لمتابعة جميع مدرسيه من حسابك الموحد.",
            actionLabel = "ربط ابن جديد",
        )

    override suspend fun getTeachersForStudent(studentId: String): ScreenUiState<List<TeacherLink>> =
        ScreenUiState.Empty(
            title = "لا يوجد مدرسون مرتبطون",
            description = "لم يتم ربط أي مدرس بهذا الطالب في الخادم حتى الآن.",
        )

    override suspend fun getAllTeachers(): ScreenUiState<List<TeacherLink>> =
        ScreenUiState.Empty(
            title = "لا يوجد مدرسون مرتبطون",
            description = "ستظهر هنا بطاقات جميع المدرسين المرتبطين بأبنائك فور ربط الحساب بالخلفية.",
        )

    override suspend fun getRecentActivities(studentId: String): ScreenUiState<List<ActivityEvent>> =
        ScreenUiState.Empty("لا توجد أحداث حديثة", "سيتم عرض سجل الحضور والواجبات والنتائج هنا فور توفرها.")

    override suspend fun getUpcomingScheduleItems(studentId: String): ScreenUiState<List<UpcomingScheduleItem>> =
        ScreenUiState.Empty("لا توجد مواعيد قادمة", "ستظهر الحصص والاختبارات القادمة بعد ربط جدول المعلمين.")

    override suspend fun getAttendanceRecords(studentId: String): ScreenUiState<List<AttendanceRecord>> =
        notConnected("سجل الحضور غير متصل")

    override suspend fun getHomeworkTasks(studentId: String?): ScreenUiState<List<HomeworkTask>> =
        notConnected("قائمة الواجبات غير متصلة")

    override suspend fun getExamResults(studentId: String): ScreenUiState<List<ExamResult>> =
        notConnected("مركز الاختبارات والنتائج غير متصل")

    override suspend fun getSubjectProgressSeries(studentId: String): ScreenUiState<List<SubjectProgressSeries>> =
        notConnected("بيانات التطور غير متاحة")

    override suspend fun getTeacherEvaluations(studentId: String): ScreenUiState<List<TeacherEvaluation>> =
        notConnected("تقييمات المدرسين غير متاحة")

    override suspend fun getAcademicReports(studentId: String): ScreenUiState<List<AcademicReport>> =
        notConnected("التقارير غير متصلة")

    override suspend fun getPaymentRecords(studentId: String?): ScreenUiState<List<PaymentRecord>> =
        notConnected("المركز المالي غير متصل")

    override suspend fun getWeeklySchedule(): ScreenUiState<List<ScheduleSession>> =
        notConnected("الجدول الأسبوعي غير متصل")

    override suspend fun getAnnouncements(studentId: String?): ScreenUiState<List<AnnouncementItem>> =
        notConnected("مركز الإعلانات غير متصل")

    override suspend fun getNotifications(): ScreenUiState<List<NotificationItem>> =
        ScreenUiState.Empty("لا توجد إشعارات", "ستصلك إشعارات الحضور والواجبات والنتائج والمدفوعات هنا.")

    override suspend fun getMessageThreads(studentId: String?): ScreenUiState<List<MessageThread>> =
        notConnected("خدمة المراسلة غير مفعلة بعد")

    override suspend fun getPendingLinkRequests(): ScreenUiState<List<PendingLinkRequest>> =
        ScreenUiState.Empty("لا توجد طلبات معلقة", "طلبات ربط الأبناء والمدرسين التي تنتظر الموافقة ستظهر هنا.")

    override suspend fun getFamilyRelations(): ScreenUiState<List<FamilyRelation>> =
        ScreenUiState.Empty("لا توجد علاقات أسرية مضافة", "يمكن إدارة صلاحيات المتابعة العائلية عند تفعيل الخدمة.")

    override suspend fun evaluateLinkCode(code: String): LinkCodePreviewResult =
        LinkCodePreviewResult(
            validationState = LinkCodeValidationState.INVALID,
            message = "التحقق الفعلي من أكواد الدعوة يتطلب اتصالًا بالخلفية المعتمدة.",
        )
}

/**
 * Production-safe Student repository contract when Backend/Supabase integration is not connected.
 * Never returns fake/mock records in production paths.
 */
class UnconfiguredStudentProductionRepository(
    override val boundStudentId: String = "",
) : StudentDataRepository {
    override val isPreviewSource: Boolean = false

    private fun notConnected(title: String): ScreenUiState.DataUnavailable =
        ScreenUiState.DataUnavailable(
            title = title,
            description = "بوابة الطالب واجهة أمامية جاهزة للربط بالخلفية المعتمدة. يمكنك تجربة وضع معاينة الطالب من شاشة دخول الطالب.",
        )

    override suspend fun getStudentProfile(): ScreenUiState<StudentProfileSummary> =
        notConnected("حساب الطالب غير متصل بالخادم")

    override suspend fun getLinkedTeachers(): ScreenUiState<List<TeacherLink>> =
        ScreenUiState.Empty(
            title = "لا يوجد مدرسون مرتبطون بعد",
            description = "انضم إلى معلمك باستخدام كود الدعوة الخاص بالحصة ليظهر هنا.",
            actionLabel = "الانضمام لمعلم",
        )

    override suspend fun getRecentActivities(): ScreenUiState<List<ActivityEvent>> =
        ScreenUiState.Empty("لا توجد أنشطة حديثة", "ستظهر تحديثات الحضور والواجبات والاختبارات هنا.")

    override suspend fun getUpcomingScheduleItems(): ScreenUiState<List<UpcomingScheduleItem>> =
        ScreenUiState.Empty("لا توجد حصص قادمة", "ستظهر حصصك واختباراتك المجدولة هنا بعد الربط.")

    override suspend fun getAttendanceRecords(): ScreenUiState<List<AttendanceRecord>> =
        notConnected("سجل حضورك غير متصل")

    override suspend fun getHomeworkTasks(): ScreenUiState<List<HomeworkTask>> =
        notConnected("قائمة واجباتك غير متصلة")

    override suspend fun getExamResults(): ScreenUiState<List<ExamResult>> =
        notConnected("الاختبارات والنتائج غير متصلة")

    override suspend fun getSubjectProgressSeries(): ScreenUiState<List<SubjectProgressSeries>> =
        notConnected("بيانات التقدم غير متاحة")

    override suspend fun getTeacherEvaluations(): ScreenUiState<List<TeacherEvaluation>> =
        notConnected("تقييمات المدرسين غير متاحة")

    override suspend fun getAcademicReports(): ScreenUiState<List<AcademicReport>> =
        notConnected("التقارير الأكاديمية غير متصلة")

    override suspend fun getWeeklySchedule(): ScreenUiState<List<ScheduleSession>> =
        notConnected("الجدول الأسبوعي غير متصل")

    override suspend fun getAnnouncements(): ScreenUiState<List<AnnouncementItem>> =
        notConnected("الإعلانات غير متصلة")

    override suspend fun getNotifications(): ScreenUiState<List<NotificationItem>> =
        ScreenUiState.Empty("لا توجد إشعارات", "ستصلك تنبيهات الحصص والواجبات والاختبارات هنا.")

    override suspend fun getMessageThreads(): ScreenUiState<List<MessageThread>> =
        notConnected("خدمة المراسلة غير مفعلة بعد")

    override suspend fun evaluateTeacherJoinCode(code: String): LinkCodePreviewResult =
        LinkCodePreviewResult(
            validationState = LinkCodeValidationState.INVALID,
            message = "التحقق الفعلي من كود الانضمام للمعلم يتطلب اتصالًا بالخلفية المعتمدة.",
        )
}

class UnconfiguredAuthContract : AuthContract {
    override suspend fun signIn(identifier: String, password: String): ScreenUiState<ParentAccount> =
        ScreenUiState.DataUnavailable(
            title = "المصادقة غير مرتبطة بالخلفية",
            description = "واجهة تسجيل الدخول جاهزة للربط مع مزود المصادقة المعتمد. يمكنك استخدام وضع المعاينة لاستكشاف جميع شاشات ولي الأمر.",
        )

    override suspend fun signInStudent(identifier: String, password: String): ScreenUiState<VerifiedAccountSession> =
        ScreenUiState.DataUnavailable(
            title = "مصادقة الطالب غير مرتبطة بالخلفية",
            description = "تسجيل دخول الطالب يعتمد على هوية حساب موثقة من الخادم تحدد صلاحية الطالب وملفه الشخصي فقط. يمكنك تجربة وضع معاينة الطالب.",
        )

    override suspend fun registerParent(
        fullName: String,
        email: String,
        phone: String,
        password: String,
    ): ScreenUiState<ParentAccount> =
        ScreenUiState.DataUnavailable(
            title = "إنشاء الحساب غير متصل",
            description = "هذه النسخة مخصصة للواجهة الأمامية فقط ولا تنشئ حسابات إنتاجية.",
        )

    override suspend fun requestPasswordReset(identifier: String): ScreenUiState<String> =
        ScreenUiState.DataUnavailable(
            title = "استعادة الحساب غير متصلة",
            description = "سيتم إرسال رمز التحقق عبر الخلفية عند تفعيل الربط الإنتاجي.",
        )

    override suspend fun resendOtpCode(email: String): ScreenUiState<String> =
        ScreenUiState.DataUnavailable(
            title = "إعادة الإرسال غير متصلة",
            description = "إعادة إرسال رمز التحقق تتطلب ربط خدمة المصادقة.",
        )

    override suspend fun verifyOtpCode(email: String, code: String): ScreenUiState<Boolean> =
        ScreenUiState.DataUnavailable(
            title = "التحقق غير متصل",
            description = "التحقق من الرمز يتطلب ربط خدمة المصادقة.",
        )
}
