package com.example.presentation.screens.student

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Build
import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.components.MadarEmptyState
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarTopBar
import com.example.domain.model.ScreenUiState
import com.example.domain.model.StudentPersonalItem
import com.example.domain.model.StudentPersonalItemType
import com.example.notifications.StudentPlannerReminderScheduler
import com.example.presentation.state.StudentDashboardUiState
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

private enum class StudentPlannerFilter(val label: String) {
    ALL("الكل"),
    NOTES("ملاحظاتي"),
    TASKS("مهامي"),
    REMINDERS("تذكيراتي"),
    FLASHCARDS("بطاقات المراجعة"),
}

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

    Scaffold(
        modifier = modifier.testTag("student_planner_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "جدولي الشخصي",
                subtitle = "رتّب يومك وملاحظاتك ومواعيدك",
                showBack = true,
                onBackClick = onBack,
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingItem = null
                    showEditor = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("student_planner_add"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "إضافة عنصر")
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "planner_intro") {
                val activeCount = items.count { !it.isCompleted }
                val tasksCount = items.count { it.type == StudentPersonalItemType.TASK && !it.isCompleted }
                val remindersCount = items.count {
                    !it.isCompleted && (it.type == StudentPersonalItemType.REMINDER || it.remindAt != null)
                }
                Card(
                    modifier = Modifier.testTag("student_planner_summary"),
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(17.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.EventNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(12.dp).size(30.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "مساحتك الخاصة",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    "خطّط ليومك وتابع مهامك ومواعيدك من مكان واحد.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PlannerSummaryMetric("عناصر مفتوحة", activeCount, Modifier.weight(1f))
                            PlannerSummaryMetric("مهام", tasksCount, Modifier.weight(1f))
                            PlannerSummaryMetric("تذكيرات", remindersCount, Modifier.weight(1f))
                        }
                    }
                }
            }

            item(key = "planner_focus_timer") {
                StudentFocusTimerCard()
            }

            item(key = "planner_filters") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(StudentPlannerFilter.entries) { option ->
                        FilterChip(
                            selected = filter == option,
                            onClick = { filter = option },
                            label = { Text(option.label) },
                        )
                    }
                }
            }

            uiState.personalItemNotice?.let { notice ->
                item(key = "planner_notice") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(notice, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = onRefresh) { Text("تحديث") }
                        }
                    }
                }
            }

            when (val state = uiState.personalItems) {
                ScreenUiState.Loading -> item(key = "planner_loading") {
                    CircularProgressIndicator(modifier = Modifier.padding(32.dp))
                }
                is ScreenUiState.Success -> {
                    val filtered = when (filter) {
                        StudentPlannerFilter.ALL -> items
                        StudentPlannerFilter.NOTES -> items.filter { it.type == StudentPersonalItemType.NOTE }
                        StudentPlannerFilter.TASKS -> items.filter { it.type == StudentPersonalItemType.TASK }
                        StudentPlannerFilter.REMINDERS -> items.filter { it.type == StudentPersonalItemType.REMINDER || it.remindAt != null }
                        StudentPlannerFilter.FLASHCARDS -> items.filter { it.type == StudentPersonalItemType.FLASHCARD }
                    }
                    item(key = "planner_count") {
                        Text(
                            text = when (filter) {
                                StudentPlannerFilter.ALL -> "كل عناصر جدولك (" + filtered.size + ")"
                                StudentPlannerFilter.NOTES -> "ملاحظاتك (" + filtered.size + ")"
                                StudentPlannerFilter.TASKS -> "مهامك (" + filtered.size + ")"
                                StudentPlannerFilter.REMINDERS -> "تذكيراتك (" + filtered.size + ")"
                                StudentPlannerFilter.FLASHCARDS -> "بطاقات المراجعة (" + filtered.size + ")"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    if (filtered.isEmpty()) {
                        item(key = "planner_empty") {
                            MadarEmptyState(
                                title = "مفيش عناصر هنا لسه",
                                description = "اضغط على علامة + وأضف أول ملاحظة أو مهمة أو تذكير.",
                                showIllustration = false,
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { item ->
                            StudentPersonalItemCard(
                                item = item,
                                onEdit = {
                                    editingItem = item
                                    showEditor = true
                                },
                                onToggleCompleted = { completed ->
                                    if (completed) StudentPlannerReminderScheduler.cancel(context, uiState.boundStudentId, item.id)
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
                    MadarScreenStateView(
                        state = state,
                        onRetry = onRefresh,
                        modifier = Modifier.fillMaxWidth(),
                    ) { }
                }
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

@Composable
private fun PlannerSummaryMetric(label: String, value: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(15.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                value.toString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun StudentFocusTimerCard() {
    val context = LocalContext.current
    var durationMinutes by remember { mutableStateOf(25) }
    var secondsRemaining by remember { mutableStateOf(25 * 60) }
    var isRunning by remember { mutableStateOf(false) }

    LaunchedEffect(isRunning, secondsRemaining) {
        if (isRunning && secondsRemaining <= 0) {
            isRunning = false
            Toast.makeText(context, "انتهت جلسة التركيز. خذ استراحة قصيرة 🌿", Toast.LENGTH_LONG).show()
        } else if (isRunning) {
            delay(1_000)
            secondsRemaining -= 1
        }
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("مؤقت التركيز", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("ذاكر بتركيز وخذ استراحة بين الجلسات", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Rounded.Alarm, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Text(
                text = "%02d:%02d".format(Locale.US, secondsRemaining / 60, secondsRemaining % 60),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            if (!isRunning) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 25, 45).forEach { minutes ->
                        FilterChip(
                            selected = durationMinutes == minutes,
                            onClick = {
                                durationMinutes = minutes
                                secondsRemaining = minutes * 60
                            },
                            label = { Text("$minutes دقيقة") },
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (secondsRemaining <= 0) secondsRemaining = durationMinutes * 60
                        isRunning = !isRunning
                    },
                ) {
                    Text(if (isRunning) "إيقاف مؤقت" else "ابدأ المذاكرة")
                }
                OutlinedButton(
                    onClick = {
                        isRunning = false
                        secondsRemaining = durationMinutes * 60
                    },
                ) { Text("إعادة") }
            }
        }
    }
}

@Composable
private fun StudentPersonalItemCard(
    item: StudentPersonalItem,
    onEdit: () -> Unit,
    onToggleCompleted: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    var answerVisible by remember(item.id) { mutableStateOf(false) }
    val typeIcon = when (item.type) {
        StudentPersonalItemType.NOTE -> Icons.Rounded.StickyNote2
        StudentPersonalItemType.TASK -> Icons.Rounded.Assignment
        StudentPersonalItemType.REMINDER -> Icons.Rounded.Alarm
        StudentPersonalItemType.FLASHCARD -> Icons.Rounded.StickyNote2
    }
    Card(
        onClick = onEdit,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = item.isCompleted, onCheckedChange = onToggleCompleted)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(item.type.labelAr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text(
                        item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    )
                }
                Icon(typeIcon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                IconButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, contentDescription = "تعديل") }
                IconButton(onClick = onDelete) { Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف") }
            }
            item.details?.takeIf { it.isNotBlank() }?.let { detail ->
                if (item.type == StudentPersonalItemType.FLASHCARD) {
                    TextButton(onClick = { answerVisible = !answerVisible }) {
                        Text(if (answerVisible) "إخفاء الإجابة" else "إظهار الإجابة")
                    }
                    if (answerVisible) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(
                                detail,
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                } else {
                    Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item.subjectName?.takeIf { it.isNotBlank() }?.let {
                Text("المادة: " + it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            }
            item.dueAt?.let {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.EventNote, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                    Text(
                        "الموعد: " + it.toPlannerDateLabel(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item.remindAt?.takeIf { !item.isCompleted }?.let {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("منبّه مفعّل • " + it.toPlannerDateLabel(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            if (item.isPendingSync) {
                Text(
                    "محفوظ على الجهاز • بانتظار المزامنة",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
            if (item.isCompleted) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                    Text("تم الإنجاز", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                }
            }
        }
    }
}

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
                if (due != null && remind != null) java.time.Duration.between(remind, due).toMinutes().toInt().coerceIn(0, 60)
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialItem == null) "إضافة لجدولك" else "تعديل العنصر") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(StudentPersonalItemType.entries) { option ->
                        FilterChip(
                            selected = type == option,
                            onClick = { type = option },
                            label = { Text(option.labelAr) },
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(160); error = null },
                    label = { Text(if (type == StudentPersonalItemType.FLASHCARD) "السؤال أو المصطلح" else "العنوان") },
                    placeholder = { Text("مثلاً: مراجعة درس الكسور") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it.take(4000) },
                    label = { Text(if (type == StudentPersonalItemType.FLASHCARD) "الإجابة" else "التفاصيل أو المعلومة") },
                    placeholder = { Text(if (type == StudentPersonalItemType.FLASHCARD) "اكتب الإجابة التي ستراجعها..." else "اكتب أي ملحوظة تحب ترجع لها...") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it.take(100) },
                    label = { Text("المادة (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = ::openDatePicker) { Text(dueAt?.format(plannerDateFormatter) ?: "تحديد اليوم") }
                    TextButton(onClick = ::openTimePicker) { Text(dueAt?.format(plannerTimeFormatter) ?: "تحديد الوقت") }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("منبّه قبل الموعد", style = MaterialTheme.typography.titleSmall)
                        Text("إشعار على موبايلك في الوقت المحدد", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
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
                    )
                }
                if (reminderEnabled) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(listOf(0, 5, 15, 30, 60)) { minutes ->
                            FilterChip(
                                selected = leadMinutes == minutes,
                                onClick = { leadMinutes = minutes },
                                label = { Text(if (minutes == 0) "وقت الموعد" else "$minutes د") },
                            )
                        }
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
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
            ) { Text(if (isSaving) "جارٍ الحفظ..." else "حفظ") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) { Text("إلغاء") }
        },
    )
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
