package com.example

import com.example.domain.model.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale

class FamilyWeeklyInsightsCalculatorTest {

    private val referenceDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse("2026-12-13")!!

    private fun child(id: String, name: String) = ChildStudent(
        id = id,
        fullName = name,
        gradeLevel = "المرحلة الإعدادية",
        schoolName = "مدار",
        avatarColorIndex = 0,
        trackingStatus = TrackingStatus.ON_TRACK,
        teachersCount = 2,
        pendingHomeworkCount = 0,
        upcomingExamsCount = 0,
        todayAttendanceLabel = "حاضر",
        absenceCountThisMonth = 0,
        lastActivityText = "",
    )

    private fun attendance(id: String, studentId: String, date: String, status: AttendanceStatus) =
        AttendanceRecord(
            id = id,
            studentId = studentId,
            teacherId = "teacher-$studentId",
            teacherName = "مدرس",
            subjectName = "رياضيات",
            accentIndex = 0,
            dateLabel = date,
            monthKey = date.take(7),
            sessionTitle = "حصة",
            status = status,
        )

    private fun homework(id: String, studentId: String, created: String, status: HomeworkStatus) =
        HomeworkTask(
            id = id,
            studentId = studentId,
            studentName = "الطالب",
            teacherId = "teacher-$studentId",
            teacherName = "مدرس",
            subjectName = "رياضيات",
            accentIndex = 0,
            title = "واجب $id",
            shortDescription = "",
            instructions = "",
            dueDateLabel = created,
            createdAtLabel = created,
            status = status,
        )

    private fun exam(
        id: String,
        studentId: String,
        date: String,
        score: Double,
        max: Double,
        teacherId: String = "teacher-$studentId",
        teacherName: String = "مدرس",
        subjectName: String = "رياضيات",
    ) = ExamResult(
            id = id,
            studentId = studentId,
            teacherId = teacherId,
            teacherName = teacherName,
            subjectName = subjectName,
            accentIndex = 0,
            title = "اختبار $id",
            dateLabel = date,
            status = ExamStatus.GRADED,
            score = score,
            maxScore = max,
        )

    @Test
    fun `weekly report compares actual exam averages with previous week and flags recorded risk`() {
        val student = child("student-a", "أحمد")
        val result = FamilyWeeklyInsightsCalculator.calculate(
            child = student,
            attendance = listOf(
                attendance("a1", student.id, "2026-12-12", AttendanceStatus.PRESENT),
                attendance("a2", student.id, "2026-12-10", AttendanceStatus.ABSENT),
                attendance("a3", "sibling", "2026-12-11", AttendanceStatus.ABSENT),
            ),
            homework = listOf(
                homework("h1", student.id, "2026-12-11", HomeworkStatus.COMPLETED),
                homework("h2", student.id, "2026-12-09", HomeworkStatus.OVERDUE),
                homework("h3", "sibling", "2026-12-09", HomeworkStatus.OVERDUE),
            ),
            exams = listOf(
                exam("e1", student.id, "2026-12-10", 40.0, 50.0),
                exam("e2", student.id, "2026-12-03", 45.0, 50.0),
                exam("e3", "sibling", "2026-12-12", 10.0, 10.0),
            ),
            referenceDate = referenceDate,
        )

        assertEquals(2, result.attendanceSessions)
        assertEquals(1, result.presentSessions)
        assertEquals(1, result.absentSessions)
        assertEquals(2, result.homeworkAssigned)
        assertEquals(1, result.homeworkCompleted)
        assertEquals(1, result.overdueHomework)
        assertEquals(1, result.gradedExams)
        assertEquals(80.0, result.averageScorePercent!!, 0.001)
        assertEquals(90.0, result.previousAverageScorePercent!!, 0.001)
        assertEquals(-10.0, result.progressDeltaPercent!!, 0.001)
        assertTrue(result.priorityMessage?.contains("انخفض") == true)
    }

    @Test
    fun `weekly report never invents a trend when there are no previous graded exams`() {
        val student = child("student-a", "أحمد")
        val result = FamilyWeeklyInsightsCalculator.calculate(
            child = student,
            attendance = emptyList(),
            homework = emptyList(),
            exams = listOf(exam("e1", student.id, "2026-12-12", 9.0, 10.0)),
            referenceDate = referenceDate,
        )

        assertEquals(90.0, result.averageScorePercent!!, 0.001)
        assertNull(result.previousAverageScorePercent)
        assertNull(result.progressDeltaPercent)
        assertNull(result.priorityMessage)
        assertTrue(result.hasEnoughData)
    }

    @Test
    fun `family report prioritizes real absences and isolates every child's records`() {
        val ahmed = child("student-a", "أحمد")
        val sara = child("student-b", "سارة")
        val reports = FamilyWeeklyInsightsCalculator.calculateFamily(
            children = listOf(ahmed, sara),
            attendanceByStudent = mapOf(
                ahmed.id to listOf(
                    attendance("a1", ahmed.id, "2026-12-12", AttendanceStatus.ABSENT),
                    attendance("a2", ahmed.id, "2026-12-11", AttendanceStatus.ABSENT),
                ),
                sara.id to listOf(attendance("s1", sara.id, "2026-12-12", AttendanceStatus.PRESENT)),
            ),
            homework = listOf(
                homework("h1", ahmed.id, "2026-12-11", HomeworkStatus.OVERDUE),
                homework("h2", sara.id, "2026-12-11", HomeworkStatus.COMPLETED),
            ),
            examsByStudent = emptyMap(),
            referenceDate = referenceDate,
        )

        assertEquals(ahmed.id, reports.first().studentId)
        assertTrue(reports.first().priorityMessage?.contains("غياب") == true)
        val saraReport = reports.first { it.studentId == sara.id }
        assertEquals(1, saraReport.presentSessions)
        assertEquals(0, saraReport.absentSessions)
        assertEquals(1, saraReport.homeworkCompleted)
        assertFalse(saraReport.priorityMessage != null)
    }

    @Test
    fun `weekly report keeps the same subject separate across teachers and compares real periods`() {
        val student = child("student-a", "أحمد")
        val result = FamilyWeeklyInsightsCalculator.calculate(
            child = student,
            attendance = emptyList(),
            homework = emptyList(),
            exams = listOf(
                exam("math-a-current", student.id, "2026-12-10", 40.0, 50.0, "teacher-a", "أ. سارة"),
                exam("math-a-previous", student.id, "2026-12-03", 45.0, 50.0, "teacher-a", "أ. سارة"),
                exam("math-b-current", student.id, "2026-12-11", 18.0, 20.0, "teacher-b", "أ. محمود"),
                exam("math-b-previous", student.id, "2026-12-04", 16.0, 20.0, "teacher-b", "أ. محمود"),
                exam("sibling-current", "sibling", "2026-12-12", 1.0, 10.0, "teacher-a", "أ. سارة"),
            ),
            referenceDate = referenceDate,
        )

        assertEquals(2, result.subjectInsights.size)
        val sara = result.subjectInsights.first { it.teacherId == "teacher-a" }
        val mahmoud = result.subjectInsights.first { it.teacherId == "teacher-b" }

        assertEquals("رياضيات", sara.subjectName)
        assertEquals("أ. سارة", sara.teacherName)
        assertEquals(1, sara.gradedExams)
        assertEquals(80.0, sara.averageScorePercent!!, 0.001)
        assertEquals(90.0, sara.previousAverageScorePercent!!, 0.001)
        assertEquals(-10.0, sara.progressDeltaPercent!!, 0.001)

        assertEquals("رياضيات", mahmoud.subjectName)
        assertEquals("أ. محمود", mahmoud.teacherName)
        assertEquals(1, mahmoud.gradedExams)
        assertEquals(90.0, mahmoud.averageScorePercent!!, 0.001)
        assertEquals(80.0, mahmoud.previousAverageScorePercent!!, 0.001)
        assertEquals(10.0, mahmoud.progressDeltaPercent!!, 0.001)
    }

}
