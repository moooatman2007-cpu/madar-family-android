package com.example.presentation.screens.student

import android.os.SystemClock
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
import androidx.compose.material.icons.rounded.Info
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
import com.example.core.util.ExamSessionLoadResult
import com.example.core.util.OnlineAttemptPersistence
import com.example.core.util.OnlineExamFocusController
import com.example.core.util.OnlineExamV2AutosaveStore
import com.example.core.util.PersistedExamDraft
import com.example.core.util.PersistedExamSessionV2
import com.example.domain.model.OnlineAssessmentAttemptSnapshotV2
import com.example.domain.model.OnlineAssessment
import com.example.domain.model.OnlineAssessmentDisplayStatus
import com.example.domain.model.OnlineAssessmentV2
import com.example.domain.model.ScreenUiState
import com.example.domain.model.toV2Model
import com.example.presentation.state.StudentDashboardUiState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

private enum class OnlineExamFilter(val label: String) {
    ALL("الكل"),
    AVAILABLE("متاح الآن"),
    PENDING("بانتظار التصحيح"),
    APPROVED("معتمد"),
}

@Composable
fun StudentOnlineExamsScreen(
    uiState: StudentDashboardUiState,
    onStartExam: (OnlineAssessmentV2, String, (OnlineAssessmentAttemptSnapshotV2) -> Unit) -> Unit,
    onOpenExamSession: (String) -> Unit,
    onRefresh: () -> Unit,
    onDismissNotice: () -> Unit,
    onBack: () -> Unit,
    onStartExamV2: ((OnlineAssessmentV2, String, (OnlineAssessmentAttemptSnapshotV2) -> Unit) -> Unit)? = null,
    onOpenExamResult: ((targetId: String, attemptId: String) -> Unit)? = null,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val ext = MadarThemeTokens.colors
    var selectedFilter by remember { mutableStateOf(OnlineExamFilter.ALL) }
    var startingTargetId by remember { mutableStateOf<String?>(null) }
    val activeFocusState = remember { OnlineExamFocusController.restore(context) }

    // Prefer V2 list when loaded; fall back seamlessly to V1 mapped into V2 model.
    // Draft assessments are ALWAYS excluded defensively.
    val resolvedState: ScreenUiState<List<OnlineAssessmentV2>> = remember(
        uiState.onlineAssessmentsV2,
        uiState.onlineAssessments,
    ) {
        val mapV1ToV2: (ScreenUiState<List<OnlineAssessment>>) -> ScreenUiState<List<OnlineAssessmentV2>> = { v1 ->
            when (v1) {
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
        when (val v2 = uiState.onlineAssessmentsV2) {
            is ScreenUiState.Success -> ScreenUiState.Success(
                data = v2.data.filterNot { it.isDraft },
                isPartial = v2.isPartial,
                partialNotice = v2.partialNotice,
            )
            is ScreenUiState.Empty -> when (uiState.onlineAssessments) {
                is ScreenUiState.Success -> mapV1ToV2(uiState.onlineAssessments)
                else -> v2
            }
            else -> when (uiState.onlineAssessments) {
                is ScreenUiState.Success -> mapV1ToV2(uiState.onlineAssessments)
                is ScreenUiState.Loading -> v2
                else -> mapV1ToV2(uiState.onlineAssessments)
            }
        }
    }

    val v1ByTarget = remember(uiState.onlineAssessments) {
        (uiState.onlineAssessments as? ScreenUiState.Success)?.data
            ?.associateBy { it.targetId }.orEmpty()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "امتحاناتي",
                subtitle = "اختباراتك الإلكترونية مع وضع التركيز",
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
            state = resolvedState,
            onRetry = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) { assessments ->
            val sessionResultsByTarget = remember(assessments, uiState.boundStudentId) {
                if (uiState.boundStudentId.isBlank()) emptyMap()
                else assessments.associate { a ->
                    a.targetId to OnlineExamV2AutosaveStore.loadSessionResult(context, uiState.boundStudentId, a.targetId)
                }
            }
            val persistedByTarget = remember(sessionResultsByTarget) {
                sessionResultsByTarget.mapValues { (_, res) -> (res as? ExamSessionLoadResult.Loaded)?.session }
            }
            val corruptedTargets = remember(sessionResultsByTarget) {
                sessionResultsByTarget.filterValues { it is ExamSessionLoadResult.Corrupted }.keys
            }

            val availableCount = assessments.count { item ->
                val st = item.resolveDisplayStatus(
                    hasLocalDraftAnswers = persistedByTarget[item.targetId]?.hasAnySavedAnswers() == true,
                    hasActiveLocalAttempt = persistedByTarget[item.targetId]?.attemptId?.isNotBlank() == true,
                )
                st == OnlineAssessmentDisplayStatus.AVAILABLE_NOW ||
                    st == OnlineAssessmentDisplayStatus.STARTED ||
                    st == OnlineAssessmentDisplayStatus.DRAFT_SAVED
            }
            val pendingCount = assessments.count { item ->
                val st = item.resolveDisplayStatus()
                st == OnlineAssessmentDisplayStatus.SUBMITTED ||
                    st == OnlineAssessmentDisplayStatus.PENDING_REVIEW ||
                    st == OnlineAssessmentDisplayStatus.PROVISIONAL_RESULT
            }
            val approvedCount = assessments.count {
                it.resolveDisplayStatus() == OnlineAssessmentDisplayStatus.APPROVED_RESULT
            }

            val filtered = remember(assessments, selectedFilter, persistedByTarget) {
                when (selectedFilter) {
                    OnlineExamFilter.ALL -> assessments
                    OnlineExamFilter.AVAILABLE -> assessments.filter { item ->
                        val st = item.resolveDisplayStatus(
                            hasLocalDraftAnswers = persistedByTarget[item.targetId]?.hasAnySavedAnswers() == true,
                            hasActiveLocalAttempt = persistedByTarget[item.targetId]?.attemptId?.isNotBlank() == true,
                        )
                        st == OnlineAssessmentDisplayStatus.AVAILABLE_NOW ||
                            st == OnlineAssessmentDisplayStatus.STARTED ||
                            st == OnlineAssessmentDisplayStatus.DRAFT_SAVED
                    }
                    OnlineExamFilter.PENDING -> assessments.filter { item ->
                        val st = item.resolveDisplayStatus()
                        st == OnlineAssessmentDisplayStatus.SUBMITTED ||
                            st == OnlineAssessmentDisplayStatus.PENDING_REVIEW ||
                            st == OnlineAssessmentDisplayStatus.PROVISIONAL_RESULT
                    }
                    OnlineExamFilter.APPROVED -> assessments.filter {
                        it.resolveDisplayStatus() == OnlineAssessmentDisplayStatus.APPROVED_RESULT
                    }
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
                                    text = "امتحاناتي",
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
                                    text = "يُعرض سؤال واحد في كل مرة مع حفظ تلقائي فوري وتصوير أوراق المقالي داخل التطبيق.",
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
                        options = OnlineExamFilter.entries.map { MadarChipOption(it, it.label) },
                        selected = selectedFilter,
                        onSelect = { selectedFilter = it },
                    )
                }

                if (filtered.isEmpty()) {
                    item(key = "online_exams_empty_filter") {
                        MadarEmptyState(
                            title = if (assessments.isEmpty()) {
                                "لا توجد امتحانات منشورة"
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
                        val localSession = persistedByTarget[assessment.targetId]
                        val isCorruptedLocal = assessment.targetId in corruptedTargets
                        val displayStatus = assessment.resolveDisplayStatus(
                            hasLocalDraftAnswers = localSession?.hasAnySavedAnswers() == true,
                            hasActiveLocalAttempt = localSession?.attemptId?.isNotBlank() == true,
                        )
                        val isStarting = uiState.isStartingOnlineAssessment && startingTargetId == assessment.targetId
                        val canResumeLocal = isCorruptedLocal || (
                            localSession != null &&
                                localSession.attemptId.isNotBlank() &&
                                !localSession.submissionConfirmed
                            )

                        OnlineExamV2Card(
                            assessment = assessment,
                            displayStatus = displayStatus,
                            isStarting = isStarting,
                            canResumeLocal = canResumeLocal,
                            onStartOrOpen = {
                                val studentId = uiState.boundStudentId
                                val lastAttemptId = assessment.lastAttemptId?.takeIf { it.isNotBlank() }
                                val hasSubmittedAttempt = lastAttemptId != null && displayStatus in setOf(
                                    OnlineAssessmentDisplayStatus.SUBMITTED,
                                    OnlineAssessmentDisplayStatus.PENDING_REVIEW,
                                    OnlineAssessmentDisplayStatus.PROVISIONAL_RESULT,
                                    OnlineAssessmentDisplayStatus.APPROVED_RESULT,
                                )
                                if (canResumeLocal) {
                                    onOpenExamSession(assessment.targetId)
                                } else if (hasSubmittedAttempt) {
                                    onOpenExamResult?.invoke(assessment.targetId, lastAttemptId!!)
                                        ?: onOpenExamSession(assessment.targetId)
                                } else if (assessment.canStartNewAttempt()) {
                                    startingTargetId = assessment.targetId
                                    val idempotencyKey = if (studentId.isNotBlank()) {
                                        OnlineAttemptPersistence.getOrCreateExamIdempotencyKey(
                                            context = context,
                                            studentId = studentId,
                                            targetId = assessment.targetId,
                                            attemptSequence = assessment.attemptSequence,
                                        )
                                    } else {
                                        UUID.randomUUID().toString()
                                    }
                                    val startDispatcher = onStartExamV2 ?: onStartExam
                                    startDispatcher(assessment, idempotencyKey) { startResult ->
                                        startingTargetId = null
                                        val startedAtMs = parseIsoMillis(startResult.startedAt) ?: System.currentTimeMillis()
                                        val expiresAtMs = parseIsoMillis(startResult.expiresAt)
                                            ?: computeV2DeadlineMillis(startedAtMs, assessment)
                                        val serverRemainingMs = OnlineExamV2AutosaveStore.computeServerRemainingAtAnchorMs(
                                            serverExpiresAtIso = startResult.expiresAt ?: assessment.endsAt,
                                            serverNowIso = startResult.serverNowAt ?: assessment.serverNowAt,
                                            serverStartedAtIso = startResult.startedAt,
                                            timeLimitMinutes = assessment.timeLimitMinutes,
                                        )
                                        val currentBootCount = OnlineExamV2AutosaveStore.readBootCount(context)
                                        if (studentId.isNotBlank()) {
                                            OnlineAttemptPersistence.saveExamDraft(
                                                context = context,
                                                studentId = studentId,
                                                targetId = assessment.targetId,
                                                draft = PersistedExamDraft(
                                                    idempotencyKey = idempotencyKey,
                                                    attemptId = startResult.attemptId,
                                                    startedAtMillis = startedAtMs,
                                                    expiresAtMillis = expiresAtMs,
                                                ),
                                            )
                                            OnlineExamV2AutosaveStore.save(
                                                context = context,
                                                session = PersistedExamSessionV2(
                                                    studentId = studentId,
                                                    targetId = assessment.targetId,
                                                    assessmentId = assessment.assessmentId,
                                                    attemptId = startResult.attemptId,
                                                    idempotencyKey = idempotencyKey,
                                                    serverStartedAtIso = startResult.startedAt,
                                                    serverExpiresAtIso = startResult.expiresAt ?: assessment.endsAt,
                                                    serverNowIso = startResult.serverNowAt ?: assessment.serverNowAt,
                                                    serverRemainingAtAnchorMs = serverRemainingMs,
                                                    monotonicAnchorElapsedMs = SystemClock.elapsedRealtime(),
                                                    bootCount = currentBootCount,
                                                    frozenQuestions = startResult.questions.ifEmpty { assessment.questions },
                                                ),
                                            )
                                        }
                                        OnlineExamFocusController.activate(
                                            context = context,
                                            studentId = studentId,
                                            targetId = assessment.targetId,
                                            attemptId = startResult.attemptId,
                                            title = assessment.title,
                                            startedAtMillis = startedAtMs,
                                            endsAtMillis = expiresAtMs,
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
            title = "امتحاناتي",
            message = notice,
            onDismiss = {
                startingTargetId = null
                onDismissNotice()
            },
        )
    }
}

@Composable
private fun OnlineExamV2Card(
    assessment: OnlineAssessmentV2,
    displayStatus: OnlineAssessmentDisplayStatus,
    isStarting: Boolean,
    canResumeLocal: Boolean,
    onStartOrOpen: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    val badgeTone = statusToBadgeTone(displayStatus)
    val canStart = assessment.canStartNewAttempt() || canResumeLocal
    val ctaLabel = when {
        canResumeLocal || displayStatus == OnlineAssessmentDisplayStatus.STARTED ||
            displayStatus == OnlineAssessmentDisplayStatus.DRAFT_SAVED -> "متابعة الامتحان"
        displayStatus == OnlineAssessmentDisplayStatus.APPROVED_RESULT -> "عرض تفاصيل النتيجة"
        displayStatus == OnlineAssessmentDisplayStatus.PROVISIONAL_RESULT -> "عرض حالة التصحيح"
        displayStatus == OnlineAssessmentDisplayStatus.SUBMITTED ||
            displayStatus == OnlineAssessmentDisplayStatus.PENDING_REVIEW -> "عرض حالة التصحيح"
        displayStatus == OnlineAssessmentDisplayStatus.ATTEMPTS_EXHAUSTED -> "انتهت المحاولات"
        displayStatus == OnlineAssessmentDisplayStatus.TIME_EXPIRED -> "انتهى الوقت"
        displayStatus == OnlineAssessmentDisplayStatus.NOT_STARTED -> "لم يبدأ بعد"
        canStart && assessment.attemptsCount > 0 -> "بدء المحاولة الثانية"
        canStart -> "ابدأ الامتحان"
        else -> "عرض التفاصيل"
    }

    MadarCard(
        accentStripColor = when (displayStatus) {
            OnlineAssessmentDisplayStatus.APPROVED_RESULT -> MaterialTheme.colorScheme.secondary
            OnlineAssessmentDisplayStatus.AVAILABLE_NOW,
            OnlineAssessmentDisplayStatus.STARTED,
            OnlineAssessmentDisplayStatus.DRAFT_SAVED -> MaterialTheme.colorScheme.primary
            OnlineAssessmentDisplayStatus.PENDING_REVIEW,
            OnlineAssessmentDisplayStatus.PROVISIONAL_RESULT -> MaterialTheme.colorScheme.tertiary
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
            MadarBadge(
                text = displayStatus.labelAr,
                tone = badgeTone,
                modifier = Modifier.testTag("online_exam_status_${assessment.targetId}"),
            )
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = ext.hairline)
        Spacer(Modifier.height(10.dp))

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
                value = "${assessment.attemptsCount} / ${assessment.effectiveMaxAttempts}",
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

        // Strict Score Gating:
        // 1) Final approved score shown ONLY when explicitly APPROVED.
        // 2) Provisional MCQ score clearly separated as non-final.
        when {
            assessment.hasFinalApprovedScore -> {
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
                                text = "الدرجة النهائية المعتمدة",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                        Text(
                            text = "${formatExamNum(assessment.finalScore!!)} / ${formatExamNum(assessment.maxScore)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }
            assessment.hasProvisionalScore -> {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("online_exam_provisional_score_${assessment.targetId}"),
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
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp),
                            )
                            Column {
                                Text(
                                    text = "نتيجة مبدئية (ليست نهائية)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ext.navyHeading,
                                )
                                Text(
                                    text = "تنتظر تصحيح المقالي واعتماد المدرس.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            text = formatExamNum(assessment.provisionalScore!!),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            }
            assessment.lastSubmittedAt != null -> {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "آخر تسليم: ${formatIsoDisplay(assessment.lastSubmittedAt)} • الدرجة النهائية محجوبة حتى اعتماد المدرس.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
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
        } else if (canStart) {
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

internal fun statusToBadgeTone(status: OnlineAssessmentDisplayStatus): MadarBadgeTone = when (status) {
    OnlineAssessmentDisplayStatus.APPROVED_RESULT -> MadarBadgeTone.POSITIVE
    OnlineAssessmentDisplayStatus.PROVISIONAL_RESULT,
    OnlineAssessmentDisplayStatus.PENDING_REVIEW -> MadarBadgeTone.WARNING
    OnlineAssessmentDisplayStatus.AVAILABLE_NOW,
    OnlineAssessmentDisplayStatus.STARTED,
    OnlineAssessmentDisplayStatus.DRAFT_SAVED,
    OnlineAssessmentDisplayStatus.SUBMITTED -> MadarBadgeTone.NAVY
    OnlineAssessmentDisplayStatus.TIME_EXPIRED,
    OnlineAssessmentDisplayStatus.ATTEMPTS_EXHAUSTED -> MadarBadgeTone.DANGER
    OnlineAssessmentDisplayStatus.NOT_STARTED -> MadarBadgeTone.NEUTRAL
}

internal fun isExamApproved(assessment: OnlineAssessment): Boolean =
    assessment.lastAttemptStatus.equals("APPROVED", ignoreCase = true)

internal fun isExamAvailable(assessment: OnlineAssessment): Boolean =
    assessment.toV2Model().canStartNewAttempt()

internal fun parseIsoMillis(raw: String?): Long? =
    raw?.takeIf { it.isNotBlank() }?.let {
        runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
    }

internal fun computeExamDeadlineMillis(startedAtMillis: Long, assessment: OnlineAssessment): Long? =
    computeV2DeadlineMillis(startedAtMillis, assessment.toV2Model())

internal fun computeV2DeadlineMillis(startedAtMillis: Long, assessment: OnlineAssessmentV2): Long? {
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
