package com.example.presentation.screens.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.core.components.StudentBarcodeCard
import com.example.domain.model.AttendanceStatus
import com.example.domain.model.ExamStatus
import com.example.domain.model.HomeworkStatus
import com.example.domain.model.OnlineAssessmentActivityType
import com.example.domain.model.ScreenUiState
import com.example.domain.model.UpcomingScheduleItem
import com.example.presentation.screens.home.OfflineSyncStatusCard
import com.example.presentation.screens.student.cosmic.CosmicBackground
import com.example.presentation.screens.student.cosmic.CosmicBadge
import com.example.presentation.screens.student.cosmic.CosmicCard
import com.example.presentation.screens.student.cosmic.CosmicIconActionButton
import com.example.presentation.screens.student.cosmic.CosmicPalette
import com.example.presentation.screens.student.cosmic.CosmicPlanetNode
import com.example.presentation.screens.student.cosmic.CosmicScreenStateView
import com.example.presentation.screens.student.cosmic.CosmicSunNode
import com.example.presentation.screens.student.cosmic.StudentCosmicTheme
import com.example.presentation.state.StudentDashboardUiState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun StudentHomeScreen(
    uiState: StudentDashboardUiState,
    isPreviewMode: Boolean,
    onOpenNotifications: () -> Unit,
    onOpenTeacherDetails: (String) -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenHomework: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenAttendance: () -> Unit,
    onOpenAnnouncements: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenMessaging: () -> Unit = {},
    onOpenPersonalSchedule: () -> Unit = {},
    onOpenOnlineExams: () -> Unit = {},
    onOpenOnlineRecitations: () -> Unit = {},
    onOpenQuestionRecitations: () -> Unit = {},
    onOpenPayments: () -> Unit = {},
) {
    StudentCosmicTheme {
        CosmicBackground(modifier = modifier) {
            val profile = (uiState.profile as? ScreenUiState.Success)?.data
            val attendanceCodeTeachers = (uiState.teachers as? ScreenUiState.Success)?.data.orEmpty()
                .filter { !it.studentCode.isNullOrBlank() }
            val attendanceCodeCount = attendanceCodeTeachers.size
            val studentName = profile?.fullName ?: "الطالب"
            var showAttendanceCodes by remember { mutableStateOf(false) }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .testTag("student_home_screen"),
                contentPadding = PaddingValues(bottom = 112.dp, top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // 1. Cosmic Brand Top Bar
                item(key = "student_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "مدارك",
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = CosmicPalette.TextPrimary,
                                )
                                if (isPreviewMode) {
                                    CosmicBadge(text = "معاينة", accentColor = CosmicPalette.Gold)
                                }
                            }
                            if (!profile?.gradeLevel.isNullOrBlank()) {
                                Text(
                                    text = profile?.gradeLevel.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CosmicPalette.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        CosmicIconActionButton(
                            icon = Icons.Rounded.ChatBubbleOutline,
                            contentDescription = "التواصل مع المدرسين",
                            onClick = onOpenMessaging,
                            testTag = "student_home_contact_teacher",
                        )
                        CosmicIconActionButton(
                            icon = Icons.Rounded.Notifications,
                            contentDescription = "الإشعارات",
                            onClick = onOpenNotifications,
                            badgeCount = uiState.unreadNotificationsCount,
                            testTag = "student_home_notifications_btn",
                        )
                    }
                }

                // 2. Greeting
                item(key = "student_greeting") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "أهلًا، $studentName",
                            style = MaterialTheme.typography.headlineMedium,
                            color = CosmicPalette.TextPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "كل يومك بيدور حواليك",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CosmicPalette.TextSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                item(key = "student_offline_sync_status") {
                    OfflineSyncStatusCard(
                        status = uiState.offlineSyncStatus,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                if (uiState.profile !is ScreenUiState.Success) {
                    item(key = "student_profile_state") {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            CosmicScreenStateView(
                                state = uiState.profile,
                                onRetry = onRetry,
                            ) { }
                        }
                    }
                } else {
                    val studentHomework = (uiState.homework as? ScreenUiState.Success)?.data.orEmpty()
                    val overdueHwCount = studentHomework.count { it.status == HomeworkStatus.OVERDUE }
                    val todayHwCount = studentHomework.count { it.status == HomeworkStatus.TODAY }
                    val pendingHwCount = if (studentHomework.isNotEmpty()) {
                        studentHomework.count {
                            it.status == HomeworkStatus.TODAY ||
                                it.status == HomeworkStatus.OVERDUE ||
                                it.status == HomeworkStatus.UPCOMING
                        }
                    } else {
                        profile?.pendingHomeworkCount ?: 0
                    }

                    val studentExams = (uiState.exams as? ScreenUiState.Success)?.data.orEmpty()
                    val upcomingExamCount = if (studentExams.isNotEmpty()) {
                        studentExams.count { it.status == ExamStatus.UPCOMING }
                    } else {
                        profile?.upcomingExamsCount ?: 0
                    }
                    val gradedExamCount = studentExams.count { it.status == ExamStatus.GRADED }

                    val studentAttendance = (uiState.attendance as? ScreenUiState.Success)?.data.orEmpty()
                    val attendanceValue = if (studentAttendance.isNotEmpty()) {
                        val presentCount = studentAttendance.count {
                            it.status == AttendanceStatus.PRESENT || it.status == AttendanceStatus.LATE
                        }
                        "${(presentCount * 100) / studentAttendance.size}%"
                    } else if (profile?.todayAttendanceLabel?.contains("حاضر") == true) {
                        "حاضر"
                    } else {
                        "مجدول"
                    }

                    val nextItem = (uiState.upcomingItems as? ScreenUiState.Success)?.data?.firstOrNull()
                    val followUpSentence = buildCosmicFollowUpSentence(
                        overdueHwCount = overdueHwCount,
                        todayHwCount = todayHwCount,
                        pendingHwCount = pendingHwCount,
                        upcomingExamCount = upcomingExamCount,
                    )
                    val personalItems = (uiState.personalItems as? ScreenUiState.Success)?.data.orEmpty()
                    val openPersonalCount = personalItems.count { !it.isCompleted }
                    val questionRecitationsCount = (uiState.onlineAssessmentsV2 as? ScreenUiState.Success)
                        ?.data?.count { it.activityType == OnlineAssessmentActivityType.RECITATION } ?: 0

                    // 3. Solar System Orbital Hub
                    item(key = "student_solar_orbit") {
                        StudentSolarOrbit(
                            nextItem = nextItem,
                            followUpSentence = followUpSentence,
                            availableExamsCount = uiState.availableOnlineExamsCount,
                            pendingRecitationsCount = uiState.pendingOnlineRecitationsCount,
                            questionRecitationsCount = questionRecitationsCount,
                            attendanceValue = attendanceValue,
                            attendanceCodeCount = attendanceCodeCount,
                            openPersonalCount = openPersonalCount,
                            pendingHwCount = pendingHwCount,
                            onSunClick = {
                                if (nextItem != null) {
                                    if (nextItem.isExam) onOpenExams()
                                    else onOpenTeacherDetails(nextItem.teacherId)
                                } else {
                                    onOpenReports()
                                }
                            },
                            onOpenOnlineExams = onOpenOnlineExams,
                            onOpenOnlineRecitations = onOpenOnlineRecitations,
                            onOpenQuestionRecitations = onOpenQuestionRecitations,
                            onOpenAttendance = onOpenAttendance,
                            onOpenBarcode = {
                                if (attendanceCodeCount > 0) showAttendanceCodes = true
                                else onOpenAttendance()
                            },
                            onOpenPersonalSchedule = onOpenPersonalSchedule,
                            onOpenHomework = onOpenHomework,
                        )
                    }

                    // 4. Concise Status Line
                    item(key = "student_follow_up_summary") {
                        CosmicCard(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            borderColor = CosmicPalette.Border,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            onClick = onOpenReports,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (followUpSentence == "كل حاجة تمام") {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = CosmicPalette.Lime,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Text(
                                    text = followUpSentence,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = CosmicPalette.TextPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "التقارير",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CosmicPalette.Cyan,
                                )
                            }
                        }
                    }

                    // 5. Preserved Secondary Shortcuts (Schedule, Exams/Results, Announcements, Reports)
                    item(key = "student_quick_links_grid") {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CosmicQuickLinkTile(
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("student_qa_exams"),
                                    title = "الاختبارات",
                                    subtitle = when {
                                        upcomingExamCount == 1 -> "اختبار واحد"
                                        upcomingExamCount > 1 -> "$upcomingExamCount اختبارات"
                                        gradedExamCount == 1 -> "نتيجة واحدة"
                                        gradedExamCount > 1 -> "$gradedExamCount نتائج"
                                        else -> "الكل تمام"
                                    },
                                    icon = Icons.Rounded.Quiz,
                                    accent = CosmicPalette.Gold,
                                    onClick = onOpenExams,
                                )
                                CosmicQuickLinkTile(
                                    modifier = Modifier.weight(1f),
                                    title = "الجدول",
                                    subtitle = "مدار الأسبوع",
                                    icon = Icons.Rounded.CalendarMonth,
                                    accent = CosmicPalette.Cyan,
                                    onClick = onOpenSchedule,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CosmicQuickLinkTile(
                                    modifier = Modifier.weight(1f),
                                    title = "الإعلانات",
                                    subtitle = "تنبيهات المدرسين",
                                    icon = Icons.Rounded.Campaign,
                                    accent = CosmicPalette.Pink,
                                    onClick = onOpenAnnouncements,
                                )
                                CosmicQuickLinkTile(
                                    modifier = Modifier.weight(1f),
                                    title = "التقارير",
                                    subtitle = "حلقات التقدّم",
                                    icon = Icons.Rounded.BarChart,
                                    accent = CosmicPalette.Lime,
                                    onClick = onOpenReports,
                                )
                            }
                        }
                    }
                    item(key = "student_payments_shortcut") {
                        CosmicCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .testTag("student_qa_payments"),
                            borderColor = CosmicPalette.Gold,
                            contentPadding = PaddingValues(16.dp),
                            onClick = onOpenPayments,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = CosmicPalette.Gold,
                                    modifier = Modifier.size(24.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "المدفوعات",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = CosmicPalette.TextPrimary,
                                    )
                                    Text(
                                        text = "عرض الشهور التي تم السداد عنها وإيصالات كل مدرس",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CosmicPalette.TextSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showAttendanceCodes) {
                Dialog(onDismissRequest = { showAttendanceCodes = false }) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 680.dp)
                            .testTag("student_attendance_codes_dialog"),
                        shape = RoundedCornerShape(28.dp),
                        color = CosmicPalette.Surface,
                        border = BorderStroke(1.dp, CosmicPalette.Border),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        "أكواد الحضور",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = CosmicPalette.TextPrimary,
                                    )
                                    Text(
                                        "اعرض كودك مباشرةً للمدرس المرتبط به.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CosmicPalette.TextSecondary,
                                    )
                                }
                                IconButton(
                                    onClick = { showAttendanceCodes = false },
                                    modifier = Modifier.testTag("student_attendance_codes_close"),
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "إغلاق",
                                        tint = CosmicPalette.TextPrimary,
                                    )
                                }
                            }
                            HorizontalDivider(color = CosmicPalette.BorderSubtle)
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 540.dp),
                                contentPadding = PaddingValues(bottom = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(attendanceCodeTeachers, key = { "home_barcode_${it.id}" }) { teacher ->
                                    StudentBarcodeCard(
                                        studentName = studentName,
                                        teacherName = teacher.teacherName,
                                        subjectName = teacher.subjectName,
                                        studentCode = teacher.studentCode.orEmpty(),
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

@Composable
private fun StudentSolarOrbit(
    nextItem: UpcomingScheduleItem?,
    followUpSentence: String,
    availableExamsCount: Int,
    pendingRecitationsCount: Int,
    questionRecitationsCount: Int,
    attendanceValue: String,
    attendanceCodeCount: Int,
    openPersonalCount: Int,
    pendingHwCount: Int,
    onSunClick: () -> Unit,
    onOpenOnlineExams: () -> Unit,
    onOpenOnlineRecitations: () -> Unit,
    onOpenQuestionRecitations: () -> Unit,
    onOpenAttendance: () -> Unit,
    onOpenBarcode: () -> Unit,
    onOpenPersonalSchedule: () -> Unit,
    onOpenHomework: () -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        val compactFallback = maxWidth < 330.dp || fontScale > 1.35f
        if (compactFallback) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CosmicSunNode(
                    size = 136.dp,
                    onClick = onSunClick,
                    modifier = Modifier.testTag("student_today_card"),
                ) {
                    SolarSunContent(nextItem = nextItem, followUpSentence = followUpSentence)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CosmicPlanetNode(
                        title = "امتحانات",
                        subtitle = availableExamsCount.toString(),
                        accentColor = CosmicPalette.Lime,
                        onClick = onOpenOnlineExams,
                        size = 78.dp,
                        testTag = "student_home_online_exams_card",
                    )
                    CosmicPlanetNode(
                        title = "تسميع بالأسئلة",
                        subtitle = questionRecitationsCount.toString(),
                        accentColor = CosmicPalette.Cyan,
                        onClick = onOpenQuestionRecitations,
                        size = 78.dp,
                        testTag = "student_home_question_recitations_card",
                    )
                    CosmicPlanetNode(
                        title = "تسميع صوتي",
                        subtitle = pendingRecitationsCount.toString(),
                        accentColor = CosmicPalette.Gold,
                        onClick = onOpenOnlineRecitations,
                        size = 78.dp,
                        testTag = "student_home_audio_recitations_card",
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CosmicPlanetNode(
                        title = "الحضور",
                        subtitle = attendanceValue,
                        accentColor = CosmicPalette.Pink,
                        onClick = onOpenAttendance,
                        size = 78.dp,
                        testTag = "student_qa_attendance",
                    )
                    CosmicPlanetNode(
                        title = "باركود",
                        icon = Icons.Rounded.QrCodeScanner,
                        accentColor = CosmicPalette.TextPrimary,
                        onClick = onOpenBarcode,
                        size = 78.dp,
                        testTag = "student_attendance_code_shortcut",
                    )
                    CosmicPlanetNode(
                        title = "جدولي",
                        subtitle = if (openPersonalCount > 0) openPersonalCount.toString() else "✓",
                        accentColor = CosmicPalette.Cyan,
                        onClick = onOpenPersonalSchedule,
                        size = 78.dp,
                        testTag = "student_personal_schedule_card",
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CosmicPlanetNode(
                        title = "الواجبات",
                        subtitle = if (pendingHwCount > 0) pendingHwCount.toString() else "✓",
                        accentColor = CosmicPalette.Lime,
                        onClick = onOpenHomework,
                        size = 78.dp,
                        testTag = "student_qa_homework",
                    )
                }
            }
        } else {
            val density = LocalDensity.current
            val stageSize = minOf(maxWidth, 384.dp)
            val sunSize = stageSize * 0.34f
            val planetSize = (stageSize * 0.205f).coerceIn(68.dp, 80.dp)
            val orbitRadius = (stageSize - planetSize) / 2f - 4.dp
            val orbitRadiusPx = with(density) { orbitRadius.toPx() }
            val sunSizePx = with(density) { sunSize.toPx() }

            Box(
                modifier = Modifier
                    .size(stageSize)
                    .testTag("student_online_feature_cards"),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(
                        color = CosmicPalette.Border.copy(alpha = 0.55f),
                        radius = orbitRadiusPx,
                        center = c,
                        style = Stroke(
                            width = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
                        ),
                    )
                    drawCircle(
                        color = CosmicPalette.Border.copy(alpha = 0.30f),
                        radius = (orbitRadiusPx + sunSizePx / 2f) / 2f,
                        center = c,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }

                // Glowing Center Sun: Next Class / Exam
                CosmicSunNode(
                    size = sunSize,
                    onClick = onSunClick,
                    modifier = Modifier.testTag("student_today_card"),
                ) {
                    SolarSunContent(nextItem = nextItem, followUpSentence = followUpSentence)
                }

                data class PlanetSpec(
                    val angleDeg: Double,
                    val title: String,
                    val subtitle: String?,
                    val icon: ImageVector?,
                    val accent: Color,
                    val tag: String,
                    val onClick: () -> Unit,
                )

                val planets = listOf(
                    PlanetSpec(
                        angleDeg = -90.0,
                        title = "امتحانات",
                        subtitle = availableExamsCount.toString(),
                        icon = null,
                        accent = CosmicPalette.Lime,
                        tag = "student_home_online_exams_card",
                        onClick = onOpenOnlineExams,
                    ),
                    PlanetSpec(
                        angleDeg = -38.5,
                        title = "تسميع بالأسئلة",
                        subtitle = questionRecitationsCount.toString(),
                        icon = null,
                        accent = CosmicPalette.Cyan,
                        tag = "student_home_question_recitations_card",
                        onClick = onOpenQuestionRecitations,
                    ),
                    PlanetSpec(
                        angleDeg = 13.0,
                        title = "تسميع صوتي",
                        subtitle = pendingRecitationsCount.toString(),
                        icon = null,
                        accent = CosmicPalette.Gold,
                        tag = "student_home_audio_recitations_card",
                        onClick = onOpenOnlineRecitations,
                    ),
                    PlanetSpec(
                        angleDeg = 64.0,
                        title = "الحضور",
                        subtitle = attendanceValue,
                        icon = null,
                        accent = CosmicPalette.Pink,
                        tag = "student_qa_attendance",
                        onClick = onOpenAttendance,
                    ),
                    PlanetSpec(
                        angleDeg = 115.5,
                        title = if (attendanceCodeCount > 0) "باركود ($attendanceCodeCount)" else "باركود",
                        subtitle = null,
                        icon = Icons.Rounded.QrCodeScanner,
                        accent = CosmicPalette.TextPrimary,
                        tag = "student_attendance_code_shortcut",
                        onClick = onOpenBarcode,
                    ),
                    PlanetSpec(
                        angleDeg = 167.0,
                        title = "جدولي",
                        subtitle = if (openPersonalCount > 0) openPersonalCount.toString() else "✓",
                        icon = null,
                        accent = CosmicPalette.Cyan,
                        tag = "student_personal_schedule_card",
                        onClick = onOpenPersonalSchedule,
                    ),
                    PlanetSpec(
                        angleDeg = 218.5,
                        title = "الواجبات",
                        subtitle = if (pendingHwCount > 0) pendingHwCount.toString() else "✓",
                        icon = null,
                        accent = CosmicPalette.Lime,
                        tag = "student_qa_homework",
                        onClick = onOpenHomework,
                    ),
                )

                planets.forEach { planet ->
                    val rad = planet.angleDeg * PI / 180.0
                    val offsetX = (orbitRadiusPx * cos(rad)).roundToInt()
                    val offsetY = (orbitRadiusPx * sin(rad)).roundToInt()
                    CosmicPlanetNode(
                        title = planet.title,
                        subtitle = planet.subtitle,
                        icon = planet.icon,
                        accentColor = planet.accent,
                        size = planetSize,
                        onClick = planet.onClick,
                        testTag = planet.tag,
                        modifier = Modifier.offset { IntOffset(offsetX, offsetY) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SolarSunContent(
    nextItem: UpcomingScheduleItem?,
    followUpSentence: String,
) {
    Column(
        modifier = Modifier.padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (nextItem != null) {
            Text(
                text = if (nextItem.isExam) "الاختبار الجاي" else "الحصة الجاية",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                color = CosmicPalette.TextOnBright.copy(alpha = 0.8f),
                maxLines = 1,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = nextItem.title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = CosmicPalette.TextOnBright,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = com.example.core.util.MadarDateTimeFormatter.formatScheduleLabel(nextItem.timeLabel),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = CosmicPalette.TextOnBright.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        } else {
            Text(
                text = "يومك في مدار",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = CosmicPalette.TextOnBright.copy(alpha = 0.78f),
                maxLines = 1,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (followUpSentence == "كل حاجة تمام") "كل حاجة تمام" else "تابع يومك",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = CosmicPalette.TextOnBright,
                maxLines = 2,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun CosmicQuickLinkTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CosmicCard(
        modifier = modifier,
        onClick = onClick,
        borderColor = CosmicPalette.Border,
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(accent.copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = CosmicPalette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = CosmicPalette.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun buildCosmicFollowUpSentence(
    overdueHwCount: Int,
    todayHwCount: Int,
    pendingHwCount: Int,
    upcomingExamCount: Int,
): String {
    return when {
        overdueHwCount == 1 -> "عندك واجب متأخر محتاج تسليم."
        overdueHwCount > 1 -> "عندك $overdueHwCount واجبات متأخرة محتاجة تسليم."
        todayHwCount == 1 -> "عندك واجب واحد النهارده."
        todayHwCount > 1 -> "عندك $todayHwCount واجبات النهارده."
        pendingHwCount == 1 -> "عندك واجب واحد منتظر التسليم."
        pendingHwCount > 1 -> "عندك $pendingHwCount واجبات منتظرة التسليم."
        upcomingExamCount == 1 -> "عندك اختبار قريب محتاج مراجعة."
        upcomingExamCount > 1 -> "عندك $upcomingExamCount اختبارات قريبة."
        else -> "كل حاجة تمام"
    }
}
