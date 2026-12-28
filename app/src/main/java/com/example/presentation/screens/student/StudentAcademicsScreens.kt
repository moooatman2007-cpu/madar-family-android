package com.example.presentation.screens.student

import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarAttendanceDistributionBar
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
import com.example.core.components.MadarChipOption
import com.example.core.components.MadarEditorialBand
import com.example.core.components.MadarEmptyState
import com.example.core.components.MadarFilterChips
import com.example.core.components.MadarInfoDialog
import com.example.core.components.MadarOutlinedButton
import com.example.core.components.MadarProgressIndicator
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarSearchBar
import com.example.core.components.MadarSectionHeader
import com.example.core.components.MadarSubjectProgressChart
import com.example.core.components.MadarTopBar
import com.example.core.designsystem.MadarEditorialText
import com.example.core.designsystem.MadarSizes
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.AttendanceRecord
import com.example.domain.model.AttendanceStatus
import com.example.domain.model.ExamResult
import com.example.domain.model.ExamStatus
import com.example.domain.model.HomeworkStatus
import com.example.domain.model.HomeworkTask
import com.example.domain.model.MessageAttachment
import com.example.domain.model.OnlineAssessment
import com.example.domain.model.canSubmitAt
import com.example.domain.model.ScheduleSession
import com.example.domain.model.ScreenUiState
import com.example.presentation.state.StudentDashboardUiState
import com.example.presentation.screens.home.StudentAchievementCard

@Composable
fun StudentAttendanceScreen(
    uiState: StudentDashboardUiState,
    onSelectTeacherFilter: (String?) -> Unit,
    onSelectMonthFilter: (String?) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    com.example.presentation.screens.student.cosmic.StudentCosmicAttendanceScreen(
        uiState = uiState,
        onSelectTeacherFilter = onSelectTeacherFilter,
        onSelectMonthFilter = onSelectMonthFilter,
        onRetry = onRetry,
        onBack = onBack,
    )
    if (false) {
    val ext = MadarThemeTokens.colors
    val profile = (uiState.profile as? ScreenUiState.Success)?.data
    val teachers = (uiState.teachers as? ScreenUiState.Success)?.data.orEmpty()
    var selectedRecord by remember { mutableStateOf<AttendanceRecord?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "سجل حضوري",
                subtitle = profile?.fullName ?: "متابعة الحضور والغياب",
                showBack = true,
                onBackClick = onBack,
            )
        },
        modifier = Modifier.testTag("student_attendance_screen"),
    ) { padding ->
        MadarScreenStateView(
            state = uiState.attendance,
            onRetry = onRetry,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) { records ->
            val filtered = records.filter { rec ->
                val teacherOk = uiState.attendanceTeacherFilterId == null || rec.teacherId == uiState.attendanceTeacherFilterId
                val monthOk = uiState.attendanceMonthFilter == null || rec.monthKey == uiState.attendanceMonthFilter
                teacherOk && monthOk
            }

            val presentCount = filtered.count { it.status == AttendanceStatus.PRESENT }
            val lateCount = filtered.count { it.status == AttendanceStatus.LATE }
            val excusedCount = filtered.count { it.status == AttendanceStatus.EXCUSED }
            val absentCount = filtered.count { it.status == AttendanceStatus.ABSENT }
            val pct = if (filtered.isNotEmpty()) ((presentCount + lateCount) * 100) / filtered.size else 0

            val teacherOptions = buildList {
                add(MadarChipOption<String?>(null, "كل المدرسين"))
                teachers.forEach { t ->
                    val accent = ext.teacherAccentAt(t.accentIndex)
                    add(MadarChipOption(t.id, "${t.subjectName} (${t.teacherName})", accentColor = accent))
                }
            }
            val monthOptions = listOf(
                MadarChipOption<String?>(null, "كل الشهور"),
                MadarChipOption("2026-12", "ديسمبر 2026"),
                MadarChipOption("2026-11", "نوفمبر 2026"),
            )

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "st_att_summary") {
                    MadarEditorialBand(shape = MadarThemeTokens.shapes.asymmetricHero) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "نسبة انتظامك في الحصص",
                                    style = MadarEditorialText.editorialIndex,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "ملخص حضورك (${filtered.size} حصص)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ext.navyHeading,
                                )
                            }
                            Text(
                                text = if (filtered.isNotEmpty()) "$pct%" else "--",
                                style = MadarEditorialText.kpiHeroNumber,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        HorizontalDivider(color = ext.hairline)
                        Spacer(Modifier.height(14.dp))
                        MadarAttendanceDistributionBar(
                            present = presentCount,
                            late = lateCount,
                            excused = excusedCount,
                            absent = absentCount,
                        )
                    }
                }
                item(key = "st_att_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MadarFilterChips(
                            options = teacherOptions,
                            selected = uiState.attendanceTeacherFilterId,
                            onSelect = onSelectTeacherFilter,
                            tagPrefix = "st_att_teacher",
                        )
                        MadarFilterChips(
                            options = monthOptions,
                            selected = uiState.attendanceMonthFilter,
                            onSelect = onSelectMonthFilter,
                            tagPrefix = "st_att_month",
                        )
                    }
                }
                if (filtered.isEmpty()) {
                    item(key = "st_att_empty") {
                        MadarEmptyState(
                            title = "لا توجد سجلات حضور مطابقة",
                            description = "جرّب تغيير المدرس أو الشهر لعرض السجل.",
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { rec ->
                        val accent = ext.teacherAccentAt(rec.accentIndex)
                        val tone = when (rec.status) {
                            AttendanceStatus.PRESENT -> MadarBadgeTone.POSITIVE
                            AttendanceStatus.ABSENT -> MadarBadgeTone.DANGER
                            AttendanceStatus.LATE -> MadarBadgeTone.WARNING
                            AttendanceStatus.EXCUSED -> MadarBadgeTone.INFO
                        }
                        MadarCard(
                            onClick = { selectedRecord = rec },
                            accentStripColor = accent,
                            modifier = Modifier.testTag("student_att_card_${rec.id}"),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(rec.sessionTitle, style = MaterialTheme.typography.titleSmall, color = ext.navyHeading, modifier = Modifier.weight(1f))
                                MadarBadge(text = rec.status.labelAr, tone = tone, showDot = true)
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("${rec.subjectName} • ${rec.teacherName}", style = MaterialTheme.typography.labelMedium, color = accent)
                                Text(com.example.core.util.MadarDateTimeFormatter.formatDate(rec.dateLabel), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    selectedRecord?.let { rec ->
        MadarInfoDialog(
            title = "تفاصيل الحصة",
            message = buildString {
                appendLine("الحصة: ${rec.sessionTitle}")
                appendLine("المادة: ${rec.subjectName}")
                appendLine("المعلم: ${rec.teacherName}")
                appendLine("التاريخ: ${com.example.core.util.MadarDateTimeFormatter.formatDate(rec.dateLabel)}")
                appendLine("الحالة: ${rec.status.labelAr}")
                if (!rec.absenceReason.isNullOrBlank()) appendLine("السبب: ${rec.absenceReason}")
                if (!rec.notes.isNullOrBlank()) appendLine("ملاحظات: ${rec.notes}")
            }.trim(),
            onDismiss = { selectedRecord = null },
        )
    }
    }
}

@Composable
fun StudentHomeworkScreen(
    uiState: StudentDashboardUiState,
    onSelectCategory: (HomeworkStatus) -> Unit,
    onSelectTeacherFilter: (String?) -> Unit,
    onSearchChange: (String) -> Unit,
    onAttemptSubmitHomework: (HomeworkTask, MessageAttachment) -> Unit,
    onDismissSubmissionNotice: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    com.example.presentation.screens.student.cosmic.StudentCosmicHomeworkScreen(
        uiState = uiState,
        onSelectCategory = onSelectCategory,
        onSelectTeacherFilter = onSelectTeacherFilter,
        onSearchChange = onSearchChange,
        onAttemptSubmitHomework = onAttemptSubmitHomework,
        onDismissSubmissionNotice = onDismissSubmissionNotice,
        onRetry = onRetry,
        onBack = onBack,
    )
    if (false) {
    val ext = MadarThemeTokens.colors
    var selectedTask by remember { mutableStateOf<HomeworkTask?>(null) }
    var selectedSubmissionTask by remember { mutableStateOf<HomeworkTask?>(null) }
    var localSubmissionNotice by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val task = selectedSubmissionTask
        selectedSubmissionTask = null
        if (uri != null && task != null) {
            runCatching {
                val resolver = context.contentResolver
                val mimeType = resolver.getType(uri).orEmpty()
                require(mimeType in MessageAttachment.ALLOWED_MIME_TYPES) {
                    "نوع الملف غير مدعوم. اختر PDF أو صورة JPG أو PNG أو WEBP."
                }
                val fileName = resolver.query(
                    uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                } ?: "homework-submission"
                val bytes = resolver.openInputStream(uri)?.use { input ->
                    val output = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(8_192)
                    var total = 0
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        require(total <= MessageAttachment.MAX_BYTES) {
                            "حجم الملف أكبر من 5 ميجابايت."
                        }
                        output.write(buffer, 0, read)
                    }
                    output.toByteArray()
                } ?: error("تعذر قراءة الملف المحدد.")
                require(bytes.isNotEmpty()) { "الملف المحدد فارغ." }
                MessageAttachment(fileName, mimeType, bytes.size, bytes)
            }.onSuccess { attachment ->
                localSubmissionNotice = null
                onAttemptSubmitHomework(task, attachment)
            }.onFailure { error ->
                localSubmissionNotice = error.message ?: "تعذر تجهيز الملف المختار."
            }
        }
    }
    val teachers = (uiState.teachers as? ScreenUiState.Success)?.data.orEmpty()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "واجباتي",
                subtitle = "واجباتك من جميع المدرسين المرتبطين بك",
                showBack = true,
                onBackClick = onBack,
            )
        },
        modifier = Modifier.testTag("student_homework_screen"),
    ) { padding ->
        MadarScreenStateView(
            state = uiState.homework,
            onRetry = onRetry,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding(),
        ) { tasks ->
            val pendingCount = tasks.count { it.status != HomeworkStatus.COMPLETED }
            val completedCount = tasks.count { it.status == HomeworkStatus.COMPLETED }
            val submissionRows = (uiState.homeworkSubmissions as? ScreenUiState.Success)?.data.orEmpty()

            val categoryOptions = HomeworkStatus.entries.map { status ->
                val count = if (status == HomeworkStatus.ALL) tasks.size else tasks.count { it.status == status }
                MadarChipOption(status, status.labelAr, badgeCount = count)
            }
            val teacherOptions = buildList {
                add(MadarChipOption<String?>(null, "كل المدرسين"))
                teachers.forEach { add(MadarChipOption(it.id, "${it.subjectName} • ${it.teacherName}")) }
            }
            val filtered = tasks.filter { task ->
                val catOk = uiState.homeworkCategory == HomeworkStatus.ALL || task.status == uiState.homeworkCategory
                val teacherOk = uiState.homeworkTeacherFilterId == null || task.teacherId == uiState.homeworkTeacherFilterId
                val queryOk = uiState.homeworkSearch.isBlank() ||
                    task.title.contains(uiState.homeworkSearch, ignoreCase = true) ||
                    task.subjectName.contains(uiState.homeworkSearch, ignoreCase = true) ||
                    task.teacherName.contains(uiState.homeworkSearch, ignoreCase = true)
                catOk && teacherOk && queryOk
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("student_homework_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "st_hw_spotlight") {
                    MadarEditorialBand(
                        containerColor = if (pendingCount > 0) ext.citrusContainer else ext.mintContainer,
                        shape = MadarThemeTokens.shapes.asymmetricHero,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "حالة مهامك الدراسية",
                                    style = MadarEditorialText.editorialIndex,
                                    color = if (pendingCount > 0) ext.onCitrusContainer else ext.onMintContainer,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (pendingCount > 0) "$pendingCount واجبات بانتظار الإنجاز" else "أتممت جميع واجباتك الحالية",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ext.navyHeading,
                                )
                                Text(
                                    text = "تم إنجاز $completedCount من أصل ${tasks.size} مهام",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = "$pendingCount",
                                style = MadarEditorialText.kpiHeroNumber,
                                color = if (pendingCount > 0) ext.onCitrusContainer else ext.onMintContainer,
                            )
                        }
                    }
                }
                item(key = "st_hw_search") {
                    MadarSearchBar(
                        query = uiState.homeworkSearch,
                        onQueryChange = onSearchChange,
                        placeholder = "ابحث في واجباتك...",
                        tag = "student_homework_search",
                    )
                }
                item(key = "st_hw_categories") {
                    MadarFilterChips(
                        options = categoryOptions,
                        selected = uiState.homeworkCategory,
                        onSelect = onSelectCategory,
                        tagPrefix = "st_hw_cat",
                    )
                }
                item(key = "st_hw_teachers") {
                    MadarFilterChips(
                        options = teacherOptions,
                        selected = uiState.homeworkTeacherFilterId,
                        onSelect = onSelectTeacherFilter,
                        tagPrefix = "st_hw_teacher",
                    )
                }

                if (filtered.isEmpty()) {
                    item(key = "st_hw_empty") {
                        MadarEmptyState(
                            title = "لا توجد واجبات مطابقة",
                            description = "لم نجد واجبات ضمن الفلتر المحدد.",
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { task ->
                        val accent = ext.teacherAccentAt(task.accentIndex)
                        val submission = submissionRows
                            .filter { it.homeworkId == task.id }
                            .maxByOrNull { it.submittedAt }
                        val tone = when (task.status) {
                            HomeworkStatus.TODAY -> MadarBadgeTone.WARNING
                            HomeworkStatus.UPCOMING -> MadarBadgeTone.INFO
                            HomeworkStatus.COMPLETED -> MadarBadgeTone.POSITIVE
                            HomeworkStatus.OVERDUE -> MadarBadgeTone.DANGER
                            HomeworkStatus.ALL -> MadarBadgeTone.NEUTRAL
                        }
                        MadarCard(
                            onClick = { selectedTask = task },
                            accentStripColor = accent,
                            modifier = Modifier.testTag("student_homework_card_${task.id}"),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MadarBadge(text = task.status.labelAr, tone = tone, showDot = true)
                                Text(com.example.core.util.MadarDateTimeFormatter.formatDate(task.dueDateLabel), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(task.title, style = MaterialTheme.typography.titleMedium, color = ext.navyHeading)
                            Spacer(Modifier.height(4.dp))
                            Text("${task.subjectName} • ${task.teacherName}", style = MaterialTheme.typography.labelLarge, color = accent)
                            Spacer(Modifier.height(4.dp))
                            Text(task.shortDescription, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (submission != null) {
                                Spacer(Modifier.height(10.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("student_homework_review_${task.id}"),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Text(
                                            text = when (submission.status.uppercase()) {
                                                "REVIEWED" -> "تم تصحيح الواجب"
                                                "RETURNED" -> "الواجب يحتاج مراجعة أخرى"
                                                else -> "تم التسليم • بانتظار تصحيح المدرس"
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                        Text(
                                            text = submission.fileName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                        if (submission.score != null && submission.maxScore != null) {
                                            Text(
                                                text = "الدرجة: ${submission.score} من ${submission.maxScore}",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            )
                                        }
                                        if (!submission.feedback.isNullOrBlank()) {
                                            Text(
                                                text = "ملاحظة المدرس: ${submission.feedback}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            )
                                        }
                                        if (submission.status.equals("RETURNED", ignoreCase = true)) {
                                            Text(
                                                "راجع ملاحظات المدرس ثم أعد تسليم الواجب.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            )
                                        }
                                    }
                                }
                            }
                            if (task.attachments.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    color = ext.linenSurface,
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(Icons.Rounded.AttachFile, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(15.dp))
                                        Text("${task.attachments.size} مرفقات", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                    }
                                }
                            }
                            if (task.status != HomeworkStatus.COMPLETED) {
                                Spacer(Modifier.height(10.dp))
                                MadarOutlinedButton(
                                    text = if (uiState.isSubmittingHomework) "جارٍ التسليم..." else "تسليم الواجب",
                                    onClick = {
                                        if (!uiState.isSubmittingHomework) {
                                            selectedSubmissionTask = task
                                            documentPicker.launch(
                                                arrayOf("application/pdf", "image/jpeg", "image/png", "image/webp"),
                                            )
                                        }
                                    },
                                    leadingIcon = Icons.Rounded.UploadFile,
                                    tag = "student_submit_hw_${task.id}",
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selectedTask?.let { task ->
        MadarInfoDialog(
            title = task.title,
            message = buildString {
                appendLine("المادة والمعلم: ${task.subjectName} • ${task.teacherName}")
                appendLine("تاريخ الإضافة: ${com.example.core.util.MadarDateTimeFormatter.formatDate(task.createdAtLabel)}")
                appendLine("موعد التسليم: ${com.example.core.util.MadarDateTimeFormatter.formatDate(task.dueDateLabel)}")
                appendLine("الحالة: ${task.status.labelAr}")
                appendLine()
                appendLine("التعليمات:")
                appendLine(task.instructions)
                if (task.attachments.isNotEmpty()) {
                    appendLine()
                    appendLine("المرفقات: ${task.attachments.joinToString("، ")}")
                }
            }.trim(),
            onDismiss = { selectedTask = null },
        )
    }

    (localSubmissionNotice ?: uiState.submissionBlockedNotice)?.let { notice ->
        MadarInfoDialog(
            title = "تسليم الواجب الإلكتروني",
            message = notice,
            onDismiss = {
                localSubmissionNotice = null
                onDismissSubmissionNotice()
            },
        )
    }
    }
}

@Composable
fun StudentExamsScreen(
    uiState: StudentDashboardUiState,
    onSubmitOnlineAssessment: (OnlineAssessment, List<MessageAttachment>) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onOpenOnlineExams: () -> Unit = {},
) {
    BackHandler(onBack = onBack)

    com.example.presentation.screens.student.cosmic.StudentCosmicExamsScreen(
        uiState = uiState,
        onRetry = onRetry,
        onBack = onBack,
        onOpenOnlineExams = onOpenOnlineExams,
    )
    if (false) {
    val ext = MadarThemeTokens.colors
    val profile = (uiState.profile as? ScreenUiState.Success)?.data
    var selectedExam by remember { mutableStateOf<ExamResult?>(null) }
    var selectedOnlineAssessment by remember { mutableStateOf<OnlineAssessment?>(null) }
    val context = LocalContext.current
    val onlineExamPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        val assessment = selectedOnlineAssessment
        selectedOnlineAssessment = null
        if (uris.isNotEmpty() && assessment != null) {
            runCatching {
                require(uris.size <= 20) { "الحد الأقصى 20 صفحة/ملفًا في التسليم الواحد." }
                val resolver = context.contentResolver
                var totalBytes = 0L
                val attachments = uris.mapIndexed { index, uri ->
                    val mimeType = resolver.getType(uri)?.lowercase().orEmpty()
                    require(mimeType in MessageAttachment.HOMEWORK_ALLOWED_MIME_TYPES) {
                        "الملف رقم ${index + 1}: اختر PDF أو صورة JPG أو PNG أو WEBP."
                    }
                    val fileName = resolver.query(
                        uri,
                        arrayOf(OpenableColumns.DISPLAY_NAME),
                        null,
                        null,
                        null,
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    } ?: "exam-answer-${index + 1}"
                    val bytes = resolver.openInputStream(uri)?.use { input ->
                        val output = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(16_384)
                        var currentBytes = 0
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            currentBytes += read
                            require(currentBytes <= MessageAttachment.MAX_BYTES) {
                                "الملف رقم ${index + 1} أكبر من 25 ميجابايت."
                            }
                            totalBytes += read
                            require(totalBytes <= 50L * 1024 * 1024) {
                                "إجمالي حجم الملفات لا يتجاوز 50 ميجابايت."
                            }
                            output.write(buffer, 0, read)
                        }
                        output.toByteArray()
                    } ?: error("تعذر قراءة الملف رقم ${index + 1}.")
                    require(bytes.isNotEmpty()) { "الملف رقم ${index + 1} فارغ." }
                    MessageAttachment(fileName, mimeType, bytes.size, bytes)
                }
                attachments
            }.onSuccess { attachments ->
                onSubmitOnlineAssessment(assessment, attachments)
            }.onFailure { error ->
                android.widget.Toast.makeText(
                    context,
                    error.message ?: "تعذر تجهيز ملفات الإجابة.",
                    android.widget.Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "اختباراتي ونتائجي",
                subtitle = profile?.fullName ?: "الاختبارات والتقييمات",
                showBack = true,
                onBackClick = onBack,
            )
        },
        modifier = Modifier.testTag("student_exams_screen"),
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            val availableOnlineCount = uiState.availableOnlineExamsCount
            val totalOnlineCount = (uiState.onlineAssessments as? ScreenUiState.Success)?.data?.size ?: 0
            Surface(
                onClick = onOpenOnlineExams,
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.hairlineStrong),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("student_exams_open_online_card"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Quiz,
                            contentDescription = "امتحانات أونلاين",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "امتحانات أونلاين",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = ext.navyHeading,
                        )
                        Text(
                            text = when {
                                availableOnlineCount > 0 -> "$availableOnlineCount امتحان متاح الآن في شاشة مستقلة"
                                totalOnlineCount > 0 -> "$totalOnlineCount امتحانات مسجلة • استعرض التفاصيل والمحاولات"
                                else -> "افتح صفحة الامتحانات الرقمية ووضع التركيز"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    MadarBadge(
                        text = if (availableOnlineCount > 0) "$availableOnlineCount متاح" else "فتح",
                        tone = if (availableOnlineCount > 0) MadarBadgeTone.NAVY else MadarBadgeTone.NEUTRAL,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Box(modifier = Modifier.weight(1f)) {
                MadarScreenStateView(
                    state = uiState.exams,
                    onRetry = onRetry,
                    modifier = Modifier.fillMaxSize(),
                ) { exams ->
                    val upcoming = exams.filter { it.status == ExamStatus.UPCOMING }
                    val graded = exams.filter { it.status == ExamStatus.GRADED }
                    val seriesList = (uiState.progressSeries as? ScreenUiState.Success)?.data.orEmpty()
                    val evaluations = (uiState.evaluations as? ScreenUiState.Success)?.data.orEmpty()

                    LazyColumn(
                        modifier = Modifier.testTag("student_exam_results_list"),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        item(key = "st_ex_banner") {
                            MadarEditorialBand(shape = MadarThemeTokens.shapes.asymmetricHero) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "نتائجك ومواعيد اختباراتك",
                                            style = MadarEditorialText.editorialIndex,
                                            color = MaterialTheme.colorScheme.secondary,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "${graded.size} نتائج مرصودة • ${upcoming.size} اختبارات قادمة",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = ext.navyHeading,
                                        )
                                    }
                                    MadarBadge(text = "${exams.size} إجمالًا", tone = MadarBadgeTone.NAVY)
                                }
                            }
                        }
                        item(key = "st_ex_upcoming_hdr") {
                            MadarSectionHeader(title = "الاختبارات القادمة (${upcoming.size})", showRule = true)
                        }
                        if (upcoming.isEmpty()) {
                            item {
                                MadarEditorialBand {
                                    Text("لا توجد اختبارات قادمة مجدولة حاليًا.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        } else {
                            items(upcoming, key = { it.id }) { exam ->
                                StudentExamCard(exam = exam, onClick = { selectedExam = exam })
                            }
                        }

                        item(key = "st_ex_graded_hdr") {
                            MadarSectionHeader(title = "نتائجي المرصودة (${graded.size})", showRule = true)
                        }
                        if (graded.isEmpty()) {
                            item {
                                MadarEditorialBand {
                                    Text("لم تُرصد درجات سابقة بعد.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        } else {
                            items(graded, key = { it.id }) { exam ->
                                StudentExamCard(exam = exam, onClick = { selectedExam = exam })
                            }
                        }

                        if (seriesList.isNotEmpty()) {
                            item(key = "st_ex_charts_hdr") {
                                MadarSectionHeader(
                                    title = "تطور أدائك في كل مادة",
                                    subtitle = "اضغط على أي نقطة لقراءة درجتها — رسم مستقل لكل مادة",
                                    showRule = true,
                                )
                            }
                            items(seriesList, key = { it.teacherId }) { series ->
                                MadarSubjectProgressChart(series = series)
                            }
                        }

                        if (evaluations.isNotEmpty()) {
                            item(key = "st_ex_eval_hdr") {
                                MadarSectionHeader(title = "ملاحظات وتقييمات معلميك", showRule = true)
                            }
                            items(evaluations, key = { it.id }) { evaluation ->
                                MadarCard(accentStripColor = MaterialTheme.colorScheme.secondary) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("${evaluation.subjectName} • ${evaluation.teacherName}", style = MaterialTheme.typography.titleSmall, color = ext.navyHeading)
                                        MadarBadge(text = evaluation.ratingLabel, tone = MadarBadgeTone.POSITIVE, showDot = true)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(evaluation.strengths, style = MaterialTheme.typography.bodySmall)
                                    Text("التوصية: ${evaluation.recommendations}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedExam?.let { exam ->
        MadarInfoDialog(
            title = "تفاصيل الاختبار",
            message = buildString {
                appendLine("الاختبار: ${exam.title}")
                appendLine("المادة والمعلم: ${exam.subjectName} • ${exam.teacherName}")
                appendLine("التاريخ: ${com.example.core.util.MadarDateTimeFormatter.formatDate(exam.dateLabel)}")
                if (exam.score != null && exam.maxScore != null) {
                    appendLine("الدرجة: ${exam.score.toInt()} من ${exam.maxScore.toInt()}")
                } else {
                    appendLine("الحالة: ${exam.status.labelAr}")
                }
                if (!exam.teacherEvaluationNote.isNullOrBlank()) appendLine("ملاحظة المعلم: ${exam.teacherEvaluationNote}")
                if (!exam.detailsNote.isNullOrBlank()) appendLine("تفاصيل: ${exam.detailsNote}")
            }.trim(),
            onDismiss = { selectedExam = null },
        )
    }
    }
}

@Composable
private fun OnlineAssessmentsPanel(
    state: ScreenUiState<List<OnlineAssessment>>,
    isSubmitting: Boolean,
    notice: String?,
    onChooseFile: (OnlineAssessment) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("امتحانات أونلاين", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("ارفع إجابتك بخط يدك في صورة أو PDF", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(onClick = onRetry) { Text("تحديث") }
        }
        if (!notice.isNullOrBlank()) {
            Text(
                text = notice,
                style = MaterialTheme.typography.bodySmall,
                color = if (notice.startsWith("تم إرسال")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (isSubmitting) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text("جارٍ إرسال إجابتك...", style = MaterialTheme.typography.bodySmall)
            }
        }
        when (state) {
            is ScreenUiState.Success -> {
                if (state.data.isEmpty()) {
                    Text("لا توجد امتحانات منشورة حاليًا.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 130.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(state.data, key = { it.targetId }) { exam ->
                            MadarCard(accentStripColor = MaterialTheme.colorScheme.secondary) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(exam.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("${exam.subject} • الدرجة ${exam.maxScore}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    MadarBadge(
                                        text = when {
                                            exam.lastAttemptStatus == "APPROVED" -> "تم التصحيح"
                                            exam.lastAttemptStatus == "VOID" && exam.attemptsCount == 0 -> "أعيدت المحاولة للطالب"
                                            exam.attemptsCount >= exam.maxAttempts -> "اكتملت المحاولات"
                                            exam.retakesAllowed && exam.attemptsCount > 0 &&
                                                exam.lastAttemptStatus in setOf("APPROVED", "VOID") -> "إعادة متاحة"
                                            exam.lastSubmittedAt != null -> "تم التسليم"
                                            else -> "متاح"
                                        },
                                        tone = when {
                                            exam.lastAttemptStatus == "APPROVED" || exam.lastSubmittedAt != null -> MadarBadgeTone.POSITIVE
                                            exam.lastAttemptStatus == "VOID" -> MadarBadgeTone.WARNING
                                            else -> MadarBadgeTone.WARNING
                                        },
                                    )
                                }
                                exam.questions.forEach { question ->
                                    Spacer(Modifier.height(6.dp))
                                    Text("س${question.questionNumber}: ${question.prompt}", style = MaterialTheme.typography.bodySmall)
                                }
                                if (exam.lastAttemptStatus == "APPROVED" && exam.lastScore != null) {
                                    Text("درجتك: ${exam.lastScore} من ${exam.maxScore}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                } else if (exam.lastAttemptStatus == "VOID") {
                                    Text("ألغى المدرس المحاولة السابقة؛ ${if (exam.attemptsCount < exam.maxAttempts) "يمكنك إعادة التسليم وفق الموعد المتاح." else "لا توجد محاولات متبقية."}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else if (exam.lastAttemptStatus == "RECORDED") {
                                    Text("إجابتك وصلت، والدرجة تنتظر مراجعة واعتماد المدرس.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                val nowMillis = System.currentTimeMillis()
                                val canSubmit = exam.canSubmitAt(nowMillis)
                                val startsAtMillis = com.example.core.util.MadarDateTimeFormatter.parseInstantEpochMillis(exam.startsAt)
                                    ?: Long.MAX_VALUE
                                val endsAtMillis = com.example.core.util.MadarDateTimeFormatter.parseInstantEpochMillis(exam.endsAt)
                                val retakeStartsAtMillis = com.example.core.util.MadarDateTimeFormatter.parseInstantEpochMillis(exam.retakeStartsAt)
                                    ?: startsAtMillis
                                val retakeEndsAtMillis = com.example.core.util.MadarDateTimeFormatter.parseInstantEpochMillis(exam.retakeEndsAt)
                                    ?: endsAtMillis
                                if (!canSubmit && exam.attemptsCount == 0 && nowMillis < startsAtMillis) {
                                    Text("لم يبدأ وقت الامتحان بعد.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else if (!canSubmit && exam.attemptsCount == 0 && endsAtMillis != null && nowMillis > endsAtMillis) {
                                    Text("انتهى وقت الامتحان.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                } else if (!canSubmit && exam.attemptsCount > 0 && exam.retakesAllowed &&
                                    retakeStartsAtMillis != null && nowMillis < retakeStartsAtMillis) {
                                    Text("موعد إعادة المحاولة لم يبدأ بعد.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else if (!canSubmit && exam.attemptsCount > 0 && exam.retakesAllowed &&
                                    retakeEndsAtMillis != null && nowMillis > retakeEndsAtMillis) {
                                    Text("انتهت نافذة إعادة المحاولة.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                }
                                if (canSubmit) {
                                    Button(
                                        onClick = { onChooseFile(exam) },
                                        enabled = !isSubmitting,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Icon(Icons.Rounded.UploadFile, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("رفع الإجابة")
                                    }
                                }
                            }
                        }
                    }
                }
            }
            is ScreenUiState.Loading -> Text("جارٍ تحميل الامتحانات الإلكترونية...", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            is ScreenUiState.Error -> Text(state.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            is ScreenUiState.DataUnavailable -> Text(state.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            is ScreenUiState.NoInternet -> Text("الامتحانات الإلكترونية تحتاج اتصالًا بالإنترنت.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            is ScreenUiState.NoPermission -> Text(state.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            is ScreenUiState.Empty -> Text(state.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StudentExamCard(
    exam: ExamResult,
    onClick: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    val accent = ext.teacherAccentAt(exam.accentIndex)
    MadarCard(
        onClick = onClick,
        accentStripColor = accent,
        modifier = Modifier.testTag("student_exam_card_${exam.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(exam.title, style = MaterialTheme.typography.titleSmall, color = ext.navyHeading, modifier = Modifier.weight(1f))
            val badgeLabel = if (exam.score != null && exam.maxScore != null) "${exam.score.toInt()} / ${exam.maxScore.toInt()}" else exam.status.labelAr
            MadarBadge(
                text = badgeLabel,
                tone = if (exam.status == ExamStatus.GRADED) MadarBadgeTone.POSITIVE else MadarBadgeTone.WARNING,
                showDot = true,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text("${exam.subjectName} • ${exam.teacherName} • ${exam.dateLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val studentWeekDays = listOf(
    0 to "الأحد",
    1 to "الإثنين",
    2 to "الثلاثاء",
    3 to "الأربعاء",
    4 to "الخميس",
)

@Composable
fun StudentScheduleScreen(
    uiState: StudentDashboardUiState,
    onSetWeeklyMode: (Boolean) -> Unit,
    onSelectDay: (Int) -> Unit,
    onSelectTeacherFilter: (String?) -> Unit,
    onOpenTeacherDetails: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenPlanner: () -> Unit = {},
) {
    com.example.presentation.screens.student.cosmic.StudentCosmicScheduleScreen(
        uiState = uiState,
        onSetWeeklyMode = onSetWeeklyMode,
        onSelectDay = onSelectDay,
        onSelectTeacherFilter = onSelectTeacherFilter,
        onOpenTeacherDetails = onOpenTeacherDetails,
        onRetry = onRetry,
        modifier = modifier,
        onOpenPlanner = onOpenPlanner,
    )
    if (false) {
    val ext = MadarThemeTokens.colors
    val teachers = (uiState.teachers as? ScreenUiState.Success)?.data.orEmpty()

    Scaffold(
        modifier = modifier.testTag("student_schedule_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "جدولي الدراسي",
                subtitle = "حصصك الأسبوعية مع كل مدرس",
            )
        },
    ) { padding ->
        MadarScreenStateView(
            state = uiState.weeklySchedule,
            onRetry = onRetry,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) { sessions ->
            val filtered = sessions.filter { s ->
                val teacherOk = uiState.scheduleTeacherFilterId == null || s.teacherId == uiState.scheduleTeacherFilterId
                val dayOk = uiState.scheduleWeeklyMode || s.dayOfWeekIndex == uiState.scheduleDayIndex
                teacherOk && dayOk
            }
            val teacherOptions = buildList {
                add(MadarChipOption<String?>(null, "كل المدرسين"))
                teachers.forEach { t ->
                    val accent = ext.teacherAccentAt(t.accentIndex)
                    add(MadarChipOption(t.id, "${t.subjectName} • ${t.teacherName}", accentColor = accent))
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "st_sch_overview") {
                    Surface(
                        modifier = Modifier.fillMaxWidth().testTag("student_schedule_overview"),
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "خريطة أسبوعك",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                                )
                                Text(
                                    "${sessions.size} حصة مجدولة",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    "${teachers.size} مدرس مرتبط بجدولك",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.primary,
                            ) {
                                Icon(
                                    Icons.Rounded.EventNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(13.dp).size(28.dp),
                                )
                            }
                        }
                    }
                }
                item(key = "st_sch_personal_planner") {
                    Surface(
                        onClick = onOpenPlanner,
                        modifier = Modifier.fillMaxWidth().testTag("student_schedule_open_planner"),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                Icons.Rounded.EventNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(28.dp),
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("جدولي الشخصي", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "مهامي وملاحظاتي وتذكيراتي في مساحة واحدة",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                            Text("فتح", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
                item(key = "st_sch_mode") {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = uiState.scheduleWeeklyMode,
                            onClick = { onSetWeeklyMode(true) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = MaterialTheme.colorScheme.secondary,
                                activeContentColor = MaterialTheme.colorScheme.onSecondary,
                            ),
                            modifier = Modifier.testTag("student_schedule_weekly"),
                        ) {
                            Text(
                                text = "عرض أسبوعي",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        SegmentedButton(
                            selected = !uiState.scheduleWeeklyMode,
                            onClick = { onSetWeeklyMode(false) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = MaterialTheme.colorScheme.secondary,
                                activeContentColor = MaterialTheme.colorScheme.onSecondary,
                            ),
                            modifier = Modifier.testTag("student_schedule_daily"),
                        ) {
                            Text(
                                text = "عرض يومي",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (!uiState.scheduleWeeklyMode) {
                    item(key = "st_sch_days") {
                        MadarFilterChips(
                            options = studentWeekDays.map { MadarChipOption(it.first, it.second) },
                            selected = uiState.scheduleDayIndex,
                            onSelect = onSelectDay,
                            tagPrefix = "st_sch_day",
                        )
                    }
                }
                item(key = "st_sch_teacher_filter") {
                    MadarFilterChips(
                        options = teacherOptions,
                        selected = uiState.scheduleTeacherFilterId,
                        onSelect = onSelectTeacherFilter,
                        tagPrefix = "st_sch_teacher",
                    )
                }

                if (filtered.isEmpty()) {
                    item(key = "st_sch_empty") {
                        MadarEmptyState(
                            title = "لا توجد حصص مجدولة",
                            description = "لا توجد حصص في اليوم أو المادة المحددة.",
                        )
                    }
                } else {
                    val grouped = filtered.groupBy { it.dayOfWeekIndex to it.dayLabel }
                    grouped.toSortedMap(compareBy { it.first }).forEach { (dayPair, daySessions) ->
                        item(key = "st_day_hdr_${dayPair.first}") {
                            MadarSectionHeader(
                                title = dayPair.second,
                                overline = "${daySessions.size} حصص مجدولة",
                                showRule = true,
                            )
                        }
                        items(daySessions, key = { it.id }) { session ->
                            StudentScheduleCard(
                                session = session,
                                onClick = { onOpenTeacherDetails(session.teacherId) },
                            )
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun StudentScheduleCard(
    session: ScheduleSession,
    onClick: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    val accent = ext.teacherAccentAt(session.accentIndex)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier
                .widthIn(
                    min = MadarSizes.scheduleTimeColumnMinWidth,
                    max = MadarSizes.scheduleTimeColumnMaxWidth,
                )
                .fillMaxHeight()
                .padding(top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = com.example.core.util.MadarDateTimeFormatter.formatTime12h(session.startTime),
                style = MadarEditorialText.kpiMediumNumber.copy(
                    fontSize = MaterialTheme.typography.titleSmall.fontSize,
                ),
                color = accent,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = com.example.core.util.MadarDateTimeFormatter.formatTime12h(session.endTime),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .weight(1f)
                    .background(accent.copy(alpha = 0.28f)),
            )
        }
        MadarCard(
            onClick = onClick,
            accentStripColor = accent,
            modifier = Modifier
                .weight(1f)
                .testTag("student_schedule_card_${session.id}"),
        ) {
            MadarBadge(text = session.subjectName, tone = MadarBadgeTone.NAVY)
            Spacer(Modifier.height(8.dp))
            Text(
                text = session.teacherName,
                style = MaterialTheme.typography.titleMedium,
                color = ext.navyHeading,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!session.sessionDate.isNullOrBlank()) {
                    MadarBadge(text = com.example.core.util.MadarDateTimeFormatter.formatDate(session.sessionDate), tone = MadarBadgeTone.INFO)
                    MadarBadge(
                        text = when (session.sessionStatus?.uppercase()) {
                            "COMPLETED" -> "تمت"
                            "CANCELLED" -> "ملغاة"
                            "POSTPONED" -> "مؤجلة"
                            else -> if (session.sessionType.equals("MAKEUP", true)) "تعويضية" else "حصة فعلية"
                        },
                        tone = when (session.sessionStatus?.uppercase()) {
                            "CANCELLED" -> MadarBadgeTone.DANGER
                            "POSTPONED" -> MadarBadgeTone.WARNING
                            "COMPLETED" -> MadarBadgeTone.POSITIVE
                            else -> MadarBadgeTone.NEUTRAL
                        },
                    )
                } else {
                    MadarBadge(text = "موعد أسبوعي", tone = MadarBadgeTone.NEUTRAL)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = session.locationOrLink,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}



@Composable
fun StudentReportsScreen(
    uiState: StudentDashboardUiState,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    com.example.presentation.screens.student.cosmic.StudentCosmicReportsScreen(
        uiState = uiState,
        onRetry = onRetry,
        onBack = onBack,
    )
    if (false) {
    val ext = MadarThemeTokens.colors
    val context = LocalContext.current
    val studentName = (uiState.profile as? ScreenUiState.Success)?.data?.fullName ?: "الطالب"
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "تقاريري الدراسية",
                subtitle = "التقارير الشهرية المنشورة من معلميك",
                showBack = true,
                onBackClick = onBack,
            )
        },
        modifier = Modifier.testTag("student_reports_screen"),
    ) { padding ->
        MadarScreenStateView(
            state = if (uiState.reports is ScreenUiState.Empty) ScreenUiState.Success(emptyList()) else uiState.reports,
            onRetry = onRetry,
            modifier = Modifier.fillMaxSize().padding(padding),
        ) { reports ->
            val examsList = (uiState.exams as? ScreenUiState.Success)?.data.orEmpty()
            val gradedCount = examsList.count { it.status == ExamStatus.GRADED }
            val homeworkList = (uiState.homework as? ScreenUiState.Success)?.data.orEmpty()
            val submissionList = (uiState.homeworkSubmissions as? ScreenUiState.Success)?.data.orEmpty()
            val attendanceList = (uiState.attendance as? ScreenUiState.Success)?.data.orEmpty()
            val completedHw = homeworkList.count { it.status == HomeworkStatus.COMPLETED }
            val totalHw = homeworkList.size

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    MadarEditorialBand(shape = MadarThemeTokens.shapes.asymmetricHero) {
                        MadarBadge(text = "تقارير منشورة من المدرسين", tone = MadarBadgeTone.INFO)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "${reports.size} تقريرًا دراسيًا",
                            style = MaterialTheme.typography.titleLarge,
                            color = ext.navyHeading,
                        )
                        Text(
                            "كل تقرير مرتبط بالمدرس والطالب والفترة التي نشرها المعلم.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        androidx.compose.material3.Button(
                            onClick = {
                                com.example.core.util.StudentProgressPdfExporter.share(
                                    context = context,
                                    studentName = studentName,
                                    homework = homeworkList,
                                    submissions = submissionList,
                                    exams = examsList,
                                    attendance = attendanceList,
                                    reports = reports,
                                )
                            },
                            modifier = Modifier.testTag("student_reports_export_pdf"),
                        ) {
                            Text("تصدير تقرير PDF")
                        }
                    }
                }
                item(key = "st_reports_academic_overview") {
                    MadarCard(modifier = Modifier.testTag("student_reports_academic_overview")) {
                        Text(
                            text = "إنجازك الدراسي",
                            style = MaterialTheme.typography.titleMedium,
                            color = ext.navyHeading,
                        )
                        Spacer(Modifier.height(8.dp))
                        if (totalHw == 0 && gradedCount == 0) {
                            Text(
                                text = "لم تُرصد واجبات أو نتائج اختبارات كافية بعد لعرض ملخص التقدم.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            if (totalHw > 0) {
                                MadarProgressIndicator(
                                    progress = completedHw.toFloat() / totalHw.toFloat(),
                                    label = "الواجبات المكتملة",
                                    valueLabel = "$completedHw من $totalHw",
                                )
                                Spacer(Modifier.height(10.dp))
                                HorizontalDivider(color = ext.hairline)
                                Spacer(Modifier.height(10.dp))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "الاختبارات المرصودة",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                MadarBadge(
                                    text = if (gradedCount > 0) "$gradedCount اختبارات مرصودة" else "بانتظار الرصد",
                                    tone = MadarBadgeTone.INFO,
                                    showDot = true,
                                )
                            }
                        }
                    }
                }
                item(key = "st_reports_personal_achievements") {
                    StudentAchievementCard(
                        homework = homeworkList,
                        attendance = attendanceList,
                        exams = examsList,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                items(reports, key = { it.id }) { report ->
                    MadarCard(accentStripColor = ext.teacherAccentAt(Math.floorMod(report.id.hashCode(), 6))) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MadarBadge(text = report.periodLabel, tone = MadarBadgeTone.NAVY)
                            Text(
                                com.example.core.util.MadarDateTimeFormatter.formatDate(report.reportDateLabel),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(report.teacherName, style = MaterialTheme.typography.titleMedium, color = ext.navyHeading)
                        Text(report.subjectName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider(color = ext.hairline)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            report.summaryText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
    }
}
