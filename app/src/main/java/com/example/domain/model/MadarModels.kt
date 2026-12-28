package com.example.domain.model

sealed interface ScreenUiState<out T> {
    data object Loading : ScreenUiState<Nothing>
    data class Success<T>(
        val data: T,
        val isPartial: Boolean = false,
        val partialNotice: String? = null,
    ) : ScreenUiState<T>
    data class Empty(
        val title: String,
        val description: String,
        val actionLabel: String? = null,
    ) : ScreenUiState<Nothing>
    data class Error(
        val title: String,
        val description: String,
    ) : ScreenUiState<Nothing>
    data class NoInternet(
        val description: String = "تعذر الاتصال بالشبكة. يرجى التحقق من اتصالك بالإنترنت ثم المحاولة مرة أخرى.",
    ) : ScreenUiState<Nothing>
    data class NoPermission(
        val permissionName: String,
        val description: String,
    ) : ScreenUiState<Nothing>
    data class DataUnavailable(
        val title: String,
        val description: String,
    ) : ScreenUiState<Nothing>
}

enum class TrackingStatus(val labelAr: String) {
    ON_TRACK("متابعة منتظمة"),
    NEEDS_ATTENTION("يتطلب انتباهًا"),
    NEW_UPDATES("تحديثات جديدة"),
}

enum class AttendanceStatus(val labelAr: String) {
    PRESENT("حاضر"),
    ABSENT("غائب"),
    LATE("متأخر"),
    EXCUSED("بعذر"),
}

enum class HomeworkStatus(val labelAr: String) {
    ALL("جميع الواجبات"),
    TODAY("واجبات اليوم"),
    UPCOMING("القادمة"),
    COMPLETED("المكتملة"),
    OVERDUE("المتأخرة"),
}

enum class ExamStatus(val labelAr: String) {
    UPCOMING("قادم"),
    GRADED("مرصود"),
}

enum class StudentPersonalItemType(val labelAr: String) {
    NOTE("ملاحظة"),
    TASK("مهمة"),
    REMINDER("تذكير"),
    FLASHCARD("بطاقة مراجعة"),
}

data class StudentPersonalItem(
    val id: String = "",
    val type: StudentPersonalItemType = StudentPersonalItemType.NOTE,
    val title: String,
    val details: String? = null,
    val subjectName: String? = null,
    val dueAt: String? = null,
    val remindAt: String? = null,
    val isCompleted: Boolean = false,
    val createdAt: String = "",
    val updatedAt: String = "",
    /** True while this edit exists only in the encrypted local outbox. */
    val isPendingSync: Boolean = false,
)


enum class ReportCategory(val labelAr: String) {
    ATTENDANCE("تقرير الحضور"),
    HOMEWORK("تقرير الواجبات"),
    EXAMS("تقرير الاختبارات"),
    EVALUATION("تقييمات المدرسين"),
    PROGRESS("تقرير التقدم"),
    MONTHLY("التقارير الشهرية"),
}

enum class PaymentStatus(val labelAr: String) {
    DUE("مستحق"),
    OVERDUE("متأخر السداد"),
    PENDING_CONFIRMATION("بانتظار التأكيد"),
    PARTIAL("مدفوع جزئياً"),
    PAID("مؤكد السداد"),
}

enum class AnnouncementCategory(val labelAr: String) {
    GENERAL("إعلانات عامة للمجموعة"),
    SCHEDULE("مواعيد الحصص"),
    EXAMS("الاختبارات"),
    HOMEWORK("الواجبات"),
    IMPORTANT("التنبيهات المهمة"),
}

enum class NotificationType(val labelAr: String) {
    ATTENDANCE("حضور"),
    ABSENCE("غياب"),
    NEW_HOMEWORK("واجب جديد"),
    EXAM("اختبار"),
    RECITATION("تسميع إلكتروني"),
    RESULT("نتيجة"),
    ANNOUNCEMENT("إعلان"),
    PAYMENT("مدفوعات"),
    TEACHER_UPDATE("تحديث من المدرس"),
}

enum class NotificationDestination {
    ATTENDANCE,
    HOMEWORK,
    EXAMS,
    ONLINE_EXAMS,
    ONLINE_RECITATIONS,
    ANNOUNCEMENTS,
    PAYMENTS,
    TEACHER_DETAILS,
}

enum class LinkCodeValidationState {
    IDLE,
    VALID,
    INVALID,
    EXPIRED,
    ALREADY_LINKED,
    NEEDS_APPROVAL,
    LINK_SUCCESS,
}

enum class AccountRole(val labelAr: String) {
    PARENT("ولي أمر"),
    STUDENT("طالب"),
}

data class VerifiedAccountSession(
    val userId: String,
    val role: AccountRole,
    val fullName: String,
    val identifier: String,
    val boundStudentId: String? = null,
    val isPreviewMode: Boolean = false,
) {
    init {
        if (role == AccountRole.STUDENT) {
            require(!boundStudentId.isNullOrBlank()) {
                "Student session must be bound to a verified studentId."
            }
        }
    }
}

data class StudentProfileSummary(
    val id: String,
    val fullName: String,
    val email: String,
    val studentCode: String,
    val gradeLevel: String,
    val schoolName: String,
    val avatarColorIndex: Int,
    val trackingStatus: TrackingStatus,
    val teachersCount: Int,
    val pendingHomeworkCount: Int,
    val upcomingExamsCount: Int,
    val todayAttendanceLabel: String,
    val isPreviewMode: Boolean,
)

data class ParentAccount(
    val id: String,
    val fullName: String,
    val email: String,
    val phone: String,
    val roleLabel: String,
    val isPreviewMode: Boolean,
)

data class FamilySubjectInsight(
    val teacherId: String,
    val teacherName: String,
    val subjectName: String,
    val gradedExams: Int,
    val averageScorePercent: Double?,
    val previousAverageScorePercent: Double?,
    val progressDeltaPercent: Double?,
)

data class FamilyWeeklyInsight(
    val studentId: String,
    val studentName: String,
    val attendanceSessions: Int,
    val presentSessions: Int,
    val absentSessions: Int,
    val lateSessions: Int,
    val homeworkAssigned: Int,
    val homeworkCompleted: Int,
    val overdueHomework: Int,
    val gradedExams: Int,
    val averageScorePercent: Double?,
    val previousAverageScorePercent: Double?,
    val progressDeltaPercent: Double?,
    val priorityMessage: String?,
    val hasEnoughData: Boolean,
    val subjectInsights: List<FamilySubjectInsight> = emptyList(),
)

data class ChildStudent(
    val id: String,
    val fullName: String,
    val gradeLevel: String,
    val schoolName: String,
    val avatarColorIndex: Int,
    val trackingStatus: TrackingStatus,
    val teachersCount: Int,
    val pendingHomeworkCount: Int,
    val upcomingExamsCount: Int,
    val todayAttendanceLabel: String,
    val absenceCountThisMonth: Int,
    val lastActivityText: String,
    /** Parent-child relationship and server-authorized management capabilities. */
    val relationship: String = "guardian",
    val isPrimaryGuardian: Boolean = false,
    val canManageLinks: Boolean = false,
    val canViewPayments: Boolean = false,
    val hasStudentAccount: Boolean = false,
)

data class StudentAccountInvitation(
    val invitationId: String,
    val inviteCode: String,
    val expiresAt: String,
)

data class TeacherLink(
    val id: String,
    val studentId: String,
    val teacherName: String,
    val subjectName: String,
    val groupName: String,
    val nextSessionLabel: String,
    val lastUpdateLabel: String,
    val newHomeworkCount: Int,
    val accentIndex: Int,
    val scheduleSummary: String,
    val roomOrPlatformLabel: String,
    val bioNote: String,
    val isMessagingEnabled: Boolean = false,
    /** Exact teacher-scoped student_code read by Madar Teacher's attendance scanner. */
    val studentCode: String? = null,
)

data class ActivityEvent(
    val id: String,
    val studentId: String,
    val studentName: String,
    val teacherId: String,
    val teacherName: String,
    val eventTypeLabel: String,
    val title: String,
    val timestampLabel: String,
    val destination: NotificationDestination,
)

data class UpcomingScheduleItem(
    val id: String,
    val studentId: String,
    val teacherId: String,
    val teacherName: String,
    val subjectName: String,
    val title: String,
    val timeLabel: String,
    val isExam: Boolean,
    val accentIndex: Int,
    val sessionDate: String? = null,
    val sessionStatus: String? = null,
)

data class AttendanceRecord(
    val id: String,
    val studentId: String,
    val teacherId: String,
    val teacherName: String,
    val subjectName: String,
    val accentIndex: Int,
    val dateLabel: String,
    val monthKey: String,
    val sessionTitle: String,
    val status: AttendanceStatus,
    val absenceReason: String? = null,
    val notes: String? = null,
)

data class StudentHomeworkSubmission(
    val id: String,
    val homeworkId: String,
    val teacherId: String,
    val teacherName: String,
    val fileName: String,
    val storageBucket: String,
    val storagePath: String,
    val mimeType: String,
    val byteSize: Int,
    val note: String? = null,
    val status: String,
    val score: Double? = null,
    val maxScore: Double? = null,
    val feedback: String? = null,
    val submittedAt: String,
    val reviewedAt: String? = null,
)

data class HomeworkTask(
    val id: String,
    val studentId: String,
    val studentName: String,
    val teacherId: String,
    val teacherName: String,
    val subjectName: String,
    val accentIndex: Int,
    val title: String,
    val shortDescription: String,
    val instructions: String,
    val dueDateLabel: String,
    val createdAtLabel: String,
    val status: HomeworkStatus,
    val attachments: List<String> = emptyList(),
    val supportsSubmission: Boolean = false,
)

data class ExamResult(
    val id: String,
    val studentId: String,
    val teacherId: String,
    val teacherName: String,
    val subjectName: String,
    val accentIndex: Int,
    val title: String,
    val dateLabel: String,
    val status: ExamStatus,
    val score: Double? = null,
    val maxScore: Double? = null,
    val teacherEvaluationNote: String? = null,
    val detailsNote: String? = null,
)

data class OnlineAssessmentQuestion(
    val id: String,
    val questionNumber: Int,
    val questionType: String,
    val prompt: String,
    val maxScore: Double,
    val options: List<String> = emptyList(),
    val isRequired: Boolean = true,
)

data class OnlineAssessment(
    val targetId: String,
    val assessmentId: String,
    val teacherId: String,
    val title: String,
    val subject: String,
    val startsAt: String,
    val endsAt: String? = null,
    val retakesAllowed: Boolean = false,
    val retakeStartsAt: String? = null,
    val retakeEndsAt: String? = null,
    val maxScore: Double,
    val timeLimitMinutes: Int? = null,
    val targetStatus: String,
    val attemptsCount: Int,
    val attemptSequence: Int = 0,
    val maxAttempts: Int,
    val lastAttemptId: String? = null,
    val lastAttemptStatus: String? = null,
    val lastSubmittedAt: String? = null,
    val lastScore: Double? = null,
    val questions: List<OnlineAssessmentQuestion> = emptyList(),
    val teacherName: String = "",
    val instructions: String = "",
)

data class OnlineAssessmentStartResult(
    val attemptId: String,
    val attemptStatus: String = "IN_PROGRESS",
    val startedAt: String? = null,
    val expiresAt: String? = null,
)

enum class OnlineRecitationStatus(val labelAr: String) {
    NOT_RECORDED("متاح للتسميع"),
    IN_PROGRESS("قيد التسجيل"),
    RECORDED("بانتظار المراجعة"),
    APPROVED("معتمد"),
    VOID("ملغى / أعيد"),
    ;

    companion object {
        fun fromRaw(raw: String?): OnlineRecitationStatus = when (raw?.trim()?.uppercase()) {
            "IN_PROGRESS" -> IN_PROGRESS
            "RECORDED", "SUBMITTED", "PENDING_REVIEW" -> RECORDED
            "APPROVED" -> APPROVED
            "VOID", "CANCELLED" -> VOID
            else -> NOT_RECORDED
        }
    }
}

data class OnlineRecitation(
    val targetId: String,
    val recitationId: String,
    val teacherId: String,
    val teacherName: String = "",
    val subjectName: String,
    val title: String,
    val contentReference: String = "",
    val maxScore: Double,
    val startsAt: String? = null,
    val endsAt: String? = null,
    val targetStatus: String = "NOT_RECORDED",
    val attemptsCount: Int = 0,
    val maxAttempts: Int = 1,
    val attemptId: String? = null,
    val storagePrefix: String? = null,
    val lastAttemptStatus: String? = null,
    val lastSubmittedAt: String? = null,
    val approvedScore: Double? = null,
    val teacherNote: String? = null,
    val studentNote: String? = null,
    val durationSeconds: Int? = null,
) {
    val effectiveStatus: OnlineRecitationStatus
        get() = OnlineRecitationStatus.fromRaw(lastAttemptStatus ?: targetStatus)

    /** Scores are strictly hidden from students until the teacher approves the attempt. */
    val visibleScore: Double?
        get() = if (effectiveStatus == OnlineRecitationStatus.APPROVED) approvedScore else null

    /** Teacher feedback notes are strictly hidden from students until the attempt is approved. */
    val visibleTeacherNote: String?
        get() = if (effectiveStatus == OnlineRecitationStatus.APPROVED) {
            teacherNote?.takeIf { it.isNotBlank() }
        } else {
            null
        }

    fun canStartAt(nowMillis: Long): Boolean {
        if (effectiveStatus == OnlineRecitationStatus.RECORDED) return false
        if (effectiveStatus == OnlineRecitationStatus.APPROVED && attemptsCount >= maxAttempts) return false
        if (attemptsCount >= maxAttempts && effectiveStatus != OnlineRecitationStatus.IN_PROGRESS && effectiveStatus != OnlineRecitationStatus.VOID) {
            return false
        }
        val startMillis = startsAt?.takeIf { it.isNotBlank() }?.let {
            runCatching { java.time.Instant.parse(it).toEpochMilli() }.getOrNull()
        }
        val endMillis = endsAt?.takeIf { it.isNotBlank() }?.let {
            runCatching { java.time.Instant.parse(it).toEpochMilli() }.getOrNull()
        }
        if (startMillis != null && nowMillis < startMillis) return false
        if (endMillis != null && nowMillis > endMillis) return false
        return true
    }

    fun isExpiredAt(nowMillis: Long): Boolean {
        val endMillis = endsAt?.takeIf { it.isNotBlank() }?.let {
            runCatching { java.time.Instant.parse(it).toEpochMilli() }.getOrNull()
        } ?: return false
        return nowMillis > endMillis
    }

    fun isUpcomingAt(nowMillis: Long): Boolean {
        val startMillis = startsAt?.takeIf { it.isNotBlank() }?.let {
            runCatching { java.time.Instant.parse(it).toEpochMilli() }.getOrNull()
        } ?: return false
        return nowMillis < startMillis
    }
}

data class OnlineRecitationStartResult(
    val attemptId: String,
    val storagePrefix: String,
    val attemptStatus: String = "IN_PROGRESS",
)

data class OnlineRecitationResult(
    val attemptId: String,
    val targetId: String,
    val recitationId: String,
    val studentId: String = "",
    val teacherId: String = "",
    val teacherName: String = "",
    val subjectName: String,
    val title: String,
    val contentReference: String = "",
    val score: Double,
    val maxScore: Double,
    val teacherNote: String? = null,
    val status: String = "APPROVED",
    val approvedAt: String? = null,
) {
    val isApproved: Boolean
        get() = status.equals("APPROVED", ignoreCase = true)
}

object OnlineRecitationValidation {
    const val STORAGE_BUCKET = "madar-recitation-submissions"
    const val RECORDING_MIME_TYPE = "audio/mp4"
    const val RECORDING_FILE_NAME = "recording.m4a"
    const val MAX_DURATION_SECONDS = 15 * 60 // 15 minutes
    const val MAX_DURATION_MILLIS = MAX_DURATION_SECONDS * 1000L
    const val MAX_FILE_BYTES = 25 * 1024 * 1024 // 25 MiB = 26,214,400 bytes

    val ALLOWED_MIME_TYPES = setOf(
        "audio/mp4",
        "audio/m4a",
        "audio/x-m4a",
        "audio/aac",
        "audio/aacp",
        "audio/mpeg",
        "audio/mp3",
        "audio/ogg",
        "audio/webm",
        "audio/3gpp",
        "audio/amr",
    )

    fun normalizeMimeType(mimeType: String?): String =
        mimeType?.trim()?.lowercase()?.substringBefore(';').orEmpty()

    fun isMimeTypeAllowed(mimeType: String?): Boolean =
        normalizeMimeType(mimeType) in ALLOWED_MIME_TYPES

    fun validateAudio(
        mimeType: String?,
        byteSize: Long,
        durationSeconds: Int,
    ): String? = when {
        byteSize <= 0L -> "الملف الصوتي فارغ أو غير صالح."
        byteSize > MAX_FILE_BYTES -> "حجم الملف يتجاوز الحد الأقصى المسموح (25 ميجابايت)."
        !isMimeTypeAllowed(mimeType) -> "صيغة الملف الصوتي غير مدعومة. اختر ملف M4A أو MP4 أو AAC أو MP3 أو OGG أو WEBM."
        durationSeconds < 0 -> "مدة التسجيل غير صالحة."
        durationSeconds > MAX_DURATION_SECONDS -> "مدة التسجيل تتجاوز الحد الأقصى المسموح (15 دقيقة)."
        else -> null
    }
}

data class SubjectProgressSeries(
    val teacherId: String,
    val teacherName: String,
    val subjectName: String,
    val accentIndex: Int,
    val points: List<Pair<String, Float>>, // (Label, percentage 0..100)
)

data class TeacherEvaluation(
    val id: String,
    val studentId: String,
    val teacherId: String,
    val teacherName: String,
    val subjectName: String,
    val periodLabel: String,
    val ratingLabel: String,
    val strengths: String,
    val recommendations: String,
    val updatedAtLabel: String,
)

data class AcademicReport(
    val id: String,
    val studentId: String,
    val studentName: String,
    val teacherId: String,
    val teacherName: String,
    val subjectName: String,
    val category: ReportCategory,
    val periodLabel: String,
    val reportDateLabel: String,
    val summaryText: String,
    val highlights: List<Pair<String, String>>,
    val supportsExport: Boolean = false,
)

data class PaymentRecord(
    val id: String,
    val studentId: String,
    val studentName: String,
    val teacherId: String,
    val teacherName: String,
    val subjectName: String,
    val accentIndex: Int,
    val title: String,
    val amountSar: Double,
    val dueDateLabel: String,
    val paidDateLabel: String? = null,
    val status: PaymentStatus,
    val receiptNumber: String? = null,
    val isBackendConfirmed: Boolean = false,
    val paidAmountSar: Double = if (status == PaymentStatus.PAID) amountSar else 0.0,
    val remainingAmountSar: Double = (amountSar - paidAmountSar).coerceAtLeast(0.0),
)

data class PaymentReceipt(
    val transactionId: String,
    val receiptNumber: String,
    val studentId: String,
    val studentName: String,
    val teacherId: String,
    val teacherName: String,
    val subjectName: String,
    val paymentYear: Int,
    val paymentMonth: Int,
    val amount: Double,
    val paymentMethod: String,
    val note: String? = null,
    val paidAt: String,
)

data class ScheduleSession(
    val id: String,
    val studentId: String,
    val studentName: String,
    val teacherId: String,
    val teacherName: String,
    val subjectName: String,
    val accentIndex: Int,
    val dayOfWeekIndex: Int, // 0=الأحد .. 6=السبت
    val dayLabel: String,
    val startTime: String,
    val endTime: String,
    val locationOrLink: String,
    val sessionDate: String? = null,
    val sessionType: String? = null,
    val sessionStatus: String? = null,
)

data class StudentLearningMaterial(
    val id: String,
    val type: String,
    val teacherId: String,
    val teacherName: String,
    val subjectName: String,
    val title: String,
    val content: String,
    val resourceUrl: String? = null,
    val materialDate: String,
    val createdAt: String,
)

data class AnnouncementItem(
    val id: String,
    val studentId: String,
    val teacherId: String,
    val teacherName: String,
    val subjectName: String,
    val targetGroup: String,
    val category: AnnouncementCategory,
    val title: String,
    val content: String,
    val publishedAtLabel: String,
    val attachments: List<String> = emptyList(),
)

data class NotificationItem(
    val id: String,
    val studentId: String,
    val studentName: String,
    val teacherId: String,
    val teacherName: String,
    val type: NotificationType,
    val title: String,
    val body: String,
    val timestampLabel: String,
    val isRead: Boolean,
    val isArchived: Boolean = false,
    val destination: NotificationDestination,
)

data class MessageReaction(
    val emoji: String,
    val count: Int,
    val reactedByMe: Boolean,
)

data class ChatMessage(
    val id: String,
    /** True when this message was sent by the currently signed-in family participant. */
    val senderIsParent: Boolean,
    val text: String,
    val timestampLabel: String,
    val attachmentName: String? = null,
    val attachmentPath: String? = null,
    val deliveryStatusLabel: String? = null,
    /** PARENT, STUDENT, or TEACHER; retained so family members see who sent each message. */
    val senderRole: String = if (senderIsParent) "PARENT" else "TEACHER",
    val attachmentMimeType: String? = null,
    val reactions: List<MessageReaction> = emptyList(),
    val clientId: String? = null,
    val createdAtMillis: Long = 0L,
) {
    val hasAttachment: Boolean
        get() = !attachmentPath.isNullOrBlank() || !attachmentName.isNullOrBlank()

    val displayText: String
        get() {
            val trimmed = text.trim()
            return if (hasAttachment && trimmed in LEGACY_ATTACHMENT_PLACEHOLDERS) "" else text
        }

    companion object {
        val LEGACY_ATTACHMENT_PLACEHOLDERS = setOf("", "مرفق", "رسالة صوتية")
    }
}

data class MessageAttachment(
    val fileName: String,
    val mimeType: String,
    val byteSize: Int,
    val content: ByteArray,
) {
    fun isAllowed(): Boolean =
        mimeType.lowercase() in ALLOWED_MIME_TYPES &&
            byteSize in 1..MAX_BYTES &&
            content.size == byteSize

    val isAudio: Boolean get() = mimeType.lowercase().startsWith("audio/")

    /** Homework submissions deliberately retain their original image/PDF-only 5 MiB policy. */
    fun isAllowedForHomework(): Boolean =
        mimeType.lowercase() in HOMEWORK_ALLOWED_MIME_TYPES &&
            byteSize in 1..HOMEWORK_MAX_BYTES &&
            content.size == byteSize

    companion object {
        const val MAX_BYTES = 26_214_400
        const val HOMEWORK_MAX_BYTES = 5_242_880
        val HOMEWORK_ALLOWED_MIME_TYPES = setOf("image/jpeg", "image/png", "image/webp", "application/pdf")
        val ALLOWED_MIME_TYPES = setOf(
            "image/jpeg", "image/png", "image/webp", "application/pdf",
            "audio/mp4", "audio/aac", "audio/ogg", "audio/webm",
            "audio/mpeg", "audio/3gpp", "audio/amr",
            "video/mp4", "video/webm",
        )
    }
}

data class MessageThread(
    val id: String,
    val studentId: String,
    val studentName: String,
    val teacherId: String,
    val teacherName: String,
    val subjectName: String,
    val accentIndex: Int,
    val lastMessagePreview: String,
    val lastTimestampLabel: String,
    val isMessagingBackendEnabled: Boolean = false,
    val messages: List<ChatMessage> = emptyList(),
    /** A closed thread remains readable but does not accept new replies. */
    val isThreadOpen: Boolean = true,
    /** Whether the parent has explicitly allowed the linked student to join. */
    val allowStudentParticipation: Boolean = false,
)

data class PendingLinkRequest(
    val id: String,
    val studentName: String,
    val teacherName: String,
    val subjectName: String,
    val requestedAtLabel: String,
    val statusLabel: String,
)

data class FamilyRelation(
    val id: String,
    val memberName: String,
    val roleLabel: String,
    val linkedChildrenNames: List<String>,
)

data class NotificationSettingsState(
    val allChildrenEnabled: Boolean = true,
    val perChildEnabled: Map<String, Boolean> = emptyMap(),
    val perTeacherEnabled: Map<String, Boolean> = emptyMap(),
    val enabledTypes: Set<NotificationType> = NotificationType.entries.toSet(),
)

data class LinkCodePreviewResult(
    val validationState: LinkCodeValidationState,
    val studentName: String? = null,
    val teacherName: String? = null,
    val subjectName: String? = null,
    val message: String,
    /** Family identity returned by the backend after a successful redemption. */
    val familyStudentId: String? = null,
    /** Exact teacher-to-family relationship created by the backend. */
    val studentTeacherLinkId: String? = null,
)


/** Checks whether the signed-in student may start another upload at the supplied clock time. */
fun OnlineAssessment.canSubmitAt(nowMillis: Long): Boolean {
    fun parseInstant(value: String?): Long? {
        if (value.isNullOrBlank()) return null
        return runCatching { java.time.Instant.parse(value).toEpochMilli() }.getOrNull()
    }

    val firstStart = parseInstant(startsAt) ?: return false
    val firstEnd = if (endsAt == null) null else parseInstant(endsAt) ?: return false
    val hasFirstWindow = nowMillis >= firstStart && (firstEnd == null || nowMillis <= firstEnd)

    if (attemptsCount == 0) {
        val initialTarget = targetStatus == "NOT_RECORDED" ||
            (targetStatus == "PERFORMED" && lastAttemptStatus == "VOID")
        return initialTarget && hasFirstWindow
    }

    if (!retakesAllowed || targetStatus != "PERFORMED" ||
        attemptsCount >= maxAttempts || maxAttempts < 2 ||
        lastAttemptStatus !in setOf("APPROVED", "VOID")) {
        return false
    }

    val retakeStart = if (retakeStartsAt == null) firstStart else parseInstant(retakeStartsAt) ?: return false
    val retakeEnd = if (retakeEndsAt == null) firstEnd else parseInstant(retakeEndsAt) ?: return false
    return nowMillis >= retakeStart && (retakeEnd == null || nowMillis <= retakeEnd)
}
