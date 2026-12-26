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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.audio.formatDurationMmSs
import com.example.core.audio.formatFileSizeReadable
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
import com.example.core.components.MadarEmptyState
import com.example.core.components.MadarInfoDialog
import com.example.core.components.MadarOutlinedButton
import com.example.core.components.MadarPrimaryButton
import com.example.core.designsystem.MadarThemeTokens
import com.example.core.util.OnlineAttemptPersistence
import com.example.core.util.OnlineExamFocusController
import com.example.core.util.PersistedExamDraft
import com.example.domain.model.MessageAttachment
import com.example.domain.model.OnlineAssessment
import com.example.domain.model.OnlineAssessmentQuestion
import com.example.domain.model.ScreenUiState
import com.example.presentation.state.StudentDashboardUiState
import kotlinx.coroutines.delay
import java.io.ByteArrayOutputStream

/**
 * Distraction-free dedicated Online Exam session screen.
 *
 * - Navigation bar/rail are hidden (route intentionally excluded from activeStudentTab).
 * - Activates [OnlineExamFocusController] on entry so app notifications are delivered silently
 *   to the notification shade without heads-up banners, sound, or Do Not Disturb permission.
 * - Persists active session state & timer deadline in private SharedPreferences across
 *   Activity recreation and process death.
 * - Requires explicit confirmation before final submission or early exit.
 */
@Composable
fun StudentOnlineExamSessionScreen(
    targetId: String,
    uiState: StudentDashboardUiState,
    onSubmitAnswer: (OnlineAssessment, List<MessageAttachment>) -> Unit,
    onDismissNotice: () -> Unit,
    onExitSession: () -> Unit,
) {
    val context = LocalContext.current
    val ext = MadarThemeTokens.colors
    val assessment = (uiState.onlineAssessments as? ScreenUiState.Success)
        ?.data?.firstOrNull { it.targetId == targetId }

    val studentId = uiState.boundStudentId
    val persistedDraft = remember(studentId, targetId) {
        if (studentId.isNotBlank()) {
            OnlineAttemptPersistence.loadExamDraft(context, studentId, targetId)
        } else null
    }

    val isEditableSession = assessment != null && (isExamAvailable(assessment) || persistedDraft?.attemptId != null)
    var showExitConfirm by remember { mutableStateOf(false) }
    var showSubmitConfirm by remember { mutableStateOf(false) }
    var localPickerError by remember { mutableStateOf<String?>(null) }
    val selectedFiles = remember { mutableStateListOf<MessageAttachment>() }
    var submittedAttemptObserved by remember { mutableStateOf(false) }

    // Activate & persist distraction-free Notification Focus Mode for editable exam sessions.
    LaunchedEffect(assessment?.targetId, studentId, isEditableSession) {
        val current = assessment ?: return@LaunchedEffect
        if (!isEditableSession) return@LaunchedEffect
        val existing = if (studentId.isNotBlank()) {
            OnlineAttemptPersistence.loadExamDraft(context, studentId, current.targetId)
        } else null
        val startedAt = existing?.startedAtMillis?.takeIf { it > 0L } ?: System.currentTimeMillis()
        val expiresAt = existing?.expiresAtMillis ?: computeExamDeadlineMillis(startedAt, current)
        val attemptId = existing?.attemptId ?: current.lastAttemptId.orEmpty()
        if (studentId.isNotBlank() && existing == null) {
            val idem = OnlineAttemptPersistence.getOrCreateExamIdempotencyKey(
                context = context,
                studentId = studentId,
                targetId = current.targetId,
                attemptSequence = current.attemptSequence,
            )
            OnlineAttemptPersistence.saveExamDraft(
                context = context,
                studentId = studentId,
                targetId = current.targetId,
                draft = PersistedExamDraft(
                    idempotencyKey = idem,
                    attemptId = attemptId.takeIf { it.isNotBlank() },
                    startedAtMillis = startedAt,
                    expiresAtMillis = expiresAt,
                ),
            )
        }
        OnlineExamFocusController.activate(
            context = context,
            studentId = studentId,
            targetId = current.targetId,
            attemptId = attemptId,
            title = current.title,
            startedAtMillis = startedAt,
            endsAtMillis = expiresAt,
            timeLimitMinutes = current.timeLimitMinutes,
        )
    }

    // Countdown timer state derived from DB / persisted deadline.
    val deadlineMillis = remember(assessment?.targetId, persistedDraft?.expiresAtMillis) {
        persistedDraft?.expiresAtMillis
            ?: assessment?.let {
                val started = persistedDraft?.startedAtMillis?.takeIf { t -> t > 0L }
                    ?: System.currentTimeMillis()
                computeExamDeadlineMillis(started, it)
            }
    }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(deadlineMillis, isEditableSession) {
        if (!isEditableSession || deadlineMillis == null) return@LaunchedEffect
        while (true) {
            nowMillis = System.currentTimeMillis()
            if (nowMillis >= deadlineMillis) break
            delay(1_000L)
        }
    }

    // Detect server-confirmed submission via notice update and restore normal notifications.
    LaunchedEffect(uiState.onlineAssessmentNotice, uiState.isSubmittingOnlineAssessment) {
        val notice = uiState.onlineAssessmentNotice.orEmpty()
        if (!uiState.isSubmittingOnlineAssessment &&
            (notice.contains("تم إرسال الإجابة") || notice.contains("تم استلام"))
        ) {
            submittedAttemptObserved = true
            if (studentId.isNotBlank()) {
                OnlineAttemptPersistence.clearExamDraft(context, studentId, targetId)
            }
            OnlineExamFocusController.deactivate(context)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            // Do NOT deactivate focus mode here — if the Activity is recreated or killed,
            // exam focus mode MUST persist until explicit exit or confirmed submission.
        }
    }

    val exitAndRestore: () -> Unit = {
        OnlineExamFocusController.deactivate(context)
        onExitSession()
    }

    BackHandler {
        if (isEditableSession && !submittedAttemptObserved) {
            showExitConfirm = true
        } else {
            exitAndRestore()
        }
    }

    val answerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        runCatching {
            require(selectedFiles.size + uris.size <= 20) {
                "الحد الأقصى 20 صفحة أو ملفاً في التسليم الواحد."
            }
            val resolver = context.contentResolver
            var totalBytes = selectedFiles.sumOf { it.byteSize.toLong() }
            val added = uris.mapIndexed { index, uri ->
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
                } ?: "exam-answer-${selectedFiles.size + index + 1}"
                val bytes = resolver.openInputStream(uri)?.use { input ->
                    val output = ByteArrayOutputStream()
                    val buffer = ByteArray(16_384)
                    var currentBytes = 0
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        currentBytes += read
                        require(currentBytes <= MessageAttachment.MAX_BYTES) {
                            "الملف رقم ${index + 1} يتجاوز 25 ميجابايت."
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
            selectedFiles.addAll(added)
        }.onFailure { err ->
            localPickerError = err.message ?: "تعذر تجهيز ملفات الإجابة."
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("student_online_exam_session_screen"),
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconButton(
                            onClick = {
                                if (isEditableSession && !submittedAttemptObserved) {
                                    showExitConfirm = true
                                } else {
                                    exitAndRestore()
                                }
                            },
                            modifier = Modifier.testTag("exam_session_exit_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "الخروج من الامتحان",
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = assessment?.title ?: "جلسة امتحان",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = ext.navyHeading,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val sub = listOf(
                                assessment?.teacherName.orEmpty(),
                                assessment?.subject.orEmpty(),
                            ).filter { it.isNotBlank() }.joinToString(" • ")
                            if (sub.isNotBlank()) {
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (deadlineMillis != null && isEditableSession) {
                            val remainingSec = ((deadlineMillis - nowMillis) / 1000L).coerceAtLeast(0L).toInt()
                            val isUrgent = remainingSec <= 5 * 60
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (isUrgent) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                },
                                modifier = Modifier.testTag("exam_session_timer_pill"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Timer,
                                        contentDescription = "الوقت المتبقي",
                                        tint = if (isUrgent) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = if (remainingSec >= 3600) {
                                            val h = remainingSec / 3600
                                            val m = (remainingSec % 3600) / 60
                                            val s = remainingSec % 60
                                            "%02d:%02d:%02d".format(h, m, s)
                                        } else {
                                            formatDurationMmSs(remainingSec)
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isUrgent) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // Quiet Focus Mode bar
                    if (isEditableSession) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("exam_focus_mode_banner"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsPaused,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "وضع التركيز مفعّل • تصلك الإشعارات بصمت في المركز دون مقاطعتك.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = ext.hairline)
                }
            }
        },
        bottomBar = {
            if (assessment != null && isEditableSession && !submittedAttemptObserved) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (uiState.isSubmittingOnlineAssessment) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.size(10.dp))
                                Text(
                                    text = "جارٍ رفع الإجابة وتسجيل التسليم...",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        } else {
                            MadarPrimaryButton(
                                text = "تسليم الإجابة النهائية (${selectedFiles.size} ملف)",
                                onClick = {
                                    if (selectedFiles.isEmpty()) {
                                        localPickerError = "اختر ملفاً واحداً على الأقل لإجابتك قبل التسليم."
                                    } else {
                                        showSubmitConfirm = true
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("exam_session_submit_btn"),
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        if (assessment == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                MadarEmptyState(
                    title = "الامتحان غير متاح",
                    description = "تعذر العثور على تفاصيل هذا الامتحان. عد إلى قائمة الامتحانات وحدّث البيانات.",
                    actionLabel = "العودة",
                    onActionClick = exitAndRestore,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "exam_summary_card") {
                    MadarCard(accentStripColor = MaterialTheme.colorScheme.primary) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "بيانات الجلسة",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = ext.navyHeading,
                            )
                            val badge = resolveExamStatusBadge(assessment)
                            MadarBadge(text = badge.first, tone = badge.second)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "الدرجة النهائية: ${formatExamNum(assessment.maxScore)} • المحاولات: ${assessment.attemptsCount} / ${assessment.maxAttempts}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (!persistedDraft?.attemptId.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "مرجع المحاولة محفوظ على الجهاز لمنع التكرار عند انقطاع الاتصال.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (assessment.instructions.isNotBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ext.linenSurface,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "التعليمات",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = ext.navyHeading,
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = assessment.instructions,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                if (isExamApproved(assessment) && assessment.lastScore != null) {
                    item(key = "exam_approved_result_banner") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "تم اعتماد الدرجة",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                    Text(
                                        text = "${formatExamNum(assessment.lastScore)} من ${formatExamNum(assessment.maxScore)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                            }
                        }
                    }
                }

                if (assessment.questions.isNotEmpty()) {
                    item(key = "questions_hdr") {
                        Text(
                            text = "أسئلة الامتحان (${assessment.questions.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = ext.navyHeading,
                        )
                    }
                    items(assessment.questions, key = { it.id }) { question ->
                        QuestionCard(question = question)
                    }
                } else {
                    item(key = "questions_empty") {
                        MadarCard {
                            Text(
                                text = "لم تُضف أسئلة نصية لهذا الامتحان؛ ارفع أوراق الإجابة بالأسفل وفق تعليمات المدرس.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                if (isEditableSession && !submittedAttemptObserved) {
                    item(key = "answer_upload_section") {
                        MadarCard(accentStripColor = MaterialTheme.colorScheme.tertiary) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.UploadFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                )
                                Text(
                                    text = "رفع أوراق الإجابة",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ext.navyHeading,
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "اختر من 1 إلى 20 ملفاً (PDF أو JPG أو PNG أو WEBP)، بحد أقصى 25 ميجابايت للملف و50 ميجابايت للإجمالي.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(10.dp))
                            MadarOutlinedButton(
                                text = if (selectedFiles.isEmpty()) "اختيار ملفات الإجابة" else "إضافة ملفات أخرى",
                                onClick = {
                                    answerPicker.launch(
                                        arrayOf("application/pdf", "image/jpeg", "image/png", "image/webp"),
                                    )
                                },
                                leadingIcon = Icons.Rounded.AttachFile,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("exam_session_pick_files_btn"),
                            )

                            if (selectedFiles.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                selectedFiles.forEachIndexed { idx, file ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = ext.linenSurface,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = file.fileName,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = ext.navyHeading,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = formatFileSizeReadable(file.byteSize.toLong()),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            IconButton(
                                                onClick = { selectedFiles.removeAt(idx) },
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.DeleteOutline,
                                                    contentDescription = "إزالة الملف",
                                                    tint = MaterialTheme.colorScheme.error,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSubmitConfirm && assessment != null) {
        AlertDialog(
            onDismissRequest = { showSubmitConfirm = false },
            title = { Text("تأكيد التسليم النهائي") },
            text = {
                Text("هل أنت متأكد من تسليم ${selectedFiles.size} ملف إجابة؟ سيتم إرسال المحاولة للمدرس لمراجعتها، ولن تظهر الدرجة إلا بعد الاعتماد.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSubmitConfirm = false
                        onSubmitAnswer(assessment, selectedFiles.toList())
                    },
                    modifier = Modifier.testTag("exam_session_confirm_submit_btn"),
                ) {
                    Text("تأكيد التسليم")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitConfirm = false }) {
                    Text("مراجعة قبل التسليم")
                }
            },
        )
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("الخروج من جلسة الامتحان؟") },
            text = {
                Text("سيتم إيقاف وضع التركيز وإعادة الإشعارات لوضعها المعتاد. يمكنك العودة لمتابعة المحاولة قبل انتهاء الوقت.")
            },
            confirmButton = {
                OutlinedButton(
                    onClick = {
                        showExitConfirm = false
                        exitAndRestore()
                    },
                    modifier = Modifier.testTag("exam_session_confirm_exit_btn"),
                ) {
                    Text("خروج الآن")
                }
            },
            dismissButton = {
                Button(onClick = { showExitConfirm = false }) {
                    Text("البقاء في الامتحان")
                }
            },
        )
    }

    localPickerError?.let { err ->
        MadarInfoDialog(
            title = "تنبيه ملفات الإجابة",
            message = err,
            onDismiss = { localPickerError = null },
        )
    }

    uiState.onlineAssessmentNotice?.let { notice ->
        MadarInfoDialog(
            title = if (submittedAttemptObserved) "تم تأكيد الإرسال" else "حالة الامتحان",
            message = notice,
            onDismiss = {
                onDismissNotice()
                if (submittedAttemptObserved) {
                    onExitSession()
                }
            },
        )
    }
}

@Composable
private fun QuestionCard(question: OnlineAssessmentQuestion) {
    val ext = MadarThemeTokens.colors
    MadarCard(modifier = Modifier.testTag("exam_question_card_${question.questionNumber}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "س ${question.questionNumber}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
                if (question.isRequired) {
                    MadarBadge(text = "إجباري", tone = MadarBadgeTone.WARNING)
                }
            }
            Text(
                text = "${formatExamNum(question.maxScore)} درجة",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = question.prompt,
            style = MaterialTheme.typography.bodyMedium,
            color = ext.navyHeading,
        )
        if (question.options.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                question.options.forEachIndexed { idx, opt ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ext.linenSurface,
                        border = BorderStroke(1.dp, ext.hairline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "${idx + 1}. $opt",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}
