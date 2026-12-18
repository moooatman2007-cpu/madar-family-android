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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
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
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

private const val STUDENT_QR_BITMAP_SIZE_PX = 600

@Composable
fun StudentBarcodeCard(
    studentName: String,
    teacherName: String,
    subjectName: String,
    studentCode: String,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    val qrBitmap = remember(studentCode) { createStudentQrBitmap(studentCode) }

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
                text = "رمز QR للطالب",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.height(12.dp))
        qrBitmap?.let { bitmap ->
            // Match Madar Android's StudentQrDialog: 240dp white frame with 12dp inner padding.
            Surface(
                color = androidx.compose.ui.graphics.Color.White,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .size(240.dp)
                    .border(
                        1.5.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(16.dp),
                    ),
            ) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "رمز QR $studentName لدى $teacherName",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                        .testTag("student_family_qr_image"),
                )
            }
        } ?: Text(
            text = "لا يتوفر كود حضور لهذا المدرس حاليًا.",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(10.dp))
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
            text = "اعرض الرمز على المعلم نفسه عند تسجيل الحضور؛ لكل معلم رمز مرتبط بملفك لديه.",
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
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    MadarCard(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "إيصال ${receipt.receiptNumber}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = receipt.studentName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "${receipt.amount.toReceiptAmount()} ج.م",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "${receipt.teacherName} • ${receipt.subjectName}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "عن شهر ${receipt.paymentMonth.toString().padStart(2, '0')}/${receipt.paymentYear} • ${receipt.paidAt.take(10)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "طريقة الدفع: ${receipt.paymentMethod.toPaymentMethodLabel()}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!receipt.note.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(receipt.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextButton(onClick = { PaymentReceiptPdfExporter.share(context, receipt) }) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                Text("مشاركة PDF")
            }
            TextButton(onClick = { PaymentReceiptPdfExporter.saveToDownloads(context, receipt) }) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                Text("حفظ PDF")
            }
        }
    }
}

private fun Double.toReceiptAmount(): String =
    if (this % 1.0 == 0.0) toLong().toString() else String.format(java.util.Locale.US, "%.2f", this)

private fun String.toPaymentMethodLabel(): String = when (lowercase()) {
    "cash" -> "نقدًا"
    "bank_transfer" -> "تحويل بنكي"
    "mobile_wallet" -> "محفظة إلكترونية"
    else -> "أخرى"
}

/**
 * Family must use the exact same QR contract as Madar Android's StudentQrDialog:
 * QR_CODE, 600x600, UTF-8, error correction H, and margin 1.
 *
 * The input is the linked teacher's existing students.student_code; never generate or
 * substitute a family UUID or a Family-specific code because the teacher scanner resolves
 * this teacher-scoped student code.
 */
internal fun createStudentQrBitMatrix(content: String): BitMatrix? {
    if (content.isBlank()) return null
    return runCatching {
        MultiFormatWriter().encode(
            content.trim(),
            BarcodeFormat.QR_CODE,
            STUDENT_QR_BITMAP_SIZE_PX,
            STUDENT_QR_BITMAP_SIZE_PX,
            mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H,
                EncodeHintType.MARGIN to 1,
            ),
        )
    }.getOrNull()
}

private fun createStudentQrBitmap(content: String): ImageBitmap? {
    val matrix = createStudentQrBitMatrix(content) ?: return null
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
