package com.example.domain.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

/**
 * Builds a transparent weekly report from teacher-entered records.
 * The default window is the latest seven calendar days; comparisons use the seven days before it.
 */
object FamilyWeeklyInsightsCalculator {

    fun calculate(
        child: ChildStudent,
        attendance: List<AttendanceRecord>,
        homework: List<HomeworkTask>,
        exams: List<ExamResult>,
        referenceDate: Date = Date(),
    ): FamilyWeeklyInsight {
        val today = Calendar.getInstance().apply {
            time = referenceDate
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val currentStart = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -6) }
        val previousStart = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -13) }
        val previousEnd = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -7) }

        fun inRange(value: String, start: Calendar, end: Calendar): Boolean {
            val date = parseDate(value) ?: return false
            return !date.before(start.time) && !date.after(end.time)
        }

        val ownAttendance = attendance.filter { it.studentId == child.id }
        val currentAttendance = ownAttendance.filter { inRange(it.dateLabel, currentStart, today) }
        val ownHomework = homework.filter { it.studentId == child.id }
        val currentHomework = ownHomework.filter { inRange(it.createdAtLabel, currentStart, today) }
        val ownExams = exams.filter { it.studentId == child.id }
        val currentGradedExams = ownExams.filter {
            it.score != null && it.maxScore != null && it.maxScore > 0 &&
                inRange(it.dateLabel, currentStart, today)
        }
        val previousGradedExams = ownExams.filter {
            it.score != null && it.maxScore != null && it.maxScore > 0 &&
                inRange(it.dateLabel, previousStart, previousEnd)
        }

        val currentAverage = averagePercent(currentGradedExams)
        val previousAverage = averagePercent(previousGradedExams)
        val delta = if (currentAverage != null && previousAverage != null) {
            currentAverage - previousAverage
        } else {
            null
        }

        // Keep the same subject separate when it is taught by different teachers.
        // This makes the family view useful across the child's full teacher network.
        val currentByTeacherSubject = currentGradedExams.groupBy {
            it.teacherId to it.subjectName.trim().ifBlank { "مادة غير محددة" }
        }
        val previousByTeacherSubject = previousGradedExams.groupBy {
            it.teacherId to it.subjectName.trim().ifBlank { "مادة غير محددة" }
        }
        val subjectInsights = (currentByTeacherSubject.keys + previousByTeacherSubject.keys)
            .distinct()
            .map { key ->
                val currentSubjectExams = currentByTeacherSubject[key].orEmpty()
                val previousSubjectExams = previousByTeacherSubject[key].orEmpty()
                val representative = currentSubjectExams.firstOrNull() ?: previousSubjectExams.first()
                val currentSubjectAverage = averagePercent(currentSubjectExams)
                val previousSubjectAverage = averagePercent(previousSubjectExams)
                FamilySubjectInsight(
                    teacherId = key.first,
                    teacherName = representative.teacherName,
                    subjectName = key.second,
                    gradedExams = currentSubjectExams.size,
                    averageScorePercent = currentSubjectAverage,
                    previousAverageScorePercent = previousSubjectAverage,
                    progressDeltaPercent = if (currentSubjectAverage != null && previousSubjectAverage != null) {
                        currentSubjectAverage - previousSubjectAverage
                    } else {
                        null
                    },
                )
            }
            .sortedWith(
                compareBy<FamilySubjectInsight> { it.progressDeltaPercent ?: Double.POSITIVE_INFINITY }
                    .thenBy { it.averageScorePercent ?: Double.POSITIVE_INFINITY },
            )

        val present = currentAttendance.count { it.status == AttendanceStatus.PRESENT }
        val absent = currentAttendance.count { it.status == AttendanceStatus.ABSENT }
        val late = currentAttendance.count { it.status == AttendanceStatus.LATE }
        val completedHomework = currentHomework.count { it.status == HomeworkStatus.COMPLETED }
        val overdueHomework = ownHomework.count { it.status == HomeworkStatus.OVERDUE }

        val priority = when {
            absent >= 2 -> "تم تسجيل $absent حالات غياب خلال آخر 7 أيام."
            overdueHomework >= 2 -> "يوجد $overdueHomework واجبات متأخرة تحتاج متابعة."
            delta != null && delta <= -10.0 -> "متوسط الدرجات انخفض ${format(abs(delta))}% مقارنة بالأسبوع السابق."
            else -> null
        }

        val hasData = currentAttendance.isNotEmpty() || currentHomework.isNotEmpty() ||
            currentGradedExams.isNotEmpty() || previousGradedExams.isNotEmpty()

        return FamilyWeeklyInsight(
            studentId = child.id,
            studentName = child.fullName,
            attendanceSessions = currentAttendance.size,
            presentSessions = present,
            absentSessions = absent,
            lateSessions = late,
            homeworkAssigned = currentHomework.size,
            homeworkCompleted = completedHomework,
            overdueHomework = overdueHomework,
            gradedExams = currentGradedExams.size,
            averageScorePercent = currentAverage,
            previousAverageScorePercent = previousAverage,
            progressDeltaPercent = delta,
            priorityMessage = priority,
            hasEnoughData = hasData,
            subjectInsights = subjectInsights,
        )
    }

    fun calculateFamily(
        children: List<ChildStudent>,
        attendanceByStudent: Map<String, List<AttendanceRecord>>,
        homework: List<HomeworkTask>,
        examsByStudent: Map<String, List<ExamResult>>,
        referenceDate: Date = Date(),
    ): List<FamilyWeeklyInsight> = children.map { child ->
        calculate(
            child = child,
            attendance = attendanceByStudent[child.id].orEmpty(),
            homework = homework,
            exams = examsByStudent[child.id].orEmpty(),
            referenceDate = referenceDate,
        )
    }.sortedWith(
        compareByDescending<FamilyWeeklyInsight> { it.priorityMessage != null }
            .thenByDescending { it.absentSessions }
            .thenByDescending { it.overdueHomework },
    )

    private fun averagePercent(exams: List<ExamResult>): Double? {
        if (exams.isEmpty()) return null
        val percentages = exams.mapNotNull { exam ->
            val score = exam.score ?: return@mapNotNull null
            val max = exam.maxScore?.takeIf { it > 0.0 } ?: return@mapNotNull null
            (score / max * 100.0).takeIf { it.isFinite() }
        }
        return percentages.takeIf { it.isNotEmpty() }?.average()
    }

    private fun parseDate(value: String): Date? {
        val normalized = value.trim().take(10).replace('/', '-')
        val patterns = listOf("yyyy-MM-dd", "dd-MM-yyyy", "MM-dd-yyyy")
        for (pattern in patterns) {
            val parser = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
            runCatching { parser.parse(normalized) }.getOrNull()?.let { return it }
        }
        return null
    }

    private fun format(value: Double): String =
        String.format(Locale.US, "%.1f", value)
}
