package com.example.presentation.screens.academics

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
import com.example.core.components.MadarChipOption
import com.example.core.components.MadarEditorialBand
import com.example.core.components.MadarEmptyState
import com.example.core.components.MadarEmptyVisual
import com.example.core.components.MadarFilterChips
import com.example.core.components.MadarInfoDialog
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarSearchBar
import com.example.core.components.MadarSectionHeader
import com.example.core.components.MadarTopBar
import com.example.core.designsystem.MadarEditorialText
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.HomeworkStatus
import com.example.domain.model.HomeworkTask
import com.example.domain.model.ScreenUiState
import com.example.presentation.state.ParentDashboardUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeworkScreen(
    uiState: ParentDashboardUiState,
    onSelectCategory: (HomeworkStatus) -> Unit,
    onSelectStudentFilter: (String?) -> Unit,
    onSelectTeacherFilter: (String?) -> Unit,
    onSearchChange: (String) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val ext = MadarThemeTokens.colors
    var selectedTask by remember { mutableStateOf<HomeworkTask?>(null) }
    val children = (uiState.children as? ScreenUiState.Success)?.data.orEmpty()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "الواجبات المدرسية",
                subtitle = "لوحة مهام جميع الأبناء والمدرسين",
                showBack = true,
                onBackClick = onBack,
            )
        },
        modifier = Modifier.testTag("homework_screen"),
    ) { padding ->
        MadarScreenStateView(
            state = uiState.homework,
            onRetry = onRetry,
            emptyVisual = MadarEmptyVisual.HOMEWORK,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding(),
        ) { tasks ->
            val urgentCount = tasks.count { it.status == HomeworkStatus.TODAY || it.status == HomeworkStatus.OVERDUE }
            val completedCount = tasks.count { it.status == HomeworkStatus.COMPLETED }
            val upcomingCount = tasks.count { it.status == HomeworkStatus.UPCOMING }

            val categoryOptions = HomeworkStatus.entries.map { status ->
                val count = if (status == HomeworkStatus.ALL) tasks.size else tasks.count { it.status == status }
                MadarChipOption(status, status.labelAr, badgeCount = count)
            }

            val studentOptions = buildList {
                add(MadarChipOption<String?>(null, "كل الأبناء"))
                children.forEach { add(MadarChipOption(it.id, it.fullName)) }
            }

            val availableTeachers = uiState.allTeachers.filter {
                uiState.homeworkStudentFilterId == null || it.studentId == uiState.homeworkStudentFilterId
            }
            val teacherOptions = buildList {
                add(MadarChipOption<String?>(null, "كل المدرسين"))
                availableTeachers.forEach { add(MadarChipOption(it.id, "${it.subjectName} • ${it.teacherName}")) }
            }

            val filtered = tasks.filter { task ->
                val catOk = uiState.homeworkCategory == HomeworkStatus.ALL || task.status == uiState.homeworkCategory
                val studentOk = uiState.homeworkStudentFilterId == null || task.studentId == uiState.homeworkStudentFilterId
                val teacherOk = uiState.homeworkTeacherFilterId == null || task.teacherId == uiState.homeworkTeacherFilterId
                val queryOk = uiState.homeworkSearch.isBlank() ||
                    task.title.contains(uiState.homeworkSearch, ignoreCase = true) ||
                    task.subjectName.contains(uiState.homeworkSearch, ignoreCase = true) ||
                    task.teacherName.contains(uiState.homeworkSearch, ignoreCase = true)
                catOk && studentOk && teacherOk && queryOk
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "hw_editorial_spotlight") {
                    MadarEditorialBand(
                        containerColor = if (urgentCount > 0) ext.citrusContainer else ext.linenSurface,
                        shape = MadarThemeTokens.shapes.hairlineBlock,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (urgentCount > 0) "$urgentCount مهام عاجلة أو متأخرة" else "لا توجد مهام عاجلة اليوم",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ext.navyHeading,
                                )
                                Text(
                                    text = "$upcomingCount قادمة • $completedCount منجزة من أصل ${tasks.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = "${tasks.size}",
                                style = MadarEditorialText.kpiMediumNumber,
                                color = if (urgentCount > 0) ext.onCitrusContainer else MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                item(key = "hw_search") {
                    MadarSearchBar(
                        query = uiState.homeworkSearch,
                        onQueryChange = onSearchChange,
                        placeholder = "ابحث بعنوان الواجب أو المادة أو المدرس...",
                        tag = "homework_search_bar",
                    )
                }

                item(key = "hw_categories") {
                    MadarFilterChips(
                        options = categoryOptions,
                        selected = uiState.homeworkCategory,
                        onSelect = onSelectCategory,
                        tagPrefix = "hw_cat",
                    )
                }

                item(key = "hw_student_teacher_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MadarFilterChips(
                            options = studentOptions,
                            selected = uiState.homeworkStudentFilterId,
                            onSelect = onSelectStudentFilter,
                            tagPrefix = "hw_student",
                        )
                        MadarFilterChips(
                            options = teacherOptions,
                            selected = uiState.homeworkTeacherFilterId,
                            onSelect = onSelectTeacherFilter,
                            tagPrefix = "hw_teacher",
                        )
                    }
                }

                if (filtered.isEmpty()) {
                    item(key = "hw_empty") {
                        MadarEmptyState(
                            title = "مفيش واجبات دلوقتي، يوم هادي ✨",
                            description = "أي واجبات جديدة من المدرسين هتظهر هنا تلقائيًا.",
                            visual = MadarEmptyVisual.HOMEWORK,
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { task ->
                        val accent = ext.teacherAccentAt(task.accentIndex)
                        val tone = when (task.status) {
                            HomeworkStatus.TODAY -> MadarBadgeTone.WARNING
                            HomeworkStatus.UPCOMING -> MadarBadgeTone.INFO
                            HomeworkStatus.COMPLETED -> MadarBadgeTone.POSITIVE
                            HomeworkStatus.OVERDUE -> MadarBadgeTone.DANGER
                            HomeworkStatus.ALL -> MadarBadgeTone.NEUTRAL
                        }
                        MadarCard(
                            onClick = { selectedTask = task },
                            accentStripColor = accent,
                            modifier = Modifier.testTag("homework_card_${task.id}"),
                        ) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                MadarBadge(text = task.status.labelAr, tone = tone, showDot = true)
                                MadarBadge(text = task.studentName, tone = MadarBadgeTone.NEUTRAL)
                                Row(
                                    modifier = Modifier.align(Alignment.CenterVertically),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = com.example.core.util.MadarDateTimeFormatter.formatDate(task.dueDateLabel),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = ext.navyHeading,
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(accent),
                                )
                                Text(
                                    text = "${task.subjectName} • ${task.teacherName}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = accent,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = task.shortDescription,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (task.attachments.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                HorizontalDivider(color = ext.hairline)
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    color = ext.linenSurface,
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.AttachFile,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Text(
                                            text = "${task.attachments.size} مرفقات مرفوعة مع الواجب",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary,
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

    selectedTask?.let { task ->
        val details = buildString {
            appendLine("الطالب: ${task.studentName}")
            appendLine("المادة والمدرس: ${task.subjectName} • ${task.teacherName}")
            appendLine("تاريخ الإضافة: ${com.example.core.util.MadarDateTimeFormatter.formatDate(task.createdAtLabel)}")
            appendLine("موعد الاستحقاق: ${com.example.core.util.MadarDateTimeFormatter.formatDate(task.dueDateLabel)}")
            appendLine("الحالة: ${task.status.labelAr}")
            appendLine()
            appendLine("التعليمات:")
            appendLine(task.instructions)
            if (task.attachments.isNotEmpty()) {
                appendLine()
                appendLine("المرفقات: ${task.attachments.joinToString("، ")}")
            }
            if (!task.supportsSubmission) {
                appendLine()
                appendLine("ملاحظة: رفع التسليم الإلكتروني يعتمد على تفعيل بوابة الطالب والربط بالخادم.")
            }
        }
        MadarInfoDialog(
            title = task.title,
            message = details.trim(),
            onDismiss = { selectedTask = null },
        )
    }
}
