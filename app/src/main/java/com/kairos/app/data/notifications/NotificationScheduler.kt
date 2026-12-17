package com.kairos.app.data.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.kairos.app.KairosApp

/**
 * Reconciles calendar and task reminders into exact alarms (tasks since
 * v0.607: the server sends each task's alert times, so several reminders, a
 * due time and "the day before at 7 PM" all work, and a task ticked off early
 * drops out of the list, cancelling what's left). On each run it fetches the
 * events with reminders in the next weeks, works out each reminder's fire time
 * (event start minus its minutes), schedules an exact alarm for the future ones,
 * and cancels any alarm no longer wanted (event moved, deleted, or reminder
 * removed). Gated by the master switch and the OS permission, so it's a no-op —
 * and clears everything — when the person hasn't opted in.
 */
object NotificationScheduler {

    suspend fun refresh(context: Context) {
        val container = (context.applicationContext as? KairosApp)?.container ?: return
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val settings = container.settingsStore

        val prefs = settings.currentNotifPrefs()
        val previous = settings.currentScheduledCodes()

        if ((!prefs.enabled && !prefs.tasksEnabled) || !Notifications.hasPermission(context)) {
            previous.forEach { cancel(context, am, it) }
            settings.setScheduledCodes(emptySet())
            return
        }

        val upcoming = runCatching { container.sessionRepository.loadUpcoming() }.getOrNull() ?: return
        val now = System.currentTimeMillis()

        val desired = HashMap<Int, Alarm>()
        // Missed-notification catch-up: a reminder whose time slipped by while
        // we weren't running (phone off or asleep) but whose event or task is
        // still ahead is posted now, once — only the latest one missed, so a
        // phone off for a day doesn't post a pile. Codes AlarmReceiver already
        // delivered are skipped; delivered codes are pruned to what's still in
        // the window so the set can't grow without bound.
        val delivered = settings.currentDeliveredCodes()
        val firedNow = HashSet<Int>()
        val relevant = HashSet<Int>()

        if (prefs.enabled) {
            for (e in upcoming.events) {
                val ev = Alarm(at = 0, title = e.title, location = e.location, route = "calendar", kind = KIND_EVENT, targetMs = e.startMs, allDay = e.allDay)
                var missed: Int? = null
                for (r in e.reminders.sortedDescending()) {
                    val at = e.startMs - r * 60_000L
                    val code = ("${e.id}|$r").hashCode()
                    relevant.add(code)
                    if (at > now + 10_000L) {
                        desired[code] = ev.copy(at = at)
                    } else if (e.startMs > now && code !in delivered) {
                        missed?.let { firedNow.add(it) }
                        missed = code
                    }
                }
                missed?.let {
                    post(context = context, code = it, a = ev)
                    firedNow.add(it)
                }
            }
        }
        if (prefs.tasksEnabled) {
            val today = java.time.LocalDate.now().toString()
            for (t in upcoming.tasks) {
                val timed = t.dueMinute != null
                val alerts = t.alerts.ifEmpty { listOfNotNull(legacyAt(dueISO = t.dueISO, minute = t.minute)) }
                val base = Alarm(
                    at = 0,
                    title = t.title,
                    location = null,
                    route = "home",
                    taskId = t.id,
                    kind = if (timed) KIND_TASK_TIMED else KIND_TASK_DAY,
                    targetMs = t.dueMs,
                    dueISO = t.dueISO,
                )
                val ahead = if (timed) t.dueMs > now else t.dueISO >= today
                var missed: Int? = null
                for (at in alerts.sorted()) {
                    val code = ("task|${t.id}|$at").hashCode()
                    relevant.add(code)
                    if (at > now + 10_000L) {
                        desired[code] = base.copy(at = at)
                    } else if (ahead && code !in delivered) {
                        missed?.let { firedNow.add(it) }
                        missed = code
                    }
                }
                missed?.let {
                    post(context = context, code = it, a = base)
                    firedNow.add(it)
                }
            }
        }
        relevant.addAll(desired.keys)
        settings.setDeliveredCodes((delivered + firedNow).intersect(relevant))

        desired.forEach { (code, a) -> schedule(context, am, code, a) }
        (previous - desired.keys).forEach { cancel(context, am, it) }
        settings.setScheduledCodes(desired.keys)
    }

    /** One reminder: when it goes off, and what it's about ([targetMs] = the
     *  event's start or the task's due time, for the wording). */
    private data class Alarm(
        val at: Long,
        val title: String,
        val location: String?,
        val route: String = "calendar",
        val taskId: String? = null,
        val kind: String = KIND_EVENT,
        val targetMs: Long = 0,
        val allDay: Boolean = false,
        val dueISO: String? = null,
    )

    /** An old server's task (no alert list): one time on the due day. */
    private fun legacyAt(dueISO: String, minute: Int): Long? = try {
        java.time.LocalDate.parse(dueISO)
            .atTime(minute / 60, minute % 60)
            .atZone(java.time.ZoneId.systemDefault())
            .toInstant().toEpochMilli()
    } catch (_: Exception) {
        null
    }

    private fun post(context: Context, code: Int, a: Alarm) {
        val text = describe(a.kind, a.targetMs, a.allDay, a.dueISO, a.location)
        Notifications.post(context = context, id = code, title = a.title, text = text, location = a.location, route = a.route, taskId = a.taskId)
    }

    /** The line under the title; null when there's nothing to say. */
    fun describe(kind: String, targetMs: Long, allDay: Boolean, dueISO: String?, location: String?): String? = when (kind) {
        KIND_TASK_TIMED -> if (targetMs > 0) AlertText.timedTask(dueMs = targetMs) else null
        KIND_TASK_DAY -> dueISO?.let { AlertText.dayTask(dueISO = it) }
        else -> when {
            targetMs <= 0 -> null
            allDay -> AlertText.allDayEvent(startMs = targetMs, location = location)
            else -> AlertText.event(startMs = targetMs, location = location)
        }
    }

    private fun intentFor(context: Context, code: Int, a: Alarm?): Intent =
        Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_NOTIF_ID, code)
            if (a == null) return@apply
            putExtra(EXTRA_TITLE, a.title)
            putExtra(EXTRA_ROUTE, a.route)
            putExtra(EXTRA_KIND, a.kind)
            putExtra(EXTRA_TARGET_MS, a.targetMs)
            putExtra(EXTRA_ALL_DAY, a.allDay)
            if (!a.dueISO.isNullOrBlank()) putExtra(EXTRA_DUE_ISO, a.dueISO)
            if (!a.location.isNullOrBlank()) putExtra(EXTRA_LOCATION, a.location)
            if (!a.taskId.isNullOrBlank()) putExtra(EXTRA_TASK_ID, a.taskId)
        }

    private fun pending(context: Context, code: Int, a: Alarm?, create: Boolean): PendingIntent? {
        val flags = (if (create) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE) or
            PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, code, intentFor(context, code, a), flags)
    }

    private fun schedule(context: Context, am: AlarmManager, code: Int, a: Alarm) {
        val pi = pending(context, code, a, create = true) ?: return
        val at = a.at
        val canExact =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
        try {
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    /** Cancel every reminder this phone has set (0.643.6: it changed person
     *  or server, so the old person's reminders mustn't fire). */
    suspend fun cancelAll(context: Context) {
        val container = (context.applicationContext as? KairosApp)?.container ?: return
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        container.settingsStore.currentScheduledCodes().forEach { cancel(context, am, it) }
        container.settingsStore.setScheduledCodes(emptySet())
    }

    private fun cancel(context: Context, am: AlarmManager, code: Int) {
        pending(context, code, null, create = false)?.let {
            am.cancel(it)
            it.cancel()
        }
    }

    const val EXTRA_NOTIF_ID = "notifId"
    const val EXTRA_TITLE = "title"
    const val EXTRA_LOCATION = "location"
    const val EXTRA_ROUTE = "route"
    const val EXTRA_TASK_ID = "taskId"
    const val EXTRA_KIND = "kind"
    const val EXTRA_TARGET_MS = "targetMs"
    const val EXTRA_ALL_DAY = "allDay"
    const val EXTRA_DUE_ISO = "dueISO"
    const val KIND_EVENT = "event"
    const val KIND_TASK_TIMED = "taskTimed"
    const val KIND_TASK_DAY = "taskDay"
}
