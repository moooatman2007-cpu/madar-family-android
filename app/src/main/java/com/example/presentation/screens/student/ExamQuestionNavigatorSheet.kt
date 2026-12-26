package com.example.presentation.screens.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.OnlineQuestionV2
import com.example.domain.model.QuestionAnswerDraft
import com.example.domain.model.StudentQuestionNavStatus

/**
 * Interactive Question Navigator Bottom Sheet showing every question number and its status:
 * - لم يُجب
 * - تمت الإجابة
 * - يحتوي على صور
 * - يحتاج مراجعة
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamQuestionNavigatorSheet(
    questions: List<OnlineQuestionV2>,
    answersByQuestionId: Map<String, QuestionAnswerDraft>,
    currentIndex: Int,
    onSelectQuestion: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ext = MadarThemeTokens.colors

    val answeredCount = questions.count { answersByQuestionId[it.questionId]?.hasAnswer() == true }
    val flaggedCount = questions.count { answersByQuestionId[it.questionId]?.flaggedForReview == true }
    val remainingCount = (questions.size - answeredCount).coerceAtLeast(0)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("exam_question_navigator_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "قائمة الأسئلة (${questions.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = ext.navyHeading,
            )
            Text(
                text = "$answeredCount تمت الإجابة • $remainingCount متبقٍ • $flaggedCount للمراجعة",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Legend row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LegendChip(label = "تمت الإجابة", dotColor = MaterialTheme.colorScheme.secondary)
                LegendChip(label = "صور", dotColor = MaterialTheme.colorScheme.primary)
                LegendChip(label = "مراجعة", dotColor = MaterialTheme.colorScheme.tertiary)
                LegendChip(label = "لم يُجب", dotColor = ext.hairlineStrong)
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 86.dp),
                contentPadding = PaddingValues(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height((questions.size.coerceAtMost(16) / 3 * 76 + 90).coerceIn(130, 340).dp),
            ) {
                itemsIndexed(questions, key = { _, q -> q.questionId }) { idx, question ->
                    val draft = answersByQuestionId[question.questionId]
                    val navStatus = draft?.navStatus() ?: StudentQuestionNavStatus.UNANSWERED
                    val isCurrent = idx == currentIndex

                    val bg = when {
                        isCurrent -> MaterialTheme.colorScheme.primaryContainer
                        navStatus == StudentQuestionNavStatus.NEEDS_REVIEW ->
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
                        navStatus == StudentQuestionNavStatus.HAS_IMAGES ->
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        navStatus == StudentQuestionNavStatus.ANSWERED ->
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                        else -> ext.linenSurface
                    }
                    val borderColor = when {
                        isCurrent -> MaterialTheme.colorScheme.primary
                        navStatus == StudentQuestionNavStatus.NEEDS_REVIEW -> MaterialTheme.colorScheme.tertiary
                        navStatus == StudentQuestionNavStatus.ANSWERED -> MaterialTheme.colorScheme.secondary
                        navStatus == StudentQuestionNavStatus.HAS_IMAGES -> MaterialTheme.colorScheme.primary
                        else -> ext.hairlineStrong
                    }
                    val statusIcon = when (navStatus) {
                        StudentQuestionNavStatus.NEEDS_REVIEW -> Icons.Rounded.Flag
                        StudentQuestionNavStatus.HAS_IMAGES -> Icons.Rounded.Image
                        StudentQuestionNavStatus.ANSWERED -> Icons.Rounded.CheckCircle
                        StudentQuestionNavStatus.UNANSWERED -> Icons.Rounded.RadioButtonUnchecked
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = bg,
                        border = BorderStroke(if (isCurrent) 2.dp else 1.dp, borderColor),
                        modifier = Modifier
                            .aspectRatio(1.1f)
                            .clickable {
                                onSelectQuestion(idx)
                                onDismiss()
                            }
                            .testTag("exam_nav_item_${question.questionNumber}"),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = statusIcon,
                                contentDescription = navStatus.labelAr,
                                tint = borderColor,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "س ${question.questionNumber}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = ext.navyHeading,
                            )
                            Text(
                                text = navStatus.labelAr,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendChip(
    label: String,
    dotColor: androidx.compose.ui.graphics.Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = dotColor,
            modifier = Modifier.size(8.dp),
        ) {}
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
