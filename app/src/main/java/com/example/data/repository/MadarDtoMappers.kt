package com.example.data.repository

import com.example.core.util.MadarChatTimeFormatter
import com.example.core.util.MadarDateTimeFormatter
import com.example.data.remote.*
import com.example.domain.model.*

internal object MadarDtoMappers {

    fun dayOfWeekToIndex(day: String): Pair<Int, String> = when (day.uppercase()) {
        "SUNDAY" -> 0 to "الأحد"
        "MONDAY" -> 1 to "الإثنين"
        "TUESDAY" -> 2 to "الثلاثاء"
        "WEDNESDAY" -> 3 to "الأربعاء"
        "THURSDAY" -> 4 to "الخميس"
        "FRIDAY" -> 5 to "الجمعة"
        "SATURDAY" -> 6 to "السبت"
        else -> 0 to day
    }

    fun mapAttendanceStatus(status: String): AttendanceStatus = when (status.uppercase()) {
        "PRESENT" -> AttendanceStatus.PRESENT
        "ABSENT" -> AttendanceStatus.ABSENT
        "LATE" -> AttendanceStatus.LATE
        "EXCUSED" -> AttendanceStatus.EXCUSED
        else -> AttendanceStatus.PRESENT
    }

    fun mapHomeworkStatus(effectiveStatus: String): HomeworkStatus = when (effectiveStatus.uppercase()) {
        "COMPLETED" -> HomeworkStatus.COMPLETED
        "OVERDUE" -> HomeworkStatus.OVERDUE
        "TODAY" -> HomeworkStatus.TODAY
        "UPCOMING" -> HomeworkStatus.UPCOMING
        else -> HomeworkStatus.ALL
    }

    fun mapAnnouncementCategory(type: String): AnnouncementCategory = when (type.uppercase()) {
        "SCHEDULE" -> AnnouncementCategory.SCHEDULE
        "EXAMS" -> AnnouncementCategory.EXAMS
        "HOMEWORK" -> AnnouncementCategory.HOMEWORK
        "IMPORTANT" -> AnnouncementCategory.IMPORTANT
        else -> AnnouncementCategory.GENERAL
    }

    fun mapNotificationType(
        eventType: String,
        data: kotlinx.serialization.json.JsonObject = kotlinx.serialization.json.JsonObject(emptyMap()),
    ): Pair<NotificationType, NotificationDestination> {
        val activityEngine = data["activity_engine"]?.toString()?.trim('"')
        val activityType = data["activity_type"]?.toString()?.trim('"')?.uppercase()
        val isQuestionAssessment = activityEngine == "ONLINE_ASSESSMENT_V2"
        return when (eventType.uppercase()) {
            "ATTENDANCE_RECORDED" -> NotificationType.ATTENDANCE to NotificationDestination.ATTENDANCE
            "HOMEWORK_CREATED", "HOMEWORK_REVIEWED" -> NotificationType.NEW_HOMEWORK to NotificationDestination.HOMEWORK
            "EXAM_CREATED" -> if (isQuestionAssessment && activityType == "EXAM") {
                NotificationType.EXAM to NotificationDestination.ONLINE_EXAMS
            } else {
                NotificationType.EXAM to NotificationDestination.EXAMS
            }
            "RECITATION_RECORDED" -> if (isQuestionAssessment && activityType == "RECITATION") {
                NotificationType.RECITATION to NotificationDestination.ONLINE_RECITATIONS
            } else {
                // The existing audio-recitation workflow keeps its legacy result destination.
                NotificationType.RESULT to NotificationDestination.EXAMS
            }
            "EXAM_RESULT_PUBLISHED", "MONTHLY_REPORT_PUBLISHED" ->
                NotificationType.RESULT to NotificationDestination.EXAMS
            "ANNOUNCEMENT_PUBLISHED" -> NotificationType.ANNOUNCEMENT to NotificationDestination.ANNOUNCEMENTS
            "LESSON_PAYMENT_RECORDED" -> NotificationType.PAYMENT to NotificationDestination.PAYMENTS
            "FAMILY_MESSAGE_RECEIVED" -> NotificationType.TEACHER_UPDATE to NotificationDestination.TEACHER_DETAILS
            else -> NotificationType.TEACHER_UPDATE to NotificationDestination.ANNOUNCEMENTS
        }
    }

    fun accentIndexFor(id: String): Int = kotlin.math.abs(id.hashCode()) % 6

    fun mapTeacherLink(dto: ChildTeacherDto): TeacherLink {
        val scheduleSummary = listOfNotNull(dto.startTime?.take(5), dto.endTime?.take(5))
            .takeIf { it.size == 2 }
            ?.joinToString(" - ") ?: "حسب جدول المجموعة"
        return TeacherLink(
            id = dto.teacherId,
            studentId = dto.familyStudentId,
            teacherName = dto.teacherName,
            subjectName = dto.subjectName ?: "مادة دراسية",
            groupName = dto.groupName ?: "المجموعة الأساسية",
            nextSessionLabel = scheduleSummary,
            lastUpdateLabel = "مرتبط ومفعّل",
            newHomeworkCount = 0,
            accentIndex = accentIndexFor(dto.teacherId),
            scheduleSummary = scheduleSummary,
            roomOrPlatformLabel = dto.groupLocation ?: dto.centerName ?: "المركز التعليمي",
            bioNote = dto.gradeName?.let { "الصف: $it" } ?: "",
            isMessagingEnabled = true,
            studentCode = dto.studentCode?.trim()?.takeIf { it.isNotBlank() },
        )
    }

    fun mapAttendance(dto: AttendanceDto): AttendanceRecord = AttendanceRecord(
        id = dto.sourceId,
        studentId = dto.familyStudentId,
        teacherId = dto.teacherId,
        teacherName = dto.teacherName,
        subjectName = dto.subjectName ?: "مادة دراسية",
        accentIndex = accentIndexFor(dto.teacherId),
        dateLabel = dto.attendanceDate,
        monthKey = dto.attendanceDate.take(7),
        sessionTitle = dto.groupName ?: "حصة دراسية",
        status = mapAttendanceStatus(dto.status),
        absenceReason = null,
        notes = dto.note,
    )

    fun mapHomework(dto: HomeworkDto, fallbackStudentName: String = ""): HomeworkTask = HomeworkTask(
        id = dto.sourceId,
        studentId = dto.familyStudentId,
        studentName = dto.studentName ?: fallbackStudentName,
        teacherId = dto.teacherId,
        teacherName = dto.teacherName,
        subjectName = dto.subjectName ?: "مادة دراسية",
        accentIndex = accentIndexFor(dto.teacherId),
        title = dto.title,
        shortDescription = dto.description.ifBlank { dto.title },
        instructions = dto.description,
        dueDateLabel = dto.dueDate ?: dto.homeworkDate,
        createdAtLabel = dto.homeworkDate,
        status = mapHomeworkStatus(dto.effectiveStatus),
        attachments = emptyList(),
        supportsSubmission = true,
    )

    fun mapExam(dto: ExamDto): ExamResult = ExamResult(
        id = dto.sourceId,
        studentId = dto.familyStudentId,
        teacherId = dto.teacherId,
        teacherName = dto.teacherName,
        subjectName = dto.subjectName ?: "مادة دراسية",
        accentIndex = accentIndexFor(dto.teacherId),
        title = dto.examName,
        dateLabel = dto.examDate,
        status = if (dto.score != null) ExamStatus.GRADED else ExamStatus.UPCOMING,
        score = dto.score,
        maxScore = dto.maxScore,
        teacherEvaluationNote = dto.note,
        detailsNote = dto.percentage?.let { "النسبة: $it%" },
    )

    fun mapOnlineRecitation(dto: OnlineRecitationDto): OnlineRecitation {
        val statusRaw = dto.lastAttemptStatus ?: dto.attemptStatus ?: dto.targetStatus
        val isApproved = statusRaw.equals("APPROVED", ignoreCase = true)
        return OnlineRecitation(
            targetId = dto.targetId,
            recitationId = dto.recitationId,
            teacherId = dto.teacherId,
            teacherName = dto.teacherName.orEmpty(),
            subjectName = dto.subjectName?.takeIf { it.isNotBlank() } ?: dto.subject.orEmpty().ifBlank { "مادة دراسية" },
            title = dto.title,
            contentReference = dto.contentReference?.takeIf { it.isNotBlank() } ?: dto.content.orEmpty(),
            maxScore = dto.maxScore,
            startsAt = dto.startsAt,
            endsAt = dto.endsAt,
            targetStatus = dto.targetStatus ?: "NOT_RECORDED",
            attemptsCount = dto.attemptsCount,
            maxAttempts = dto.maxAttempts.coerceAtLeast(1),
            attemptId = dto.attemptId ?: dto.lastAttemptId,
            storagePrefix = dto.storagePrefix,
            lastAttemptStatus = dto.lastAttemptStatus ?: dto.attemptStatus,
            lastSubmittedAt = dto.lastSubmittedAt,
            // Never expose score or teacher notes unless the server reports APPROVED.
            approvedScore = if (isApproved) (dto.score ?: dto.lastScore) else null,
            teacherNote = if (isApproved) dto.teacherNote else null,
            studentNote = dto.studentNote,
            durationSeconds = dto.durationSeconds,
        )
    }

    fun mapOnlineRecitationResult(dto: OnlineRecitationResultDto): OnlineRecitationResult? {
        if (!dto.status.equals("APPROVED", ignoreCase = true)) return null
        return OnlineRecitationResult(
            attemptId = dto.attemptId,
            targetId = dto.targetId,
            recitationId = dto.recitationId,
            studentId = dto.familyStudentId.orEmpty(),
            teacherId = dto.teacherId.orEmpty(),
            teacherName = dto.teacherName.orEmpty(),
            subjectName = dto.subjectName?.takeIf { it.isNotBlank() } ?: dto.subject.orEmpty().ifBlank { "مادة دراسية" },
            title = dto.title,
            contentReference = dto.contentReference.orEmpty(),
            score = dto.score,
            maxScore = dto.maxScore,
            teacherNote = dto.teacherNote,
            status = dto.status,
            approvedAt = dto.approvedAt,
        )
    }

    fun mapProgressSeries(items: List<AcademicProgressDto>): List<SubjectProgressSeries> =
        items.groupBy { it.teacherId }.map { (teacherId, rows) ->
            val first = rows.first()
            SubjectProgressSeries(
                teacherId = teacherId,
                teacherName = first.teacherName,
                subjectName = first.subjectName ?: "مادة دراسية",
                accentIndex = accentIndexFor(teacherId),
                points = rows.map { it.examName.take(12) to (it.percentage?.toFloat() ?: 0f) },
            )
        }

    fun mapParentPaymentBalance(dto: ParentPaymentBalanceDto): PaymentRecord {
        val due = dto.dueAmount.coerceAtLeast(0.0)
        val paid = dto.paidAmount.coerceIn(0.0, due)
        val remaining = (due - paid).coerceAtLeast(0.0)
        val status = when {
            due > 0.0 && remaining <= 0.0001 -> PaymentStatus.PAID
            paid > 0.0 -> PaymentStatus.PARTIAL
            dto.paymentStatus.equals("OVERDUE", ignoreCase = true) -> PaymentStatus.OVERDUE
            dto.paymentStatus.equals("PENDING_CONFIRMATION", ignoreCase = true) -> PaymentStatus.PENDING_CONFIRMATION
            else -> PaymentStatus.DUE
        }
        return PaymentRecord(
            id = dto.sourceId,
            studentId = dto.familyStudentId,
            studentName = dto.studentName,
            teacherId = dto.teacherId,
            teacherName = dto.teacherName,
            subjectName = dto.subjectName ?: "مادة دراسية",
            accentIndex = accentIndexFor(dto.teacherId),
            title = "مصروفات شهر ${dto.paymentMonth}/${dto.paymentYear}",
            amountSar = due,
            dueDateLabel = "${dto.paymentYear}-${dto.paymentMonth.toString().padStart(2, '0')}",
            paidDateLabel = dto.lastPaidAt,
            status = status,
            receiptNumber = null,
            isBackendConfirmed = true,
            paidAmountSar = paid,
            remainingAmountSar = remaining,
        )
    }

    fun mapPaymentReceipt(dto: PaymentReceiptDto): PaymentReceipt = PaymentReceipt(
        transactionId = dto.transactionId,
        receiptNumber = dto.receiptNumber,
        studentId = dto.familyStudentId,
        studentName = dto.studentName,
        teacherId = dto.teacherId,
        teacherName = dto.teacherName,
        subjectName = dto.subjectName ?: "مادة دراسية",
        paymentYear = dto.paymentYear,
        paymentMonth = dto.paymentMonth,
        amount = dto.amount.coerceAtLeast(0.0),
        paymentMethod = dto.paymentMethod,
        note = dto.note,
        paidAt = dto.paidAt,
    )

    fun mapSchedule(dto: ScheduleDto, fallbackStudentName: String = ""): ScheduleSession {
        val (dayIdx, dayLabel) = dayOfWeekToIndex(dto.dayOfWeek)
        return ScheduleSession(
            id = "${dto.sourceId}_${dto.dayOfWeek}_${dto.familyStudentId}",
            studentId = dto.familyStudentId,
            studentName = dto.studentName ?: fallbackStudentName,
            teacherId = dto.teacherId,
            teacherName = dto.teacherName,
            subjectName = dto.subjectName ?: "مادة دراسية",
            accentIndex = accentIndexFor(dto.teacherId),
            dayOfWeekIndex = dayIdx,
            dayLabel = dayLabel,
            startTime = dto.startTime.take(5),
            endTime = dto.endTime.take(5),
            locationOrLink = dto.location ?: dto.groupName,
        )
    }

    fun mapLessonSession(dto: StudentLessonSessionDto): ScheduleSession {
        val date = java.time.LocalDate.parse(dto.sessionDate)
        val (dayIndex, dayLabel) = dayOfWeekToIndex(date.dayOfWeek.name)
        return ScheduleSession(
            id = "lesson_" + dto.sourceId,
            studentId = dto.familyStudentId,
            studentName = "",
            teacherId = dto.teacherId,
            teacherName = dto.teacherName,
            subjectName = dto.subjectName.ifBlank { "مادة دراسية" },
            accentIndex = accentIndexFor(dto.teacherId),
            dayOfWeekIndex = dayIndex,
            dayLabel = dayLabel,
            startTime = dto.startTime.take(5),
            endTime = dto.endTime.take(5),
            locationOrLink = dto.location ?: dto.groupName,
            sessionDate = dto.sessionDate,
            sessionType = dto.sessionType,
            sessionStatus = dto.sessionStatus,
        )
    }

    fun mapLearningMaterial(dto: StudentLearningMaterialDto): StudentLearningMaterial =
        StudentLearningMaterial(
            id = dto.sourceId,
            type = dto.sourceType,
            teacherId = dto.teacherId,
            teacherName = dto.teacherName,
            subjectName = dto.subjectName ?: "مادة دراسية",
            title = dto.title,
            content = dto.content.orEmpty(),
            resourceUrl = dto.resourceUrl,
            materialDate = dto.materialDate.orEmpty(),
            createdAt = dto.createdAt,
        )

    fun mapAnnouncement(dto: AnnouncementDto): AnnouncementItem = AnnouncementItem(
        id = dto.sourceId,
        studentId = dto.familyStudentId,
        teacherId = dto.teacherId,
        teacherName = dto.teacherName,
        subjectName = dto.subjectName ?: "مادة دراسية",
        targetGroup = when (dto.targetScope) {
            "selected_group" -> "مجموعة محددة"
            "selected_students" -> "تنبيه خاص"
            else -> "جميع طلاب المعلم"
        },
        category = mapAnnouncementCategory(dto.announcementType),
        title = dto.title,
        content = dto.body,
        publishedAtLabel = (dto.publishedAt ?: dto.createdAt).take(10),
        attachments = emptyList(),
    )

    fun mapNotification(dto: FamilyNotificationDto): NotificationItem {
        val (type, dest) = mapNotificationType(dto.eventType, dto.data)
        return NotificationItem(
            id = dto.id,
            studentId = dto.familyStudentId ?: "",
            studentName = "",
            teacherId = dto.teacherId ?: "",
            teacherName = "",
            type = type,
            title = dto.title,
            body = dto.body,
            timestampLabel = dto.createdAt,
            isRead = dto.readAt != null,
            isArchived = false,
            destination = dest,
        )
    }

    fun mapMessages(
        threadDto: MessageThreadDto,
        messages: List<FamilyMessageDto>,
        selfIsStudent: Boolean = false,
        reactionsByMessageId: Map<String, List<MessageReaction>> = emptyMap(),
    ): MessageThread {
        val lastMillis = MadarChatTimeFormatter.parseIsoTimestampMillis(threadDto.lastMessageAt)
        val lastTimestampLabel = when {
            lastMillis != null -> MadarChatTimeFormatter.formatThreadListTimestamp(lastMillis)
            !threadDto.lastMessageAt.isNullOrBlank() -> MadarDateTimeFormatter.formatChatTimestamp(threadDto.lastMessageAt)
            else -> ""
        }
        return MessageThread(
            id = threadDto.threadId,
            studentId = threadDto.familyStudentId,
            studentName = threadDto.studentName ?: "",
            teacherId = threadDto.teacherId,
            teacherName = threadDto.teacherName,
            subjectName = threadDto.subjectName ?: "مادة دراسية",
            accentIndex = accentIndexFor(threadDto.teacherId),
            lastMessagePreview = threadDto.lastMessagePreview ?: "ابدأ المحادثة مع المعلم",
            lastTimestampLabel = lastTimestampLabel,
            isMessagingBackendEnabled = true,
            isThreadOpen = threadDto.status.equals("open", ignoreCase = true),
            allowStudentParticipation = threadDto.allowStudentParticipation,
            messages = messages.reversed().map { msg ->
                val fromFamily = if (selfIsStudent) msg.senderRole == "STUDENT" else msg.senderRole == "PARENT"
                val createdMillis = MadarChatTimeFormatter.parseIsoTimestampMillis(msg.createdAt) ?: 0L
                val formattedTime = if (createdMillis > 0L) {
                    MadarChatTimeFormatter.formatMessageTime(createdMillis)
                } else {
                    MadarDateTimeFormatter.formatChatTimestamp(msg.createdAt)
                }
                val cleanBody = if (!msg.attachmentPath.isNullOrBlank() &&
                    msg.body.trim() in ChatMessage.LEGACY_ATTACHMENT_PLACEHOLDERS
                ) {
                    ""
                } else {
                    msg.body
                }
                ChatMessage(
                    id = msg.messageId,
                    senderIsParent = fromFamily,
                    text = cleanBody,
                    timestampLabel = formattedTime,
                    attachmentName = msg.attachmentPath?.substringAfterLast('/'),
                    attachmentPath = msg.attachmentPath,
                    attachmentMimeType = msg.attachmentPath?.substringAfterLast('.')?.lowercase()?.let { extension ->
                        when (extension) {
                            "jpg", "jpeg" -> "image/jpeg"
                            "png" -> "image/png"
                            "webp" -> "image/webp"
                            "pdf" -> "application/pdf"
                            "m4a" -> "audio/mp4"
                            "mp4" -> "video/mp4"
                            "aac" -> "audio/aac"
                            "ogg" -> "audio/ogg"
                            "webm" -> "video/webm"
                            "mp3" -> "audio/mpeg"
                            "3gp" -> "audio/3gpp"
                            "amr" -> "audio/amr"
                            else -> null
                        }
                    },
                    deliveryStatusLabel = if (msg.readAt != null) "مقروءة" else "مرسلة",
                    senderRole = msg.senderRole.uppercase(),
                    reactions = reactionsByMessageId[msg.messageId].orEmpty(),
                    clientId = msg.clientRequestId,
                    createdAtMillis = createdMillis,
                )
            },
        )
    }
}
