package com.kairos.app.ui.tasks

import com.kairos.app.ui.common.TimeFmt

/**
 * Task reminders (v0.607), the same rules as the server's
 * lib/tasks/reminders.ts. A reminder is signed minutes before an anchor:
 * - with a due time, the due time: 60 = "1 hour before", 0 = "At the due time";
 * - with no time, the start of the due day: -480 = "On the day at 8:00 AM",
 *   300 = "1 day before at 7:00 PM".
 * On a repeating task a reminder can't reach back into the occurrence before.
 */
object TaskReminders {
    const val MAX = 5
    private const val DAY = 1440

    /** Choices for a task with a due time. */
    val TIMED = listOf(0, 15, 60, 1440, 2880, 10080)

    /** Day choices for a task with no time, with the time each starts at. */
    val DAYS = listOf(0 to 8 * 60, 1 to 19 * 60, 2 to 19 * 60, 7 to 19 * 60)

    fun dayReminder(daysBefore: Int, minuteOfDay: Int): Int = daysBefore * DAY - minuteOfDay

    /** How far ahead of the due day's start it goes off. */
    fun lead(r: Int, dueMinute: Int?): Int = if (dueMinute == null) r + DAY else r

    /** Shortest gap between occurrences, in minutes; null = doesn't repeat. */
    fun period(freq: String, interval: Int, byday: List<String>): Int? {
        val n = interval.coerceAtLeast(1)
        return when (freq) {
            "DAILY" -> n * DAY
            "WEEKLY" -> {
                val order = listOf("MO", "TU", "WE", "TH", "FR", "SA", "SU")
                val idx = byday.mapNotNull { d -> order.indexOf(d).takeIf { it >= 0 } }.distinct().sorted()
                if (idx.size <= 1 || n > 1) {
                    n * 7 * DAY
                } else {
                    val gaps = idx.zipWithNext { a, b -> b - a } + (idx.first() + 7 - idx.last())
                    gaps.min() * DAY
                }
            }
            "MONTHLY" -> n * 28 * DAY
            "YEARLY" -> n * 365 * DAY
            else -> null
        }
    }

    fun fits(r: Int, dueMinute: Int?, period: Int?): Boolean = period == null || lead(r, dueMinute) < period

    fun label(r: Int, dueMinute: Int?): String {
        if (dueMinute != null) return if (r == 0) "At the due time" else "${span(r)} before"
        val days = Math.floorDiv(r + DAY - 1, DAY).coerceAtLeast(0)
        val at = TimeFmt.clock(days * DAY - r)
        return when (days) {
            0 -> "On the day at $at"
            1 -> "1 day before at $at"
            7 -> "1 week before at $at"
            else -> "$days days before at $at"
        }
    }

    /** "15 minutes", "1 hour", "2 days", "1 week". */
    fun span(min: Int): String = when {
        min % 10080 == 0 -> plural(min / 10080, "week")
        min % DAY == 0 -> plural(min / DAY, "day")
        min % 60 == 0 -> plural(min / 60, "hour")
        else -> plural(min, "minute")
    }

    private fun plural(n: Int, unit: String) = if (n == 1) "1 $unit" else "$n ${unit}s"

    /** Sorted earliest-first, deduped, at most [MAX]. */
    fun add(list: List<Int>, r: Int): List<Int> = (list + r).distinct().sortedDescending().take(MAX)

    /** When a task is due, for the Tasks tile: "Today", "Tomorrow", "Tue",
     *  "Dec 30, 2026", with " · 7:00 PM" when it has a time. Same as the web. */
    fun whenLabel(dueISO: String, today: java.time.LocalDate, dueMinute: Int?): String {
        val due = runCatching { java.time.LocalDate.parse(dueISO) }.getOrNull() ?: return dueISO
        val d = java.time.temporal.ChronoUnit.DAYS.between(today, due)
        val day = when {
            d == 0L -> "Today"
            d == 1L -> "Tomorrow"
            d == -1L -> "Yesterday"
            d in 2..6 -> due.format(java.time.format.DateTimeFormatter.ofPattern("EEE", java.util.Locale.US))
            else -> due.format(java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy", java.util.Locale.US))
        }
        return if (dueMinute == null) day else "$day \u00b7 ${TimeFmt.clock(dueMinute)}"
    }

    /** A legacy single time of day on the due date. */
    fun fromNotifyMinutes(n: Int?): List<Int> = if (n == null) emptyList() else listOf(-n)
}
