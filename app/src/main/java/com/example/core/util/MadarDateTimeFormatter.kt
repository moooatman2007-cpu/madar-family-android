package com.example.core.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Centralized, API-24-compatible Arabic date and time parser/formatter for all MADAR screens.
 *
 * Design rules:
 * - Converts server UTC / offset timestamps (including Postgres `+00:00`, `Z`, and fractional seconds)
 *   into the device's local timezone cleanly without ever failing on `+00:00`.
 * - Produces consistent, human-readable Arabic labels using standard month names and `ص`/`م`
 *   so RTL text layout never scrambles numeric ISO strings like `26T15:04:00+00:00-12-2026`.
 * - Passes through already-formatted Arabic strings (e.g., `"منذ 10 د"`, `"أمس"`, `"10 ديسمبر"`)
 *   unchanged so previews, test fixtures, and legacy labels remain intact.
 */
object MadarDateTimeFormatter {

    private val isoDateTimeRegex = Regex(
        """^(\d{4})[-/](\d{2})[-/](\d{2})[T ](\d{2}):(\d{2})(?::(\d{2}))?(?:\.(\d+))?(Z|[+-]\d{2}(?::?\d{2})?)?$""",
        RegexOption.IGNORE_CASE,
    )

    private val dateOnlyRegex = Regex("""^(\d{4})[-/](\d{2})[-/](\d{2})$""")
    private val yearMonthRegex = Regex("""^(\d{4})[-/](\d{2})$""")
    private val timeOnlyRegex = Regex("""^(\d{1,2}):(\d{2})(?::(\d{2}))?$""")
    private val timeRangeRegex = Regex("""^(\d{1,2}:\d{2}(?::\d{2})?)\s*[-–]\s*(\d{1,2}:\d{2}(?::\d{2})?)$""")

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

    private val arabicWeekdays = arrayOf(
        "الأحد",     // Calendar.SUNDAY = 1
        "الإثنين",   // Calendar.MONDAY = 2
        "الثلاثاء",  // Calendar.TUESDAY = 3
        "الأربعاء",  // Calendar.WEDNESDAY = 4
        "الخميس",    // Calendar.THURSDAY = 5
        "الجمعة",    // Calendar.FRIDAY = 6
        "السبت",     // Calendar.SATURDAY = 7
    )

    fun monthName(month: Int): String? = arabicMonths.getOrNull(month - 1)

    /**
     * Parses any ISO-8601 timestamp (`Z`, `+00:00`, `+0200`, `+02`, fractional seconds, `T` or space,
     * optional seconds) into UTC epoch milliseconds.
     *
     * Pure dates (`YYYY-MM-DD`) return `null` here; use [parseLocalDate] for date-only values.
     */
    fun parseInstantEpochMillis(
        raw: String?,
        assumeUtcIfNoOffset: Boolean = true,
        localTimeZone: TimeZone = TimeZone.getDefault(),
    ): Long? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val match = isoDateTimeRegex.matchEntire(trimmed) ?: return null

        val year = match.groupValues[1].toIntOrNull() ?: return null
        val month = match.groupValues[2].toIntOrNull() ?: return null
        val day = match.groupValues[3].toIntOrNull() ?: return null
        val hour = match.groupValues[4].toIntOrNull() ?: return null
        val minute = match.groupValues[5].toIntOrNull() ?: return null
        val second = match.groupValues[6].ifEmpty { "0" }.toIntOrNull() ?: return null
        if (month !in 1..12 || hour !in 0..23 || minute !in 0..59 || second !in 0..59) return null

        val fracRaw = match.groupValues[7]
        val millis = if (fracRaw.isEmpty()) {
            0
        } else {
            fracRaw.take(3).padEnd(3, '0').toIntOrNull() ?: 0
        }

        val tzPart = match.groupValues[8]
        val sourceTimeZone = when {
            tzPart.isEmpty() -> if (assumeUtcIfNoOffset) TimeZone.getTimeZone("UTC") else localTimeZone
            tzPart.equals("Z", ignoreCase = true) -> TimeZone.getTimeZone("UTC")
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

    /**
     * Parses a date-only (`YYYY-MM-DD` / `YYYY/MM/DD`) string or extracts the local calendar date
     * from an ISO-8601 timestamp in [zoneId].
     */
    fun parseLocalDate(
        raw: String?,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): LocalDate? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        dateOnlyRegex.matchEntire(trimmed)?.let { match ->
            val y = match.groupValues[1].toIntOrNull() ?: return null
            val m = match.groupValues[2].toIntOrNull() ?: return null
            val d = match.groupValues[3].toIntOrNull() ?: return null
            return runCatching { LocalDate.of(y, m, d) }.getOrNull()
        }
        val instantMs = parseInstantEpochMillis(trimmed) ?: return null
        val cal = Calendar.getInstance(TimeZone.getTimeZone(zoneId), Locale.US).apply {
            timeInMillis = instantMs
        }
        return runCatching {
            LocalDate.of(
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH),
            )
        }.getOrNull()
    }

    /**
     * Formats ISO dates (`YYYY-MM-DD`), year-month (`YYYY-MM`), or ISO timestamps into Arabic date
     * strings like `"26 ديسمبر 2026"` or `"ديسمبر 2026"`.
     */
    fun formatDate(
        raw: String?,
        includeYear: Boolean = true,
        fallback: String = "غير محدد",
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return fallback

        yearMonthRegex.matchEntire(trimmed)?.let { match ->
            val year = match.groupValues[1].toIntOrNull() ?: return trimmed
            val month = match.groupValues[2].toIntOrNull() ?: return trimmed
            if (month in 1..12) {
                return "${arabicMonths[month - 1]} $year"
            }
        }

        dateOnlyRegex.matchEntire(trimmed)?.let { match ->
            val year = match.groupValues[1].toIntOrNull() ?: return trimmed
            val month = match.groupValues[2].toIntOrNull() ?: return trimmed
            val day = match.groupValues[3].toIntOrNull() ?: return trimmed
            if (month in 1..12 && day in 1..31) {
                val monthName = arabicMonths[month - 1]
                return if (includeYear) "$day $monthName $year" else "$day $monthName"
            }
        }

        val instantMs = parseInstantEpochMillis(trimmed, localTimeZone = timeZone)
        if (instantMs != null) {
            return formatEpochDate(instantMs, includeYear = includeYear, timeZone = timeZone)
        }

        return trimmed
    }

    /**
     * Formats an ISO timestamp or date string with full date & 12-hour Arabic time in local timezone:
     * `"26 ديسمبر 2026 • 5:04 م"`. Pure dates render as `"26 ديسمبر 2026"`.
     */
    fun formatDateTime(
        raw: String?,
        includeYear: Boolean = true,
        fallback: String = "غير محدد",
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return fallback

        val instantMs = parseInstantEpochMillis(trimmed, localTimeZone = timeZone)
        if (instantMs != null) {
            return formatEpochDateTime(instantMs, includeYear = includeYear, timeZone = timeZone)
        }

        return formatDate(trimmed, includeYear = includeYear, fallback = fallback, timeZone = timeZone)
    }

    fun formatEpochDate(
        epochMillis: Long,
        includeYear: Boolean = true,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        if (epochMillis <= 0L) return "غير محدد"
        val cal = Calendar.getInstance(timeZone, Locale.US).apply { timeInMillis = epochMillis }
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val monthName = arabicMonths[cal.get(Calendar.MONTH)]
        val year = cal.get(Calendar.YEAR)
        return if (includeYear) "$day $monthName $year" else "$day $monthName"
    }

    fun formatEpochDateTime(
        epochMillis: Long,
        includeYear: Boolean = true,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        if (epochMillis <= 0L) return "غير محدد"
        val datePart = formatEpochDate(epochMillis, includeYear = includeYear, timeZone = timeZone)
        val timePart = formatTimeFromMillis(epochMillis, timeZone = timeZone)
        return "$datePart • $timePart"
    }

    fun formatDateRange(start: LocalDate, end: LocalDate, currentYear: Int = LocalDate.now().year): String {
        val includeYear = start.year != end.year || start.year != currentYear || end.year != currentYear
        val startMonth = arabicMonths[start.monthValue - 1]
        val endMonth = arabicMonths[end.monthValue - 1]
        return if (includeYear) {
            "${start.dayOfMonth} $startMonth ${start.year} — ${end.dayOfMonth} $endMonth ${end.year}"
        } else {
            "${start.dayOfMonth} $startMonth — ${end.dayOfMonth} $endMonth"
        }
    }

    fun formatTodayArabicDate(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val cal = Calendar.getInstance(timeZone, Locale.US).apply { timeInMillis = nowMillis }
        val weekday = arabicWeekdays[cal.get(Calendar.DAY_OF_WEEK) - 1]
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val monthName = arabicMonths[cal.get(Calendar.MONTH)]
        val year = cal.get(Calendar.YEAR)
        return "$weekday $day $monthName $year"
    }

    fun formatTime12h(rawTime: String?): String {
        val trimmed = rawTime?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        timeRangeRegex.matchEntire(trimmed)?.let { rangeMatch ->
            return formatTimeRange12h(rangeMatch.groupValues[1], rangeMatch.groupValues[2])
        }
        val match = timeOnlyRegex.matchEntire(trimmed) ?: return trimmed
        val hour24 = match.groupValues[1].toIntOrNull() ?: return trimmed
        val minute = match.groupValues[2].toIntOrNull() ?: return trimmed
        if (hour24 !in 0..23 || minute !in 0..59) return trimmed
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        val period = if (hour24 < 12) "ص" else "م"
        val minPadded = minute.toString().padStart(2, '0')
        return "$hour12:$minPadded $period"
    }

    fun formatTimeRange12h(startTime: String?, endTime: String?): String {
        val start = formatTime12h(startTime)
        val end = formatTime12h(endTime)
        return when {
            start.isNotEmpty() && end.isNotEmpty() -> "$start – $end"
            start.isNotEmpty() -> start
            else -> end
        }
    }

    /**
     * Formats composite schedule strings such as:
     * - `"2026-12-28 • الإثنين • 16:30 - 17:30"` -> `"الإثنين 28 ديسمبر • 4:30 م – 5:30 م"`
     * - `"الإثنين • 16:30 - 17:30"` -> `"الإثنين • 4:30 م – 5:30 م"`
     * - `"16:30 - 17:30"` -> `"4:30 م – 5:30 م"`
     */
    fun formatScheduleLabel(rawLabel: String?): String {
        val trimmed = rawLabel?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        if (!trimmed.contains('•')) {
            return formatTime12h(trimmed)
        }
        val parts = trimmed.split('•').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return trimmed

        // Check for [YYYY-MM-DD, weekday, timeRange] pattern from SupabaseStudentRepository
        val firstAsDate = parts.firstOrNull()?.takeIf { dateOnlyRegex.matches(it) }
        if (firstAsDate != null && parts.size >= 3 && arabicWeekdays.contains(parts[1])) {
            val shortDate = formatDate(firstAsDate, includeYear = false)
            val rest = parts.drop(2).joinToString(" • ") { formatTime12h(it) }
            return "${parts[1]} $shortDate • $rest"
        }

        return parts.joinToString(" • ") { part ->
            when {
                dateOnlyRegex.matches(part) -> formatDate(part, includeYear = false)
                timeRangeRegex.matches(part) || timeOnlyRegex.matches(part) -> formatTime12h(part)
                else -> part
            }
        }
    }

    /**
     * Formats notification timestamps with smart relative day (`اليوم • 5:45 م`, `أمس • 5:45 م`,
     * `20 ديسمبر • 5:45 م`). Passes through already-Arabic relative strings untouched.
     */
    fun formatNotificationTimestamp(
        raw: String?,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""

        val instantMs = parseInstantEpochMillis(trimmed, localTimeZone = timeZone)
        if (instantMs != null) {
            val target = Calendar.getInstance(timeZone, Locale.US).apply { timeInMillis = instantMs }
            val today = Calendar.getInstance(timeZone, Locale.US).apply { timeInMillis = nowMillis }
            val yesterday = Calendar.getInstance(timeZone, Locale.US).apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, -1)
            }
            val timePart = formatTimeFromMillis(instantMs, timeZone)
            val dayPart = when {
                isSameCalendarDay(target, today) -> "اليوم"
                isSameCalendarDay(target, yesterday) -> "أمس"
                target.get(Calendar.YEAR) == today.get(Calendar.YEAR) -> {
                    "${target.get(Calendar.DAY_OF_MONTH)} ${arabicMonths[target.get(Calendar.MONTH)]}"
                }
                else -> {
                    "${target.get(Calendar.DAY_OF_MONTH)} ${arabicMonths[target.get(Calendar.MONTH)]} ${target.get(Calendar.YEAR)}"
                }
            }
            return "$dayPart • $timePart"
        }

        dateOnlyRegex.matchEntire(trimmed)?.let {
            return formatRelativeDateOnly(trimmed, nowMillis, timeZone)
        }

        return trimmed
    }

    /**
     * Formats activity feed timestamps (ISO timestamps or `YYYY-MM-DD` dates).
     */
    fun formatActivityTimestamp(
        raw: String?,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String = formatNotificationTimestamp(raw, nowMillis, timeZone)

    /**
     * Formats chat timestamps for raw ISO strings (such as chat groups):
     * - Today -> `"5:45 م"`
     * - Yesterday -> `"أمس • 5:45 م"`
     * - Earlier -> `"20 ديسمبر • 5:45 م"`
     */
    fun formatChatTimestamp(
        raw: String?,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        val instantMs = parseInstantEpochMillis(trimmed, localTimeZone = timeZone) ?: return trimmed
        val target = Calendar.getInstance(timeZone, Locale.US).apply { timeInMillis = instantMs }
        val today = Calendar.getInstance(timeZone, Locale.US).apply { timeInMillis = nowMillis }
        val yesterday = Calendar.getInstance(timeZone, Locale.US).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val timePart = formatTimeFromMillis(instantMs, timeZone)
        return when {
            isSameCalendarDay(target, today) -> timePart
            isSameCalendarDay(target, yesterday) -> "أمس • $timePart"
            target.get(Calendar.YEAR) == today.get(Calendar.YEAR) -> {
                "${target.get(Calendar.DAY_OF_MONTH)} ${arabicMonths[target.get(Calendar.MONTH)]} • $timePart"
            }
            else -> {
                "${target.get(Calendar.DAY_OF_MONTH)} ${arabicMonths[target.get(Calendar.MONTH)]} ${target.get(Calendar.YEAR)} • $timePart"
            }
        }
    }

    /**
     * Classifies a notification timestamp (either raw ISO, date-only, or formatted Arabic) into:
     * `0` = TODAY, `1` = YESTERDAY, `2` = EARLIER.
     */
    fun classifyRelativeDateBucket(
        raw: String?,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Int {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return 2

        val instantMs = parseInstantEpochMillis(trimmed, localTimeZone = timeZone)
        if (instantMs != null) {
            val target = Calendar.getInstance(timeZone, Locale.US).apply { timeInMillis = instantMs }
            val today = Calendar.getInstance(timeZone, Locale.US).apply { timeInMillis = nowMillis }
            val yesterday = Calendar.getInstance(timeZone, Locale.US).apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, -1)
            }
            return when {
                isSameCalendarDay(target, today) -> 0
                isSameCalendarDay(target, yesterday) -> 1
                else -> 2
            }
        }

        dateOnlyRegex.matchEntire(trimmed)?.let {
            val date = parseLocalDate(trimmed) ?: return 2
            val todayCal = Calendar.getInstance(timeZone, Locale.US).apply { timeInMillis = nowMillis }
            val todayDate = LocalDate.of(
                todayCal.get(Calendar.YEAR),
                todayCal.get(Calendar.MONTH) + 1,
                todayCal.get(Calendar.DAY_OF_MONTH),
            )
            return when (date) {
                todayDate -> 0
                todayDate.minusDays(1) -> 1
                else -> 2
            }
        }

        return when {
            trimmed.contains("أمس") -> 1
            trimmed.contains("اليوم") ||
                trimmed.contains("النهارده") ||
                trimmed.contains("الآن") ||
                trimmed.contains("دقيقة") ||
                trimmed.contains("دقائق") ||
                trimmed.endsWith(" د") ||
                trimmed.contains("ساعة") ||
                trimmed.contains("ساعات") -> 0
            else -> 2
        }
    }

    private fun formatRelativeDateOnly(
        trimmed: String,
        nowMillis: Long,
        timeZone: TimeZone,
    ): String {
        val date = parseLocalDate(trimmed) ?: return trimmed
        val todayCal = Calendar.getInstance(timeZone, Locale.US).apply { timeInMillis = nowMillis }
        val todayDate = LocalDate.of(
            todayCal.get(Calendar.YEAR),
            todayCal.get(Calendar.MONTH) + 1,
            todayCal.get(Calendar.DAY_OF_MONTH),
        )
        return when (date) {
            todayDate -> "اليوم"
            todayDate.minusDays(1) -> "أمس"
            else -> {
                val monthName = arabicMonths[date.monthValue - 1]
                if (date.year == todayDate.year) {
                    "${date.dayOfMonth} $monthName"
                } else {
                    "${date.dayOfMonth} $monthName ${date.year}"
                }
            }
        }
    }

    private fun formatTimeFromMillis(
        epochMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val cal = Calendar.getInstance(timeZone, Locale.US).apply { timeInMillis = epochMillis }
        val hour12 = cal.get(Calendar.HOUR).let { if (it == 0) 12 else it }
        val minute = cal.get(Calendar.MINUTE).toString().padStart(2, '0')
        val period = if (cal.get(Calendar.AM_PM) == Calendar.AM) "ص" else "م"
        return "$hour12:$minute $period"
    }

    private fun isSameCalendarDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    fun dayOfWeekArabic(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.SUNDAY -> "الأحد"
        DayOfWeek.MONDAY -> "الإثنين"
        DayOfWeek.TUESDAY -> "الثلاثاء"
        DayOfWeek.WEDNESDAY -> "الأربعاء"
        DayOfWeek.THURSDAY -> "الخميس"
        DayOfWeek.FRIDAY -> "الجمعة"
        DayOfWeek.SATURDAY -> "السبت"
    }
}
