package com.example.data.repository

import com.example.data.SupabaseClientProvider
import com.example.data.remote.*
import com.example.domain.model.*
import com.example.domain.repository.StudentDataRepository
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.time.Duration.Companion.minutes

/**
 * Student-scoped Supabase repository.
 * Identity is strictly derived server-side from auth.uid() -> family_students.student_user_id.
 * Never requests arbitrary student IDs and never accesses payments or sibling records.
 */
class SupabaseStudentRepository(
    override val boundStudentId: String,
) : StudentDataRepository {
    override val isPreviewSource: Boolean = false

    private val client get() = SupabaseClientProvider.client

    private fun notConfiguredState(): ScreenUiState.DataUnavailable = ScreenUiState.DataUnavailable(
        title = "إعدادات Supabase غير مكتملة",
        description = "يرجى ضبط SUPABASE_URL و SUPABASE_ANON_KEY للاتصال بالخادم.",
    )

    override suspend fun getStudentProfile(): ScreenUiState<StudentProfileSummary> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
        val dto = client.postgrest.rpc("get_student_profile").decodeList<StudentProfileDto>().firstOrNull()
            ?: return ScreenUiState.Error("ملف الطالب غير متاح", "تعذر تحميل ملف الطالب.")
        val attLabel = when (dto.todayAttendanceStatus?.uppercase()) {
            "PRESENT" -> "حاضر اليوم"
            "ABSENT" -> "غائب اليوم"
            "LATE" -> "متأخر اليوم"
            "EXCUSED" -> "بعذر اليوم"
            else -> "لم تُرصد حصة اليوم"
        }
        ScreenUiState.Success(
            StudentProfileSummary(
                id = dto.familyStudentId,
                fullName = dto.displayName,
                email = "",
                studentCode = dto.familyStudentId.take(8).uppercase(),
                gradeLevel = dto.gradeNames.firstOrNull() ?: "ملف الطالب",
                schoolName = dto.centerNames.firstOrNull() ?: "مدار للأسرة",
                avatarColorIndex = MadarDtoMappers.accentIndexFor(dto.familyStudentId),
                trackingStatus = if (dto.pendingHomeworkCount > 0) TrackingStatus.NEW_UPDATES else TrackingStatus.ON_TRACK,
                teachersCount = dto.teachersCount,
                pendingHomeworkCount = dto.pendingHomeworkCount,
                upcomingExamsCount = client.postgrest.rpc("get_student_upcoming_exam_count").decodeAs<Int>(),
                todayAttendanceLabel = attLabel,
                isPreviewMode = false,
            ),
        )
    }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل ملف الطالب") }
    }

    override suspend fun getLinkedTeachers(): ScreenUiState<List<TeacherLink>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
        val rows = client.postgrest.rpc("get_student_teachers").decodeList<ChildTeacherDto>()
        if (rows.isEmpty()) return ScreenUiState.Empty("لا يوجد مدرسون مرتبطون بعد", "اطلب من ولي الأمر ربط مدرسك لتظهر بياناته هنا.")
        ScreenUiState.Success(rows.map(MadarDtoMappers::mapTeacherLink))
    }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل المدرسين") }
    }

    override suspend fun getRecentActivities(): ScreenUiState<List<ActivityEvent>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
        val hw = client.postgrest.rpc(
            function = "get_student_homework",
            parameters = buildJsonObject { put("p_limit", 10); put("p_offset", 0) },
        ).decodeList<HomeworkDto>()
        val ex = client.postgrest.rpc(
            function = "get_student_exams",
            parameters = buildJsonObject { put("p_limit", 10); put("p_offset", 0) },
        ).decodeList<ExamDto>()
        val combined = buildList {
            hw.forEach {
                add(
                    ActivityEvent(
                        id = it.sourceId,
                        studentId = it.familyStudentId,
                        studentName = "",
                        teacherId = it.teacherId,
                        teacherName = it.teacherName,
                        eventTypeLabel = "واجب",
                        title = it.title,
                        timestampLabel = it.homeworkDate,
                        destination = NotificationDestination.HOMEWORK,
                    ),
                )
            }
            ex.forEach {
                add(
                    ActivityEvent(
                        id = it.sourceId,
                        studentId = it.familyStudentId,
                        studentName = "",
                        teacherId = it.teacherId,
                        teacherName = it.teacherName,
                        eventTypeLabel = "اختبار",
                        title = it.examName,
                        timestampLabel = it.examDate,
                        destination = NotificationDestination.EXAMS,
                    ),
                )
            }
        }.sortedByDescending { it.timestampLabel }
        if (combined.isEmpty()) return ScreenUiState.Empty("لا توجد أنشطة حديثة", "ستظهر تحديثات الحضور والواجبات والاختبارات هنا.")
        ScreenUiState.Success(combined.take(15))
    }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل الأنشطة") }
    }

    override suspend fun getUpcomingScheduleItems(): ScreenUiState<List<UpcomingScheduleItem>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
        val rows = client.postgrest.rpc("get_student_schedule").decodeList<ScheduleDto>()
        if (rows.isEmpty()) return ScreenUiState.Empty("لا توجد حصص قادمة", "ستظهر حصصك المجدولة هنا.")
        ScreenUiState.Success(
            rows.take(10).map { dto ->
                val (_, dayLabel) = MadarDtoMappers.dayOfWeekToIndex(dto.dayOfWeek)
                UpcomingScheduleItem(
                    id = "${dto.sourceId}_${dto.dayOfWeek}",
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
        )
    }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل الحصص القادمة") }
    }

    override suspend fun getAttendanceRecords(): ScreenUiState<List<AttendanceRecord>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
        val rows = client.postgrest.rpc(
            function = "get_student_attendance",
            parameters = buildJsonObject { put("p_limit", 50); put("p_offset", 0) },
        ).decodeList<AttendanceDto>()
        if (rows.isEmpty()) return ScreenUiState.Empty("لا يوجد سجل حضور", "لم تُسجل حصص حضور لك بعد.")
        ScreenUiState.Success(rows.map(MadarDtoMappers::mapAttendance))
    }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل سجل الحضور") }
    }

    override suspend fun getHomeworkTasks(): ScreenUiState<List<HomeworkTask>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
        val rows = client.postgrest.rpc(
            function = "get_student_homework",
            parameters = buildJsonObject { put("p_limit", 50); put("p_offset", 0) },
        ).decodeList<HomeworkDto>()
        if (rows.isEmpty()) return ScreenUiState.Empty("لا توجد واجبات", "ستظهر واجباتك المضافة هنا.")
        ScreenUiState.Success(rows.map { MadarDtoMappers.mapHomework(it) })
    }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل الواجبات") }
    }

    override suspend fun getExamResults(): ScreenUiState<List<ExamResult>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
        val rows = client.postgrest.rpc(
            function = "get_student_exams",
            parameters = buildJsonObject { put("p_limit", 50); put("p_offset", 0) },
        ).decodeList<ExamDto>()
        if (rows.isEmpty()) return ScreenUiState.Empty("لا توجد اختبارات", "لم تُرصد نتائج اختبارات بعد.")
        ScreenUiState.Success(rows.map(MadarDtoMappers::mapExam))
    }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل الاختبارات") }
    }

    override suspend fun getSubjectProgressSeries(): ScreenUiState<List<SubjectProgressSeries>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
        val rows = client.postgrest.rpc("get_student_academic_progress").decodeList<AcademicProgressDto>()
        if (rows.isEmpty()) return ScreenUiState.Empty("لا توجد بيانات تقدم", "يظهر التقدم عند توفر نتائج اختبارات.")
        ScreenUiState.Success(MadarDtoMappers.mapProgressSeries(rows))
    }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل التقدم الدراسي") }
    }

    override suspend fun getTeacherEvaluations(): ScreenUiState<List<TeacherEvaluation>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
        val rows = client.postgrest.rpc(
            function = "get_student_recitations",
            parameters = buildJsonObject { put("p_limit", 30); put("p_offset", 0) },
        ).decodeList<RecitationDto>()
        if (rows.isEmpty()) return ScreenUiState.Empty("لا توجد تقييمات تسميع", "ستظهر تقييمات التسميع والملاحظات هنا.")
        ScreenUiState.Success(
            rows.map { dto ->
                TeacherEvaluation(
                    id = dto.sourceId,
                    studentId = dto.familyStudentId,
                    teacherId = dto.teacherId,
                    teacherName = dto.teacherName,
                    subjectName = dto.subjectName ?: "مادة دراسية",
                    periodLabel = dto.recitationDate,
                    ratingLabel = if (dto.score != null && dto.maxScore != null) "${dto.score}/${dto.maxScore}" else "تقييم",
                    strengths = dto.content.ifBlank { dto.title },
                    recommendations = dto.note ?: "",
                    updatedAtLabel = dto.recitationDate,
                )
            },
        )
    }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل التقييمات") }
    }

    override suspend fun getAcademicReports(): ScreenUiState<List<AcademicReport>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
        val rows = client.postgrest.rpc(
            function = "get_student_academic_reports",
            parameters = buildJsonObject { put("p_limit", 50); put("p_offset", 0) },
        ).decodeList<MonthlyReportDto>()
        if (rows.isEmpty()) return ScreenUiState.Empty("لا توجد تقارير شهرية", "ستظهر هنا التقارير التي ينشرها معلموك لحسابك.")
        ScreenUiState.Success(
            rows.map { dto ->
                AcademicReport(
                    id = dto.sourceId,
                    studentId = dto.familyStudentId,
                    studentName = "",
                    teacherId = dto.teacherId,
                    teacherName = dto.teacherName,
                    subjectName = dto.subjectName ?: "مادة دراسية",
                    category = ReportCategory.MONTHLY,
                    periodLabel = "تقرير شهر ${dto.reportMonth.toString().padStart(2, '0')}/${dto.reportYear}",
                    reportDateLabel = dto.createdAt.take(10),
                    summaryText = dto.teacherNote.ifBlank { "لم يضف المعلم ملاحظة مكتوبة لهذا التقرير." },
                    highlights = emptyList(),
                    supportsExport = false,
                )
            },
        )
    }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل التقارير") }
    }

    override suspend fun getWeeklySchedule(): ScreenUiState<List<ScheduleSession>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
        val rows = client.postgrest.rpc("get_student_schedule").decodeList<ScheduleDto>()
        if (rows.isEmpty()) return ScreenUiState.Empty("الجدول الأسبوعي فارغ", "ستظهر حصصك المجدولة هنا.")
        ScreenUiState.Success(rows.map { MadarDtoMappers.mapSchedule(it) })
    }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل الجدول") }
    }

    override suspend fun getAnnouncements(): ScreenUiState<List<AnnouncementItem>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
        val rows = client.postgrest.rpc(
            function = "get_student_announcements",
            parameters = buildJsonObject { put("p_limit", 40); put("p_offset", 0) },
        ).decodeList<AnnouncementDto>()
        if (rows.isEmpty()) return ScreenUiState.Empty("لا توجد إعلانات", "ستظهر إعلانات معلميك هنا.")
        ScreenUiState.Success(rows.map(MadarDtoMappers::mapAnnouncement))
    }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل الإعلانات") }
    }

    override suspend fun getNotifications(): ScreenUiState<List<NotificationItem>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
        val rows = client.postgrest.rpc(
            function = "get_student_notifications",
            parameters = buildJsonObject { put("p_limit", 50); put("p_offset", 0) },
        ).decodeList<FamilyNotificationDto>()
        if (rows.isEmpty()) return ScreenUiState.Empty("لا توجد إشعارات", "ستصلك تنبيهات الحضور والواجبات والاختبارات هنا.")
        // Defense-in-depth: never render PAYMENT notifications in student experience
        ScreenUiState.Success(
            rows.map(MadarDtoMappers::mapNotification)
                .filter { it.type != NotificationType.PAYMENT && it.destination != NotificationDestination.PAYMENTS },
        )
    }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل الإشعارات") }
    }

    override suspend fun getMessageThreads(): ScreenUiState<List<MessageThread>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
        val threads = client.postgrest.rpc("get_student_message_threads").decodeList<MessageThreadDto>()
        if (threads.isEmpty()) return ScreenUiState.Empty("لا توجد محادثات", "تظهر القنوات المصرح بها من ولي الأمر هنا.")
        val mapped = threads.map { t ->
            val msgs = runCatching {
                client.postgrest.rpc(
                    function = "get_family_thread_messages",
                    parameters = buildJsonObject { put("p_thread_id", t.threadId); put("p_limit", 50); put("p_offset", 0) },
                ).decodeList<FamilyMessageDto>()
            }.getOrDefault(emptyList())
            MadarDtoMappers.mapMessages(t, msgs, selfIsStudent = true)
        }
        ScreenUiState.Success(mapped)
    }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل المحادثات") }
    }

    /**
     * Loads only the requested thread from the student's server-authorized inbox.
     * The backend rejects threads where the parent has not enabled student participation.
     */
    suspend fun getMessageThread(threadId: String): Result<MessageThread?> {
        if (!SupabaseClientProvider.isConfigured || threadId.isBlank()) {
            return Result.success(null)
        }
        return runCatching {
            val thread = client.postgrest.rpc("get_student_message_threads")
                .decodeList<MessageThreadDto>()
                .firstOrNull { it.threadId == threadId }
                ?: return@runCatching null

            // The server-side inbox is the source of truth for explicit parent consent.
            runCatching {
                client.postgrest.rpc(
                    function = "mark_family_thread_read",
                    parameters = buildJsonObject { put("p_thread_id", threadId) },
                )
            }

            val messages = client.postgrest.rpc(
                function = "get_family_thread_messages",
                parameters = buildJsonObject {
                    put("p_thread_id", threadId)
                    put("p_limit", 50)
                    put("p_offset", 0)
                },
            ).decodeList<FamilyMessageDto>()
            MadarDtoMappers.mapMessages(thread, messages, selfIsStudent = true)
        }
    }

    override suspend fun evaluateTeacherJoinCode(code: String): LinkCodePreviewResult {
        if (code.isBlank()) {
            return LinkCodePreviewResult(LinkCodeValidationState.INVALID, message = "أدخل كود دعوة المعلم أولاً.")
        }
        if (!SupabaseClientProvider.isConfigured) {
            return LinkCodePreviewResult(LinkCodeValidationState.INVALID, message = "الاتصال بالخادم غير متاح حاليًا.")
        }
        return runCatching {
            val row = client.postgrest.rpc(
                function = "preview_student_teacher_invitation",
                parameters = buildJsonObject { put("p_code", code.trim()) },
            ).decodeList<StudentTeacherInvitationPreviewDto>().firstOrNull()
                ?: return@runCatching LinkCodePreviewResult(
                    LinkCodeValidationState.INVALID,
                    message = "لم يتم العثور على دعوة بهذا الكود.",
                )
            val state = when {
                row.valid -> LinkCodeValidationState.VALID
                row.errorCode.equals("EXPIRED", true) || row.errorCode.equals("INVITATION_EXPIRED", true) ->
                    LinkCodeValidationState.EXPIRED
                row.errorCode.equals("ALREADY_LINKED", true) || row.errorCode.equals("ALREADY_USED", true) ->
                    LinkCodeValidationState.ALREADY_LINKED
                else -> LinkCodeValidationState.INVALID
            }
            LinkCodePreviewResult(
                validationState = state,
                teacherName = row.teacherName,
                subjectName = row.subjectName,
                message = when (state) {
                    LinkCodeValidationState.VALID -> "الدعوة صالحة. راجع اسم المعلم ثم أكد الانضمام."
                    LinkCodeValidationState.EXPIRED -> "انتهت صلاحية الدعوة. اطلب من المعلم إنشاء كود جديد."
                    LinkCodeValidationState.ALREADY_LINKED -> "هذا المعلم مرتبط بحسابك بالفعل أو سبق استخدام الدعوة."
                    else -> if (row.errorCode.equals("RATE_LIMITED", true))
                        "تم إيقاف المحاولات مؤقتًا لكثرة الأكواد غير الصحيحة. حاول لاحقًا."
                    else "الكود غير صحيح أو لم يعد نشطًا."
                },
                familyStudentId = row.familyStudentId,
            )
        }.getOrElse { error ->
            LinkCodePreviewResult(
                LinkCodeValidationState.INVALID,
                message = error.message?.takeIf { it.isNotBlank() }
                    ?: "تعذر التحقق من الكود. تحقق من الاتصال وحاول مرة أخرى.",
            )
        }
    }

    suspend fun redeemTeacherJoinCode(code: String): Result<LinkCodePreviewResult> = runCatching {
        val response = client.postgrest.rpc(
            function = "redeem_student_teacher_invitation",
            parameters = buildJsonObject { put("p_code", code.trim()) },
        ).decodeList<RedeemLinkResultDto>().firstOrNull()
            ?: error("لم يؤكد الخادم عملية الانضمام.")
        if (response.success) {
            LinkCodePreviewResult(
                validationState = LinkCodeValidationState.LINK_SUCCESS,
                message = "تم ربط حسابك بالمعلم بنجاح. ستظهر بياناته ضمن قائمة مدرسيك.",
                familyStudentId = response.familyStudentId,
                studentTeacherLinkId = response.studentTeacherLinkId,
            )
        } else {
            val state = when (response.errorCode?.uppercase()) {
                "EXPIRED" -> LinkCodeValidationState.EXPIRED
                "ALREADY_LINKED", "ALREADY_USED" -> LinkCodeValidationState.ALREADY_LINKED
                else -> LinkCodeValidationState.INVALID
            }
            LinkCodePreviewResult(
                validationState = state,
                message = response.errorMessage ?: "لم يتم قبول الدعوة. تحقق من الكود وحاول مرة أخرى.",
                familyStudentId = response.familyStudentId,
            )
        }
    }

    suspend fun submitHomework(homeworkId: String, attachment: MessageAttachment): Result<String> {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.failure(IllegalStateException("الاتصال بالخادم غير متاح."))
        }
        return runCatching {
            require(attachment.isAllowed()) { "نوع الملف أو حجمه غير مسموح. الحد الأقصى 5 ميجابايت." }
            val userId = client.auth.currentUserOrNull()?.id ?: error("انتهت جلسة الطالب. سجل الدخول مرة أخرى.")
            val extension = when (attachment.mimeType) {
                "image/jpeg" -> "jpg"
                "image/png" -> "png"
                "image/webp" -> "webp"
                "application/pdf" -> "pdf"
                else -> error("نوع الملف غير مدعوم.")
            }
            val safeName = attachment.fileName.replace(Regex("[^A-Za-z0-9._-]"), "_").take(100)
                .ifBlank { "submission" }
            val storagePath = "$boundStudentId/$homeworkId/$userId/${System.currentTimeMillis()}_$safeName.$extension"
            val bucket = client.storage.from("family-homework-submissions")
            bucket.upload(storagePath, attachment.content)
            try {
                client.postgrest.rpc(
                    function = "submit_student_homework",
                    parameters = buildJsonObject {
                        put("p_homework_id", homeworkId)
                        put("p_storage_path", storagePath)
                        put("p_file_name", attachment.fileName.take(255))
                        put("p_mime_type", attachment.mimeType)
                        put("p_byte_size", attachment.byteSize)
                    },
                ).decodeAs<String>()
            } catch (error: Throwable) {
                runCatching { bucket.delete(storagePath) }
                throw error
            }
        }
    }

    suspend fun createSignedHomeworkSubmissionUrl(storagePath: String): Result<String> {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.failure(IllegalStateException("الاتصال بالخادم غير متاح."))
        }
        return runCatching {
            client.storage.from("family-homework-submissions").createSignedUrl(
                storagePath,
                expiresIn = 5.minutes,
            )
        }
    }

    suspend fun sendMessage(
        threadId: String,
        body: String,
        attachment: MessageAttachment? = null,
    ): Result<String> {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.failure(IllegalStateException("Supabase configuration is missing or invalid."))
        }
        return runCatching {
            val path = attachment?.let { uploadThreadAttachment(threadId, it).getOrThrow() }
            try {
                val messageId = client.postgrest.rpc(
                    function = "send_family_message",
                    parameters = buildJsonObject {
                        put("p_thread_id", threadId)
                        put("p_body", body.trim())
                        if (path != null) put("p_attachment_path", path)
                    },
                ).decodeAs<String>()
                if (attachment != null && path != null) {
                    client.postgrest.rpc(
                        function = "register_family_message_attachment",
                        parameters = buildJsonObject {
                            put("p_message_id", messageId)
                            put("p_storage_path", path)
                            put("p_file_name", attachment.fileName)
                            put("p_mime_type", attachment.mimeType)
                            put("p_byte_size", attachment.byteSize)
                        },
                    )
                }
                messageId
            } catch (error: Throwable) {
                if (path != null) runCatching { client.storage.from("family-message-attachments").delete(path) }
                throw error
            }
        }
    }

    suspend fun uploadThreadAttachment(
        threadId: String,
        attachment: MessageAttachment,
    ): Result<String> {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.failure(IllegalStateException("Supabase configuration is missing or invalid."))
        }
        return runCatching {
            require(attachment.isAllowed()) { "نوع الملف أو حجمه غير مسموح" }
            val uploaderUserId = client.auth.currentUserOrNull()?.id
                ?: error("لا توجد جلسة مستخدم صالحة")
            val safeName = attachment.fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val path = "$threadId/$uploaderUserId/${System.currentTimeMillis()}_$safeName"
            client.storage.from("family-message-attachments").upload(path, attachment.content)
            path
        }
    }

    suspend fun createSignedAttachmentUrl(storagePath: String): Result<String> {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.failure(IllegalStateException("Supabase configuration is missing or invalid."))
        }
        return runCatching {
            client.storage.from("family-message-attachments").createSignedUrl(
                storagePath,
                expiresIn = 5.minutes,
            )
        }
    }

    suspend fun markNotificationRead(notificationId: String) {
        if (!SupabaseClientProvider.isConfigured) return
        runCatching {
            client.postgrest.rpc(
                function = "mark_family_notification_read",
                parameters = buildJsonObject { put("p_notification_id", notificationId) },
            )
        }
    }
}
