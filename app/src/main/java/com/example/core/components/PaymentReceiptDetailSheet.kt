package com.example.core.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.MadarEditorialText
import com.example.core.designsystem.MadarThemeTokens
import com.example.core.util.MadarDateTimeFormatter
import com.example.core.util.PaymentReceiptPdfExporter
import com.example.core.util.PaymentSummaryCalculator
import com.example.core.util.PdfOpenResult
import com.example.core.util.ReceiptPdfContext
import com.example.domain.model.PaymentReceipt

/**
 * Official MADAR FAMILY receipt detail modal bottom sheet.
 *
 * Strictly read-only: viewing, opening, downloading, or sharing a receipt never creates or
 * modifies any payment transaction on the backend.
 *
 * For student accounts, pass [balanceContext] = `null` so family balances or remaining amounts
 * due are never shown to students.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentReceiptDetailSheet(
    receipt: PaymentReceipt,
    balanceContext: ReceiptPdfContext? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val ext = MadarThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var statusNotice by remember(receipt.transactionId) { mutableStateOf<Pair<String, Boolean>?>(null) }
    var noPdfViewerFile by remember(receipt.transactionId) { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.testTag("payment_receipt_detail_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Official Navy & Gold Header Banner
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF0C2D55),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFFE6BD69),
                            modifier = Modifier.size(48.dp),
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_madar_logo),
                                contentDescription = "شعار مدار للأسرة",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .padding(2.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "مدار للأسرة",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFE6BD69),
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "إيصال سداد رسمي",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "رقم الإيصال: ${receipt.receiptNumber}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD9E5F4),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("receipt_detail_close_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "إغلاق الإيصال",
                                tint = Color.White,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .background(Color(0xFFE6BD69)),
                    )
                }
            }

            // Verified Status + Amount Paid Highlight
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, ext.hairlineStrong),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "المبلغ المدفوع",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = PaymentSummaryCalculator.formatEgp(receipt.amount),
                            style = MadarEditorialText.kpiHeroNumber,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = ext.mintContainer,
                        border = BorderStroke(1.dp, ext.mintBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = ext.success,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "مؤكد من الخادم",
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.success,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // Structured Receipt Fields
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.hairline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReceiptDetailRow("الطالب", receipt.studentName)
                    HorizontalDivider(color = ext.hairline)
                    ReceiptDetailRow("المدرس", receipt.teacherName)
                    HorizontalDivider(color = ext.hairline)
                    ReceiptDetailRow("المادة", receipt.subjectName)
                    HorizontalDivider(color = ext.hairline)
                    ReceiptDetailRow(
                        "الشهر والسنة",
                        PaymentSummaryCalculator.formatMonthYearArabic(receipt.paymentMonth, receipt.paymentYear),
                    )
                    HorizontalDivider(color = ext.hairline)
                    ReceiptDetailRow(
                        "طريقة الدفع",
                        PaymentSummaryCalculator.paymentMethodLabel(receipt.paymentMethod),
                    )
                    HorizontalDivider(color = ext.hairline)
                    ReceiptDetailRow(
                        "تاريخ ووقت الدفع",
                        MadarDateTimeFormatter.formatDateTime(receipt.paidAt),
                    )
                    if (balanceContext?.totalPaidAtRecord != null) {
                        HorizontalDivider(color = ext.hairline)
                        val label = if (balanceContext.isCumulativeUpToTransaction) {
                            "إجمالي المدفوع حتى العملية"
                        } else {
                            "إجمالي المدفوع للشهر"
                        }
                        ReceiptDetailRow(
                            label = label,
                            value = PaymentSummaryCalculator.formatEgp(balanceContext.totalPaidAtRecord),
                            valueColor = ext.success,
                        )
                    }
                    if (balanceContext?.remainingAfterRecord != null) {
                        HorizontalDivider(color = ext.hairline)
                        val rem = balanceContext.remainingAfterRecord
                        val label = if (balanceContext.isCumulativeUpToTransaction) {
                            "المتبقي بعد العملية"
                        } else {
                            "المتبقي الحالي للشهر"
                        }
                        ReceiptDetailRow(
                            label = label,
                            value = PaymentSummaryCalculator.formatEgp(rem),
                            valueColor = if (rem > 0.005) MaterialTheme.colorScheme.error else ext.success,
                        )
                    }
                    if (receipt.transactionId.isNotBlank()) {
                        HorizontalDivider(color = ext.hairline)
                        ReceiptDetailRow("رقم المعاملة", receipt.transactionId)
                    }
                }
            }

            if (!receipt.note.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, ext.hairline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "ملاحظة المدرس",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = receipt.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            if (noPdfViewerFile != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ext.goldBadgeBg,
                    border = BorderStroke(1.dp, ext.amberBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("receipt_no_pdf_viewer_banner"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "لا يوجد تطبيق مثبّت لفتح ملفات PDF",
                            style = MaterialTheme.typography.titleSmall,
                            color = ext.onGoldBadgeBg,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "تم تجهيز الملف ($noPdfViewerFile). يمكنك تحميله في التنزيلات / Madar أو مشاركته مع أي تطبيق متاح.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.onGoldBadgeBg,
                        )
                    }
                }
            } else {
                statusNotice?.let { (message, isError) ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isError) ext.coralContainer else ext.mintContainer,
                        border = BorderStroke(1.dp, if (isError) ext.coralBorder else ext.mintBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isError) ext.error else ext.success,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }
            }

            // Three Required Actions: Open, Download, Share
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        when (val result = PaymentReceiptPdfExporter.open(context, receipt, balanceContext)) {
                            PdfOpenResult.Opened -> {
                                noPdfViewerFile = null
                                statusNotice = "جارٍ فتح ملف الإيصال PDF..." to false
                            }
                            is PdfOpenResult.NoViewer -> {
                                statusNotice = null
                                noPdfViewerFile = result.fileName
                            }
                            is PdfOpenResult.Failed -> {
                                noPdfViewerFile = null
                                statusNotice = result.message to true
                            }
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("receipt_open_pdf_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "فتح الإيصال PDF",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            PaymentReceiptPdfExporter.saveToDownloads(context, receipt, balanceContext)
                                .onSuccess { exported ->
                                    noPdfViewerFile = null
                                    val prefix = if (exported.reusedExisting) {
                                        "الإيصال محفوظ مسبقًا:"
                                    } else {
                                        "تم حفظ الإيصال:"
                                    }
                                    statusNotice = "$prefix ${exported.fileName} (${exported.displayLocation})" to false
                                }
                                .onFailure {
                                    statusNotice = "تعذر حفظ ملف الإيصال PDF." to true
                                }
                        },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("receipt_download_pdf_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "تحميل الإيصال PDF",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            PaymentReceiptPdfExporter.share(context, receipt, balanceContext)
                                .onSuccess {
                                    statusNotice = "جارٍ تجهيز مشاركة الإيصال..." to false
                                }
                                .onFailure {
                                    statusNotice = "تعذر تجهيز ملف الإيصال للمشاركة." to true
                                }
                        },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, ext.hairlineStrong),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("receipt_share_pdf_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "مشاركة الإيصال",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PictureAsPdf,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "مستند PDF رسمي مرتبط بمعاملة الدفع المسجلة فقط",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ReceiptDetailRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 12.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = valueColor,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}
