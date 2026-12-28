package com.example.presentation.screens.teachers

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarAvatar
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
import com.example.core.components.MadarEditorialBand
import com.example.core.components.MadarEmptyState
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarSecondaryButton
import com.example.core.components.StudentBarcodeCard
import com.example.core.components.MadarSectionHeader
import com.example.core.components.MadarSectionStateFeedback
import com.example.core.components.MadarTopBar
import com.example.core.designsystem.MadarEditorialText
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.AttendanceStatus
import com.example.domain.model.PaymentStatus
import com.example.domain.model.ScreenUiState
import com.example.presentation.state.ParentDashboardUiState

@Composable
fun TeacherDetailsScreen(
    studentId: String,
    teacherId: String,
    uiState: ParentDashboardUiState,
    onBack: () -> Unit,
    onOpenMessagingThread: (Boolean) -> Unit,
    onRetry: () -> Unit = {},
) {
    BackHandler(onBack = onBack)

    val ext = MadarThemeTokens.colors
    val teacher = uiState.allTeachers.firstOrNull { it.id == teacherId && it.studentId == studentId }
    val studentName = (uiState.children as? ScreenUiState.Success)?.data
        ?.firstOrNull { it.id == studentId }?.fullName ?: "الطالب"

    // Strictly scoped to THIS teacherId and THIS studentId only!
    val attendance = (uiState.attendance as? ScreenUiState.Success)?.data.orEmpty()
        .filter { it.studentId == studentId && it.teacherId == teacherId }
    val homework = (uiState.homework as? ScreenUiState.Success)?.data.orEmpty()
        .filter { it.studentId == studentId && it.teacherId == teacherId }
    val exams = (uiState.exams as? ScreenUiState.Success)?.data.orEmpty()
        .filter { it.studentId == studentId && it.teacherId == teacherId }
    val evaluations = (uiState.evaluations as? ScreenUiState.Success)?.data.orEmpty()
        .filter { it.studentId == studentId && it.teacherId == teacherId }
    val announcements = (uiState.announcements as? ScreenUiState.Success)?.data.orEmpty()
        .filter { it.studentId == studentId && it.teacherId == teacherId }
    val payments = (uiState.payments as? ScreenUiState.Success)?.data.orEmpty()
        .filter { it.studentId == studentId && it.teacherId == teacherId }
    val thread = (uiState.messageThreads as? ScreenUiState.Success)?.data.orEmpty()
        .firstOrNull { it.studentId == studentId && it.teacherId == teacherId }
    var showMessagingConsent by remember(studentId, teacherId) { mutableStateOf(false) }
    var allowStudentParticipation by remember(studentId, teacherId, thread?.allowStudentParticipation) {
        mutableStateOf(thread?.allowStudentParticipation ?: false)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = teacher?.teacherName ?: "تفاصيل المدرس",
                subtitle = teacher?.let { "${it.subjectName} • $studentName" },
                showBack = true,
                onBackClick = onBack,
            )
        },
        modifier = Modifier.testTag("teacher_details_screen"),
    ) { padding ->
        if (teacher == null) {
            if (uiState.allTeachersState is ScreenUiState.Success) {
                MadarEmptyState(
                    title = "بيانات المدرس غير متوفرة",
                    description = "تعذر العثور على سجل هذا المدرس للطالب المحدد.",
                    actionLabel = "إعادة المحاولة",
                    onActionClick = onRetry,
                    modifier = Modifier.padding(padding),
                )
            } else {
                MadarScreenStateView(
                    state = uiState.allTeachersState,
                    onRetry = onRetry,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                ) {}
            }
            return@Scaffold
        }

        val accent = ext.teacherAccentAt(teacher.accentIndex)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Teacher Atelier Hero Header
            item(key = "teacher_header") {
                MadarCard(
                    accentStripColor = accent,
                    shape = MadarThemeTokens.shapes.asymmetricHero,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MadarAvatar(name = teacher.teacherName, accentIndex = teacher.accentIndex, size = 56.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${teacher.subjectName} • ${teacher.groupName}",
                                style = MaterialTheme.typography.labelLarge,
                                color = accent,
                            )
                            Text(
                                text = teacher.teacherName,
                                style = MaterialTheme.typography.titleLarge,
                                color = ext.navyHeading,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = teacher.bioNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = ext.hairline)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = accent)
                        Text("مواعيد الحصص: ${teacher.scheduleSummary}", style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = accent)
                        Text("المكان / المنصة: ${teacher.roomOrPlatformLabel}", style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(14.dp))
                    MadarSecondaryButton(
                        text = if (teacher.isMessagingEnabled) "مراسلة المعلم" else "فتح محادثة مع المعلم",
                        onClick = {
                            allowStudentParticipation = thread?.allowStudentParticipation ?: false
                            showMessagingConsent = true
                        },
                        leadingIcon = Icons.Rounded.ChatBubbleOutline,
                        tag = "teacher_open_messaging",
                    )
                }
            }

            item(key = "teacher_student_qr") {
                StudentBarcodeCard(
                    studentName = studentName,
                    teacherName = teacher.teacherName,
                    subjectName = teacher.subjectName,
                    studentCode = teacher.studentCode.orEmpty(),
                    modifier = Modifier.testTag("family_student_qr_card"),
                )
            }

            // Editorial Quick Snapshot Band
            item(key = "teacher_snapshot") {
                MadarEditorialBand {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround,
                    ) {
                        SnapshotStat("حصص مسجلة", attendance.size.toString())
                        SnapshotStat("واجبات", homework.size.toString())
                        SnapshotStat("اختبارات", exams.size.toString())
                    }
                }
            }

            // Teacher Evaluation
            item(key = "teacher_eval_section") {
                MadarSectionHeader(title = "تقييم المدرس للطالب ($studentName)", showRule = true)
            }
            if (evaluations.isEmpty()) {
                item(key = "eval_empty") {
                    MadarSectionStateFeedback(
                        state = uiState.evaluations,
                        emptyTitle = "لا يوجد تقييم منشور",
                        emptyDescription = "لا يوجد تقييم منشور من ${teacher.teacherName} حتى الآن.",
                        onRetry = onRetry,
                        loadingItemCount = 1,
                    )
                }
            } else {
                items(evaluations, key = { it.id }) { ev ->
                    MadarCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(ev.periodLabel, style = MaterialTheme.typography.titleSmall)
                            MadarBadge(text = ev.ratingLabel, tone = MadarBadgeTone.POSITIVE, showDot = true)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("نقاط القوة: ${ev.strengths}", style = MaterialTheme.typography.bodySmall)
                        Text("التوصيات: ${ev.recommendations}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Attendance scoped to this teacher
            item(key = "teacher_att_section") {
                MadarSectionHeader(title = "الحضور في حصص ${teacher.subjectName}", showRule = true)
            }
            if (attendance.isEmpty()) {
                item(key = "att_empty") {
                    MadarSectionStateFeedback(
                        state = uiState.attendance,
                        emptyTitle = "لا توجد سجلات حضور",
                        emptyDescription = "لا توجد حصص مسجلة في حضور ${teacher.subjectName} حتى الآن.",
                        onRetry = onRetry,
                        loadingItemCount = 1,
                    )
                }
            } else {
                items(attendance, key = { it.id }) { rec ->
                    val tone = when (rec.status) {
                        AttendanceStatus.PRESENT -> MadarBadgeTone.POSITIVE
                        AttendanceStatus.ABSENT -> MadarBadgeTone.DANGER
                        AttendanceStatus.LATE -> MadarBadgeTone.WARNING
                        AttendanceStatus.EXCUSED -> MadarBadgeTone.INFO
                    }
                    MadarCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("${rec.sessionTitle} (${com.example.core.util.MadarDateTimeFormatter.formatDate(rec.dateLabel)})", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            MadarBadge(text = rec.status.labelAr, tone = tone)
                        }
                        if (!rec.absenceReason.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text("السبب: ${rec.absenceReason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // Homework scoped to this teacher
            item(key = "teacher_hw_section") {
                MadarSectionHeader(title = "الواجبات لدى ${teacher.teacherName}", showRule = true)
            }
            if (homework.isEmpty()) {
                item(key = "hw_empty") {
                    MadarSectionStateFeedback(
                        state = uiState.homework,
                        emptyTitle = "لا توجد واجبات مسجلة",
                        emptyDescription = "لا توجد واجبات مسجلة لدى ${teacher.teacherName} حاليًا.",
                        onRetry = onRetry,
                        loadingItemCount = 1,
                    )
                }
            } else {
                items(homework, key = { it.id }) { task ->
                    MadarCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(task.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            MadarBadge(text = task.status.labelAr, tone = MadarBadgeTone.WARNING)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(task.shortDescription, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Exams & Results scoped to this teacher
            item(key = "teacher_exams_section") {
                MadarSectionHeader(title = "الاختبارات والنتائج", showRule = true)
            }
            if (exams.isEmpty()) {
                item(key = "exams_empty") {
                    MadarSectionStateFeedback(
                        state = uiState.exams,
                        emptyTitle = "لا توجد اختبارات مرصودة",
                        emptyDescription = "لا توجد اختبارات أو نتائج مسجلة لدى ${teacher.teacherName} حتى الآن.",
                        onRetry = onRetry,
                        loadingItemCount = 1,
                    )
                }
            } else {
                items(exams, key = { it.id }) { ex ->
                    MadarCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(ex.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            val badgeText = if (ex.score != null && ex.maxScore != null) "${ex.score.toInt()} / ${ex.maxScore.toInt()}" else ex.status.labelAr
                            MadarBadge(text = badgeText, tone = MadarBadgeTone.INFO)
                        }
                        if (!ex.teacherEvaluationNote.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(ex.teacherEvaluationNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // Announcements scoped to this teacher
            item(key = "teacher_ann_section") {
                MadarSectionHeader(title = "إعلانات ${teacher.teacherName}", showRule = true)
            }
            if (announcements.isEmpty()) {
                item(key = "ann_empty") {
                    MadarSectionStateFeedback(
                        state = uiState.announcements,
                        emptyTitle = "لا توجد إعلانات حالية",
                        emptyDescription = "لا توجد إعلانات حالية من ${teacher.teacherName}.",
                        onRetry = onRetry,
                        loadingItemCount = 1,
                    )
                }
            } else {
                items(announcements, key = { it.id }) { ann ->
                    MadarCard {
                        Text(ann.title, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(ann.content, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Payments scoped strictly to THIS teacher only!
            item(key = "teacher_payments_section") {
                MadarSectionHeader(
                    title = "المستحقات والمدفوعات (${teacher.teacherName} فقط)",
                    subtitle = "البيانات المالية معزولة تمامًا عن بقية المدرسين",
                    showRule = true,
                )
            }
            if (payments.isEmpty()) {
                item(key = "pay_empty") {
                    MadarSectionStateFeedback(
                        state = uiState.payments,
                        emptyTitle = "لا توجد مستحقات أو مدفوعات",
                        emptyDescription = "لا توجد مستحقات أو مدفوعات مسجلة لهذا المدرس.",
                        onRetry = onRetry,
                        loadingItemCount = 1,
                    )
                }
            } else {
                items(payments, key = { it.id }) { pay ->
                    val tone = when (pay.status) {
                        PaymentStatus.PAID -> MadarBadgeTone.POSITIVE
                        PaymentStatus.PARTIAL -> MadarBadgeTone.INFO
                        PaymentStatus.DUE -> MadarBadgeTone.WARNING
                        PaymentStatus.OVERDUE -> MadarBadgeTone.DANGER
                        PaymentStatus.PENDING_CONFIRMATION -> MadarBadgeTone.INFO
                    }
                    MadarCard(shape = MadarThemeTokens.shapes.ledgerContainer) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(pay.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            MadarBadge(text = pay.status.labelAr, tone = tone)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("قيمة الاشتراك: ${pay.amountSar.toInt()} ج.م • الاستحقاق: ${com.example.core.util.MadarDateTimeFormatter.formatDate(pay.dueDateLabel)}", style = MaterialTheme.typography.bodySmall)
                        Text(
                            "المدفوع: ${pay.paidAmountSar.toInt()} ج.م • المتبقي: ${pay.remainingAmountSar.toInt()} ج.م",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (pay.isBackendConfirmed && !pay.receiptNumber.isNullOrBlank()) {
                            Text("رقم الإيصال المؤكد: ${pay.receiptNumber}", style = MaterialTheme.typography.labelSmall, color = ext.onMintContainer)
                        }
                    }
                }
            }
        }
    }

    if (showMessagingConsent) {
        AlertDialog(
            onDismissRequest = {
                allowStudentParticipation = thread?.allowStudentParticipation ?: false
                showMessagingConsent = false
            },
            title = { Text("فتح محادثة مع ${teacher?.teacherName ?: "المدرس"}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "هذه قناة مشتركة بين ولي الأمر والمدرس المرتبط بالابن. عند تفعيل مشاركة الطالب، سيتمكن الطالب من قراءة الرسائل السابقة والجديدة وإرسال رسائل ومرفقات. لا توافق إلا إذا كنت ولي الأمر أو الوصي المخوّل، ويمكنك سحب الموافقة لاحقًا بإغلاق مشاركة الطالب.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("parent_student_chat_consent_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Checkbox(
                            checked = allowStudentParticipation,
                            onCheckedChange = { allowStudentParticipation = it },
                            modifier = Modifier.testTag("parent_student_chat_consent_checkbox"),
                        )
                        Text(
                            "أوافق بصفتي ولي الأمر/الوصي المخوّل على مشاركة ${studentName} في قراءة وإرسال الرسائل والمرفقات بهذه القناة.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showMessagingConsent = false
                        onOpenMessagingThread(allowStudentParticipation)
                    },
                    modifier = Modifier.testTag("parent_open_chat_confirm"),
                ) {
                    Text("فتح المحادثة")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        allowStudentParticipation = thread?.allowStudentParticipation ?: false
                        showMessagingConsent = false
                    },
                    modifier = Modifier.testTag("parent_open_chat_cancel"),
                ) {
                    Text("إلغاء")
                }
            },
        )
    }
}

@Composable
private fun SnapshotStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MadarEditorialText.kpiMediumNumber,
            color = MadarThemeTokens.colors.navyHeading,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
