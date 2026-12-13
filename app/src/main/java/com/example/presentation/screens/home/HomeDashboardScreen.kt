package com.example.presentation.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Grading
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarAvatar
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
import com.example.core.components.Madar3DIcon
import com.example.core.components.MadarEditorialBand
import com.example.core.components.MadarProgressIndicator
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarSectionHeader
import com.example.core.components.MadarStudentCard
import com.example.core.components.MadarTeacherCard
import com.example.core.components.MadarTextButton
import com.example.core.designsystem.MadarEditorialText
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.ActivityEvent
import com.example.domain.model.ExamStatus
import com.example.domain.model.HomeworkStatus
import com.example.domain.model.NotificationDestination
import com.example.domain.model.ScreenUiState
import com.example.domain.model.UpcomingScheduleItem
import com.example.domain.model.TrackingStatus
import com.example.presentation.state.ParentDashboardUiState

private data class QuickActionItem(
    val title: String,
    val icon: ImageVector,
    val tag: String,
    val onClick: () -> Unit,
)

@Composable
fun HomeDashboardScreen(
    uiState: ParentDashboardUiState,
    isPreviewMode: Boolean,
    onSelectChild: (String) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenChildren: () -> Unit,
    onOpenChildProfile: (String) -> Unit,
    onOpenTeacherDetails: (String, String) -> Unit,
    onOpenAllTeachers: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenHomework: () -> Unit,
    onOpenExams: (String) -> Unit,
    onOpenAttendance: (String) -> Unit,
    onOpenPayments: () -> Unit,
    onOpenAnnouncements: () -> Unit,
    onOpenLinkChild: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = MadarThemeTokens.colors
    val parentName = (uiState.parentAccount as? ScreenUiState.Success)?.data?.fullName ?: "ولي الأمر"
    val selectedChild = uiState.selectedChild
    val familyChildren = (uiState.children as? ScreenUiState.Success)?.data.orEmpty()
    val childrenCount = familyChildren.size
    val familyTeacherCount = familyChildren.sumOf { it.teachersCount }
    val familyPendingHomeworkCount = familyChildren.sumOf { it.pendingHomeworkCount }
    val familyUpcomingExamCount = familyChildren.sumOf { it.upcomingExamsCount }
    val familyAttentionCount = familyChildren.count { it.trackingStatus == TrackingStatus.NEEDS_ATTENTION }
    val familyPulseTitle = when {
        familyAttentionCount > 0 -> "فيه أبناء محتاجين متابعة"
        familyPendingHomeworkCount > 0 -> "في واجبات تنتظر المتابعة"
        familyUpcomingExamCount > 0 -> "استعدوا للاختبارات القادمة"
        else -> "لا توجد تنبيهات متابعة حالية"
    }
    val familyPulseDescription = when {
        familyAttentionCount > 0 -> "$familyAttentionCount من ${familyChildren.size} أبناء لديهم مؤشرات غياب تستحق المراجعة."
        familyPendingHomeworkCount > 0 -> "هناك $familyPendingHomeworkCount واجبًا مطلوبًا عبر المدرسين المرتبطين."
        familyUpcomingExamCount > 0 -> "هناك $familyUpcomingExamCount اختبارات قادمة عبر مدرسي الأسرة."
        else -> "المؤشرات المعروضة مبنية على السجلات التي وصلت من المدرسين."
    }
    val familyPulseColor = when {
        familyAttentionCount > 0 -> ext.coralContainer
        familyPendingHomeworkCount > 0 -> ext.citrusContainer
        else -> ext.mintContainer
    }
    val familyPulseTextColor = when {
        familyAttentionCount > 0 -> ext.onCoralContainer
        familyPendingHomeworkCount > 0 -> ext.onCitrusContainer
        else -> ext.onMintContainer
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("home_dashboard_screen"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        // 1. Editorial Parent Masthead
        item(key = "header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        MadarAvatar(name = parentName, accentIndex = 0, size = 48.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (childrenCount > 0) "متابعة $childrenCount أبناء • حساب موحد" else "متابعة عائلية شاملة",
                                style = MadarEditorialText.editorialIndex,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "مرحبًا، $parentName",
                                style = MaterialTheme.typography.titleLarge,
                                color = ext.navyHeading,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (isPreviewMode) {
                                Spacer(Modifier.height(4.dp))
                                MadarBadge(text = "وضع المعاينة", tone = MadarBadgeTone.INFO, showDot = true)
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ext.linenSurface,
                        border = BorderStroke(1.dp, ext.hairline),
                    ) {
                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier.testTag("home_notifications_button"),
                        ) {
                            BadgedBox(
                                badge = {
                                    if (uiState.unreadNotificationsCount > 0) {
                                        Badge(containerColor = MaterialTheme.colorScheme.error) {
                                            Text(uiState.unreadNotificationsCount.toString())
                                        }
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Notifications,
                                    contentDescription = "مركز الإشعارات",
                                    tint = ext.navyHeading,
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = ext.hairline)
            }
        }

        // 2. Signature Children Switcher
        item(key = "children_selector") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MadarSectionHeader(
                    overline = "01 • العائلة",
                    title = "الأبناء المرتبطون",
                    subtitle = "اختر الابن لتحديث السجل والمدرسين فورًا",
                    actionLabel = "ربط ابن",
                    onActionClick = onOpenLinkChild,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )

                MadarScreenStateView(
                    state = uiState.children,
                    onRetry = onRetry,
                    onEmptyAction = onOpenLinkChild,
                ) { children ->
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(children, key = { it.id }) { child ->
                            MadarStudentCard(
                                student = child,
                                onClick = { onSelectChild(child.id) },
                                isCompactSelector = true,
                                isSelected = child.id == selectedChild?.id,
                                modifier = Modifier.width(214.dp),
                            )
                        }
                        item(key = "add_child_tile") {
                            Surface(
                                onClick = onOpenLinkChild,
                                shape = RoundedCornerShape(16.dp),
                                color = ext.linenSurface,
                                border = BorderStroke(1.dp, ext.hairlineStrong),
                                modifier = Modifier
                                    .width(134.dp)
                                    .height(114.dp)
                                    .testTag("home_add_child_card"),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "إضافة ابن",
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "ربط ابن / مدرس",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ext.navyHeading,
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

        if (familyChildren.isNotEmpty()) {
            // Family-wide signal across every linked child and teacher, not only the selected child.
            item(key = "family_learning_pulse") {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MadarSectionHeader(
                        overline = "02 • رؤية الأسرة",
                        title = "نبض الأسرة",
                        subtitle = "صورة موحدة لمتابعة الأبناء عبر جميع المدرسين",
                    )
                    MadarEditorialBand(
                        modifier = Modifier.testTag("family_learning_pulse"),
                        containerColor = familyPulseColor,
                        shape = MadarThemeTokens.shapes.asymmetricHero,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    text = familyPulseTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = familyPulseTextColor,
                                )
                                Text(
                                    text = familyPulseDescription,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = familyPulseTextColor,
                                )
                            }
                            Madar3DIcon(
                                imageVector = Icons.Rounded.FamilyRestroom,
                                contentDescription = "مؤشر متابعة الأسرة",
                                size = 46.dp,
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = familyPulseTextColor.copy(alpha = 0.22f),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = familyChildren.size.toString(),
                                    style = MadarEditorialText.kpiHeroNumber,
                                    color = familyPulseTextColor,
                                )
                                Text("أبناء", style = MaterialTheme.typography.labelSmall, color = familyPulseTextColor)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = familyTeacherCount.toString(),
                                    style = MadarEditorialText.kpiHeroNumber,
                                    color = familyPulseTextColor,
                                )
                                Text("روابط مدرسين", style = MaterialTheme.typography.labelSmall, color = familyPulseTextColor)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = familyPendingHomeworkCount.toString(),
                                    style = MadarEditorialText.kpiHeroNumber,
                                    color = familyPulseTextColor,
                                )
                                Text("واجبات", style = MaterialTheme.typography.labelSmall, color = familyPulseTextColor)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = familyUpcomingExamCount.toString(),
                                    style = MadarEditorialText.kpiHeroNumber,
                                    color = familyPulseTextColor,
                                )
                                Text("اختبارات قادمة", style = MaterialTheme.typography.labelSmall, color = familyPulseTextColor)
                            }
                        }
                    }
                }
            }
        }

        if (familyChildren.isNotEmpty()) {
            item(key = "weekly_family_report") {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .testTag("weekly_family_report"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MadarSectionHeader(
                        overline = "03 • تقرير الأسرة",
                        title = "حصاد آخر 7 أيام",
                        subtitle = "مقارنة أسبوعية من سجلات الحضور والواجبات والاختبارات الفعلية",
                    )
                    MadarScreenStateView(
                        state = uiState.weeklyInsights,
                        onRetry = onRetry,
                    ) { insights ->
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            insights.forEach { insight ->
                                MadarCard(
                                    onClick = { onOpenChildProfile(insight.studentId) },
                                    modifier = Modifier.testTag("weekly_insight_${insight.studentId}"),
                                    shape = MadarThemeTokens.shapes.editorialCard,
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(
                                                text = insight.studentName,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = ext.navyHeading,
                                            )
                                            Text(
                                                text = if (insight.hasEnoughData) {
                                                    "${insight.attendanceSessions} حصص • ${insight.presentSessions} حضور • ${insight.absentSessions} غياب • ${insight.lateSessions} تأخير"
                                                } else {
                                                    "لا توجد سجلات كافية خلال آخر 7 أيام بعد."
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Madar3DIcon(
                                            imageVector = Icons.Rounded.School,
                                            contentDescription = "التقرير الأسبوعي للطالب",
                                            size = 38.dp,
                                            tone = if (insight.priorityMessage != null) MadarBadgeTone.WARNING else MadarBadgeTone.POSITIVE,
                                        )
                                    }
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        color = ext.hairline,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "${insight.homeworkCompleted}/${insight.homeworkAssigned}",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = ext.navyHeading,
                                            )
                                            Text("واجبات منجزة", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = insight.overdueHomework.toString(),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = if (insight.overdueHomework > 0) ext.onCoralContainer else ext.navyHeading,
                                            )
                                            Text("متأخرة", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = insight.averageScorePercent?.let { "${String.format(java.util.Locale.US, "%.1f", it)}%" } ?: "—",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = ext.navyHeading,
                                            )
                                            Text("متوسط الاختبارات", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    val trendLabel = when {
                                        insight.progressDeltaPercent == null -> "لا توجد درجات كافية للمقارنة بالأسبوع السابق"
                                        insight.progressDeltaPercent >= 0.5 -> "تحسن +${String.format(java.util.Locale.US, "%.1f", insight.progressDeltaPercent)} نقطة مئوية"
                                        insight.progressDeltaPercent <= -0.5 -> "تراجع ${String.format(java.util.Locale.US, "%.1f", insight.progressDeltaPercent)} نقطة مئوية"
                                        else -> "المستوى مستقر مقارنة بالأسبوع السابق"
                                    }
                                    Text(
                                        text = trendLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = when {
                                            insight.progressDeltaPercent == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                            insight.progressDeltaPercent >= 0.5 -> ext.onMintContainer
                                            insight.progressDeltaPercent <= -0.5 -> ext.onCoralContainer
                                            else -> ext.navyHeading
                                        },
                                        modifier = Modifier.padding(top = 9.dp),
                                    )
                                    insight.priorityMessage?.let { priority ->
                                        Spacer(Modifier.height(6.dp))
                                        MadarBadge(text = priority, tone = MadarBadgeTone.WARNING, showDot = true)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectedChild != null) {
            // 3. Asymmetric Daily Editorial Brief (Replaces 4 identical stat cards)
            item(key = "daily_summary") {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MadarSectionHeader(
                        overline = "02 • حالة اليوم",
                        title = "ملخص ${selectedChild.fullName}",
                        subtitle = "${selectedChild.gradeLevel} • ${selectedChild.schoolName}",
                        actionLabel = "الملف الكامل",
                        onActionClick = { onOpenChildProfile(selectedChild.id) },
                    )

                    // Primary Focal Hero: Attendance & Absence Split
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            onClick = { onOpenAttendance(selectedChild.id) },
                            shape = MadarThemeTokens.shapes.asymmetricHero,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ext.hairlineStrong),
                            modifier = Modifier
                                .weight(1.35f)
                                .fillMaxHeight()
                                .testTag("summary_attendance_card"),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.secondary),
                                    )
                                    Text(
                                        text = "حضور اليوم",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = if (selectedChild.todayAttendanceLabel.contains("حاضر")) "حاضر" else "مجدول",
                                    style = MadarEditorialText.kpiHeroNumber,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = selectedChild.todayAttendanceLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        val noAbsence = selectedChild.absenceCountThisMonth == 0
                        Surface(
                            onClick = { onOpenAttendance(selectedChild.id) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (noAbsence) ext.mintContainer else ext.coralContainer,
                            border = BorderStroke(1.dp, if (noAbsence) ext.mintBorder else ext.coralBorder),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("summary_absence_card"),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "الغياب",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (noAbsence) ext.onMintContainer else ext.onCoralContainer,
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.EventBusy,
                                        contentDescription = null,
                                        tint = if (noAbsence) ext.onMintContainer else ext.onCoralContainer,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Text(
                                    text = selectedChild.absenceCountThisMonth.toString(),
                                    style = MadarEditorialText.kpiHeroNumber,
                                    color = if (noAbsence) ext.onMintContainer else ext.onCoralContainer,
                                )
                                Text(
                                    text = if (noAbsence) "التزام كامل هذا الشهر" else "مسجل بعذر/ملاحظة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (noAbsence) ext.onMintContainer else ext.onCoralContainer,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    // Secondary Ruled Action Strip: Homework & Exams
                    MadarEditorialBand {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onOpenHomework)
                                    .padding(4.dp)
                                    .testTag("summary_homework_card"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selectedChild.pendingHomeworkCount > 0) ext.citrusContainer else ext.mintContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Assignment,
                                        contentDescription = null,
                                        tint = if (selectedChild.pendingHomeworkCount > 0) ext.onCitrusContainer else ext.onMintContainer,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                                Column {
                                    Text(
                                        text = "${selectedChild.pendingHomeworkCount} واجبات",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ext.navyHeading,
                                    )
                                    Text(
                                        text = "مهام مطلوبة",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(ext.hairlineStrong),
                            )

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onOpenExams(selectedChild.id) }
                                    .padding(4.dp)
                                    .testTag("summary_exams_card"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(ext.infoContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Quiz,
                                        contentDescription = null,
                                        tint = ext.onInfoContainer,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                                Column {
                                    Text(
                                        text = "${selectedChild.upcomingExamsCount} اختبارات",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ext.navyHeading,
                                    )
                                    Text(
                                        text = "مواعيد قادمة",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Quick Actions Strip
            item(key = "quick_actions") {
                val actions = listOf(
                    QuickActionItem("ملف الأبناء", Icons.Rounded.FamilyRestroom, "qa_children", onOpenChildren),
                    QuickActionItem("جدول الحصص", Icons.Rounded.CalendarMonth, "qa_schedule", onOpenSchedule),
                    QuickActionItem("الواجبات", Icons.Rounded.Assignment, "qa_homework", onOpenHomework),
                    QuickActionItem("النتائج", Icons.Rounded.Grading, "qa_exams") { onOpenExams(selectedChild.id) },
                    QuickActionItem("المدفوعات", Icons.Rounded.Payments, "qa_payments", onOpenPayments),
                    QuickActionItem("المدرسون", Icons.Rounded.School, "qa_teachers", onOpenAllTeachers),
                )
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MadarSectionHeader(
                        title = "إجراءات سريعة",
                        actionLabel = "الإعلانات",
                        onActionClick = onOpenAnnouncements,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        actions.chunked(3).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowItems.forEach { action ->
                                    Surface(
                                        onClick = action.onClick,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag(action.tag),
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, ext.hairline),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(7.dp),
                                        ) {
                                            Madar3DIcon(
                                                imageVector = action.icon,
                                                size = 38.dp,
                                                tone = MadarBadgeTone.INFO,
                                                contentDescription = action.title,
                                            )
                                            Text(
                                                text = action.title,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = ext.navyHeading,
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
            }

            // 5. Independent Teachers of Selected Child
            item(key = "selected_child_teachers") {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MadarSectionHeader(
                        overline = "03 • المدرسون",
                        title = "مدرسو ${selectedChild.fullName}",
                        subtitle = "${selectedChild.teachersCount} مدرسين مرتبطين بشكل مستقل",
                        actionLabel = "كل المدرسين",
                        onActionClick = onOpenAllTeachers,
                        showRule = true,
                    )
                    MadarScreenStateView(
                        state = uiState.selectedChildTeachers,
                        onRetry = onRetry,
                    ) { teachers ->
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            teachers.forEach { teacher ->
                                MadarTeacherCard(
                                    teacher = teacher,
                                    onClick = { onOpenTeacherDetails(selectedChild.id, teacher.id) },
                                )
                            }
                        }
                    }
                }
            }

            // 6. Academic Overview Band (Factual only — no fabricated GPA)
            item(key = "academic_overview") {
                val examsList = (uiState.exams as? ScreenUiState.Success)?.data.orEmpty()
                val gradedCount = examsList.count { it.status == ExamStatus.GRADED }
                val homeworkList = (uiState.homework as? ScreenUiState.Success)?.data.orEmpty()
                    .filter { it.studentId == selectedChild.id }
                val completedHw = homeworkList.count { it.status == HomeworkStatus.COMPLETED }
                val totalHw = homeworkList.size

                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MadarSectionHeader(
                        overline = "04 • الأداء الفعلي",
                        title = "النظرة الأكاديمية المتاحة",
                        subtitle = "ملخص من السجلات المرصودة فعليًا لكل مادة",
                        showRule = true,
                    )
                    MadarEditorialBand(containerColor = MaterialTheme.colorScheme.surface) {
                        if (totalHw == 0 && gradedCount == 0) {
                            Text(
                                text = "لم تُرصد واجبات أو نتائج اختبارات كافية بعد لعرض ملخص التقدم.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            if (totalHw > 0) {
                                MadarProgressIndicator(
                                    progress = completedHw.toFloat() / totalHw.toFloat(),
                                    label = "إنجاز الواجبات المسجلة",
                                    valueLabel = "$completedHw من $totalHw",
                                )
                                Spacer(Modifier.height(14.dp))
                                HorizontalDivider(color = ext.hairline)
                                Spacer(Modifier.height(12.dp))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "الاختبارات المرصودة",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                MadarBadge(
                                    text = if (gradedCount > 0) "$gradedCount اختبارات مرصودة" else "بانتظار الرصد",
                                    tone = MadarBadgeTone.INFO,
                                    showDot = true,
                                )
                            }
                        }
                    }
                }
            }

            // 7. Upcoming Schedule Timeline
            item(key = "upcoming_schedule") {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MadarSectionHeader(
                        overline = "05 • الجدول القادم",
                        title = "أقرب الحصص والاختبارات",
                        actionLabel = "الجدول الكامل",
                        onActionClick = onOpenSchedule,
                        showRule = true,
                    )
                    MadarScreenStateView(
                        state = uiState.upcomingItems,
                        onRetry = onRetry,
                    ) { upcoming ->
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            upcoming.forEach { item ->
                                UpcomingScheduleCard(
                                    item = item,
                                    onClick = {
                                        if (item.isExam) onOpenExams(selectedChild.id)
                                        else onOpenTeacherDetails(selectedChild.id, item.teacherId)
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // 8. Recent Activity Timeline
            item(key = "recent_activity") {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MadarSectionHeader(
                        overline = "06 • السجل",
                        title = "آخر الأحداث والنشاط",
                        showRule = true,
                    )
                    MadarScreenStateView(
                        state = uiState.recentActivities,
                        onRetry = onRetry,
                    ) { events ->
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            events.forEach { event ->
                                ActivityTimelineCard(
                                    event = event,
                                    onDetailsClick = {
                                        when (event.destination) {
                                            NotificationDestination.ATTENDANCE -> onOpenAttendance(event.studentId)
                                            NotificationDestination.HOMEWORK -> onOpenHomework()
                                            NotificationDestination.EXAMS -> onOpenExams(event.studentId)
                                            NotificationDestination.ANNOUNCEMENTS -> onOpenAnnouncements()
                                            NotificationDestination.PAYMENTS -> onOpenPayments()
                                            NotificationDestination.TEACHER_DETAILS -> onOpenTeacherDetails(event.studentId, event.teacherId)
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
}

@Composable
private fun UpcomingScheduleCard(
    item: UpcomingScheduleItem,
    onClick: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    val accent = ext.teacherAccentAt(item.accentIndex)
    MadarCard(onClick = onClick, accentStripColor = accent) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MadarBadge(
                text = if (item.isExam) "اختبار قادم" else "حصة دراسية",
                tone = if (item.isExam) MadarBadgeTone.WARNING else MadarBadgeTone.INFO,
                showDot = true,
            )
            Text(
                text = item.timeLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleSmall,
            color = ext.navyHeading,
        )
        Text(
            text = "${item.subjectName} • ${item.teacherName}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ActivityTimelineCard(
    event: ActivityEvent,
    onDetailsClick: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    MadarCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MadarBadge(text = event.eventTypeLabel, tone = MadarBadgeTone.NAVY)
                MadarBadge(text = event.studentName, tone = MadarBadgeTone.NEUTRAL)
            }
            Text(
                text = event.timestampLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = event.title,
            style = MaterialTheme.typography.titleSmall,
            color = ext.navyHeading,
        )
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = event.teacherName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            MadarTextButton(
                text = "عرض التفاصيل",
                onClick = onDetailsClick,
                tag = "activity_details_${event.id}",
            )
        }
    }
}
