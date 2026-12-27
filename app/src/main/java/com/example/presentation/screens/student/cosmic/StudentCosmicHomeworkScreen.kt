package com.example.presentation.screens.student.cosmic

import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.HomeworkStatus
import com.example.domain.model.HomeworkTask
import com.example.domain.model.MessageAttachment
import com.example.domain.model.ScreenUiState
import com.example.presentation.state.StudentDashboardUiState
import java.io.ByteArrayOutputStream

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentCosmicHomeworkScreen(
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
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                } ?: "homework-submission"
                val bytes = resolver.openInputStream(uri)?.use { input ->
                    val output = ByteArrayOutputStream()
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

    StudentCosmicTheme {
        CosmicBackground(modifier = Modifier.testTag("student_homework_screen")) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .imePadding(),
            ) {
                CosmicTopBar(
                    title = "واجباتي",
                    subtitle = "الثقب الأسود بيبتلع كل واجب تخلصه",
                    showBack = true,
                    onBackClick = onBack,
                    actions = {
                        CosmicIconActionButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = "تحديث",
                            onClick = onRetry,
                        )
                    },
                )

                CosmicScreenStateView(
                    state = uiState.homework,
                    onRetry = onRetry,
                    modifier = Modifier.padding(horizontal = CosmicDimensions.ScreenHorizontalPadding),
                ) { tasks ->
                    val pendingCount = tasks.count { it.status != HomeworkStatus.COMPLETED }
                    val completedCount = tasks.count { it.status == HomeworkStatus.COMPLETED }
                    val submissionRows = (uiState.homeworkSubmissions as? ScreenUiState.Success)?.data.orEmpty()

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
                        contentPadding = PaddingValues(
                            start = CosmicDimensions.ScreenHorizontalPadding,
                            end = CosmicDimensions.ScreenHorizontalPadding,
                            top = 4.dp,
                            bottom = CosmicDimensions.BottomBarClearance,
                        ),
                        verticalArrangement = Arrangement.spacedBy(CosmicDimensions.CardGap),
                    ) {
                        // Black Hole Hero — ONLY shows "ابتلعت كل واجباتك" when pendingCount == 0 && tasks.isNotEmpty()
                        item(key = "st_hw_blackhole") {
                            HomeworkBlackHoleHero(
                                pendingCount = pendingCount,
                                completedCount = completedCount,
                                totalCount = tasks.size,
                            )
                        }

                        item(key = "st_hw_search") {
                            CosmicSearchBar(
                                query = uiState.homeworkSearch,
                                onQueryChange = onSearchChange,
                                placeholder = "ابحث في واجباتك...",
                                testTag = "student_homework_search",
                            )
                        }

                        item(key = "st_hw_categories") {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(CosmicDimensions.FilterGap),
                                verticalArrangement = Arrangement.spacedBy(0.dp),
                            ) {
                                HomeworkStatus.entries.forEach { status ->
                                    val count = if (status == HomeworkStatus.ALL) tasks.size else tasks.count { it.status == status }
                                    CosmicFilterChip(
                                        label = "${status.labelAr} ($count)",
                                        selected = uiState.homeworkCategory == status,
                                        onClick = { onSelectCategory(status) },
                                        testTag = "st_hw_cat_${status.name}",
                                    )
                                }
                            }
                        }

                        if (teachers.isNotEmpty()) {
                            item(key = "st_hw_teachers") {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(CosmicDimensions.FilterGap)) {
                                    item {
                                        CosmicFilterChip(
                                            label = "كل المدرسين",
                                            selected = uiState.homeworkTeacherFilterId == null,
                                            onClick = { onSelectTeacherFilter(null) },
                                            selectedColor = CosmicPalette.Cyan,
                                            testTag = "st_hw_teacher_all",
                                        )
                                    }
                                    items(teachers, key = { it.id }) { t ->
                                        CosmicFilterChip(
                                            label = "${t.subjectName} • ${t.teacherName}",
                                            selected = uiState.homeworkTeacherFilterId == t.id,
                                            onClick = { onSelectTeacherFilter(t.id) },
                                            selectedColor = CosmicPalette.Cyan,
                                            testTag = "st_hw_teacher_${t.id}",
                                        )
                                    }
                                }
                            }
                        }

                        if (filtered.isEmpty()) {
                            item(key = "st_hw_empty") {
                                CosmicCard(borderColor = CosmicPalette.Border) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            "لا توجد واجبات مطابقة",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = CosmicPalette.TextPrimary,
                                        )
                                        Text(
                                            "لم نجد واجبات ضمن الفلتر المحدد.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CosmicPalette.TextSecondary,
                                        )
                                    }
                                }
                            }
                        } else {
                            items(filtered, key = { it.id }) { task ->
                                val statusColor = task.status.cosmicColor()
                                val submission = submissionRows
                                    .filter { it.homeworkId == task.id }
                                    .maxByOrNull { it.submittedAt }

                                CosmicCard(
                                    onClick = { selectedTask = task },
                                    borderColor = statusColor.copy(alpha = 0.45f),
                                    modifier = Modifier.testTag("student_homework_card_${task.id}"),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        CosmicBadge(
                                            text = task.status.labelAr,
                                            accentColor = statusColor,
                                        )
                                        Text(
                                            text = task.dueDateLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CosmicPalette.TextSecondary,
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CosmicPalette.TextPrimary,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${task.subjectName} • ${task.teacherName}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CosmicPalette.Cyan,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = task.shortDescription,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CosmicPalette.TextSecondary,
                                    )

                                    if (submission != null) {
                                        Spacer(Modifier.height(10.dp))
                                        Surface(
                                            color = CosmicPalette.CyanContainer,
                                            shape = RoundedCornerShape(14.dp),
                                            border = BorderStroke(1.dp, CosmicPalette.Cyan.copy(alpha = 0.4f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("student_homework_review_${task.id}"),
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Text(
                                                    text = when (submission.status.uppercase()) {
                                                        "REVIEWED" -> "تم تصحيح الواجب"
                                                        "RETURNED" -> "الواجب يحتاج مراجعة أخرى"
                                                        else -> "تم التسليم • بانتظار تصحيح المدرس"
                                                    },
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = CosmicPalette.Cyan,
                                                )
                                                Text(
                                                    text = submission.fileName,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = CosmicPalette.TextPrimary,
                                                )
                                                if (submission.score != null && submission.maxScore != null) {
                                                    Text(
                                                        text = "الدرجة: ${submission.score} من ${submission.maxScore}",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = CosmicPalette.Lime,
                                                    )
                                                }
                                                if (!submission.feedback.isNullOrBlank()) {
                                                    Text(
                                                        text = "ملاحظة المدرس: ${submission.feedback}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = CosmicPalette.TextSecondary,
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (task.attachments.isNotEmpty()) {
                                        Spacer(Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier
                                                .background(CosmicPalette.SurfaceElevated, RoundedCornerShape(8.dp))
                                                .padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                Icons.Rounded.AttachFile,
                                                contentDescription = null,
                                                tint = CosmicPalette.Cyan,
                                                modifier = Modifier.size(15.dp),
                                            )
                                            Text(
                                                "${task.attachments.size} مرفقات",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CosmicPalette.Cyan,
                                            )
                                        }
                                    }

                                    if (task.status != HomeworkStatus.COMPLETED) {
                                        Spacer(Modifier.height(10.dp))
                                        CosmicPillButton(
                                            text = if (uiState.isSubmittingHomework) "جارٍ التسليم..." else "تسليم الواجب",
                                            leadingIcon = Icons.Rounded.UploadFile,
                                            enabled = !uiState.isSubmittingHomework,
                                            onClick = {
                                                if (!uiState.isSubmittingHomework) {
                                                    selectedSubmissionTask = task
                                                    documentPicker.launch(
                                                        arrayOf("application/pdf", "image/jpeg", "image/png", "image/webp"),
                                                    )
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                            testTag = "student_submit_hw_${task.id}",
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            selectedTask?.let { task ->
                AlertDialog(
                    onDismissRequest = { selectedTask = null },
                    containerColor = CosmicPalette.Surface,
                    titleContentColor = CosmicPalette.TextPrimary,
                    textContentColor = CosmicPalette.TextSecondary,
                    title = { Text(task.title) },
                    text = {
                        Text(
                            buildString {
                                appendLine("المادة والمعلم: ${task.subjectName} • ${task.teacherName}")
                                appendLine("تاريخ الإضافة: ${task.createdAtLabel}")
                                appendLine("موعد التسليم: ${task.dueDateLabel}")
                                appendLine("الحالة: ${task.status.labelAr}")
                                appendLine()
                                appendLine("التعليمات:")
                                appendLine(task.instructions)
                                if (task.attachments.isNotEmpty()) {
                                    appendLine()
                                    appendLine("المرفقات: ${task.attachments.joinToString("، ")}")
                                }
                            }.trim(),
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = { selectedTask = null }) {
                            Text("إغلاق", color = CosmicPalette.Lime)
                        }
                    },
                )
            }

            (localSubmissionNotice ?: uiState.submissionBlockedNotice)?.let { notice ->
                AlertDialog(
                    onDismissRequest = {
                        localSubmissionNotice = null
                        onDismissSubmissionNotice()
                    },
                    containerColor = CosmicPalette.Surface,
                    titleContentColor = CosmicPalette.TextPrimary,
                    textContentColor = CosmicPalette.TextSecondary,
                    title = { Text("تسليم الواجب الإلكتروني") },
                    text = { Text(notice) },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                localSubmissionNotice = null
                                onDismissSubmissionNotice()
                            },
                        ) {
                            Text("حسنًا", color = CosmicPalette.Lime)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun HomeworkBlackHoleHero(
    pendingCount: Int,
    completedCount: Int,
    totalCount: Int,
) {
    val allSwallowed = pendingCount == 0 && totalCount > 0
    val ringColor = when {
        allSwallowed -> CosmicPalette.Gold
        pendingCount > 0 -> CosmicPalette.Lime
        else -> CosmicPalette.Cyan
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(CosmicDimensions.CardGapTight),
    ) {
        Box(
            modifier = Modifier.size(CosmicDimensions.HeroRingLargeSize),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension * 0.48f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Black,
                            ringColor.copy(alpha = if (allSwallowed) 0.42f else 0.28f),
                            CosmicPalette.Border.copy(alpha = 0.08f),
                            Color.Transparent,
                        ),
                        center = c,
                        radius = maxR,
                    ),
                    radius = maxR,
                    center = c,
                )
                drawCircle(
                    color = CosmicPalette.BgBottom,
                    radius = maxR * 0.62f,
                    center = c,
                )
                drawCircle(
                    color = ringColor,
                    radius = maxR * 0.62f,
                    center = c,
                    style = Stroke(width = 3.dp.toPx()),
                )
                drawCircle(
                    color = ringColor.copy(alpha = 0.3f),
                    radius = maxR * 0.78f,
                    center = c,
                    style = Stroke(width = 1.2.dp.toPx()),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (allSwallowed) "0" else pendingCount.toString(),
                    style = MaterialTheme.typography.displayLarge,
                    color = CosmicPalette.TextPrimary,
                    maxLines = 1,
                )
                Text(
                    text = if (totalCount == 0) "لا توجد واجبات" else if (allSwallowed) "تم الإنجاز" else "باقي عليك",
                    style = MaterialTheme.typography.labelSmall,
                    color = ringColor,
                    maxLines = 1,
                )
            }
        }
        Text(
            text = when {
                allSwallowed -> "ابتلعت كل واجباتك!"
                pendingCount > 0 -> "$pendingCount واجبات بانتظار التسليم"
                else -> "لا توجد واجبات حالياً"
            },
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = CosmicPalette.TextPrimary,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "تم إنجاز $completedCount من أصل $totalCount مهام",
            style = MaterialTheme.typography.bodySmall,
            color = CosmicPalette.TextSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

private fun HomeworkStatus.cosmicColor(): Color = when (this) {
    HomeworkStatus.TODAY -> CosmicPalette.Gold
    HomeworkStatus.UPCOMING -> CosmicPalette.Cyan
    HomeworkStatus.COMPLETED -> CosmicPalette.Lime
    HomeworkStatus.OVERDUE -> CosmicPalette.Pink
    HomeworkStatus.ALL -> CosmicPalette.TextSecondary
}
