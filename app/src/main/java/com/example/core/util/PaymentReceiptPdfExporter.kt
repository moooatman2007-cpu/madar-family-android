package com.example.core.util

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import com.example.R
import com.example.domain.model.PaymentReceipt
import java.io.ByteArrayOutputStream
import java.io.File

data class PdfExportResult(
    val fileName: String,
    val displayLocation: String,
    val uri: Uri? = null,
    val reusedExisting: Boolean = false,
)

sealed class PdfOpenResult {
    data object Opened : PdfOpenResult()
    data class NoViewer(val fileName: String, val uri: Uri) : PdfOpenResult()
    data class Failed(val message: String) : PdfOpenResult()
}

/**
 * Generates, opens, saves, and shares official MADAR FAMILY payment receipt PDFs.
 *
 * Security & policy rules:
 * - Always exposes cached files through [FileProvider] with `content://` URIs and
 *   `FLAG_GRANT_READ_URI_PERMISSION`. Never exposes raw `file://` URIs.
 * - Uses MediaStore Downloads on Android 10+ (API 29+) with zero storage permissions.
 * - Deduplicates repeated downloads for the same receipt transaction ID.
 * - Never fabricates missing amounts, receipt numbers, or transaction IDs.
 */
object PaymentReceiptPdfExporter {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_H = 38f
    private const val DOWNLOAD_SUBFOLDER = "Madar"

    fun open(
        context: Context,
        receipt: PaymentReceipt,
        pdfContext: ReceiptPdfContext? = null,
    ): PdfOpenResult {
        return try {
            val file = writeReceiptToCache(context, receipt, pdfContext)
            val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                clipData = ClipData.newUri(context.contentResolver, "إيصال مدار", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            val resolved = viewIntent.resolveActivity(context.packageManager)
            if (resolved == null) {
                return PdfOpenResult.NoViewer(fileName = file.name, uri = uri)
            }
            try {
                context.startActivity(viewIntent)
                PdfOpenResult.Opened
            } catch (_: ActivityNotFoundException) {
                PdfOpenResult.NoViewer(fileName = file.name, uri = uri)
            }
        } catch (error: Throwable) {
            val message = "تعذر فتح ملف الإيصال PDF."
            android.util.Log.w("MadarReceiptPdf", "open() failed: ${error::class.java.simpleName}: ${error.message}")
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            PdfOpenResult.Failed(message)
        }
    }

    fun share(
        context: Context,
        receipt: PaymentReceipt,
        pdfContext: ReceiptPdfContext? = null,
    ): Result<PdfExportResult> {
        return runCatching {
            val file = writeReceiptToCache(context, receipt, pdfContext)
            val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "إيصال سداد مدار - ${receipt.receiptNumber}")
                clipData = ClipData.newUri(context.contentResolver, "إيصال مدار", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "مشاركة إيصال الدفع").apply {
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(chooser)
            PdfExportResult(
                fileName = file.name,
                displayLocation = "cache/$CACHE_FOLDER_NAME",
                uri = uri,
            )
        }.onFailure {
            Toast.makeText(context, "تعذر تجهيز ملف الإيصال للمشاركة.", Toast.LENGTH_LONG).show()
        }
    }

    fun saveToDownloads(
        context: Context,
        receipt: PaymentReceipt,
        pdfContext: ReceiptPdfContext? = null,
    ): Result<PdfExportResult> {
        return runCatching {
            val bytes = renderPdfBytes(context, receipt, pdfContext)
            val name = fileName(receipt)
            val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveViaMediaStore(context, name, bytes)
            } else {
                saveLegacyAppDownloads(context, name, bytes)
            }
            val msg = if (result.reusedExisting) {
                "الإيصال محفوظ مسبقًا باسم ${result.fileName} في ${result.displayLocation}."
            } else {
                "تم حفظ الإيصال ${result.fileName} في ${result.displayLocation}."
            }
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            result
        }.onFailure {
            Toast.makeText(context, "تعذر حفظ ملف الإيصال.", Toast.LENGTH_LONG).show()
        }
    }

    fun writeReceiptToCache(
        context: Context,
        receipt: PaymentReceipt,
        pdfContext: ReceiptPdfContext? = null,
    ): File {
        val file = File(receiptCacheDirectory(context), fileName(receipt))
        file.writeBytes(renderPdfBytes(context, receipt, pdfContext))
        return file
    }

    fun fileName(receipt: PaymentReceipt): String {
        val receiptPart = receipt.receiptNumber.filter(Char::isLetterOrDigit).take(16)
        val txPart = receipt.transactionId.filter(Char::isLetterOrDigit).takeLast(10)
        val suffix = when {
            receiptPart.isNotBlank() && txPart.isNotBlank() -> "${receiptPart}_$txPart"
            txPart.isNotBlank() -> txPart
            receiptPart.isNotBlank() -> receiptPart
            else -> "receipt"
        }
        return "Madar-$suffix.pdf"
    }

    internal var testPdfBytesOverride: ((PaymentReceipt, ReceiptPdfContext?) -> ByteArray)? = null

    fun renderPdfBytes(
        context: Context?,
        receipt: PaymentReceipt,
        pdfContext: ReceiptPdfContext? = null,
    ): ByteArray {
        testPdfBytesOverride?.let { return it(receipt, pdfContext) }
        val document = PdfDocument()
        try {
            val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
            val canvas = page.canvas

            val navyColor = Color.rgb(12, 45, 85)       // #0C2D55
            val navyLight = Color.rgb(22, 62, 110)
            val goldColor = Color.rgb(230, 189, 105)    // #E6BD69
            val emeraldColor = Color.rgb(20, 83, 60)    // #14533C
            val emeraldBg = Color.rgb(220, 235, 228)    // #DCEBE4
            val creamBg = Color.rgb(247, 244, 236)      // #F7F4EC
            val inkColor = Color.rgb(20, 41, 69)        // #142945
            val mutedColor = Color.rgb(95, 104, 119)    // #5F6877
            val dividerColor = Color.rgb(224, 216, 202)
            val stripeColor = Color.rgb(250, 248, 244)

            canvas.drawColor(Color.WHITE)

            // Header Banner (Navy + Gold accent bar)
            val headerHeight = 166f
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), headerHeight, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = navyColor
            })
            canvas.drawRect(0f, headerHeight - 6f, PAGE_WIDTH.toFloat(), headerHeight, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = goldColor
            })

            // Subtle decorative circle accent in header
            canvas.drawCircle(60f, 20f, 90f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = navyLight
                alpha = 90
            })

            // Brand Logo (if context available)
            val logoBitmap = loadLogoBitmap(context)
            val logoSize = 58f
            val logoX = MARGIN_H
            val logoY = 30f
            if (logoBitmap != null) {
                val frameRect = RectF(logoX - 3f, logoY - 3f, logoX + logoSize + 3f, logoY + logoSize + 3f)
                canvas.drawRoundRect(frameRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = goldColor })
                val dest = RectF(logoX, logoY, logoX + logoSize, logoY + logoSize)
                canvas.drawBitmap(logoBitmap, null, dest, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                logoBitmap.recycle()
            } else {
                val badgeRect = RectF(logoX, logoY, logoX + logoSize, logoY + logoSize)
                canvas.drawRoundRect(badgeRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = goldColor })
                drawCentered(canvas, "M", logoX + logoSize / 2f, logoY + 40f, 30f, navyColor, true)
            }

            // Header Arabic Titles (right-aligned RTL)
            val headerTextWidth = (PAGE_WIDTH - MARGIN_H * 2 - 74f).toInt()
            val headerTextX = (MARGIN_H + 74f).toInt()
            drawRtl(canvas, "مدار للأسرة", headerTextX, 28, headerTextWidth, 16f, goldColor, true)
            drawRtl(canvas, "إيصال سداد", headerTextX, 54, headerTextWidth, 30f, Color.WHITE, true)
            val receiptDisplay = receipt.receiptNumber.ifBlank { "غير متوفر" }
            drawRtl(canvas, "رقم الإيصال: $receiptDisplay", headerTextX, 102, headerTextWidth, 14f, Color.rgb(225, 234, 246), false)

            // Confirmed badge pill in header
            val badgeRect = RectF(MARGIN_H, 106f, MARGIN_H + 148f, 134f)
            canvas.drawRoundRect(badgeRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldBg })
            drawCentered(canvas, "إيصال مؤكد", badgeRect.centerX(), badgeRect.centerY() + 4.5f, 12f, emeraldColor, true)

            // Amount Paid Highlight Card
            val cardTop = 192f
            val cardRect = RectF(MARGIN_H, cardTop, PAGE_WIDTH - MARGIN_H, cardTop + 86f)
            canvas.drawRoundRect(cardRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = creamBg })
            canvas.drawRoundRect(cardRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = goldColor
                style = Paint.Style.STROKE
                strokeWidth = 1.4f
            })
            val contentWidth = (PAGE_WIDTH - MARGIN_H * 2).toInt()
            drawRtl(
                canvas,
                "المبلغ المدفوع في هذه العملية",
                (MARGIN_H + 18f).toInt(),
                (cardTop + 16f).toInt(),
                contentWidth - 36,
                12.5f,
                mutedColor,
                false,
            )
            drawRtl(
                canvas,
                "${PaymentSummaryCalculator.formatAmountValue(receipt.amount)} جنيه مصري",
                (MARGIN_H + 18f).toInt(),
                (cardTop + 40f).toInt(),
                contentWidth - 36,
                25f,
                navyColor,
                true,
            )

            // Structured Details Table (only real, verified fields)
            var y = 304
            val rows = buildList<Pair<String, String>> {
                add("رقم الإيصال" to receiptDisplay)
                add("اسم الطالب" to receipt.studentName.ifBlank { "غير محدد" })
                add("المدرس" to receipt.teacherName.ifBlank { "غير محدد" })
                add("المادة الدراسية" to receipt.subjectName.ifBlank { "مادة دراسية" })
                add("الشهر والسنة" to PaymentSummaryCalculator.formatMonthYearArabic(receipt.paymentMonth, receipt.paymentYear))
                add("المبلغ المدفوع" to "${PaymentSummaryCalculator.formatAmountValue(receipt.amount)} ج.م")
                if (pdfContext?.totalPaidAtRecord != null) {
                    val paidLabel = if (pdfContext.isCumulativeUpToTransaction) {
                        "إجمالي المدفوع حتى العملية"
                    } else {
                        "إجمالي المدفوع للشهر"
                    }
                    add(paidLabel to PaymentSummaryCalculator.formatEgp(pdfContext.totalPaidAtRecord))
                }
                if (pdfContext?.remainingAfterRecord != null) {
                    val remLabel = if (pdfContext.isCumulativeUpToTransaction) {
                        "المتبقي بعد العملية"
                    } else {
                        "المتبقي الحالي للشهر"
                    }
                    add(remLabel to PaymentSummaryCalculator.formatEgp(pdfContext.remainingAfterRecord))
                }
                add("طريقة الدفع" to PaymentSummaryCalculator.paymentMethodLabel(receipt.paymentMethod))
                add("تاريخ ووقت الدفع" to MadarDateTimeFormatter.formatDateTime(receipt.paidAt))
                if (receipt.transactionId.isNotBlank()) {
                    add("رقم المعاملة" to receipt.transactionId)
                }
            }

            val tableTop = y.toFloat()
            val labelColWidth = 175
            val valueColWidth = contentWidth - labelColWidth - 28
            val rowPaintStripe = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = stripeColor }
            val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dividerColor; strokeWidth = 0.9f }

            rows.forEachIndexed { index, (label, value) ->
                val valueHeight = measureRtlHeight(value, valueColWidth, 12.5f, index == 0 || index == 5)
                val labelHeight = measureRtlHeight(label, labelColWidth, 12f, true)
                val rowContentHeight = maxOf(valueHeight, labelHeight, 18)
                val rowHeight = rowContentHeight + 18

                if (index % 2 == 1) {
                    canvas.drawRect(MARGIN_H, y.toFloat(), PAGE_WIDTH - MARGIN_H, (y + rowHeight).toFloat(), rowPaintStripe)
                }

                // Right column: Label
                val labelX = (PAGE_WIDTH - MARGIN_H - 14f - labelColWidth).toInt()
                drawRtl(canvas, label, labelX, y + 9, labelColWidth, 12f, mutedColor, true)

                // Left column: Value
                val valueX = (MARGIN_H + 14f).toInt()
                val valueColor = when (label) {
                    "المتبقي بعد العملية", "المتبقي الحالي للشهر" ->
                        if ((pdfContext?.remainingAfterRecord ?: 0.0) > 0.005) Color.rgb(185, 56, 44) else emeraldColor
                    "إجمالي المدفوع حتى العملية", "إجمالي المدفوع للشهر" -> emeraldColor
                    else -> inkColor
                }
                drawRtl(canvas, value, valueX, y + 9, valueColWidth, 12.5f, valueColor, index == 0 || index == 5)

                y += rowHeight
                canvas.drawLine(MARGIN_H, y.toFloat(), PAGE_WIDTH - MARGIN_H, y.toFloat(), dividerPaint)
            }

            // Outer border around details table
            canvas.drawRoundRect(
                RectF(MARGIN_H, tableTop, PAGE_WIDTH - MARGIN_H, y.toFloat()),
                10f,
                10f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = dividerColor
                    style = Paint.Style.STROKE
                    strokeWidth = 1f
                },
            )

            // Optional Teacher Note
            val cleanNote = receipt.note?.trim().orEmpty()
            if (cleanNote.isNotEmpty()) {
                y += 18
                val noteTextWidth = contentWidth - 28
                val noteTextHeight = measureRtlHeight(cleanNote, noteTextWidth, 12f, false)
                val noteBoxHeight = (noteTextHeight + 44).toFloat()
                if (y + noteBoxHeight < PAGE_HEIGHT - 86) {
                    val noteRect = RectF(MARGIN_H, y.toFloat(), PAGE_WIDTH - MARGIN_H, y + noteBoxHeight)
                    canvas.drawRoundRect(noteRect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = creamBg })
                    canvas.drawRoundRect(noteRect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = dividerColor
                        style = Paint.Style.STROKE
                        strokeWidth = 1f
                    })
                    drawRtl(canvas, "ملاحظة المدرس", (MARGIN_H + 14f).toInt(), y + 10, noteTextWidth, 11.5f, navyColor, true)
                    drawRtl(canvas, cleanNote, (MARGIN_H + 14f).toInt(), y + 30, noteTextWidth, 12f, inkColor, false)
                }
            }

            // Official Footer
            val footerLineY = PAGE_HEIGHT - 66f
            canvas.drawLine(MARGIN_H, footerLineY, PAGE_WIDTH - MARGIN_H, footerLineY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = goldColor
                strokeWidth = 1.2f
            })
            drawCentered(
                canvas,
                "إيصال رسمي مولّد من تطبيق مدار للأسرة بناءً على عملية الدفع المسجلة لدى المدرس",
                PAGE_WIDTH / 2f,
                PAGE_HEIGHT - 44f,
                10.5f,
                mutedColor,
                false,
            )
            drawCentered(
                canvas,
                "MADAR FAMILY • احتفظ بهذا الإيصال للرجوع إليه عند الحاجة",
                PAGE_WIDTH / 2f,
                PAGE_HEIGHT - 27f,
                9.5f,
                navyColor,
                true,
            )

            document.finishPage(page)
            return ByteArrayOutputStream().use { output ->
                document.writeTo(output)
                output.toByteArray()
            }
        } finally {
            document.close()
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun saveViaMediaStore(context: Context, name: String, bytes: ByteArray): PdfExportResult {
        val resolver = context.contentResolver
        val relativePath = Environment.DIRECTORY_DOWNLOADS + "/$DOWNLOAD_SUBFOLDER"
        val existingUri = findExistingDownloadUri(context, name, relativePath)
        if (existingUri != null) {
            return PdfExportResult(
                fileName = name,
                displayLocation = "التنزيلات / $DOWNLOAD_SUBFOLDER",
                uri = existingUri,
                reusedExisting = true,
            )
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("تعذر إنشاء ملف الإيصال.")
        try {
            resolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: error("تعذر كتابة ملف الإيصال.")
            val ready = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(uri, ready, null, null)
            return PdfExportResult(
                fileName = name,
                displayLocation = "التنزيلات / $DOWNLOAD_SUBFOLDER",
                uri = uri,
                reusedExisting = false,
            )
        } catch (error: Throwable) {
            resolver.delete(uri, null, null)
            throw error
        }
    }

    private fun findExistingDownloadUri(context: Context, name: String, relativePath: String): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val projection = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.IS_PENDING)
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND (${MediaStore.MediaColumns.RELATIVE_PATH} = ? OR ${MediaStore.MediaColumns.RELATIVE_PATH} = ?)"
        val selectionArgs = arrayOf(name, relativePath, "$relativePath/")
        return runCatching {
            context.contentResolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                null,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val pendingCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.IS_PENDING)
                while (cursor.moveToNext()) {
                    if (cursor.getInt(pendingCol) == 0) {
                        return@use ContentUris.withAppendedId(
                            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                            cursor.getLong(idCol),
                        )
                    }
                }
                null
            }
        }.getOrNull()
    }

    private fun saveLegacyAppDownloads(context: Context, name: String, bytes: ByteArray): PdfExportResult {
        val folder = File(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
            DOWNLOAD_SUBFOLDER,
        ).apply { mkdirs() }
        val target = File(folder, name)
        val alreadyExists = target.exists() && target.length() > 0L
        if (!alreadyExists) {
            target.writeBytes(bytes)
        }
        return PdfExportResult(
            fileName = name,
            displayLocation = "Downloads/$DOWNLOAD_SUBFOLDER",
            uri = null,
            reusedExisting = alreadyExists,
        )
    }

    private fun loadLogoBitmap(context: Context?): Bitmap? {
        context ?: return null
        return runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_madar_logo)
        }.getOrNull()
    }

    private fun drawCentered(
        canvas: Canvas,
        text: String,
        cx: Float,
        baselineY: Float,
        textSize: Float,
        color: Int,
        bold: Boolean,
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.textSize = textSize
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        canvas.drawText(text, cx, baselineY, paint)
    }

    private fun measureRtlHeight(text: String, width: Int, textSize: Float, bold: Boolean): Int {
        if (width <= 0) return 18
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.textSize = textSize
            typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setIncludePad(false)
            .build()
        return layout.height
    }

    private fun drawRtl(
        canvas: Canvas,
        text: String,
        x: Int,
        y: Int,
        width: Int,
        textSize: Float,
        color: Int,
        bold: Boolean,
    ): Int {
        if (width <= 0) return 0
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.textSize = textSize
            this.color = color
            typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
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

    private const val CACHE_FOLDER_NAME = "receipt_exports"

    private fun receiptCacheDirectory(context: Context): File =
        File(context.cacheDir, CACHE_FOLDER_NAME).apply { mkdirs() }
}
