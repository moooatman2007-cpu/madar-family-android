package com.example.presentation.screens.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.OnlineAssessmentAttemptResultV2
import com.example.domain.model.StudentQuestionProcessingStatusV1
import com.example.presentation.screens.student.cosmic.CosmicBackground
import com.example.presentation.screens.student.cosmic.CosmicBadge
import com.example.presentation.screens.student.cosmic.CosmicCard
import com.example.presentation.screens.student.cosmic.CosmicPalette
import com.example.presentation.screens.student.cosmic.CosmicPillButton
import com.example.presentation.screens.student.cosmic.CosmicTopBar
import com.example.presentation.screens.student.cosmic.StudentCosmicTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal fun shouldPollQuestionProcessingStatuses(
    statuses: List<StudentQuestionProcessingStatusV1>,
): Boolean = statuses.any { status ->
    status.isPageManifestComplete &&
        status.status.trim().uppercase() in setOf("PENDING", "PROCESSING", "RETRY_WAIT")
}

private sealed interface ExamResultUiState {
    data object Loading : ExamResultUiState
    data class Loaded(val result: OnlineAssessmentAttemptResultV2) : ExamResultUiState
    data class Failed(val message: String) : ExamResultUiState
}

/** Shows scores and grading metadata returned by the authenticated student result RPC only. */
@Composable
fun StudentOnlineAssessmentResultScreen(
    attemptId: String,
    onLoadResult: suspend (String) -> Result<OnlineAssessmentAttemptResultV2>,
    onLoadQuestionStatuses: suspend (String) -> Result<List<StudentQuestionProcessingStatusV1>> = { Result.success(emptyList()) },
    onBack: () -> Unit,
    activityLabel: String = "الامتحان",
) {
    var state by remember(attemptId) { mutableStateOf<ExamResultUiState>(ExamResultUiState.Loading) }
    val retryScope = rememberCoroutineScope()
    var questionStatuses by remember(attemptId) { mutableStateOf<List<StudentQuestionProcessingStatusV1>>(emptyList()) }
    var questionStatusMessage by remember(attemptId) { mutableStateOf<String?>(null) }
    val currentLoader by rememberUpdatedState(onLoadResult)
    val currentQuestionStatusLoader by rememberUpdatedState(onLoadQuestionStatuses)

    suspend fun loadResult(showLoading: Boolean = true) {
        if (showLoading) state = ExamResultUiState.Loading
        val loaded = try {
            currentLoader(attemptId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            Result.failure(error)
        }
        val processing = try {
            currentQuestionStatusLoader(attemptId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            Result.failure(error)
        }
        questionStatuses = processing.getOrDefault(emptyList())
        questionStatusMessage = processing.fold(
            onSuccess = { statuses ->
                if (statuses.isEmpty()) {
                    "لم يُرجع الخادم سجلات لحالة صفحات هذه المحاولة. هذا لا يُعد تأكيدًا على اكتمال رفع الصفحات أو معالجتها."
                } else {
                    null
                }
            },
            onFailure = {
                "تعذر جلب حالة صفحات الإجابة من الخادم. لا يمكن اعتبار معالجة الصفحات مكتملة قبل ظهور حالة مؤكدة."
            },
        )
        state = loaded.fold(
            { ExamResultUiState.Loaded(it) },
            { ExamResultUiState.Failed(it.message?.takeIf(String::isNotBlank) ?: "تعذر تحميل النتيجة. تحقق من الاتصال ثم أعد المحاولة.") },
        )
    }

    LaunchedEffect(attemptId) {
        loadResult()
        while (shouldPollQuestionProcessingStatuses(questionStatuses)) {
            delay(12_000L)
            loadResult(showLoading = false)
        }
    }

    StudentCosmicTheme {
        CosmicBackground(
            modifier = Modifier
                .fillMaxSize()
                .testTag("student_online_exam_result_screen"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars),
            ) {
                CosmicTopBar(
                    title = "نتيجة $activityLabel",
                    subtitle = "النتيجة الموثوقة من الخادم",
                    showBack = true,
                    onBackClick = onBack,
                    modifier = Modifier.testTag("exam_result_back_btn"),
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    when (val current = state) {
                        ExamResultUiState.Loading -> {
                            CosmicCard(
                                modifier = Modifier.testTag("exam_result_loading"),
                                borderColor = CosmicPalette.Border,
                                contentPadding = PaddingValues(28.dp),
                            ) {
                                Column(
                                    Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    CircularProgressIndicator(
                                        color = CosmicPalette.Lime,
                                        trackColor = CosmicPalette.BorderSubtle,
                                        strokeWidth = 3.dp,
                                    )
                                    Text(
                                        "جارٍ جلب النتيجة المؤكدة من الخادم...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CosmicPalette.TextSecondary,
                                    )
                                }
                            }
                        }
                        is ExamResultUiState.Failed -> {
                            CosmicCard(
                                modifier = Modifier.testTag("exam_result_load_error"),
                                borderColor = CosmicPalette.Pink.copy(alpha = 0.5f),
                                contentPadding = PaddingValues(18.dp),
                            ) {
                                Column(
                                    Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    CosmicBadge(text = "تعذر التحميل", accentColor = CosmicPalette.Pink)
                                    Text(
                                        "تعذر تحميل النتيجة",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = CosmicPalette.TextPrimary,
                                    )
                                    Text(
                                        current.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CosmicPalette.TextSecondary,
                                    )
                                    CosmicPillButton(
                                        text = "إعادة المحاولة",
                                        onClick = {
                                            retryScope.launch {
                                                loadResult()
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "exam_result_retry_btn",
                                    )
                                }
                            }
                        }
                        is ExamResultUiState.Loaded -> {
                            val result = current.result
                            when {
                                result.isAnswerKeyIncomplete -> NoticeCard(
                                    title = "التصحيح الآلي غير مكتمل",
                                    message = "تم استلام إجاباتك، لكن نموذج الإجابة غير مكتمل أو لا يطابق الأسئلة المنشورة. لن نعرض صفرًا بدلًا من درجة غير مؤكدة. يلزم مراجعة نموذج الإجابة من المدرس.",
                                    tag = "exam_result_answer_key_incomplete",
                                    accentColor = CosmicPalette.Pink,
                                )
                                result.isApproved -> ScoreCard(
                                    title = "النتيجة النهائية المعتمدة",
                                    score = result.finalApprovedScore,
                                    maximum = result.maxScore,
                                    percentage = result.percentage,
                                    tag = "exam_result_final_score",
                                    accentColor = CosmicPalette.Lime,
                                )
                                result.mcqKeyValid == true && result.provisionalMcqScore != null && result.gradedMaxScore != null ->
                                    ScoreCard(
                                        title = if (result.pendingManualCount > 0) "الدرجة المبدئية للأسئلة الموضوعية" else "نتيجة التصحيح الآلي",
                                        score = result.provisionalMcqScore,
                                        maximum = result.gradedMaxScore,
                                        percentage = result.percentage,
                                        tag = "exam_result_provisional_score",
                                        accentColor = CosmicPalette.Cyan,
                                    )
                                else -> NoticeCard(
                                    title = "التصحيح قيد الاستكمال",
                                    message = "تسليمك محفوظ. لم يُرجع الخادم درجة موضوعية مكتملة حتى الآن، لذلك لن نعرض درجة افتراضية أو صفرًا غير معتمد.",
                                    tag = "exam_result_grading_pending",
                                    accentColor = CosmicPalette.Gold,
                                )
                            }

                            if (result.mcqKeyValid == true || result.isApproved) {
                                CosmicCard(
                                    modifier = Modifier.testTag("exam_result_counts"),
                                    borderColor = CosmicPalette.Border,
                                    contentPadding = PaddingValues(16.dp),
                                ) {
                                    Text(
                                        "ملخص الإجابات",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = CosmicPalette.TextPrimary,
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        CountMetric(
                                            label = "صحيحة",
                                            value = result.mcqCorrectCount,
                                            accentColor = CosmicPalette.Lime,
                                            modifier = Modifier.weight(1f),
                                        )
                                        CountMetric(
                                            label = "خاطئة",
                                            value = result.mcqIncorrectCount,
                                            accentColor = CosmicPalette.Pink,
                                            modifier = Modifier.weight(1f),
                                        )
                                        CountMetric(
                                            label = "غير مجابة",
                                            value = result.unansweredCount ?: result.mcqUnansweredCount,
                                            accentColor = CosmicPalette.Gold,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            } else if (result.unansweredCount != null) {
                                NoticeCard(
                                    title = "الأسئلة غير المجابة",
                                    message = result.unansweredCount.toString(),
                                    tag = "exam_result_unanswered_only",
                                    accentColor = CosmicPalette.Gold,
                                )
                            }

                            if (!result.isApproved && result.pendingManualCount > 0) {
                                NoticeCard(
                                    title = "بانتظار التصحيح اليدوي",
                                    message = "يوجد ${result.pendingManualCount} سؤالًا مقاليًا أو نصيًا لم يعتمد تصحيحها. الدرجة المعروضة مؤقتة للأسئلة الموضوعية فقط، وستُحدّث بعد مراجعة المدرس.",
                                    tag = "exam_result_manual_review_pending",
                                    accentColor = CosmicPalette.Gold,
                                )
                            } else if (!result.isApproved && result.gradingStatus.equals("PROVISIONAL_RESULT", true)) {
                                NoticeCard(
                                    title = "اكتمل التصحيح الآلي",
                                    message = "تم تصحيح جميع أسئلة الامتحان آليًا على الخادم باستخدام نموذج الإجابة المعتمد. هذه درجتك الحالية ولا توجد أسئلة بانتظار تصحيح يدوي.",
                                    tag = "exam_result_auto_graded_notice",
                                    accentColor = CosmicPalette.Cyan,
                                )
                            }

                            NoticeCard(
                                title = "حالة التصحيح",
                                message = when {
                                    result.isApproved -> "معتمدة ونهائية"
                                    result.isAnswerKeyIncomplete -> "نموذج الإجابة يحتاج مراجعة"
                                    result.pendingManualCount > 0 -> "بانتظار التصحيح اليدوي"
                                    result.mcqKeyValid == true && result.gradingStatus.equals("PROVISIONAL_RESULT", true) &&
                                        result.pendingManualCount == 0 -> "اكتمل التصحيح الآلي لجميع الأسئلة"
                                    result.mcqKeyValid == true -> "تم تصحيح الأسئلة الموضوعية • بانتظار التصحيح اليدوي"
                                    else -> "لم تكتمل بيانات التصحيح"
                                },
                                tag = "exam_result_status",
                                accentColor = if (result.isApproved) CosmicPalette.Lime else CosmicPalette.Border,
                            )
                        }
                    }
                    if (questionStatuses.isNotEmpty()) {
                        QuestionProcessingStatusCard(questionStatuses)
                        if (questionStatuses.any {
                            !it.isPageManifestComplete ||
                                it.status.equals("PENDING", true) ||
                                it.status.equals("RETRY_WAIT", true) ||
                                it.status.equals("PROCESSING", true) ||
                                it.status.equals("PROVIDER_NOT_CONFIGURED", true) ||
                                it.status.equals("PROVIDER_DISABLED", true)
                        }) {
                            CosmicPillButton(
                                text = "تحديث حالة المعالجة",
                                onClick = { retryScope.launch { loadResult() } },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "exam_question_processing_refresh_btn",
                            )
                        }
                    } else {
                        NoticeCard(
                            title = "حالة صفحات الإجابة غير مؤكدة",
                            message = questionStatusMessage
                                ?: "لم تصل بعد حالة موثوقة لصفحات الإجابة من الخادم.",
                            tag = "exam_question_processing_status_unavailable",
                            accentColor = CosmicPalette.Gold,
                        )
                        CosmicPillButton(
                            text = "إعادة تحميل حالة الصفحات",
                            onClick = { retryScope.launch { loadResult() } },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "exam_question_processing_refresh_btn",
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun QuestionProcessingStatusCard(items: List<StudentQuestionProcessingStatusV1>) {
    CosmicCard(
        modifier = Modifier.testTag("exam_question_processing_statuses"),
        borderColor = CosmicPalette.Border,
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "حالة صفحات الإجابة",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = CosmicPalette.TextPrimary,
            )
            Text(
                "تظهر هنا حالة الحفظ والرفع والمعالجة فقط. نص الإجابة والاقتراحات الداخلية لا تظهر للطالب.",
                style = MaterialTheme.typography.bodySmall,
                color = CosmicPalette.TextSecondary,
            )
            items.sortedBy { it.questionNumber }.forEachIndexed { index, item ->
                if (index > 0) HorizontalDivider(color = CosmicPalette.BorderSubtle)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (item.questionNumber > 0) "السؤال ${item.questionNumber}" else "سؤال ${index + 1}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = CosmicPalette.TextPrimary,
                        )
                        CosmicBadge(
                            text = item.statusLabelAr,
                            accentColor = when {
                                item.status.equals("COMPLETED", true) -> CosmicPalette.Cyan
                                item.status.equals("RETAKE_REQUIRED", true) || item.status.equals("FAILED", true) -> CosmicPalette.Gold
                                item.status.equals("GRADING_SUGGESTED", true) -> CosmicPalette.Lime
                                else -> CosmicPalette.Border
                            },
                        )
                    }
                    val progressLabel = if (item.expectedPageCount > 0) {
                        "الصفحات المرفوعة: ${item.uploadedPageCount} من ${item.expectedPageCount}"
                    } else {
                        "عدد الصفحات المتوقع لم يُسجل بعد"
                    }
                    Text(
                        progressLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = CosmicPalette.TextSecondary,
                    )
                    Text(
                        "كشف الخط اليدوي: ${item.handwritingStatusLabelAr}",
                        style = MaterialTheme.typography.bodySmall,
                        color = CosmicPalette.TextSecondary,
                        modifier = Modifier.testTag("exam_question_handwriting_status_${item.questionId}"),
                    )
                    Text(
                        "حالة OCR: ${item.ocrStatusLabelAr}",
                        style = MaterialTheme.typography.bodySmall,
                        color = CosmicPalette.TextSecondary,
                        modifier = Modifier.testTag("exam_question_ocr_status_${item.questionId}"),
                    )
                    Text(
                        "حالة HTR: ${item.htrStatusLabelAr}",
                        style = MaterialTheme.typography.bodySmall,
                        color = CosmicPalette.TextSecondary,
                        modifier = Modifier.testTag("exam_question_htr_status_${item.questionId}"),
                    )
                    if (item.expectedPageCount > 0 && !item.isPageManifestComplete) {
                        val missing = item.expectedPageOrders.filterNot { it in item.pageOrders }
                        if (missing.isNotEmpty()) {
                            Text(
                                "صفحات لم تصل بعد: ${missing.joinToString("، ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = CosmicPalette.Gold,
                            )
                        }
                    }
                    if (item.shouldShowRetakeRequest) {
                        Text(
                            "يرجى إعادة تصوير إجابة هذا السؤال وفق تعليمات المدرس. لم تُحذف إجابتك المحفوظة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CosmicPalette.Gold,
                        )
                    } else if (item.status.equals("COMPLETED", true)) {
                        Text(
                            "اكتملت القراءة الأولية. يلزم التحقق من النص ومراجعته قبل اقتراح الدرجة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CosmicPalette.TextSecondary,
                        )
                    } else if (item.status.equals("GRADING_SUGGESTED", true)) {
                        Text(
                            "يوجد اقتراح تصحيح داخلي ينتظر مراجعة المدرس واعتماده. هذه ليست نتيجة نهائية.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CosmicPalette.TextSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreCard(
    title: String,
    score: Double?,
    maximum: Double?,
    percentage: Double?,
    tag: String,
    accentColor: Color,
) {
    CosmicCard(
        modifier = Modifier.testTag(tag),
        borderColor = accentColor.copy(alpha = 0.6f),
        containerColor = CosmicPalette.SurfaceElevated,
        contentPadding = PaddingValues(22.dp),
    ) {
        CosmicBadge(text = title, accentColor = accentColor)
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = score?.let(::formatExamNum) ?: "—",
                style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = accentColor,
                modifier = Modifier.testTag("exam_result_score_value"),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = maximum?.let { "/ ${formatExamNum(it)}" } ?: "",
                style = MaterialTheme.typography.titleLarge,
                color = CosmicPalette.TextSecondary,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        percentage?.let {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "النسبة المئوية: ${formatExamNum(it)}٪",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = CosmicPalette.TextPrimary,
                modifier = Modifier.testTag("exam_result_percentage"),
            )
        }
    }
}

@Composable
private fun CountMetric(
    label: String,
    value: Int?,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = CosmicPalette.SurfaceMuted,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value?.toString() ?: "—",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = accentColor,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = CosmicPalette.TextSecondary,
            )
        }
    }
}

@Composable
private fun NoticeCard(
    title: String,
    message: String,
    tag: String,
    accentColor: Color,
) {
    CosmicCard(
        modifier = Modifier
            .semantics(mergeDescendants = true) {}
            .testTag(tag),
        borderColor = accentColor.copy(alpha = 0.45f),
        contentPadding = PaddingValues(16.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = if (accentColor == CosmicPalette.Border) CosmicPalette.TextPrimary else accentColor,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = CosmicPalette.TextSecondary,
        )
    }
}
