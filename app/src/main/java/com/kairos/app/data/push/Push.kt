package com.kairos.app.data.push

import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.kairos.app.R
import com.kairos.app.data.notifications.Notifications
import com.kairos.app.data.remote.dto.PushFirebaseDto
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Notifications from Kairos (v0.550; server 0.759+). The server keeps each
 * notification in this person's inbox and, when it has Firebase, sends a
 * content-free "check your inbox" ping; the app then collects the inbox and
 * shows what's there. Nothing about Firebase is built into the app: the
 * server hands over its Firebase values (GET /push/config) and the app starts
 * Firebase with them, remembering them so a ping can wake the app later.
 * Without Firebase (or without Google Play services) the app checks the inbox
 * every 15 minutes instead.
 */
object Push {
    private const val PREFS = "kairos_push"
    const val CHANNEL_ID = "places"
    private const val INBOX_WORK = "push-inbox"
    private const val INBOX_NOW = "push-inbox-now"
    private const val INBOX_AGAIN = "push-inbox-again"
    private const val SYNC_WORK = "push-sync"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun optionsOf(c: PushFirebaseDto): FirebaseOptions =
        FirebaseOptions.Builder()
            .setProjectId(c.projectId)
            .setApplicationId(c.applicationId)
            .setApiKey(c.apiKey)
            .setGcmSenderId(c.senderId)
            .build()

    private fun cached(context: Context): PushFirebaseDto? {
        val p = prefs(context)
        val c = PushFirebaseDto(
            projectId = p.getString("projectId", "") ?: "",
            applicationId = p.getString("applicationId", "") ?: "",
            apiKey = p.getString("apiKey", "") ?: "",
            senderId = p.getString("senderId", "") ?: "",
        )
        return c.takeIf { it.projectId.isNotBlank() && it.applicationId.isNotBlank() && it.apiKey.isNotBlank() && it.senderId.isNotBlank() }
    }

    private fun remember(context: Context, c: PushFirebaseDto?) {
        prefs(context).edit().apply {
            if (c == null) {
                clear()
            } else {
                putString("projectId", c.projectId)
                putString("applicationId", c.applicationId)
                putString("apiKey", c.apiKey)
                putString("senderId", c.senderId)
            }
        }.apply()
    }

    /** Start Firebase from the remembered values. Called from Application.onCreate,
     *  so a ping that starts the app finds Firebase ready. Never throws. */
    fun startFromCache(context: Context): Boolean {
        val c = cached(context) ?: return false
        return runCatching {
            if (FirebaseApp.getApps(context).isEmpty()) FirebaseApp.initializeApp(context, optionsOf(c))
            true
        }.getOrDefault(false)
    }

    /** Ask the server how it pushes and register this phone (in the background). */
    fun sync(context: Context) {
        val req = OneTimeWorkRequestBuilder<PushSyncWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(SYNC_WORK, ExistingWorkPolicy.REPLACE, req)
    }

    /** Collect the inbox now (a ping arrived, or the app opened). */
    fun checkNow(context: Context) {
        val req = OneTimeWorkRequestBuilder<InboxWorker>()
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        val wm = WorkManager.getInstance(context)
        wm.enqueueUniqueWork(INBOX_NOW, ExistingWorkPolicy.KEEP, req)
        // And one more check shortly after (0.643.5): a ping that lands while
        // a check is already running isn't dropped until the 2-hour safety
        // net. Unique too, so at most two are ever waiting.
        val again = OneTimeWorkRequestBuilder<InboxWorker>()
            .setInitialDelay(20, java.util.concurrent.TimeUnit.SECONDS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        wm.enqueueUniqueWork(INBOX_AGAIN, ExistingWorkPolicy.KEEP, again)
    }

    /** The regular check: every 15 minutes without pings, every 2 hours as a
     *  safety net with them. */
    internal fun schedule(context: Context, pings: Boolean) {
        val req = PeriodicWorkRequestBuilder<InboxWorker>(if (pings) 120L else 15L, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(INBOX_WORK, ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    internal suspend fun configure(context: Context): Boolean {
        val repo = (context.applicationContext as? com.kairos.app.KairosApp)?.container?.sessionRepository ?: return false
        val config = repo.pushConfigFromBackground() ?: return false
        val fb = config.firebase?.takeIf {
            it.projectId.isNotBlank() && it.applicationId.isNotBlank() && it.apiKey.isNotBlank() && it.senderId.isNotBlank()
        }
        if (fb == null) {
            val had = cached(context) != null
            remember(context, null)
            if (had) repo.registerPushTokenFromBackground(null)
            schedule(context, pings = false)
            return true
        }
        remember(context, fb)
        // A changed Firebase project takes effect the next time the app starts.
        val started = startFromCache(context)
        val token = if (started) firebaseToken() else null
        val registered = token != null && repo.registerPushTokenFromBackground(token)
        schedule(context, pings = registered)
        return true
    }

    private suspend fun firebaseToken(): String? = runCatching {
        suspendCancellableCoroutine<String?> { cont ->
            FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                cont.resume(if (task.isSuccessful) task.result else null)
            }
        }
    }.getOrNull()

    /** Kairos news that isn't about places (a task someone gave you). */
    private const val UPDATES_CHANNEL_ID = "kairos_updates"

    private fun ensureChannel(context: Context) {
        val mgr = context.getSystemService(android.app.NotificationManager::class.java) ?: return
        mgr.createNotificationChannel(
            android.app.NotificationChannel(UPDATES_CHANNEL_ID, "Kairos updates", android.app.NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Tasks, chores, workouts and approvals from Kairos."
            },
        )
        // Created or renamed (the name was "Places" in 0.550–0.551); the
        // phone keeps the person's own settings for the channel.
        mgr.createNotificationChannel(
            android.app.NotificationChannel(CHANNEL_ID, "Family map", android.app.NotificationManager.IMPORTANCE_HIGH).apply {
                description = "When someone arrives at or leaves a place."
            },
        )
        // SOS (0.601): an alarm sound that rings through Do Not Disturb (once
        // the phone allows Kairos to; Share my location has the switch).
        mgr.createNotificationChannel(
            android.app.NotificationChannel(SOS_CHANNEL_ID, "SOS alerts", android.app.NotificationManager.IMPORTANCE_HIGH).apply {
                description = "When someone in the family asks for help."
                setSound(
                    android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM),
                    android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ALARM).build(),
                )
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 800, 400, 800, 400, 800)
                setBypassDnd(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            },
        )
    }

    internal const val SOS_CHANNEL_ID = "sos_alerts"

    internal fun show(
        context: Context,
        id: String,
        title: String,
        body: String,
        link: String?,
        kind: String = "places",
        /** The person it's about, round (0.631). */
        largeIcon: android.graphics.Bitmap? = null,
    ) {
        ensureChannel(context)
        if (!Notifications.hasPermission(context)) return
        val open = when {
            kind == "sos" && link != null && link.contains("sos=") -> "sos:" + link.substringAfter("sos=").substringBefore("&")
            link == null -> "home"
            link.startsWith("/places") -> "places"
            link.startsWith("/tasks") -> "tasks"
            link.startsWith("/money") -> "money"
            link.startsWith("/exercise") -> "workouts"
            link.startsWith("/chores") -> "chores"
            else -> "home"
        }
        val channel = when (kind) {
            "sos" -> SOS_CHANNEL_ID
            "places", "safety", "test" -> CHANNEL_ID
            else -> UPDATES_CHANNEL_ID
        }
        val tap = android.content.Intent(context, com.kairos.app.MainActivity::class.java).apply {
            addFlags(android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(Notifications.EXTRA_OPEN, open)
        }
        val notifId = ("push$id").hashCode()
        val pi = android.app.PendingIntent.getActivity(
            context,
            notifId,
            tap,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setLargeIcon(largeIcon)
            .setContentTitle(title)
            .setContentText(body.ifBlank { null })
            .setAutoCancel(true)
            .setContentIntent(pi)
            .setPriority(if (kind == "sos") NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_HIGH)
            .setCategory(if (kind == "sos") NotificationCompat.CATEGORY_ALARM else null)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(notifId, n) }
    }
}

/** Asks the server how it pushes, starts Firebase and registers this phone. */
class PushSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result =
        if (Push.configure(applicationContext)) Result.success() else Result.retry()
}

/** Collects the inbox and shows each notification once. */
class InboxWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val repo = (applicationContext as? com.kairos.app.KairosApp)?.container?.sessionRepository ?: return Result.retry()
        // Up to 4 pages of 50 (0.643.5); each shown, then confirmed, so one
        // lost on the way is handed over again rather than gone.
        repeat(4) {
            val messages = repo.takePushInboxFromBackground() ?: return if (runAttemptCount < 5) Result.retry() else Result.failure()
            for (m in messages) {
                val face = m.about?.let { runCatching { NotifyFace.of(applicationContext, it) }.getOrNull() }
                Push.show(applicationContext, id = m.id, title = m.title, body = m.body, link = m.link, kind = m.kind, largeIcon = face)
            }
            repo.ackPushInboxFromBackground(messages.map { it.id })
            if (messages.size < 50) return Result.success()
        }
        return Result.success()
    }

    override suspend fun getForegroundInfo(): androidx.work.ForegroundInfo {
        // Expedited work on Android 11 and older runs as a short foreground job.
        val n = NotificationCompat.Builder(applicationContext, Push.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Checking for updates")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
        return androidx.work.ForegroundInfo(990431, n)
    }
}

/** Firebase delivery: "inbox" = collect notifications; "sync" = something
 *  changed on the server (an event, a task), so reschedule reminders and
 *  refresh open screens now rather than at the next 2-hourly check; "live" =
 *  someone has Family map open, so Share my location goes live for a few
 *  minutes (v0.596; 3 minutes per ping from v0.597). A new token is re-registered. */
class KairosMessagingService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        when (message.data["k"]) {
            "inbox" -> Push.checkNow(applicationContext)
            "live" -> com.kairos.app.data.share.ShareLocation.goLive(applicationContext)
            // SOS (0.601): a parent kept the search going, or ended it.
            "sos" -> when (message.data["a"]) {
                "extend" -> com.kairos.app.data.share.Sos.extend(applicationContext, message.data["until"]?.toLongOrNull())
                "end" -> com.kairos.app.data.share.Sos.finish(applicationContext)
            }
            // A parent set off the alarm on this phone to find it (0.601).
            "alarm" -> if (message.data["stop"] == "1") {
                com.kairos.app.data.share.Alarm.stop(applicationContext)
            } else {
                com.kairos.app.data.share.Alarm.start(applicationContext, (message.data["fx"] ?: "siren").split(",").map { it.trim() }.toSet())
            }
            "sync" -> {
                com.kairos.app.data.notifications.NotificationWorker.enqueueOnce(applicationContext)
                (applicationContext as? com.kairos.app.KairosApp)?.container?.syncManager?.remoteChanged()
            }
        }
    }

    override fun onNewToken(token: String) {
        Push.sync(applicationContext)
    }
}
