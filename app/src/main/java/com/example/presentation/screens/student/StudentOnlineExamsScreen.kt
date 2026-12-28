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
import com.example.domain.model.OnlineAssessmentActivityType
import com.example.domain.model.OnlineAssessmentDisplayStatus
import com.example.domain.model.OnlineAssessmentV2
import com.example.domain.model.ScreenUiState
import com.example.domain.model.toV2Model
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.unit.sp
import com.example.presentation.screens.student.cosmic.CosmicBackground
import com.example.presentation.screens.student.cosmic.CosmicBadge
import com.example.presentation.screens.student.cosmic.CosmicCard
import com.example.presentation.screens.student.cosmic.CosmicFilterChip
import com.example.presentation.screens.student.cosmic.CosmicIconActionButton
import com.example.presentation.screens.student.cosmic.CosmicPalette
import com.example.presentation.screens.student.cosmic.CosmicPillButton
import com.example.presentation.screens.student.cosmic.CosmicScreenStateView
import com.example.presentation.screens.student.cosmic.CosmicTopBar
import com.example.presentation.screens.student.cosmic.StudentCosmicTheme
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
    activityTypeFilter: OnlineAssessmentActivityType = OnlineAssessmentActivityType.EXAM,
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
        activityTypeFilter,
    ) {
        val mapV1ToV2: (ScreenUiState<List<OnlineAssessment>>) -> ScreenUiState<List<OnlineAssessmentV2>> = { v1 ->
            when (v1) {
                is ScreenUiState.Success -> ScreenUiState.Success(
                    data = v1.data.map { it.toV2Model() }.filter { !it.isDraft && it.activityType == activityTypeFilter },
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
            is ScreenUiState.Success -> {
                val unsupportedActivityCount = v2.data.count {
                    !it.isDraft && it.activityType == OnlineAssessmentActivityType.UNKNOWN
                }
                val unsupportedNotice = unsupportedActivityCount.takeIf { it > 0 }?.let {
                    "تم إخفاء $it نشاط منشور لأن نوعه غير معروف لهذا الإصدار. حدّث التطبيق أو راجع المدرس."
                }
                ScreenUiState.Success(
                    data = v2.data.filter { !it.isDraft && it.activityType == activityTypeFilter },
                    isPartial = v2.isPartial || unsupportedNotice != null,
                    partialNotice = v2.partialNotice ?: unsupportedNotice,
                )
            }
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

    StudentCosmicTheme {
        CosmicBackground(modifier = Modifier.testTag("student_online_exams_screen")) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars),
            ) {
                CosmicTopBar(
                    title = if (activityTypeFilter == OnlineAssessmentActivityType.RECITATION) "التسميع الإلكتروني" else "الامتحانات الإلكترونية",
                    subtitle = if (activityTypeFilter == OnlineAssessmentActivityType.RECITATION) "تسميع بالأسئلة • نفس محرك الامتحان" else "امتحانات أونلاين • وضع التركيز",
                    showBack = true,
                    onBackClick = onBack,
                    actions = {
                        CosmicIconActionButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = if (activityTypeFilter == OnlineAssessmentActivityType.RECITATION) "تحديث التسميع" else "تحديث الامتحانات",
                            onClick = onRefresh,
                            testTag = "online_exams_refresh_btn",
                        )
                    },
                )

                CosmicScreenStateView(
                    state = resolvedState,
                    onRetry = onRefresh,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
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
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 6.dp,
                            bottom = 112.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (activeFocusState.isActive && activeFocusState.targetId.isNotBlank()) {
                            item(key = "active_focus_resume_banner") {
                                CosmicCard(
                                    onClick = { onOpenExamSession(activeFocusState.targetId) },
                                    borderColor = CosmicPalette.Lime,
                                    containerColor = CosmicPalette.LimeContainer,
                                    contentPadding = PaddingValues(14.dp),
                                    modifier = Modifier.testTag("resume_active_exam_banner"),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = if (activityTypeFilter == OnlineAssessmentActivityType.RECITATION) "متابعة التسميع" else "متابعة الامتحان",
                                            tint = CosmicPalette.Lime,
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (activityTypeFilter == OnlineAssessmentActivityType.RECITATION) "لديك جلسة تسميع مفتوحة" else "لديك جلسة امتحان مفتوحة",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = CosmicPalette.Lime,
                                            )
                                            Text(
                                                text = activeFocusState.title.ifBlank { "اضغط للمتابعة في وضع التركيز" },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = CosmicPalette.TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronLeft,
                                            contentDescription = null,
                                            tint = CosmicPalette.Lime,
                                        )
                                    }
                                }
                            }
                        }

                        // Cosmic Eclipse Hero matching OrbitExam_2a60247e
                        item(key = "online_exams_overview_band") {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier.size(198.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                                        val c = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
                                        val ringR = size.minDimension * 0.44f
                                        drawCircle(
                                            brush = androidx.compose.ui.graphics.Brush.radialGradient(
                                                colors = listOf(
                                                    CosmicPalette.Cyan.copy(alpha = 0.28f),
                                                    CosmicPalette.Border.copy(alpha = 0.08f),
                                                    androidx.compose.ui.graphics.Color.Transparent,
                                                ),
                                                center = c,
                                                radius = size.minDimension * 0.50f,
                                            ),
                                            radius = size.minDimension * 0.50f,
                                            center = c,
                                        )
                                        drawCircle(
                                            color = CosmicPalette.TextPrimary.copy(alpha = 0.8f),
                                            radius = ringR,
                                            center = c,
                                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6.dp.toPx()),
                                        )
                                        drawCircle(
                                            color = CosmicPalette.BgBottom,
                                            radius = ringR * 0.94f,
                                            center = c,
                                        )
                                        val dotTotal = maxOf(assessments.size, 6).coerceAtMost(12)
                                        val litDots = availableCount.coerceAtMost(dotTotal)
                                        for (i in 0 until dotTotal) {
                                            val angle = (-90.0 + i * (360.0 / dotTotal)) * kotlin.math.PI / 180.0
                                            val dotX = c.x + (ringR * 0.94f * kotlin.math.cos(angle)).toFloat()
                                            val dotY = c.y + (ringR * 0.94f * kotlin.math.sin(angle)).toFloat()
                                            val dotColor = when {
                                                i < litDots -> CosmicPalette.Lime
                                                i < litDots + pendingCount -> CosmicPalette.Gold
                                                else -> CosmicPalette.Border
                                            }
                                            drawCircle(
                                                color = dotColor,
                                                radius = if (i < litDots) 5.dp.toPx() else 3.5.dp.toPx(),
                                                center = androidx.compose.ui.geometry.Offset(dotX, dotY),
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = availableCount.toString(),
                                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 38.sp),
                                            color = CosmicPalette.TextPrimary,
                                        )
                                        Text(
                                            text = "متاح الآن",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CosmicPalette.Lime,
                                        )
                                    }
                                }
                                Text(
                                    text = "$availableCount متاح • $pendingCount بانتظار المراجعة • $approvedCount معتمد",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = CosmicPalette.TextPrimary,
                                )
                                Text(
                                    text = "سؤال واحد في كل مرة مع حفظ تلقائي فوري وتصوير أوراق المقالي",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CosmicPalette.TextSecondary,
                                )
                            }
                        }

                        item(key = "online_exams_filter_chips") {
                            androidx.compose.foundation.lazy.LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(OnlineExamFilter.entries) { filter ->
                                    CosmicFilterChip(
                                        label = filter.label,
                                        selected = selectedFilter == filter,
                                        onClick = { selectedFilter = filter },
                                    )
                                }
                            }
                        }

                        if (filtered.isEmpty()) {
                            item(key = "online_exams_empty_filter") {
                                CosmicCard(borderColor = CosmicPalette.Border, contentPadding = PaddingValues(20.dp)) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = if (assessments.isEmpty()) "لا توجد امتحانات منشورة" else "لا توجد امتحانات ضمن هذا التصنيف",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = CosmicPalette.TextPrimary,
                                        )
                                        Text(
                                            text = if (assessments.isEmpty()) {
                                                "عندما ينشر معلمك امتحاناً أونلاين سيظهر هنا مع موعده وتعليماته."
                                            } else {
                                                "جرّب عرض تصنيف آخر أو تحديث القائمة."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CosmicPalette.TextSecondary,
                                        )
                                        CosmicPillButton(text = "تحديث القائمة", onClick = onRefresh)
                                    }
                                }
                            }
                        } else {
                            item(key = "online_exams_list_hdr") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = selectedFilter.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CosmicPalette.TextPrimary,
                                    )
                                    CosmicBadge(text = "${filtered.size}", accentColor = CosmicPalette.Lime)
                                }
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
        }
    }

    uiState.onlineAssessmentNotice?.let { notice ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = {
                startingTargetId = null
                onDismissNotice()
            },
            containerColor = CosmicPalette.Surface,
            titleContentColor = CosmicPalette.TextPrimary,
            textContentColor = CosmicPalette.TextSecondary,
            title = { Text("امتحاناتي") },
            text = { Text(notice) },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        startingTargetId = null
                        onDismissNotice()
                    },
                ) {
                    Text("حسنًا", color = CosmicPalette.Lime)
                }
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
    val activityLabel = if (assessment.activityType == OnlineAssessmentActivityType.RECITATION) "التسميع" else "الامتحان"
    val canStart = assessment.canStartNewAttempt() || canResumeLocal
    val ctaLabel = when {
        canResumeLocal || displayStatus == OnlineAssessmentDisplayStatus.STARTED ||
            displayStatus == OnlineAssessmentDisplayStatus.DRAFT_SAVED -> "متابعة $activityLabel"
        displayStatus == OnlineAssessmentDisplayStatus.APPROVED_RESULT -> "عرض تفاصيل النتيجة"
        displayStatus == OnlineAssessmentDisplayStatus.PROVISIONAL_RESULT -> "عرض حالة التصحيح"
        displayStatus == OnlineAssessmentDisplayStatus.SUBMITTED ||
            displayStatus == OnlineAssessmentDisplayStatus.PENDING_REVIEW -> "عرض حالة التصحيح"
        displayStatus == OnlineAssessmentDisplayStatus.ATTEMPTS_EXHAUSTED -> "انتهت المحاولات"
        displayStatus == OnlineAssessmentDisplayStatus.TIME_EXPIRED -> "انتهى الوقت"
        displayStatus == OnlineAssessmentDisplayStatus.NOT_STARTED -> "لم يبدأ بعد"
        canStart && assessment.attemptsCount > 0 -> "بدء المحاولة الثانية"
        canStart -> "ابدأ $activityLabel"
        else -> "عرض التفاصيل"
    }

    val accent = when (displayStatus) {
        OnlineAssessmentDisplayStatus.APPROVED_RESULT -> CosmicPalette.Cyan
        OnlineAssessmentDisplayStatus.AVAILABLE_NOW,
        OnlineAssessmentDisplayStatus.STARTED,
        OnlineAssessmentDisplayStatus.DRAFT_SAVED -> CosmicPalette.Lime
        OnlineAssessmentDisplayStatus.PENDING_REVIEW,
        OnlineAssessmentDisplayStatus.PROVISIONAL_RESULT -> CosmicPalette.Gold
        OnlineAssessmentDisplayStatus.TIME_EXPIRED,
        OnlineAssessmentDisplayStatus.ATTEMPTS_EXHAUSTED -> CosmicPalette.Pink
        else -> CosmicPalette.Border
    }

    CosmicCard(
        borderColor = accent.copy(alpha = 0.65f),
        contentPadding = PaddingValues(16.dp),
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
                    color = CosmicPalette.TextPrimary,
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
                            tint = CosmicPalette.Cyan,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = CosmicPalette.TextSecondary,
                        )
                    }
                }
            }
            CosmicBadge(
                text = displayStatus.labelAr,
                accentColor = accent,
                modifier = Modifier.testTag("online_exam_status_${assessment.targetId}"),
            )
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = CosmicPalette.BorderSubtle)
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
        color = CosmicPalette.SurfaceElevated,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = CosmicPalette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = CosmicPalette.TextPrimary,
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
