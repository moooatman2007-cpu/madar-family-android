package com.example.presentation.screens.notifications

import com.example.core.util.MadarDateTimeFormatter
import java.util.TimeZone

internal data class NotificationTimestampPresentation(
    val date: String,
    val time: String,
)

/**
 * Splits the app's canonical Arabic notification label without duplicating date parsing.
 * Relative/unknown labels remain on the caller's existing fallback path.
 */
internal fun formatNotificationTimestampPresentation(
    raw: String?,
    nowMillis: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault(),
): NotificationTimestampPresentation? {
    val formatted = MadarDateTimeFormatter.formatNotificationTimestamp(raw, nowMillis, timeZone)
    val separator = formatted.lastIndexOf(" • ")
    if (separator <= 0 || separator + 3 >= formatted.length) return null

    val date = formatted.substring(0, separator).trim()
    val time = formatted.substring(separator + 3).trim()
    val validDate = date == "اليوم" || date == "أمس" ||
        date.matches(Regex("""\d{1,2} [\p{L}]+(?: \d{4})?"""))
    val validTime = time.matches(Regex("""\d{1,2}:\d{2} [صم]"""))
    if (!validDate || !validTime) return null

    return NotificationTimestampPresentation(date = date, time = time)
}
