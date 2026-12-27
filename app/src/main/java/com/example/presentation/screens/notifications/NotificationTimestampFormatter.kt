package com.example.presentation.screens.notifications

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal data class NotificationTimestampPresentation(
    val date: String,
    val time: String,
    val parsedDateTime: LocalDateTime,
)

private val notificationTimestampInputFormatters = listOf(
    DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm", Locale.ROOT),
    DateTimeFormatter.ISO_LOCAL_DATE_TIME,
    DateTimeFormatter.ofPattern("HH:mm '·' dd-MM-uuuu", Locale.ROOT),
    DateTimeFormatter.ofPattern("dd-MM-uuuu '·' HH:mm", Locale.ROOT),
    DateTimeFormatter.ofPattern("HH:mm '·' dd/MM/uuuu", Locale.ROOT),
    DateTimeFormatter.ofPattern("dd/MM/uuuu '·' HH:mm", Locale.ROOT),
)

/**
 * Converts supported absolute notification timestamps into separate Arabic date/time labels.
 * Relative labels (for example, "منذ دقائق") are intentionally left to the caller unchanged.
 */
internal fun formatNotificationTimestamp(label: String): NotificationTimestampPresentation? {
    val normalized = label.trim()
        .replace('•', '·')
        .replace(Regex("\\s+"), " ")
    if (normalized.isEmpty()) return null

    val parsed = notificationTimestampInputFormatters.firstNotNullOfOrNull { formatter ->
        runCatching { LocalDateTime.parse(normalized, formatter) }.getOrNull()
    } ?: return null

    val arabicEgypt = Locale.forLanguageTag("ar-EG")
    return NotificationTimestampPresentation(
        date = parsed.format(DateTimeFormatter.ofPattern("d MMMM uuuu", arabicEgypt)),
        time = parsed.format(DateTimeFormatter.ofPattern("h:mm a", arabicEgypt)),
        parsedDateTime = parsed,
    )
}
