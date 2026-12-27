package com.example.presentation.screens.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.core.audio.formatFileSizeReadable
import com.example.core.components.MadarOutlinedButton
import com.example.core.components.MadarPrimaryButton
import com.example.core.designsystem.MadarThemeTokens
import com.example.data.ExamV2PhotoStorageBridge
import com.example.domain.model.EssayAnswerPage
import com.example.domain.model.OnlineQuestionOptionV2
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Renders an encrypted `.enc` essay answer page by decrypting bytes strictly in memory on IO
 * dispatcher for Coil `AsyncImage`. Zero plaintext image files are written to disk.
 */
@Composable
internal fun EncryptedEssayAsyncImage(
    localPath: String,
    contentDescription: String,
    contentScale: ContentScale,
    modifier: Modifier = Modifier,
) {
    val imageBytes by produceState<ByteArray?>(initialValue = null, key1 = localPath) {
        value = withContext(Dispatchers.IO) {
            ExamV2PhotoStorageBridge.readPageBytesInMemory(localPath).getOrNull()
        }
    }
    if (imageBytes != null) {
        AsyncImage(
            model = imageBytes,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier,
        )
    } else {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        )
    }
}

/**
 * Large mobile-friendly MCQ option cards keyed strictly by stable [OnlineQuestionOptionV2.optionId].
 * Never displays `is_correct`, answer keys, or grading marks.
 */
@Composable
fun McqAnswerSection(
    questionNumber: Int,
    options: List<OnlineQuestionOptionV2>,
    selectedOptionId: String?,
    enabled: Boolean,
    onSelectOption: (String) -> Unit,
) {
    val ext = MadarThemeTokens.colors
    val letters = listOf("أ", "ب", "ج", "د", "هـ", "و")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup()
            .testTag("exam_mcq_options_q$questionNumber"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        options.forEachIndexed { idx, opt ->
            val isSelected = selectedOptionId == opt.optionId
            val label = letters.getOrElse(idx) { "${idx + 1}" }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    ext.linenSurface
                },
                border = BorderStroke(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else ext.hairlineStrong,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(
                        selected = isSelected,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = {
                            if (!isSelected) onSelectOption(opt.optionId)
                        },
                    )
                    .testTag("exam_mcq_option_${opt.optionId}"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = if (isSelected) null else BorderStroke(1.dp, ext.hairlineStrong),
                        modifier = Modifier.size(32.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    ext.navyHeading
                                },
                            )
                        }
                    }
                    Text(
                        text = opt.optionText,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (isSelected) "اختيار محدد" else "اختيار غير محدد",
                        tint = if (isSelected) MaterialTheme.colorScheme.primary else ext.hairlineStrong,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

/**
 * Multiline text answer field for SHORT_ANSWER questions with instant local autosave.
 */
@Composable
fun ShortAnswerSection(
    questionNumber: Int,
    text: String,
    enabled: Boolean,
    onTextChange: (String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "اكتب إجابتك القصيرة",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            enabled = enabled,
            minLines = 4,
            maxLines = 10,
            placeholder = { Text("اكتب الإجابة هنا... تُحفظ تلقائياً فور الكتابة.") },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("exam_short_answer_input_q$questionNumber"),
        )
    }
}

/**
 * ESSAY answer control strictly bound to a single `questionId`:
 * - Prominent "تصوير الإجابة" button opening the in-app CameraX screen.
 * - Thumbnail strip of pages tied strictly to this question.
 * - Preview, delete/retake, and reorder (move up/down) actions.
 */
@Composable
fun EssayAnswerSection(
    questionNumber: Int,
    pages: List<EssayAnswerPage>,
    enabled: Boolean,
    onOpenCamera: () -> Unit,
    onPreviewPage: (EssayAnswerPage) -> Unit,
    onDeletePage: (EssayAnswerPage) -> Unit,
    onMovePage: (fromIndex: Int, toIndex: Int) -> Unit,
) {
    val ext = MadarThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("exam_essay_section_q$questionNumber"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MadarPrimaryButton(
            text = if (pages.isEmpty()) "تصوير الإجابة" else "تصوير صفحة أخرى (${pages.size})",
            onClick = onOpenCamera,
            enabled = enabled,
            leadingIcon = Icons.Rounded.CameraAlt,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("exam_capture_essay_btn_q$questionNumber"),
        )

        if (pages.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ext.linenSurface,
                border = BorderStroke(1.dp, ext.hairline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "صوّر أوراق إجابة هذا السؤال مباشرة من الكاميرا داخل التطبيق. يمكنك التقاط أكثر من صفحة وترتيبها أو إعادة تصويرها.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp),
                )
            }
        } else {
            Text(
                text = "صفحات إجابة س $questionNumber (${pages.size})",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = ext.navyHeading,
            )

            // Horizontal thumbnail strip (uses horizontalScroll instead of LazyRow so it works safely inside MadarCard)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                pages.forEachIndexed { idx, page ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ext.linenSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .size(width = 76.dp, height = 96.dp)
                            .clickable { onPreviewPage(page) }
                            .testTag("exam_essay_thumb_${page.pageId}"),
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            EncryptedEssayAsyncImage(
                                localPath = page.localPath,
                                contentDescription = "صفحة ${idx + 1} للسؤال $questionNumber",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.Black.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(4.dp),
                            ) {
                                Text(
                                    text = "ص ${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Detailed ordered rows with preview, reorder, and delete/retake
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                pages.forEachIndexed { idx, page ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ext.linenSurface,
                        border = BorderStroke(1.dp, ext.hairline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("exam_essay_page_row_q${questionNumber}_${idx + 1}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            EncryptedEssayAsyncImage(
                                localPath = page.localPath,
                                contentDescription = "معاينة صفحة ${idx + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "صفحة ${idx + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = ext.navyHeading,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${formatFileSizeReadable(page.byteSize)} • مشفّرة محلياً",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { onPreviewPage(page) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Visibility,
                                    contentDescription = "معاينة الصفحة ${idx + 1}",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                            IconButton(
                                onClick = { onMovePage(idx, idx - 1) },
                                enabled = enabled && idx > 0,
                                modifier = Modifier.testTag("exam_essay_move_up_q${questionNumber}_${idx + 1}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = "تحريك الصفحة لأعلى",
                                )
                            }
                            IconButton(
                                onClick = { onMovePage(idx, idx + 1) },
                                enabled = enabled && idx < pages.lastIndex,
                                modifier = Modifier.testTag("exam_essay_move_down_q${questionNumber}_${idx + 1}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDownward,
                                    contentDescription = "تحريك الصفحة لأسفل",
                                )
                            }
                            IconButton(
                                onClick = { onDeletePage(page) },
                                enabled = enabled,
                                modifier = Modifier.testTag("exam_essay_delete_q${questionNumber}_${idx + 1}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "حذف الصفحة ${idx + 1}",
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

@Composable
fun EssayPagePreviewDialog(
    page: EssayAnswerPage,
    pageIndexLabel: String,
    canRetake: Boolean,
    onRetake: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f)),
        ) {
            EncryptedEssayAsyncImage(
                localPath = page.localPath,
                contentDescription = "معاينة $pageIndexLabel",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 72.dp, horizontal = 12.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = pageIndexLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "إغلاق المعاينة",
                        tint = Color.White,
                    )
                }
            }
            if (canRetake) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MadarOutlinedButton(
                        text = "إعادة التصوير",
                        onClick = onRetake,
                        leadingIcon = Icons.Rounded.CameraAlt,
                        modifier = Modifier.weight(1f),
                    )
                    MadarPrimaryButton(
                        text = "إغلاق",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
