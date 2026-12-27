package com.example.presentation.screens.student

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.domain.model.ScreenUiState
import com.example.domain.model.StudentPersonalItem
import com.example.domain.model.StudentPersonalItemType
import com.example.notifications.StudentPlannerReminderScheduler
import com.example.presentation.screens.student.cosmic.CosmicBackground
import com.example.presentation.screens.student.cosmic.CosmicBadge
import com.example.presentation.screens.student.cosmic.CosmicCard
import com.example.presentation.screens.student.cosmic.CosmicDimensions
import com.example.presentation.screens.student.cosmic.CosmicFilterChip
import com.example.presentation.screens.student.cosmic.CosmicIconActionButton
import com.example.presentation.screens.student.cosmic.CosmicPalette
import com.example.presentation.screens.student.cosmic.CosmicPillButton
import com.example.presentation.screens.student.cosmic.CosmicScreenStateView
import com.example.presentation.screens.student.cosmic.CosmicTopBar
import com.example.presentation.screens.student.cosmic.StudentCosmicTheme
import com.example.presentation.state.StudentDashboardUiState
import java.time.Duration
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

private enum class StudentPlannerFilter(val label: String) {
    ALL("الكل"),
    NOTES("ملاحظات"),
    TASKS("مهام"),
    REMINDERS("تذكيرات"),
    FLASHCARDS("بطاقات"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentPlannerScreen(
    uiState: StudentDashboardUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSave: (StudentPersonalItem) -> Unit,
    onToggleCompleted: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var filter by remember { mutableStateOf(StudentPlannerFilter.ALL) }
    var editingItem by remember { mutableStateOf<StudentPersonalItem?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    val items = (uiState.personalItems as? ScreenUiState.Success)?.data.orEmpty()

    LaunchedEffect(uiState.personalItemNotice) {
        if (uiState.personalItemNotice == "تم حفظ العنصر في جدولك." ||
            uiState.personalItemNotice == "تم حفظ العنصر على الجهاز، وسيُرسل تلقائيًا عند عودة الإنترنت."
        ) {
            showEditor = false
            editingItem = null
        }
    }

    StudentCosmicTheme {
        CosmicBackground(modifier = modifier.testTag("student_planner_screen")) {
            val activeCount = items.count { !it.isCompleted }
            val tasksCount = items.count { it.type == StudentPersonalItemType.TASK && !it.isCompleted }
            val remindersCount = items.count {
                !it.isCompleted && (it.type == StudentPersonalItemType.REMINDER || it.remindAt != null)
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars),
                contentPadding = PaddingValues(
                    start = CosmicDimensions.ScreenHorizontalPadding,
                    end = CosmicDimensions.ScreenHorizontalPadding,
                    top = 4.dp,
                    bottom = CosmicDimensions.BottomBarClearance,
                ),
                verticalArrangement = Arrangement.spacedBy(CosmicDimensions.CardGap),
            ) {
                item(key = "planner_top_bar") {
                    CosmicTopBar(
                        title = "جدولي الشخصي",
                        showBack = true,
                        onBackClick = onBack,
                        modifier = Modifier.padding(horizontal = 0.dp),
                        actions = {
                            CosmicIconActionButton(
                                icon = Icons.Rounded.Refresh,
                                contentDescription = "تحديث",
                                onClick = onRefresh,
                            )
                        },
                    )
                }

                // Dotted Circular Focus Timer (Matches Personal_cd348a18)
                item(key = "planner_focus_timer") {
                    CosmicFocusTimerSection()
                }

                // Filter Pills (wrap neatly onto a second line on narrow screens / large fonts)
                item(key = "planner_filters") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(CosmicDimensions.FilterGap),
                        verticalArrangement = Arrangement.spacedBy(0.dp),
                    ) {
                        StudentPlannerFilter.entries.forEach { option ->
                            CosmicFilterChip(
                                label = option.label,
                                selected = filter == option,
                                onClick = { filter = option },
                            )
                        }
                    }
                }

                // Summary Strip
                item(key = "planner_summary") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_planner_summary"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = if (items.isEmpty()) "فضاءك فاضي" else "مساحتك الشخصية",
                            style = MaterialTheme.typography.headlineSmall,
                            color = CosmicPalette.TextPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "عناصر $activeCount • مهام $tasksCount • تذكيرات $remindersCount",
                            style = MaterialTheme.typography.bodySmall,
                            color = CosmicPalette.TextSecondary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(6.dp))
                        CosmicPillButton(
                            text = "+ إضافة",
                            onClick = {
                                editingItem = null
                                showEditor = true
                            },
                            testTag = "student_planner_add",
                        )
                    }
                }

                uiState.personalItemNotice?.let { notice ->
                    item(key = "planner_notice") {
                        CosmicCard(
                            borderColor = CosmicPalette.Cyan.copy(alpha = 0.45f),
                            containerColor = CosmicPalette.CyanContainer,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    notice,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CosmicPalette.TextPrimary,
                                )
                                TextButton(onClick = onRefresh) {
                                    Text("تحديث", color = CosmicPalette.Lime)
                                }
                            }
                        }
                    }
                }

                when (val state = uiState.personalItems) {
                    is ScreenUiState.Success -> {
                        val filtered = when (filter) {
                            StudentPlannerFilter.ALL -> items
                            StudentPlannerFilter.NOTES -> items.filter { it.type == StudentPersonalItemType.NOTE }
                            StudentPlannerFilter.TASKS -> items.filter { it.type == StudentPersonalItemType.TASK }
                            StudentPlannerFilter.REMINDERS -> items.filter {
                                it.type == StudentPersonalItemType.REMINDER || it.remindAt != null
                            }
                            StudentPlannerFilter.FLASHCARDS -> items.filter { it.type == StudentPersonalItemType.FLASHCARD }
                        }
                        if (filtered.isEmpty() && items.isNotEmpty()) {
                            item(key = "planner_filtered_empty") {
                                CosmicCard(
                                    borderColor = CosmicPalette.Border,
                                ) {
                                    Text(
                                        text = "لا توجد عناصر في هذا التصنيف حالياً.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CosmicPalette.TextSecondary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        } else if (filtered.isNotEmpty()) {
                            items(filtered, key = { it.id }) { item ->
                                CosmicPersonalItemCard(
                                    item = item,
                                    onEdit = {
                                        editingItem = item
                                        showEditor = true
                                    },
                                    onToggleCompleted = { completed ->
                                        if (completed) {
                                            StudentPlannerReminderScheduler.cancel(context, uiState.boundStudentId, item.id)
                                        }
                                        onToggleCompleted(item.id, completed)
                                    },
                                    onDelete = {
                                        StudentPlannerReminderScheduler.cancel(context, uiState.boundStudentId, item.id)
                                        onDelete(item.id)
                                    },
                                )
                            }
                        }
                    }
                    else -> item(key = "planner_state") {
                        CosmicScreenStateView(
                            state = state,
                            onRetry = onRefresh,
                        ) { }
                    }
                }
            }

            if (showEditor) {
                StudentPersonalItemEditorDialog(
                    initialItem = editingItem,
                    isSaving = uiState.isSavingPersonalItem,
                    onDismiss = { if (!uiState.isSavingPersonalItem) showEditor = false },
                    onSave = onSave,
                )
            }
        }
    }
}

@Composable
private fun CosmicFocusTimerSection() {
    val context = LocalContext.current
    var durationMinutes by remember { mutableStateOf(25) }
    var secondsRemaining by remember { mutableStateOf(25 * 60) }
    var isRunning by remember { mutableStateOf(false) }

    LaunchedEffect(isRunning, secondsRemaining) {
        if (isRunning && secondsRemaining <= 0) {
            isRunning = false
            Toast.makeText(context, "انتهت جلسة التركيز. خذ استراحة قصيرة", Toast.LENGTH_LONG).show()
        } else if (isRunning) {
            delay(1_000)
            secondsRemaining -= 1
        }
    }

    val totalSeconds = (durationMinutes * 60).coerceAtLeast(1)
    val progress = (secondsRemaining.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(CosmicDimensions.CardGapTight),
    ) {
        // Dotted circular dial matching Personal_cd348a18
        Box(
            modifier = Modifier.size(216.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dotCount = 48
                val radius = size.minDimension / 2f - 8.dp.toPx()
                val center = Offset(size.width / 2f, size.height / 2f)
                val litDots = (dotCount * progress).toInt()
                for (i in 0 until dotCount) {
                    val angle = (-90.0 + i * (360.0 / dotCount)) * PI / 180.0
                    val x = center.x + (radius * cos(angle)).toFloat()
                    val y = center.y + (radius * sin(angle)).toFloat()
                    val isLit = i < litDots
                    drawCircle(
                        color = if (isLit) CosmicPalette.Lime else CosmicPalette.Border,
                        radius = if (isLit) 3.2.dp.toPx() else 2.0.dp.toPx(),
                        center = Offset(x, y),
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "%02d:%02d".format(Locale.US, secondsRemaining / 60, secondsRemaining % 60),
                    style = MaterialTheme.typography.displayLarge,
                    color = CosmicPalette.TextPrimary,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = if (isRunning) "جارٍ التركيز..." else "مؤقت التركيز",
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicPalette.TextSecondary,
                    maxLines = 1,
                )
            }
        }

        // Duration pills
        if (!isRunning) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(15, 25, 45).forEach { minutes ->
                    CosmicFilterChip(
                        label = "$minutes دقيقة",
                        selected = durationMinutes == minutes,
                        onClick = {
                            durationMinutes = minutes
                            secondsRemaining = minutes * 60
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Start + Reset buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CosmicPillButton(
                text = if (isRunning) "إيقاف مؤقت" else "ابدأ المذاكرة",
                onClick = {
                    if (secondsRemaining <= 0) secondsRemaining = durationMinutes * 60
                    isRunning = !isRunning
                },
                isPrimary = true,
                modifier = Modifier.weight(1.7f),
            )
            CosmicPillButton(
                text = "إعادة",
                onClick = {
                    isRunning = false
                    secondsRemaining = durationMinutes * 60
                },
                isPrimary = false,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private fun StudentPersonalItemType.cosmicAccent(): Color = when (this) {
    StudentPersonalItemType.NOTE -> CosmicPalette.Lime
    StudentPersonalItemType.TASK -> CosmicPalette.Cyan
    StudentPersonalItemType.REMINDER -> CosmicPalette.Pink
    StudentPersonalItemType.FLASHCARD -> CosmicPalette.Gold
}

private fun StudentPersonalItemType.cosmicIcon() = when (this) {
    StudentPersonalItemType.NOTE -> Icons.Rounded.StickyNote2
    StudentPersonalItemType.TASK -> Icons.Rounded.Assignment
    StudentPersonalItemType.REMINDER -> Icons.Rounded.Alarm
    StudentPersonalItemType.FLASHCARD -> Icons.Rounded.Style
}

@Composable
private fun CosmicPersonalItemCard(
    item: StudentPersonalItem,
    onEdit: () -> Unit,
    onToggleCompleted: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    var answerVisible by remember(item.id) { mutableStateOf(false) }
    val accent = item.type.cosmicAccent()

    CosmicCard(
        onClick = onEdit,
        borderColor = accent.copy(alpha = 0.45f),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Checkbox(
                    checked = item.isCompleted,
                    onCheckedChange = onToggleCompleted,
                    colors = CheckboxDefaults.colors(
                        checkedColor = CosmicPalette.Lime,
                        uncheckedColor = CosmicPalette.Border,
                        checkmarkColor = CosmicPalette.TextOnBright,
                    ),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    CosmicBadge(text = item.type.labelAr, accentColor = accent)
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (item.isCompleted) CosmicPalette.TextSecondary else CosmicPalette.TextPrimary,
                        textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    )
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Edit, contentDescription = "تعديل", tint = CosmicPalette.TextSecondary)
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف", tint = CosmicPalette.Pink)
                }
            }

            item.details?.takeIf { it.isNotBlank() }?.let { detail ->
                if (item.type == StudentPersonalItemType.FLASHCARD) {
                    TextButton(onClick = { answerVisible = !answerVisible }) {
                        Text(
                            if (answerVisible) "إخفاء الإجابة" else "إظهار الإجابة",
                            color = CosmicPalette.Gold,
                        )
                    }
                    if (answerVisible) {
                        Surface(
                            color = CosmicPalette.GoldContainer,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CosmicPalette.Gold.copy(alpha = 0.4f)),
                        ) {
                            Text(
                                text = detail,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = CosmicPalette.TextPrimary,
                            )
                        }
                    }
                } else {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CosmicPalette.TextSecondary,
                    )
                }
            }

            item.subjectName?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = "المادة: $it",
                    style = MaterialTheme.typography.labelMedium,
                    color = CosmicPalette.Cyan,
                )
            }
            item.dueAt?.let {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.EventNote, contentDescription = null, modifier = Modifier.size(16.dp), tint = CosmicPalette.Cyan)
                    Text(
                        text = "الموعد: ${it.toPlannerDateLabel()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CosmicPalette.TextSecondary,
                    )
                }
            }
            item.remindAt?.takeIf { !item.isCompleted }?.let {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(16.dp), tint = CosmicPalette.Lime)
                    Text(
                        text = "منبّه مفعّل • ${it.toPlannerDateLabel()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CosmicPalette.Lime,
                    )
                }
            }
            if (item.isPendingSync) {
                Text(
                    text = "محفوظ على الجهاز • بانتظار المزامنة",
                    style = MaterialTheme.typography.labelSmall,
                    color = CosmicPalette.Gold,
                )
            }
            if (item.isCompleted) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = CosmicPalette.Lime, modifier = Modifier.size(16.dp))
                    Text("تم الإنجاز", style = MaterialTheme.typography.labelSmall, color = CosmicPalette.Lime)
                }
            }
        }
    }
}

/**
 * Full Cosmic "نجم جديد" editor matching Add_464f34fd with FIXED high-contrast #F4F6FF labels
 * inside the 4 glowing type circles.
 */
@Composable
private fun StudentPersonalItemEditorDialog(
    initialItem: StudentPersonalItem?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (StudentPersonalItem) -> Unit,
) {
    val context = LocalContext.current
    var type by remember(initialItem?.id) { mutableStateOf(initialItem?.type ?: StudentPersonalItemType.NOTE) }
    var title by remember(initialItem?.id) { mutableStateOf(initialItem?.title.orEmpty()) }
    var details by remember(initialItem?.id) { mutableStateOf(initialItem?.details.orEmpty()) }
    var subject by remember(initialItem?.id) { mutableStateOf(initialItem?.subjectName.orEmpty()) }
    var dueAt by remember(initialItem?.id) { mutableStateOf(initialItem?.dueAt.toLocalDateTimeOrNull()) }
    var reminderEnabled by remember(initialItem?.id) { mutableStateOf(initialItem?.remindAt != null) }
    var leadMinutes by remember(initialItem?.id) {
        mutableStateOf(
            initialItem?.let { item ->
                val due = item.dueAt.toLocalDateTimeOrNull()
                val remind = item.remindAt.toLocalDateTimeOrNull()
                if (due != null && remind != null) Duration.between(remind, due).toMinutes().toInt().coerceIn(0, 60)
                else 15
            } ?: 15,
        )
    }
    var error by remember(initialItem?.id) { mutableStateOf<String?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            reminderEnabled = false
            Toast.makeText(context, "لم يتم تفعيل الإشعارات؛ لن يتم ضبط منبّه لهذا الموعد.", Toast.LENGTH_LONG).show()
        }
    }

    fun openDatePicker() {
        val current = dueAt ?: LocalDateTime.now().plusHours(1)
        DatePickerDialog(
            context,
            { _, year, month, day ->
                dueAt = (dueAt ?: current).withYear(year).withMonth(month + 1).withDayOfMonth(day)
                error = null
            },
            current.year,
            current.monthValue - 1,
            current.dayOfMonth,
        ).show()
    }

    fun openTimePicker() {
        val current = dueAt ?: LocalDateTime.now().plusHours(1)
        TimePickerDialog(
            context,
            { _, hour, minute ->
                dueAt = (dueAt ?: current).withHour(hour).withMinute(minute).withSecond(0).withNano(0)
                error = null
            },
            current.hour,
            current.minute,
            true,
        ).show()
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = CosmicPalette.Surface,
        unfocusedContainerColor = CosmicPalette.Surface,
        focusedBorderColor = CosmicPalette.Lime,
        unfocusedBorderColor = CosmicPalette.Border,
        focusedTextColor = CosmicPalette.TextPrimary,
        unfocusedTextColor = CosmicPalette.TextPrimary,
        focusedPlaceholderColor = CosmicPalette.TextSecondary,
        unfocusedPlaceholderColor = CosmicPalette.TextSecondary,
        focusedLabelColor = CosmicPalette.Lime,
        unfocusedLabelColor = CosmicPalette.TextSecondary,
        cursorColor = CosmicPalette.Lime,
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        CosmicBackground(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = CosmicDimensions.ScreenHorizontalPadding, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(CosmicDimensions.CardGap),
            ) {
                CosmicTopBar(
                    title = if (initialItem == null) "نجم جديد" else "تعديل النجم",
                    showBack = true,
                    onBackClick = onDismiss,
                    modifier = Modifier.padding(horizontal = 0.dp),
                )

                // 4 Glowing Type Circles (High contrast #F4F6FF text, fits cleanly on 360dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    val orderedTypes = listOf(
                        StudentPersonalItemType.NOTE to "ملاحظة",
                        StudentPersonalItemType.TASK to "مهمة",
                        StudentPersonalItemType.REMINDER to "تذكير",
                        StudentPersonalItemType.FLASHCARD to "بطاقة",
                    )
                    orderedTypes.forEach { (option, shortLabel) ->
                        val accent = option.cosmicAccent()
                        val selected = type == option
                        Box(
                            modifier = Modifier
                                .size(66.dp)
                                .drawBehind {
                                    if (selected) {
                                        drawCircle(
                                            brush = Brush.radialGradient(
                                                colors = listOf(accent.copy(alpha = 0.45f), Color.Transparent),
                                                radius = size.minDimension * 0.72f,
                                            ),
                                            radius = size.minDimension * 0.72f,
                                        )
                                    }
                                }
                                .clip(CircleShape)
                                .background(if (selected) accent else CosmicPalette.Surface, CircleShape)
                                .border(
                                    width = if (selected) 0.dp else 1.8.dp,
                                    color = accent,
                                    shape = CircleShape,
                                )
                                .clickable { type = option },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = shortLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) CosmicPalette.TextOnBright else CosmicPalette.TextPrimary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(160); error = null },
                    label = { Text(if (type == StudentPersonalItemType.FLASHCARD) "السؤال أو المصطلح" else "العنوان") },
                    placeholder = { Text("مثلاً: مراجعة درس الكسور") },
                    singleLine = true,
                    shape = RoundedCornerShape(CosmicDimensions.CardCorner),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it.take(4000) },
                    label = { Text(if (type == StudentPersonalItemType.FLASHCARD) "الإجابة" else "التفاصيل أو المعلومة") },
                    placeholder = {
                        Text(
                            if (type == StudentPersonalItemType.FLASHCARD) "اكتب الإجابة التي ستراجعها..."
                            else "اكتب أي ملحوظة تحب ترجع لها...",
                        )
                    },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(22.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it.take(100) },
                    label = { Text("المادة (اختياري)") },
                    singleLine = true,
                    shape = RoundedCornerShape(22.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CosmicPillButton(
                        text = dueAt?.format(plannerDateFormatter) ?: "تحديد اليوم",
                        onClick = ::openDatePicker,
                        isPrimary = false,
                        modifier = Modifier.weight(1f),
                    )
                    CosmicPillButton(
                        text = dueAt?.format(plannerTimeFormatter) ?: "تحديد الوقت",
                        onClick = ::openTimePicker,
                        isPrimary = false,
                        modifier = Modifier.weight(1f),
                    )
                }

                CosmicCard(
                    borderColor = if (reminderEnabled) CosmicPalette.Lime.copy(alpha = 0.5f) else CosmicPalette.Border,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("منبّه قبل الموعد", style = MaterialTheme.typography.titleSmall, color = CosmicPalette.TextPrimary)
                            Text(
                                "إشعار على موبايلك في الوقت المحدد",
                                style = MaterialTheme.typography.bodySmall,
                                color = CosmicPalette.TextSecondary,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = reminderEnabled,
                            onCheckedChange = { enabled ->
                                reminderEnabled = enabled
                                if (enabled && dueAt == null) dueAt = LocalDateTime.now().plusHours(1)
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = CosmicPalette.TextOnBright,
                                checkedTrackColor = CosmicPalette.Lime,
                                uncheckedThumbColor = CosmicPalette.TextSecondary,
                                uncheckedTrackColor = CosmicPalette.SurfaceElevated,
                            ),
                        )
                    }
                    if (reminderEnabled) {
                        Spacer(Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf(0, 5, 15, 30, 60)) { minutes ->
                                CosmicFilterChip(
                                    label = if (minutes == 0) "وقت الموعد" else "$minutes د",
                                    selected = leadMinutes == minutes,
                                    onClick = { leadMinutes = minutes },
                                )
                            }
                        }
                    }
                }

                error?.let {
                    Text(
                        text = it,
                        color = CosmicPalette.Pink,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }

                Spacer(Modifier.height(4.dp))
                CosmicPillButton(
                    text = if (isSaving) "جارٍ الإطلاق..." else "أطلقها في مدارك (حفظ)",
                    enabled = !isSaving,
                    onClick = {
                        val cleanTitle = title.trim()
                        when {
                            cleanTitle.isBlank() -> error = "اكتب عنوانًا للعنصر."
                            reminderEnabled && dueAt == null -> error = "حدد موعد التذكير أولًا."
                            reminderEnabled && dueAt!!.minusMinutes(leadMinutes.toLong()).isBefore(LocalDateTime.now()) ->
                                error = "موعد التذكير أصبح في الماضي. اختر وقتًا قادمًا."
                            else -> {
                                val dueIso = dueAt?.toOffsetIso()
                                val reminderIso = if (reminderEnabled) {
                                    dueAt?.minusMinutes(leadMinutes.toLong())?.toOffsetIso()
                                } else null
                                onSave(
                                    StudentPersonalItem(
                                        id = initialItem?.id.orEmpty(),
                                        type = type,
                                        title = cleanTitle,
                                        details = details.trim().ifBlank { null },
                                        subjectName = subject.trim().ifBlank { null },
                                        dueAt = dueIso,
                                        remindAt = reminderIso,
                                        isCompleted = initialItem?.isCompleted ?: false,
                                        createdAt = initialItem?.createdAt.orEmpty(),
                                        updatedAt = initialItem?.updatedAt.orEmpty(),
                                    ),
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                CosmicPillButton(
                    text = "إلغاء",
                    isPrimary = false,
                    enabled = !isSaving,
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .defaultMinSize(minWidth = 140.dp),
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

private val plannerDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEEE، d MMMM", Locale("ar"))

private val plannerTimeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("hh:mm a", Locale("ar"))

private fun String?.toLocalDateTimeOrNull(): LocalDateTime? {
    if (this.isNullOrBlank()) return null
    return runCatching { OffsetDateTime.parse(this).atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime() }
        .getOrNull()
        ?: runCatching { LocalDateTime.parse(this) }.getOrNull()
}

private fun LocalDateTime.toOffsetIso(): String =
    atZone(ZoneId.systemDefault()).toOffsetDateTime().toString()

private fun String.toPlannerDateLabel(): String =
    toLocalDateTimeOrNull()?.format(DateTimeFormatter.ofPattern("d MMM • hh:mm a", Locale("ar")))
        ?: take(16).replace('T', ' ')
