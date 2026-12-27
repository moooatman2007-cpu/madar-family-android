package com.example.presentation.screens.student

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarAvatar
import com.example.core.components.StudentBarcodeCard
import com.example.core.designsystem.MadarSizes
import com.example.domain.model.AttendanceStatus
import com.example.domain.model.ScreenUiState
import com.example.domain.model.TeacherLink
import com.example.presentation.screens.student.cosmic.CosmicBackground
import com.example.presentation.screens.student.cosmic.CosmicBadge
import com.example.presentation.screens.student.cosmic.CosmicCard
import com.example.presentation.screens.student.cosmic.CosmicEmptyPlanet
import com.example.presentation.screens.student.cosmic.CosmicPalette
import com.example.presentation.screens.student.cosmic.CosmicPillButton
import com.example.presentation.screens.student.cosmic.CosmicScreenStateView
import com.example.presentation.screens.student.cosmic.CosmicSearchBar
import com.example.presentation.screens.student.cosmic.CosmicTopBar
import com.example.presentation.screens.student.cosmic.StudentCosmicTheme
import com.example.presentation.state.StudentDashboardUiState

@Composable
fun StudentTeachersScreen(
    uiState: StudentDashboardUiState,
    onTeacherClick: (String) -> Unit,
    onJoinTeacherClick: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    var search by remember { mutableStateOf("") }
    val profile = (uiState.profile as? ScreenUiState.Success)?.data

    StudentCosmicTheme {
        CosmicBackground(
            modifier = modifier
                .fillMaxSize()
                .testTag("student_teachers_screen"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .imePadding(),
            ) {
                CosmicTopBar(
                    title = "مدرسوني",
                    subtitle = profile?.fullName ?: "المعلمون المرتبطون بحسابك",
                    showBack = onBack != null,
                    onBackClick = { onBack?.invoke() },
                )

                CosmicScreenStateView(
                    state = uiState.teachers,
                    onRetry = onRetry,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    emptyTitle = "لا يوجد معلمون مرتبطون بعد",
                    emptySubtitle = "انضم إلى معلمك الأول باستخدام كود الدعوة أو رمز QR.",
                ) { teachers ->
                    val filtered = teachers.filter { t ->
                        search.isBlank() ||
                            t.teacherName.contains(search, ignoreCase = true) ||
                            t.subjectName.contains(search, ignoreCase = true) ||
                            t.groupName.contains(search, ignoreCase = true)
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(
                            top = 6.dp,
                            bottom = MadarSizes.bottomBarClearance + 24.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        item(key = "st_teachers_search") {
                            CosmicSearchBar(
                                query = search,
                                onQueryChange = { search = it },
                                placeholder = "ابحث باسم المدرس أو المادة أو المجموعة...",
                                testTag = "student_teachers_search",
                            )
                        }

                        item(key = "st_teachers_count") {
                            Text(
                                text = "المعلمون المرتبطون (${filtered.size})",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = CosmicPalette.Lime,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }

                        if (filtered.isEmpty()) {
                            item(key = "st_teachers_empty") {
                                CosmicEmptyPlanet(
                                    title = "لا توجد نتائج مطابقة",
                                    subtitle = "لم نجد مدرسًا مطابقًا لعبارة البحث الحالية.",
                                    planetSize = 112.dp,
                                )
                            }
                        } else {
                            items(filtered, key = { it.id }) { teacher ->
                                androidx.compose.foundation.layout.Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("teacher_card_${teacher.id}"),
                                ) {
                                    CosmicTeacherListCard(
                                        teacher = teacher,
                                        onClick = { onTeacherClick(teacher.id) },
                                    )
                                }
                            }
                        }

                        item(key = "st_teachers_join_cta") {
                            Spacer(Modifier.height(10.dp))
                            CosmicPillButton(
                                text = "+ الانضمام إلى مدرس",
                                onClick = onJoinTeacherClick,
                                isPrimary = true,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "student_fab_join_teacher",
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CosmicTeacherListCard(
    teacher: TeacherLink,
    onClick: () -> Unit,
) {
    CosmicCard(
        onClick = onClick,
        borderColor = CosmicPalette.Border,
        contentPadding = PaddingValues(18.dp),
        modifier = Modifier.testTag("student_teacher_card_${teacher.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = teacher.teacherName,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = CosmicPalette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOfNotNull(
                        teacher.subjectName.takeIf { it.isNotBlank() },
                        teacher.groupName.takeIf { it.isNotBlank() },
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicPalette.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = CosmicPalette.TextPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = CosmicPalette.BorderSubtle)
        Spacer(Modifier.height(12.dp))
        if (teacher.nextSessionLabel.isNotBlank()) {
            Text(
                text = "الحصة القادمة: ${teacher.nextSessionLabel}",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = CosmicPalette.Lime,
            )
            Spacer(Modifier.height(4.dp))
        }
        Text(
            text = teacher.lastUpdateLabel.ifBlank { "مرتبط ومفعّل" },
            style = MaterialTheme.typography.bodySmall,
            color = CosmicPalette.TextSecondary,
        )
    }
}

@Composable
fun StudentTeacherDetailsScreen(
    teacherId: String,
    uiState: StudentDashboardUiState,
    onBack: () -> Unit,
    onOpenMessagingThread: (String) -> Unit,
    onRetry: () -> Unit = {},
) {
    BackHandler(onBack = onBack)

    val teachers = (uiState.teachers as? ScreenUiState.Success)?.data.orEmpty()
    val teacher = teachers.firstOrNull { it.id == teacherId }
    val profile = (uiState.profile as? ScreenUiState.Success)?.data

    // Strictly scoped to THIS teacherId and the verified student's own records — NEVER includes payments
    val attendance = (uiState.attendance as? ScreenUiState.Success)?.data.orEmpty()
        .filter { it.teacherId == teacherId }
    val homework = (uiState.homework as? ScreenUiState.Success)?.data.orEmpty()
        .filter { it.teacherId == teacherId }
    val exams = (uiState.exams as? ScreenUiState.Success)?.data.orEmpty()
        .filter { it.teacherId == teacherId }
    val evaluations = (uiState.evaluations as? ScreenUiState.Success)?.data.orEmpty()
        .filter { it.teacherId == teacherId }
    val announcements = (uiState.announcements as? ScreenUiState.Success)?.data.orEmpty()
        .filter { it.teacherId == teacherId }
    val thread = (uiState.messageThreads as? ScreenUiState.Success)?.data.orEmpty()
        .firstOrNull { it.teacherId == teacherId }

    StudentCosmicTheme {
        CosmicBackground(
            modifier = Modifier
                .fillMaxSize()
                .testTag("student_teacher_details_screen"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars),
            ) {
                CosmicTopBar(
                    title = teacher?.teacherName ?: "تفاصيل المعلم",
                    subtitle = teacher?.let { "${it.subjectName} • ${profile?.fullName ?: "الطالب"}" },
                    showBack = true,
                    onBackClick = onBack,
                )

                if (teacher == null) {
                    if (uiState.teachers is ScreenUiState.Success) {
                        CosmicEmptyPlanet(
                            title = "بيانات المعلم غير متوفرة",
                            subtitle = "هذا المعلم غير مرتبط بحسابك الدراسي.",
                            actionLabel = "إعادة المحاولة",
                            onAction = onRetry,
                        )
                    } else {
                        CosmicScreenStateView(
                            state = uiState.teachers,
                            onRetry = onRetry,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                        ) {}
                    }
                    return@Column
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 112.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item(key = "st_teacher_hdr") {
                        CosmicCard(
                            borderColor = CosmicPalette.Lime.copy(alpha = 0.45f),
                            contentPadding = PaddingValues(18.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                MadarAvatar(name = teacher.teacherName, accentIndex = teacher.accentIndex, size = 56.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = teacher.teacherName,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = CosmicPalette.TextPrimary,
                                    )
                                    Text(
                                        text = "${teacher.subjectName} • ${teacher.groupName}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CosmicPalette.Lime,
                                    )
                                }
                            }
                            if (teacher.bioNote.isNotBlank()) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = teacher.bioNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CosmicPalette.TextSecondary,
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                color = CosmicPalette.SurfaceMuted,
                                border = BorderStroke(1.dp, CosmicPalette.BorderSubtle),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = CosmicPalette.Cyan, modifier = Modifier.size(16.dp))
                                        Text("مواعيد الحصص: ${teacher.scheduleSummary}", style = MaterialTheme.typography.bodySmall, color = CosmicPalette.TextPrimary)
                                    }
                                    HorizontalDivider(color = CosmicPalette.BorderSubtle)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = CosmicPalette.Gold, modifier = Modifier.size(16.dp))
                                        Text("المكان / المنصة: ${teacher.roomOrPlatformLabel}", style = MaterialTheme.typography.bodySmall, color = CosmicPalette.TextPrimary)
                                    }
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            if (thread != null) {
                                CosmicPillButton(
                                    text = if (thread.allowStudentParticipation) "مراسلة المعلم" else "فتح قناة التواصل",
                                    onClick = { onOpenMessagingThread(thread.id) },
                                    leadingIcon = Icons.Rounded.ChatBubbleOutline,
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "student_teacher_open_messaging",
                                )
                            } else {
                                Surface(
                                    color = CosmicPalette.GoldContainer,
                                    border = BorderStroke(1.dp, CosmicPalette.Gold.copy(alpha = 0.45f)),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        CosmicBadge(text = "قناة التواصل قيد التجهيز", accentColor = CosmicPalette.Gold)
                                        Text(
                                            text = "تُنشأ قناة التواصل تلقائيًا عند اكتمال ربط المعلم. حدّث الشاشة بعد اكتمال الربط.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CosmicPalette.TextPrimary,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "st_teacher_student_qr") {
                        StudentBarcodeCard(
                            studentName = profile?.fullName ?: "الطالب",
                            teacherName = teacher.teacherName,
                            subjectName = teacher.subjectName,
                            studentCode = teacher.studentCode.orEmpty(),
                            modifier = Modifier.testTag("student_family_student_qr_card"),
                        )
                    }

                    item(key = "st_teacher_eval_hdr") {
                        CosmicSectionLabel("تقييم المعلم لأدائك")
                    }
                    if (evaluations.isEmpty()) {
                        item(key = "st_eval_empty") {
                            CosmicMiniEmptyCard("لا يوجد تقييم منشور من ${teacher.teacherName} حتى الآن.")
                        }
                    } else {
                        items(evaluations, key = { it.id }) { ev ->
                            CosmicCard(borderColor = CosmicPalette.Lime.copy(alpha = 0.4f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(ev.periodLabel, style = MaterialTheme.typography.titleSmall, color = CosmicPalette.TextPrimary)
                                    CosmicBadge(text = ev.ratingLabel, accentColor = CosmicPalette.Lime)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text("نقاط القوة: ${ev.strengths}", style = MaterialTheme.typography.bodySmall, color = CosmicPalette.TextPrimary)
                                Text("التوصيات: ${ev.recommendations}", style = MaterialTheme.typography.bodySmall, color = CosmicPalette.TextSecondary)
                            }
                        }
                    }

                    item(key = "st_teacher_att_hdr") {
                        CosmicSectionLabel("سجل حضورك في ${teacher.subjectName}")
                    }
                    if (attendance.isEmpty()) {
                        item(key = "st_att_empty") {
                            CosmicMiniEmptyCard("لا توجد سجلات حضور مسجلة مع هذا المعلم بعد.")
                        }
                    } else {
                        items(attendance, key = { it.id }) { rec ->
                            val accent = when (rec.status) {
                                AttendanceStatus.PRESENT -> CosmicPalette.Lime
                                AttendanceStatus.ABSENT -> CosmicPalette.Pink
                                AttendanceStatus.LATE -> CosmicPalette.Gold
                                AttendanceStatus.EXCUSED -> CosmicPalette.Cyan
                            }
                            CosmicCard(borderColor = accent.copy(alpha = 0.35f), contentPadding = PaddingValues(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("${rec.sessionTitle} (${rec.dateLabel})", style = MaterialTheme.typography.bodyMedium, color = CosmicPalette.TextPrimary, modifier = Modifier.weight(1f))
                                    CosmicBadge(text = rec.status.labelAr, accentColor = accent)
                                }
                            }
                        }
                    }

                    item(key = "st_teacher_hw_hdr") {
                        CosmicSectionLabel("الواجبات لدى ${teacher.teacherName}")
                    }
                    if (homework.isEmpty()) {
                        item(key = "st_hw_empty") {
                            CosmicMiniEmptyCard("لا توجد واجبات مسجلة لهذا المعلم.")
                        }
                    } else {
                        items(homework, key = { it.id }) { task ->
                            CosmicCard(borderColor = CosmicPalette.Gold.copy(alpha = 0.35f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(task.title, style = MaterialTheme.typography.titleSmall, color = CosmicPalette.TextPrimary, modifier = Modifier.weight(1f))
                                    CosmicBadge(text = task.status.labelAr, accentColor = CosmicPalette.Gold)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(task.shortDescription, style = MaterialTheme.typography.bodySmall, color = CosmicPalette.TextSecondary)
                            }
                        }
                    }

                    item(key = "st_teacher_ex_hdr") {
                        CosmicSectionLabel("الاختبارات والدرجات")
                    }
                    if (exams.isEmpty()) {
                        item(key = "st_ex_empty") {
                            CosmicMiniEmptyCard("لا توجد اختبارات مرصودة لهذا المعلم.")
                        }
                    } else {
                        items(exams, key = { it.id }) { ex ->
                            CosmicCard(borderColor = CosmicPalette.Cyan.copy(alpha = 0.35f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(ex.title, style = MaterialTheme.typography.titleSmall, color = CosmicPalette.TextPrimary, modifier = Modifier.weight(1f))
                                    val badgeText = if (ex.score != null && ex.maxScore != null) "${ex.score.toInt()} / ${ex.maxScore.toInt()}" else ex.status.labelAr
                                    CosmicBadge(text = badgeText, accentColor = CosmicPalette.Cyan)
                                }
                                if (!ex.teacherEvaluationNote.isNullOrBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(ex.teacherEvaluationNote, style = MaterialTheme.typography.bodySmall, color = CosmicPalette.TextSecondary)
                                }
                            }
                        }
                    }

                    item(key = "st_teacher_ann_hdr") {
                        CosmicSectionLabel("إعلانات ${teacher.teacherName}")
                    }
                    if (announcements.isEmpty()) {
                        item(key = "st_ann_empty") {
                            CosmicMiniEmptyCard("لا توجد إعلانات حالية من هذا المعلم.")
                        }
                    } else {
                        items(announcements, key = { it.id }) { ann ->
                            CosmicCard {
                                Text(ann.title, style = MaterialTheme.typography.titleSmall, color = CosmicPalette.TextPrimary)
                                Spacer(Modifier.height(4.dp))
                                Text(ann.content, style = MaterialTheme.typography.bodySmall, color = CosmicPalette.TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CosmicSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = CosmicPalette.Lime,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun CosmicMiniEmptyCard(message: String) {
    CosmicCard(borderColor = CosmicPalette.BorderSubtle, contentPadding = PaddingValues(14.dp)) {
        Text(text = message, style = MaterialTheme.typography.bodySmall, color = CosmicPalette.TextSecondary)
    }
}
