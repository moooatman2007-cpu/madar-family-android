package com.example.presentation.screens.children

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.components.AppSegmentedTabItem
import com.example.core.components.AppSegmentedTabs
import com.example.core.components.Avatar
import com.example.core.components.EmptyState
import com.example.core.components.MadarCard
import com.example.core.components.MadarEmptyVisual
import com.example.core.components.MadarErrorState
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarSectionStateFeedback
import com.example.core.components.MadarSkeletonVariant
import com.example.core.components.MadarStudentCard
import com.example.core.components.MadarSubjectProgressChart
import com.example.core.components.MadarTeacherCard
import com.example.core.components.MadarTopBar
import com.example.core.components.SectionHeader
import com.example.core.components.SkeletonLoader
import com.example.core.components.StatusChip
import com.example.core.designsystem.MadarMotionDefaults
import com.example.core.designsystem.MadarSemanticTone
import com.example.core.designsystem.MadarStaggeredReveal
import com.example.core.designsystem.MadarTextScale
import com.example.core.designsystem.MadarThemeTokens
import com.example.core.designsystem.rememberCountUpInt
import com.example.domain.model.AttendanceRecord
import com.example.domain.model.AttendanceStatus
import com.example.domain.model.ChildStudent
import com.example.domain.model.ExamStatus
import com.example.domain.model.HomeworkStatus
import com.example.domain.model.PaymentRecord
import com.example.domain.model.PaymentStatus
import com.example.domain.model.ScreenUiState
import com.example.domain.model.TrackingStatus
import com.example.presentation.state.ParentDashboardUiState
import kotlin.math.roundToInt

@Composable
fun ChildrenListScreen(
    uiState: ParentDashboardUiState,
    onChildClick: (String) -> Unit,
    onAddChildClick: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
                modifier = Modifier.testTag("fab_link_child"),
            ) {
                Icon(imageVector = Icons.Rounded.Add, contentDescription = "ربط ابن أو مدرس")
            }
        },
    ) { padding ->
        when (val state = uiState.children) {
            is ScreenUiState.Loading -> {
                SkeletonLoader(
                    variant = MadarSkeletonVariant.CARD,
                    itemCount = 3,
                    modifier = Modifier.padding(padding),
                )
            }
            is ScreenUiState.Success if state.data.isEmpty() -> {
                EmptyState(
                    title = "مفيش أبناء مرتبطين حاليًا",
                    message = "استخدم كود الدعوة لربط ملف ابنك بسهولة.",
                    visual = MadarEmptyVisual.GENERAL,
                    modifier = Modifier.padding(padding),
                )
            }
            else -> {
                MadarScreenStateView(
                    state = state,
                    onRetry = onRetry,
                    onEmptyAction = onAddChildClick,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                ) { children ->
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "children_summary_band") {
                            MadarCard(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "سجل الأسرة الموحد",
                                            style = MadarTextScale.CaptionStrong,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = "${children.size} أبناء مرتبطون بحسابك",
                                            style = MadarTextScale.BodyStrong,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    StatusChip(
                                        label = "${children.sumOf { it.teachersCount }} مدرسين إجمالًا",
                                        tone = MadarSemanticTone.PRIMARY,
                                    )
                                }
                            }
                        }
                        itemsIndexed(children, key = { _, it -> it.id }) { index, child ->
                            MadarStaggeredReveal(index = index) {
                                MadarStudentCard(
                                    student = child,
                                    onClick = { onChildClick(child.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private val childSegmentedTabs = listOf(
    AppSegmentedTabItem(label = "نظرة عامة", testTag = "child_tab_0"),
    AppSegmentedTabItem(label = "المتابعة", testTag = "child_tab_1"),
    AppSegmentedTabItem(label = "المستوى", testTag = "child_tab_2"),
    AppSegmentedTabItem(label = "المدفوعات", testTag = "child_tab_3"),
    AppSegmentedTabItem(label = "المدرسون", testTag = "child_tab_4"),
)

private enum class FollowUpFilter(val label: String) {
    ALL("الكل"),
    ATTENDANCE("الحضور"),
    HOMEWORK("الواجبات"),
    EXAMS("الاختبارات"),
}

@OptIn(ExperimentalMaterial3Api::class)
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
    val reduceMotion = MadarThemeTokens.reduceMotion
    var showStudentInviteDialog by rememberSaveable { mutableStateOf(false) }
    var showFullNameSheet by rememberSaveable { mutableStateOf(false) }
    val currentStudentInvite = uiState.studentAccountInvitation
        ?.takeIf { uiState.studentAccountInvitationChildId == childId }
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val children = (uiState.children as? ScreenUiState.Success)?.data.orEmpty()
    val child = children.firstOrNull { it.id == childId } ?: uiState.selectedChild
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var followUpFilter by rememberSaveable { mutableStateOf(FollowUpFilter.ALL) }

    val teachers = remember(uiState.allTeachers, childId) {
        uiState.allTeachers.filter { it.studentId == childId }
    }
    val attendance = remember(uiState.attendance, childId) {
        (uiState.attendance as? ScreenUiState.Success)?.data.orEmpty().filter { it.studentId == childId }
    }
    val homework = remember(uiState.homework, childId) {
        (uiState.homework as? ScreenUiState.Success)?.data.orEmpty().filter { it.studentId == childId }
    }
    val exams = remember(uiState.exams, childId) {
        (uiState.exams as? ScreenUiState.Success)?.data.orEmpty().filter { it.studentId == childId }
    }
    val progress = remember(uiState.progressSeries, teachers) {
        val all = (uiState.progressSeries as? ScreenUiState.Success)?.data.orEmpty()
        val teacherIds = teachers.map { it.id }.toSet()
        if (teacherIds.isEmpty()) all else all.filter { it.teacherId in teacherIds }.ifEmpty { all }
    }
    val evaluations = remember(uiState.evaluations, childId) {
        (uiState.evaluations as? ScreenUiState.Success)?.data.orEmpty().filter { it.studentId == childId }
    }
    val reports = remember(uiState.reports, childId) {
        (uiState.reports as? ScreenUiState.Success)?.data.orEmpty().filter { it.studentId == childId }
    }
    val payments = remember(uiState.payments, childId) {
        (uiState.payments as? ScreenUiState.Success)?.data.orEmpty().filter { it.studentId == childId }
    }
    val announcements = remember(uiState.announcements, childId) {
        (uiState.announcements as? ScreenUiState.Success)?.data.orEmpty().filter { it.studentId == childId }
    }

    val listState = rememberLazyListState()
    val isHeaderCollapsed by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 40
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "ملف الطالب",
                showBack = true,
                onBackClick = onBack,
            )
        },
        modifier = Modifier.testTag("child_profile_screen"),
    ) { padding ->
        if (child == null) {
            if (uiState.children is ScreenUiState.Success) {
                EmptyState(
                    title = "ملف الطالب غير متوفر",
                    message = "تعذر العثور على بيانات هذا الطالب حاليًا.",
                    visual = MadarEmptyVisual.GENERAL,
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
            // Collapsing Header: Avatar + single-line ellipsis Name (tap for BottomSheet) + SINGLE StatusChip
            ChildCollapsingHeader(
                child = child,
                collapsed = isHeaderCollapsed,
                onNameClick = { showFullNameSheet = true },
            )

            // 5 Non-scrolling Fixed Segmented Tabs
            AppSegmentedTabs(
                tabs = childSegmentedTabs,
                selectedIndex = selectedTab,
                onTabSelected = { selectedTab = it },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Smooth Crossfade + 8dp Vertical Slide between Tabs
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    if (reduceMotion) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        (fadeIn(MadarMotionDefaults.normalTween()) +
                            slideInVertically(MadarMotionDefaults.normalTween()) { 16 }) togetherWith
                            fadeOut(MadarMotionDefaults.fastTween())
                    }
                },
                modifier = Modifier.fillMaxSize(),
                label = "child_profile_tab_transition",
            ) { currentTab ->
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (currentTab) {
                        0 -> { // نظرة عامة (بدون تكرار الاسم/المدرسة/بادج الحالة)
                            item(key = "overview_highlights") {
                                MadarCard {
                                    Text(
                                        text = "ملخص النشاط",
                                        style = MadarTextScale.BodyStrong,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        StatusChip(
                                            label = "${child.teachersCount} مدرسين",
                                            tone = MadarSemanticTone.PRIMARY,
                                        )
                                        StatusChip(
                                            label = if (child.pendingHomeworkCount > 0) {
                                                "${child.pendingHomeworkCount} واجبات معلقة"
                                            } else {
                                                "الواجبات مكتملة"
                                            },
                                            tone = if (child.pendingHomeworkCount > 0) {
                                                MadarSemanticTone.WARNING
                                            } else {
                                                MadarSemanticTone.SUCCESS
                                            },
                                        )
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "آخر نشاط: ${child.lastActivityText}",
                                        style = MadarTextScale.Body,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            item(key = "student_account_invitation") {
                                MadarCard {
                                    Text(
                                        text = "حساب الطالب المستقل",
                                        style = MadarTextScale.BodyStrong,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    when {
                                        child.hasStudentAccount -> {
                                            StatusChip(
                                                label = "الحساب مفعّل",
                                                tone = MadarSemanticTone.SUCCESS,
                                                showDot = true,
                                            )
                                            Spacer(Modifier.height(8.dp))
                                            Text(
                                                text = "تم ربط حساب الطالب بهذا الملف. يمكنه تسجيل الدخول ببريده لمتابعة بياناته الدراسية.",
                                                style = MadarTextScale.Caption,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        child.canManageLinks -> {
                                            Text(
                                                text = "أنشئ حسابًا مستقلًا لهذا الابن، ثم شارك كود التفعيل معه ليُكمل التسجيل ببريده.",
                                                style = MadarTextScale.Body,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Spacer(Modifier.height(12.dp))
                                            Button(
                                                onClick = {
                                                    showStudentInviteDialog = true
                                                    onCreateStudentAccountInvitation(childId, false)
                                                },
                                                enabled = !uiState.isCreatingStudentAccountInvitation,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .testTag("create_student_account_invite"),
                                            ) {
                                                Text(
                                                    text = if (currentStudentInvite != null) {
                                                        "عرض كود حساب الطالب"
                                                    } else {
                                                        "إنشاء حساب الطالب وإصدار كود"
                                                    },
                                                    style = MadarTextScale.BodyStrong,
                                                )
                                            }
                                        }
                                        else -> {
                                            Text(
                                                text = "إصدار كود حساب الطالب متاح لولي الأمر الأساسي فقط.",
                                                style = MadarTextScale.Caption,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    uiState.studentAccountInvitationError
                                        ?.takeIf { uiState.studentAccountInvitationChildId == childId }
                                        ?.let {
                                            Spacer(Modifier.height(8.dp))
                                            Text(it, color = ext.error, style = MadarTextScale.Caption)
                                        }
                                }
                            }

                            item(key = "overview_announcements_hdr") {
                                SectionHeader(
                                    title = "أحدث الإعلانات",
                                    actionLabel = "عرض الكل",
                                    onActionClick = onOpenFullAnnouncements,
                                )
                            }
                            if (announcements.isEmpty()) {
                                item(key = "overview_announcements_state") {
                                    MadarSectionStateFeedback(
                                        state = uiState.announcements,
                                        emptyTitle = "مفيش إعلانات جديدة دلوقتي",
                                        emptyDescription = "ستظهر إعلانات المدرسين الموجهة لـ ${child.fullName} هنا فور نشرها.",
                                        onRetry = onRetry,
                                        emptyActionLabel = null,
                                        loadingItemCount = 1,
                                    )
                                }
                            } else {
                                items(announcements.take(3), key = { it.id }) { ann ->
                                    MadarCard {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            StatusChip(
                                                label = ann.category.labelAr,
                                                tone = MadarSemanticTone.PRIMARY,
                                            )
                                            Text(
                                                text = ann.publishedAtLabel,
                                                style = MadarTextScale.Caption,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = ann.title,
                                            style = MadarTextScale.BodyStrong,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = ann.content,
                                            style = MadarTextScale.Caption,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }

                        1 -> { // المتابعة: الحضور + الواجبات + الاختبارات
                            item(key = "followup_filters") {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    items(FollowUpFilter.entries) { filter ->
                                        val selected = followUpFilter == filter
                                        Surface(
                                            modifier = Modifier
                                                .height(36.dp)
                                                .clip(MadarThemeTokens.shapes.chip)
                                                .clickable { followUpFilter = filter }
                                                .testTag("followup_filter_${filter.name.lowercase()}"),
                                            shape = MadarThemeTokens.shapes.chip,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                            },
                                            border = BorderStroke(
                                                1.dp,
                                                if (selected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.outlineVariant
                                                },
                                            ),
                                            shadowElevation = 0.dp,
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 16.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = filter.label,
                                                    style = MadarTextScale.CaptionStrong,
                                                    color = if (selected) {
                                                        MaterialTheme.colorScheme.onPrimary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 1A. Attendance Section + Weekly Mini-Heatmap Strip
                            if (followUpFilter == FollowUpFilter.ALL || followUpFilter == FollowUpFilter.ATTENDANCE) {
                                item(key = "att_action") {
                                    SectionHeader(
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
                                            emptyActionLabel = null,
                                        )
                                    }
                                } else {
                                    item(key = "att_weekly_strip") {
                                        WeeklyAttendanceMiniStrip(records = attendance.take(7))
                                    }
                                    item(key = "att_compact_list") {
                                        CompactAttendanceCard(records = attendance)
                                    }
                                }
                            }

                            // 1B. Homework Section
                            if (followUpFilter == FollowUpFilter.ALL || followUpFilter == FollowUpFilter.HOMEWORK) {
                                item(key = "hw_hdr") {
                                    SectionHeader(
                                        title = "الواجبات",
                                        actionLabel = "مركز الواجبات",
                                        onActionClick = onOpenFullHomework,
                                    )
                                }
                                if (homework.isEmpty()) {
                                    item(key = "hw_state") {
                                        MadarSectionStateFeedback(
                                            state = uiState.homework,
                                            emptyTitle = "مفيش واجبات دلوقتي، يوم هادي ✨",
                                            emptyDescription = "ستظهر الواجبات الخاصة بـ ${child.fullName} هنا فور إضافتها من المدرسين.",
                                            onRetry = onRetry,
                                            emptyActionLabel = null,
                                        )
                                    }
                                } else {
                                    items(homework, key = { "hw_${it.id}" }) { task ->
                                        val hwTone = when (task.status) {
                                            HomeworkStatus.COMPLETED -> MadarSemanticTone.SUCCESS
                                            HomeworkStatus.OVERDUE -> MadarSemanticTone.ERROR
                                            HomeworkStatus.TODAY, HomeworkStatus.UPCOMING -> MadarSemanticTone.WARNING
                                            HomeworkStatus.ALL -> MadarSemanticTone.NEUTRAL
                                        }
                                        MadarCard {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = task.title,
                                                    style = MadarTextScale.BodyStrong,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                StatusChip(label = task.status.labelAr, tone = hwTone)
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = "${task.subjectName} • ${task.teacherName} • ${task.dueDateLabel}",
                                                style = MadarTextScale.Caption,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }

                            // 1C. Exams Section
                            if (followUpFilter == FollowUpFilter.ALL || followUpFilter == FollowUpFilter.EXAMS) {
                                item(key = "exams_hdr") {
                                    SectionHeader(
                                        title = "الاختبارات",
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
                                            emptyActionLabel = null,
                                        )
                                    }
                                } else {
                                    items(exams, key = { "ex_${it.id}" }) { ex ->
                                        val scoreLabel = if (ex.score != null && ex.maxScore != null) {
                                            "${ex.score.toInt()} / ${ex.maxScore.toInt()}"
                                        } else {
                                            ex.status.labelAr
                                        }
                                        val exTone = when {
                                            ex.score != null && ex.maxScore != null && ex.maxScore > 0 -> {
                                                if (ex.score / ex.maxScore >= 0.75) MadarSemanticTone.SUCCESS
                                                else MadarSemanticTone.WARNING
                                            }
                                            ex.status == ExamStatus.UPCOMING -> MadarSemanticTone.WARNING
                                            else -> MadarSemanticTone.PRIMARY
                                        }
                                        MadarCard {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = ex.title,
                                                    style = MadarTextScale.BodyStrong,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                StatusChip(label = scoreLabel, tone = exTone)
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = "${ex.subjectName} • ${ex.teacherName} • ${ex.dateLabel}",
                                                style = MadarTextScale.Caption,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        2 -> { // المستوى والتقارير
                            item(key = "progress_ring_summary") {
                                val numericScores = remember(progress, exams) {
                                    val seriesValues = progress.flatMap { s -> s.points.map { it.second.toDouble() } }
                                    if (seriesValues.isNotEmpty()) seriesValues
                                    else exams.mapNotNull { ex ->
                                        if (ex.score != null && ex.maxScore != null && ex.maxScore > 0.0) {
                                            ((ex.score / ex.maxScore) * 100.0).coerceIn(0.0, 100.0)
                                        } else null
                                    }
                                }
                                val averagePercent = remember(numericScores) {
                                    if (numericScores.isEmpty()) null else numericScores.average().roundToInt().coerceIn(0, 100)
                                }
                                ChildProgressRingCard(
                                    percent = averagePercent,
                                    subjectsCount = progress.size,
                                    evaluationsCount = evaluations.size,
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
                                        emptyTitle = "التقييم التفصيلي هيظهر هنا أول ما المدرس يضيفه",
                                        emptyDescription = "سيظهر مسار التطور وتقييمات المدرسين الخاصة بـ ${child.fullName} فور نشرها.",
                                        onRetry = onRetry,
                                        emptyActionLabel = null,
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
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "${ev.subjectName} • ${ev.teacherName}",
                                                style = MadarTextScale.BodyStrong,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            StatusChip(label = ev.ratingLabel, tone = MadarSemanticTone.SUCCESS)
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Text("نقاط القوة: ${ev.strengths}", style = MadarTextScale.Body)
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "التوصيات: ${ev.recommendations}",
                                            style = MadarTextScale.Caption,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }

                            item(key = "reports_hdr") {
                                SectionHeader(
                                    title = "التقارير الدراسية",
                                    actionLabel = "كل التقارير",
                                    onActionClick = { onOpenFullReports(child.id) },
                                )
                            }
                            if (reports.isEmpty()) {
                                item(key = "reports_state") {
                                    MadarSectionStateFeedback(
                                        state = uiState.reports,
                                        emptyTitle = "التقرير الشهري هيظهر هنا أول ما المدرس يصدره",
                                        emptyDescription = "ستظهر التقارير الدراسية والشهرية الخاصة بـ ${child.fullName} هنا فور نشرها.",
                                        onRetry = onRetry,
                                        emptyActionLabel = null,
                                    )
                                }
                            } else {
                                items(reports, key = { it.id }) { rep ->
                                    MadarCard {
                                        Text(rep.category.labelAr, style = MadarTextScale.BodyStrong)
                                        Text(
                                            text = "${rep.teacherName} • ${rep.periodLabel}",
                                            style = MadarTextScale.Caption,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(rep.summaryText, style = MadarTextScale.Body)
                                    }
                                }
                            }
                        }

                        3 -> { // المدفوعات (شريط تلخيص + معاملات بشارة "مؤكد السداد" خضراء)
                            item(key = "payments_hdr") {
                                SectionHeader(
                                    title = "مدفوعات ${child.fullName}",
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
                                        emptyActionLabel = null,
                                    )
                                }
                            } else {
                                item(key = "payments_summary_bar") {
                                    PaymentsProgressSummaryCard(payments = payments)
                                }
                                items(payments, key = { it.id }) { pay ->
                                    val (statusText, tone) = when (pay.status) {
                                        PaymentStatus.PAID -> "مؤكد السداد" to MadarSemanticTone.SUCCESS
                                        PaymentStatus.PARTIAL -> "سداد جزئي" to MadarSemanticTone.PRIMARY
                                        PaymentStatus.DUE -> "مستحق" to MadarSemanticTone.WARNING
                                        PaymentStatus.OVERDUE -> "متأخر" to MadarSemanticTone.ERROR
                                        PaymentStatus.PENDING_CONFIRMATION -> "بانتظار التأكيد" to MadarSemanticTone.NEUTRAL
                                    }
                                    MadarCard {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "${pay.subjectName} • ${pay.teacherName}",
                                                style = MadarTextScale.BodyStrong,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            StatusChip(label = statusText, tone = tone)
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = "${pay.title} — ${pay.amountSar.toInt()} ج.م",
                                            style = MadarTextScale.Body,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "المدفوع: ${pay.paidAmountSar.toInt()} ج.م • المتبقي: ${pay.remainingAmountSar.toInt()} ج.م",
                                            style = MadarTextScale.Caption,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        4 -> { // المدرسون
                            item(key = "teachers_hdr") {
                                SectionHeader(
                                    title = "المدرسون المرتبطون",
                                    actionLabel = if (child.canManageLinks) "ربط مدرس" else "متابعة فقط",
                                    onActionClick = if (child.canManageLinks) onLinkTeacher else null,
                                )
                            }
                            if (!child.canManageLinks) {
                                item(key = "teachers_perm_note") {
                                    Text(
                                        text = "صلاحية متابعة فقط. إضافة أو تعديل روابط المدرسين متاحة لولي الأمر الأساسي.",
                                        style = MadarTextScale.Caption,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                        emptyActionLabel = if (child.canManageLinks) "ربط مدرس" else null,
                                        onEmptyAction = if (child.canManageLinks) onLinkTeacher else null,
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
                    }
                }
            }
        }
    }

    if (showFullNameSheet && child != null) {
        val statusTone = when (child.trackingStatus) {
            TrackingStatus.ON_TRACK -> MadarSemanticTone.SUCCESS
            TrackingStatus.NEW_UPDATES -> MadarSemanticTone.PRIMARY
            TrackingStatus.NEEDS_ATTENTION -> MadarSemanticTone.WARNING
        }
        ModalBottomSheet(
            onDismissRequest = { showFullNameSheet = false },
            shape = MadarThemeTokens.shapes.bottomSheet,
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.testTag("child_name_bottom_sheet"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Avatar(
                        name = child.fullName,
                        accentIndex = child.avatarColorIndex,
                        size = 48.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = child.fullName,
                            style = MadarTextScale.Title,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${child.gradeLevel} • ${child.schoolName}",
                            style = MadarTextScale.Body,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                StatusChip(
                    label = if (child.trackingStatus == TrackingStatus.ON_TRACK) {
                        "متابعة منتظمة"
                    } else {
                        child.trackingStatus.labelAr
                    },
                    tone = statusTone,
                    showDot = true,
                )
                Button(
                    onClick = { showFullNameSheet = false },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("إغلاق", style = MadarTextScale.BodyStrong)
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showStudentInviteDialog) {
        AlertDialog(
            onDismissRequest = { showStudentInviteDialog = false },
            title = { Text("كود تفعيل حساب ${child?.fullName ?: "الطالب"}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when {
                        uiState.isCreatingStudentAccountInvitation && currentStudentInvite == null -> {
                            CircularProgressIndicator()
                            Text("يتم إنشاء كود آمن من الخادم...")
                        }
                        currentStudentInvite != null -> {
                            Text("شارك هذا الكود مع الطالب ليُنشئ حسابه ويرتبط بهذا الملف فقط.")
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MadarThemeTokens.shapes.card,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = currentStudentInvite.inviteCode,
                                    modifier = Modifier.padding(16.dp),
                                    style = MadarTextScale.Display,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Text(
                                text = "صالح حتى: ${currentStudentInvite.expiresAt}",
                                style = MadarTextScale.Caption,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "الكود للاستخدام مرة واحدة. لا تشاركه إلا مع الطالب المقصود.",
                                style = MadarTextScale.Caption,
                                color = ext.error,
                            )
                        }
                        else -> Text(
                            text = uiState.studentAccountInvitationError ?: "تعذر إصدار الكود. أغلق النافذة وحاول مرة أخرى.",
                            color = ext.error,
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

@Composable
private fun ChildCollapsingHeader(
    child: ChildStudent,
    collapsed: Boolean,
    onNameClick: () -> Unit,
) {
    val reduceMotion = MadarThemeTokens.reduceMotion
    val avatarSize by animateDpAsState(
        targetValue = if (collapsed) 36.dp else 48.dp,
        animationSpec = if (reduceMotion) tween(0) else MadarMotionDefaults.normalTween(),
        label = "child_header_avatar_size",
    )
    val verticalPadding by animateDpAsState(
        targetValue = if (collapsed) 8.dp else 12.dp,
        animationSpec = if (reduceMotion) tween(0) else MadarMotionDefaults.normalTween(),
        label = "child_header_padding",
    )
    val statusTone = when (child.trackingStatus) {
        TrackingStatus.ON_TRACK -> MadarSemanticTone.SUCCESS
        TrackingStatus.NEW_UPDATES -> MadarSemanticTone.PRIMARY
        TrackingStatus.NEEDS_ATTENTION -> MadarSemanticTone.WARNING
    }
    val statusLabel = if (child.trackingStatus == TrackingStatus.ON_TRACK) {
        "متابعة منتظمة"
    } else {
        child.trackingStatus.labelAr
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = verticalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Avatar(
            name = child.fullName,
            accentIndex = child.avatarColorIndex,
            size = avatarSize,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 48.dp)
                .clip(MadarThemeTokens.shapes.card)
                .clickable(onClick = onNameClick)
                .testTag("child_name_header"),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = child.fullName,
                style = MadarTextScale.Title,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            AnimatedVisibility(visible = !collapsed) {
                Text(
                    text = "${child.gradeLevel} • ${child.schoolName}",
                    style = MadarTextScale.Caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        StatusChip(
            label = statusLabel,
            tone = statusTone,
            showDot = true,
            modifier = Modifier.testTag("child_header_status_chip"),
        )
    }
}

@Composable
private fun WeeklyAttendanceMiniStrip(records: List<AttendanceRecord>) {
    val ext = MadarThemeTokens.colors
    MadarCard(modifier = Modifier.testTag("weekly_attendance_strip")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "ملخص الحضور الأسبوعي",
                style = MadarTextScale.BodyStrong,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "آخر ${records.size} حصص",
                style = MadarTextScale.Caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            records.forEach { rec ->
                val tone = when (rec.status) {
                    AttendanceStatus.PRESENT -> MadarSemanticTone.SUCCESS
                    AttendanceStatus.LATE -> MadarSemanticTone.WARNING
                    AttendanceStatus.EXCUSED -> MadarSemanticTone.PRIMARY
                    AttendanceStatus.ABSENT -> MadarSemanticTone.ERROR
                }
                val (bg, fg, border) = ext.semanticColors(tone)
                val shortCode = when (rec.status) {
                    AttendanceStatus.PRESENT -> "✓"
                    AttendanceStatus.LATE -> "!"
                    AttendanceStatus.EXCUSED -> "ع"
                    AttendanceStatus.ABSENT -> "✕"
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(bg)
                            .border(1.dp, border, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = shortCode,
                            style = MadarTextScale.BodyStrong,
                            color = fg,
                        )
                    }
                    Text(
                        text = rec.dateLabel.substringBefore(" "),
                        style = MadarTextScale.Caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactAttendanceCard(records: List<AttendanceRecord>) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MadarThemeTokens.shapes.card,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            records.forEachIndexed { index, rec ->
                val tone = when (rec.status) {
                    AttendanceStatus.PRESENT -> MadarSemanticTone.SUCCESS
                    AttendanceStatus.ABSENT -> MadarSemanticTone.ERROR
                    AttendanceStatus.LATE -> MadarSemanticTone.WARNING
                    AttendanceStatus.EXCUSED -> MadarSemanticTone.PRIMARY
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = rec.sessionTitle,
                            style = MadarTextScale.BodyStrong,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${rec.subjectName} • ${rec.teacherName} • ${rec.dateLabel}",
                            style = MadarTextScale.Caption,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    StatusChip(label = rec.status.labelAr, tone = tone, showDot = true)
                }
                if (index < records.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChildProgressRingCard(
    percent: Int?,
    subjectsCount: Int,
    evaluationsCount: Int,
) {
    val ext = MadarThemeTokens.colors
    val reduceMotion = MadarThemeTokens.reduceMotion
    val targetSweep = if (percent != null) (percent / 100f) * 360f else 0f
    val animSweep = remember(percent) { Animatable(if (reduceMotion) targetSweep else 0f) }

    LaunchedEffect(percent, reduceMotion) {
        if (percent != null) {
            if (reduceMotion) {
                animSweep.snapTo(targetSweep)
            } else {
                animSweep.snapTo(0f)
                animSweep.animateTo(
                    targetValue = targetSweep,
                    animationSpec = tween(
                        durationMillis = MadarMotionDefaults.CountUpDurationMs,
                        easing = MadarMotionDefaults.EnterEasing,
                    ),
                )
            }
        }
    }

    val ringColor = when {
        percent == null -> MaterialTheme.colorScheme.outline
        percent >= 80 -> ext.success
        percent >= 60 -> MaterialTheme.colorScheme.primary
        else -> ext.warning
    }
    val trackColor = MaterialTheme.colorScheme.outlineVariant
    val displayedPct = if (percent != null) rememberCountUpInt(target = percent, key = "ring_$percent") else null

    MadarCard(modifier = Modifier.testTag("child_progress_ring_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier.size(84.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(84.dp)) {
                    val strokePx = 8.dp.toPx()
                    val pad = strokePx / 2f
                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                    if (percent == null) {
                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(
                                width = strokePx,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
                                cap = StrokeCap.Round,
                            ),
                        )
                    } else {
                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = animSweep.value,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                        )
                    }
                }
                Text(
                    text = if (displayedPct != null) "$displayedPct%" else "—",
                    style = MadarTextScale.Title,
                    color = if (percent != null) ringColor else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "المؤشر العام للمستوى",
                    style = MadarTextScale.BodyStrong,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (percent != null) {
                        "متوسط التقييم عبر $subjectsCount مواد و$evaluationsCount تقييمات."
                    } else {
                        "لا توجد بيانات كافية بعد لعرض التطور. سيظهر المؤشر فور رصد أول نتائج."
                    },
                    style = MadarTextScale.Caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PaymentsProgressSummaryCard(payments: List<PaymentRecord>) {
    val ext = MadarThemeTokens.colors
    val reduceMotion = MadarThemeTokens.reduceMotion
    val totalAmount = remember(payments) { payments.sumOf { it.amountSar }.coerceAtLeast(1.0) }
    val paidAmount = remember(payments) { payments.sumOf { it.paidAmountSar } }
    val remainingAmount = remember(payments) { payments.sumOf { it.remainingAmountSar } }
    val paidRatio = (paidAmount / totalAmount).toFloat().coerceIn(0f, 1f)

    var played by remember(payments) { mutableStateOf(reduceMotion) }
    LaunchedEffect(payments) { played = true }
    val animatedRatio by animateFloatAsState(
        targetValue = if (played) paidRatio else 0f,
        animationSpec = if (reduceMotion) tween(0) else tween(MadarMotionDefaults.CountUpDurationMs),
        label = "payments_progress_bar",
    )

    MadarCard(modifier = Modifier.testTag("payments_summary_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "ملخص السداد",
                style = MadarTextScale.BodyStrong,
                color = MaterialTheme.colorScheme.onSurface,
            )
            StatusChip(
                label = if (remainingAmount <= 0.0) "مؤكد السداد" else "متبقي ${remainingAmount.toInt()} ج.م",
                tone = if (remainingAmount <= 0.0) MadarSemanticTone.SUCCESS else MadarSemanticTone.WARNING,
            )
        }
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(MadarThemeTokens.shapes.chip)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedRatio)
                    .fillMaxHeight()
                    .clip(MadarThemeTokens.shapes.chip)
                    .background(if (remainingAmount <= 0.0) ext.success else MaterialTheme.colorScheme.primary),
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "المدفوع: ${paidAmount.toInt()} ج.م",
                style = MadarTextScale.CaptionStrong,
                color = ext.success,
            )
            Text(
                text = "الإجمالي: ${totalAmount.toInt()} ج.م",
                style = MadarTextScale.Caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
