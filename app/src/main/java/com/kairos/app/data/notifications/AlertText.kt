package com.kairos.app.data.notifications

import com.kairos.app.ui.common.TimeFmt
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToLong

/**
 * The line under a reminder's title, worked out when it's shown (v0.607), so
 * a reminder a day ahead never reads like one at the start:
 * - events: "In 1 day · Sat 3:00 PM · Rink", "In 1 hour · 3:00 PM", "Starting now",
 *   "Tomorrow · all day"
 * - tasks: "Due in 1 hour · 7:00 PM", "Due now", "Due tomorrow", "Due today"
 */
object AlertText {
    private val WEEKDAY = DateTimeFormatter.ofPattern("EEE", Locale.US)
    private val SHORT = DateTimeFormatter.ofPattern("MMM d", Locale.US)

    /** A timed event: [startMs] is the instant it starts. */
    fun event(startMs: Long, location: String?, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): String {
        val left = startMs - now
        val head = if (left <= 60_000L) "Starting now" else "In ${span(left)} · ${dayTime(startMs, now, zone)}"
        return withPlace(head, location)
    }

    /** An all-day event: [startMs] is midnight UTC of its date. */
    fun allDayEvent(startMs: Long, location: String?, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): String {
        val day = Instant.ofEpochMilli(startMs).atZone(ZoneOffset.UTC).toLocalDate()
        val days = ChronoUnit.DAYS.between(Instant.ofEpochMilli(now).atZone(zone).toLocalDate(), day)
        val head = when {
            days <= 0L -> "Today · all day"
            days == 1L -> "Tomorrow · all day"
            else -> "In $days days · ${dayLabel(day, days)} · all day"
        }
        return withPlace(head, location)
    }

    /** A task with a due time: [dueMs] is that instant. */
    fun timedTask(dueMs: Long, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): String {
        val left = dueMs - now
        return if (left <= 60_000L) "Due now" else "Due in ${span(left)} · ${dayTime(dueMs, now, zone)}"
    }

    /** A task due some day, no time. */
    fun dayTask(dueISO: String, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): String {
        val day = runCatching { LocalDate.parse(dueISO) }.getOrNull() ?: return "Due soon"
        val days = ChronoUnit.DAYS.between(Instant.ofEpochMilli(now).atZone(zone).toLocalDate(), day)
        return when {
            days <= 0L -> "Due today"
            days == 1L -> "Due tomorrow"
            else -> "Due in $days days · ${dayLabel(day, days)}"
        }
    }

    /** "15 min", "1 hour", "2 hr 30 min", "1 day", "2 weeks". */
    fun span(ms: Long): String {
        val min = (ms / 60_000.0).roundToLong().coerceAtLeast(1)
        return when {
            min < 60 -> "$min min"
            min < 1440 -> {
                val h = min / 60
                val m = min % 60
                if (m == 0L) plural(h, "hour") else "$h hr $m min"
            }
            else -> {
                // Reminders are set in whole days or weeks; a minute either
                // way from a late alarm shouldn't read as "1 day 0 hr".
                val d = (min / 1440.0).roundToLong()
                if (d % 7 == 0L) plural(d / 7, "week") else plural(d, "day")
            }
        }
    }

    private fun plural(n: Long, unit: String) = if (n == 1L) "1 $unit" else "$n ${unit}s"

    /** "3:00 PM" today, "Sat 3:00 PM" this week, "Dec 30, 3:00 PM" after. */
    private fun dayTime(at: Long, now: Long, zone: ZoneId): String {
        val z = Instant.ofEpochMilli(at).atZone(zone)
        val days = ChronoUnit.DAYS.between(Instant.ofEpochMilli(now).atZone(zone).toLocalDate(), z.toLocalDate())
        val clock = TimeFmt.clock(z.hour * 60 + z.minute)
        return when {
            days <= 0L -> clock
            days < 7L -> "${z.format(WEEKDAY)} $clock"
            else -> "${z.format(SHORT)}, $clock"
        }
    }

    private fun dayLabel(day: LocalDate, days: Long): String =
        if (days < 7L) day.format(WEEKDAY) else day.format(SHORT)

    private fun withPlace(head: String, location: String?): String =
        if (location.isNullOrBlank()) head else "$head · ${location.trim()}"
}
