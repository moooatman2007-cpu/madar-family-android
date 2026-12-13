package com.example.data.repository

import com.example.data.OfflineSnapshotResult
import com.example.domain.model.ScreenUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun <Source, Target> OfflineSnapshotResult<Source>.toOfflineAwareSuccess(
    data: Target,
    sectionName: String,
): ScreenUiState.Success<Target> {
    val notice = if (servedFromCache) {
        val formatted = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale("ar", "EG"))
            .format(Date(fetchedAtMillis))
        "تعرض $sectionName آخر نسخة محفوظة بأمان من $formatted؛ ستتحدث تلقائيًا عند عودة الاتصال."
    } else {
        null
    }
    return ScreenUiState.Success(
        data = data,
        isPartial = servedFromCache,
        partialNotice = notice,
    )
}
