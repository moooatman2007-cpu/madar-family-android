package com.example.presentation.screens.children

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarAvatar
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
import com.example.core.components.MadarEditorialBand
import com.example.core.components.MadarEmptyState
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarSectionHeader
import com.example.core.components.MadarSectionStateFeedback
import com.example.core.components.MadarStudentCard
import com.example.core.components.MadarSubjectProgressChart
import com.example.core.components.MadarTeacherCard
import com.example.core.components.MadarTopBar
import com.example.core.designsystem.MadarEditorialText
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.AttendanceStatus
import com.example.domain.model.PaymentStatus
import com.example.domain.model.ScreenUiState
import com.example.presentation.state.ParentDashboardUiState

@Composable
fun ChildrenListScreen(
    uiState: ParentDashboardUiState,
    onChildClick: (String) -> Unit,
    onAddChildClick: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = MadarThemeTokens.colors
    Scaffold(
        modifier = modifier.testTag("children_list_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "ملف الأبناء",
                subtitle = "اختر الطالب لمتابعة مدرسيه وسجلاته المستقلة",
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddChildClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("fab_link_child"),
            ) {
                Icon(imageVector = Icons.Rounded.Add, contentDescription = "ربط ابن أو مدرس")
            }
        },
    ) { padding ->
        MadarScreenStateView(
            state = uiState.children,
            onRetry = onRetry,
            onEmptyAction = onAddChildClick,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) { children ->
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "children_summary_band") {
                    MadarEditorialBand {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "سجل الأسرة الموحد",
                                    style = MadarEditorialText.editorialIndex,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "${children.size} أبناء مرتبطون بحسابك",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ext.navyHeading,
                                )
                            }
                            MadarBadge(
                                text = "${children.sumOf { it.teachersCount }} مدرسين إجمالًا",
                                tone = MadarBadgeTone.NAVY,
                            )
                        }
                    }
                }
                items(children, key = { it.id }) { child ->
                    MadarStudentCard(
                        student = child,
                        onClick = { onChildClick(child.id) },
                    )
                }
            }
        }
    }
}

private val childProfileTabs = listOf(
    "نظرة عامة",
    "المدرسون",
    "الحضور",
    "الواجبات",
    "الاختبارات",
    "المستوى",
    "التقارير",
    "المدفوعات",
    "الإعلانات",
)

@Composable
fun ChildProfileScreen(
    childId: String,
    uiState: ParentDashboardUiState,
    onBack: () -> Unit,
    onOpenTeacherDetails: (String, String) -> Unit,
    onOpenFullAttendance: (String) -> Unit,
    onOpenFullHomework: () -> Unit,
    onOpenFullExams: (String) -> Unit,
    onOpenFullReports: (String) -> Unit,
    onOpenFullPayments: () -> Unit,
    onOpenFullAnnouncements: () -> Unit,
    onLinkTeacher: () -> Unit,
    onCreateStudentAccountInvitation: (String, Boolean) -> Unit,
    onRetry: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val ext = MadarThemeTokens.colors
    var showStudentInviteDialog by rememberSaveable { mutableStateOf(false) }
    val currentStudentInvite = uiState.studentAccountInvitation
        ?.takeIf { uiState.studentAccountInvitationChildId == childId }
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val children = (uiState.children as? ScreenUiState.Success)?.data.orEmpty()
    val child = children.firstOrNull { it.id == childId } ?: uiState.selectedChild
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    val teachers = uiState.allTeachers.filter { it.studentId == childId }
    val attendance = (uiState.attendance as? ScreenUiState.Success)?.data.orEmpty().filter { it.studentId == childId }
    val homework = (uiState.homework as? ScreenUiState.Success)?.data.orEmpty().filter { it.studentId == childId }
    val exams = (uiState.exams as? ScreenUiState.Success)?.data.orEmpty().filter { it.studentId == childId }
    val progress = (uiState.progressSeries as? ScreenUiState.Success)?.data.orEmpty()
    val evaluations = (uiState.evaluations as? ScreenUiState.Success)?.data.orEmpty().filter { it.studentId == childId }
    val reports = (uiState.reports as? ScreenUiState.Success)?.data.orEmpty().filter { it.studentId == childId }
    val payments = (uiState.payments as? ScreenUiState.Success)?.data.orEmpty().filter { it.studentId == childId }
    val announcements = (uiState.announcements as? ScreenUiState.Success)?.data.orEmpty().filter { it.studentId == childId }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = child?.fullName ?: "ملف الطالب",
                subtitle = child?.let { "${it.gradeLevel} • ${it.schoolName}" },
                showBack = true,
                onBackClick = onBack,
            )
        },
        modifier = Modifier.testTag("child_profile_screen"),
    ) { padding ->
        if (child == null) {
            if (uiState.children is ScreenUiState.Success) {
                MadarEmptyState(
                    title = "ملف الطالب غير متوفر",
                    description = "تعذر العثور على بيانات هذا الطالب حاليًا.",
                    actionLabel = "إعادة المحاولة",
                    onActionClick = onRetry,
                    modifier = Modifier.padding(padding),
                )
            } else {
                MadarScreenStateView(
                    state = uiState.children,
                    onRetry = onRetry,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                ) {}
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 16.dp,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                divider = { HorizontalDivider(color = ext.hairline) },
            ) {
                childProfileTabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        modifier = Modifier.testTag("child_tab_$index"),
                        text = {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                            )
                        },
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (selectedTab) {
                    0 -> { // نظرة عامة
                        item(key = "overview_header") {
                            Surface(
                                shape = MadarThemeTokens.shapes.asymmetricHero,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, ext.hairlineStrong),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        MadarAvatar(name = child.fullName, accentIndex = child.avatarColorIndex, size = 56.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "ملف الطالب",
                                                style = MadarEditorialText.editorialIndex,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Text(
                                                text = child.fullName,
                                                style = MaterialTheme.typography.titleLarge,
                                                color = ext.navyHeading,
                                            )
                                            Text(
                                                text = "${child.gradeLevel} • ${child.schoolName}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        MadarBadge(text = "${child.teachersCount} مدرسين", tone = MadarBadgeTone.NAVY)
                                        MadarBadge(text = child.trackingStatus.labelAr, tone = MadarBadgeTone.INFO, showDot = true)
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    HorizontalDivider(color = ext.hairline)
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = "آخر نشاط: ${child.lastActivityText}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        item(key = "student_account_invitation") {
                            MadarCard {
                                Text(
                                    text = "حساب الطالب المستقل",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ext.navyHeading,
                                )
                                Spacer(Modifier.height(4.dp))
                                when {
                                    child.hasStudentAccount -> {
                                        MadarBadge(text = "الحساب مفعّل", tone = MadarBadgeTone.POSITIVE, showDot = true)
                                        Text(
                                            text = "تم ربط حساب الطالب بهذا الملف. يمكنه الآن تسجيل الدخول ببريده وكلمة مروره لمتابعة بياناته الدراسية.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    child.canManageLinks -> {
                                        Text(
                                            text = "أنشئ حسابًا مستقلًا لهذا الابن، ثم شارك كود التفعيل معه ليُكمل التسجيل ببريده وكلمة مروره.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        Button(
                                            onClick = {
                                                showStudentInviteDialog = true
                                                onCreateStudentAccountInvitation(childId, false)
                                            },
                                            enabled = !uiState.isCreatingStudentAccountInvitation,
                                            modifier = Modifier.fillMaxWidth().testTag("create_student_account_invite"),
                                        ) {
                                            Text(if (currentStudentInvite != null) "عرض كود حساب الطالب" else "إنشاء حساب الطالب وإصدار كود")
                                        }
                                    }
                                    else -> {
                                        Text(
                                            text = "إصدار كود حساب الطالب متاح لولي الأمر الأساسي الذي يملك صلاحية إدارة روابط هذا الابن.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                uiState.studentAccountInvitationError?.takeIf { uiState.studentAccountInvitationChildId == childId }?.let {
                                    Spacer(Modifier.height(8.dp))
                                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        item(key = "overview_teachers") {
                            if (child.canManageLinks) {
                                MadarSectionHeader(
                                    title = "المدرسون المرتبطون",
                                    actionLabel = "ربط مدرس",
                                    onActionClick = onLinkTeacher,
                                )
                            } else {
                                MadarSectionHeader(title = "المدرسون المرتبطون")
                            }
                        }
                        if (!child.canManageLinks) {
                            item(key = "overview_link_permission") {
                                Text(
                                    text = "لديك صلاحية متابعة هذا الابن. إدارة ربط المدرسين متاحة لولي الأمر الأساسي.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (teachers.isEmpty()) {
                            item(key = "overview_teachers_state") {
                                MadarSectionStateFeedback(
                                    state = uiState.allTeachersState,
                                    emptyTitle = "لا يوجد مدرسون مرتبطون",
                                    emptyDescription = if (child.canManageLinks) {
                                        "استخدم كود دعوة المعلم لربطه بملف ${child.fullName}."
                                    } else {
                                        "يمكنك متابعة بيانات الابن، لكن طلب إضافة مدرس يجب أن يتم من ولي الأمر الأساسي."
                                    },
                                    onRetry = onRetry,
                                    emptyActionLabel = if (child.canManageLinks) "ربط مدرس" else "تحديث",
                                    onEmptyAction = if (child.canManageLinks) onLinkTeacher else onRetry,
                                    loadingItemCount = 1,
                                )
                            }
                        } else {
                            items(teachers, key = { it.id }) { teacher ->
                                MadarTeacherCard(
                                    teacher = teacher,
                                    onClick = { onOpenTeacherDetails(child.id, teacher.id) },
                                )
                            }
                        }
                    }

                    1 -> { // المدرسون
                        item(key = "teachers_hdr") {
                            if (child.canManageLinks) {
                                MadarSectionHeader(
                                    title = "جميع مدرسي ${child.fullName}",
                                    subtitle = "بيانات كل مدرس مستقلة تمامًا عن الآخرين",
                                    actionLabel = "إضافة مدرس",
                                    onActionClick = onLinkTeacher,
                                )
                            } else {
                                MadarSectionHeader(
                                    title = "جميع مدرسي ${child.fullName}",
                                    subtitle = "صلاحية متابعة فقط. لا يمكنك تعديل علاقات المدرسين لهذا الابن.",
                                )
                            }
                        }
                        if (teachers.isEmpty()) {
                            item(key = "teachers_state") {
                                MadarSectionStateFeedback(
                                    state = uiState.allTeachersState,
                                    emptyTitle = "لا يوجد مدرسون مرتبطون",
                                    emptyDescription = if (child.canManageLinks) {
                                        "استخدم كود دعوة المعلم لربطه بملف ${child.fullName}."
                                    } else {
                                        "يمكنك متابعة بيانات الابن، لكن طلب إضافة مدرس يجب أن يتم من ولي الأمر الأساسي."
                                    },
                                    onRetry = onRetry,
                                    emptyActionLabel = if (child.canManageLinks) "ربط مدرس" else "تحديث",
                                    onEmptyAction = if (child.canManageLinks) onLinkTeacher else onRetry,
                                )
                            }
                        } else {
                            items(teachers, key = { it.id }) { teacher ->
                                MadarTeacherCard(
                                    teacher = teacher,
                                    onClick = { onOpenTeacherDetails(child.id, teacher.id) },
                                )
                            }
                        }
                    }

                    2 -> { // الحضور
                        item(key = "att_action") {
                            MadarSectionHeader(
                                title = "سجل الحضور والغياب",
                                actionLabel = "الشاشة الكاملة",
                                onActionClick = { onOpenFullAttendance(child.id) },
                            )
                        }
                        if (attendance.isEmpty()) {
                            item(key = "att_state") {
                                MadarSectionStateFeedback(
                                    state = uiState.attendance,
                                    emptyTitle = "لا توجد سجلات حضور",
                                    emptyDescription = "سيظهر سجل الحضور والغياب الخاص بـ ${child.fullName} هنا.",
                                    onRetry = onRetry,
                                )
                            }
                        } else {
                            items(attendance, key = { it.id }) { rec ->
                                val tone = when (rec.status) {
                                    AttendanceStatus.PRESENT -> MadarBadgeTone.POSITIVE
                                    AttendanceStatus.ABSENT -> MadarBadgeTone.DANGER
                                    AttendanceStatus.LATE -> MadarBadgeTone.WARNING
                                    AttendanceStatus.EXCUSED -> MadarBadgeTone.INFO
                                }
                                MadarCard(accentStripColor = ext.teacherAccentAt(rec.accentIndex)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(rec.sessionTitle, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                        MadarBadge(text = rec.status.labelAr, tone = tone, showDot = true)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${rec.subjectName} • ${rec.teacherName} • ${rec.dateLabel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    3 -> { // الواجبات
                        item(key = "hw_hdr") {
                            MadarSectionHeader(
                                title = "واجبات ${child.fullName}",
                                actionLabel = "مركز الواجبات",
                                onActionClick = onOpenFullHomework,
                            )
                        }
                        if (homework.isEmpty()) {
                            item(key = "hw_state") {
                                MadarSectionStateFeedback(
                                    state = uiState.homework,
                                    emptyTitle = "لا توجد واجبات مسجلة",
                                    emptyDescription = "ستظهر الواجبات الخاصة بـ ${child.fullName} هنا فور إضافتها من المدرسين.",
                                    onRetry = onRetry,
                                )
                            }
                        } else {
                            items(homework, key = { it.id }) { task ->
                                MadarCard(accentStripColor = ext.teacherAccentAt(task.accentIndex)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(task.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                        MadarBadge(text = task.status.labelAr, tone = MadarBadgeTone.WARNING)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${task.subjectName} • ${task.teacherName} • ${task.dueDateLabel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    4 -> { // الاختبارات
                        item(key = "exams_hdr") {
                            MadarSectionHeader(
                                title = "اختبارات ${child.fullName}",
                                actionLabel = "مركز الاختبارات",
                                onActionClick = { onOpenFullExams(child.id) },
                            )
                        }
                        if (exams.isEmpty()) {
                            item(key = "exams_state") {
                                MadarSectionStateFeedback(
                                    state = uiState.exams,
                                    emptyTitle = "لا توجد اختبارات أو نتائج",
                                    emptyDescription = "ستظهر مواعيد الاختبارات ونتائج ${child.fullName} هنا فور نشرها.",
                                    onRetry = onRetry,
                                )
                            }
                        } else {
                            items(exams, key = { it.id }) { ex ->
                                MadarCard(accentStripColor = ext.teacherAccentAt(ex.accentIndex)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(ex.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                        val scoreLabel = if (ex.score != null && ex.maxScore != null) {
                                            "${ex.score.toInt()} / ${ex.maxScore.toInt()}"
                                        } else ex.status.labelAr
                                        MadarBadge(text = scoreLabel, tone = MadarBadgeTone.INFO)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${ex.subjectName} • ${ex.teacherName} • ${ex.dateLabel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    5 -> { // المستوى
                        item(key = "level_hdr") {
                            MadarSectionHeader(
                                title = "تطور المستوى حسب المادة",
                                subtitle = "كل مادة معروضة بشكل مستقل دون مقارنة مضللة",
                            )
                        }
                        if (progress.isEmpty() && evaluations.isEmpty()) {
                            val combinedLevelState: ScreenUiState<List<Any>> = when {
                                uiState.progressSeries is ScreenUiState.Loading || uiState.evaluations is ScreenUiState.Loading -> ScreenUiState.Loading
                                uiState.progressSeries is ScreenUiState.NoInternet -> uiState.progressSeries
                                uiState.evaluations is ScreenUiState.NoInternet -> uiState.evaluations
                                uiState.progressSeries is ScreenUiState.Error -> uiState.progressSeries
                                uiState.evaluations is ScreenUiState.Error -> uiState.evaluations
                                uiState.progressSeries is ScreenUiState.NoPermission -> uiState.progressSeries
                                uiState.evaluations is ScreenUiState.NoPermission -> uiState.evaluations
                                uiState.progressSeries is ScreenUiState.DataUnavailable -> uiState.progressSeries
                                uiState.evaluations is ScreenUiState.DataUnavailable -> uiState.evaluations
                                else -> ScreenUiState.Success(emptyList())
                            }
                            item(key = "level_state") {
                                MadarSectionStateFeedback(
                                    state = combinedLevelState,
                                    emptyTitle = "لا توجد بيانات مستوى بعد",
                                    emptyDescription = "سيظهر مسار التطور وتقييمات المدرسين الخاصة بـ ${child.fullName} فور نشرها.",
                                    onRetry = onRetry,
                                )
                            }
                        } else {
                            items(progress, key = { it.teacherId }) { series ->
                                MadarSubjectProgressChart(series = series)
                            }
                            items(evaluations, key = { it.id }) { ev ->
                                MadarCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text("${ev.subjectName} • ${ev.teacherName}", style = MaterialTheme.typography.titleSmall)
                                        MadarBadge(text = ev.ratingLabel, tone = MadarBadgeTone.POSITIVE)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text("نقاط القوة: ${ev.strengths}", style = MaterialTheme.typography.bodySmall)
                                    Text("التوصيات: ${ev.recommendations}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    6 -> { // التقارير
                        item(key = "reports_hdr") {
                            MadarSectionHeader(
                                title = "تقارير ${child.fullName}",
                                actionLabel = "كل التقارير",
                                onActionClick = { onOpenFullReports(child.id) },
                            )
                        }
                        if (reports.isEmpty()) {
                            item(key = "reports_state") {
                                MadarSectionStateFeedback(
                                    state = uiState.reports,
                                    emptyTitle = "لا توجد تقارير منشورة",
                                    emptyDescription = "ستظهر التقارير الدراسية والشهرية الخاصة بـ ${child.fullName} هنا فور نشرها.",
                                    onRetry = onRetry,
                                )
                            }
                        } else {
                            items(reports, key = { it.id }) { rep ->
                                MadarCard {
                                    Text(rep.category.labelAr, style = MaterialTheme.typography.titleSmall)
                                    Text("${rep.teacherName} • ${rep.periodLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(6.dp))
                                    Text(rep.summaryText, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    7 -> { // المدفوعات
                        item(key = "payments_hdr") {
                            MadarSectionHeader(
                                title = "مدفوعات ${child.fullName}",
                                subtitle = "مفصولة حسب كل مدرس",
                                actionLabel = "المركز المالي",
                                onActionClick = onOpenFullPayments,
                            )
                        }
                        if (payments.isEmpty()) {
                            item(key = "payments_state") {
                                MadarSectionStateFeedback(
                                    state = uiState.payments,
                                    emptyTitle = "لا توجد مستحقات أو مدفوعات",
                                    emptyDescription = "ستظهر الفواتير والاشتراكات الخاصة بـ ${child.fullName} مفصولة لكل مدرس هنا.",
                                    onRetry = onRetry,
                                )
                            }
                        } else {
                            items(payments, key = { it.id }) { pay ->
                                val tone = when (pay.status) {
                                    PaymentStatus.PAID -> MadarBadgeTone.POSITIVE
                                    PaymentStatus.PARTIAL -> MadarBadgeTone.INFO
                                    PaymentStatus.DUE -> MadarBadgeTone.WARNING
                                    PaymentStatus.OVERDUE -> MadarBadgeTone.DANGER
                                    PaymentStatus.PENDING_CONFIRMATION -> MadarBadgeTone.INFO
                                }
                                MadarCard(shape = MadarThemeTokens.shapes.ledgerContainer) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text("${pay.subjectName} • ${pay.teacherName}", style = MaterialTheme.typography.titleSmall)
                                        MadarBadge(text = pay.status.labelAr, tone = tone)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text("${pay.title} — ${pay.amountSar.toInt()} ج.م", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "المدفوع: ${pay.paidAmountSar.toInt()} ج.م • المتبقي: ${pay.remainingAmountSar.toInt()} ج.م",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    8 -> { // الإعلانات
                        item(key = "announcements_hdr") {
                            MadarSectionHeader(
                                title = "إعلانات موجهة لـ ${child.fullName}",
                                actionLabel = "كل الإعلانات",
                                onActionClick = onOpenFullAnnouncements,
                            )
                        }
                        if (announcements.isEmpty()) {
                            item(key = "announcements_state") {
                                MadarSectionStateFeedback(
                                    state = uiState.announcements,
                                    emptyTitle = "لا توجد إعلانات حالية",
                                    emptyDescription = "ستظهر إعلانات المدرسين الموجهة لـ ${child.fullName} هنا فور نشرها.",
                                    onRetry = onRetry,
                                )
                            }
                        } else {
                            items(announcements, key = { it.id }) { ann ->
                                MadarCard {
                                    MadarBadge(text = ann.category.labelAr, tone = MadarBadgeTone.NAVY)
                                    Spacer(Modifier.height(6.dp))
                                    Text(ann.title, style = MaterialTheme.typography.titleSmall)
                                    Text(ann.content, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(4.dp))
                                    Text("${ann.teacherName} • ${ann.publishedAtLabel}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showStudentInviteDialog) {
        AlertDialog(
            onDismissRequest = { showStudentInviteDialog = false },
            title = { Text("كود تفعيل حساب ${child?.fullName ?: "الطالب"}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when {
                        uiState.isCreatingStudentAccountInvitation && currentStudentInvite == null -> {
                            CircularProgressIndicator()
                            Text("يتم إنشاء كود آمن من الخادم...")
                        }
                        currentStudentInvite != null -> {
                            Text("شارك هذا الكود مع الطالب ليُنشئ حسابه ويرتبط بهذا الملف فقط.")
                            Surface(
                                color = ext.linenSurface,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = currentStudentInvite.inviteCode,
                                    modifier = Modifier.padding(16.dp),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = ext.navyHeading,
                                )
                            }
                            Text(
                                text = "صالح حتى: ${currentStudentInvite.expiresAt}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "الكود للاستخدام مرة واحدة. لا تشاركه إلا مع الطالب المقصود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        else -> Text(
                            text = uiState.studentAccountInvitationError ?: "تعذر إصدار الكود. أغلق النافذة وحاول مرة أخرى.",
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (currentStudentInvite != null) {
                        TextButton(onClick = {
                            clipboardManager.setText(AnnotatedString(currentStudentInvite.inviteCode))
                            Toast.makeText(context, "تم نسخ كود حساب الطالب", Toast.LENGTH_SHORT).show()
                        }) { Text("نسخ") }
                        TextButton(onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "كود تفعيل حساب الطالب ${child?.fullName ?: "الطالب"}: ${currentStudentInvite.inviteCode}\nصالح حتى: ${currentStudentInvite.expiresAt}",
                                )
                            }
                            runCatching { context.startActivity(Intent.createChooser(shareIntent, "مشاركة كود حساب الطالب")) }
                                .onFailure { Toast.makeText(context, "تعذرت مشاركة الكود على هذا الجهاز", Toast.LENGTH_SHORT).show() }
                        }) { Text("مشاركة") }
                    }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (currentStudentInvite != null) {
                        TextButton(
                            enabled = !uiState.isCreatingStudentAccountInvitation,
                            onClick = { onCreateStudentAccountInvitation(childId, true) },
                        ) { Text("إصدار كود جديد") }
                    }
                    TextButton(onClick = { showStudentInviteDialog = false }) { Text("إغلاق") }
                }
            },
        )
    }
}
