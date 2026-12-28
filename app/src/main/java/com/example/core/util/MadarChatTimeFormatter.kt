package com.example.core.util

import com.example.domain.model.ChatMessage
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Pure-Kotlin / API-24-compatible chat timestamp parser and formatter.
 * Converts server ISO-8601 UTC timestamps into the device's local timezone
 * and produces WhatsApp-style Arabic time labels, date separators, and 2-minute grouping checks.
 */
object MadarChatTimeFormatter {

    private val isoRegex = Regex(
        """^(\d{4})-(\d{2})-(\d{2})[T ](\d{2}):(\d{2})(?::(\d{2}))?(?:\.(\d+))?(Z|[+-]\d{2}:?\d{2})?$""",
        RegexOption.IGNORE_CASE,
    )

    private val arabicMonths = arrayOf(
        "يناير",
        "فبراير",
        "مارس",
        "أبريل",
        "مايو",
        "يونيو",
        "يوليو",
        "أغسطس",
        "سبتمبر",
        "أكتوبر",
        "نوفمبر",
        "ديسمبر",
    )

    const val GROUP_WINDOW_MILLIS: Long = 2L * 60L * 1000L

    fun parseIsoTimestampMillis(raw: String?): Long? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val match = isoRegex.matchEntire(trimmed) ?: return null

        val year = match.groupValues[1].toIntOrNull() ?: return null
        val month = match.groupValues[2].toIntOrNull() ?: return null
        val day = match.groupValues[3].toIntOrNull() ?: return null
        val hour = match.groupValues[4].toIntOrNull() ?: return null
        val minute = match.groupValues[5].toIntOrNull() ?: return null
        val second = match.groupValues[6].ifEmpty { "0" }.toIntOrNull() ?: return null
        val fracRaw = match.groupValues[7]
        val millis = if (fracRaw.isEmpty()) {
            0
        } else {
            fracRaw.take(3).padEnd(3, '0').toIntOrNull() ?: 0
        }

        val tzPart = match.groupValues[8]
        val sourceTimeZone = when {
            tzPart.isEmpty() || tzPart.equals("Z", ignoreCase = true) -> TimeZone.getTimeZone("UTC")
            tzPart.contains(':') -> TimeZone.getTimeZone("GMT$tzPart")
            tzPart.length == 3 -> TimeZone.getTimeZone("GMT$tzPart:00")
            tzPart.length == 5 -> TimeZone.getTimeZone("GMT${tzPart.substring(0, 3)}:${tzPart.substring(3, 5)}")
            else -> TimeZone.getTimeZone("UTC")
        }

        val calendar = Calendar.getInstance(sourceTimeZone, Locale.US).apply {
            isLenient = false
            clear()
            set(year, month - 1, day, hour, minute, second)
            set(Calendar.MILLISECOND, millis)
        }
        return runCatching { calendar.timeInMillis }.getOrNull()
    }

    fun formatMessageTime(
        epochMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        if (epochMillis <= 0L) return ""
        val cal = Calendar.getInstance(timeZone, Locale.US).apply { timeInMillis = epochMillis }
        val hour12 = cal.get(Calendar.HOUR).let { if (it == 0) 12 else it }
        val minute = cal.get(Calendar.MINUTE).toString().padStart(2, '0')
        val period = if (cal.get(Calendar.AM_PM) == Calendar.AM) "ص" else "م"
        return "$hour12:$minute $period"
    }

    fun formatDateSeparatorLabel(
        epochMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        if (epochMillis <= 0L) return ""
        val target = Calendar.getInstance(timeZone, Locale.US).apply { timeInMillis = epochMillis }
        val today = Calendar.getInstance(timeZone, Locale.US).apply { timeInMillis = nowMillis }
        val yesterday = Calendar.getInstance(timeZone, Locale.US).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }

        return when {
            isSameCalendarDay(target, today) -> "النهارده"
            isSameCalendarDay(target, yesterday) -> "أمس"
            target.get(Calendar.YEAR) == today.get(Calendar.YEAR) -> {
                val day = target.get(Calendar.DAY_OF_MONTH)
                val monthName = arabicMonths[target.get(Calendar.MONTH)]
                "$day $monthName"
            }
            else -> {
                val day = target.get(Calendar.DAY_OF_MONTH)
                val monthName = arabicMonths[target.get(Calendar.MONTH)]
                val year = target.get(Calendar.YEAR)
                "$day $monthName $year"
            }
        }
    }

    fun formatThreadListTimestamp(
        epochMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        if (epochMillis <= 0L) return ""
        val target = Calendar.getInstance(timeZone, Locale.US).apply { timeInMillis = epochMillis }
        val today = Calendar.getInstance(timeZone, Locale.US).apply { timeInMillis = nowMillis }
        return if (isSameCalendarDay(target, today)) {
            formatMessageTime(epochMillis, timeZone)
        } else {
            formatDateSeparatorLabel(epochMillis, nowMillis, timeZone)
        }
    }

    fun localDayKey(
        epochMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Int {
        if (epochMillis <= 0L) return -1
        val cal = Calendar.getInstance(timeZone, Locale.US).apply { timeInMillis = epochMillis }
        return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    }

    fun isGroupedWithPrevious(
        previous: ChatMessage?,
        current: ChatMessage,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Boolean {
        if (previous == null) return false
        if (previous.senderIsParent != current.senderIsParent) return false
        if (!previous.senderRole.equals(current.senderRole, ignoreCase = true)) return false
        if (previous.createdAtMillis <= 0L || current.createdAtMillis <= 0L) return false
        if (localDayKey(previous.createdAtMillis, timeZone) != localDayKey(current.createdAtMillis, timeZone)) {
            return false
        }
        val delta = current.createdAtMillis - previous.createdAtMillis
        return delta in 0L..GROUP_WINDOW_MILLIS
    }

    private fun isSameCalendarDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
}
