package com.example.core.components

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.PaymentReceipt
import com.example.core.util.PaymentReceiptPdfExporter
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix

private const val STUDENT_CODE128_WIDTH_PX = 500
private const val STUDENT_CODE128_HEIGHT_PX = 180

@Composable
fun StudentBarcodeCard(
    studentName: String,
    teacherName: String,
    subjectName: String,
    studentCode: String,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    val barcodeBitmap = remember(studentCode) { createStudentCode128Bitmap(studentCode) }

    MadarCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = teacherName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subjectName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "باركود الحضور",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.height(12.dp))
        barcodeBitmap?.let { bitmap ->
            // Match Madar Teacher's student list: Code 128, 500x180, white 85dp card.
            Surface(
                color = androidx.compose.ui.graphics.Color.White,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(85.dp)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(8.dp),
                    )
                    .padding(8.dp),
            ) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "باركود الحضور $studentCode للطالب $studentName لدى $teacherName",
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("student_family_barcode_image"),
                )
            }
        } ?: Text(
            text = "لا يتوفر كود حضور لهذا المدرس حاليًا.",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = studentName,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(2.dp))
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
        ) {
            Text(
                text = "كود الطالب: $studentCode",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "اعرض هذا الباركود على المدرس نفسه لتسجيل حضورك؛ لكل مدرس باركود مرتبط بملفك لديه.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        TextButton(onClick = { clipboard.setText(AnnotatedString(studentCode)) }) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = null)
            Text("نسخ كود الطالب")
        }
    }
}

@Composable
fun PaymentReceiptCard(
    receipt: PaymentReceipt,
    onClick: (() -> Unit)? = null,
    pdfContext: com.example.core.util.ReceiptPdfContext? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val ext = com.example.core.designsystem.MadarThemeTokens.colors
    MadarCard(
        onClick = onClick,
        modifier = modifier.testTag("payment_receipt_card_${receipt.transactionId}"),
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.coralContainer,
                ) {
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier.size(40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = "إيصال PDF",
                            tint = ext.error,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "إيصال ${receipt.receiptNumber}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = receipt.studentName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.size(8.dp))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = com.example.core.util.PaymentSummaryCalculator.formatEgp(receipt.amount),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.ExtraBold,
                )
                MadarBadge(
                    text = "إيصال مؤكد",
                    tone = MadarBadgeTone.POSITIVE,
                    showDot = true,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "${receipt.subjectName} • ${receipt.teacherName}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "${com.example.core.util.PaymentSummaryCalculator.formatMonthYearArabic(receipt.paymentMonth, receipt.paymentYear)} • ${com.example.core.util.PaymentSummaryCalculator.paymentMethodLabel(receipt.paymentMethod)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "تاريخ الدفع: ${com.example.core.util.MadarDateTimeFormatter.formatDateTime(receipt.paidAt)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!receipt.note.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = receipt.note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = {
                    val result = PaymentReceiptPdfExporter.open(context, receipt, pdfContext)
                    if (result is com.example.core.util.PdfOpenResult.NoViewer) {
                        onClick?.invoke()
                            ?: PaymentReceiptPdfExporter.share(context, receipt, pdfContext)
                    }
                },
                modifier = Modifier.testTag("receipt_card_open_${receipt.transactionId}"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("فتح PDF")
            }
            TextButton(
                onClick = { PaymentReceiptPdfExporter.saveToDownloads(context, receipt, pdfContext) },
                modifier = Modifier.testTag("receipt_card_download_${receipt.transactionId}"),
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("تحميل")
            }
            TextButton(
                onClick = { PaymentReceiptPdfExporter.share(context, receipt, pdfContext) },
                modifier = Modifier.testTag("receipt_card_share_${receipt.transactionId}"),
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("مشاركة")
            }
        }
    }
}


/**
 * Use the same attendance barcode contract as Madar Teacher's student list:
 * Code 128, 500x180 pixels, generated from the linked teacher's exact student_code.
 * Never generate a Family UUID or a separate Family-specific code: the attendance
 * scanner resolves this teacher-scoped student code and accepts Code 128.
 */
internal fun createStudentCode128BitMatrix(content: String): BitMatrix? {
    if (content.isBlank()) return null
    return runCatching {
        MultiFormatWriter().encode(
            content.trim(),
            BarcodeFormat.CODE_128,
            STUDENT_CODE128_WIDTH_PX,
            STUDENT_CODE128_HEIGHT_PX,
        )
    }.getOrNull()
}

private fun createStudentCode128Bitmap(content: String): ImageBitmap? {
    val matrix = createStudentCode128BitMatrix(content) ?: return null
    return runCatching {
        val pixels = IntArray(matrix.width * matrix.height)
        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                pixels[y * matrix.width + x] = if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE
            }
        }
        Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
            .apply { setPixels(pixels, 0, matrix.width, 0, 0, matrix.width, matrix.height) }
            .asImageBitmap()
    }.getOrNull()
}
