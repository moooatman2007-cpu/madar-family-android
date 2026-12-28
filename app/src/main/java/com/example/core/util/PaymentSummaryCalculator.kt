package com.example.core.util

import com.example.domain.model.ChildStudent
import com.example.domain.model.PaymentReceipt
import com.example.domain.model.PaymentRecord
import com.example.domain.model.PaymentStatus
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class PaymentTotals(
    val totalPaid: Double,
    val totalRemaining: Double,
    val totalDue: Double,
)

data class ReceiptPdfContext(
    val totalPaidAtRecord: Double? = null,
    val remainingAfterRecord: Double? = null,
    val isCumulativeUpToTransaction: Boolean = false,
)

data class HomePaymentSummary(
    val totalPaid: Double,
    val totalRemaining: Double,
    val totalDue: Double,
    val latestPaymentLabel: String?,
    val latestReceipt: PaymentReceipt?,
    val currentMonthStatus: PaymentStatus?,
    val receiptsCount: Int,
)

/**
 * Pure, testable financial display calculations for MADAR Family.
 *
 * Security & accuracy invariants:
 * - Never fabricates amounts, receipt numbers, or PAID status.
 * - Strictly isolates children by `canViewPayments` and teachers by `(studentId, teacherId)`.
 * - Treats legacy `is_paid` records without rows in `lesson_payment_transactions` as valid
 *   paid balances whose digital receipt is unavailable (never creates a synthetic receipt).
 */
object PaymentSummaryCalculator {

    private const val EPSILON = 0.0001
    private val yearMonthPattern = Regex("""^(\d{4})[-/](\d{1,2})""")
    private val arabicMonthTitlePattern = Regex("""شهر\s+(\d{1,2})\s*/\s*(\d{4})""")

    fun formatEgp(amount: Double): String {
        val safe = if (amount.isFinite()) amount else 0.0
        val rounded = kotlin.math.abs(safe)
        val formatted = if (kotlin.math.abs(rounded - rounded.toLong()) < 0.005) {
            rounded.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", rounded)
        }
        return if (safe < -0.005) "-$formatted ج.م" else "$formatted ج.م"
    }

    fun formatAmountValue(amount: Double): String {
        val safe = if (amount.isFinite()) amount else 0.0
        return if (kotlin.math.abs(safe - safe.toLong()) < 0.005) {
            safe.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", safe)
        }
    }

    fun formatMonthYearArabic(month: Int, year: Int): String {
        val monthName = MadarDateTimeFormatter.monthName(month)
        return if (monthName != null && year > 0) {
            "$monthName $year"
        } else if (year > 0 && month > 0) {
            "شهر ${month.toString().padStart(2, '0')}/$year"
        } else {
            "غير محدد"
        }
    }

    fun formatRecordPeriodLabel(record: PaymentRecord): String {
        val parsed = extractYearMonth(record)
        return if (parsed != null) {
            formatMonthYearArabic(month = parsed.second, year = parsed.first)
        } else {
            record.title
        }
    }

    fun paymentMethodLabel(rawMethod: String?): String = when (rawMethod?.trim()?.lowercase(Locale.US)) {
        "cash" -> "نقدًا"
        "bank_transfer", "bank", "transfer" -> "تحويل بنكي"
        "mobile_wallet", "wallet", "vodafone_cash", "instapay" -> "محفظة إلكترونية"
        "card", "credit_card", "debit_card" -> "بطاقة بنكية"
        else -> "أخرى"
    }

    /**
     * Never exposes PAID unless backend explicitly confirmed full settlement of a positive due amount.
     */
    fun resolveDisplayStatus(record: PaymentRecord): PaymentStatus {
        val due = record.amountSar.coerceAtLeast(0.0)
        val remaining = record.remainingAmountSar.coerceAtLeast(0.0)
        return when {
            !record.isBackendConfirmed && record.status == PaymentStatus.PAID ->
                PaymentStatus.PENDING_CONFIRMATION
            record.status == PaymentStatus.PENDING_CONFIRMATION ->
                PaymentStatus.PENDING_CONFIRMATION
            record.status == PaymentStatus.PAID && record.isBackendConfirmed && due > 0.0 && remaining <= EPSILON ->
                PaymentStatus.PAID
            record.status == PaymentStatus.PAID && record.isBackendConfirmed && remaining > EPSILON ->
                if (record.paidAmountSar > EPSILON) PaymentStatus.PARTIAL else PaymentStatus.DUE
            record.status == PaymentStatus.PAID && due <= 0.0 ->
                PaymentStatus.PENDING_CONFIRMATION
            record.paidAmountSar > EPSILON && remaining > EPSILON ->
                PaymentStatus.PARTIAL
            record.status == PaymentStatus.OVERDUE ->
                PaymentStatus.OVERDUE
            record.status == PaymentStatus.PARTIAL ->
                if (remaining <= EPSILON && due > 0.0 && record.isBackendConfirmed) PaymentStatus.PAID else PaymentStatus.PARTIAL
            else ->
                PaymentStatus.DUE
        }
    }

    fun displayStatusLabel(status: PaymentStatus): String = when (status) {
        PaymentStatus.PAID -> "مدفوع بالكامل"
        PaymentStatus.PARTIAL -> "مدفوع جزئيًا"
        PaymentStatus.DUE -> "مستحق"
        PaymentStatus.OVERDUE -> "متأخر"
        PaymentStatus.PENDING_CONFIRMATION -> "بانتظار تأكيد الخادم"
    }

    fun computeTotals(records: List<PaymentRecord>): PaymentTotals {
        var totalPaid = 0.0
        var totalRemaining = 0.0
        var totalDue = 0.0
        records.forEach { record ->
            val due = record.amountSar.coerceAtLeast(0.0)
            val paid = record.paidAmountSar.coerceIn(0.0, due)
            val remaining = record.remainingAmountSar.coerceAtLeast(0.0)
            totalDue += due
            totalPaid += paid
            totalRemaining += remaining
        }
        return PaymentTotals(
            totalPaid = totalPaid,
            totalRemaining = totalRemaining,
            totalDue = totalDue,
        )
    }

    fun extractYearMonth(record: PaymentRecord): Pair<Int, Int>? {
        yearMonthPattern.find(record.dueDateLabel.trim())?.let { match ->
            val year = match.groupValues[1].toIntOrNull()
            val month = match.groupValues[2].toIntOrNull()
            if (year != null && month != null && month in 1..12) {
                return year to month
            }
        }
        arabicMonthTitlePattern.find(record.title)?.let { match ->
            val month = match.groupValues[1].toIntOrNull()
            val year = match.groupValues[2].toIntOrNull()
            if (year != null && month != null && month in 1..12) {
                return year to month
            }
        }
        return null
    }

    fun hasMatchingDigitalReceipt(record: PaymentRecord, receipts: List<PaymentReceipt>): Boolean {
        val period = extractYearMonth(record) ?: return false
        return receipts.any { receipt ->
            receipt.studentId == record.studentId &&
                receipt.teacherId == record.teacherId &&
                receipt.paymentYear == period.first &&
                receipt.paymentMonth == period.second
        }
    }

    fun isLegacyPaidWithoutDigitalReceipt(
        record: PaymentRecord,
        receipts: List<PaymentReceipt>,
    ): Boolean {
        val displayStatus = resolveDisplayStatus(record)
        return displayStatus == PaymentStatus.PAID &&
            record.paidAmountSar > EPSILON &&
            !hasMatchingDigitalReceipt(record, receipts)
    }

    fun findMatchingRecord(
        receipt: PaymentReceipt,
        records: List<PaymentRecord>,
    ): PaymentRecord? = records.firstOrNull { record ->
        val period = extractYearMonth(record)
        record.studentId == receipt.studentId &&
            record.teacherId == receipt.teacherId &&
            period != null &&
            period.first == receipt.paymentYear &&
            period.second == receipt.paymentMonth
    }

    /**
     * Computes conservative, server-backed balance context for a receipt detail view or PDF.
     *
     * Returns `null` when no matching backend-confirmed [PaymentRecord] is available (for example,
     * student accounts which must never see family balances or amounts due).
     * When multiple receipts exist for the same month and their sum matches the server's
     * `paidAmountSar`, computes the exact cumulative paid/remaining right after this transaction.
     * Otherwise returns the verified current balance totals for the record without guessing.
     */
    fun computeReceiptBalanceContext(
        receipt: PaymentReceipt,
        allReceipts: List<PaymentReceipt>,
        records: List<PaymentRecord>,
    ): ReceiptPdfContext? {
        val matching = findMatchingRecord(receipt, records) ?: return null
        if (!matching.isBackendConfirmed) return null
        val due = matching.amountSar.coerceAtLeast(0.0)
        val serverPaid = matching.paidAmountSar.coerceIn(0.0, due)
        val serverRemaining = matching.remainingAmountSar.coerceAtLeast(0.0)

        val monthReceipts = allReceipts
            .filter {
                it.studentId == receipt.studentId &&
                    it.teacherId == receipt.teacherId &&
                    it.paymentYear == receipt.paymentYear &&
                    it.paymentMonth == receipt.paymentMonth
            }
            .sortedWith(
                compareBy<PaymentReceipt>(
                    { MadarDateTimeFormatter.parseInstantEpochMillis(it.paidAt) ?: Long.MAX_VALUE },
                    { it.transactionId },
                ),
            )

        val sumReceipts = monthReceipts.sumOf { it.amount.coerceAtLeast(0.0) }
        val txIndex = monthReceipts.indexOfFirst { it.transactionId == receipt.transactionId }
        val totalsMatch = monthReceipts.isNotEmpty() && kotlin.math.abs(sumReceipts - serverPaid) <= 0.01

        return if (totalsMatch && txIndex >= 0) {
            val cumulativePaid = monthReceipts
                .take(txIndex + 1)
                .sumOf { it.amount.coerceAtLeast(0.0) }
                .coerceAtMost(due)
            val remainingAfter = (due - cumulativePaid).coerceAtLeast(0.0)
            ReceiptPdfContext(
                totalPaidAtRecord = cumulativePaid,
                remainingAfterRecord = remainingAfter,
                isCumulativeUpToTransaction = true,
            )
        } else {
            ReceiptPdfContext(
                totalPaidAtRecord = serverPaid,
                remainingAfterRecord = serverRemaining,
                isCumulativeUpToTransaction = false,
            )
        }
    }

    fun resolveCurrentMonthStatus(
        records: List<PaymentRecord>,
        year: Int,
        month: Int,
    ): PaymentStatus? {
        val monthRecords = records.filter { record ->
            val period = extractYearMonth(record)
            period != null && period.first == year && period.second == month
        }
        if (monthRecords.isEmpty()) return null
        val statuses = monthRecords.map(::resolveDisplayStatus)
        return when {
            statuses.any { it == PaymentStatus.OVERDUE } -> PaymentStatus.OVERDUE
            statuses.any { it == PaymentStatus.PENDING_CONFIRMATION } -> PaymentStatus.PENDING_CONFIRMATION
            statuses.any { it == PaymentStatus.PARTIAL } -> PaymentStatus.PARTIAL
            statuses.any { it == PaymentStatus.DUE } -> PaymentStatus.DUE
            statuses.all { it == PaymentStatus.PAID } -> PaymentStatus.PAID
            else -> statuses.first()
        }
    }

    fun currentYearMonth(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Pair<Int, Int> {
        val cal = Calendar.getInstance(timeZone, Locale.US).apply { timeInMillis = nowMillis }
        return cal.get(Calendar.YEAR) to (cal.get(Calendar.MONTH) + 1)
    }

    fun computeHomePaymentSummary(
        child: ChildStudent?,
        allPayments: List<PaymentRecord>,
        allReceipts: List<PaymentReceipt>,
        currentYear: Int = currentYearMonth().first,
        currentMonth: Int = currentYearMonth().second,
    ): HomePaymentSummary? {
        if (child == null || !child.canViewPayments) return null
        val childPayments = allPayments.filter { it.studentId == child.id }
        val childReceipts = allReceipts
            .filter { it.studentId == child.id }
            .sortedByDescending { MadarDateTimeFormatter.parseInstantEpochMillis(it.paidAt) ?: 0L }

        val totals = computeTotals(childPayments)
        val latestReceipt = childReceipts.firstOrNull()
        val latestPaymentDateRaw = latestReceipt?.paidAt
            ?: childPayments
                .filter { !it.paidDateLabel.isNullOrBlank() && it.paidAmountSar > EPSILON }
                .maxByOrNull { MadarDateTimeFormatter.parseInstantEpochMillis(it.paidDateLabel) ?: 0L }
                ?.paidDateLabel

        val latestPaymentLabel = when {
            latestReceipt != null -> "${formatEgp(latestReceipt.amount)} • ${MadarDateTimeFormatter.formatDate(latestReceipt.paidAt)}"
            !latestPaymentDateRaw.isNullOrBlank() -> MadarDateTimeFormatter.formatDate(latestPaymentDateRaw)
            else -> null
        }

        return HomePaymentSummary(
            totalPaid = totals.totalPaid,
            totalRemaining = totals.totalRemaining,
            totalDue = totals.totalDue,
            latestPaymentLabel = latestPaymentLabel,
            latestReceipt = latestReceipt,
            currentMonthStatus = resolveCurrentMonthStatus(childPayments, currentYear, currentMonth),
            receiptsCount = childReceipts.size,
        )
    }
}
