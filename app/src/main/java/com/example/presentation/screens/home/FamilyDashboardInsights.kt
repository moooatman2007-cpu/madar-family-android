package com.example.presentation.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AssignmentLate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.MadarNetworkMonitor
import com.example.data.OfflineSyncStatus
import com.example.domain.model.AttendanceRecord
import com.example.domain.model.AttendanceStatus
import com.example.domain.model.ExamResult
import com.example.domain.model.ExamStatus
import com.example.domain.model.FamilyWeeklyInsight
import com.example.domain.model.HomeworkStatus
import com.example.domain.model.HomeworkTask
import com.example.domain.model.SubjectProgressSeries
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OfflineSyncStatusCard(status: OfflineSyncStatus?, modifier: Modifier = Modifier) {
    val online by MadarNetworkMonitor.isOnline.collectAsStateWithLifecycle()
    val pending = status?.pendingMutationCount ?: 0
    // A healthy online state is quiet by design; reserve dashboard space for actionable
    // warnings only. Offline mode and queued changes remain visible to the user.
    if (online == true && pending == 0) return
    val (headline, detail, tint) = when (online) {
        true -> Triple("متصل بالإنترنت", if (pending > 0) "توجد $pending عملية في انتظار المزامنة." else "المزامنة التلقائية مفعّلة.", MaterialTheme.colorScheme.primary)
        false -> Triple("تعمل دون إنترنت", "تظهر آخر نسخة محفوظة، وستبدأ المزامنة تلقائيًا عند عودة الاتصال.", MaterialTheme.colorScheme.error)
        null -> Triple("جارٍ تحديد حالة الاتصال", "سيتم تحديث حالة المزامنة تلقائيًا.", MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val lastUpdated = status?.lastSnapshotAtMillis?.takeIf { it > 0L }?.let {
        SimpleDateFormat("dd MMM yyyy · HH:mm", Locale("ar", "EG")).format(Date(it))
    } ?: "لم تكتمل مزامنة بيانات بعد"

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            Box(Modifier.size(38.dp).clip(CircleShape).background(tint.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(tint))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(headline, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("آخر تحديث محفوظ: $lastUpdated", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private data class FollowUpEntry(
    val title: String,
    val detail: String,
    val value: String,
    val urgent: Boolean,
    val onClick: () -> Unit,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

@Composable
fun ParentFollowUpCenter(
    absenceCount: Int,
    overdueHomeworkCount: Int,
    upcomingExamCount: Int,
    incomingTeacherReplies: Int,
    dueAmount: Double,
    canViewPayments: Boolean,
    onAttendance: () -> Unit,
    onHomework: () -> Unit,
    onExams: () -> Unit,
    onMessages: () -> Unit,
    onPayments: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val entries = buildList {
        add(FollowUpEntry("الغياب خلال آخر 7 أيام", if (absenceCount > 0) "راجع حصص الغياب وتفاصيلها" else "لا يوجد غياب مسجل في الفترة", absenceCount.toString(), absenceCount > 0, onAttendance, Icons.Rounded.EventBusy))
        add(FollowUpEntry("الواجبات المتأخرة", if (overdueHomeworkCount > 0) "افتح الواجبات لمعرفة المطلوب" else "لا توجد واجبات متأخرة", overdueHomeworkCount.toString(), overdueHomeworkCount > 0, onHomework, Icons.Rounded.AssignmentLate))
        add(FollowUpEntry("الاختبارات القادمة", if (upcomingExamCount > 0) "راجع مواعيد الاختبارات والاستعداد" else "لا توجد اختبارات قادمة مسجلة", upcomingExamCount.toString(), false, onExams, Icons.Rounded.CalendarMonth))
        add(FollowUpEntry("ردود المدرسين في المحادثات", if (incomingTeacherReplies > 0) "توجد محادثات آخر رسالة بها من المدرس" else "لا توجد ردود واردة ظاهرة حاليًا", incomingTeacherReplies.toString(), incomingTeacherReplies > 0, onMessages, Icons.Rounded.ChatBubbleOutline))
        if (canViewPayments) {
            add(FollowUpEntry("المبالغ المستحقة", if (dueAmount > 0.0) "افتح المركز المالي لمراجعة التفاصيل" else "لا توجد مبالغ متبقية مسجلة", dueAmount.toInt().toString() + " ج.م", dueAmount > 0.0, onPayments, Icons.Rounded.Payments))
        }
    }

    Surface(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("مركز متابعة الأسرة", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                    Text("ملخص الإجراءات المهمة للابن المحدد", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text("متابعة", modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
            entries.forEach { entry ->
                Surface(modifier = Modifier.fillMaxWidth().clickable(onClick = entry.onClick), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(entry.icon, contentDescription = null, tint = if (entry.urgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(entry.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(entry.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Text(entry.value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = if (entry.urgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                    }
                }
            }
            Text("عدد الرسائل يمثل المحادثات التي آخر رسالة بها من المدرس، وليس حالة قراءة الرسالة.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun FamilyProgressOverview(
    insight: FamilyWeeklyInsight?,
    progressSeries: List<SubjectProgressSeries>,
    isPartial: Boolean,
    onOpenDetails: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardModifier = modifier.fillMaxWidth().let { base ->
        if (onOpenDetails != null) base.clickable(onClick = onOpenDetails) else base
    }
    Surface(modifier = cardModifier, shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("تطور مستوى الابن", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                    Text("مقارنة أسبوعية من سجلات المدرسين", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Rounded.School, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            if (insight == null || !insight.hasEnoughData) {
                Text("سيظهر التقدم هنا بعد تسجيل حضور أو واجبات أو نتائج فعلية.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                val attendancePct = if (insight.attendanceSessions > 0) ((insight.presentSessions + insight.lateSessions) * 100.0 / insight.attendanceSessions).coerceIn(0.0, 100.0) else null
                val homeworkPct = if (insight.homeworkAssigned > 0) (insight.homeworkCompleted * 100.0 / insight.homeworkAssigned).coerceIn(0.0, 100.0) else null
                ProgressMetric("الالتزام بالحضور", attendancePct)
                ProgressMetric("إنجاز الواجبات", homeworkPct)
                ProgressMetric("متوسط نتائج الاختبارات", insight.averageScorePercent)
                if (insight.progressDeltaPercent != null) {
                    val delta = insight.progressDeltaPercent
                    val description = when {
                        delta > 0.1 -> "تحسن " + String.format(Locale("ar", "EG"), "%.1f", delta) + " نقطة عن الأسبوع السابق"
                        delta < -0.1 -> "انخفاض " + String.format(Locale("ar", "EG"), "%.1f", -delta) + " نقطة عن الأسبوع السابق"
                        else -> "المتوسط قريب من الأسبوع السابق"
                    }
                    Text(description, style = MaterialTheme.typography.labelMedium, color = if (delta >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                } else {
                    Text("يلزم وجود نتائج في الأسبوعين لإظهار مقارنة الدرجات.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val subjects = progressSeries.mapNotNull { series ->
                    series.points.lastOrNull()?.second?.let { Triple(series.subjectName, it.toDouble(), series.teacherName) }
                }.take(4)
                if (subjects.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text("أحدث مستوى حسب المادة", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    subjects.forEach { row ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(row.first + " · " + row.third, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(row.second.toInt().toString() + "%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                            ProgressTrack(row.second / 100.0)
                        }
                    }
                }
            }
            if (isPartial) Text("بعض المؤشرات من آخر نسخة محفوظة دون اتصال؛ راجع الاتصال لتحديثها.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
            Text("افتح تفاصيل التقارير والمقارنات", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
fun StudentAchievementCard(
    homework: List<HomeworkTask>,
    attendance: List<AttendanceRecord>,
    exams: List<ExamResult>,
    modifier: Modifier = Modifier,
    onOpenDetails: (() -> Unit)? = null,
) {
    val completedHomework = homework.count { it.status == HomeworkStatus.COMPLETED }
    val attendedSessions = attendance.count { it.status == AttendanceStatus.PRESENT || it.status == AttendanceStatus.LATE }
    val scores = exams.filter { it.status == ExamStatus.GRADED }.mapNotNull { exam ->
        val score = exam.score ?: return@mapNotNull null
        val maximum = exam.maxScore?.takeIf { it > 0.0 } ?: return@mapNotNull null
        (score / maximum * 100.0).takeIf { it.isFinite() }
    }
    val averageScore = scores.takeIf { it.isNotEmpty() }?.average()
    val points = completedHomework * 10 + attendedSessions * 5 + scores.size * 2
    val hasRecords = homework.isNotEmpty() || attendance.isNotEmpty() || exams.isNotEmpty()

    val cardModifier = modifier.fillMaxWidth().let { base ->
        onOpenDetails?.let { action -> base.clickable(onClick = action) } ?: base
    }
    Surface(modifier = cardModifier, shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("إنجازاتك الشخصية", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                    Text("تقدمك من سجلاتك الحالية فقط — دون مقارنة بزملائك", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(points.toString(), modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer, fontWeight = FontWeight.Bold)
                }
            }
            if (!hasRecords) {
                Text("ابدأ بحضور حصصك وتسليم واجباتك، وستظهر إنجازاتك هنا.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                AchievementMilestone("منجز الواجبات", completedHomework / 3.0, completedHomework >= 3, completedHomework.toString() + " من 3 واجبات مكتملة")
                AchievementMilestone("منتظم في الحضور", attendedSessions / 5.0, attendedSessions >= 5, attendedSessions.toString() + " من 5 حصص حاضرة أو متأخرة")
                AchievementMilestone("متقدم دراسيًا", (averageScore ?: 0.0) / 80.0, (averageScore ?: 0.0) >= 80.0, averageScore?.let { "متوسط النتائج " + it.toInt() + "%" } ?: "تظهر بعد رصد أول نتيجة")
            }
            Text("احتساب النقاط: 10 لكل واجب مكتمل، و5 لكل حضور، و2 لكل نتيجة مرصودة.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("عرض تقاريرك وتفاصيل التقدم", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun AchievementMilestone(title: String, progress: Double, completed: Boolean, detail: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(if (completed) "شارة مكتملة" else "قيد التقدم", style = MaterialTheme.typography.labelSmall, color = if (completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ProgressTrack(progress)
        Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ProgressMetric(label: String, value: Double?) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            Text(value?.let { it.toInt().toString() + "%" } ?: "لا توجد بيانات", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
        if (value != null) ProgressTrack(value / 100.0)
    }
}

@Composable
private fun ProgressTrack(value: Double) {
    val fraction = value.toFloat().coerceIn(0f, 1f)
    Box(modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        Box(modifier = Modifier.fillMaxWidth(fraction).height(7.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary))
    }
}
