package com.example.presentation.screens.student

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarAvatar
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarCard
import com.example.core.components.StudentBarcodeCard
import com.example.core.components.MadarEditorialBand
import com.example.core.components.MadarEmptyState
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarSearchBar
import com.example.core.components.MadarSecondaryButton
import com.example.core.components.MadarSectionHeader
import com.example.core.components.MadarSectionStateFeedback
import com.example.core.components.MadarTeacherCard
import com.example.core.components.MadarTopBar
import com.example.core.designsystem.MadarSizes
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.AttendanceStatus
import com.example.domain.model.ScreenUiState
import com.example.presentation.state.StudentDashboardUiState

@Composable
fun StudentTeachersScreen(
    uiState: StudentDashboardUiState,
    onTeacherClick: (String) -> Unit,
    onJoinTeacherClick: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = MadarThemeTokens.colors
    var search by remember { mutableStateOf("") }
    val profile = (uiState.profile as? ScreenUiState.Success)?.data

    Scaffold(
        modifier = modifier.testTag("student_teachers_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "مدرسوني",
                subtitle = profile?.fullName ?: "المعلمون المرتبطون بحسابك",
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onJoinTeacherClick,
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 0.dp),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("student_fab_join_teacher"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "الانضمام لمعلم")
            }
        },
    ) { padding ->
        MadarScreenStateView(
            state = uiState.teachers,
            onRetry = onRetry,
            onEmptyAction = onJoinTeacherClick,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding(),
        ) { teachers ->
            val filtered = teachers.filter { t ->
                search.isBlank() ||
                    t.teacherName.contains(search, ignoreCase = true) ||
                    t.subjectName.contains(search, ignoreCase = true) ||
                    t.groupName.contains(search, ignoreCase = true)
            }

            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = MadarSizes.bottomBarClearance),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "st_teachers_search") {
                    MadarSearchBar(
                        query = search,
                        onQueryChange = { search = it },
                        placeholder = "ابحث باسم المدرس أو المادة أو المجموعة...",
                        tag = "student_teachers_search",
                    )
                }

                item(key = "st_teachers_count") {
                    MadarSectionHeader(
                        title = "المعلمون المرتبطون (${filtered.size})",
                        subtitle = "حسابك الدراسي الموحد يجمع كل مدرسيك في قائمة واحدة",
                        overline = "ملفات مستقلة لكل معلم",
                        showRule = true,
                    )
                }

                if (filtered.isEmpty()) {
                    item(key = "st_teachers_empty") {
                        MadarEmptyState(
                            title = "لا توجد نتائج مطابقة",
                            description = "لم نجد مدرسًا مطابقًا لعبارة البحث الحالية.",
                            showIllustration = false,
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { teacher ->
                        MadarTeacherCard(
                            teacher = teacher,
                            onClick = { onTeacherClick(teacher.id) },
                        )
                    }
                }
            }
        }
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

    val ext = MadarThemeTokens.colors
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = teacher?.teacherName ?: "تفاصيل المعلم",
                subtitle = teacher?.let { "${it.subjectName} • ${profile?.fullName ?: "الطالب"}" },
                showBack = true,
                onBackClick = onBack,
            )
        },
        modifier = Modifier.testTag("student_teacher_details_screen"),
    ) { padding ->
        if (teacher == null) {
            if (uiState.teachers is ScreenUiState.Success) {
                MadarEmptyState(
                    title = "بيانات المعلم غير متوفرة",
                    description = "هذا المعلم غير مرتبط بحسابك الدراسي.",
                    actionLabel = "إعادة المحاولة",
                    onActionClick = onRetry,
                    modifier = Modifier.padding(padding),
                )
            } else {
                MadarScreenStateView(
                    state = uiState.teachers,
                    onRetry = onRetry,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                ) {}
            }
            return@Scaffold
        }

        val accent = ext.teacherAccentAt(teacher.accentIndex)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "st_teacher_hdr") {
                MadarCard(
                    accentStripColor = accent,
                    shape = MadarThemeTokens.shapes.asymmetricHero,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MadarAvatar(name = teacher.teacherName, accentIndex = teacher.accentIndex, size = 58.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = teacher.teacherName,
                                style = MaterialTheme.typography.titleLarge,
                                color = ext.navyHeading,
                            )
                            Text(
                                text = "${teacher.subjectName} • ${teacher.groupName}",
                                style = MaterialTheme.typography.labelLarge,
                                color = accent,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = teacher.bioNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        color = ext.linenSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                                Text("مواعيد الحصص: ${teacher.scheduleSummary}", style = MaterialTheme.typography.bodySmall)
                            }
                            HorizontalDivider(color = ext.hairline)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                                Text("المكان / المنصة: ${teacher.roomOrPlatformLabel}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    if (thread != null) {
                        MadarSecondaryButton(
                            text = if (thread.allowStudentParticipation) "مراسلة المعلم" else "فتح قناة التواصل",
                            onClick = { onOpenMessagingThread(thread.id) },
                            leadingIcon = Icons.Rounded.ChatBubbleOutline,
                            tag = "student_teacher_open_messaging",
                        )
                    } else {
                        MadarEditorialBand(
                            containerColor = ext.amberContainer,
                            shape = MadarThemeTokens.shapes.hairlineBlock,
                        ) {
                            MadarBadge(text = "قناة التواصل قيد التجهيز", tone = MadarBadgeTone.WARNING)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "تُنشأ قناة التواصل تلقائيًا عند اكتمال ربط المعلم. حدّث الشاشة بعد اكتمال الربط.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.onAmberContainer,
                            )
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
                MadarSectionHeader(title = "تقييم المعلم لأدائك", showRule = true)
            }
            if (evaluations.isEmpty()) {
                item(key = "st_eval_empty") {
                    MadarSectionStateFeedback(
                        state = uiState.evaluations,
                        emptyTitle = "لا يوجد تقييم منشور",
                        emptyDescription = "لا يوجد تقييم منشور من ${teacher.teacherName} حتى الآن.",
                        onRetry = onRetry,
                        loadingItemCount = 1,
                    )
                }
            } else {
                items(evaluations, key = { it.id }) { ev ->
                    MadarCard(accentStripColor = MaterialTheme.colorScheme.secondary) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(ev.periodLabel, style = MaterialTheme.typography.titleSmall, color = ext.navyHeading)
                            MadarBadge(text = ev.ratingLabel, tone = MadarBadgeTone.POSITIVE, showDot = true)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("نقاط القوة: ${ev.strengths}", style = MaterialTheme.typography.bodySmall)
                        Text("التوصيات: ${ev.recommendations}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            item(key = "st_teacher_att_hdr") {
                MadarSectionHeader(title = "سجل حضورك في ${teacher.subjectName}", showRule = true)
            }
            if (attendance.isEmpty()) {
                item(key = "st_att_empty") {
                    MadarSectionStateFeedback(
                        state = uiState.attendance,
                        emptyTitle = "لا توجد سجلات حضور",
                        emptyDescription = "لا توجد سجلات حضور مسجلة مع هذا المعلم بعد.",
                        onRetry = onRetry,
                        loadingItemCount = 1,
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
                    MadarCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("${rec.sessionTitle} (${rec.dateLabel})", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            MadarBadge(text = rec.status.labelAr, tone = tone, showDot = true)
                        }
                    }
                }
            }

            item(key = "st_teacher_hw_hdr") {
                MadarSectionHeader(title = "الواجبات لدى ${teacher.teacherName}", showRule = true)
            }
            if (homework.isEmpty()) {
                item(key = "st_hw_empty") {
                    MadarSectionStateFeedback(
                        state = uiState.homework,
                        emptyTitle = "لا توجد واجبات مسجلة",
                        emptyDescription = "لا توجد واجبات مسجلة لهذا المعلم.",
                        onRetry = onRetry,
                        loadingItemCount = 1,
                    )
                }
            } else {
                items(homework, key = { it.id }) { task ->
                    MadarCard(accentStripColor = accent) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(task.title, style = MaterialTheme.typography.titleSmall, color = ext.navyHeading, modifier = Modifier.weight(1f))
                            MadarBadge(text = task.status.labelAr, tone = MadarBadgeTone.WARNING)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(task.shortDescription, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            item(key = "st_teacher_ex_hdr") {
                MadarSectionHeader(title = "الاختبارات والدرجات", showRule = true)
            }
            if (exams.isEmpty()) {
                item(key = "st_ex_empty") {
                    MadarSectionStateFeedback(
                        state = uiState.exams,
                        emptyTitle = "لا توجد اختبارات مرصودة",
                        emptyDescription = "لا توجد اختبارات مرصودة لهذا المعلم.",
                        onRetry = onRetry,
                        loadingItemCount = 1,
                    )
                }
            } else {
                items(exams, key = { it.id }) { ex ->
                    MadarCard(accentStripColor = accent) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(ex.title, style = MaterialTheme.typography.titleSmall, color = ext.navyHeading, modifier = Modifier.weight(1f))
                            val badgeText = if (ex.score != null && ex.maxScore != null) "${ex.score.toInt()} / ${ex.maxScore.toInt()}" else ex.status.labelAr
                            MadarBadge(text = badgeText, tone = MadarBadgeTone.INFO)
                        }
                        if (!ex.teacherEvaluationNote.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(ex.teacherEvaluationNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            item(key = "st_teacher_ann_hdr") {
                MadarSectionHeader(title = "إعلانات ${teacher.teacherName}", showRule = true)
            }
            if (announcements.isEmpty()) {
                item(key = "st_ann_empty") {
                    MadarSectionStateFeedback(
                        state = uiState.announcements,
                        emptyTitle = "لا توجد إعلانات حالية",
                        emptyDescription = "لا توجد إعلانات حالية من هذا المعلم.",
                        onRetry = onRetry,
                        loadingItemCount = 1,
                    )
                }
            } else {
                items(announcements, key = { it.id }) { ann ->
                    MadarCard {
                        Text(ann.title, style = MaterialTheme.typography.titleSmall, color = ext.navyHeading)
                        Spacer(Modifier.height(4.dp))
                        Text(ann.content, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
