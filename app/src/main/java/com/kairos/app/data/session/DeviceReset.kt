package com.kairos.app.data.session

import android.content.Context
import com.kairos.app.data.notifications.NotificationScheduler
import com.kairos.app.data.share.ShareLocation
import com.kairos.app.data.share.Sos
import com.kairos.app.ui.workout.TripTrack
import com.kairos.app.widget.KairosWidget
import com.kairos.app.widget.WidgetStore

/**
 * The phone changed hands (0.643.6): a new server, a forgotten device, or a
 * different person enrolling. Nothing of the last person's keeps running or
 * gets sent under the new one: location sharing, an SOS, a trip, their
 * reminders and the home-screen widget's tasks. A plain lock (log out) isn't
 * this; the phone stays theirs.
 */
object DeviceReset {
    suspend fun run(context: Context) {
        val app = context.applicationContext
        runCatching { ShareLocation.resetForNewOwner(app) }
        runCatching { Sos.finish(app) }
        runCatching { TripTrack.resetForNewOwner(app) }
        runCatching { NotificationScheduler.cancelAll(app) }
        runCatching { WidgetStore.clear(app) }
        runCatching { KairosWidget.refresh(app) }
    }
}
