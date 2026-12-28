package com.example.core.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.domain.model.AcademicReport
import com.example.domain.model.AttendanceRecord
import com.example.domain.model.AttendanceStatus
import com.example.domain.model.ExamResult
import com.example.domain.model.ExamStatus
import com.example.domain.model.HomeworkStatus
import com.example.domain.model.HomeworkTask
import com.example.domain.model.StudentHomeworkSubmission
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale

object StudentProgressPdfExporter {
    fun share(
        context: Context,
        studentName: String,
        homework: List<HomeworkTask>,
        submissions: List<StudentHomeworkSubmission>,
        exams: List<ExamResult>,
        attendance: List<AttendanceRecord>,
        reports: List<AcademicReport>,
    ) {
        runCatching {
            val bytes = renderPdf(studentName, homework, submissions, exams, attendance, reports)
            val safeId = studentName.filter { it.isLetterOrDigit() }.take(18).ifBlank { "student" }
            val file = File(context.cacheDir, "student_reports").apply { mkdirs() }
                .resolve("Madar-Student-$safeId.pdf")
            file.writeBytes(bytes)
            val uri = FileProvider.getUriForFile(
                context,
                context.packageName + ".fileprovider",
                file,
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newUri(context.contentResolver, "تقرير الطالب من مدار", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(sendIntent, "مشاركة تقرير الطالب"))
        }.onFailure {
            Toast.makeText(context, "تعذر تجهيز تقرير الطالب PDF.", Toast.LENGTH_LONG).show()
        }
    }

    private fun renderPdf(
        studentName: String,
        homework: List<HomeworkTask>,
        submissions: List<StudentHomeworkSubmission>,
        exams: List<ExamResult>,
        attendance: List<AttendanceRecord>,
        reports: List<AcademicReport>,
    ): ByteArray {
        val document = PdfDocument()
        try {
            val width = 595
            val height = 842
            val pageInfo = { number: Int -> PdfDocument.PageInfo.Builder(width, height, number).create() }
            var pageNumber = 1
            var page = document.startPage(pageInfo(pageNumber))
            var canvas = page.canvas
            canvas.drawColor(android.graphics.Color.WHITE)
            val bodyColor = android.graphics.Color.rgb(38, 49, 63)
            val mutedColor = android.graphics.Color.rgb(105, 116, 130)
            val navy = android.graphics.Color.rgb(15, 35, 71)
            val gold = android.graphics.Color.rgb(169, 123, 30)
            var y = 48

            fun newPage() {
                document.finishPage(page)
                pageNumber += 1
                page = document.startPage(pageInfo(pageNumber))
                canvas = page.canvas
                canvas.drawColor(android.graphics.Color.WHITE)
                y = 48
                drawTextBlock(
                    canvas, "تقرير الطالب — تابع",
                    40, y, 515, 20f, navy, true,
                )
                y += 36
            }

            fun addLine(
                text: String,
                size: Float = 14f,
                color: Int = bodyColor,
                bold: Boolean = false,
                gap: Int = 8,
            ) {
                val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = size
                    this.color = color
                    typeface = if (bold) Typeface.create("sans-serif", Typeface.BOLD)
                    else Typeface.create("sans-serif", Typeface.NORMAL)
                }
                val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, 515)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setTextDirection(TextDirectionHeuristics.RTL)
                    .setIncludePad(false)
                    .build()
                if (y + layout.height + gap > 790) newPage()
                canvas.save()
                canvas.translate(40f, y.toFloat())
                layout.draw(canvas)
                canvas.restore()
                y += layout.height + gap
            }

            fun addSection(title: String) {
                y += 8
                addLine(title, 17f, navy, true, 6)
                val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = gold
                    strokeWidth = 2f
                }
                canvas.drawLine(40f, y.toFloat(), 555f, y.toFloat(), linePaint)
                y += 10
            }

            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = navy
            }
            canvas.drawRect(0f, 0f, width.toFloat(), 155f, headerPaint)
            drawTextBlock(canvas, "مدار للأسرة", 40, 28, 515, 18f, android.graphics.Color.WHITE, true)
            drawTextBlock(canvas, "التقرير الدراسي للطالب", 40, 65, 515, 28f, android.graphics.Color.WHITE, true)
            drawTextBlock(
                canvas,
                studentName.ifBlank { "الطالب" } + "  •  " + MadarDateTimeFormatter.formatTodayArabicDate(),
                40, 112, 515, 15f, android.graphics.Color.WHITE, false,
            )
            y = 186

            addSection("ملخص الأداء")
            val completedHomework = homework.count { it.status == HomeworkStatus.COMPLETED }
            val gradedExams = exams.filter { it.status == ExamStatus.GRADED && it.score != null && it.maxScore != null && it.maxScore > 0.0 }
            val attendanceRecorded = attendance.filter { it.status != AttendanceStatus.EXCUSED }
            val attended = attendanceRecorded.count { it.status == AttendanceStatus.PRESENT || it.status == AttendanceStatus.LATE }
            val attendanceRate = if (attendanceRecorded.isEmpty()) null else attended * 100 / attendanceRecorded.size
            val avg = if (gradedExams.isEmpty()) null else gradedExams.map { it.score!! / it.maxScore!! * 100.0 }.average()
            addLine("الواجبات المكتملة: $completedHomework من " + homework.size)
            addLine("تسليمات الواجب: " + submissions.size + " • تم تصحيحها: " + submissions.count { it.status == "REVIEWED" })
            addLine("الحضور: " + (attendanceRate?.let { "$it%" } ?: "لا توجد بيانات كافية"))
            addLine("الاختبارات المرصودة: " + gradedExams.size)
            addLine("متوسط نتائج الاختبارات: " + (avg?.let { String.format(Locale.US, "%.1f%%", it) } ?: "لا توجد درجات مرصودة"))

            addSection("الواجبات والتسليمات")
            if (homework.isEmpty()) addLine("لا توجد واجبات مسجلة حتى تاريخ إنشاء التقرير.", 13f, mutedColor)
            homework.sortedByDescending { it.dueDateLabel }.take(15).forEach { item ->
                addLine(item.title + " • " + item.subjectName, 14f, bodyColor, true, 3)
                addLine("المدرس: " + item.teacherName + " • الموعد: " + MadarDateTimeFormatter.formatDate(item.dueDateLabel) + " • الحالة: " + item.status.labelAr, 12f, mutedColor, false, 7)
            }
            submissions.take(15).forEach { submission ->
                addLine(
                    "تسليم: " + submission.fileName + " • " +
                        when (submission.status.uppercase()) {
                            "REVIEWED" -> "تم التصحيح"
                            "RETURNED" -> "مطلوب إعادة المراجعة"
                            else -> "بانتظار التصحيح"
                        },
                    12f, bodyColor, false, 3,
                )
                if (submission.score != null && submission.maxScore != null) {
                    addLine("الدرجة: " + submission.score + " من " + submission.maxScore, 12f, bodyColor)
                }
                if (!submission.feedback.isNullOrBlank()) addLine("ملاحظة المدرس: " + submission.feedback, 12f, mutedColor)
            }

            addSection("الاختبارات والنتائج")
            if (exams.isEmpty()) addLine("لا توجد اختبارات مسجلة.", 13f, mutedColor)
            exams.take(15).forEach { exam ->
                val grade = if (exam.score != null && exam.maxScore != null) {
                    exam.score.toString() + " من " + exam.maxScore
                } else exam.status.labelAr
                addLine(exam.title + " • " + exam.subjectName + " • " + grade, 13f, bodyColor)
                addLine("المدرس: " + exam.teacherName + " • التاريخ: " + MadarDateTimeFormatter.formatDate(exam.dateLabel), 11f, mutedColor, false, 6)
            }

            addSection("الحضور والغياب")
            if (attendance.isEmpty()) addLine("لا توجد سجلات حضور متاحة.", 13f, mutedColor)
            attendance.take(20).forEach { record ->
                addLine(MadarDateTimeFormatter.formatDate(record.dateLabel) + " • " + record.subjectName + " • " + record.status.labelAr, 12f, bodyColor)
            }

            addSection("تقارير المدرسين")
            if (reports.isEmpty()) addLine("لم ينشر المدرسون تقارير دراسية حتى الآن.", 13f, mutedColor)
            reports.take(10).forEach { report ->
                addLine(report.teacherName + " • " + report.subjectName + " • " + report.periodLabel, 13f, bodyColor, true, 3)
                addLine(report.summaryText, 12f, mutedColor, false, 8)
            }

            addLine("هذا التقرير مُنشأ من البيانات المتاحة في حساب الطالب وقت التصدير.", 10f, mutedColor, false, 4)
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedColor
                textSize = 10f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("Madar Family", 297.5f, 820f, footerPaint)
            document.finishPage(page)
            return ByteArrayOutputStream().use { output ->
                document.writeTo(output)
                output.toByteArray()
            }
        } finally {
            document.close()
        }
    }

    private fun drawTextBlock(
        canvas: android.graphics.Canvas,
        text: String,
        x: Int,
        y: Int,
        width: Int,
        textSize: Float,
        color: Int,
        bold: Boolean,
    ) {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.textSize = textSize
            this.color = color
            typeface = if (bold) Typeface.create("sans-serif", Typeface.BOLD)
            else Typeface.create("sans-serif", Typeface.NORMAL)
        }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x.toFloat(), y.toFloat())
        layout.draw(canvas)
        canvas.restore()
    }
}
