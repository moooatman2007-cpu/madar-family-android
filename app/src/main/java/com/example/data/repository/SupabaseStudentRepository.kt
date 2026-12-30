package com.example.data.repository

import com.example.data.SupabaseClientProvider
import com.example.data.assessment.AssessmentQuestionManifestWorkerPolicy
import com.example.data.assessment.EssayManifestWorkerDispatchGate
import com.example.data.assessment.EssayQuestionManifestFinalizationGate
import com.example.data.MadarOfflineCache
import com.example.data.MadarOfflineOutbox
import com.example.data.MadarNetworkMonitor
import com.example.data.overlayPendingStudentPlannerMutations
import com.example.data.cachedRemoteSnapshot
import com.example.data.remote.*
import com.example.domain.model.*
import com.example.domain.repository.StudentDataRepository
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import io.github.jan.supabase.functions.functions
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.put
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlin.time.Duration.Companion.minutes
import java.util.UUID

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

    /**
     * Starts server-side OCR/grading only after the submission transaction has committed.
     * The Edge Function receives the student's existing Supabase JWT and re-validates
     * ownership before claiming any jobs. Worker/provider failure must never undo a
     * successfully submitted exam; the durable job remains available for teacher review.
     */
    private suspend fun triggerEssayGradingWorker(attemptId: String): Boolean =
        EssayManifestWorkerDispatchGate.dispatchOnce(attemptId) {
            try {
                client.functions.invoke(
                    function = "process-online-assessment",
                    body = buildJsonObject { put("attempt_id", attemptId) },
                )
                true
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                // Keep the group PENDING and the encrypted pages locally so a later retry
                // can safely dispatch again using the same attempt-level idempotency gate.
                false
            }
        }

    /**
     * Stores an explicit, deterministic question page manifest after the V2 submit RPC.
     * Expected page counts come from the student's persisted local page list; the database
     * compares that manifest with server-confirmed documents and records any missing orders.
     * Failure here never rolls back a successful submission or deletes a local encrypted page.
     */
    private suspend fun finalizeQuestionPageManifestsV1(
        attemptId: String,
        essayPages: List<EssayAnswerPage>,
    ): Result<Boolean> = EssayQuestionManifestFinalizationGate.finalizeOnce(attemptId) {
        performQuestionPageManifestsV1(attemptId, essayPages)
    }

    private suspend fun performQuestionPageManifestsV1(
        attemptId: String,
        essayPages: List<EssayAnswerPage>,
    ): Result<Boolean> {
        if (attemptId.isBlank()) {
            return Result.failure(IllegalArgumentException("QUESTION_MANIFEST_ATTEMPT_INVALID"))
        }
        if (essayPages.isEmpty()) return Result.success(false)

        return try {
            require(essayPages.all {
                it.uploadConfirmed &&
                    it.isUploaded &&
                    !it.uploadedStoragePath.isNullOrBlank() &&
                    it.syncState == EssayAnswerPage.SYNC_STATE_CONFIRMED
            }) { "QUESTION_MANIFEST_PAGES_NOT_ALL_CONFIRMED" }

            val manifestResponses = mutableListOf<StudentOnlineAssessmentQuestionPageManifestV1Dto>()
            essayPages.groupBy { it.questionId }.forEach { (questionId, pages) ->
                val ordered = pages.sortedBy { it.pageOrder }
                val pageIds = ordered.map { it.pageId }
                val pageOrders = ordered.map { it.pageOrder }

                // Never silently discard a bad page from the manifest. The server derives
                // manifest_document_ids only from confirmed Storage-upload records.
                require(questionId.isNotBlank() && ordered.isNotEmpty()) {
                    "QUESTION_MANIFEST_IDENTITY_INVALID"
                }
                require(pageIds.none(String::isBlank) && pageIds.distinct().size == pageIds.size) {
                    "QUESTION_MANIFEST_DUPLICATE_PAGE_ID"
                }
                require(ordered.size in 1..OnlineAssessmentV2.MAX_ESSAY_PAGES_PER_QUESTION &&
                    pageOrders.all { it in 1..OnlineAssessmentV2.MAX_ESSAY_PAGES_PER_QUESTION } &&
                    pageOrders.distinct().size == pageOrders.size
                ) {
                    "QUESTION_MANIFEST_PAGE_ORDER_INVALID"
                }

                val pageIdentity = ordered.joinToString("|") { "${it.pageId}:${it.pageOrder}" }
                val requestKey = UUID.nameUUIDFromBytes(
                    "madar-question-page-manifest-v1:$attemptId:$questionId:$pageIdentity".toByteArray(),
                ).toString()

                val manifestResponse = client.postgrest.rpc(
                    function = "finalize_student_online_assessment_question_page_manifest_v1",
                    parameters = buildJsonObject {
                        put("p_attempt_id", attemptId)
                        put("p_question_id", questionId)
                        put("p_expected_page_orders", buildJsonArray {
                            ordered.forEach { page -> add(page.pageOrder) }
                        })
                        put("p_request_key", requestKey)
                    },
                ).decodeAs<StudentOnlineAssessmentQuestionPageManifestV1Dto>()

                // A 200/RPC response can still say MANIFEST_INCOMPLETE. Every declared page
                // must be present before this question can contribute to a Worker dispatch.
                require(manifestResponse.isCompleteFor(ordered.size)) {
                    "QUESTION_MANIFEST_INCOMPLETE"
                }
                manifestResponses += manifestResponse
            }

            Result.success(AssessmentQuestionManifestWorkerPolicy.shouldTrigger(manifestResponses))
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            // Do not log exception text, request parameters, page IDs, image paths or user data.
            android.util.Log.w("SupabaseStudentRepository", "QUESTION_MANIFEST_FINALIZATION_FAILED")
            Result.failure(IllegalStateException("QUESTION_MANIFEST_FINALIZATION_FAILED"))
        }
    }

    private fun notConfiguredState(): ScreenUiState.DataUnavailable = ScreenUiState.DataUnavailable(
        title = "إعدادات Supabase غير مكتملة",
        description = "يرجى ضبط SUPABASE_URL و SUPABASE_ANON_KEY للاتصال بالخادم.",
    )

    override suspend fun getStudentProfile(): ScreenUiState<StudentProfileSummary> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "STUDENT",
                cacheKey = "student_profile:$boundStudentId",
            ) {
                val profile = client.postgrest.rpc("get_student_profile")
                    .decodeList<StudentProfileDto>().firstOrNull()
                    ?: error("ملف الطالب غير متاح")
                val upcoming = client.postgrest.rpc("get_student_upcoming_exam_count").decodeAs<Int>()
                StudentProfileSnapshotDto(profile, upcoming)
            }
            val dto = snapshot.value.profile
            val attLabel = when (dto.todayAttendanceStatus?.uppercase()) {
                "PRESENT" -> "حاضر اليوم"
                "ABSENT" -> "غائب اليوم"
                "LATE" -> "متأخر اليوم"
                "EXCUSED" -> "بعذر اليوم"
                else -> "لم تُرصد حصة اليوم"
            }
            snapshot.toOfflineAwareSuccess(
                StudentProfileSummary(
                    id = dto.familyStudentId,
                    fullName = dto.displayName,
                    email = "",
                    // A Family student can have a different attendance code with each teacher.
                    // Real codes are shown on the linked-teacher QR cards, not fabricated from UUIDs.
                    studentCode = "",
                    gradeLevel = dto.gradeNames.firstOrNull() ?: "ملف الطالب",
                    schoolName = dto.centerNames.firstOrNull() ?: "مدار للأسرة",
                    avatarColorIndex = MadarDtoMappers.accentIndexFor(dto.familyStudentId),
                    trackingStatus = if (dto.pendingHomeworkCount > 0) TrackingStatus.NEW_UPDATES else TrackingStatus.ON_TRACK,
                    teachersCount = dto.teachersCount,
                    pendingHomeworkCount = dto.pendingHomeworkCount,
                    upcomingExamsCount = snapshot.value.upcomingExamsCount,
                    todayAttendanceLabel = attLabel,
                    isPreviewMode = false,
                ),
                "ملف الطالب",
            )
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل ملف الطالب") }
    }

    override suspend fun getLinkedTeachers(): ScreenUiState<List<TeacherLink>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "STUDENT",
                cacheKey = "student_teachers:$boundStudentId",
            ) {
                client.postgrest.rpc("get_student_teachers").decodeList<ChildTeacherDto>()
            }
            if (snapshot.value.isEmpty()) return ScreenUiState.Empty("لا يوجد مدرسون مرتبطون بعد", "اطلب من المدرس كود دعوة وأدخله لربط حسابك به.")
            snapshot.toOfflineAwareSuccess(snapshot.value.map(MadarDtoMappers::mapTeacherLink), "مدرسوك")
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل المدرسين") }
    }

    override suspend fun getRecentActivities(): ScreenUiState<List<ActivityEvent>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "STUDENT",
                cacheKey = "student_activities:$boundStudentId",
            ) {
                val homework = client.postgrest.rpc(
                    function = "get_student_homework",
                    parameters = buildJsonObject { put("p_limit", 10); put("p_offset", 0) },
                ).decodeList<HomeworkDto>()
                val exams = client.postgrest.rpc(
                    function = "get_student_exams",
                    parameters = buildJsonObject { put("p_limit", 10); put("p_offset", 0) },
                ).decodeList<ExamDto>()
                StudentActivitySnapshotDto(homework, exams)
            }
            val combined = buildList {
                snapshot.value.homework.forEach { item ->
                    add(
                        ActivityEvent(
                            id = item.sourceId,
                            studentId = item.familyStudentId,
                            studentName = "",
                            teacherId = item.teacherId,
                            teacherName = item.teacherName,
                            eventTypeLabel = "واجب",
                            title = item.title,
                            timestampLabel = item.homeworkDate,
                            destination = NotificationDestination.HOMEWORK,
                        ),
                    )
                }
                snapshot.value.exams.forEach { item ->
                    add(
                        ActivityEvent(
                            id = item.sourceId,
                            studentId = item.familyStudentId,
                            studentName = "",
                            teacherId = item.teacherId,
                            teacherName = item.teacherName,
                            eventTypeLabel = "اختبار",
                            title = item.examName,
                            timestampLabel = item.examDate,
                            destination = NotificationDestination.EXAMS,
                        ),
                    )
                }
            }.sortedByDescending { it.timestampLabel }
            if (combined.isEmpty()) return ScreenUiState.Empty("لا توجد أنشطة حديثة", "ستظهر تحديثات الحضور والواجبات والاختبارات هنا.")
            snapshot.toOfflineAwareSuccess(combined.take(15), "أنشطتك الأخيرة")
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل الأنشطة") }
    }

    override suspend fun getUpcomingScheduleItems(): ScreenUiState<List<UpcomingScheduleItem>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "STUDENT",
                cacheKey = "student_upcoming_schedule:$boundStudentId",
            ) {
                val recurring = client.postgrest.rpc("get_student_schedule").decodeList<ScheduleDto>()
                val dated = client.postgrest.rpc("get_student_lesson_sessions")
                    .decodeList<StudentLessonSessionDto>()
                StudentScheduleSnapshotDto(recurring = recurring, dated = dated)
            }
            val today = java.time.LocalDate.now()
            val now = java.time.LocalTime.now()
            val dayIndexToday = today.dayOfWeek.value % 7
            val datedItems = snapshot.value.dated
                .filter { dto ->
                    val status = dto.sessionStatus.uppercase()
                    dto.sessionDate >= today.toString() && status !in setOf("CANCELLED", "COMPLETED")
                }
                .map { dto ->
                    val (_, dayLabel) = MadarDtoMappers.dayOfWeekToIndex(
                        java.time.LocalDate.parse(dto.sessionDate).dayOfWeek.name
                    )
                    UpcomingScheduleItem(
                        id = "lesson_" + dto.sourceId,
                        studentId = dto.familyStudentId,
                        teacherId = dto.teacherId,
                        teacherName = dto.teacherName,
                        subjectName = dto.subjectName,
                        title = dto.groupName,
                        timeLabel = dto.sessionDate + " • " + dayLabel + " • " + dto.startTime.take(5) + " - " + dto.endTime.take(5),
                        isExam = false,
                        accentIndex = MadarDtoMappers.accentIndexFor(dto.teacherId),
                        sessionDate = dto.sessionDate,
                        sessionStatus = dto.sessionStatus,
                    )
                }
            val recurringItems = snapshot.value.recurring.mapNotNull { dto ->
                val (dayIndex, dayLabel) = MadarDtoMappers.dayOfWeekToIndex(dto.dayOfWeek)
                var daysUntil = (dayIndex - dayIndexToday + 7) % 7
                val start = runCatching { java.time.LocalTime.parse(dto.startTime.take(5)) }.getOrNull()
                if (daysUntil == 0 && start != null && !start.isAfter(now)) daysUntil = 7
                val nextDate = today.plusDays(daysUntil.toLong()).toString()
                UpcomingScheduleItem(
                    id = dto.sourceId + "_" + dto.dayOfWeek,
                    studentId = dto.familyStudentId,
                    teacherId = dto.teacherId,
                    teacherName = dto.teacherName,
                    subjectName = dto.subjectName ?: "مادة دراسية",
                    title = dto.groupName,
                    timeLabel = nextDate + " • " + dayLabel + " • " + dto.startTime.take(5) + " - " + dto.endTime.take(5),
                    isExam = false,
                    accentIndex = MadarDtoMappers.accentIndexFor(dto.teacherId),
                    sessionDate = nextDate,
                    sessionStatus = "RECURRING",
                )
            }
            val items = (datedItems + recurringItems)
                .distinctBy { it.id }
                .sortedWith(compareBy<UpcomingScheduleItem> { it.sessionDate ?: "9999-99-99" }.thenBy { it.timeLabel })
                .take(10)
            if (items.isEmpty()) return ScreenUiState.Empty("لا توجد حصص قادمة", "ستظهر هنا أقرب حصصك الفعلية والمواعيد الأسبوعية.")
            snapshot.toOfflineAwareSuccess(items, "أقرب حصصك")
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل الحصص القادمة") }
    }

    override suspend fun getAttendanceRecords(): ScreenUiState<List<AttendanceRecord>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "STUDENT",
                cacheKey = "student_attendance:$boundStudentId",
                maxAgeMillis = 30L * 24L * 60L * 60L * 1000L,
            ) {
                client.postgrest.rpc(
                    function = "get_student_attendance",
                    parameters = buildJsonObject { put("p_limit", 50); put("p_offset", 0) },
                ).decodeList<AttendanceDto>()
            }
            if (snapshot.value.isEmpty()) return ScreenUiState.Empty("لا يوجد سجل حضور", "لم تُسجل حصص حضور لك بعد.")
            snapshot.toOfflineAwareSuccess(snapshot.value.map(MadarDtoMappers::mapAttendance), "سجل حضورك")
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل سجل الحضور") }
    }

    override suspend fun getStudentPersonalItems(): ScreenUiState<List<StudentPersonalItem>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "STUDENT",
                cacheKey = "student_personal_items:$boundStudentId",
            ) {
                client.postgrest.rpc("get_student_personal_items")
                    .decodeList<StudentPersonalItemDto>()
            }
            val accountId = client.auth.currentUserOrNull()?.id
                ?: error("جلسة الطالب غير متاحة على هذا الجهاز.")
            val pending = MadarOfflineCache.pendingMutations(accountId, "STUDENT")
                .filter { it.payload.boundStudentId == boundStudentId }
            val merged = overlayPendingStudentPlannerMutations(
                serverItems = snapshot.value.map(StudentPersonalItemDto::toDomain),
                pendingMutations = pending,
                boundStudentId = boundStudentId,
            )
            if (merged.isEmpty()) {
                ScreenUiState.Empty(
                    "جدولك الشخصي فاضي",
                    "أضف ملاحظة أو مهمة أو تذكيرًا، وسيظهر كل شيء هنا مرتبًا حسب موعده.",
                    "إضافة أول عنصر",
                )
            } else {
                val success = snapshot.toOfflineAwareSuccess(merged, "جدولك الشخصي")
                val hasPendingPlannerWrites = pending.any {
                    it.payload.operationType in setOf(
                        MadarOfflineOutbox.OP_SAVE_STUDENT_PERSONAL_ITEM,
                        MadarOfflineOutbox.OP_SET_STUDENT_PERSONAL_ITEM_COMPLETED,
                        MadarOfflineOutbox.OP_DELETE_STUDENT_PERSONAL_ITEM,
                    )
                }
                if (hasPendingPlannerWrites) {
                    success.copy(
                        isPartial = true,
                        partialNotice = "توجد تغييرات محفوظة بأمان على هذا الجهاز وبانتظار المزامنة عند عودة الإنترنت.",
                    )
                } else {
                    success
                }
            }
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل جدولك الشخصي") }
    }

    override suspend fun saveStudentPersonalItem(item: StudentPersonalItem): Result<StudentPersonalItem> =
        runCatching {
            check(SupabaseClientProvider.isConfigured) { "الاتصال بالخادم غير متاح." }
            require(item.title.isNotBlank()) { "اكتب عنوانًا للعنصر." }
            val stableItemId = item.id.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
            val cleanItem = item.copy(
                id = stableItemId,
                title = item.title.trim(),
                details = item.details?.trim()?.takeIf { it.isNotEmpty() },
                subjectName = item.subjectName?.trim()?.takeIf { it.isNotEmpty() },
                isPendingSync = false,
            )
            if (MadarNetworkMonitor.isOnline.value == false) {
                MadarOfflineOutbox.enqueue(
                    id = UUID.randomUUID().toString(),
                    role = "STUDENT",
                    operationType = MadarOfflineOutbox.OP_SAVE_STUDENT_PERSONAL_ITEM,
                    boundStudentId = boundStudentId,
                    personalItemId = stableItemId,
                    personalItemType = cleanItem.type.name,
                    personalItemTitle = cleanItem.title,
                    personalItemDetails = cleanItem.details,
                    personalItemSubjectName = cleanItem.subjectName,
                    personalItemDueAt = cleanItem.dueAt,
                    personalItemRemindAt = cleanItem.remindAt,
                )
                return@runCatching cleanItem.copy(
                    createdAt = cleanItem.createdAt.ifBlank { java.time.Instant.now().toString() },
                    updatedAt = java.time.Instant.now().toString(),
                    isPendingSync = true,
                )
            }
            try {
                val row = client.postgrest.rpc(
                    function = "save_student_personal_item",
                    parameters = buildJsonObject {
                        put("p_item_id", stableItemId)
                        put("p_item_type", cleanItem.type.name)
                        put("p_title", cleanItem.title)
                        put("p_details", cleanItem.details?.let(::JsonPrimitive) ?: JsonNull)
                        put("p_subject_name", cleanItem.subjectName?.let(::JsonPrimitive) ?: JsonNull)
                        put("p_due_at", cleanItem.dueAt?.let(::JsonPrimitive) ?: JsonNull)
                        put("p_remind_at", cleanItem.remindAt?.let(::JsonPrimitive) ?: JsonNull)
                    },
                ).decodeList<StudentPersonalItemDto>().firstOrNull()
                    ?: error("لم يؤكد الخادم حفظ العنصر.")
                row.toDomain()
            } catch (error: Throwable) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                if (!MadarOfflineCache.isConnectivityFailure(error)) throw error
                MadarOfflineOutbox.enqueue(
                    id = UUID.randomUUID().toString(),
                    role = "STUDENT",
                    operationType = MadarOfflineOutbox.OP_SAVE_STUDENT_PERSONAL_ITEM,
                    boundStudentId = boundStudentId,
                    personalItemId = stableItemId,
                    personalItemType = cleanItem.type.name,
                    personalItemTitle = cleanItem.title,
                    personalItemDetails = cleanItem.details,
                    personalItemSubjectName = cleanItem.subjectName,
                    personalItemDueAt = cleanItem.dueAt,
                    personalItemRemindAt = cleanItem.remindAt,
                )
                cleanItem.copy(
                    createdAt = cleanItem.createdAt.ifBlank { java.time.Instant.now().toString() },
                    updatedAt = java.time.Instant.now().toString(),
                    isPendingSync = true,
                )
            }
        }

    override suspend fun setStudentPersonalItemCompleted(itemId: String, completed: Boolean): Result<Unit> =
        runCatching {
            require(itemId.isNotBlank())
            if (MadarNetworkMonitor.isOnline.value == false) {
                MadarOfflineOutbox.enqueue(
                    id = UUID.randomUUID().toString(),
                    role = "STUDENT",
                    operationType = MadarOfflineOutbox.OP_SET_STUDENT_PERSONAL_ITEM_COMPLETED,
                    boundStudentId = boundStudentId,
                    personalItemId = itemId,
                    personalItemCompleted = completed,
                )
                Unit
            } else try {
                val updated = client.postgrest.rpc(
                    function = "set_student_personal_item_completed",
                    parameters = buildJsonObject {
                        put("p_item_id", itemId)
                        put("p_is_completed", completed)
                    },
                ).decodeAs<Boolean>()
                check(updated) { "العنصر غير موجود أو لم يعد تابعًا لحسابك." }
            } catch (error: Throwable) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                if (!MadarOfflineCache.isConnectivityFailure(error)) throw error
                MadarOfflineOutbox.enqueue(
                    id = UUID.randomUUID().toString(),
                    role = "STUDENT",
                    operationType = MadarOfflineOutbox.OP_SET_STUDENT_PERSONAL_ITEM_COMPLETED,
                    boundStudentId = boundStudentId,
                    personalItemId = itemId,
                    personalItemCompleted = completed,
                )
                Unit
            }
        }

    override suspend fun deleteStudentPersonalItem(itemId: String): Result<Unit> =
        runCatching {
            require(itemId.isNotBlank())
            if (MadarNetworkMonitor.isOnline.value == false) {
                MadarOfflineOutbox.enqueue(
                    id = UUID.randomUUID().toString(),
                    role = "STUDENT",
                    operationType = MadarOfflineOutbox.OP_DELETE_STUDENT_PERSONAL_ITEM,
                    boundStudentId = boundStudentId,
                    personalItemId = itemId,
                )
                Unit
            } else try {
                val deleted = client.postgrest.rpc(
                    function = "delete_student_personal_item_idempotent",
                    parameters = buildJsonObject { put("p_item_id", itemId) },
                ).decodeAs<Boolean>()
                check(deleted) { "تعذر تأكيد حذف العنصر." }
                Unit
            } catch (error: Throwable) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                if (!MadarOfflineCache.isConnectivityFailure(error)) throw error
                MadarOfflineOutbox.enqueue(
                    id = UUID.randomUUID().toString(),
                    role = "STUDENT",
                    operationType = MadarOfflineOutbox.OP_DELETE_STUDENT_PERSONAL_ITEM,
                    boundStudentId = boundStudentId,
                    personalItemId = itemId,
                )
                Unit
            }
        }

    override suspend fun getHomeworkTasks(): ScreenUiState<List<HomeworkTask>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "STUDENT",
                cacheKey = "student_homework:$boundStudentId",
            ) {
                client.postgrest.rpc(
                    function = "get_student_homework",
                    parameters = buildJsonObject { put("p_limit", 50); put("p_offset", 0) },
                ).decodeList<HomeworkDto>()
            }
            if (snapshot.value.isEmpty()) return ScreenUiState.Empty("لا توجد واجبات", "ستظهر واجباتك المضافة هنا.")
            snapshot.toOfflineAwareSuccess(snapshot.value.map(MadarDtoMappers::mapHomework), "الواجبات")
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل الواجبات") }
    }

    override suspend fun getStudentHomeworkSubmissions(): ScreenUiState<List<StudentHomeworkSubmission>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "STUDENT",
                cacheKey = "student_homework_submissions:$boundStudentId",
                maxAgeMillis = 60_000L,
            ) {
                client.postgrest.rpc("get_student_homework_submissions")
                    .decodeList<StudentHomeworkSubmissionDto>()
            }
            if (snapshot.value.isEmpty()) {
                return ScreenUiState.Empty(
                    "لا توجد تسليمات بعد",
                    "ستظهر حالة التسليم ودرجة المدرس وملاحظات التصحيح هنا.",
                )
            }
            snapshot.toOfflineAwareSuccess(
                snapshot.value.map { dto ->
                    StudentHomeworkSubmission(
                        id = dto.id,
                        homeworkId = dto.homeworkId,
                        teacherId = dto.teacherId,
                        teacherName = dto.teacherName,
                        fileName = dto.fileName,
                        storageBucket = dto.storageBucket,
                        storagePath = dto.storagePath,
                        mimeType = dto.mimeType,
                        byteSize = dto.byteSize,
                        note = dto.note,
                        status = dto.status,
                        score = dto.score,
                        maxScore = dto.maxScore,
                        feedback = dto.feedback,
                        submittedAt = dto.submittedAt,
                        reviewedAt = dto.reviewedAt,
                    )
                },
                "تسليمات الواجبات وتصحيح المدرسين",
            )
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل حالة تسليمات الواجبات") }
    }

    override suspend fun getStudentOnlineAssessments(): ScreenUiState<List<OnlineAssessment>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "STUDENT",
                cacheKey = "student_online_assessments:$boundStudentId",
                maxAgeMillis = 0L,
            ) {
                client.postgrest.rpc("get_student_online_assessments")
                    .decodeList<StudentOnlineAssessmentDto>()
            }
            if (snapshot.value.isEmpty()) {
                return ScreenUiState.Empty(
                    "لا توجد امتحانات إلكترونية",
                    "ستظهر هنا الامتحانات المنشورة من المدرسين المرتبطين بحسابك.",
                )
            }
            snapshot.toOfflineAwareSuccess(
                snapshot.value.map { dto ->
                    OnlineAssessment(
                        targetId = dto.targetId,
                        assessmentId = dto.assessmentId,
                        teacherId = dto.teacherId,
                        title = dto.title,
                        subject = dto.subject,
                        startsAt = dto.startsAt,
                        endsAt = dto.endsAt,
                        retakesAllowed = dto.retakesAllowed,
                        retakeStartsAt = dto.retakeStartsAt,
                        retakeEndsAt = dto.retakeEndsAt,
                        maxScore = dto.maxScore,
                        timeLimitMinutes = dto.timeLimitMinutes,
                        targetStatus = dto.targetStatus,
                        attemptsCount = dto.attemptsCount,
                        attemptSequence = dto.attemptSequence,
                        maxAttempts = dto.maxAttempts,
                        lastAttemptId = dto.lastAttemptId,
                        lastAttemptStatus = dto.lastAttemptStatus,
                        lastSubmittedAt = dto.lastSubmittedAt,
                        lastScore = if (dto.lastAttemptStatus.equals("APPROVED", ignoreCase = true)) dto.lastScore else null,
                        teacherName = dto.teacherName.orEmpty(),
                        instructions = dto.instructions.orEmpty(),
                        questions = dto.questions.map { question ->
                            OnlineAssessmentQuestion(
                                id = question.id,
                                questionNumber = question.questionNumber,
                                questionType = question.questionType,
                                prompt = question.prompt,
                                maxScore = question.maxScore,
                                options = question.options,
                                isRequired = question.isRequired,
                            )
                        },
                    )
                },
                "الامتحانات الإلكترونية",
            )
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل الامتحانات الإلكترونية") }
    }

    override suspend fun startStudentOnlineAssessment(
        targetId: String,
        idempotencyKey: String,
    ): Result<OnlineAssessmentStartResult> {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.failure(IllegalStateException("الاتصال بالخادم غير متاح."))
        }
        if (MadarNetworkMonitor.isOnline.value == false) {
            return Result.failure(IllegalStateException("بدء الامتحان يتطلب اتصالًا بالإنترنت لتأكيد المحاولة من الخادم."))
        }
        if (targetId.isBlank() || idempotencyKey.isBlank()) {
            return Result.failure(IllegalArgumentException("بيانات بدء الامتحان غير صالحة."))
        }
        return runCatching {
            val response = client.postgrest.rpc(
                function = "start_student_online_assessment",
                // The deployed V1 compatibility RPC accepts p_target_id only. It resumes
                // an existing unconsumed attempt server-side; V2 receives the idempotency key.
                parameters = buildJsonObject {
                    put("p_target_id", targetId)
                },
            )
            // Support either a JSON object, a single-row JSON array, or a plain UUID string.
            val dto = runCatching { response.decodeAs<StartOnlineAssessmentDto>() }.getOrNull()
                ?: runCatching { response.decodeList<StartOnlineAssessmentDto>().firstOrNull() }.getOrNull()
            if (dto != null && dto.attemptId.isNotBlank()) {
                OnlineAssessmentStartResult(
                    attemptId = dto.attemptId,
                    attemptStatus = dto.attemptStatus ?: "IN_PROGRESS",
                    startedAt = dto.startedAt,
                    expiresAt = dto.expiresAt,
                )
            } else {
                val rawAttemptId = response.decodeAs<String>().trim().trim('"')
                check(rawAttemptId.isNotBlank()) { "لم يُرجع الخادم رقم محاولة صالحًا." }
                OnlineAssessmentStartResult(attemptId = rawAttemptId)
            }
        }
    }

    private fun isV2RpcMissing(error: Throwable): Boolean {
        val msg = (error.message.orEmpty() + " " + error.cause?.message.orEmpty()).lowercase()
        return msg.contains("pgrst202") ||
            msg.contains("could not find the function") ||
            msg.contains("does not exist") ||
            msg.contains("42883")
    }

    override suspend fun getStudentOnlineAssessmentsV2(): ScreenUiState<List<OnlineAssessmentV2>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val v2Dtos = try {
                try {
                    client.postgrest.rpc("get_student_online_assessments_v3")
                        .decodeList<StudentOnlineAssessmentV2Dto>()
                } catch (v3Error: Throwable) {
                    if (v3Error is kotlinx.coroutines.CancellationException) throw v3Error
                    if (!isV2RpcMissing(v3Error)) throw v3Error
                    // Older production deployments may expose V2 only. Its missing activity_type
                    // is mapped to the legacy-safe EXAM default; explicit unknown values stay UNKNOWN.
                    try {
                        client.postgrest.rpc("get_student_online_assessments_v2")
                            .decodeList<StudentOnlineAssessmentV2Dto>()
                    } catch (v2Error: Throwable) {
                        if (v2Error is kotlinx.coroutines.CancellationException) throw v2Error
                        if (!isV2RpcMissing(v2Error)) throw v2Error
                        return when (val v1 = getStudentOnlineAssessments()) {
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
                    }
                }
            } catch (error: Throwable) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                throw error
            }
            // Question media lives in a private bucket. Resolve scoped, short-lived URLs
            // before mapping to Compose so the student never receives a public object URL.
            val mediaBucket = client.storage.from("madar-assessment-question-media")
            val withSignedQuestionMedia = v2Dtos.map { exam ->
                exam.copy(
                    questions = exam.questions.map { question ->
                        question.copy(
                            media = question.media.map { media ->
                                val storagePath = media.storagePath
                                if (storagePath.isNullOrBlank()) media
                                else {
                                    val signed = runCatching {
                                        mediaBucket.createSignedUrl(storagePath, expiresIn = 5.minutes)
                                    }.getOrNull()
                                    media.copy(url = signed)
                                }
                            },
                        )
                    },
                )
            }
            val publishedOnly = withSignedQuestionMedia.mapNotNull { it.toDomainOrNull() }
            if (publishedOnly.isEmpty()) {
                return ScreenUiState.Empty(
                    "لا توجد امتحانات منشورة",
                    "ستظهر هنا الامتحانات المنشورة من مدرسيك فور إتاحتها.",
                )
            }
            ScreenUiState.Success(publishedOnly)
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل الامتحانات الإلكترونية") }
    }

    override suspend fun startStudentOnlineAssessmentV2(
        targetId: String,
        assessmentId: String,
        idempotencyKey: String,
    ): Result<OnlineAssessmentAttemptSnapshotV2> {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.failure(IllegalStateException("الاتصال بالخادم غير متاح."))
        }
        if (MadarNetworkMonitor.isOnline.value == false) {
            return Result.failure(IllegalStateException("بدء أو استعادة المحاولة يتطلب اتصالًا بالإنترنت لتأكيد الوقت والأسئلة من الخادم."))
        }
        if (targetId.isBlank() || idempotencyKey.isBlank()) {
            return Result.failure(IllegalArgumentException("بيانات بدء الامتحان غير صالحة."))
        }
        // Strictly V2: never fall back to V1 or create a substitute attempt when server refuses restore.
        return runCatching {
            val response = client.postgrest.rpc(
                function = "start_student_online_assessment_v2",
                parameters = buildJsonObject {
                    put("p_target_id", targetId)
                    put("p_assessment_id", assessmentId)
                    put("p_idempotency_key", idempotencyKey)
                },
            )
            val dto = runCatching { response.decodeAs<StartOnlineAssessmentV2Dto>() }.getOrNull()
                ?: runCatching { response.decodeList<StartOnlineAssessmentV2Dto>().firstOrNull() }.getOrNull()
                ?: error("لم يُرجع الخادم بيانات محاولة صالحة.")
            dto.toDomain(fallbackTargetId = targetId, fallbackAssessmentId = assessmentId)
        }
    }

    override suspend fun getStudentOnlineAssessmentAttemptLifecycleStateV1(
        attemptId: String,
    ): Result<OnlineAssessmentAttemptLifecycleStateV1> {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.failure(IllegalStateException("الاتصال بالخادم غير متاح."))
        }
        if (attemptId.isBlank()) {
            return Result.failure(IllegalArgumentException("معرّف المحاولة غير صالح."))
        }
        if (MadarNetworkMonitor.isOnline.value == false) {
            return Result.failure(java.io.IOException("OFFLINE_ATTEMPT_STATE"))
        }
        return runCatching {
            val response = client.postgrest.rpc(
                function = "get_student_online_assessment_attempt_state_v1",
                parameters = buildJsonObject { put("p_attempt_id", attemptId) },
            )
            val dto = runCatching { response.decodeAs<StudentOnlineAssessmentAttemptLifecycleStateV1Dto>() }.getOrNull()
                ?: response.decodeList<StudentOnlineAssessmentAttemptLifecycleStateV1Dto>().firstOrNull()
                ?: error("لم يُرجع الخادم حالة المحاولة.")
            dto.toDomain()
        }
    }

    override suspend fun recordStudentOnlineAssessmentExitV1(
        attemptId: String,
        exitRequestKey: String,
        expectedExitCount: Int,
    ): Result<OnlineAssessmentAttemptLifecycleStateV1> {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.failure(IllegalStateException("الاتصال بالخادم غير متاح."))
        }
        if (attemptId.isBlank() || exitRequestKey.isBlank()) {
            return Result.failure(IllegalArgumentException("بيانات تسجيل المغادرة غير صالحة."))
        }
        if (MadarNetworkMonitor.isOnline.value == false) {
            return Result.failure(java.io.IOException("OFFLINE_EXIT_NOT_RECORDED"))
        }
        return runCatching {
            val response = client.postgrest.rpc(
                function = "record_student_online_assessment_exit_v1",
                parameters = buildJsonObject {
                    put("p_attempt_id", attemptId)
                    put("p_exit_request_key", exitRequestKey)
                    put("p_expected_exit_count", expectedExitCount)
                },
            )
            val dto = runCatching { response.decodeAs<StudentOnlineAssessmentAttemptLifecycleStateV1Dto>() }.getOrNull()
                ?: response.decodeList<StudentOnlineAssessmentAttemptLifecycleStateV1Dto>().firstOrNull()
                ?: error("لم يؤكد الخادم تسجيل المغادرة.")
            dto.toDomain()
        }
    }

    override suspend fun recordStudentOnlineAssessmentReturnV1(
        attemptId: String,
        returnRequestKey: String,
        expectedExitCount: Int,
    ): Result<OnlineAssessmentAttemptLifecycleStateV1> {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.failure(IllegalStateException("الاتصال بالخادم غير متاح."))
        }
        if (attemptId.isBlank() || returnRequestKey.isBlank() || expectedExitCount != 1) {
            return Result.failure(IllegalArgumentException("بيانات تسجيل العودة غير صالحة."))
        }
        if (MadarNetworkMonitor.isOnline.value == false) {
            return Result.failure(java.io.IOException("OFFLINE_RETURN_NOT_RECORDED"))
        }
        return runCatching {
            val response = client.postgrest.rpc(
                function = "record_student_online_assessment_return_v1",
                parameters = buildJsonObject {
                    put("p_attempt_id", attemptId)
                    put("p_return_request_key", returnRequestKey)
                    put("p_expected_exit_count", expectedExitCount)
                },
            )
            val dto = runCatching { response.decodeAs<StudentOnlineAssessmentAttemptLifecycleStateV1Dto>() }.getOrNull()
                ?: response.decodeList<StudentOnlineAssessmentAttemptLifecycleStateV1Dto>().firstOrNull()
                ?: error("لم يؤكد الخادم تسجيل العودة للمحاولة.")
            dto.toDomain()
        }
    }

    override suspend fun saveStudentOnlineAssessmentAnswersV2(
        attemptId: String,
        currentQuestionIndex: Int,
        answers: List<QuestionAnswerDraft>,
    ): Result<Unit> {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.failure(IllegalStateException("الاتصال بالخادم غير متاح."))
        }
        if (attemptId.isBlank()) {
            return Result.failure(IllegalArgumentException("معرّف المحاولة غير صالح."))
        }
        // Client-side contract enforcement (mutual exclusion & 20,000-char limit).
        OnlineAssessmentV2Validation.validateAnswersForSave(emptyList(), answers).getOrElse {
            return Result.failure(it)
        }
        if (MadarNetworkMonitor.isOnline.value == false) {
            return Result.failure(java.io.IOException("OFFLINE_PENDING_SYNC"))
        }
        return runCatching {
            client.postgrest.rpc(
                function = "save_student_online_assessment_answers_v2",
                parameters = buildJsonObject {
                    put("p_attempt_id", attemptId)
                    put("p_current_question_index", currentQuestionIndex)
                    put(
                        "p_answers",
                        buildJsonArray {
                            answers.forEach { draft ->
                                add(
                                    buildJsonObject {
                                        put("question_id", draft.questionId)
                                        put(
                                            "selected_option_id",
                                            draft.selectedOptionId?.takeIf { it.isNotBlank() }?.let(::JsonPrimitive) ?: JsonNull,
                                        )
                                        put(
                                            "short_answer_text",
                                            if (!draft.selectedOptionId.isNullOrBlank()) "" else draft.shortAnswerText,
                                        )
                                        put("flagged_for_review", draft.flaggedForReview)
                                    },
                                )
                            }
                        },
                    )
                },
            )
            Unit
        }
    }

    override suspend fun uploadStudentOnlineAssessmentEssayPageV1(
        targetId: String,
        attemptId: String,
        page: EssayAnswerPage,
    ): Result<EssayAnswerPage> {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.failure(IllegalStateException("الاتصال بالخادم غير متاح."))
        }
        if (targetId.isBlank() || attemptId.isBlank() || page.questionId.isBlank() || page.pageOrder !in 1..30) {
            return Result.failure(IllegalArgumentException("بيانات صفحة المقال غير صالحة."))
        }
        if (MadarNetworkMonitor.isOnline.value == false) {
            return Result.failure(java.io.IOException("ESSAY_UPLOAD_OFFLINE"))
        }
        return runCatching {
            val actorUserId = client.auth.currentUserOrNull()?.id
                ?: error("انتهت جلسة الطالب. سجّل الدخول مرة أخرى.")
            val requestKey = page.uploadRequestKey.ifBlank { page.pageId }
            // The key is persisted with the encrypted local page and is reused on every retry.
            UUID.fromString(requestKey)
            val plainBytes = com.example.data.ExamV2PhotoStorageBridge
                .readPageBytesAndVerifySha256(page.localPath, page.sha256)
                .getOrThrow()
            val sha256 = page.sha256.ifBlank { madarSha256Hex(plainBytes) }
            require(sha256.matches(Regex("^[0-9a-f]{64}$"))) { "ESSAY_PAGE_HASH_INVALID" }
            require(page.byteSize <= 0L || page.byteSize == plainBytes.size.toLong()) {
                "ESSAY_PAGE_SIZE_MISMATCH"
            }
            val expectedPath = OnlineAssessmentV2.buildEssayStoragePath(
                actorUserId = actorUserId,
                targetId = targetId,
                attemptId = attemptId,
                questionId = page.questionId,
                pageOrder = page.pageOrder,
                sha256 = sha256,
            )

            val intentResponse = client.postgrest.rpc(
                function = "create_student_online_assessment_essay_upload_intent_v1",
                parameters = buildJsonObject {
                    put("p_attempt_id", attemptId)
                    put("p_question_id", page.questionId)
                    put("p_page_order", page.pageOrder)
                    put("p_byte_size", plainBytes.size)
                    put("p_sha256", sha256)
                    put("p_request_key", requestKey)
                },
            )
            val intent = intentResponse.decodeAs<StudentEssayUploadIntentV1Dto>()
            require(intent.intentId.isNotBlank() && intent.storagePath == expectedPath &&
                intent.transferExpiresAt.isNotBlank()
            ) { "ESSAY_UPLOAD_INTENT_INVALID" }

            if (!intent.confirmed && !(page.isUploaded && page.uploadedStoragePath == intent.storagePath)) {
                try {
                    client.storage.from(OnlineAssessmentV2.PRIVATE_SUBMISSION_BUCKET)
                        .upload(intent.storagePath, plainBytes) {
                            upsert = false
                            contentType = io.ktor.http.ContentType.Image.JPEG
                        }
                } catch (uploadError: Throwable) {
                    val msg = (uploadError.message.orEmpty() + " " + uploadError.cause?.message.orEmpty()).lowercase()
                    val alreadyExists = msg.contains("already exists") ||
                        msg.contains("resource already exists") ||
                        msg.contains("object already exists")
                    if (!alreadyExists) throw uploadError
                }
            }

            val receiptResponse = client.postgrest.rpc(
                function = "confirm_student_online_assessment_essay_upload_intent_v1",
                parameters = buildJsonObject { put("p_intent_id", intent.intentId) },
            )
            val receipt = receiptResponse.decodeAs<StudentEssayUploadReceiptV1Dto>()
            require(receipt.confirmed && receipt.storagePath == intent.storagePath) {
                "ESSAY_UPLOAD_NOT_CONFIRMED"
            }

            val confirmedPage = page.copy(
                uploadRequestKey = requestKey,
                uploadIntentId = intent.intentId,
                uploadTransferExpiresAt = intent.transferExpiresAt,
                uploadedStoragePath = intent.storagePath,
                byteSize = plainBytes.size.toLong(),
                sha256 = sha256,
                isUploaded = true,
                uploadConfirmed = true,
                syncState = EssayAnswerPage.SYNC_STATE_CONFIRMED,
            )
            // Upload confirmation alone is not a complete question manifest. The Worker
            // must only be dispatched by finalizeStudentOnlineAssessmentQuestionPageManifestsV1.
            confirmedPage
        }
    }

    override suspend fun finalizeStudentOnlineAssessmentQuestionPageManifestsV1(
        attemptId: String,
        pages: List<EssayAnswerPage>,
    ): Result<Unit> {
        val finalization = finalizeQuestionPageManifestsV1(attemptId, pages)
        return finalization.fold(
            onSuccess = { needsWorkerDispatch ->
                if (!needsWorkerDispatch || triggerEssayGradingWorker(attemptId)) {
                    Result.success(Unit)
                } else {
                    Result.failure(IllegalStateException("QUESTION_MANIFEST_WORKER_DISPATCH_FAILED"))
                }
            },
            onFailure = { Result.failure(it) },
        )
    }

    override suspend fun submitStudentOnlineAssessmentV2(
        targetId: String,
        attemptId: String,
        idempotencyKey: String,
        reason: ExamSubmitReason,
        answers: List<QuestionAnswerDraft>,
        essayPages: List<EssayAnswerPage>,
    ): Result<String> {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.failure(IllegalStateException("الاتصال بالخادم غير متاح."))
        }
        if (attemptId.isBlank() || targetId.isBlank() || idempotencyKey.isBlank()) {
            return Result.failure(IllegalArgumentException("معرّف المحاولة أو الامتحان أو مفتاح التكرار غير صالح."))
        }
        if (reason == ExamSubmitReason.MANUAL) {
            OnlineAssessmentV2Validation.validateAnswersForSave(emptyList(), answers).getOrElse {
                return Result.failure(it)
            }
            OnlineAssessmentV2Validation.validateEssayPagesForSubmit(essayPages).getOrElse {
                return Result.failure(it)
            }
        }
        if (MadarNetworkMonitor.isOnline.value == false) {
            return Result.failure(java.io.IOException("OFFLINE_PENDING_SYNC"))
        }
        return runCatching {
            // Only pages that already have a pre-deadline server intent can be transferred
            // after timeout. A failed attempt stays encrypted locally and is never re-authorized.
            if (reason == ExamSubmitReason.AUTO_TIMEOUT) {
                essayPages.sortedWith(compareBy<EssayAnswerPage> { it.questionId }.thenBy { it.pageOrder })
                    .forEach { page ->
                        runCatching {
                            uploadStudentOnlineAssessmentEssayPageV1(targetId, attemptId, page).getOrThrow()
                        }
                    }
                val timeoutResponse = client.postgrest.rpc(
                    function = "submit_student_online_assessment_v2",
                    parameters = buildJsonObject {
                        put("p_target_id", targetId)
                        put("p_attempt_id", attemptId)
                        put("p_idempotency_key", idempotencyKey)
                        put("p_submit_reason", reason.wireValue)
                        put("p_answers", buildJsonArray { })
                        put("p_essay_pages", buildJsonArray { })
                    },
                )
                val confirmedAttemptId = runCatching { timeoutResponse.decodeAs<String>().trim().trim('"') }
                    .getOrNull()?.takeIf { it.isNotBlank() } ?: attemptId
                // Manifest finalization is intentionally owned by the confirmed screen callback.
                // The screen uploads/retries every page first, then calls the single repository
                // finalizer through StudentDataViewModel.
                return@runCatching confirmedAttemptId
            }

            val essayPayload = mutableListOf<kotlinx.serialization.json.JsonObject>()

            // Every newly transferred page is bound to a server-issued intent before Storage
            // accepts it. The same page/request key/path is replayed for any network retry.
            essayPages.sortedWith(compareBy<EssayAnswerPage> { it.questionId }.thenBy { it.pageOrder })
                .forEach { page ->
                    val uploaded = uploadStudentOnlineAssessmentEssayPageV1(targetId, attemptId, page).getOrThrow()
                    val storagePath = uploaded.uploadedStoragePath
                        ?: error("ESSAY_UPLOAD_STORAGE_PATH_MISSING")
                    essayPayload += buildJsonObject {
                        put("question_id", uploaded.questionId)
                        put("page_order", uploaded.pageOrder)
                        put("storage_path", storagePath)
                        put("original_file_name", uploaded.originalFileName.ifBlank { "page_${uploaded.pageOrder}.jpg" }.take(255))
                        put("mime_type", "image/jpeg")
                        put("byte_size", uploaded.byteSize)
                        put("sha256", uploaded.sha256)
                    }
                }

            // Never delete uploaded objects or local encrypted photos if submit RPC fails:
            // retries reuse the exact same path, payload, and idempotency key.
            val rpcResponse = client.postgrest.rpc(
                function = "submit_student_online_assessment_v2",
                parameters = buildJsonObject {
                    put("p_target_id", targetId)
                    put("p_attempt_id", attemptId)
                    put("p_idempotency_key", idempotencyKey)
                    put("p_submit_reason", reason.wireValue)
                    put(
                        "p_answers",
                        buildJsonArray {
                            answers.forEach { draft ->
                                add(
                                    buildJsonObject {
                                        put("question_id", draft.questionId)
                                        put(
                                            "selected_option_id",
                                            draft.selectedOptionId?.takeIf { it.isNotBlank() }?.let(::JsonPrimitive) ?: JsonNull,
                                        )
                                        put(
                                            "short_answer_text",
                                            if (!draft.selectedOptionId.isNullOrBlank()) "" else draft.shortAnswerText,
                                        )
                                        put("flagged_for_review", draft.flaggedForReview)
                                    },
                                )
                            }
                        },
                    )
                    put("p_essay_pages", buildJsonArray { essayPayload.forEach { add(it) } })
                },
            )
            val confirmedAttemptId = runCatching { rpcResponse.decodeAs<String>().trim().trim('"') }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: attemptId
            // Manifest finalization is intentionally owned by the confirmed screen callback.
            // Returning the confirmed attempt here lets one UI orchestration path handle
            // Manual Submit, AUTO_TIMEOUT and idempotent recovery after force-stop.
            confirmedAttemptId
        }
    }

    override suspend fun getStudentOnlineAssessmentQuestionProcessingStatusV1(
        attemptId: String,
    ): Result<List<StudentQuestionProcessingStatusV1>> {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.failure(IllegalStateException("الاتصال بالخادم غير متاح."))
        }
        if (attemptId.isBlank()) {
            return Result.failure(IllegalArgumentException("معرّف المحاولة غير صالح."))
        }
        return runCatching {
            suspend fun loadStatuses(): List<StudentQuestionProcessingStatusV1> =
                client.postgrest.rpc(
                    function = "get_student_online_assessment_question_processing_status_v1",
                    parameters = buildJsonObject { put("p_attempt_id", attemptId) },
                ).decodeList<StudentOnlineAssessmentQuestionProcessingStatusV1Dto>()
                    .map { it.toDomain() }

            val first = loadStatuses()
            val shouldProcess = MadarNetworkMonitor.isOnline.value == true &&
                first.any {
                    it.status.equals("PENDING", true) ||
                        it.status.equals("RETRY_WAIT", true) ||
                        it.status.equals("PROCESSING", true) ||
                        it.status.equals("PROVIDER_NOT_CONFIGURED", true) ||
                        it.status.equals("PROVIDER_DISABLED", true)
                }
            if (shouldProcess) {
                // The server controls next_retry_at and the attempt claim is protected by
                // FOR UPDATE SKIP LOCKED. Refreshing this screen is therefore an idempotent
                // opportunity to resume pending work, never a way to create a second job.
                runCatching {
                    client.functions.invoke(
                        function = "process-online-assessment",
                        body = buildJsonObject { put("attempt_id", attemptId) },
                    )
                }
                loadStatuses()
            } else {
                first
            }
        }
    }

    override suspend fun getStudentOnlineAssessmentAttemptResultsV2(
        attemptId: String,
    ): Result<OnlineAssessmentAttemptResultV2> {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.failure(IllegalStateException("الاتصال بالخادم غير متاح."))
        }
        if (attemptId.isBlank()) {
            return Result.failure(IllegalArgumentException("معرّف المحاولة غير صالح."))
        }
        return runCatching {
            val parameters = buildJsonObject { put("p_attempt_id", attemptId) }
            val response = try {
                client.postgrest.rpc(
                    function = "get_student_online_assessment_attempt_results_v3",
                    parameters = parameters,
                )
            } catch (v3Error: Throwable) {
                if (v3Error is kotlinx.coroutines.CancellationException) throw v3Error
                if (!isV2RpcMissing(v3Error)) throw v3Error
                client.postgrest.rpc(
                    function = "get_student_online_assessment_attempt_results_v2",
                    parameters = parameters,
                )
            }
            val dto = runCatching { response.decodeAs<StudentOnlineAssessmentAttemptResultV2Dto>() }.getOrNull()
                ?: response.decodeList<StudentOnlineAssessmentAttemptResultV2Dto>().firstOrNull()
                ?: error("لم يُرجع الخادم نتيجة لهذه المحاولة.")
            dto.toDomain()
        }
    }

    override suspend fun getStudentOnlineRecitations(): ScreenUiState<List<OnlineRecitation>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "STUDENT",
                cacheKey = "student_online_recitations:$boundStudentId",
                maxAgeMillis = 0L,
            ) {
                client.postgrest.rpc("get_student_online_recitations")
                    .decodeList<OnlineRecitationDto>()
            }
            if (snapshot.value.isEmpty()) {
                return ScreenUiState.Empty(
                    "لا توجد مهام تسميع",
                    "ستظهر هنا مهام التسميع الأونلاين المسندة لك من مدرسيك.",
                )
            }
            snapshot.toOfflineAwareSuccess(
                snapshot.value.map(MadarDtoMappers::mapOnlineRecitation),
                "التسميع الأونلاين",
            )
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل مهام التسميع الأونلاين") }
    }

    override suspend fun startStudentOnlineRecitation(
        targetId: String,
        idempotencyKey: String,
    ): Result<OnlineRecitationStartResult> {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.failure(IllegalStateException("الاتصال بالخادم غير متاح."))
        }
        if (MadarNetworkMonitor.isOnline.value == false) {
            return Result.failure(IllegalStateException("بدء محاولة تسميع جديدة يتطلب اتصالًا بالإنترنت لتأكيد الخادم."))
        }
        if (targetId.isBlank() || idempotencyKey.isBlank()) {
            return Result.failure(IllegalArgumentException("معرّف مهمة التسميع أو مفتاح التكرار غير صالح."))
        }
        return runCatching {
            val response = client.postgrest.rpc(
                function = "start_student_online_recitation",
                parameters = buildJsonObject {
                    put("p_target_id", targetId)
                    put("p_idempotency_key", idempotencyKey)
                },
            )
            val dto = runCatching { response.decodeAs<StartOnlineRecitationDto>() }.getOrNull()
                ?: response.decodeList<StartOnlineRecitationDto>().firstOrNull()
                ?: error("لم يُرجع الخادم بيانات محاولة التسميع.")
            check(dto.attemptId.isNotBlank() && dto.storagePrefix.isNotBlank()) {
                "بيانات مساحة رفع التسجيل غير مكتملة من الخادم."
            }
            OnlineRecitationStartResult(
                attemptId = dto.attemptId,
                storagePrefix = dto.storagePrefix.trim().trimEnd('/'),
                attemptStatus = dto.attemptStatus ?: "IN_PROGRESS",
            )
        }
    }

    override suspend fun submitStudentOnlineRecitation(
        attemptId: String,
        storagePrefix: String,
        fileBytes: ByteArray,
        fileName: String,
        mimeType: String,
        durationSeconds: Int,
        studentNote: String?,
        onProgress: (Float) -> Unit,
    ): Result<String> {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.failure(IllegalStateException("الاتصال بالخادم غير متاح."))
        }
        if (MadarNetworkMonitor.isOnline.value == false) {
            return Result.failure(IllegalStateException("لا يوجد اتصال بالإنترنت. حُفظ التسجيل محليًا بأمان ويمكنك إرساله عند عودة الشبكة."))
        }
        val normalizedMime = OnlineRecitationValidation.normalizeMimeType(mimeType)
        val validationError = OnlineRecitationValidation.validateAudio(
            mimeType = normalizedMime,
            byteSize = fileBytes.size.toLong(),
            durationSeconds = durationSeconds,
        )
        if (validationError != null) {
            return Result.failure(IllegalArgumentException(validationError))
        }
        if (attemptId.isBlank() || storagePrefix.isBlank()) {
            return Result.failure(IllegalArgumentException("بيانات محاولة التسميع غير مكتملة. أعد بدء المحاولة."))
        }
        return runCatching {
            val cleanPrefix = storagePrefix.trim().trimEnd('/')
            val storagePath = "$cleanPrefix/${OnlineRecitationValidation.RECORDING_FILE_NAME}"
            val sha256 = madarSha256Hex(fileBytes)
            onProgress(0.15f)
            val bucket = client.storage.from(OnlineRecitationValidation.STORAGE_BUCKET)
            // Authenticated private upload only; never generate or use a public URL.
            try {
                bucket.upload(storagePath, fileBytes) {
                    upsert = true
                    contentType = io.ktor.http.ContentType.parse(normalizedMime)
                }
            } catch (uploadError: Throwable) {
                throw uploadError
            }
            onProgress(0.72f)
            // Do NOT send student_id from the client — DB binds the authenticated student account.
            val rpcResponse = client.postgrest.rpc(
                function = "submit_student_online_recitation",
                parameters = buildJsonObject {
                    put("p_attempt_id", attemptId)
                    put("p_storage_path", storagePath)
                    put("p_original_file_name", fileName.take(255).ifBlank { OnlineRecitationValidation.RECORDING_FILE_NAME })
                    put("p_mime_type", normalizedMime)
                    put("p_byte_size", fileBytes.size)
                    put("p_sha256", sha256)
                    put("p_duration_seconds", durationSeconds)
                    put("p_student_note", studentNote?.trim()?.takeIf { it.isNotEmpty() }?.let(::JsonPrimitive) ?: JsonNull)
                },
            )
            onProgress(1f)
            val confirmedId = runCatching { rpcResponse.decodeAs<String>().trim().trim('"') }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: attemptId
            confirmedId
        }
    }

    override suspend fun getStudentOnlineRecitationResults(): ScreenUiState<List<OnlineRecitationResult>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "STUDENT",
                cacheKey = "student_online_recitation_results:$boundStudentId",
                maxAgeMillis = 0L,
            ) {
                client.postgrest.rpc("get_student_online_recitation_results")
                    .decodeList<OnlineRecitationResultDto>()
            }
            // Defensively enforce APPROVED-only visibility even before rendering.
            val approvedOnly = snapshot.value.mapNotNull(MadarDtoMappers::mapOnlineRecitationResult)
            if (approvedOnly.isEmpty()) {
                return ScreenUiState.Empty(
                    "لا توجد نتائج تسميع معتمدة بعد",
                    "لن تظهر الدرجة أو ملاحظات المدرس إلا بعد مراجعة واعتماد التسجيل.",
                )
            }
            snapshot.toOfflineAwareSuccess(approvedOnly, "نتائج التسميع المعتمدة")
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل نتائج التسميع المعتمدة") }
    }

    override suspend fun submitStudentOnlineAssessment(
        targetId: String,
        attachments: List<MessageAttachment>,
        attemptId: String,
    ): Result<String> {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.failure(IllegalStateException("الاتصال بالخادم غير متاح."))
        }
        if (targetId.isBlank()) {
            return Result.failure(IllegalArgumentException("الامتحان المحدد غير صالح."))
        }
        val allowedTypes = setOf("application/pdf", "image/jpeg", "image/png", "image/webp")
        val maxTotalBytes = 50 * 1024 * 1024
        if (attachments.isEmpty() || attachments.size > 20) {
            return Result.failure(IllegalArgumentException("ارفع من ملف واحد إلى 20 ملفًا بحد أقصى."))
        }
        if (attachments.any {
                it.mimeType.lowercase() !in allowedTypes ||
                    it.byteSize !in 1..MessageAttachment.MAX_BYTES ||
                    it.content.size != it.byteSize
            }
        ) {
            return Result.failure(IllegalArgumentException("يوجد ملف غير مدعوم أو يتجاوز 25 ميجابايت."))
        }
        if (attachments.sumOf { it.byteSize.toLong() } > maxTotalBytes) {
            return Result.failure(IllegalArgumentException("إجمالي حجم الإجابات لا يتجاوز 50 ميجابايت."))
        }
        if (!runCatching { UUID.fromString(attemptId) }.isSuccess ||
            !runCatching { UUID.fromString(targetId) }.isSuccess ||
            !runCatching { UUID.fromString(boundStudentId) }.isSuccess
        ) {
            return Result.failure(IllegalArgumentException("معرّفات الامتحان والطالب والمحاولة غير صالحة."))
        }
        suspend fun queueOfflineAssessment(): String {
            MadarOfflineOutbox.enqueue(
                id = attemptId,
                role = "STUDENT",
                operationType = MadarOfflineOutbox.OP_SUBMIT_STUDENT_ONLINE_ASSESSMENT,
                boundStudentId = boundStudentId,
                onlineAssessmentTargetId = targetId,
                onlineAssessmentAttemptId = attemptId,
                onlineAssessmentAttachments = attachments,
            )
            return "queued:$attemptId"
        }
        if (MadarNetworkMonitor.isOnline.value == false) {
            return runCatching { queueOfflineAssessment() }
        }
        return runCatching {
            val userId = client.auth.currentUserOrNull()?.id
                ?: error("انتهت جلسة الطالب. سجّل الدخول مرة أخرى.")
            val bucket = client.storage.from("madar-assessment-submissions")
            val uploadedPaths = mutableListOf<String>()
            var uploadError: Throwable? = null
            try {
                val documents = attachments.mapIndexed { index, attachment ->
                    val extension = when (attachment.mimeType.lowercase()) {
                        "image/jpeg" -> "jpg"
                        "image/png" -> "png"
                        "image/webp" -> "webp"
                        "application/pdf" -> "pdf"
                        else -> error("نوع الملف غير مدعوم.")
                    }
                    val sha256 = madarSha256Hex(attachment.content)
                    val storagePath = "$userId/$targetId/$attemptId/${index + 1}_$sha256.$extension"
                    try {
                        bucket.upload(storagePath, attachment.content)
                        uploadedPaths += storagePath
                    } catch (error: Throwable) {
                        // A prior retry may already have uploaded this deterministic object.
                        // Let the idempotent RPC verify that every referenced object exists.
                        if (uploadError == null) uploadError = error
                    }
                    buildJsonObject {
                        put("document_number", index + 1)
                        put("storage_path", storagePath)
                        put("original_file_name", attachment.fileName.take(255))
                        put("mime_type", attachment.mimeType.lowercase())
                        put("byte_size", attachment.byteSize)
                        put("sha256", sha256)
                    }
                }
                try {
                    client.postgrest.rpc(
                        function = "submit_student_online_assessment",
                        parameters = buildJsonObject {
                            put("p_target_id", targetId)
                            put("p_attempt_id", attemptId)
                            put("p_documents", buildJsonArray { documents.forEach { add(it) } })
                        },
                    ).decodeAs<String>()
                } catch (error: Throwable) {
                    val failedUpload = uploadError
                    if (failedUpload != null && MadarOfflineCache.isConnectivityFailure(failedUpload)) {
                        throw failedUpload
                    }
                    if (!MadarOfflineCache.isConnectivityFailure(error)) {
                        uploadedPaths.forEach { path -> runCatching { bucket.delete(path) } }
                    }
                    throw error
                }
            } catch (error: Throwable) {
                if (!MadarOfflineCache.isConnectivityFailure(error)) {
                    uploadedPaths.forEach { path -> runCatching { bucket.delete(path) } }
                }
                throw error
            }
        }.recoverCatching { error ->
            if (!MadarOfflineCache.isConnectivityFailure(error)) throw error
            queueOfflineAssessment()
        }
    }

    override suspend fun getExamResults(): ScreenUiState<List<ExamResult>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "STUDENT",
                cacheKey = "student_exams:$boundStudentId",
            ) {
                client.postgrest.rpc(
                    function = "get_student_exams",
                    parameters = buildJsonObject { put("p_limit", 50); put("p_offset", 0) },
                ).decodeList<ExamDto>()
            }
            if (snapshot.value.isEmpty()) return ScreenUiState.Empty("لا توجد اختبارات", "لم تُرصد نتائج اختبارات بعد.")
            snapshot.toOfflineAwareSuccess(snapshot.value.map(MadarDtoMappers::mapExam), "الاختبارات والنتائج")
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل الاختبارات") }
    }

    override suspend fun getSubjectProgressSeries(): ScreenUiState<List<SubjectProgressSeries>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "STUDENT",
                cacheKey = "student_progress:$boundStudentId",
            ) {
                client.postgrest.rpc("get_student_academic_progress").decodeList<AcademicProgressDto>()
            }
            if (snapshot.value.isEmpty()) return ScreenUiState.Empty("لا توجد بيانات تقدم", "يظهر التقدم عند توفر نتائج اختبارات.")
            snapshot.toOfflineAwareSuccess(MadarDtoMappers.mapProgressSeries(snapshot.value), "منحنى تقدمك")
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل التقدم الدراسي") }
    }

    override suspend fun getTeacherEvaluations(): ScreenUiState<List<TeacherEvaluation>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "STUDENT",
                cacheKey = "student_recitations:$boundStudentId",
            ) {
                client.postgrest.rpc(
                    function = "get_student_recitations",
                    parameters = buildJsonObject { put("p_limit", 30); put("p_offset", 0) },
                ).decodeList<RecitationDto>()
            }
            if (snapshot.value.isEmpty()) return ScreenUiState.Empty("لا توجد تقييمات تسميع", "ستظهر تقييمات التسميع والملاحظات هنا.")
            snapshot.toOfflineAwareSuccess(
                snapshot.value.map { dto ->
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
                "تقييمات التسميع",
            )
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل التقييمات") }
    }

    override suspend fun getAcademicReports(): ScreenUiState<List<AcademicReport>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "STUDENT",
                cacheKey = "student_reports:$boundStudentId",
            ) {
                client.postgrest.rpc(
                    function = "get_student_academic_reports",
                    parameters = buildJsonObject { put("p_limit", 50); put("p_offset", 0) },
                ).decodeList<MonthlyReportDto>()
            }
            if (snapshot.value.isEmpty()) return ScreenUiState.Empty("لا توجد تقارير شهرية", "ستظهر هنا التقارير التي ينشرها معلموك لحسابك.")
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
                        periodLabel = "تقرير شهر ${dto.reportMonth.toString().padStart(2, '0')}/${dto.reportYear}",
                        reportDateLabel = dto.createdAt.take(10),
                        summaryText = dto.teacherNote.ifBlank { "لم يضف المعلم ملاحظة مكتوبة لهذا التقرير." },
                        highlights = emptyList(),
                        supportsExport = false,
                    )
                },
                "التقارير الشهرية",
            )
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل التقارير") }
    }

    override suspend fun getWeeklySchedule(): ScreenUiState<List<ScheduleSession>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "STUDENT",
                cacheKey = "student_schedule_full:$boundStudentId",
            ) {
                val recurring = client.postgrest.rpc("get_student_schedule").decodeList<ScheduleDto>()
                val dated = client.postgrest.rpc("get_student_lesson_sessions")
                    .decodeList<StudentLessonSessionDto>()
                StudentScheduleSnapshotDto(recurring = recurring, dated = dated)
            }
            val sessions = snapshot.value.recurring.map(MadarDtoMappers::mapSchedule) +
                snapshot.value.dated.map(MadarDtoMappers::mapLessonSession)
            if (sessions.isEmpty()) return ScreenUiState.Empty("الجدول الأسبوعي فارغ", "ستظهر حصصك الأسبوعية والحصص الفعلية هنا.")
            snapshot.toOfflineAwareSuccess(
                sessions.sortedWith(compareBy<ScheduleSession> { it.sessionDate ?: "9999-99-99" }.thenBy { it.startTime }),
                "جدول الحصص الأسبوعي والمواعيد الفعلية",
            )
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل الجدول") }
    }

    override suspend fun getStudentLearningMaterials(): ScreenUiState<List<StudentLearningMaterial>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "STUDENT",
                cacheKey = "student_learning_materials:$boundStudentId",
            ) {
                client.postgrest.rpc("get_student_learning_materials")
                    .decodeList<StudentLearningMaterialDto>()
            }
            if (snapshot.value.isEmpty()) {
                return ScreenUiState.Empty(
                    "مكتبة المواد فارغة",
                    "ستظهر هنا محتويات الواجبات والتسميع التي يشاركها معلموك.",
                )
            }
            snapshot.toOfflineAwareSuccess(
                snapshot.value.map(MadarDtoMappers::mapLearningMaterial),
                "مكتبة المواد التعليمية",
            )
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل مكتبة المواد") }
    }

    override suspend fun getAnnouncements(): ScreenUiState<List<AnnouncementItem>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "STUDENT",
                cacheKey = "student_announcements:$boundStudentId",
            ) {
                client.postgrest.rpc(
                    function = "get_student_announcements",
                    parameters = buildJsonObject { put("p_limit", 40); put("p_offset", 0) },
                ).decodeList<AnnouncementDto>()
            }
            if (snapshot.value.isEmpty()) return ScreenUiState.Empty("لا توجد إعلانات", "ستظهر إعلانات معلميك هنا.")
            snapshot.toOfflineAwareSuccess(snapshot.value.map(MadarDtoMappers::mapAnnouncement), "إعلانات المدرسين")
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل الإعلانات") }
    }

    suspend fun getStudentNotificationPreferences(): Result<NotificationSettingsState> {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.failure(IllegalStateException("Supabase configuration is missing or invalid."))
        }
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "STUDENT",
                cacheKey = "student_notification_preferences:$boundStudentId",
                maxAgeMillis = 30L * 24L * 60L * 60L * 1000L,
            ) {
                client.postgrest.rpc("get_notification_preferences")
                    .decodeList<NotificationPreferencesDto>()
            }
            val dto = snapshot.value.firstOrNull()
                ?: error("لم يُرجع الخادم تفضيلات إشعارات الطالب.")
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
                // Payment notifications are always disabled for student accounts by Production.
            }
            NotificationSettingsState(
                allChildrenEnabled = dto.importantAlertsEnabled,
                enabledTypes = enabledTypes,
            )
        }
    }

    suspend fun saveStudentNotificationPreferences(
        allEnabled: Boolean,
        enabledTypes: Set<NotificationType>,
    ): Result<Unit> {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.failure(IllegalStateException("Supabase configuration is missing or invalid."))
        }
        val attendanceEnabled = allEnabled &&
            (NotificationType.ATTENDANCE in enabledTypes || NotificationType.ABSENCE in enabledTypes)
        val homeworkEnabled = allEnabled && NotificationType.NEW_HOMEWORK in enabledTypes
        val examsEnabled = allEnabled &&
            (NotificationType.EXAM in enabledTypes || NotificationType.RESULT in enabledTypes)
        val recitationsEnabled = allEnabled && NotificationType.RECITATION in enabledTypes
        val announcementsEnabled = allEnabled && NotificationType.ANNOUNCEMENT in enabledTypes

        suspend fun enqueue() {
            MadarOfflineOutbox.enqueue(
                id = UUID.randomUUID().toString(),
                role = "STUDENT",
                boundStudentId = boundStudentId,
                operationType = MadarOfflineOutbox.OP_UPDATE_NOTIFICATION_PREFERENCES,
                preferenceAttendanceEnabled = attendanceEnabled,
                preferenceHomeworkEnabled = homeworkEnabled,
                preferenceExamsEnabled = examsEnabled,
                preferenceRecitationsEnabled = recitationsEnabled,
                preferenceAnnouncementsEnabled = announcementsEnabled,
                preferencePaymentsEnabled = false,
                preferenceImportantAlertsEnabled = allEnabled,
            )
        }

        if (MadarNetworkMonitor.isOnline.value == false) {
            return runCatching { enqueue() }
        }
        return runCatching {
            client.postgrest.rpc(
                function = "update_notification_preferences",
                parameters = buildJsonObject {
                    put("p_attendance_enabled", attendanceEnabled)
                    put("p_homework_enabled", homeworkEnabled)
                    put("p_exams_enabled", examsEnabled)
                    put("p_recitations_enabled", recitationsEnabled)
                    put("p_announcements_enabled", announcementsEnabled)
                    put("p_payments_enabled", false)
                    put("p_important_alerts_enabled", allEnabled)
                },
            )
            Unit
        }.recoverCatching { error ->
            if (error is kotlinx.coroutines.CancellationException) throw error
            if (!MadarOfflineCache.isConnectivityFailure(error)) throw error
            enqueue()
        }
    }

    override suspend fun getNotifications(): ScreenUiState<List<NotificationItem>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "STUDENT",
                cacheKey = "student_notifications:$boundStudentId",
                maxAgeMillis = 7L * 24L * 60L * 60L * 1000L,
            ) {
                client.postgrest.rpc(
                    function = "get_student_notifications",
                    parameters = buildJsonObject { put("p_limit", 50); put("p_offset", 0) },
                ).decodeList<FamilyNotificationDto>()
            }
            if (snapshot.value.isEmpty()) return ScreenUiState.Empty("لا توجد إشعارات", "ستصلك تنبيهات الحضور والواجبات والاختبارات هنا.")
            snapshot.toOfflineAwareSuccess(
                snapshot.value.map(MadarDtoMappers::mapNotification),
                "إشعاراتك",
            )
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل الإشعارات") }
    }

    override suspend fun getPaymentReceipts(): ScreenUiState<List<PaymentReceipt>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val snapshot = cachedRemoteSnapshot(
                role = "STUDENT",
                cacheKey = "student_payment_receipts:$boundStudentId",
                maxAgeMillis = 7L * 24L * 60L * 60L * 1000L,
            ) {
                client.postgrest.rpc(
                    function = "get_student_payment_receipts",
                    parameters = buildJsonObject { put("p_limit", 100); put("p_offset", 0) },
                ).decodeList<PaymentReceiptDto>()
            }
            if (snapshot.value.isEmpty()) {
                return ScreenUiState.Empty("لا توجد إيصالات بعد", "ستظهر هنا الإيصالات التي تخص دفعاتك المسجلة لدى المدرسين.")
            }
            snapshot.toOfflineAwareSuccess(snapshot.value.map(MadarDtoMappers::mapPaymentReceipt), "إيصالاتك")
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل إيصالات الدفع") }
    }

    override suspend fun getMessageThreads(): ScreenUiState<List<MessageThread>> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val role = "STUDENT"
            val legacyKey = "student_message_threads:$boundStudentId"
            val snapshot = try {
                cachedRemoteSnapshot(
                    role = role,
                    cacheKey = "student_contact_threads_metadata:$boundStudentId",
                    maxAgeMillis = 7L * 24L * 60L * 60L * 1000L,
                ) {
                    val threads = client.postgrest.rpc("get_student_contact_threads").decodeList<MessageThreadDto>()
                    // Keep the inbox light; the active conversation loads its own message history.
                    threads.map { thread -> OfflineMessageThreadSnapshotDto(thread, emptyList()) }
                }
            } catch (error: Throwable) {
                if (!MadarOfflineCache.isConnectivityFailure(error)) throw error
                // Older app versions cached full message history in this encrypted inbox snapshot.
                cachedRemoteSnapshot<List<OfflineMessageThreadSnapshotDto>>(
                    role = role,
                    cacheKey = legacyKey,
                    maxAgeMillis = 7L * 24L * 60L * 60L * 1000L,
                ) { throw error }
            }
            if (snapshot.value.isEmpty()) return ScreenUiState.Empty("لا توجد محادثات", "تظهر هنا محادثات المدرسين المرتبطين بحسابك بكود الدعوة.")
            snapshot.toOfflineAwareSuccess(
                snapshot.value.map { MadarDtoMappers.mapMessages(it.thread, it.messages, selfIsStudent = true) },
                "محادثاتك",
            )
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تحميل المحادثات") }
    }

    /** Loads the student's separate channel for each active teacher link; access is determined by the verified link and safety status. */
    suspend fun getMessageThread(threadId: String): Result<MessageThread?> {
        if (!SupabaseClientProvider.isConfigured || threadId.isBlank()) return Result.success(null)
        return runCatching {
            val loadedThread = try {
                val threadSnapshot = cachedRemoteSnapshot(
                    role = "STUDENT",
                    cacheKey = "student_message_thread:$boundStudentId:$threadId",
                    maxAgeMillis = 7L * 24L * 60L * 60L * 1000L,
                ) {
                    val threadDto = client.postgrest.rpc("get_student_contact_threads")
                        .decodeList<MessageThreadDto>()
                        .firstOrNull { it.threadId == threadId }
                        ?: throw InaccessibleMessageThreadException()

                    // Load the student's private channel as soon as the verified teacher link is active.
                    // The backend independently enforces identity binding and explicit safety blocks.
                    val messages = if (threadDto.allowStudentParticipation) {
                        client.postgrest.rpc(
                            function = "get_family_thread_messages",
                            parameters = buildJsonObject {
                                put("p_thread_id", threadId)
                                put("p_limit", 50)
                                put("p_offset", 0)
                            },
                        ).decodeList<FamilyMessageDto>()
                    } else {
                        emptyList()
                    }
                    OfflineMessageThreadSnapshotDto(threadDto, messages)
                }

                val threadDto = threadSnapshot.value.thread
                if (threadDto.teacherId.isBlank()) return@runCatching null

                val reactionSnapshot = if (threadDto.allowStudentParticipation) {
                    try {
                        cachedRemoteSnapshot(
                            role = "STUDENT",
                            cacheKey = "student_message_thread_reactions:$boundStudentId:$threadId",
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
                        // Reactions are optional metadata and never block the message history.
                        emptyList()
                    }
                } else {
                    emptyList()
                }
                val reactionsByMessage = reactionSnapshot.groupBy { it.messageId }.mapValues { (_, rows) ->
                    rows.map { MessageReaction(it.reaction, it.reactionCount, it.reactedByMe) }
                }
                MadarDtoMappers.mapMessages(
                    threadDto = threadDto,
                    messages = threadSnapshot.value.messages,
                    selfIsStudent = true,
                    reactionsByMessageId = reactionsByMessage,
                )
            } catch (error: InaccessibleMessageThreadException) {
                null
            } catch (error: Throwable) {
                if (!MadarOfflineCache.isConnectivityFailure(error)) throw error
                // Older releases cached full history in the encrypted inbox snapshot.
                val cached = getMessageThreads()
                (cached as? ScreenUiState.Success)?.data?.firstOrNull { it.id == threadId }
            }
            loadedThread?.let { thread ->
                if (!thread.allowStudentParticipation) {
                    thread.copy(messages = emptyList())
                } else {
                    appendPendingOfflineChatMessages(
                        thread = thread,
                        role = "STUDENT",
                        accountId = client.auth.currentUserOrNull()?.id,
                    )
                }
            }
        }
    }

    suspend fun markMessageThreadRead(threadId: String): Result<Unit> = runCatching {
        require(threadId.isNotBlank())
        if (MadarNetworkMonitor.isOnline.value == false) {
            MadarOfflineOutbox.enqueue(
                id = UUID.randomUUID().toString(),
                role = "STUDENT",
                operationType = MadarOfflineOutbox.OP_MARK_FAMILY_THREAD_READ,
                boundStudentId = boundStudentId,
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
                role = "STUDENT",
                operationType = MadarOfflineOutbox.OP_MARK_FAMILY_THREAD_READ,
                boundStudentId = boundStudentId,
                threadId = threadId,
            )
        }
        Unit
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
        if (!attachment.isAllowedForHomework()) {
            return Result.failure(IllegalArgumentException("نوع الملف أو حجمه غير مسموح. الحد الأقصى 5 ميجابايت."))
        }

        val requestId = UUID.randomUUID().toString()
        return runCatching {
            val userId = client.auth.currentUserOrNull()?.id
                ?: error("انتهت جلسة الطالب. سجل الدخول مرة أخرى.")
            val extension = when (attachment.mimeType) {
                "image/jpeg" -> "jpg"
                "image/png" -> "png"
                "image/webp" -> "webp"
                "application/pdf" -> "pdf"
                else -> error("نوع الملف غير مدعوم.")
            }
            val safeName = attachment.fileName.replace(Regex("[^A-Za-z0-9._-]"), "_").take(100)
                .ifBlank { "submission" }
            val storagePath = "$boundStudentId/$homeworkId/$userId/${requestId}_$safeName.$extension"
            val bucket = client.storage.from("family-homework-submissions")
            var uploadError: Throwable? = null
            try {
                bucket.upload(storagePath, attachment.content)
            } catch (error: Throwable) {
                uploadError = error
            }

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
                val failedUpload = uploadError
                if (failedUpload != null && MadarOfflineCache.isConnectivityFailure(failedUpload)) {
                    throw failedUpload
                }
                if (!MadarOfflineCache.isConnectivityFailure(error)) {
                    runCatching { bucket.delete(storagePath) }
                }
                throw error
            }
        }.recoverCatching { error ->
            if (!MadarOfflineCache.isConnectivityFailure(error)) throw error
            MadarOfflineOutbox.enqueue(
                id = requestId,
                role = "STUDENT",
                operationType = MadarOfflineOutbox.OP_SUBMIT_STUDENT_HOMEWORK,
                boundStudentId = boundStudentId,
                homeworkId = homeworkId,
                attachment = attachment,
            )
            "queued:$requestId"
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
                role = "STUDENT",
                operationType = MadarOfflineOutbox.OP_SEND_FAMILY_MESSAGE,
            boundStudentId = boundStudentId,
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
            client.storage.from("family-message-attachments").createSignedUrl(
                storagePath,
                expiresIn = 5.minutes,
            )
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
                        role = "STUDENT",
                        operationType = MadarOfflineOutbox.OP_MARK_NOTIFICATION_READ,
                        boundStudentId = boundStudentId,
                        notificationId = notificationId,
                    )
                }
            }
        }
    }
}


private fun StudentPersonalItemDto.toDomain(): StudentPersonalItem = StudentPersonalItem(
    id = id,
    type = runCatching { StudentPersonalItemType.valueOf(itemType.uppercase()) }
        .getOrDefault(StudentPersonalItemType.NOTE),
    title = title,
    details = details,
    subjectName = subjectName,
    dueAt = dueAt,
    remindAt = remindAt,
    isCompleted = isCompleted,
    createdAt = createdAt,
    updatedAt = updatedAt,
)


internal fun madarSha256Hex(content: ByteArray): String =
    java.security.MessageDigest
        .getInstance("SHA-256")
        .digest(content)
        .joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }

