package com.example.presentation.screens.student

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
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
import com.example.core.audio.formatDurationMmSs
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
import com.example.domain.model.OnlineRecitation
import com.example.domain.model.OnlineRecitationResult
import com.example.domain.model.OnlineRecitationStatus
import com.example.domain.model.ScreenUiState
import androidx.compose.ui.graphics.Color
import com.example.presentation.screens.student.cosmic.CosmicBackground
import com.example.presentation.screens.student.cosmic.StudentCosmicTheme
import com.example.presentation.state.StudentDashboardUiState

private enum class RecitationFilter(val label: String) {
    ALL("الكل"),
    AVAILABLE("متاحة للتسميع"),
    PENDING("قيد المراجعة"),
    APPROVED("معتمدة"),
}

@Composable
fun StudentOnlineRecitationsScreen(
    uiState: StudentDashboardUiState,
    onOpenStudio: (String) -> Unit,
    onRefresh: () -> Unit,
    onDismissNotice: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val ext = MadarThemeTokens.colors
    var selectedFilter by remember { mutableStateOf(RecitationFilter.ALL) }

    StudentCosmicTheme {
        CosmicBackground(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    MadarTopBar(
                title = "تسميع أونلاين",
                subtitle = "استوديو التسميع الصوتي وملاحظات المعلم",
                showBack = true,
                onBackClick = onBack,
                actions = {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("online_recitations_refresh_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "تحديث مهام التسميع",
                        )
                    }
                },
            )
        },
        modifier = Modifier.testTag("student_online_recitations_screen"),
    ) { padding ->
        MadarScreenStateView(
            state = uiState.onlineRecitations,
            onRetry = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) { recitations ->
            val availableCount = recitations.count {
                it.effectiveStatus == OnlineRecitationStatus.NOT_RECORDED ||
                    it.effectiveStatus == OnlineRecitationStatus.IN_PROGRESS ||
                    it.effectiveStatus == OnlineRecitationStatus.VOID
            }
            val pendingCount = recitations.count { it.effectiveStatus == OnlineRecitationStatus.RECORDED }
            val approvedCount = recitations.count { it.effectiveStatus == OnlineRecitationStatus.APPROVED }

            val approvedResults = (uiState.onlineRecitationResults as? ScreenUiState.Success)
                ?.data.orEmpty().filter { it.isApproved }

            val filtered = remember(recitations, selectedFilter) {
                when (selectedFilter) {
                    RecitationFilter.ALL -> recitations
                    RecitationFilter.AVAILABLE -> recitations.filter {
                        it.effectiveStatus == OnlineRecitationStatus.NOT_RECORDED ||
                            it.effectiveStatus == OnlineRecitationStatus.IN_PROGRESS ||
                            it.effectiveStatus == OnlineRecitationStatus.VOID
                    }
                    RecitationFilter.PENDING -> recitations.filter {
                        it.effectiveStatus == OnlineRecitationStatus.RECORDED
                    }
                    RecitationFilter.APPROVED -> recitations.filter {
                        it.effectiveStatus == OnlineRecitationStatus.APPROVED
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("student_online_recitations_list"),
                contentPadding = PaddingValues(
                    horizontal = com.example.presentation.screens.student.cosmic.CosmicDimensions.ScreenHorizontalPadding,
                    vertical = com.example.presentation.screens.student.cosmic.CosmicDimensions.CardGap,
                ),
                verticalArrangement = Arrangement.spacedBy(com.example.presentation.screens.student.cosmic.CosmicDimensions.CardGap),
            ) {
                item(key = "recitations_overview_band") {
                    MadarEditorialBand(shape = MadarThemeTokens.shapes.asymmetricHero) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "مهام التسميع الصوتي",
                                    style = MadarEditorialText.editorialIndex,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "$availableCount متاحة • $pendingCount قيد المراجعة • $approvedCount معتمدة",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ext.navyHeading,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "سجّل بصوت واضح حتى 15 دقيقة. تبقى درجتك وملاحظة المعلم مخفية حتى الاعتماد.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }
                }

                item(key = "recitations_filter_chips") {
                    MadarFilterChips(
                        options = RecitationFilter.entries.map {
                            MadarChipOption(it, it.label)
                        },
                        selected = selectedFilter,
                        onSelect = { selectedFilter = it },
                    )
                }

                if (filtered.isEmpty()) {
                    item(key = "recitations_empty_filter") {
                        MadarEmptyState(
                            title = if (recitations.isEmpty()) {
                                "لا توجد مهام تسميع متاحة"
                            } else {
                                "لا توجد مهام ضمن هذا التصنيف"
                            },
                            description = if (recitations.isEmpty()) {
                                "عندما ينشر معلمك مهمة تسميع أونلاين ستظهر هنا لبدء التسجيل الصوتي."
                            } else {
                                "اختر تصنيفاً آخر أو حدّث القائمة."
                            },
                            actionLabel = "تحديث القائمة",
                            onActionClick = onRefresh,
                        )
                    }
                } else {
                    item(key = "recitations_list_hdr") {
                        MadarSectionHeader(
                            title = "${selectedFilter.label} (${filtered.size})",
                            showRule = true,
                        )
                    }
                    items(filtered, key = { it.targetId }) { recitation ->
                        val hasLocalDraft = remember(recitation.targetId, uiState.boundStudentId) {
                            if (uiState.boundStudentId.isNotBlank()) {
                                OnlineAttemptPersistence.loadRecitationDraft(
                                    context,
                                    uiState.boundStudentId,
                                    recitation.targetId,
                                )?.localAudioPath != null
                            } else false
                        }
                        OnlineRecitationCard(
                            recitation = recitation,
                            hasLocalDraft = hasLocalDraft,
                            onOpenStudio = { onOpenStudio(recitation.targetId) },
                        )
                    }
                }

                if (approvedResults.isNotEmpty() && selectedFilter != RecitationFilter.PENDING) {
                    item(key = "recitations_approved_results_hdr") {
                        MadarSectionHeader(
                            title = "سجل النتائج المعتمدة (${approvedResults.size})",
                            overline = "معتمدة من المعلم",
                            showRule = true,
                        )
                    }
                    items(approvedResults, key = { "res_${it.attemptId}" }) { result ->
                        ApprovedRecitationResultCard(result = result)
                    }
                }
            }
        }
    }

            uiState.onlineRecitationError?.let { err ->
                MadarInfoDialog(
                    title = "تنبيه التسميع",
                    message = err,
                    onDismiss = onDismissNotice,
                )
            }
        }
    }
}

@Composable
private fun OnlineRecitationCard(
    recitation: OnlineRecitation,
    hasLocalDraft: Boolean,
    onOpenStudio: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    val status = recitation.effectiveStatus
    val badgeTone = when (status) {
        OnlineRecitationStatus.APPROVED -> MadarBadgeTone.POSITIVE
        OnlineRecitationStatus.RECORDED -> MadarBadgeTone.WARNING
        OnlineRecitationStatus.IN_PROGRESS -> MadarBadgeTone.NAVY
        OnlineRecitationStatus.VOID -> MadarBadgeTone.DANGER
        OnlineRecitationStatus.NOT_RECORDED -> MadarBadgeTone.NAVY
    }
    val nowMillis = remember { System.currentTimeMillis() }
    val canStart = recitation.canStartAt(nowMillis) || hasLocalDraft

    // Strictly gated score & teacher note — NEVER shown before APPROVED
    val visibleScore = recitation.visibleScore
    val visibleNote = recitation.visibleTeacherNote

    val ctaLabel = when {
        hasLocalDraft -> "متابعة رفع التسجيل المحفوظ"
        status == OnlineRecitationStatus.APPROVED -> "عرض تفاصيل التسميع"
        status == OnlineRecitationStatus.RECORDED -> "تم التسليم • بانتظار المراجعة"
        status == OnlineRecitationStatus.VOID -> "إعادة التسميع في الاستوديو"
        status == OnlineRecitationStatus.IN_PROGRESS -> "متابعة التسجيل"
        canStart -> "افتح استوديو التسميع"
        recitation.isUpcomingAt(nowMillis) -> "لم يبدأ بعد"
        recitation.isExpiredAt(nowMillis) -> "انتهت فترة التسميع"
        else -> "عرض التفاصيل"
    }

    MadarCard(
        accentStripColor = when (status) {
            OnlineRecitationStatus.APPROVED -> MaterialTheme.colorScheme.secondary
            OnlineRecitationStatus.RECORDED -> MaterialTheme.colorScheme.tertiary
            OnlineRecitationStatus.VOID -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
        },
        modifier = Modifier.testTag("online_recitation_card_${recitation.targetId}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = recitation.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ext.navyHeading,
                )
                val meta = listOf(recitation.teacherName, recitation.subjectName)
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
            MadarBadge(text = status.labelAr, tone = badgeTone)
        }

        if (recitation.contentReference.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ext.linenSurface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "المقرر: ${recitation.contentReference}",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.navyHeading,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = ext.hairline)
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RecitationMetaPill(
                label = "الدرجة النهائية",
                value = formatExamNum(recitation.maxScore),
                modifier = Modifier.weight(1f),
            )
            RecitationMetaPill(
                label = "المحاولات",
                value = "${recitation.attemptsCount} / ${recitation.maxAttempts}",
                modifier = Modifier.weight(1f),
            )
            if (recitation.durationSeconds != null && recitation.durationSeconds > 0) {
                RecitationMetaPill(
                    label = "مدة التسجيل",
                    value = formatDurationMmSs(recitation.durationSeconds),
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (!recitation.startsAt.isNullOrBlank()) {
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
                    text = "البداية: ${formatIsoDisplay(recitation.startsAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (!recitation.endsAt.isNullOrBlank()) {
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
                    text = "النهاية: ${formatIsoDisplay(recitation.endsAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (hasLocalDraft) {
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "لديك تسجيل محفوظ محلياً على هذا الجهاز بانتظار الرفع والتأكيد.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                )
            }
        }

        if (status == OnlineRecitationStatus.APPROVED && visibleScore != null) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("recitation_approved_score_${recitation.targetId}"),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
                            text = "${formatExamNum(visibleScore)} / ${formatExamNum(recitation.maxScore)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    if (visibleNote != null) {
                        Text(
                            text = "ملاحظة المعلم: $visibleNote",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.testTag("recitation_approved_note_${recitation.targetId}"),
                        )
                    }
                }
            }
        } else if (status == OnlineRecitationStatus.RECORDED) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "تم تسليم التسجيل. ستظهر الدرجة وملاحظة المعلم بعد المراجعة والاعتماد.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("recitation_hidden_score_notice_${recitation.targetId}"),
            )
        } else if (status == OnlineRecitationStatus.VOID) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "أُعيد فتح هذه المحاولة أو أُلغيت. يمكنك تسجيل تسميع جديد الآن.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Spacer(Modifier.height(12.dp))
        if (canStart && status != OnlineRecitationStatus.RECORDED && status != OnlineRecitationStatus.APPROVED) {
            MadarPrimaryButton(
                text = ctaLabel,
                onClick = onOpenStudio,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_recitation_studio_btn_${recitation.targetId}"),
            )
        } else {
            MadarOutlinedButton(
                text = ctaLabel,
                onClick = onOpenStudio,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("view_recitation_studio_btn_${recitation.targetId}"),
            )
        }
    }
}

@Composable
private fun ApprovedRecitationResultCard(result: OnlineRecitationResult) {
    if (!result.isApproved) return
    val ext = MadarThemeTokens.colors
    MadarCard(
        accentStripColor = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.testTag("student_approved_recitation_result_${result.attemptId}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = result.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = ext.navyHeading,
                )
                val meta = listOf(result.teacherName, result.subjectName)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            MadarBadge(
                text = "${formatExamNum(result.score)} / ${formatExamNum(result.maxScore)}",
                tone = MadarBadgeTone.POSITIVE,
            )
        }
        val note = result.teacherNote?.takeIf { it.isNotBlank() }
        if (note != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "ملاحظة المعلم: $note",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RecitationMetaPill(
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
