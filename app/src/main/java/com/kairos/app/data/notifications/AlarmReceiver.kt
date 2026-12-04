package com.kairos.app.data.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kairos.app.KairosApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Fires when a reminder alarm goes off: posts the event or task, with when it is. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val route = intent.getStringExtra(NotificationScheduler.EXTRA_ROUTE) ?: "calendar"
        val title = intent.getStringExtra(NotificationScheduler.EXTRA_TITLE)
            ?.ifBlank { null } ?: if (route == "tasks") "Task reminder" else "Event reminder"
        val notifId = intent.getIntExtra(NotificationScheduler.EXTRA_NOTIF_ID, title.hashCode())
        val location = intent.getStringExtra(NotificationScheduler.EXTRA_LOCATION)
        val taskId = intent.getStringExtra(NotificationScheduler.EXTRA_TASK_ID)
        // Worded now, not when it was scheduled: "In 1 day · Sat 3:00 PM",
        // "Due in 1 hour · 7:00 PM" (v0.607).
        val text = NotificationScheduler.describe(
            kind = intent.getStringExtra(NotificationScheduler.EXTRA_KIND) ?: NotificationScheduler.KIND_EVENT,
            targetMs = intent.getLongExtra(NotificationScheduler.EXTRA_TARGET_MS, 0L),
            allDay = intent.getBooleanExtra(NotificationScheduler.EXTRA_ALL_DAY, false),
            dueISO = intent.getStringExtra(NotificationScheduler.EXTRA_DUE_ISO),
            location = location,
        )
        Notifications.post(context, notifId, title, text, location, route, taskId)
        // Record that this alarm actually fired, so the missed-notification
        // catch-up on next launch won't re-post the same reminder.
        val settings =
            (context.applicationContext as? KairosApp)?.container?.settingsStore
        if (settings != null) {
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    settings.addDeliveredCode(notifId)
                } finally {
                    pending.finish()
                }
            }
        }
    }
}
