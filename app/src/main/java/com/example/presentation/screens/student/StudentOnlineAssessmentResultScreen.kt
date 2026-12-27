package com.example.presentation.screens.student

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.OnlineAssessmentAttemptResultV2
import kotlinx.coroutines.CancellationException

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
    onBack: () -> Unit,
) {
    var reloadToken by remember(attemptId) { mutableIntStateOf(0) }
    var state by remember(attemptId) { mutableStateOf<ExamResultUiState>(ExamResultUiState.Loading) }

    LaunchedEffect(attemptId, reloadToken) {
        state = ExamResultUiState.Loading
        val loaded = try {
            onLoadResult(attemptId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            Result.failure(error)
        }
        state = loaded.fold(
            { ExamResultUiState.Loaded(it) },
            { ExamResultUiState.Failed(it.message?.takeIf(String::isNotBlank) ?: "تعذر تحميل النتيجة. تحقق من الاتصال ثم أعد المحاولة.") },
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().testTag("student_online_exam_result_screen"),
        topBar = {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("exam_result_back_btn")) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "رجوع")
                }
                Column {
                    Text("نتيجة الامتحان", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("النتيجة المعتمدة من الخادم", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
    ) { insets ->
        Column(
            modifier = Modifier.fillMaxSize().padding(insets).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (val current = state) {
                ExamResultUiState.Loading -> {
                    Card(Modifier.fillMaxWidth().testTag("exam_result_loading")) {
                        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(10.dp))
                            Text("جارٍ جلب النتيجة المؤكدة من الخادم...")
                        }
                    }
                }
                is ExamResultUiState.Failed -> {
                    Card(Modifier.fillMaxWidth().testTag("exam_result_load_error")) {
                        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("تعذر تحميل النتيجة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(current.message)
                            Button(onClick = { reloadToken++ }, modifier = Modifier.fillMaxWidth().testTag("exam_result_retry_btn")) {
                                Text("إعادة المحاولة")
                            }
                        }
                    }
                }
                is ExamResultUiState.Loaded -> {
                    val result = current.result
                    when {
                        result.isAnswerKeyIncomplete -> NoticeCard(
                            "التصحيح الآلي غير مكتمل",
                            "تم استلام إجاباتك، لكن نموذج الإجابة غير مكتمل أو لا يطابق الأسئلة المنشورة. لن نعرض صفرًا بدلًا من درجة غير مؤكدة. يلزم مراجعة نموذج الإجابة من المدرس.",
                            "exam_result_answer_key_incomplete",
                        )
                        result.isApproved -> ScoreCard(
                            "النتيجة النهائية المعتمدة",
                            result.finalApprovedScore,
                            result.maxScore,
                            result.percentage,
                            "exam_result_final_score",
                        )
                        result.mcqKeyValid == true && result.provisionalMcqScore != null && result.gradedMaxScore != null ->
                            ScoreCard(
                                if (result.pendingManualCount > 0) "الدرجة المبدئية للأسئلة الموضوعية" else "نتيجة التصحيح الآلي",
                                result.provisionalMcqScore,
                                result.gradedMaxScore,
                                result.percentage,
                                "exam_result_provisional_score",
                            )
                        else -> NoticeCard(
                            "التصحيح قيد الاستكمال",
                            "تسليمك محفوظ. لم يُرجع الخادم درجة موضوعية مكتملة حتى الآن، لذلك لن نعرض درجة افتراضية أو صفرًا غير معتمد.",
                            "exam_result_grading_pending",
                        )
                    }

                    if (result.mcqKeyValid == true || result.isApproved) {
                        Card(Modifier.fillMaxWidth().testTag("exam_result_counts")) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("ملخص الإجابات", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    CountMetric("صحيحة", result.mcqCorrectCount)
                                    CountMetric("خاطئة", result.mcqIncorrectCount)
                                    CountMetric("غير مجابة", result.unansweredCount ?: result.mcqUnansweredCount)
                                }
                            }
                        }
                    } else if (result.unansweredCount != null) {
                        NoticeCard("الأسئلة غير المجابة", result.unansweredCount.toString(), "exam_result_unanswered_only")
                    }

                    if (!result.isApproved && result.pendingManualCount > 0) {
                        NoticeCard(
                            "بانتظار التصحيح اليدوي",
                            "يوجد ${result.pendingManualCount} سؤالًا مقاليًا أو نصيًا لم يعتمد تصحيحها. الدرجة المعروضة مؤقتة للأسئلة الموضوعية فقط، وستُحدّث بعد مراجعة المدرس.",
                            "exam_result_manual_review_pending",
                        )
                    } else if (!result.isApproved && result.gradingStatus.equals("PROVISIONAL_RESULT", true)) {
                        NoticeCard(
                            "اكتمل التصحيح الآلي",
                            "تم تصحيح جميع أسئلة الامتحان آليًا على الخادم باستخدام نموذج الإجابة المعتمد. هذه درجتك الحالية ولا توجد أسئلة بانتظار تصحيح يدوي.",
                            "exam_result_auto_graded_notice",
                        )
                    }

                    NoticeCard(
                        "حالة التصحيح",
                        when {
                            result.isApproved -> "معتمدة ونهائية"
                            result.isAnswerKeyIncomplete -> "نموذج الإجابة يحتاج مراجعة"
                            result.pendingManualCount > 0 -> "بانتظار التصحيح اليدوي"
                            result.mcqKeyValid == true && result.gradingStatus.equals("PROVISIONAL_RESULT", true) &&
                                result.pendingManualCount == 0 -> "اكتمل التصحيح الآلي لجميع الأسئلة"
                            result.mcqKeyValid == true -> "تم تصحيح الأسئلة الموضوعية • بانتظار التصحيح اليدوي"
                            else -> "لم تكتمل بيانات التصحيح"
                        },
                        "exam_result_status",
                    )
                }
            }
        }
    }
}

@Composable
private fun ScoreCard(title: String, score: Double?, maximum: Double?, percentage: Double?, tag: String) {
    Card(
        Modifier.fillMaxWidth().testTag(tag),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(score?.let(::formatExamNum) ?: "—", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("exam_result_score_value"))
                Spacer(Modifier.width(6.dp))
                Text(maximum?.let { "/ ${formatExamNum(it)}" } ?: "", style = MaterialTheme.typography.titleMedium)
            }
            percentage?.let { Text("النسبة المئوية: ${formatExamNum(it)}٪", modifier = Modifier.testTag("exam_result_percentage"), fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun CountMetric(label: String, value: Int?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value?.toString() ?: "—", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun NoticeCard(title: String, message: String, tag: String) {
    Card(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.testTag(tag),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(message, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
