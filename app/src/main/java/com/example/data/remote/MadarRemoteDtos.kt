package com.example.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class AccountContextDto(
    @SerialName("authenticated_user_id") val authenticatedUserId: String,
    @SerialName("available_roles") val availableRoles: List<String> = emptyList(),
    @SerialName("active_role") val activeRole: String? = null,
    @SerialName("bound_student_id") val boundStudentId: String? = null,
    @SerialName("children_count") val childrenCount: Int = 0,
    @SerialName("account_status") val accountStatus: String = "unlinked",
)

@Serializable
data class ParentProfileDto(
    val id: String,
    @SerialName("full_name") val fullName: String,
    val phone: String? = null,
    @SerialName("phone_verified_at") val phoneVerifiedAt: String? = null,
    val email: String? = null,
    val status: String = "active",
)

@Serializable
data class ParentChildDto(
    @SerialName("family_student_id") val familyStudentId: String,
    @SerialName("display_name") val displayName: String,
    val relationship: String = "guardian",
    @SerialName("is_primary") val isPrimary: Boolean = false,
    @SerialName("can_manage_links") val canManageLinks: Boolean = false,
    @SerialName("can_view_payments") val canViewPayments: Boolean = false,
    @SerialName("teachers_count") val teachersCount: Int = 0,
    @SerialName("pending_homework_count") val pendingHomeworkCount: Int = 0,
    @SerialName("upcoming_exams_count") val upcomingExamsCount: Int = 0,
    @SerialName("absence_count_this_month") val absenceCountThisMonth: Int = 0,
    @SerialName("today_attendance_status") val todayAttendanceStatus: String? = null,
    @SerialName("has_student_account") val hasStudentAccount: Boolean = false,
)

@Serializable
data class ChildTeacherDto(
    @SerialName("student_teacher_link_id") val studentTeacherLinkId: String,
    @SerialName("family_student_id") val familyStudentId: String,
    @SerialName("teacher_student_id") val teacherStudentId: String,
    @SerialName("teacher_id") val teacherId: String,
    @SerialName("organization_id") val organizationId: String? = null,
    @SerialName("student_name") val studentName: String? = null,
    @SerialName("teacher_name") val teacherName: String,
    @SerialName("subject_name") val subjectName: String? = null,
    @SerialName("center_name") val centerName: String? = null,
    @SerialName("grade_name") val gradeName: String? = null,
    @SerialName("group_id") val groupId: String? = null,
    @SerialName("group_name") val groupName: String? = null,
    @SerialName("group_location") val groupLocation: String? = null,
    @SerialName("start_time") val startTime: String? = null,
    @SerialName("end_time") val endTime: String? = null,
    @SerialName("student_code") val studentCode: String? = null,
)

@Serializable
data class ActivityDto(
    @SerialName("source_id") val sourceId: String,
    @SerialName("family_student_id") val familyStudentId: String,
    @SerialName("teacher_student_id") val teacherStudentId: String,
    @SerialName("teacher_id") val teacherId: String,
    @SerialName("organization_id") val organizationId: String? = null,
    @SerialName("teacher_name") val teacherName: String,
    @SerialName("event_type") val eventType: String,
    val title: String,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class AttendanceDto(
    @SerialName("source_id") val sourceId: String,
    @SerialName("family_student_id") val familyStudentId: String,
    @SerialName("teacher_student_id") val teacherStudentId: String,
    @SerialName("teacher_id") val teacherId: String,
    @SerialName("organization_id") val organizationId: String? = null,
    @SerialName("teacher_name") val teacherName: String,
    @SerialName("subject_name") val subjectName: String? = null,
    @SerialName("group_name") val groupName: String? = null,
    @SerialName("attendance_date") val attendanceDate: String,
    val status: String,
    val note: String? = null,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class StudentHomeworkSubmissionDto(
    val id: String,
    @SerialName("homework_id") val homeworkId: String,
    @SerialName("family_student_id") val familyStudentId: String,
    @SerialName("teacher_id") val teacherId: String,
    @SerialName("teacher_name") val teacherName: String,
    @SerialName("file_name") val fileName: String,
    @SerialName("storage_bucket") val storageBucket: String,
    @SerialName("storage_path") val storagePath: String,
    @SerialName("mime_type") val mimeType: String,
    @SerialName("byte_size") val byteSize: Int,
    val note: String? = null,
    val status: String,
    val score: Double? = null,
    @SerialName("max_score") val maxScore: Double? = null,
    val feedback: String? = null,
    @SerialName("submitted_at") val submittedAt: String,
    @SerialName("reviewed_at") val reviewedAt: String? = null,
)

@Serializable
data class HomeworkDto(
    @SerialName("source_id") val sourceId: String,
    @SerialName("family_student_id") val familyStudentId: String,
    @SerialName("teacher_student_id") val teacherStudentId: String,
    @SerialName("teacher_id") val teacherId: String,
    @SerialName("organization_id") val organizationId: String? = null,
    @SerialName("student_name") val studentName: String? = null,
    @SerialName("teacher_name") val teacherName: String,
    @SerialName("subject_name") val subjectName: String? = null,
    val title: String,
    val description: String = "",
    @SerialName("homework_date") val homeworkDate: String,
    @SerialName("due_date") val dueDate: String? = null,
    @SerialName("db_status") val dbStatus: String,
    @SerialName("effective_status") val effectiveStatus: String,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class ExamDto(
    @SerialName("source_id") val sourceId: String,
    @SerialName("family_student_id") val familyStudentId: String,
    @SerialName("teacher_student_id") val teacherStudentId: String,
    @SerialName("teacher_id") val teacherId: String,
    @SerialName("organization_id") val organizationId: String? = null,
    @SerialName("teacher_name") val teacherName: String,
    @SerialName("subject_name") val subjectName: String? = null,
    @SerialName("exam_name") val examName: String,
    @SerialName("exam_date") val examDate: String,
    val score: Double? = null,
    @SerialName("max_score") val maxScore: Double? = null,
    val percentage: Double? = null,
    val note: String? = null,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class OnlineAssessmentQuestionDto(
    val id: String,
    @SerialName("question_number") val questionNumber: Int,
    @SerialName("question_type") val questionType: String,
    val prompt: String,
    @SerialName("max_score") val maxScore: Double,
    val options: List<String> = emptyList(),
    @SerialName("is_required") val isRequired: Boolean = true,
)

@Serializable
data class StudentOnlineAssessmentDto(
    @SerialName("target_id") val targetId: String,
    @SerialName("assessment_id") val assessmentId: String,
    @SerialName("teacher_id") val teacherId: String,
    @SerialName("teacher_name") val teacherName: String? = null,
    val title: String,
    val subject: String,
    val instructions: String? = null,
    @SerialName("starts_at") val startsAt: String,
    @SerialName("ends_at") val endsAt: String? = null,
    @SerialName("retakes_allowed") val retakesAllowed: Boolean = false,
    @SerialName("retake_starts_at") val retakeStartsAt: String? = null,
    @SerialName("retake_ends_at") val retakeEndsAt: String? = null,
    @SerialName("max_score") val maxScore: Double,
    @SerialName("time_limit_minutes") val timeLimitMinutes: Int? = null,
    @SerialName("target_status") val targetStatus: String,
    @SerialName("attempts_count") val attemptsCount: Int,
    @SerialName("attempt_sequence") val attemptSequence: Int = 0,
    @SerialName("max_attempts") val maxAttempts: Int,
    @SerialName("last_attempt_id") val lastAttemptId: String? = null,
    @SerialName("last_attempt_status") val lastAttemptStatus: String? = null,
    @SerialName("last_submitted_at") val lastSubmittedAt: String? = null,
    @SerialName("last_score") val lastScore: Double? = null,
    val questions: List<OnlineAssessmentQuestionDto> = emptyList(),
)

@Serializable
data class StartOnlineAssessmentDto(
    @SerialName("attempt_id") val attemptId: String,
    @SerialName("attempt_status") val attemptStatus: String? = "IN_PROGRESS",
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
)

@Serializable
data class OnlineRecitationDto(
    @SerialName("target_id") val targetId: String,
    @SerialName("recitation_id") val recitationId: String,
    @SerialName("teacher_id") val teacherId: String = "",
    @SerialName("teacher_name") val teacherName: String? = null,
    @SerialName("subject_name") val subjectName: String? = null,
    val subject: String? = null,
    val title: String,
    @SerialName("content_reference") val contentReference: String? = null,
    val content: String? = null,
    @SerialName("max_score") val maxScore: Double = 0.0,
    @SerialName("starts_at") val startsAt: String? = null,
    @SerialName("ends_at") val endsAt: String? = null,
    @SerialName("target_status") val targetStatus: String? = "NOT_RECORDED",
    @SerialName("attempts_count") val attemptsCount: Int = 0,
    @SerialName("max_attempts") val maxAttempts: Int = 1,
    @SerialName("attempt_id") val attemptId: String? = null,
    @SerialName("last_attempt_id") val lastAttemptId: String? = null,
    @SerialName("storage_prefix") val storagePrefix: String? = null,
    @SerialName("last_attempt_status") val lastAttemptStatus: String? = null,
    @SerialName("attempt_status") val attemptStatus: String? = null,
    @SerialName("last_submitted_at") val lastSubmittedAt: String? = null,
    @SerialName("last_score") val lastScore: Double? = null,
    val score: Double? = null,
    @SerialName("teacher_note") val teacherNote: String? = null,
    @SerialName("student_note") val studentNote: String? = null,
    @SerialName("duration_seconds") val durationSeconds: Int? = null,
)

@Serializable
data class StartOnlineRecitationDto(
    @SerialName("attempt_id") val attemptId: String,
    @SerialName("storage_prefix") val storagePrefix: String,
    @SerialName("attempt_status") val attemptStatus: String? = "IN_PROGRESS",
)

@Serializable
data class OnlineRecitationResultDto(
    @SerialName("attempt_id") val attemptId: String,
    @SerialName("target_id") val targetId: String = "",
    @SerialName("recitation_id") val recitationId: String = "",
    @SerialName("family_student_id") val familyStudentId: String? = null,
    @SerialName("teacher_id") val teacherId: String? = null,
    @SerialName("teacher_name") val teacherName: String? = null,
    @SerialName("subject_name") val subjectName: String? = null,
    val subject: String? = null,
    val title: String,
    @SerialName("content_reference") val contentReference: String? = null,
    val score: Double,
    @SerialName("max_score") val maxScore: Double,
    @SerialName("teacher_note") val teacherNote: String? = null,
    val status: String = "APPROVED",
    @SerialName("approved_at") val approvedAt: String? = null,
)

@Serializable
data class AcademicProgressDto(
    @SerialName("teacher_id") val teacherId: String,
    @SerialName("teacher_name") val teacherName: String,
    @SerialName("subject_name") val subjectName: String? = null,
    @SerialName("exam_id") val examId: String,
    @SerialName("exam_name") val examName: String,
    @SerialName("exam_date") val examDate: String,
    val percentage: Double? = null,
)

@Serializable
data class MonthlyReportDto(
    @SerialName("source_id") val sourceId: String,
    @SerialName("family_student_id") val familyStudentId: String,
    @SerialName("teacher_student_id") val teacherStudentId: String,
    @SerialName("teacher_id") val teacherId: String,
    @SerialName("organization_id") val organizationId: String? = null,
    @SerialName("teacher_name") val teacherName: String,
    @SerialName("subject_name") val subjectName: String? = null,
    @SerialName("report_year") val reportYear: Int,
    @SerialName("report_month") val reportMonth: Int,
    @SerialName("teacher_note") val teacherNote: String = "",
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class RecitationDto(
    @SerialName("source_id") val sourceId: String,
    @SerialName("family_student_id") val familyStudentId: String,
    @SerialName("teacher_student_id") val teacherStudentId: String,
    @SerialName("teacher_id") val teacherId: String,
    @SerialName("organization_id") val organizationId: String? = null,
    @SerialName("teacher_name") val teacherName: String,
    @SerialName("subject_name") val subjectName: String? = null,
    val title: String,
    val content: String = "",
    @SerialName("recitation_date") val recitationDate: String,
    val score: Double? = null,
    @SerialName("max_score") val maxScore: Double? = null,
    val note: String? = null,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class PaymentDto(
    @SerialName("source_id") val sourceId: String,
    @SerialName("family_student_id") val familyStudentId: String,
    @SerialName("teacher_student_id") val teacherStudentId: String,
    @SerialName("teacher_id") val teacherId: String,
    @SerialName("organization_id") val organizationId: String? = null,
    @SerialName("student_name") val studentName: String,
    @SerialName("teacher_name") val teacherName: String,
    @SerialName("subject_name") val subjectName: String? = null,
    @SerialName("payment_year") val paymentYear: Int,
    @SerialName("payment_month") val paymentMonth: Int,
    val amount: Double,
    @SerialName("is_paid") val isPaid: Boolean,
    @SerialName("paid_at") val paidAt: String? = null,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class PaymentReceiptDto(
    @SerialName("transaction_id") val transactionId: String,
    @SerialName("receipt_number") val receiptNumber: String,
    @SerialName("family_student_id") val familyStudentId: String,
    @SerialName("teacher_student_id") val teacherStudentId: String,
    @SerialName("teacher_id") val teacherId: String,
    @SerialName("student_name") val studentName: String,
    @SerialName("teacher_name") val teacherName: String,
    @SerialName("subject_name") val subjectName: String? = null,
    @SerialName("payment_year") val paymentYear: Int,
    @SerialName("payment_month") val paymentMonth: Int,
    val amount: Double,
    @SerialName("payment_method") val paymentMethod: String,
    val note: String? = null,
    @SerialName("paid_at") val paidAt: String,
)

@Serializable
data class ParentPaymentBalanceDto(
    @SerialName("source_id") val sourceId: String,
    @SerialName("family_student_id") val familyStudentId: String,
    @SerialName("teacher_student_id") val teacherStudentId: String,
    @SerialName("teacher_id") val teacherId: String,
    @SerialName("organization_id") val organizationId: String? = null,
    @SerialName("student_name") val studentName: String,
    @SerialName("teacher_name") val teacherName: String,
    @SerialName("subject_name") val subjectName: String? = null,
    @SerialName("payment_year") val paymentYear: Int,
    @SerialName("payment_month") val paymentMonth: Int,
    @SerialName("due_amount") val dueAmount: Double,
    @SerialName("paid_amount") val paidAmount: Double,
    @SerialName("remaining_amount") val remainingAmount: Double,
    @SerialName("payment_status") val paymentStatus: String,
    @SerialName("last_paid_at") val lastPaidAt: String? = null,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class ScheduleDto(
    @SerialName("source_id") val sourceId: String,
    @SerialName("family_student_id") val familyStudentId: String,
    @SerialName("teacher_student_id") val teacherStudentId: String,
    @SerialName("teacher_id") val teacherId: String,
    @SerialName("organization_id") val organizationId: String? = null,
    @SerialName("group_id") val groupId: String,
    @SerialName("student_name") val studentName: String? = null,
    @SerialName("teacher_name") val teacherName: String,
    @SerialName("subject_name") val subjectName: String? = null,
    @SerialName("group_name") val groupName: String,
    @SerialName("day_of_week") val dayOfWeek: String,
    @SerialName("start_time") val startTime: String,
    @SerialName("end_time") val endTime: String,
    val location: String? = null,
)

@Serializable
data class StudentLessonSessionDto(
    @SerialName("source_id") val sourceId: String,
    @SerialName("family_student_id") val familyStudentId: String,
    @SerialName("teacher_student_id") val teacherStudentId: String,
    @SerialName("teacher_id") val teacherId: String,
    @SerialName("organization_id") val organizationId: String? = null,
    @SerialName("group_id") val groupId: String,
    @SerialName("teacher_name") val teacherName: String,
    @SerialName("subject_name") val subjectName: String,
    @SerialName("group_name") val groupName: String,
    @SerialName("session_date") val sessionDate: String,
    @SerialName("start_time") val startTime: String,
    @SerialName("end_time") val endTime: String,
    val location: String? = null,
    @SerialName("session_type") val sessionType: String,
    @SerialName("session_status") val sessionStatus: String,
    @SerialName("session_notes") val sessionNotes: String? = null,
)

@Serializable
data class StudentScheduleSnapshotDto(
    val recurring: List<ScheduleDto> = emptyList(),
    val dated: List<StudentLessonSessionDto> = emptyList(),
)

@Serializable
data class StudentLearningMaterialDto(
    @SerialName("source_id") val sourceId: String,
    @SerialName("source_type") val sourceType: String,
    @SerialName("teacher_id") val teacherId: String,
    @SerialName("teacher_name") val teacherName: String,
    @SerialName("subject_name") val subjectName: String? = null,
    val title: String,
    val content: String? = null,
    @SerialName("resource_url") val resourceUrl: String? = null,
    @SerialName("material_date") val materialDate: String? = null,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class AnnouncementDto(
    @SerialName("source_id") val sourceId: String,
    @SerialName("family_student_id") val familyStudentId: String,
    @SerialName("teacher_student_id") val teacherStudentId: String,
    @SerialName("teacher_id") val teacherId: String,
    @SerialName("organization_id") val organizationId: String? = null,
    @SerialName("student_name") val studentName: String? = null,
    @SerialName("teacher_name") val teacherName: String,
    @SerialName("subject_name") val subjectName: String? = null,
    @SerialName("target_scope") val targetScope: String = "all_teacher_students",
    @SerialName("announcement_type") val announcementType: String = "GENERAL",
    val title: String,
    val body: String,
    @SerialName("published_at") val publishedAt: String? = null,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class FamilyNotificationDto(
    val id: String,
    @SerialName("family_student_id") val familyStudentId: String? = null,
    @SerialName("teacher_id") val teacherId: String? = null,
    @SerialName("teacher_student_id") val teacherStudentId: String? = null,
    @SerialName("event_type") val eventType: String,
    val title: String,
    val body: String,
    val data: JsonObject = JsonObject(emptyMap()),
    @SerialName("delivery_status") val deliveryStatus: String,
    @SerialName("read_at") val readAt: String? = null,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class OfflineMessageThreadSnapshotDto(
    val thread: MessageThreadDto,
    val messages: List<FamilyMessageDto> = emptyList(),
)

@Serializable
data class MessageThreadDto(
    @SerialName("thread_id") val threadId: String,
    @SerialName("family_student_id") val familyStudentId: String,
    @SerialName("student_name") val studentName: String? = null,
    @SerialName("teacher_id") val teacherId: String,
    @SerialName("teacher_student_id") val teacherStudentId: String,
    @SerialName("teacher_name") val teacherName: String,
    @SerialName("subject_name") val subjectName: String? = null,
    val status: String = "open",
    @SerialName("last_message_preview") val lastMessagePreview: String? = null,
    @SerialName("last_message_at") val lastMessageAt: String? = null,
    @SerialName("allow_student_participation") val allowStudentParticipation: Boolean = false,
)

@Serializable
data class FamilyMessageDto(
    @SerialName("message_id") val messageId: String,
    @SerialName("thread_id") val threadId: String,
    @SerialName("sender_user_id") val senderUserId: String,
    @SerialName("sender_role") val senderRole: String,
    @SerialName("message_type") val messageType: String = "text",
    val body: String,
    @SerialName("attachment_path") val attachmentPath: String? = null,
    val status: String = "sent",
    @SerialName("read_at") val readAt: String? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("client_request_id") val clientRequestId: String? = null,
)

@Serializable
data class FamilyMessageReactionDto(
    @SerialName("message_id") val messageId: String,
    val reaction: String,
    @SerialName("reaction_count") val reactionCount: Int,
    @SerialName("reacted_by_me") val reactedByMe: Boolean,
)

@Serializable
data class PendingLinkDto(
    @SerialName("link_id") val linkId: String,
    @SerialName("link_kind") val linkKind: String,
    @SerialName("family_student_id") val familyStudentId: String,
    @SerialName("student_name") val studentName: String,
    @SerialName("teacher_id") val teacherId: String? = null,
    @SerialName("teacher_name") val teacherName: String? = null,
    val status: String,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class StudentTeacherInvitationPreviewDto(
    val valid: Boolean,
    @SerialName("error_code") val errorCode: String? = null,
    @SerialName("family_student_id") val familyStudentId: String? = null,
    @SerialName("teacher_id") val teacherId: String? = null,
    @SerialName("teacher_name") val teacherName: String? = null,
    @SerialName("subject_name") val subjectName: String? = null,
)

@Serializable
data class RedeemLinkResultDto(
    val success: Boolean,
    @SerialName("error_code") val errorCode: String? = null,
    @SerialName("error_message") val errorMessage: String? = null,
    @SerialName("family_student_id") val familyStudentId: String? = null,
    @SerialName("student_teacher_link_id") val studentTeacherLinkId: String? = null,
    @SerialName("link_status") val linkStatus: String? = null,
)

@Serializable
data class StudentProfileSnapshotDto(
    val profile: StudentProfileDto,
    val upcomingExamsCount: Int,
)

@Serializable
data class StudentActivitySnapshotDto(
    val homework: List<HomeworkDto> = emptyList(),
    val exams: List<ExamDto> = emptyList(),
)

@Serializable
data class StudentProfileDto(
    @SerialName("family_student_id") val familyStudentId: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("teachers_count") val teachersCount: Int = 0,
    @SerialName("grade_names") val gradeNames: List<String> = emptyList(),
    @SerialName("center_names") val centerNames: List<String> = emptyList(),
    @SerialName("pending_homework_count") val pendingHomeworkCount: Int = 0,
    @SerialName("today_attendance_status") val todayAttendanceStatus: String? = null,
)

@Serializable
data class StudentAccountInvitationDto(
    @SerialName("invitation_id") val invitationId: String,
    @SerialName("invite_code") val inviteCode: String,
    @SerialName("expires_at") val expiresAt: String,
)

@Serializable
data class NotificationPreferencesDto(
    @SerialName("user_id") val userId: String,
    @SerialName("attendance_enabled") val attendanceEnabled: Boolean = true,
    @SerialName("homework_enabled") val homeworkEnabled: Boolean = true,
    @SerialName("exams_enabled") val examsEnabled: Boolean = true,
    @SerialName("recitations_enabled") val recitationsEnabled: Boolean = true,
    @SerialName("announcements_enabled") val announcementsEnabled: Boolean = true,
    @SerialName("payments_enabled") val paymentsEnabled: Boolean = true,
    @SerialName("important_alerts_enabled") val importantAlertsEnabled: Boolean = true,
)

@Serializable
data class SignupResponseDto(
    @SerialName("user_id") val userId: String? = null,
    @SerialName("account_type") val accountType: String? = null,
    @SerialName("bound_student_id") val boundStudentId: String? = null,
    @SerialName("requires_email_verification") val requiresEmailVerification: Boolean = true,
    @SerialName("error_code") val errorCode: String? = null,
    @SerialName("otp_delivery_status") val otpDeliveryStatus: String? = null,
    val message: String? = null,
)


@Serializable
data class StudentPersonalItemDto(
    val id: String,
    @SerialName("item_type") val itemType: String,
    val title: String,
    val details: String? = null,
    @SerialName("subject_name") val subjectName: String? = null,
    @SerialName("due_at") val dueAt: String? = null,
    @SerialName("remind_at") val remindAt: String? = null,
    @SerialName("is_completed") val isCompleted: Boolean = false,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
)
