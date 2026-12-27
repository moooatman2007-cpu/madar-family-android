package com.example.data.repository

import com.example.data.SupabaseClientProvider
import com.example.data.MadarOfflineCache
import com.example.data.MadarOfflineOutbox
import com.example.data.MadarNetworkMonitor
import com.example.data.cachedRemoteSnapshot
import com.example.data.remote.*
import com.example.domain.model.*
import com.example.domain.repository.ParentDataRepository
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlin.time.Duration.Companion.minutes
import java.util.UUID

internal class InaccessibleMessageThreadException : SecurityException("المحادثة غير متاحة لهذا الحساب.")

internal fun mergeParentExamResults(
    traditional: List<ExamDto>,
    onlineEssay: List<ExamDto>,
): List<ExamDto> = (traditional + onlineEssay)
    .distinctBy { it.sourceId }
    .sortedByDescending { it.examDate }

internal suspend fun <T> fetchParentExamPages(
    pageSize: Int = 50,
    maxPages: Int = 40,
    fetchPage: suspend (limit: Int, offset: Int) -> List<T>,
): List<T> {
    require(pageSize in 1..100) { "Invalid parent result page size" }
    require(maxPages in 1..100) { "Invalid parent result page count" }
    val result = mutableListOf<T>()
    repeat(maxPages) {
        val page = fetchPage(pageSize, result.size)
        result.addAll(page)
        if (page.size < pageSize) return result
    }
    return result
}

class SupabaseParentRepository : ParentDataRepository {
    override val isPreviewSource: Boolean = false

    private val client get() = SupabaseClientProvider.client

    private fun notConfiguredState(): ScreenUiState.DataUnavailable = ScreenUiState.DataUnavailable(
        title = "إعدادات Supabase غير مكتملة",
        description = "يرجى ضبط SUPABASE_URL و SUPABASE_ANON_KEY للاتصال بالخادم.",
    )

    override suspend fun getParentAccount(): ScreenUiState<ParentAccount> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "PARENT",
                cacheKey = "parent_profile",
            ) {
                client.postgrest.rpc("get_parent_profile").decodeList<ParentProfileDto>()
            }
            val dto = snapshot.value.firstOrNull()
                ?: return ScreenUiState.Error("بيانات غير متوفرة", "تعذر تحميل ملف ولي الأمر.")
            snapshot.toOfflineAwareSuccess(
                ParentAccount(
                    id = dto.id,
                    fullName = dto.fullName,
                    email = dto.email ?: "",
                    phone = dto.phone ?: "",
                    roleLabel = "ولي أمر موثق",
                    isPreviewMode = false,
                ),
                "ملف ولي الأمر",
            )
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل ملف ولي الأمر") }
    }

    override suspend fun getChildren(): ScreenUiState<List<ChildStudent>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "PARENT",
                cacheKey = "children",
            ) {
                client.postgrest.rpc("get_parent_children").decodeList<ParentChildDto>()
            }
            val rows = snapshot.value
            if (rows.isEmpty()) {
                return ScreenUiState.Empty(
                    title = "لا يوجد أبناء مرتبطون بعد",
                    description = "أضف ابنك باستخدام كود الدعوة الصادر من المعلم لمتابعة الحضور والواجبات والنتائج.",
                    actionLabel = "ربط ابن جديد",
                )
            }
            snapshot.toOfflineAwareSuccess(
                rows.map { dto ->
                    val tracking = when {
                        dto.absenceCountThisMonth >= 3 -> TrackingStatus.NEEDS_ATTENTION
                        dto.pendingHomeworkCount > 0 -> TrackingStatus.NEW_UPDATES
                        else -> TrackingStatus.ON_TRACK
                    }
                    val attLabel = when (dto.todayAttendanceStatus?.uppercase()) {
                        "PRESENT" -> "حاضر اليوم"
                        "ABSENT" -> "غائب اليوم"
                        "LATE" -> "متأخر اليوم"
                        "EXCUSED" -> "بعذر اليوم"
                        else -> "لم تُرصد حصة اليوم"
                    }
                    ChildStudent(
                        id = dto.familyStudentId,
                        fullName = dto.displayName,
                        gradeLevel = if (dto.teachersCount > 0) "${dto.teachersCount} مدرسين مرتبطين" else "بانتظار ربط مدرس",
                        schoolName = "مدار للأسرة",
                        avatarColorIndex = MadarDtoMappers.accentIndexFor(dto.familyStudentId),
                        trackingStatus = tracking,
                        teachersCount = dto.teachersCount,
                        pendingHomeworkCount = dto.pendingHomeworkCount,
                        upcomingExamsCount = dto.upcomingExamsCount,
                        todayAttendanceLabel = attLabel,
                        absenceCountThisMonth = dto.absenceCountThisMonth,
                        lastActivityText = if (dto.hasStudentAccount) "حساب الطالب مفعّل" else "يتابع من حساب ولي الأمر",
                        relationship = dto.relationship,
                        isPrimaryGuardian = dto.isPrimary,
                        canManageLinks = dto.canManageLinks,
                        canViewPayments = dto.canViewPayments,
                        hasStudentAccount = dto.hasStudentAccount,
                    )
                },
                "قائمة الأبناء",
            )
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل قائمة الأبناء") }
    }

    override suspend fun getTeachersForStudent(studentId: String): ScreenUiState<List<TeacherLink>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        if (studentId.isBlank()) return ScreenUiState.Empty("لا يوجد مدرسون مرتبطون", "اختر طالباً لعرض المدرسين.")
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "PARENT",
                cacheKey = "teachers:$studentId",
            ) {
                client.postgrest.rpc(
                    function = "get_parent_child_teachers",
                    parameters = buildJsonObject { put("p_family_student_id", studentId) },
                ).decodeList<ChildTeacherDto>()
            }
            if (snapshot.value.isEmpty()) {
                return ScreenUiState.Empty("لا يوجد مدرسون مرتبطون", "استخدم كود دعوة من المعلم لربطه بهذا الطالب.")
            }
            snapshot.toOfflineAwareSuccess(snapshot.value.map(MadarDtoMappers::mapTeacherLink), "مدرسو الابن")
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل مدرسي الطالب") }
    }

    override suspend fun getAllTeachers(): ScreenUiState<List<TeacherLink>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "PARENT",
                cacheKey = "all_teachers",
            ) {
                client.postgrest.rpc("get_parent_teachers_with_student_codes").decodeList<ChildTeacherDto>()
            }
            if (snapshot.value.isEmpty()) {
                return ScreenUiState.Empty("لا يوجد مدرسون مرتبطون", "سيظهر هنا جميع المدرسين المرتبطين بأبنائك.")
            }
            snapshot.toOfflineAwareSuccess(snapshot.value.map(MadarDtoMappers::mapTeacherLink), "مدرسو الأسرة")
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل المدرسين") }
    }

    override suspend fun getRecentActivities(studentId: String): ScreenUiState<List<ActivityEvent>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        if (studentId.isBlank()) return ScreenUiState.Empty("لا توجد أحداث حديثة", "اختر طالباً لعرض آخر التحديثات.")
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "PARENT",
                cacheKey = "activities:$studentId",
            ) {
                client.postgrest.rpc(
                    function = "get_parent_child_activity",
                    parameters = buildJsonObject {
                        put("p_family_student_id", studentId)
                        put("p_limit", 25)
                        put("p_offset", 0)
                    },
                ).decodeList<ActivityDto>()
            }
            if (snapshot.value.isEmpty()) return ScreenUiState.Empty("لا توجد أحداث حديثة", "ستظهر تحديثات الحضور والواجبات والنتائج هنا.")
            snapshot.toOfflineAwareSuccess(
                snapshot.value.map { dto ->
                    val dest = when (dto.eventType) {
                        "ATTENDANCE" -> NotificationDestination.ATTENDANCE
                        "HOMEWORK" -> NotificationDestination.HOMEWORK
                        else -> NotificationDestination.EXAMS
                    }
                    ActivityEvent(
                        id = dto.sourceId,
                        studentId = dto.familyStudentId,
                        studentName = "",
                        teacherId = dto.teacherId,
                        teacherName = dto.teacherName,
                        eventTypeLabel = dto.eventType,
                        title = dto.title,
                        timestampLabel = dto.createdAt.take(16).replace("T", " "),
                        destination = dest,
                    )
                },
                "آخر الأنشطة",
            )
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل آخر التحديثات") }
    }

    override suspend fun getUpcomingScheduleItems(studentId: String): ScreenUiState<List<UpcomingScheduleItem>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "PARENT",
                cacheKey = "upcoming_schedule:${studentId.ifBlank { "all" }}",
            ) {
                client.postgrest.rpc(
                    function = "get_parent_schedule",
                    parameters = buildJsonObject {
                        if (studentId.isNotBlank()) put("p_family_student_id", studentId)
                    },
                ).decodeList<ScheduleDto>()
            }
            if (snapshot.value.isEmpty()) return ScreenUiState.Empty("لا توجد حصص قادمة", "ستظهر الحصص المجدولة هنا بعد الربط.")
            snapshot.toOfflineAwareSuccess(
                snapshot.value.take(10).map { dto ->
                    val (_, dayLabel) = MadarDtoMappers.dayOfWeekToIndex(dto.dayOfWeek)
                    UpcomingScheduleItem(
                        id = "${dto.sourceId}_${dto.dayOfWeek}_${dto.familyStudentId}",
                        studentId = dto.familyStudentId,
                        teacherId = dto.teacherId,
                        teacherName = dto.teacherName,
                        subjectName = dto.subjectName ?: "مادة دراسية",
                        title = dto.groupName,
                        timeLabel = "$dayLabel • ${dto.startTime.take(5)} - ${dto.endTime.take(5)}",
                        isExam = false,
                        accentIndex = MadarDtoMappers.accentIndexFor(dto.teacherId),
                    )
                },
                "جدول الحصص",
            )
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل الحصص القادمة") }
    }

    override suspend fun getAttendanceRecords(studentId: String): ScreenUiState<List<AttendanceRecord>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "PARENT",
                cacheKey = "attendance:${studentId.ifBlank { "all" }}",
                maxAgeMillis = 30L * 24L * 60L * 60L * 1000L,
            ) {
                client.postgrest.rpc(
                    function = "get_parent_attendance",
                    parameters = buildJsonObject {
                        if (studentId.isNotBlank()) put("p_family_student_id", studentId)
                        put("p_limit", 50)
                        put("p_offset", 0)
                    },
                ).decodeList<AttendanceDto>()
            }
            if (snapshot.value.isEmpty()) return ScreenUiState.Empty("لا يوجد سجل حضور", "لم تُسجل حصص حضور لهذا الطالب بعد.")
            snapshot.toOfflineAwareSuccess(snapshot.value.map(MadarDtoMappers::mapAttendance), "سجل الحضور")
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل سجل الحضور") }
    }

    override suspend fun getHomeworkTasks(studentId: String?): ScreenUiState<List<HomeworkTask>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "PARENT",
                cacheKey = "homework:${studentId?.takeIf { it.isNotBlank() } ?: "all"}",
            ) {
                client.postgrest.rpc(
                    function = "get_parent_homework",
                    parameters = buildJsonObject {
                        if (!studentId.isNullOrBlank()) put("p_family_student_id", studentId)
                        put("p_limit", 50)
                        put("p_offset", 0)
                    },
                ).decodeList<HomeworkDto>()
            }
            if (snapshot.value.isEmpty()) return ScreenUiState.Empty("لا توجد واجبات", "ستظهر الواجبات المضافة من المدرسين هنا.")
            snapshot.toOfflineAwareSuccess(snapshot.value.map { MadarDtoMappers.mapHomework(it) }, "الواجبات")
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل الواجبات") }
    }

    override suspend fun getExamResults(studentId: String): ScreenUiState<List<ExamResult>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        if (studentId.isBlank()) return ScreenUiState.Empty("لا توجد اختبارات", "اختر طالباً لعرض نتائجه.")
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "PARENT",
                // Version the cache so legacy-only snapshots cannot hide newly available essay results.
                cacheKey = "exams_v3:$studentId",
            ) {
                suspend fun loadPages(functionName: String): List<ExamDto> =
                    fetchParentExamPages(pageSize = 50, maxPages = 40) { limit, offset ->
                        client.postgrest.rpc(
                            function = functionName,
                            parameters = buildJsonObject {
                                put("p_family_student_id", studentId)
                                put("p_limit", limit)
                                put("p_offset", offset)
                            },
                        ).decodeList<ExamDto>()
                    }

                val traditional = loadPages("get_parent_exams")

                // The additive essay RPC returns approved attempts only. Keep traditional
                // results visible during rollout if the new RPC has not been deployed yet.
                val onlineEssay = try {
                    loadPages("get_parent_online_assessment_results")
                } catch (rpcError: Exception) {
                    val detail = rpcError.message.orEmpty()
                    val missingEssayRpc =
                        detail.contains("PGRST202", ignoreCase = true) ||
                            detail.contains("42883", ignoreCase = true) ||
                            (detail.contains("get_parent_online_assessment_results", ignoreCase = true) &&
                                detail.contains("schema cache", ignoreCase = true))
                    if (missingEssayRpc) emptyList() else throw rpcError
                }

                mergeParentExamResults(traditional, onlineEssay)
            }
            if (snapshot.value.isEmpty()) return ScreenUiState.Empty("لا توجد اختبارات مسجلة", "لم تُرصد نتائج اختبارات بعد.")
            snapshot.toOfflineAwareSuccess(snapshot.value.map(MadarDtoMappers::mapExam), "الاختبارات والنتائج")
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل الاختبارات") }
    }

    override suspend fun getParentOnlineRecitationResults(studentId: String): ScreenUiState<List<OnlineRecitationResult>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        if (studentId.isBlank()) return ScreenUiState.Empty("لا توجد نتائج تسميع معتمدة", "اختر طالبًا لعرض نتائجه.")
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "PARENT",
                cacheKey = "parent_online_recitation_results:$studentId",
                maxAgeMillis = 0L,
            ) {
                client.postgrest.rpc(
                    function = "get_parent_online_recitation_results",
                    parameters = buildJsonObject {
                        put("p_family_student_id", studentId)
                    },
                ).decodeList<OnlineRecitationResultDto>()
            }
            // Never surface drafts or unapproved attempts to parents.
            val approvedOnly = snapshot.value.mapNotNull(MadarDtoMappers::mapOnlineRecitationResult)
            if (approvedOnly.isEmpty()) {
                return ScreenUiState.Empty(
                    "لا توجد نتائج تسميع معتمدة",
                    "ستظهر درجات التسميع الأونلاين فقط بعد اعتمادها من المدرس.",
                )
            }
            snapshot.toOfflineAwareSuccess(approvedOnly, "نتائج التسميع المعتمدة")
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل نتائج التسميع المعتمدة") }
    }

    override suspend fun getParentOnlineAssessmentResults(
        studentId: String,
        limit: Int,
        offset: Int,
    ): ScreenUiState<List<ParentOnlineAssessmentResult>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        if (studentId.isBlank()) {
            return ScreenUiState.Empty("لا توجد نتائج امتحانات أونلاين معتمدة", "اختر طالبًا لعرض نتائجه المعتمدة.")
        }
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "PARENT",
                cacheKey = "parent_online_assessment_results:$studentId",
                maxAgeMillis = 0L,
            ) {
                client.postgrest.rpc(
                    function = "get_parent_online_assessment_results",
                    parameters = buildJsonObject {
                        put("p_family_student_id", studentId)
                        put("p_limit", limit.coerceIn(1, 100))
                        put("p_offset", offset.coerceAtLeast(0))
                    },
                ).decodeList<ParentOnlineAssessmentResultDto>()
            }
            // Security invariant: NEVER surface provisional_score, unapproved attempts, or sibling rows.
            val approvedOnly = snapshot.value.mapNotNull { it.toApprovedDomainOrNull(studentId) }
            if (approvedOnly.isEmpty()) {
                return ScreenUiState.Empty(
                    "لا توجد نتائج امتحانات أونلاين معتمدة",
                    "ستظهر النتائج النهائية هنا فقط بعد اعتماد المدرس. لا تُعرض النتائج المبدئية لولي الأمر.",
                )
            }
            snapshot.toOfflineAwareSuccess(approvedOnly, "نتائج الامتحانات الإلكترونية المعتمدة")
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل نتائج الامتحانات الإلكترونية المعتمدة") }
    }

    override suspend fun getSubjectProgressSeries(studentId: String): ScreenUiState<List<SubjectProgressSeries>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        if (studentId.isBlank()) return ScreenUiState.Empty("لا توجد بيانات تطور", "اختر طالباً لعرض منحنى التقدم.")
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "PARENT",
                cacheKey = "academic_progress:$studentId",
            ) {
                client.postgrest.rpc(
                    function = "get_parent_academic_progress",
                    parameters = buildJsonObject { put("p_family_student_id", studentId) },
                ).decodeList<AcademicProgressDto>()
            }
            if (snapshot.value.isEmpty()) return ScreenUiState.Empty("لا توجد بيانات تطور", "تظهر سلسلة التقدم عند توفر درجات اختبارات.")
            snapshot.toOfflineAwareSuccess(MadarDtoMappers.mapProgressSeries(snapshot.value), "مؤشرات التقدم")
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل التقدم الدراسي") }
    }

    override suspend fun getTeacherEvaluations(studentId: String): ScreenUiState<List<TeacherEvaluation>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        if (studentId.isBlank()) return ScreenUiState.Empty("لا توجد تقييمات", "اختر طالباً لعرض التقييمات.")
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "PARENT",
                cacheKey = "teacher_evaluations:$studentId",
            ) {
                client.postgrest.rpc(
                    function = "get_parent_monthly_reports",
                    parameters = buildJsonObject {
                        put("p_family_student_id", studentId)
                        put("p_limit", 30)
                        put("p_offset", 0)
                    },
                ).decodeList<MonthlyReportDto>()
            }
            if (snapshot.value.isEmpty()) return ScreenUiState.Empty("لا توجد تقييمات شهرية", "ستظهر ملاحظات المدرسين الشهرية هنا.")
            snapshot.toOfflineAwareSuccess(
                snapshot.value.map { dto ->
                    TeacherEvaluation(
                        id = dto.sourceId,
                        studentId = dto.familyStudentId,
                        teacherId = dto.teacherId,
                        teacherName = dto.teacherName,
                        subjectName = dto.subjectName ?: "مادة دراسية",
                        periodLabel = "${dto.reportMonth}/${dto.reportYear}",
                        ratingLabel = "تقييم المعلم",
                        strengths = dto.teacherNote,
                        recommendations = "",
                        updatedAtLabel = dto.createdAt.take(10),
                    )
                },
                "تقييمات المدرسين",
            )
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل التقييمات") }
    }

    override suspend fun getAcademicReports(studentId: String): ScreenUiState<List<AcademicReport>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        if (studentId.isBlank()) return ScreenUiState.Empty("لا توجد تقارير", "اختر طالباً لعرض التقارير.")
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "PARENT",
                cacheKey = "academic_reports:$studentId",
            ) {
                client.postgrest.rpc(
                    function = "get_parent_child_reports",
                    parameters = buildJsonObject {
                        put("p_family_student_id", studentId)
                        put("p_limit", 30)
                        put("p_offset", 0)
                    },
                ).decodeList<MonthlyReportDto>()
            }
            if (snapshot.value.isEmpty()) return ScreenUiState.Empty("لا توجد تقارير شهرية", "لم تُصدر تقارير شهرية بعد.")
            snapshot.toOfflineAwareSuccess(
                snapshot.value.map { dto ->
                    AcademicReport(
                        id = dto.sourceId,
                        studentId = dto.familyStudentId,
                        studentName = "",
                        teacherId = dto.teacherId,
                        teacherName = dto.teacherName,
                        subjectName = dto.subjectName ?: "مادة دراسية",
                        category = ReportCategory.MONTHLY,
                        periodLabel = "شهر ${dto.reportMonth} / ${dto.reportYear}",
                        reportDateLabel = dto.createdAt.take(10),
                        summaryText = dto.teacherNote.ifBlank { "تقرير المتابعة الشهري" },
                        highlights = emptyList(),
                        supportsExport = false,
                    )
                },
                "التقارير الشهرية",
            )
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل التقارير") }
    }

    override suspend fun getPaymentRecords(studentId: String?): ScreenUiState<List<PaymentRecord>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val paymentParameters = buildJsonObject {
                if (!studentId.isNullOrBlank()) put("p_family_student_id", studentId)
                put("p_limit", 50)
                put("p_offset", 0)
            }
            val snapshot = cachedRemoteSnapshot(
                role = "PARENT",
                cacheKey = "payment_balances:${studentId?.takeIf { it.isNotBlank() } ?: "all"}",
                maxAgeMillis = 7L * 24L * 60L * 60L * 1000L,
            ) {
                val rows = try {
                    client.postgrest.rpc(
                        function = "get_parent_payment_balances",
                        parameters = paymentParameters,
                    ).decodeList<ParentPaymentBalanceDto>()
                } catch (rpcError: Exception) {
                    val detail = rpcError.message.orEmpty()
                    val missingBalanceRpc =
                        detail.contains("PGRST202", ignoreCase = true) ||
                            detail.contains("42883", ignoreCase = true) ||
                            (detail.contains("get_parent_payment_balances", ignoreCase = true) &&
                                detail.contains("schema cache", ignoreCase = true))
                    if (!missingBalanceRpc) throw rpcError

                    client.postgrest.rpc(
                        function = "get_parent_payments",
                        parameters = paymentParameters,
                    ).decodeList<PaymentDto>().map { legacy ->
                        val due = legacy.amount.coerceAtLeast(0.0)
                        val paid = if (legacy.isPaid) due else 0.0
                        ParentPaymentBalanceDto(
                            sourceId = legacy.sourceId,
                            familyStudentId = legacy.familyStudentId,
                            teacherStudentId = legacy.teacherStudentId,
                            teacherId = legacy.teacherId,
                            organizationId = legacy.organizationId,
                            studentName = legacy.studentName,
                            teacherName = legacy.teacherName,
                            subjectName = legacy.subjectName,
                            paymentYear = legacy.paymentYear,
                            paymentMonth = legacy.paymentMonth,
                            dueAmount = due,
                            paidAmount = paid,
                            remainingAmount = (due - paid).coerceAtLeast(0.0),
                            paymentStatus = if (legacy.isPaid) "PAID" else "DUE",
                            lastPaidAt = legacy.paidAt,
                            createdAt = legacy.createdAt,
                        )
                    }
                }
                rows
            }
            if (snapshot.value.isEmpty()) return ScreenUiState.Empty("لا توجد سجلات مالية", "لا توجد مستحقات أو مدفوعات مسجلة حالياً.")
            snapshot.toOfflineAwareSuccess(snapshot.value.map(MadarDtoMappers::mapParentPaymentBalance), "المستحقات والمدفوعات")
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل المدفوعات") }
    }

    override suspend fun getPaymentReceipts(studentId: String?): ScreenUiState<List<PaymentReceipt>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val parameters = buildJsonObject {
                if (!studentId.isNullOrBlank()) put("p_family_student_id", studentId)
                put("p_limit", 100)
                put("p_offset", 0)
            }
            val snapshot = cachedRemoteSnapshot(
                role = "PARENT",
                cacheKey = "payment_receipts:${studentId?.takeIf { it.isNotBlank() } ?: "all"}",
                maxAgeMillis = 7L * 24L * 60L * 60L * 1000L,
            ) {
                client.postgrest.rpc("get_parent_payment_receipts", parameters).decodeList<PaymentReceiptDto>()
            }
            if (snapshot.value.isEmpty()) {
                return ScreenUiState.Empty("لا توجد إيصالات بعد", "ستظهر هنا كل دفعة تم تسجيلها للابن، بما فيها الدفعات الجزئية.")
            }
            snapshot.toOfflineAwareSuccess(snapshot.value.map(MadarDtoMappers::mapPaymentReceipt), "إيصالات الدفع")
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل إيصالات الدفع") }
    }

    override suspend fun getWeeklySchedule(): ScreenUiState<List<ScheduleSession>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "PARENT",
                cacheKey = "weekly_schedule",
            ) {
                client.postgrest.rpc("get_parent_schedule").decodeList<ScheduleDto>()
            }
            if (snapshot.value.isEmpty()) return ScreenUiState.Empty("الجدول الأسبوعي فارغ", "ستظهر المواعيد بعد ربط المعلمين.")
            snapshot.toOfflineAwareSuccess(snapshot.value.map { MadarDtoMappers.mapSchedule(it) }, "الجدول الأسبوعي")
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل الجدول الأسبوعي") }
    }

    override suspend fun getAnnouncements(studentId: String?): ScreenUiState<List<AnnouncementItem>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "PARENT",
                cacheKey = "announcements:${studentId?.takeIf { it.isNotBlank() } ?: "all"}",
            ) {
                client.postgrest.rpc(
                    function = "get_parent_announcements",
                    parameters = buildJsonObject {
                        if (!studentId.isNullOrBlank()) put("p_family_student_id", studentId)
                        put("p_limit", 40)
                        put("p_offset", 0)
                    },
                ).decodeList<AnnouncementDto>()
            }
            if (snapshot.value.isEmpty()) return ScreenUiState.Empty("لا توجد إعلانات", "ستظهر إعلانات المعلمين الموجهة لأبنائك هنا.")
            snapshot.toOfflineAwareSuccess(snapshot.value.map(MadarDtoMappers::mapAnnouncement), "إعلانات المدرسين")
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل الإعلانات") }
    }

    override suspend fun getNotifications(): ScreenUiState<List<NotificationItem>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "PARENT",
                cacheKey = "notifications",
                maxAgeMillis = 7L * 24L * 60L * 60L * 1000L,
            ) {
                client.postgrest.rpc(
                    function = "get_parent_notifications",
                    parameters = buildJsonObject {
                        put("p_limit", 50)
                        put("p_offset", 0)
                    },
                ).decodeList<FamilyNotificationDto>()
            }
            if (snapshot.value.isEmpty()) return ScreenUiState.Empty("لا توجد إشعارات", "ستصلك إشعارات الحضور والواجبات والنتائج والمدفوعات هنا.")
            snapshot.toOfflineAwareSuccess(snapshot.value.map(MadarDtoMappers::mapNotification), "الإشعارات")
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل الإشعارات") }
    }

    override suspend fun getMessageThreads(studentId: String?): ScreenUiState<List<MessageThread>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val role = "PARENT"
            val keySuffix = studentId?.takeIf { it.isNotBlank() } ?: "all"
            val snapshot = try {
                cachedRemoteSnapshot(
                    role = role,
                    cacheKey = "message_threads_metadata:$keySuffix",
                    maxAgeMillis = 7L * 24L * 60L * 60L * 1000L,
                ) {
                    val threads = client.postgrest.rpc(
                        function = "get_parent_message_threads",
                        parameters = buildJsonObject {
                            if (!studentId.isNullOrBlank()) put("p_family_student_id", studentId)
                        },
                    ).decodeList<MessageThreadDto>()
                    // Inbox metadata is intentionally lightweight; history has its own encrypted cache.
                    threads.map { thread -> OfflineMessageThreadSnapshotDto(thread, emptyList()) }
                }
            } catch (error: Throwable) {
                if (!MadarOfflineCache.isConnectivityFailure(error)) throw error
                // Preserve full-history snapshots written by older app versions for offline users.
                cachedRemoteSnapshot<List<OfflineMessageThreadSnapshotDto>>(
                    role = role,
                    cacheKey = "message_threads:$keySuffix",
                    maxAgeMillis = 7L * 24L * 60L * 60L * 1000L,
                ) { throw error }
            }
            if (snapshot.value.isEmpty()) {
                return ScreenUiState.Empty("لا توجد محادثات", "يمكنك فتح قناة تواصل مع أي مدرس مرتبط من صفحة تفاصيل المدرس.")
            }
            snapshot.toOfflineAwareSuccess(
                snapshot.value.map { MadarDtoMappers.mapMessages(it.thread, it.messages, selfIsStudent = false) },
                "المحادثات",
            )
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل المحادثات") }
    }

    /** Loads only the active, parent-authorized thread. Message history and reactions are fetched concurrently. */
    /** Loads the active, parent-authorized thread and reads message data concurrently. */
    /** Loads only the active parent-authorized thread; encrypted per-thread snapshots preserve offline history. */
    suspend fun getMessageThread(threadId: String): MessageThread? {
        if (!SupabaseClientProvider.isConfigured || threadId.isBlank()) return null

        val loadedThread = try {
            val (threadSnapshot, reactionSnapshot) = coroutineScope {
                val threadRequest = async {
                    cachedRemoteSnapshot(
                        role = "PARENT",
                        cacheKey = "message_thread:$threadId",
                        maxAgeMillis = 7L * 24L * 60L * 60L * 1000L,
                    ) {
                        coroutineScope {
                            val metadataRequest = async {
                                client.postgrest.rpc(
                                    function = "get_parent_message_threads",
                                    parameters = buildJsonObject {},
                                ).decodeList<MessageThreadDto>()
                            }
                            val messagesRequest = async {
                                client.postgrest.rpc(
                                    function = "get_family_thread_messages",
                                    parameters = buildJsonObject {
                                        put("p_thread_id", threadId)
                                        put("p_limit", 50)
                                        put("p_offset", 0)
                                    },
                                ).decodeList<FamilyMessageDto>()
                            }
                            val threadDto = metadataRequest.await().firstOrNull { it.threadId == threadId }
                                ?: throw InaccessibleMessageThreadException()
                            OfflineMessageThreadSnapshotDto(threadDto, messagesRequest.await())
                        }
                    }
                }
                val reactionsRequest = async {
                    try {
                        cachedRemoteSnapshot(
                            role = "PARENT",
                            cacheKey = "message_thread_reactions:$threadId",
                            maxAgeMillis = 7L * 24L * 60L * 60L * 1000L,
                        ) {
                            client.postgrest.rpc(
                                function = "get_family_thread_message_reactions",
                                parameters = buildJsonObject { put("p_thread_id", threadId) },
                            ).decodeList<FamilyMessageReactionDto>()
                        }.value
                    } catch (error: kotlinx.coroutines.CancellationException) {
                        throw error
                    } catch (_: Throwable) {
                        // Reactions are optional UI metadata; never block the actual message history.
                        emptyList()
                    }
                }
                threadRequest.await() to reactionsRequest.await()
            }
            val reactionsByMessage = reactionSnapshot.groupBy { it.messageId }.mapValues { (_, rows) ->
                rows.map { MessageReaction(it.reaction, it.reactionCount, it.reactedByMe) }
            }
            MadarDtoMappers.mapMessages(
                threadDto = threadSnapshot.value.thread,
                messages = threadSnapshot.value.messages,
                selfIsStudent = false,
                reactionsByMessageId = reactionsByMessage,
            )
        } catch (error: InaccessibleMessageThreadException) {
            null
        } catch (error: Throwable) {
            if (!MadarOfflineCache.isConnectivityFailure(error)) throw error
            // Older releases cached full history in the encrypted inbox snapshot.
            val cached = getMessageThreads(null)
            (cached as? ScreenUiState.Success)?.data?.firstOrNull { it.id == threadId }
        }
        return loadedThread?.let {
            appendPendingOfflineChatMessages(
                thread = it,
                role = "PARENT",
                accountId = client.auth.currentUserOrNull()?.id,
            )
        }
    }

    suspend fun markMessageThreadRead(threadId: String): Result<Unit> = runCatching {
        require(threadId.isNotBlank())
        if (MadarNetworkMonitor.isOnline.value == false) {
            MadarOfflineOutbox.enqueue(
                id = UUID.randomUUID().toString(),
                role = "PARENT",
                operationType = MadarOfflineOutbox.OP_MARK_FAMILY_THREAD_READ,
                threadId = threadId,
            )
        } else try {
            client.postgrest.rpc(
                function = "mark_family_thread_read",
                parameters = buildJsonObject { put("p_thread_id", threadId) },
            )
        } catch (error: Throwable) {
            if (error is kotlinx.coroutines.CancellationException) throw error
            if (!MadarOfflineCache.isConnectivityFailure(error)) throw error
            MadarOfflineOutbox.enqueue(
                id = UUID.randomUUID().toString(),
                role = "PARENT",
                operationType = MadarOfflineOutbox.OP_MARK_FAMILY_THREAD_READ,
                threadId = threadId,
            )
        }
        Unit
    }

    override suspend fun getPendingLinkRequests(): ScreenUiState<List<PendingLinkRequest>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "PARENT",
                cacheKey = "pending_link_requests",
                maxAgeMillis = 7L * 24L * 60L * 60L * 1000L,
            ) {
                client.postgrest.rpc("get_parent_pending_links").decodeList<PendingLinkDto>()
            }
            if (snapshot.value.isEmpty()) return ScreenUiState.Empty("لا توجد طلبات معلقة", "طلبات الربط بانتظار الموافقة ستظهر هنا.")
            snapshot.toOfflineAwareSuccess(
                snapshot.value.map { dto ->
                    PendingLinkRequest(
                        id = dto.linkId,
                        studentName = dto.studentName,
                        teacherName = dto.teacherName ?: "حساب عائلي",
                        subjectName = dto.linkKind,
                        requestedAtLabel = dto.createdAt.take(10),
                        statusLabel = dto.status,
                    )
                },
                "طلبات الربط",
            )
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل الطلبات المعلقة") }
    }

    override suspend fun getFamilyRelations(): ScreenUiState<List<FamilyRelation>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "PARENT",
                cacheKey = "children",
            ) {
                client.postgrest.rpc("get_parent_children").decodeList<ParentChildDto>()
            }
            if (snapshot.value.isEmpty()) {
                return ScreenUiState.Empty("لا توجد علاقات أسرية", "ستظهر هنا صلات القرابة والصلاحيات بعد ربط الأبناء.")
            }
            snapshot.toOfflineAwareSuccess(
                snapshot.value.map { child ->
                    FamilyRelation(
                        id = child.familyStudentId,
                        memberName = child.displayName,
                        roleLabel = if (child.isPrimary) "ولي الأمر الأساسي (${child.relationship})" else "متابعة أسرية (${child.relationship})",
                        linkedChildrenNames = listOf(child.displayName),
                    )
                },
                "العلاقات الأسرية",
            )
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل العلاقات الأسرية") }
    }

    override suspend fun evaluateLinkCode(code: String): LinkCodePreviewResult =
        redeemLinkCode(code = code, targetFamilyStudentId = null, studentDisplayName = null)

    suspend fun redeemLinkCode(
        code: String,
        targetFamilyStudentId: String?,
        studentDisplayName: String?,
        relationship: String = "guardian",
    ): LinkCodePreviewResult {
        if (!SupabaseClientProvider.isConfigured) {
            return LinkCodePreviewResult(
                validationState = LinkCodeValidationState.INVALID,
                message = "إعدادات Supabase غير مكتملة أو غير صالحة.",
            )
        }
        return runCatching {
        val clean = code.trim()
        if (clean.length < 8) {
            return LinkCodePreviewResult(
                validationState = LinkCodeValidationState.INVALID,
                message = "أدخل كود الدعوة كاملاً (8 أحرف فأكثر).",
            )
        }
        val res = client.postgrest.rpc(
            function = "redeem_student_link_code",
            parameters = buildJsonObject {
                put("p_code", clean)
                if (!targetFamilyStudentId.isNullOrBlank()) put("p_target_family_student_id", targetFamilyStudentId)
                if (!studentDisplayName.isNullOrBlank()) put("p_student_display_name", studentDisplayName.trim())
                put("p_relationship", relationship)
            },
        ).decodeList<RedeemLinkResultDto>().firstOrNull()

        if (res == null) {
            return LinkCodePreviewResult(
                validationState = LinkCodeValidationState.INVALID,
                message = "تعذر التحقق من الكود من الخادم.",
            )
        }
        if (res.success) {
            LinkCodePreviewResult(
                validationState = LinkCodeValidationState.LINK_SUCCESS,
                message = "تم ربط المدرس بالابن بنجاح. يمكنك إضافة كود مدرس آخر لنفس الابن دون إنشاء حساب جديد.",
                familyStudentId = res.familyStudentId,
                studentTeacherLinkId = res.studentTeacherLinkId,
            )
        } else {
            val code = res.errorCode?.uppercase().orEmpty()
            val state = when (code) {
                "EXPIRED", "INVITATION_EXPIRED", "INVITATION_REVOKED", "INVITATION_LOCKED" ->
                    LinkCodeValidationState.EXPIRED
                "ALREADY_LINKED", "INVITATION_REDEEMED" ->
                    LinkCodeValidationState.ALREADY_LINKED
                else -> LinkCodeValidationState.INVALID
            }
            val message = when (code) {
                "RATE_LIMITED" -> "تم إيقاف محاولات التحقق مؤقتًا لحماية حسابك. حاول مرة أخرى بعد 15 دقيقة."
                "ALREADY_LINKED" -> "سجل هذا المدرس مرتبط بالفعل بهوية أسرية. راجع قائمة المدرسين لكل ابن."
                "INVITATION_REDEEMED" -> "تم استخدام كود الدعوة من قبل. اطلب من المدرس كودًا جديدًا إذا كنت تحتاج ربطًا آخر."
                "EXPIRED", "INVITATION_EXPIRED" -> "انتهت صلاحية الدعوة. اطلب من المدرس إصدار كود جديد."
                "INVITATION_REVOKED" -> "ألغى المدرس هذه الدعوة. اطلب كودًا جديدًا."
                "INVITATION_LOCKED" -> "تم إيقاف هذه الدعوة. تواصل مع المدرس لإصدار دعوة جديدة."
                else -> MadarErrorMapper.mapCodeErrorMessage(res.errorCode)
            }
            LinkCodePreviewResult(
                validationState = state,
                message = message,
            )
        }
    }.getOrElse {
        LinkCodePreviewResult(
            validationState = LinkCodeValidationState.INVALID,
            message = "تعذر الاتصال بالخادم للتحقق من الكود.",
        )
    }
    }

    suspend fun createOrOpenThread(
        familyStudentId: String,
        teacherId: String,
        allowStudentParticipation: Boolean,
    ): Result<String> {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.failure(IllegalStateException("Supabase configuration is missing or invalid."))
        }
        return runCatching {
            client.postgrest.rpc(
                function = "create_family_message_thread",
                parameters = buildJsonObject {
                    put("p_family_student_id", familyStudentId)
                    put("p_teacher_id", teacherId)
                    put("p_allow_student_participation", allowStudentParticipation)
                },
            ).decodeAs<String>()
        }
    }

    suspend fun reportMessageThread(threadId: String): Result<String> = runCatching {
        require(threadId.isNotBlank()) { "معرف المحادثة غير صالح." }
        client.postgrest.rpc(
            function = "report_family_message_safety_concern",
            parameters = buildJsonObject {
                put("p_thread_id", threadId)
                put("p_reason", "OTHER")
            },
        ).decodeAs<String>()
    }

    suspend fun blockMessageThread(threadId: String): Result<Boolean> = runCatching {
        require(threadId.isNotBlank()) { "معرف المحادثة غير صالح." }
        client.postgrest.rpc(
            function = "block_family_message_thread",
            parameters = buildJsonObject {
                put("p_thread_id", threadId)
                put("p_reason", "SAFETY_CONCERN")
            },
        ).decodeAs<Boolean>()
    }

    suspend fun sendMessage(
        threadId: String,
        body: String,
        attachment: MessageAttachment? = null,
        clientRequestId: String = UUID.randomUUID().toString(),
    ): Result<String> {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.failure(IllegalStateException("Supabase configuration is missing or invalid."))
        }
        if (body.isBlank() && attachment == null) {
            return Result.failure(IllegalArgumentException("اكتب رسالة أو أرفق صورة أو تسجيلاً صوتياً أولاً."))
        }
        val messageBody = body.trim().ifBlank {
            if (attachment?.isAudio == true) "رسالة صوتية" else "مرفق"
        }
        val requestId = clientRequestId.ifBlank { UUID.randomUUID().toString() }
        return runCatching {
            var uploadedPath: String? = null
            try {
                uploadedPath = attachment?.let {
                    uploadThreadAttachment(threadId, it, requestId).getOrThrow()
                }
                val messageId = client.postgrest.rpc(
                    function = "send_family_message_idempotent",
                    parameters = buildJsonObject {
                        put("p_thread_id", threadId)
                        put("p_body", messageBody)
                        put("p_client_request_id", requestId)
                        if (uploadedPath != null) put("p_attachment_path", uploadedPath)
                    },
                ).decodeAs<String>()
                if (attachment != null && uploadedPath != null) {
                    client.postgrest.rpc(
                        function = "register_family_message_attachment",
                        parameters = buildJsonObject {
                            put("p_message_id", messageId)
                            put("p_storage_path", uploadedPath!!)
                            put("p_file_name", attachment.fileName)
                            put("p_mime_type", attachment.mimeType)
                            put("p_byte_size", attachment.byteSize)
                        },
                    )
                }
                messageId
            } catch (error: Throwable) {
                // Preserve an uploaded object after an ambiguous network failure so the same
                // idempotent request can finish registration when the connection returns.
                if (uploadedPath != null && !MadarOfflineCache.isConnectivityFailure(error)) {
                    runCatching { client.storage.from("family-message-attachments").delete(uploadedPath!!) }
                }
                throw error
            }
        }.recoverCatching { error ->
            if (!MadarOfflineCache.isConnectivityFailure(error)) throw error
            MadarOfflineOutbox.enqueue(
                id = requestId,
                role = "PARENT",
                operationType = MadarOfflineOutbox.OP_SEND_FAMILY_MESSAGE,
                threadId = threadId,
                body = messageBody,
                attachment = attachment,
            )
            "queued:$requestId"
        }
    }

    suspend fun toggleMessageReaction(messageId: String, reaction: String): Result<Unit> = runCatching {
        require(messageId.isNotBlank()) { "معرّف الرسالة غير صالح." }
        client.postgrest.rpc(
            function = "toggle_family_message_reaction",
            parameters = buildJsonObject {
                put("p_message_id", messageId)
                put("p_reaction", reaction)
            },
        )
        Unit
    }

    suspend fun uploadThreadAttachment(
        threadId: String,
        attachment: MessageAttachment,
        requestId: String = UUID.randomUUID().toString(),
    ): Result<String> {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.failure(IllegalStateException("Supabase configuration is missing or invalid."))
        }
        return runCatching {
            require(attachment.isAllowed()) { "نوع الملف أو حجمه غير مسموح" }
            val uploaderUserId = client.auth.currentUserOrNull()?.id
                ?: error("لا توجد جلسة مستخدم صالحة")
            val safeName = attachment.fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val path = "$threadId/$uploaderUserId/${requestId}_$safeName"
            client.storage.from("family-message-attachments").upload(path, attachment.content)
            path
        }
    }

    suspend fun createSignedAttachmentUrl(storagePath: String): Result<String> {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.failure(IllegalStateException("Supabase configuration is missing or invalid."))
        }
        return runCatching {
            client.storage.from("family-message-attachments").createSignedUrl(storagePath, expiresIn = 5.minutes)
        }
    }

    suspend fun markNotificationRead(notificationId: String) {
        if (!SupabaseClientProvider.isConfigured || notificationId.isBlank()) return
        try {
            client.postgrest.rpc(
                function = "mark_family_notification_read",
                parameters = buildJsonObject { put("p_notification_id", notificationId) },
            )
        } catch (error: Throwable) {
            if (MadarOfflineCache.isConnectivityFailure(error)) {
                runCatching {
                    MadarOfflineOutbox.enqueue(
                        id = UUID.randomUUID().toString(),
                        role = "PARENT",
                        operationType = MadarOfflineOutbox.OP_MARK_NOTIFICATION_READ,
                        notificationId = notificationId,
                    )
                }
            }
        }
    }

    suspend fun getNotificationPreferences(): Result<NotificationSettingsState> {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.failure(IllegalStateException("Supabase configuration is missing or invalid."))
        }
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "PARENT",
                cacheKey = "notification_preferences",
                maxAgeMillis = 30L * 24L * 60L * 60L * 1000L,
            ) {
                client.postgrest.rpc("get_notification_preferences")
                    .decodeList<NotificationPreferencesDto>()
            }
            val dto = snapshot.value.firstOrNull()
                ?: error("Notification preferences were not returned by Production.")
            val enabledTypes = buildSet {
                add(NotificationType.TEACHER_UPDATE)
                if (dto.attendanceEnabled) {
                    add(NotificationType.ATTENDANCE)
                    add(NotificationType.ABSENCE)
                }
                if (dto.homeworkEnabled) add(NotificationType.NEW_HOMEWORK)
                if (dto.examsEnabled) {
                    add(NotificationType.EXAM)
                    add(NotificationType.RESULT)
                }
                if (dto.recitationsEnabled) add(NotificationType.RECITATION)
                if (dto.announcementsEnabled) add(NotificationType.ANNOUNCEMENT)
                if (dto.paymentsEnabled) add(NotificationType.PAYMENT)
            }
            NotificationSettingsState(
                allChildrenEnabled = dto.importantAlertsEnabled,
                enabledTypes = enabledTypes,
            )
        }
    }

    suspend fun saveNotificationPreferences(prefs: NotificationSettingsState) {
        if (!SupabaseClientProvider.isConfigured) return

        val attendanceEnabled = prefs.allChildrenEnabled &&
            (NotificationType.ATTENDANCE in prefs.enabledTypes || NotificationType.ABSENCE in prefs.enabledTypes)
        val homeworkEnabled = prefs.allChildrenEnabled &&
            NotificationType.NEW_HOMEWORK in prefs.enabledTypes
        val examsEnabled = prefs.allChildrenEnabled &&
            (NotificationType.EXAM in prefs.enabledTypes || NotificationType.RESULT in prefs.enabledTypes)
        val recitationsEnabled = prefs.allChildrenEnabled &&
            NotificationType.RECITATION in prefs.enabledTypes
        val announcementsEnabled = prefs.allChildrenEnabled &&
            NotificationType.ANNOUNCEMENT in prefs.enabledTypes
        val paymentsEnabled = prefs.allChildrenEnabled &&
            NotificationType.PAYMENT in prefs.enabledTypes
        val importantAlertsEnabled = prefs.allChildrenEnabled

        suspend fun queuePreferences() {
            MadarOfflineOutbox.enqueue(
                id = UUID.randomUUID().toString(),
                role = "PARENT",
                operationType = MadarOfflineOutbox.OP_UPDATE_NOTIFICATION_PREFERENCES,
                preferenceAttendanceEnabled = attendanceEnabled,
                preferenceHomeworkEnabled = homeworkEnabled,
                preferenceExamsEnabled = examsEnabled,
                preferenceRecitationsEnabled = recitationsEnabled,
                preferenceAnnouncementsEnabled = announcementsEnabled,
                preferencePaymentsEnabled = paymentsEnabled,
                preferenceImportantAlertsEnabled = importantAlertsEnabled,
            )
        }

        if (MadarNetworkMonitor.isOnline.value == false) {
            queuePreferences()
            return
        }

        try {
            client.postgrest.rpc(
                function = "update_notification_preferences",
                parameters = buildJsonObject {
                    put("p_attendance_enabled", attendanceEnabled)
                    put("p_homework_enabled", homeworkEnabled)
                    put("p_exams_enabled", examsEnabled)
                    put("p_recitations_enabled", recitationsEnabled)
                    put("p_announcements_enabled", announcementsEnabled)
                    put("p_payments_enabled", paymentsEnabled)
                    put("p_important_alerts_enabled", importantAlertsEnabled)
                },
            )
        } catch (error: Throwable) {
            if (error is kotlinx.coroutines.CancellationException) throw error
            if (!MadarOfflineCache.isConnectivityFailure(error)) throw error
            queuePreferences()
        }
    }

    override suspend fun createStudentAccountInvitation(familyStudentId: String): Result<StudentAccountInvitation> {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.failure(IllegalStateException("Supabase configuration is missing or invalid."))
        }
        return runCatching {
            client.postgrest.rpc(
                function = "create_student_account_invitation",
                parameters = buildJsonObject {
                    put("p_family_student_id", familyStudentId)
                    put("p_ttl_hours", 48)
                },
            ).decodeList<StudentAccountInvitationDto>().first().let { dto ->
                StudentAccountInvitation(
                    invitationId = dto.invitationId,
                    inviteCode = dto.inviteCode,
                    expiresAt = dto.expiresAt,
                )
            }
        }
    }
}
