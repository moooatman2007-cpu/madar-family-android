package com.example.core.util

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.domain.model.PaymentReceipt
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale

object PaymentReceiptPdfExporter {
    fun share(context: Context, receipt: PaymentReceipt) {
        runCatching {
            val file = File(receiptCacheDirectory(context), fileName(receipt))
            file.writeBytes(renderPdf(receipt))
            val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newUri(context.contentResolver, "إيصال مدار", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(sendIntent, "مشاركة إيصال الدفع"))
        }.onFailure {
            Toast.makeText(context, "تعذر تجهيز ملف الإيصال للمشاركة.", Toast.LENGTH_LONG).show()
        }
    }

    fun saveToDownloads(context: Context, receipt: PaymentReceipt) {
        runCatching {
            val bytes = renderPdf(receipt)
            val name = fileName(receipt)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Madar")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error("تعذر إنشاء ملف الإيصال.")
                try {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        ?: error("تعذر كتابة ملف الإيصال.")
                    val ready = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                    context.contentResolver.update(uri, ready, null, null)
                    Toast.makeText(context, "تم حفظ الإيصال في التنزيلات / Madar.", Toast.LENGTH_LONG).show()
                } catch (error: Throwable) {
                    context.contentResolver.delete(uri, null, null)
                    throw error
                }
            } else {
                val folder = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir, "Madar").apply { mkdirs() }
                File(folder, name).writeBytes(bytes)
                Toast.makeText(context, "تم حفظ الإيصال داخل ملفات التطبيق / Downloads / Madar.", Toast.LENGTH_LONG).show()
            }
        }.onFailure {
            Toast.makeText(context, "تعذر حفظ ملف الإيصال.", Toast.LENGTH_LONG).show()
        }
    }

    private fun renderPdf(receipt: PaymentReceipt): ByteArray {
        val document = PdfDocument()
        try {
            val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
            val canvas = page.canvas
            canvas.drawColor(android.graphics.Color.WHITE)
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(17, 59, 50) }
            canvas.drawRect(0f, 0f, 595f, 150f, headerPaint)
            drawRtl(canvas, "مدار للأسرة", 40, 30, 515, 25f, android.graphics.Color.WHITE, true)
            drawRtl(canvas, "إيصال سداد", 40, 75, 515, 32f, android.graphics.Color.WHITE, true)
            drawRtl(canvas, "رقم الإيصال: " + receipt.receiptNumber, 40, 116, 515, 18f, android.graphics.Color.WHITE, false)
            var y = 190
            val rows = listOf(
                "الطالب: " + receipt.studentName,
                "المدرس: " + receipt.teacherName,
                "المادة: " + receipt.subjectName,
                "الفترة: شهر " + receipt.paymentMonth.toString().padStart(2, '0') + "/" + receipt.paymentYear,
                "المبلغ المسدد: " + formatAmount(receipt.amount) + " جنيه مصري",
                "طريقة الدفع: " + paymentMethodLabel(receipt.paymentMethod),
                "تاريخ السداد: " + receipt.paidAt,
                "رقم العملية: " + receipt.transactionId,
            )
            rows.forEach { line ->
                y += drawRtl(canvas, line, 40, y, 515, 19f, android.graphics.Color.rgb(35, 45, 40), false) + 15
                val divider = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(230, 230, 225); strokeWidth = 1f }
                canvas.drawLine(40f, y.toFloat(), 555f, y.toFloat(), divider)
            }
            if (!receipt.note.isNullOrBlank()) {
                y += 12
                drawRtl(canvas, "ملاحظة: " + receipt.note, 40, y, 515, 16f, android.graphics.Color.DKGRAY, false)
            }
            val footer = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.GRAY
                textSize = 12f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("إيصال مولّد من مدار للأسرة — احتفظ به للرجوع إليه.", 297.5f, 800f, footer)
            document.finishPage(page)
            return ByteArrayOutputStream().use { output ->
                document.writeTo(output)
                output.toByteArray()
            }
        } finally {
            document.close()
        }
    }

    private fun drawRtl(canvas: android.graphics.Canvas, text: String, x: Int, y: Int, width: Int, textSize: Float, color: Int, bold: Boolean): Int {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.textSize = textSize
            this.color = color
            typeface = if (bold) Typeface.create("sans-serif", Typeface.BOLD) else Typeface.create("sans-serif", Typeface.NORMAL)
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
        return layout.height
    }

    private fun receiptCacheDirectory(context: Context): File = File(context.cacheDir, "receipt_exports").apply { mkdirs() }
    private fun fileName(receipt: PaymentReceipt): String {
        val suffix = receipt.transactionId.filter(Char::isLetterOrDigit).takeLast(10).ifBlank { "receipt" }
        return "Madar-" + suffix + ".pdf"
    }
    private fun formatAmount(amount: Double): String =
        if (amount % 1.0 == 0.0) amount.toLong().toString() else String.format(Locale.US, "%.2f", amount)
    private fun paymentMethodLabel(value: String): String = when (value.lowercase()) {
        "cash" -> "نقدًا"
        "bank_transfer" -> "تحويل بنكي"
        "mobile_wallet" -> "محفظة إلكترونية"
        else -> "أخرى"
    }
}
