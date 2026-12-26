package com.example.presentation.screens.student

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
import com.example.core.components.MadarChipOption
import com.example.core.components.MadarEditorialBand
import com.example.core.components.MadarEmptyState
import com.example.core.components.MadarFilterChips
import com.example.core.components.MadarInfoDialog
import com.example.core.components.MadarOutlinedButton
import com.example.core.components.MadarPrimaryButton
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarSectionHeader
import com.example.core.components.MadarTopBar
import com.example.core.designsystem.MadarEditorialText
import com.example.core.designsystem.MadarThemeTokens
import com.example.core.util.OnlineAttemptPersistence
import com.example.core.util.OnlineExamFocusController
import com.example.core.util.PersistedExamDraft
import com.example.domain.model.OnlineAssessment
import com.example.domain.model.OnlineAssessmentStartResult
import com.example.domain.model.ScreenUiState
import com.example.presentation.state.StudentDashboardUiState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class OnlineExamFilter(val label: String) {
    ALL("الكل"),
    AVAILABLE("متاح الآن"),
    PENDING("بانتظار التصحيح"),
    APPROVED("معتمد"),
}

@Composable
fun StudentOnlineExamsScreen(
    uiState: StudentDashboardUiState,
    onStartExam: (OnlineAssessment, String, (OnlineAssessmentStartResult) -> Unit) -> Unit,
    onOpenExamSession: (String) -> Unit,
    onRefresh: () -> Unit,
    onDismissNotice: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val ext = MadarThemeTokens.colors
    var selectedFilter by remember { mutableStateOf(OnlineExamFilter.ALL) }
    var startingTargetId by remember { mutableStateOf<String?>(null) }
    val activeFocusState = remember { OnlineExamFocusController.restore(context) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "امتحانات أونلاين",
                subtitle = "اختباراتك الرقمية مع وضع التركيز",
                showBack = true,
                onBackClick = onBack,
                actions = {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("online_exams_refresh_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "تحديث الامتحانات",
                        )
                    }
                },
            )
        },
        modifier = Modifier.testTag("student_online_exams_screen"),
    ) { padding ->
        MadarScreenStateView(
            state = uiState.onlineAssessments,
            onRetry = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) { assessments ->
            val availableCount = assessments.count { isExamAvailable(it) }
            val pendingCount = assessments.count { isExamPendingReview(it) }
            val approvedCount = assessments.count { isExamApproved(it) }

            val filtered = remember(assessments, selectedFilter) {
                when (selectedFilter) {
                    OnlineExamFilter.ALL -> assessments
                    OnlineExamFilter.AVAILABLE -> assessments.filter { isExamAvailable(it) }
                    OnlineExamFilter.PENDING -> assessments.filter { isExamPendingReview(it) }
                    OnlineExamFilter.APPROVED -> assessments.filter { isExamApproved(it) }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("student_online_exams_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (activeFocusState.isActive && activeFocusState.targetId.isNotBlank()) {
                    item(key = "active_focus_resume_banner") {
                        Surface(
                            onClick = { onOpenExamSession(activeFocusState.targetId) },
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("resume_active_exam_banner"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "متابعة الامتحان",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "لديك جلسة امتحان مفتوحة",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    Text(
                                        text = activeFocusState.title.ifBlank { "اضغط للمتابعة في وضع التركيز" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronLeft,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }

                item(key = "online_exams_overview_band") {
                    MadarEditorialBand(shape = MadarThemeTokens.shapes.asymmetricHero) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "مركز الامتحانات الرقمية",
                                    style = MadarEditorialText.editorialIndex,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "$availableCount متاح • $pendingCount بانتظار المراجعة • $approvedCount معتمد",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ext.navyHeading,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "عند بدء أي امتحان يتفعّل وضع التركيز الهادئ وتُحفظ المحاولة تلقائياً.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Assignment,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }
                }

                item(key = "online_exams_filter_chips") {
                    MadarFilterChips(
                        options = OnlineExamFilter.entries.map {
                            MadarChipOption(it, it.label)
                        },
                        selected = selectedFilter,
                        onSelect = { selectedFilter = it },
                    )
                }

                if (filtered.isEmpty()) {
                    item(key = "online_exams_empty_filter") {
                        MadarEmptyState(
                            title = if (assessments.isEmpty()) {
                                "لا توجد امتحانات أونلاين منشورة"
                            } else {
                                "لا توجد امتحانات ضمن هذا التصنيف"
                            },
                            description = if (assessments.isEmpty()) {
                                "عندما ينشر معلمك امتحاناً أونلاين سيظهر هنا مع موعده وتعليماته."
                            } else {
                                "جرّب عرض تصنيف آخر أو تحديث القائمة."
                            },
                            actionLabel = "تحديث القائمة",
                            onActionClick = onRefresh,
                        )
                    }
                } else {
                    item(key = "online_exams_list_hdr") {
                        MadarSectionHeader(
                            title = "${selectedFilter.label} (${filtered.size})",
                            showRule = true,
                        )
                    }
                    items(filtered, key = { it.targetId }) { assessment ->
                        val isStarting = uiState.isStartingOnlineAssessment && startingTargetId == assessment.targetId
                        val persistedDraft = remember(assessment.targetId, uiState.boundStudentId) {
                            if (uiState.boundStudentId.isNotBlank()) {
                                OnlineAttemptPersistence.loadExamDraft(context, uiState.boundStudentId, assessment.targetId)
                            } else null
                        }
                        OnlineExamCard(
                            assessment = assessment,
                            isStarting = isStarting,
                            hasPersistedDraft = persistedDraft?.attemptId != null,
                            onStartOrOpen = {
                                val studentId = uiState.boundStudentId
                                if (persistedDraft?.attemptId != null) {
                                    onOpenExamSession(assessment.targetId)
                                } else if (isExamAvailable(assessment)) {
                                    startingTargetId = assessment.targetId
                                    val idempotencyKey = if (studentId.isNotBlank()) {
                                        OnlineAttemptPersistence.getOrCreateExamIdempotencyKey(
                                            context = context,
                                            studentId = studentId,
                                            targetId = assessment.targetId,
                                            attemptSequence = assessment.attemptSequence,
                                        )
                                    } else {
                                        java.util.UUID.randomUUID().toString()
                                    }
                                    onStartExam(assessment, idempotencyKey) { startResult ->
                                        startingTargetId = null
                                        val startedAtMillis = parseIsoMillis(startResult.startedAt)
                                            ?: System.currentTimeMillis()
                                        val expiresAtMillis = parseIsoMillis(startResult.expiresAt)
                                            ?: computeExamDeadlineMillis(startedAtMillis, assessment)
                                        if (studentId.isNotBlank()) {
                                            OnlineAttemptPersistence.saveExamDraft(
                                                context = context,
                                                studentId = studentId,
                                                targetId = assessment.targetId,
                                                draft = PersistedExamDraft(
                                                    idempotencyKey = idempotencyKey,
                                                    attemptId = startResult.attemptId,
                                                    startedAtMillis = startedAtMillis,
                                                    expiresAtMillis = expiresAtMillis,
                                                ),
                                            )
                                        }
                                        OnlineExamFocusController.activate(
                                            context = context,
                                            studentId = studentId,
                                            targetId = assessment.targetId,
                                            attemptId = startResult.attemptId,
                                            title = assessment.title,
                                            startedAtMillis = startedAtMillis,
                                            endsAtMillis = expiresAtMillis,
                                            timeLimitMinutes = assessment.timeLimitMinutes,
                                        )
                                        onOpenExamSession(assessment.targetId)
                                    }
                                } else {
                                    onOpenExamSession(assessment.targetId)
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    uiState.onlineAssessmentNotice?.let { notice ->
        MadarInfoDialog(
            title = "امتحانات أونلاين",
            message = notice,
            onDismiss = {
                startingTargetId = null
                onDismissNotice()
            },
        )
    }
}

@Composable
private fun OnlineExamCard(
    assessment: OnlineAssessment,
    isStarting: Boolean,
    hasPersistedDraft: Boolean,
    onStartOrOpen: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    val statusBadge = resolveExamStatusBadge(assessment)
    val available = isExamAvailable(assessment)
    val approved = isExamApproved(assessment)
    val lastAttemptStatus = assessment.lastAttemptStatus?.uppercase().orEmpty()
    val ctaLabel = when {
        hasPersistedDraft || lastAttemptStatus == "IN_PROGRESS" -> "متابعة الامتحان"
        approved -> "عرض تفاصيل الامتحان"
        isExamPendingReview(assessment) -> "بانتظار مراجعة المدرس"
        available && assessment.attemptsCount > 0 -> "إعادة المحاولة"
        available -> "ابدأ الامتحان"
        else -> "عرض التفاصيل"
    }

    MadarCard(
        accentStripColor = when {
            approved -> MaterialTheme.colorScheme.secondary
            available -> MaterialTheme.colorScheme.primary
            else -> ext.hairlineStrong
        },
        modifier = Modifier.testTag("online_exam_card_${assessment.targetId}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = assessment.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ext.navyHeading,
                )
                val meta = listOf(assessment.teacherName, assessment.subject)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                if (meta.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.School,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            MadarBadge(text = statusBadge.first, tone = statusBadge.second)
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = ext.hairline)
        Spacer(Modifier.height(10.dp))

        // Key metrics row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ExamMetaPill(
                label = "الدرجة النهائية",
                value = formatExamNum(assessment.maxScore),
                modifier = Modifier.weight(1f),
            )
            ExamMetaPill(
                label = "المحاولات",
                value = "${assessment.attemptsCount} / ${assessment.maxAttempts}",
                modifier = Modifier.weight(1f),
            )
            ExamMetaPill(
                label = "المدة",
                value = assessment.timeLimitMinutes?.let { "$it دقيقة" } ?: "مفتوحة",
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarToday,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = "البداية: ${formatIsoDisplay(assessment.startsAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        assessment.endsAt?.takeIf { it.isNotBlank() }?.let { end ->
            Spacer(Modifier.height(3.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "النهاية: ${formatIsoDisplay(end)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (assessment.instructions.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ext.linenSurface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = assessment.instructions,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }

        if (assessment.questions.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "عدد الأسئلة: ${assessment.questions.size} سؤال",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        // Strict score gating: show score ONLY when teacher explicitly APPROVED.
        if (approved && assessment.lastScore != null) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("online_exam_approved_score_${assessment.targetId}"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "الدرجة المعتمدة",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                    Text(
                        text = "${formatExamNum(assessment.lastScore)} / ${formatExamNum(assessment.maxScore)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        } else if (assessment.lastSubmittedAt != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "آخر تسليم: ${formatIsoDisplay(assessment.lastSubmittedAt)} • الدرجة محجوبة حتى اعتماد المدرس.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(12.dp))
        if (isStarting) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.size(8.dp))
                Text(
                    text = "جارٍ تجهيز جلسة الامتحان...",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        } else if (available || hasPersistedDraft) {
            MadarPrimaryButton(
                text = ctaLabel,
                onClick = onStartOrOpen,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("start_online_exam_btn_${assessment.targetId}"),
            )
        } else {
            MadarOutlinedButton(
                text = ctaLabel,
                onClick = onStartOrOpen,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_online_exam_btn_${assessment.targetId}"),
            )
        }
    }
}

@Composable
private fun ExamMetaPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val ext = MadarThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ext.linenSurface,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = ext.navyHeading,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

internal fun isExamApproved(assessment: OnlineAssessment): Boolean =
    assessment.lastAttemptStatus.equals("APPROVED", ignoreCase = true)

internal fun isExamPendingReview(assessment: OnlineAssessment): Boolean {
    val status = assessment.lastAttemptStatus?.uppercase().orEmpty()
    return status == "SUBMITTED" || status == "PENDING_REVIEW" || status == "GRADED"
}

internal fun isExamAvailable(assessment: OnlineAssessment): Boolean {
    val targetSt = assessment.targetStatus.uppercase()
    if (targetSt == "CLOSED" || targetSt == "LOCKED" || targetSt == "EXPIRED") return false
    val lastSt = assessment.lastAttemptStatus?.uppercase().orEmpty()
    if (lastSt == "IN_PROGRESS") return true
    if (lastSt == "APPROVED" || lastSt == "SUBMITTED" || lastSt == "GRADED" || lastSt == "PENDING_REVIEW") {
        return assessment.retakesAllowed && assessment.attemptsCount < assessment.maxAttempts
    }
    return assessment.attemptsCount < assessment.maxAttempts
}

internal fun resolveExamStatusBadge(assessment: OnlineAssessment): Pair<String, MadarBadgeTone> {
    val lastSt = assessment.lastAttemptStatus?.uppercase().orEmpty()
    return when {
        lastSt == "APPROVED" -> "معتمد" to MadarBadgeTone.POSITIVE
        lastSt == "SUBMITTED" || lastSt == "PENDING_REVIEW" || lastSt == "GRADED" ->
            "بانتظار التصحيح" to MadarBadgeTone.WARNING
        lastSt == "IN_PROGRESS" -> "قيد التنفيذ" to MadarBadgeTone.NAVY
        isExamAvailable(assessment) -> "متاح الآن" to MadarBadgeTone.NAVY
        else -> "مغلق" to MadarBadgeTone.NEUTRAL
    }
}

internal fun parseIsoMillis(raw: String?): Long? =
    raw?.takeIf { it.isNotBlank() }?.let {
        runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
    }

internal fun computeExamDeadlineMillis(startedAtMillis: Long, assessment: OnlineAssessment): Long? {
    val limitDeadline = assessment.timeLimitMinutes?.takeIf { it > 0 }?.let {
        startedAtMillis + it * 60_000L
    }
    val windowDeadline = parseIsoMillis(assessment.endsAt)
    return when {
        limitDeadline != null && windowDeadline != null -> minOf(limitDeadline, windowDeadline)
        limitDeadline != null -> limitDeadline
        else -> windowDeadline
    }
}

internal fun formatIsoDisplay(raw: String?): String {
    if (raw.isNullOrBlank()) return "غير محدد"
    return runCatching {
        val instant = Instant.parse(raw)
        val formatter = DateTimeFormatter.ofPattern("d MMM yyyy • hh:mm a", Locale("ar"))
            .withZone(ZoneId.systemDefault())
        formatter.format(instant)
    }.getOrDefault(raw)
}

internal fun formatExamNum(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString()
    else String.format(Locale.US, "%.1f", value)
