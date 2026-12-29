package com.example.presentation.screens.student

import com.example.domain.model.PaymentReceipt

data class StudentPaymentTeacherGroup(
    val teacherId: String,
    val teacherName: String,
    val subjectName: String,
    val receipts: List<PaymentReceipt>,
) {
    val totalPaid: Double
        get() = receipts.sumOf { it.amount }
}

data class StudentPaymentMonthGroup(
    val year: Int,
    val month: Int,
    val teacherGroups: List<StudentPaymentTeacherGroup>,
) {
    val totalPaid: Double
        get() = teacherGroups.sumOf { it.totalPaid }

    val transactionCount: Int
        get() = teacherGroups.sumOf { it.receipts.size }
}

object StudentPaymentHistoryGrouper {
    fun group(receipts: List<PaymentReceipt>): List<StudentPaymentMonthGroup> =
        receipts
            .groupBy { it.paymentYear to it.paymentMonth }
            .entries
            .sortedWith(
                compareByDescending<Map.Entry<Pair<Int, Int>, List<PaymentReceipt>>> { it.key.first }
                    .thenByDescending { it.key.second },
            )
            .map { (period, monthReceipts) ->
                val teacherGroups = monthReceipts
                    .groupBy { Triple(it.teacherId, it.teacherName, it.subjectName) }
                    .values
                    .map { teacherReceipts ->
                        val orderedReceipts = teacherReceipts.sortedWith(
                            compareByDescending<PaymentReceipt> { it.paidAt }
                                .thenByDescending { it.transactionId },
                        )
                        val first = orderedReceipts.first()
                        StudentPaymentTeacherGroup(
                            teacherId = first.teacherId,
                            teacherName = first.teacherName,
                            subjectName = first.subjectName,
                            receipts = orderedReceipts,
                        )
                    }
                    .sortedByDescending { group -> group.receipts.firstOrNull()?.paidAt.orEmpty() }

                StudentPaymentMonthGroup(
                    year = period.first,
                    month = period.second,
                    teacherGroups = teacherGroups,
                )
            }
}
