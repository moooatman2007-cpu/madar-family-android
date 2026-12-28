package com.example.presentation.screens.announcements

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
import com.example.core.components.MadarChipOption
import com.example.core.components.MadarEditorialBand
import com.example.core.components.MadarEmptyState
import com.example.core.components.MadarEmptyVisual
import com.example.core.components.MadarFilterChips
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarSectionHeader
import com.example.core.components.MadarTopBar
import com.example.core.designsystem.MadarEditorialText
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.AnnouncementCategory
import com.example.domain.model.ScreenUiState
import com.example.presentation.state.ParentDashboardUiState

@Composable
fun AnnouncementsScreen(
    uiState: ParentDashboardUiState,
    onSelectFilters: (AnnouncementCategory?, String?) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val ext = MadarThemeTokens.colors
    val children = (uiState.children as? ScreenUiState.Success)?.data.orEmpty()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "مركز الإعلانات",
                subtitle = "أخبار المدرسين الموجهة لأبنائك فقط",
                showBack = true,
                onBackClick = onBack,
            )
        },
        modifier = Modifier.testTag("announcements_screen"),
    ) { padding ->
        MadarScreenStateView(
            state = uiState.announcements,
            onRetry = onRetry,
            emptyVisual = MadarEmptyVisual.ANNOUNCEMENTS,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) { itemsList ->
            val linkedChildIds = children.map { it.id }.toSet()
            // Never display an announcement not targeted to a linked child
            val filtered = itemsList.filter { ann ->
                val targeted = linkedChildIds.isEmpty() || ann.studentId in linkedChildIds
                val studentOk = uiState.announcementStudentFilterId == null || ann.studentId == uiState.announcementStudentFilterId
                val catOk = uiState.announcementCategoryFilter == null || ann.category == uiState.announcementCategoryFilter
                targeted && studentOk && catOk
            }
            val importantCount = filtered.count { it.category == AnnouncementCategory.IMPORTANT }

            val catOptions = buildList {
                add(MadarChipOption<AnnouncementCategory?>(null, "كل الإعلانات"))
                AnnouncementCategory.entries.forEach { add(MadarChipOption(it, it.labelAr)) }
            }
            val studentOptions = buildList {
                add(MadarChipOption<String?>(null, "كل الأبناء"))
                children.forEach { add(MadarChipOption(it.id, it.fullName)) }
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "ann_summary_band") {
                    MadarEditorialBand(
                        containerColor = if (importantCount > 0) ext.coralContainer else ext.linenSurface,
                        shape = MadarThemeTokens.shapes.asymmetricHero,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "تحديثات المجموعات الدراسية",
                                    style = MadarEditorialText.editorialIndex,
                                    color = if (importantCount > 0) ext.onCoralContainer else MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (importantCount > 0) "$importantCount إعلانات هامة بانتظار المراجعة"
                                    else "جميع إعلانات المدرسين محدثة",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ext.navyHeading,
                                )
                            }
                            Text(
                                text = "${filtered.size}",
                                style = MadarEditorialText.kpiHeroNumber,
                                color = if (importantCount > 0) ext.onCoralContainer else MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                item(key = "ann_cat_filters") {
                    MadarFilterChips(
                        options = catOptions,
                        selected = uiState.announcementCategoryFilter,
                        onSelect = { onSelectFilters(it, uiState.announcementStudentFilterId) },
                        tagPrefix = "ann_cat",
                    )
                }
                item(key = "ann_student_filters") {
                    MadarFilterChips(
                        options = studentOptions,
                        selected = uiState.announcementStudentFilterId,
                        onSelect = { onSelectFilters(uiState.announcementCategoryFilter, it) },
                        tagPrefix = "ann_student",
                    )
                }

                item(key = "ann_feed_hdr") {
                    MadarSectionHeader(
                        title = "سجل الإعلانات (${filtered.size})",
                        showRule = true,
                    )
                }

                if (filtered.isEmpty()) {
                    item {
                        MadarEmptyState(
                            title = "مفيش إعلانات جديدة دلوقتي",
                            description = "إعلانات وتنبيهات المدرسين الموجهة لأبنائك هتظهر هنا.",
                            visual = MadarEmptyVisual.ANNOUNCEMENTS,
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { ann ->
                        val tone = when (ann.category) {
                            AnnouncementCategory.IMPORTANT -> MadarBadgeTone.DANGER
                            AnnouncementCategory.EXAMS -> MadarBadgeTone.WARNING
                            AnnouncementCategory.SCHEDULE -> MadarBadgeTone.INFO
                            AnnouncementCategory.HOMEWORK -> MadarBadgeTone.NAVY
                            AnnouncementCategory.GENERAL -> MadarBadgeTone.NEUTRAL
                        }
                        val strip = when (ann.category) {
                            AnnouncementCategory.IMPORTANT -> MaterialTheme.colorScheme.error
                            AnnouncementCategory.EXAMS -> MaterialTheme.colorScheme.tertiary
                            AnnouncementCategory.SCHEDULE -> MaterialTheme.colorScheme.primary
                            AnnouncementCategory.HOMEWORK -> MaterialTheme.colorScheme.secondary
                            AnnouncementCategory.GENERAL -> null
                        }
                        MadarCard(accentStripColor = strip) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MadarBadge(text = ann.category.labelAr, tone = tone, showDot = ann.category == AnnouncementCategory.IMPORTANT)
                                Text(
                                    text = com.example.core.util.MadarDateTimeFormatter.formatDate(ann.publishedAtLabel),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = ann.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = ext.navyHeading,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${ann.teacherName} • ${ann.subjectName} • ${ann.targetGroup}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                            Spacer(Modifier.height(8.dp))
                            HorizontalDivider(color = ext.hairline)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = ann.content,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (ann.attachments.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                Surface(
                                    color = ext.linenSurface,
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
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
                                            text = ann.attachments.joinToString("، "),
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
}
