package com.example.presentation.screens.children

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.components.AppSegmentedTabItem
import com.example.core.components.AppSegmentedTabs
import com.example.core.components.Avatar
import com.example.core.components.EmptyState
import com.example.core.components.MadarCard
import com.example.core.components.StudentBarcodeCard
import com.example.core.components.MadarEmptyVisual
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarSectionStateFeedback
import com.example.core.components.MadarSkeletonVariant
import com.example.core.components.MadarSubjectProgressChart
import com.example.core.components.MadarTeacherCard
import com.example.core.components.SectionHeader
import com.example.core.components.SkeletonLoader
import com.example.core.components.StatusChip
import com.example.core.designsystem.MadarMotionDefaults
import com.example.core.designsystem.MadarSemanticTone
import com.example.core.designsystem.MadarSizes
import com.example.core.designsystem.MadarStaggeredReveal
import com.example.core.designsystem.MadarTextScale
import com.example.core.designsystem.MadarThemeTokens
import com.example.core.designsystem.rememberCountUpInt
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
    val ext = MadarThemeTokens.colors
    Scaffold(
        modifier = modifier.testTag("children_list_screen"),
        containerColor = MaterialTheme.colorScheme.background,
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
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    ChildrenListHeader()
                    EmptyState(
                        title = "لا يوجد أبناء مرتبطون حاليًا",
                        message = "استخدم كود الدعوة لربط ملف ابنك بسهولة.",
                        visual = MadarEmptyVisual.GENERAL,
                    )
                    DashedAddChildButton(onClick = onAddChildClick)
                }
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
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        item(key = "children_header") {
                            ChildrenListHeader()
                        }
                        itemsIndexed(children, key = { _, it -> it.id }) { index, child ->
                            MadarStaggeredReveal(index = index) {
                                EditorialStudentCard(
                                    student = child,
                                    onClick = { onChildClick(child.id) },
                                )
                            }
                        }
                        item(key = "add_child_dashed_btn") {
                            Spacer(Modifier.height(4.dp))
                            DashedAddChildButton(onClick = onAddChildClick)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChildrenListHeader() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = "الأبناء",
            style = MadarTextScale.Display,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "اختر الطالب لمتابعة مدرسيه وسجلاته",
            style = MadarTextScale.Body,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorialStudentCard(
    student: ChildStudent,
    onClick: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    val statusLabel = if (student.trackingStatus == TrackingStatus.ON_TRACK) {
        "متابعة منتظمة"
    } else {
        student.trackingStatus.labelAr
    }
    val statusTone = when (student.trackingStatus) {
        TrackingStatus.ON_TRACK -> MadarSemanticTone.PRIMARY
        TrackingStatus.NEW_UPDATES -> MadarSemanticTone.PRIMARY
        TrackingStatus.NEEDS_ATTENTION -> MadarSemanticTone.WARNING
    }

    MadarCard(
        modifier = Modifier.testTag("student_card_${student.id}"),
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Avatar(
                name = student.fullName,
                accentIndex = student.avatarColorIndex,
                size = 52.dp,
                containerColor = ext.heroGradientStart,
                contentColor = Color.White,
                borderColor = ext.goldAccent,
                borderWidth = 1.5.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = student.fullName,
                    style = MadarTextScale.Title.copy(fontSize = 18.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${student.teachersCount} مدرس · ${student.schoolName}",
                    style = MadarTextScale.Caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = "فتح ملف ${student.fullName}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(14.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StatusChip(
                label = statusLabel,
                tone = statusTone,
            )
            StatusChip(
                label = "${student.pendingHomeworkCount} واجبات معلقة",
                tone = if (student.pendingHomeworkCount > 0) MadarSemanticTone.WARNING else MadarSemanticTone.NEUTRAL,
            )
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = ext.hairline)
        Spacer(Modifier.height(10.dp))

        Text(
            text = "آخر نشاط: ${student.lastActivityText}",
            style = MadarTextScale.Caption,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DashedAddChildButton(onClick: () -> Unit) {
    val ext = MadarThemeTokens.colors
    val borderColor = ext.goldAccent.copy(alpha = 0.7f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clip(RoundedCornerShape(18.dp))
            .drawBehind {
                drawRoundRect(
                    color = borderColor,
                    cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f),
                    ),
                )
            }
            .clickable(onClick = onClick)
            .testTag("fab_link_child"),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = ext.goldLink,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = "إضافة ابن",
                style = MadarTextScale.BodyStrong,
                color = ext.goldLink,
            )
        }
    }
}

private val childSegmentedTabs = listOf(
    AppSegmentedTabItem(label = "عامة", testTag = "child_tab_0"),
    AppSegmentedTabItem(label = "المتابعة", testTag = "child_tab_1"),
    AppSegmentedTabItem(label = "المستوى", testTag = "child_tab_2"),
    AppSegmentedTabItem(label = "المدفوعات", testTag = "child_tab_3"),
    AppSegmentedTabItem(label = "المدرسون", testTag = "child_tab_4"),
)

private enum class FollowUpFilter(val label: String) {
    ATTENDANCE("الحضور"),
    HOMEWORK("الواجبات"),
    EXAMS("الاختبارات"),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    var followUpFilter by rememberSaveable { mutableStateOf(FollowUpFilter.ATTENDANCE) }

    val teachers = remember(uiState.allTeachers, uiState.selectedChildTeachers, uiState.selectedChild?.id, childId) {
        val selectedTeacherRows = (uiState.selectedChildTeachers as? ScreenUiState.Success)?.data.orEmpty()
            .filter { it.studentId == childId }
        if (uiState.selectedChild?.id == childId && selectedTeacherRows.isNotEmpty()) {
            selectedTeacherRows
        } else {
            uiState.allTeachers.filter { it.studentId == childId }
        }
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.testTag("child_profile_screen"),
    ) { padding ->
        if (child == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
            ) {
                CircularBackButton(onClick = onBack)
                Spacer(Modifier.height(16.dp))
                if (uiState.children is ScreenUiState.Success) {
                    EmptyState(
                        title = "ملف الطالب غير متوفر",
                        message = "تعذر العثور على بيانات هذا الطالب حاليًا.",
                        visual = MadarEmptyVisual.GENERAL,
                    )
                } else {
                    MadarScreenStateView(
                        state = uiState.children,
                        onRetry = onRetry,
                        modifier = Modifier.fillMaxSize(),
                    ) {}
                }
            }
            return@Scaffold
        }

        val firstName = child.fullName.trim().substringBefore(" ").ifBlank { child.fullName }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            // Custom Warm Cream Header: Back Circle + Avatar + Name/Meta + Status Pill
            ChildProfileTopHeader(
                child = child,
                onBack = onBack,
                onNameClick = { showFullNameSheet = true },
            )

            // 5 Segmented Tabs ("عامة", "المتابعة", "المستوى", "المدفوعات", "المدرسون")
            AppSegmentedTabs(
                tabs = childSegmentedTabs,
                selectedIndex = selectedTab,
                onTabSelected = { selectedTab = it },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )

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
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    when (currentTab) {
                        0 -> { // عامة (Page 2)
                            item(key = "student_account_invitation") {
                                MadarCard(shape = RoundedCornerShape(22.dp)) {
                                    Text(
                                        text = "حساب الطالب المستقل",
                                        style = MadarTextScale.Title.copy(fontSize = 17.sp),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    when {
                                        child.hasStudentAccount -> {
                                            StatusChip(
                                                label = "الحساب مفعّل",
                                                tone = MadarSemanticTone.SUCCESS,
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
                                            Spacer(Modifier.height(14.dp))
                                            Button(
                                                onClick = {
                                                    showStudentInviteDialog = true
                                                    onCreateStudentAccountInvitation(childId, false)
                                                },
                                                enabled = !uiState.isCreatingStudentAccountInvitation,
                                                shape = RoundedCornerShape(14.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.primary,
                                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                                ),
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

                            item(key = "overview_teachers_hdr") {
                                SectionHeader(
                                    title = "المدرسون المرتبطون",
                                    actionLabel = if (child.canManageLinks) "ربط مدرس" else "متابعة فقط",
                                    onActionClick = if (child.canManageLinks) onLinkTeacher else null,
                                    showArrow = false,
                                )
                            }
                            if (teachers.isEmpty()) {
                                item(key = "overview_teachers_empty") {
                                    EditorialEmptyCard(
                                        title = "لا يوجد مدرسون مرتبطون",
                                        subtitle = if (child.canManageLinks) "اضغط على ربط مدرس لإضافة معلم جديد" else "لم يتم ربط مدرسين بعد",
                                    )
                                }
                            } else {
                                items(teachers, key = { "ov_t_${it.id}" }) { teacher ->
                                    MadarCard(
                                        onClick = { onOpenTeacherDetails(child.id, teacher.id) },
                                        shape = RoundedCornerShape(20.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.PersonOutline,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.size(22.dp),
                                                )
                                            }
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                            ) {
                                                Text(
                                                    text = teacher.teacherName,
                                                    style = MadarTextScale.BodyStrong,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "${teacher.subjectName} · ${com.example.core.util.MadarDateTimeFormatter.formatScheduleLabel(teacher.nextSessionLabel)}",
                                                    style = MadarTextScale.Caption,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            StatusChip(
                                                label = "مفعّل",
                                                tone = MadarSemanticTone.PRIMARY,
                                            )
                                        }
                                    }
                                }
                            }

                            val barcodeTeachers = teachers.filter { !it.studentCode.isNullOrBlank() }
                            if (barcodeTeachers.isNotEmpty()) {
                                item(key = "overview_attendance_codes_hdr") {
                                    SectionHeader(
                                        title = "أكواد حضور ${child.fullName}",
                                        actionLabel = "خاص بكل مدرس",
                                        onActionClick = null,
                                        showArrow = false,
                                    )
                                }
                                items(barcodeTeachers, key = { "parent_qr_${it.id}" }) { teacher ->
                                    StudentBarcodeCard(
                                        studentName = child.fullName,
                                        teacherName = teacher.teacherName,
                                        subjectName = teacher.subjectName,
                                        studentCode = teacher.studentCode.orEmpty(),
                                    )
                                }
                            }

                            item(key = "overview_announcements_hdr") {
                                SectionHeader(
                                    title = "الإعلانات",
                                    actionLabel = "الكل",
                                    onActionClick = onOpenFullAnnouncements,
                                    showArrow = false,
                                )
                            }
                            if (announcements.isEmpty()) {
                                item(key = "overview_announcements_state") {
                                    if (uiState.announcements is ScreenUiState.Success) {
                                        EditorialEmptyCard(
                                            title = "لا توجد إعلانات",
                                            subtitle = "ستظهر إعلانات المدرسين هنا فور نشرها",
                                        )
                                    } else {
                                        MadarSectionStateFeedback(
                                            state = uiState.announcements,
                                            emptyTitle = "لا توجد إعلانات",
                                            emptyDescription = "ستظهر إعلانات المدرسين هنا فور نشرها",
                                            onRetry = onRetry,
                                            emptyActionLabel = null,
                                            loadingItemCount = 1,
                                        )
                                    }
                                }
                            } else {
                                items(announcements.take(3), key = { it.id }) { ann ->
                                    MadarCard(shape = RoundedCornerShape(20.dp)) {
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            StatusChip(
                                                label = ann.category.labelAr,
                                                tone = MadarSemanticTone.PRIMARY,
                                            )
                                            Text(
                                                text = com.example.core.util.MadarDateTimeFormatter.formatDate(ann.publishedAtLabel),
                                                style = MadarTextScale.Caption,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.align(Alignment.CenterVertically),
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

                        1 -> { // المتابعة (Pages 5, 6, 7 — 3 Sub-filters ONLY: الحضور / الواجبات / الاختبارات)
                            item(key = "followup_filters") {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    items(FollowUpFilter.entries) { filter ->
                                        val selected = followUpFilter == filter
                                        Surface(
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = MadarSizes.chipMinHeight)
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
                                                    ext.hairlineStrong
                                                },
                                            ),
                                            shadowElevation = 0.dp,
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 9.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = filter.label,
                                                    style = MadarTextScale.CaptionStrong,
                                                    color = if (selected) {
                                                        MaterialTheme.colorScheme.onPrimary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    },
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            when (followUpFilter) {
                                FollowUpFilter.ATTENDANCE -> { // Page 5
                                    item(key = "att_action") {
                                        SectionHeader(
                                            title = "سجل الحضور والغياب",
                                            actionLabel = "الشاشة الكاملة",
                                            onActionClick = { onOpenFullAttendance(child.id) },
                                            showArrow = false,
                                        )
                                    }
                                    if (attendance.isEmpty()) {
                                        item(key = "att_state") {
                                            if (uiState.attendance is ScreenUiState.Success) {
                                                EditorialEmptyCard(
                                                    title = "لا توجد سجلات حضور",
                                                    subtitle = "سيظهر سجل الحضور والغياب الخاص بـ ${child.fullName} هنا",
                                                )
                                            } else {
                                                MadarSectionStateFeedback(
                                                    state = uiState.attendance,
                                                    emptyTitle = "لا توجد سجلات حضور",
                                                    emptyDescription = "سيظهر سجل الحضور والغياب الخاص بـ ${child.fullName} هنا.",
                                                    onRetry = onRetry,
                                                    emptyActionLabel = null,
                                                )
                                            }
                                        }
                                    } else {
                                        items(attendance, key = { "att_${it.id}" }) { rec ->
                                            val tone = when (rec.status) {
                                                AttendanceStatus.PRESENT -> MadarSemanticTone.SUCCESS
                                                AttendanceStatus.ABSENT -> MadarSemanticTone.ERROR
                                                AttendanceStatus.LATE -> MadarSemanticTone.WARNING
                                                AttendanceStatus.EXCUSED -> MadarSemanticTone.PRIMARY
                                            }
                                            val (iconBg, iconFg, _) = ext.semanticColors(tone)
                                            MadarCard(shape = RoundedCornerShape(20.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(42.dp)
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .background(iconBg),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Schedule,
                                                            contentDescription = null,
                                                            tint = iconFg,
                                                            modifier = Modifier.size(20.dp),
                                                        )
                                                    }
                                                    Column(
                                                        modifier = Modifier.weight(1f),
                                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                                    ) {
                                                        Text(
                                                            text = rec.sessionTitle,
                                                            style = MadarTextScale.BodyStrong,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                        Text(
                                                            text = "${rec.teacherName} · ${com.example.core.util.MadarDateTimeFormatter.formatDate(rec.dateLabel)}",
                                                            style = MadarTextScale.Caption,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                    StatusChip(label = rec.status.labelAr, tone = tone)
                                                }
                                            }
                                        }
                                    }
                                }

                                FollowUpFilter.HOMEWORK -> { // Page 6
                                    item(key = "hw_hdr") {
                                        SectionHeader(
                                            title = "واجبات $firstName",
                                            actionLabel = "مركز الواجبات",
                                            onActionClick = onOpenFullHomework,
                                            showArrow = false,
                                        )
                                    }
                                    if (homework.isEmpty()) {
                                        item(key = "hw_state") {
                                            if (uiState.homework is ScreenUiState.Success) {
                                                EditorialEmptyCard(
                                                    title = "لا توجد واجبات",
                                                    subtitle = "ستظهر الواجبات المضافة من المدرسين هنا",
                                                )
                                            } else {
                                                MadarSectionStateFeedback(
                                                    state = uiState.homework,
                                                    emptyTitle = "لا توجد واجبات",
                                                    emptyDescription = "ستظهر الواجبات المضافة من المدرسين هنا.",
                                                    onRetry = onRetry,
                                                    emptyActionLabel = null,
                                                )
                                            }
                                        }
                                    } else {
                                        items(homework, key = { "hw_${it.id}" }) { task ->
                                            val hwTone = when (task.status) {
                                                HomeworkStatus.COMPLETED -> MadarSemanticTone.SUCCESS
                                                HomeworkStatus.OVERDUE -> MadarSemanticTone.ERROR
                                                HomeworkStatus.TODAY, HomeworkStatus.UPCOMING -> MadarSemanticTone.WARNING
                                                HomeworkStatus.ALL -> MadarSemanticTone.NEUTRAL
                                            }
                                            MadarCard(shape = RoundedCornerShape(20.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = task.title,
                                                        style = MadarTextScale.BodyStrong,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    Spacer(Modifier.width(8.dp))
                                                    StatusChip(label = task.status.labelAr, tone = hwTone)
                                                }
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    text = "${task.subjectName} · ${task.teacherName} · ${com.example.core.util.MadarDateTimeFormatter.formatDate(task.dueDateLabel)}",
                                                    style = MadarTextScale.Caption,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }

                                FollowUpFilter.EXAMS -> { // Page 7
                                    item(key = "exams_hdr") {
                                        SectionHeader(
                                            title = "اختبارات $firstName",
                                            actionLabel = "مركز الاختبارات",
                                            onActionClick = { onOpenFullExams(child.id) },
                                            showArrow = false,
                                        )
                                    }
                                    if (exams.isEmpty()) {
                                        item(key = "exams_state") {
                                            if (uiState.exams is ScreenUiState.Success) {
                                                EditorialEmptyCard(
                                                    title = "لا توجد اختبارات",
                                                    subtitle = "ستظهر مواعيد الاختبارات ونتائج $firstName هنا",
                                                )
                                            } else {
                                                MadarSectionStateFeedback(
                                                    state = uiState.exams,
                                                    emptyTitle = "لا توجد اختبارات أو نتائج",
                                                    emptyDescription = "ستظهر مواعيد الاختبارات ونتائج ${child.fullName} هنا فور نشرها.",
                                                    onRetry = onRetry,
                                                    emptyActionLabel = null,
                                                )
                                            }
                                        }
                                    } else {
                                        items(exams, key = { "ex_${it.id}" }) { ex ->
                                            val scoreRatio = if (ex.score != null && ex.maxScore != null && ex.maxScore > 0.0) {
                                                (ex.score / ex.maxScore).toFloat().coerceIn(0f, 1f)
                                            } else null
                                            val scorePctLabel = scoreRatio?.let { "${(it * 100f).roundToInt()}%" }
                                                ?: ex.status.labelAr

                                            MadarCard(shape = RoundedCornerShape(20.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = ex.title,
                                                        style = MadarTextScale.BodyStrong,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    Spacer(Modifier.width(8.dp))
                                                    Text(
                                                        text = scorePctLabel,
                                                        style = MadarTextScale.Title.copy(fontSize = 18.sp),
                                                        color = if (scoreRatio != null) {
                                                            MaterialTheme.colorScheme.onSurface
                                                        } else {
                                                            ext.goldLink
                                                        },
                                                        maxLines = 1,
                                                        softWrap = false,
                                                    )
                                                }
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    text = "${ex.subjectName} · ${ex.teacherName} · ${com.example.core.util.MadarDateTimeFormatter.formatDate(ex.dateLabel)}",
                                                    style = MadarTextScale.Caption,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (scoreRatio != null) {
                                                    Spacer(Modifier.height(12.dp))
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(8.dp)
                                                            .clip(CircleShape)
                                                            .background(ext.linenSurface),
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth(scoreRatio)
                                                                .fillMaxHeight()
                                                                .clip(CircleShape)
                                                                .background(ext.goldAccent),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        2 -> { // المستوى والتقارير (Page 8)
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
                                val primarySubjectTeacher = progress.firstOrNull()?.let { "${it.subjectName} · ${it.teacherName}" }
                                    ?: teachers.firstOrNull()?.let { "${it.subjectName} · ${it.teacherName}" }
                                ChildProgressRingCard(
                                    percent = averagePercent,
                                    subjectTeacherSubtitle = primarySubjectTeacher,
                                    subjectsCount = progress.size,
                                    evaluationsCount = evaluations.size,
                                )
                            }

                            if (progress.isNotEmpty() || evaluations.isNotEmpty()) {
                                items(progress, key = { it.teacherId }) { series ->
                                    MadarSubjectProgressChart(series = series)
                                }
                                items(evaluations, key = { it.id }) { ev ->
                                    MadarCard(shape = RoundedCornerShape(20.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "${ev.subjectName} · ${ev.teacherName}",
                                                style = MadarTextScale.BodyStrong,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 2,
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
                            } else if (uiState.progressSeries !is ScreenUiState.Success && uiState.evaluations !is ScreenUiState.Success) {
                                val combinedLevelState: ScreenUiState<List<Any>> = when {
                                    uiState.progressSeries is ScreenUiState.Loading || uiState.evaluations is ScreenUiState.Loading -> ScreenUiState.Loading
                                    uiState.progressSeries is ScreenUiState.NoInternet -> uiState.progressSeries
                                    uiState.evaluations is ScreenUiState.NoInternet -> uiState.evaluations
                                    uiState.progressSeries is ScreenUiState.Error -> uiState.progressSeries
                                    uiState.evaluations is ScreenUiState.Error -> uiState.evaluations
                                    else -> ScreenUiState.Success(emptyList())
                                }
                                item(key = "level_state") {
                                    MadarSectionStateFeedback(
                                        state = combinedLevelState,
                                        emptyTitle = "لا توجد تقييمات",
                                        emptyDescription = "ستظهر تقييمات المدرسين الخاصة بـ ${child.fullName} فور نشرها.",
                                        onRetry = onRetry,
                                        emptyActionLabel = null,
                                    )
                                }
                            }

                            item(key = "reports_hdr") {
                                SectionHeader(
                                    title = "التقارير الشهرية",
                                    actionLabel = "كل التقارير",
                                    onActionClick = { onOpenFullReports(child.id) },
                                    showArrow = false,
                                )
                            }
                            if (reports.isEmpty()) {
                                item(key = "reports_state") {
                                    if (uiState.reports is ScreenUiState.Success) {
                                        EditorialEmptyCard(
                                            title = "لا توجد تقارير شهرية",
                                            subtitle = "لم تصدر تقارير شهرية بعد",
                                        )
                                    } else {
                                        MadarSectionStateFeedback(
                                            state = uiState.reports,
                                            emptyTitle = "لا توجد تقارير شهرية",
                                            emptyDescription = "لم تصدر تقارير شهرية بعد.",
                                            onRetry = onRetry,
                                            emptyActionLabel = null,
                                        )
                                    }
                                }
                            } else {
                                items(reports, key = { it.id }) { rep ->
                                    MadarCard(shape = RoundedCornerShape(20.dp)) {
                                        Text(rep.category.labelAr, style = MadarTextScale.BodyStrong)
                                        Text(
                                            text = "${rep.teacherName} · ${rep.periodLabel}",
                                            style = MadarTextScale.Caption,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(rep.summaryText, style = MadarTextScale.Body)
                                    }
                                }
                            }
                        }

                        3 -> { // المدفوعات (Page 9)
                            if (payments.isNotEmpty()) {
                                item(key = "payments_summary_bar") {
                                    PaymentsProgressSummaryCard(payments = payments)
                                }
                            }
                            item(key = "payments_hdr") {
                                SectionHeader(
                                    title = "مدفوعات $firstName",
                                    actionLabel = "المركز المالي",
                                    onActionClick = onOpenFullPayments,
                                    showArrow = false,
                                )
                            }
                            if (payments.isEmpty()) {
                                item(key = "payments_state") {
                                    if (uiState.payments is ScreenUiState.Success) {
                                        EditorialEmptyCard(
                                            title = "لا توجد مستحقات أو مدفوعات",
                                            subtitle = "ستظهر الفواتير والاشتراكات الخاصة بـ $firstName هنا",
                                        )
                                    } else {
                                        MadarSectionStateFeedback(
                                            state = uiState.payments,
                                            emptyTitle = "لا توجد مستحقات أو مدفوعات",
                                            emptyDescription = "ستظهر الفواتير والاشتراكات الخاصة بـ ${child.fullName} مفصولة لكل مدرس هنا.",
                                            onRetry = onRetry,
                                            emptyActionLabel = null,
                                        )
                                    }
                                }
                            } else {
                                items(payments, key = { it.id }) { pay ->
                                    val (statusText, tone) = when (pay.status) {
                                        PaymentStatus.PAID -> "مؤكد السداد" to MadarSemanticTone.SUCCESS
                                        PaymentStatus.PARTIAL -> "سداد جزئي" to MadarSemanticTone.PRIMARY
                                        PaymentStatus.DUE -> "مستحق" to MadarSemanticTone.WARNING
                                        PaymentStatus.OVERDUE -> "متأخر" to MadarSemanticTone.ERROR
                                        PaymentStatus.PENDING_CONFIRMATION -> "بانتظار التأكيد" to MadarSemanticTone.NEUTRAL
                                    }
                                    MadarCard(shape = RoundedCornerShape(20.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = pay.title,
                                                style = MadarTextScale.BodyStrong,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            StatusChip(label = statusText, tone = tone)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "${pay.subjectName} · ${pay.teacherName}",
                                            style = MadarTextScale.Caption,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "${pay.amountSar.toInt()} ج.م",
                                                style = MadarTextScale.Title.copy(fontSize = 18.sp),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                            Text(
                                                text = "المدفوع ${pay.paidAmountSar.toInt()} · المتبقي ${pay.remainingAmountSar.toInt()}",
                                                style = MadarTextScale.Caption,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.End,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        4 -> { // المدرسون (Page 10)
                            item(key = "teachers_hdr") {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    SectionHeader(
                                        title = "جميع مدرسي $firstName",
                                        actionLabel = if (child.canManageLinks) "إضافة مدرس" else "متابعة فقط",
                                        onActionClick = if (child.canManageLinks) onLinkTeacher else null,
                                        showArrow = false,
                                    )
                                    Text(
                                        text = "بيانات كل مدرس مستقلة تمامًا عن الآخرين",
                                        style = MadarTextScale.Caption,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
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
                        containerColor = ext.heroGradientStart,
                        contentColor = Color.White,
                        borderColor = ext.goldAccent,
                        borderWidth = 1.5.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = child.fullName,
                            style = MadarTextScale.Title,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${child.gradeLevel} · ${child.schoolName}",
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
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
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
private fun CircularBackButton(onClick: () -> Unit) {
    val ext = MadarThemeTokens.colors
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.hairlineStrong),
        shadowElevation = 0.dp,
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(48.dp)
                .testTag("top_bar_back"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "رجوع",
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun ChildProfileTopHeader(
    child: ChildStudent,
    onBack: () -> Unit,
    onNameClick: () -> Unit,
) {
    val ext = MadarThemeTokens.colors
    val statusTone = when (child.trackingStatus) {
        TrackingStatus.ON_TRACK -> MadarSemanticTone.PRIMARY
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
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CircularBackButton(onClick = onBack)
        Avatar(
            name = child.fullName,
            accentIndex = child.avatarColorIndex,
            size = 44.dp,
            containerColor = ext.heroGradientStart,
            contentColor = Color.White,
            borderColor = ext.goldAccent,
            borderWidth = 1.5.dp,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onNameClick)
                .testTag("child_name_header"),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = child.fullName,
                style = MadarTextScale.Title.copy(fontSize = 18.sp),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${child.teachersCount} مدرس · ${child.schoolName}",
                style = MadarTextScale.Caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        StatusChip(
            label = statusLabel,
            tone = statusTone,
            modifier = Modifier.testTag("child_header_status_chip"),
        )
    }
}

@Composable
private fun EditorialEmptyCard(
    title: String,
    subtitle: String,
) {
    val ext = MadarThemeTokens.colors
    MadarCard(shape = RoundedCornerShape(22.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(ext.linenSurface),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = title,
                style = MadarTextScale.BodyStrong,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = subtitle,
                style = MadarTextScale.Caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ChildProgressRingCard(
    percent: Int?,
    subjectTeacherSubtitle: String?,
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

    val ringColor = if (percent == null) ext.hairlineStrong else ext.goldAccent
    val trackColor = ext.linenSurface
    val displayedPct = if (percent != null) rememberCountUpInt(target = percent, key = "ring_$percent") else null

    MadarCard(
        modifier = Modifier.testTag("child_progress_ring_card"),
        shape = RoundedCornerShape(22.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "تطور المستوى",
                    style = MadarTextScale.Title.copy(fontSize = 18.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!subjectTeacherSubtitle.isNullOrBlank()) {
                    Text(
                        text = subjectTeacherSubtitle,
                        style = MadarTextScale.Caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = if (percent != null) {
                        "متوسط التقييم عبر $subjectsCount مواد و$evaluationsCount تقييمات."
                    } else {
                        "لا توجد نتائج كافية لرسم المسار بعد"
                    },
                    style = MadarTextScale.Caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            val ringSize = MadarSizes.statusRingLg * LocalDensity.current.fontScale.coerceIn(1f, 1.3f)
            Box(
                modifier = Modifier.size(ringSize),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(ringSize)) {
                    val strokePx = 7.dp.toPx()
                    val pad = strokePx / 2f
                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                    if (percent != null) {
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
                    style = MadarTextScale.Title.copy(fontSize = 19.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun PaymentsProgressSummaryCard(payments: List<PaymentRecord>) {
    val ext = MadarThemeTokens.colors
    val mintMuted = Color(0xFFB9D5CC)
    val paidAmount = remember(payments) { payments.sumOf { it.paidAmountSar } }
    val remainingAmount = remember(payments) { payments.sumOf { it.remainingAmountSar } }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("payments_summary_card"),
        shape = RoundedCornerShape(22.dp),
        color = ext.heroGradientStart,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "المتبقي",
                style = MadarTextScale.Caption,
                color = mintMuted,
            )
            Text(
                text = "${remainingAmount.toInt()} ج.م",
                style = MadarTextScale.Display.copy(fontSize = 28.sp, fontWeight = FontWeight.SemiBold),
                color = Color.White,
            )
            Text(
                text = "المدفوع ${paidAmount.toInt()} ج.م · ${if (remainingAmount <= 0.0) "كل شيء مسدد" else "مستحق الدفع"}",
                style = MadarTextScale.Caption,
                color = mintMuted,
            )
        }
    }
}
