package com.example.data.repository

import com.example.core.util.MadarDateTimeFormatter
import com.example.data.OfflineSnapshotResult
import com.example.domain.model.ScreenUiState

internal fun <Source, Target> OfflineSnapshotResult<Source>.toOfflineAwareSuccess(
    data: Target,
    sectionName: String,
): ScreenUiState.Success<Target> {
    val notice = if (servedFromCache) {
        val formatted = MadarDateTimeFormatter.formatEpochDateTime(fetchedAtMillis)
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
