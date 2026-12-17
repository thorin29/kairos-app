package com.kairos.app.data.share

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.TriggerEvent
import android.hardware.TriggerEventListener
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.location.LocationRequest
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.kairos.app.KairosApp
import com.kairos.app.MainActivity
import com.kairos.app.R
import com.kairos.app.data.notifications.Notifications
import com.kairos.app.data.remote.dto.AppPointDto
import com.kairos.app.ui.workout.ActivityTrack
import com.kairos.app.ui.workout.TrackPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/*
 * Share my location (v0.594): the phone sends its own location to Family map,
 * no Home Assistant needed. A location foreground service — the quiet
 * "Sharing location with family" notification is what keeps Android from
 * throttling it — that starts again after a restart.
 *
 * How hard it looks (v0.595, ShareMode): in a quiet zone (Home, a gym — any
 * zone not set to track inside) the GPS is off and a check-in goes every 30
 * minutes; it wakes when the zone's Wi-Fi drops, or steps or the motion
 * sensor say something moved, and only counts as gone once a fix lands
 * outside the circle. Stopped anywhere else: a fix every 5 minutes, and
 * pacing about inside doesn't wake it — that needs a fix 40 m away. On foot
 * outside: a fix every 10 s, sent every minute (every 30 s in a zone set to
 * track inside). Driving: a fix every 50 m, batched so the phone sleeps in
 * between. A walk that leaves a quiet zone and carries on 10 minutes asks
 * "Walking? Save it as a workout".
 *
 * Live (v0.596): while anyone has Family map open, the server pings the
 * phone ({k: "live"}) every 90 s or so; each ping keeps it live 3 minutes
 * (v0.597), sending every 10 s with a fix every 5 s on the move (30 s
 * stopped; none needed in a quiet zone, where a fresh check-in goes at once
 * — and the server doesn't ping someone resting in one). Passive fixes — ones other apps asked for — are
 * taken for free at any time.
 */

internal data class ShareStatus(
    val on: Boolean = false,
    val mode: ShareMode = ShareMode.CHECK,
    val activity: ShareActivity = ShareActivity.STILL,
    val stepsPerMin: Int = 0,
    val mph: Int? = null,
    /** The quiet zone it's resting in, as the phone sees it. */
    val quietZone: String? = null,
    /** The newest point's zone, as the server placed it. */
    val zone: String? = null,
    val unsent: Int = 0,
    val lastSentAt: Long? = null,
    val lastFixAt: Long? = null,
    val hasStepSensor: Boolean = true,
    /** Someone has Family map open: sending every 10 s (v0.596). */
    val live: Boolean = false,
    /** Seen while driving: fixes handed over in batches (null = not known yet). */
    val batching: Boolean? = null,
    val batchSize: Int = 0,
    val error: String? = null,
)

/** The setup items on the Share my location page. */
internal data class ShareChecks(
    val locationAllTime: Boolean,
    val locationWhileUsing: Boolean,
    val battery: Boolean,
    val notifications: Boolean,
    val activity: Boolean,
) {
    val ready: Boolean get() = locationAllTime && battery && notifications && activity
}

internal object ShareLocation {
    private val _status = MutableStateFlow(ShareStatus())
    val status: StateFlow<ShareStatus> = _status.asStateFlow()

    private const val PREFS = "share_location"
    private val json = Json { ignoreUnknownKeys = true }
    private val fileLock = Mutex()
    private val zonesSer = ListSerializer(ShareZone.serializer())

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun buffer(context: Context) = File(context.filesDir, "share-points.jsonl")

    fun enabled(context: Context): Boolean = prefs(context).getBoolean("on", false)

    fun checks(context: Context): ShareChecks {
        val granted = { p: String -> ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED }
        val fine = granted(Manifest.permission.ACCESS_FINE_LOCATION)
        val background = if (Build.VERSION.SDK_INT >= 29) granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION) else fine
        val power = context.getSystemService(PowerManager::class.java)
        val battery = power?.isIgnoringBatteryOptimizations(context.packageName) ?: true
        // No step detector on this phone: nothing to allow.
        val activity = Build.VERSION.SDK_INT < 29 || !hasStepSensor(context) || granted(Manifest.permission.ACTIVITY_RECOGNITION)
        return ShareChecks(
            locationAllTime = fine && background,
            locationWhileUsing = fine,
            battery = battery,
            notifications = Notifications.hasPermission(context),
            activity = activity,
        )
    }

    fun hasStepSensor(context: Context): Boolean =
        context.getSystemService(SensorManager::class.java)?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) != null

    /** Turn sharing on (only when every check passes) or off. */
    fun setOn(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean("on", on).putBoolean("reported_permission", false).apply()
        if (on) start(context) else stop(context)
        // Off on a child's phone: the parents hear at once (0.600).
        report(context, on = on, reason = "off")
    }

    /** At app start, after a restart, after an update: carry on if it was on. */
    fun restore(context: Context) {
        // An SOS still running (a restart mid-search): carry on with it.
        if (Sos.active(context) != null && checks(context).locationWhileUsing) {
            Sos.holdBaro(context)
            runCatching { ContextCompat.startForegroundService(context, Intent(context, ShareService::class.java).setAction(ShareService.ACTION_SOS)) }
        }
        if (!enabled(context)) return
        val c = checks(context)
        val p = prefs(context)
        // Location (or "all the time") taken away in Android's settings: it
        // can't run (or start after a restart). Tell the parents once.
        if (!c.locationAllTime) {
            if (!p.getBoolean("reported_permission", false)) {
                p.edit().putBoolean("reported_permission", true).apply()
                report(context, on = false, reason = "permission")
            }
        } else if (p.getBoolean("reported_permission", false)) {
            p.edit().putBoolean("reported_permission", false).apply()
            report(context, on = true, reason = "permission")
        }
        if (!c.locationWhileUsing) return
        start(context)
    }

    /** Through WorkManager (0.643.7): waits for a network and retries, so a
     *  switch-off on a bad signal or before the network is up after a restart
     *  still reaches the family. The newest switch replaces one not yet sent. */
    private fun report(context: Context, on: Boolean, reason: String) {
        ReportSharingWorker.enqueue(context, on = on, reason = reason)
    }

    private fun start(context: Context) {
        _status.value = _status.value.copy(on = true, error = null)
        runCatching { ContextCompat.startForegroundService(context, Intent(context, ShareService::class.java)) }
            .onFailure { _status.value = _status.value.copy(error = "Couldn't start: ${it.message ?: "unknown"}") }
    }

    /** Family map is open somewhere (push {k: "live"}): go live for a few minutes. */
    fun goLive(context: Context) {
        if (!enabled(context) || !checks(context).locationWhileUsing) return
        runCatching {
            ContextCompat.startForegroundService(context, Intent(context, ShareService::class.java).setAction(ShareService.ACTION_LIVE))
        }
    }

    private fun stop(context: Context) {
        _status.value = _status.value.copy(on = false)
        context.stopService(Intent(context, ShareService::class.java))
    }

    internal fun update(f: (ShareStatus) -> ShareStatus) {
        _status.value = f(_status.value)
    }

    /** Zones as last fetched (kept for a restart with no signal). */
    internal fun zones(context: Context): List<ShareZone> =
        prefs(context).getString("zones", null)?.let { runCatching { json.decodeFromString(zonesSer, it) }.getOrNull() } ?: emptyList()

    /** Fetch the zones placed in Kairos; keeps the old list when it can't. */
    internal suspend fun refreshZones(context: Context): List<ShareZone> {
        val repo = (context.applicationContext as KairosApp).container.sessionRepository
        val fresh = runCatching { repo.appZones() }.getOrNull() ?: return zones(context)
        val list = fresh.map {
            ShareZone(name = it.name, lat = it.lat, lng = it.lng, radiusM = it.radiusM, wifi = it.wifi, trackInside = it.trackInside)
        }
        prefs(context).edit().putString("zones", json.encodeToString(zonesSer, list)).apply()
        return list
    }

    internal suspend fun add(context: Context, p: AppPointDto) = fileLock.withLock {
        runCatching {
            val f = buffer(context)
            f.appendText(json.encodeToString(AppPointDto.serializer(), p) + "\n")
            // Capped (0.643.6): a phone that can't send (server gone, device
            // revoked) keeps the newest 5,000 points, not an ever-growing file
            // that each send reads whole.
            if (f.length() > BUFFER_TRIM_BYTES) {
                val keep = f.readLines().takeLast(BUFFER_KEEP)
                f.writeText(keep.joinToString("\n", postfix = "\n"))
            }
        }
        _status.value = _status.value.copy(unsent = _status.value.unsent + 1)
    }

    private const val BUFFER_TRIM_BYTES = 2_000_000L
    private const val BUFFER_KEEP = 5_000

    /**
     * The phone changed person or server (0.643.6): sharing off without
     * telling anyone (the old sign-in is gone), and the points still waiting
     * deleted, so one person's trail is never sent as another's.
     */
    suspend fun resetForNewOwner(context: Context) {
        prefs(context).edit().putBoolean("on", false).apply()
        stop(context)
        fileLock.withLock { runCatching { buffer(context).delete() } }
        _status.value = _status.value.copy(unsent = 0)
    }

    /** One send at a time (0.643.6): on a weak signal the next tick used to
     *  start another while one was still waiting, sending the same points
     *  two to four times. */
    private val flushing = Mutex()

    /** Send what's waiting, 500 at a time; keeps what didn't go. */
    internal suspend fun flush(context: Context) {
        if (!flushing.tryLock()) return
        try {
            flushNow(context)
        } finally {
            flushing.unlock()
        }
    }

    private suspend fun flushNow(context: Context) {
        val repo = (context.applicationContext as KairosApp).container.sessionRepository
        while (true) {
            val batch = fileLock.withLock { read(context).take(500) }
            if (batch.isEmpty()) return
            val res = runCatching { repo.sendAppPoints(batch) }
            val sent = res.getOrNull()
            // Taken off Family map (0.643.7): the server keeps nothing, so the
            // GPS stops instead of running all day for no one.
            if ((res.exceptionOrNull() as? com.kairos.app.data.remote.ApiException)?.error is com.kairos.app.data.remote.ApiError.Forbidden) {
                notOnMap(context)
                return
            }
            if (sent == null) {
                _status.value = _status.value.copy(error = res.exceptionOrNull()?.message?.let { "Not sent: $it" } ?: "Not sent")
                return
            }
            fileLock.withLock {
                val times = batch.map { it.t }.toSet()
                val left = read(context).filterNot { it.t in times }
                write(context, left)
                _status.value = _status.value.copy(unsent = left.size, lastSentAt = System.currentTimeMillis(), zone = sent.zone, error = null)
            }
        }
    }

    /** Off here, the unsent points dropped, and the reason shown. The family
     *  isn't told it was switched off: no one chose to. */
    private suspend fun notOnMap(context: Context) {
        prefs(context).edit().putBoolean("on", false).apply()
        stop(context)
        fileLock.withLock { runCatching { buffer(context).delete() } }
        _status.value = _status.value.copy(on = false, unsent = 0, error = "Turned off: you're not on Family map")
    }

    private fun read(context: Context): List<AppPointDto> {
        val f = buffer(context)
        if (!f.exists()) return emptyList()
        return runCatching {
            f.readLines().mapNotNull { line ->
                if (line.isBlank()) null else runCatching { json.decodeFromString(AppPointDto.serializer(), line) }.getOrNull()
            }
        }.getOrDefault(emptyList())
    }

    private fun write(context: Context, list: List<AppPointDto>) {
        runCatching {
            buffer(context).writeText(list.joinToString("") { json.encodeToString(AppPointDto.serializer(), it) + "\n" })
        }
    }
}

/** The location sharing itself: GPS, steps, the motion sensor, Wi-Fi, and sending. */
class ShareService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loop: Job? = null

    @Volatile private var mode: ShareMode? = null
    private var zones: List<ShareZone> = emptyList()
    private var zonesAt = 0L
    private var quiet: ShareZone? = null
    /** Where it last settled; going somewhere means getting 40 m from here. */
    private var anchor: Location? = null
    private var lastMoveAt = 0L
    private var last: Location? = null
    private var restFrom: ShareMode = ShareMode.STOPPED
    private var checkUntil = 0L
    private var checkFixes = 0
    private var lastCheckAt = 0L
    private var lastPointAt = 0L
    /** The last fix sent (0.643), for thinning a drive. */
    private var lastSent: Location? = null
    private var lastFlushAt = 0L
    @Volatile private var flushNow = false

    // Steps
    private val stepTimes = ArrayDeque<Long>()
    private var stepsSincePoint = 0
    private var stepSensorOn = false

    // A walk that left a quiet zone, for "Save it as a workout".
    private var leftZoneAt = 0L
    private var footSince = 0L
    private var footFixes = 0
    private var otherFixes = 0
    private val footPoints = mutableListOf<TrackPoint>()
    private var footRunning = 0
    private var asked = false

    // Live, and what batching looks like.
    private var liveUntil = 0L
    private var inTracked = false
    private var deliveries = 0
    private var biggest = 0

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            noteDelivery(1)
            onFix(location)
        }

        // Several at once: the phone batched them.
        override fun onLocationChanged(locations: MutableList<Location>) {
            noteDelivery(locations.size)
            locations.sortedBy { it.time }.forEach { onFix(it) }
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit
        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit
    }

    // Fixes other apps asked for, free (v0.596).
    private val passive = LocationListener { loc: Location -> onPassive(loc) }

    private val steps = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val now = System.currentTimeMillis()
            synchronized(stepTimes) {
                stepTimes.addLast(now)
                while (stepTimes.isNotEmpty() && now - stepTimes.first() > 60_000) stepTimes.removeFirst()
                stepsSincePoint++
            }
            // Walking at home on its Wi-Fi changes nothing; elsewhere a steady
            // walk is worth a look.
            val m = mode
            if ((m == ShareMode.QUIET || m == ShareMode.STOPPED) && spm(now) >= 40 && !onQuietWifi()) startCheck(now)
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private val motion = object : TriggerEventListener() {
        override fun onTrigger(event: TriggerEvent?) {
            val m = mode
            if ((m == ShareMode.QUIET || m == ShareMode.STOPPED) && !onQuietWifi()) startCheck(System.currentTimeMillis())
            armMotion()
        }
    }

    private val wifiWatch = object : ConnectivityManager.NetworkCallback() {
        override fun onLost(network: Network) {
            // Off the zone's Wi-Fi: maybe leaving.
            if (mode == ShareMode.QUIET) startCheck(System.currentTimeMillis())
        }

        override fun onAvailable(network: Network) {
            // Back on a quiet zone's Wi-Fi: arrived.
            val z = ShareClassify.zoneOnWifi(currentWifi(), zones) ?: return
            if (mode != ShareMode.QUIET) rest(z, System.currentTimeMillis())
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val wantLive = intent?.action == ACTION_LIVE
        when (intent?.action) {
            ACTION_SAVE_WALK -> {
                saveWalk()
                return START_STICKY
            }
            ACTION_NOT_WALK -> {
                getSystemService(NotificationManager::class.java)?.cancel(ASK_ID)
                return START_STICKY
            }
            ACTION_SOS_END -> {
                sosBand = null
                if (!ShareLocation.enabled(this)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                mode?.let { applyRequest(it, System.currentTimeMillis()) }
                runCatching { getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, build()) }
                return START_STICKY
            }
        }
        val sosNow = Sos.active(this) != null
        if ((!ShareLocation.enabled(this) && !sosNow) || !ShareLocation.checks(this).locationWhileUsing) {
            stopSelf()
            return START_NOT_STICKY
        }
        ensureChannels(this)
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        runCatching { ServiceCompat.startForeground(this, NOTIFICATION_ID, build(), type) }
            .onFailure {
                ShareLocation.update { s -> s.copy(error = "Android didn't let it start: ${it.message ?: "unknown"}") }
                stopSelf()
                return START_NOT_STICKY
            }
        ShareLocation.update { it.copy(on = true, hasStepSensor = ShareLocation.hasStepSensor(this)) }
        if (mode == null) {
            zones = ShareLocation.zones(this)
            listenSteps()
            armMotion()
            watchWifi()
            listenPassive()
            val now = System.currentTimeMillis()
            // On a quiet zone's Wi-Fi: home already, no GPS needed.
            val z = ShareClassify.zoneOnWifi(currentWifi(), zones)
            if (z != null) rest(z, now) else startCheck(now, force = true)
        }
        if (wantLive) goLive(System.currentTimeMillis())
        // SOS (v0.601): the fast pattern straight away.
        if (sosNow) {
            sosBand = null
            mode?.let { applyRequest(it, System.currentTimeMillis()) }
            flushNow = true
        }
        if (loop == null) {
            loop = scope.launch {
                while (true) {
                    tick(System.currentTimeMillis())
                    delay(if (sosBand != null) 5_000 else 15_000)
                }
            }
        }
        return START_STICKY
    }

    private fun tick(now: Long) {
        // SOS: its own pace, and it ends when its time is up.
        val sos = Sos.active(this)
        if (sos == null && sosBand != null) {
            Sos.finish(this)
            return
        }
        if (sos != null) {
            Sos.send(this)
            val band = sosBandNow(now)
            if (band != sosBand) mode?.let { applyRequest(it, now) }
            val send = ShareClassify.sosEvery(now - sos.startedAt, sosMoving(now), Sos.battery(this)).second
            if (flushNow || now - lastFlushAt >= send) {
                flushNow = false
                lastFlushAt = now
                scope.launch {
                    ShareLocation.flush(this@ShareService)
                    Sos.update(this@ShareService)
                }
            }
            return
        }
        if (now - zonesAt > 6 * 60 * 60_000L) {
            zonesAt = now
            scope.launch {
                zones = ShareLocation.refreshZones(this@ShareService)
                // Already on a quiet zone's Wi-Fi: rest now.
                val z = ShareClassify.zoneOnWifi(currentWifi(), zones)
                if (z != null && mode != ShareMode.QUIET) rest(z, System.currentTimeMillis())
            }
        }
        val m = mode ?: return
        // A check that found nothing: back to resting.
        if (m == ShareMode.CHECK && now > checkUntil) {
            val z = quiet
            if (z != null) rest(z, now) else setMode(ShareMode.STOPPED, now)
        }
        // Driving goes by distance, so a parked car sends nothing: no move for
        // a while means stopped (or arrived in a quiet zone).
        if ((m == ShareMode.VEHICLE || m == ShareMode.ON_FOOT || m == ShareMode.MOVING) &&
            lastMoveAt > 0 && now - lastMoveAt >= ShareClassify.STOP_AFTER_MS + 60_000L
        ) {
            val l = last
            val z = l?.let { ShareClassify.quietZone(it.latitude, it.longitude, if (it.hasAccuracy()) it.accuracy.toDouble() else null, currentWifi(), zones, null) }
            if (z != null) rest(z, now) else {
                resetWalk()
                setMode(ShareMode.STOPPED, now)
                flushNow = true
            }
        }
        if (m == ShareMode.QUIET) {
            // A quiet zone without Wi-Fi to watch: look every 15 minutes.
            if (quiet?.wifi.isNullOrBlank() && now - lastCheckAt >= 15 * 60_000L) startCheck(now)
            // A check-in so Family map knows they're still there — sent at
            // once (0.603.3), not left for the send clock, which a Wi-Fi blip
            // can knock up to 30 min out of step.
            if (now - lastPointAt >= 30 * 60_000L) {
                stillHere(now)
                flushNow = true
            }
        }
        askAboutWalk(now)
        if (liveUntil != 0L && now > liveUntil) {
            liveUntil = 0L
            ShareLocation.update { it.copy(live = false) }
            mode?.let { applyRequest(it, now) }
        }
        val every = mode?.let { ShareClassify.sendEvery(it, liveUntil > now, inTracked) } ?: 60_000L
        if (flushNow || now - lastFlushAt >= every) {
            flushNow = false
            lastFlushAt = now
            scope.launch { ShareLocation.flush(this@ShareService) }
        }
    }

    /** Family map is open: 3 minutes of fresh positions per ping. */
    private fun goLive(now: Long) {
        val was = liveUntil > now
        liveUntil = now + LIVE_FOR_MS
        ShareLocation.update { it.copy(live = true) }
        if (was) return
        val m = mode ?: return
        if (m == ShareMode.QUIET) stillHere(now) else applyRequest(m, now)
        flushNow = true
    }

    private fun noteDelivery(size: Int) {
        // Only tells anything while batching is asked for.
        if (mode != ShareMode.VEHICLE || liveUntil > System.currentTimeMillis()) return
        deliveries++
        if (size > biggest) biggest = size
        val seen = ShareClassify.batchingSeen(deliveries, biggest)
        if (seen != null) ShareLocation.update { it.copy(batching = seen, batchSize = biggest) }
    }

    private fun onPassive(loc: Location) {
        when (mode) {
            ShareMode.QUIET -> {
                // Another app's fix says they're out of the zone: check.
                val acc = if (loc.hasAccuracy()) loc.accuracy.toDouble() else null
                if ((acc ?: 999.0) <= 50.0 &&
                    ShareClassify.quietZone(loc.latitude, loc.longitude, acc, currentWifi(), zones, quiet?.name) == null
                ) {
                    startCheck(System.currentTimeMillis())
                }
            }
            ShareMode.STOPPED -> onFix(loc)
            else -> Unit
        }
    }

    private fun spm(now: Long): Int = synchronized(stepTimes) { ShareClassify.stepsPerMin(stepTimes.toList(), now).toInt() }

    private fun onQuietWifi(): Boolean = quiet != null && ShareClassify.zoneOnWifi(currentWifi(), zones)?.name == quiet?.name

    /** Something moved: look closely for up to 2 minutes. */
    private fun startCheck(now: Long, force: Boolean = false) {
        if (!force && now - lastCheckAt < 2 * 60_000L) return
        val m = mode
        if (m == ShareMode.CHECK) return
        lastCheckAt = now
        restFrom = if (m == ShareMode.QUIET) ShareMode.QUIET else ShareMode.STOPPED
        checkUntil = now + ShareClassify.CHECK_FOR_MS
        checkFixes = 0
        setMode(ShareMode.CHECK, now)
    }

    /** Settled in a quiet zone: GPS off. */
    private fun rest(z: ShareZone, now: Long) {
        val arriving = quiet?.name != z.name || mode != ShareMode.QUIET
        quiet = z
        resetWalk()
        setMode(ShareMode.QUIET, now)
        if (arriving) {
            stillHere(now)
            flushNow = true
        }
    }

    private fun onFix(loc: Location) {
        if (loc.hasAccuracy() && loc.accuracy > 150f) return
        val now = System.currentTimeMillis()
        val t = loc.time.takeIf { it > 0 } ?: now
        val prev = last
        // SOS: every fix goes; movement switches the pace.
        if (Sos.active(this) != null) {
            if (prev != null && loc.distanceTo(prev) > 8f) {
                sosMovedAt = now
                com.kairos.app.ui.workout.Baro.noteMove(t)
            }
            com.kairos.app.ui.workout.Baro.noteGps(loc)
            last = loc
            val sp = if (loc.hasSpeed()) loc.speed.toDouble() else null
            val act = ShareClassify.activity(spm(now).toDouble(), sp, stepSensorOn)
            record(loc, t, sp, act, currentWifi())
            if (sosBandNow(now) != sosBand) mode?.let { applyRequest(it, now) }
            return
        }
        // Worked out from the last fix only when both are sharp and at least
        // 10 s apart (0.605.5): a fuzzy fix 130 m off and a good one 3 s later
        // made "100 mph" and called a parked phone driving.
        val speed: Double? = when {
            loc.hasSpeed() -> loc.speed.toDouble()
            prev != null && t - prev.time >= 10_000 &&
                loc.hasAccuracy() && loc.accuracy <= 20f && prev.hasAccuracy() && prev.accuracy <= 20f ->
                loc.distanceTo(prev) / ((t - prev.time) / 1000.0)
            else -> null
        }
        last = loc
        val acc = if (loc.hasAccuracy()) loc.accuracy.toDouble() else null
        val perMin = spm(now)
        val act = ShareClassify.activity(perMin.toDouble(), speed, stepSensorOn)
        val wifi = currentWifi()
        val inZone = ShareClassify.quietZone(loc.latitude, loc.longitude, acc, wifi, zones, quiet?.name)
        val a = anchor
        val moved = a == null || loc.distanceTo(a) > ShareClassify.MOVED_M
        inTracked = ShareClassify.inTrackedZone(loc.latitude, loc.longitude, zones)
        ShareLocation.update { it.copy(activity = act, stepsPerMin = perMin, mph = speed?.let { v -> (v * 2.23694).toInt() }, lastFixAt = now) }

        when (mode) {
            ShareMode.CHECK -> {
                checkFixes++
                if (liveUntil > now) record(loc, t, speed, act, wifi)
                val z = quiet
                if (z != null) {
                    if (inZone == null) {
                        // Out of the zone: gone.
                        quiet = null
                        leftZoneAt = t
                        anchor = loc
                        lastMoveAt = t
                        setMode(ShareClassify.movingMode(act), now)
                        record(loc, t, speed, act, wifi)
                        flushNow = true
                    } else if (checkFixes >= 2 && (acc ?: 999.0) <= 60.0) {
                        rest(inZone, now)
                    }
                } else if (inZone != null) {
                    rest(inZone, now)
                } else if (moved && (acc ?: 999.0) <= 50.0 && a != null && isRealMove(loc, a, perMin)) {
                    anchor = loc
                    lastMoveAt = t
                    setMode(ShareClassify.movingMode(act), now)
                    record(loc, t, speed, act, wifi)
                    flushNow = true
                } else {
                    if (a == null && (acc ?: 999.0) <= 50.0) anchor = loc
                    // Three sharp fixes and nowhere new: it was pacing about.
                    if (checkFixes >= 3 && (acc ?: 999.0) <= 30.0) {
                        record(heldAt(loc, anchor), t, 0.0, ShareActivity.STILL, wifi)
                        setMode(ShareMode.STOPPED, now)
                    }
                }
            }
            ShareMode.ON_FOOT, ShareMode.VEHICLE, ShareMode.MOVING -> {
                // A drive nobody is watching keeps only the fixes that shape
                // its path (0.643); everything else is recorded as before.
                val kept = lastSent
                val thin = mode == ShareMode.VEHICLE && liveUntil <= now
                if (!thin ||
                    ShareClassify.keepDriveFix(
                        sinceKeptMs = kept?.let { t - it.time },
                        metresFromKept = kept?.let { loc.distanceTo(it).toDouble() } ?: 0.0,
                        bearing = if (loc.hasBearing()) loc.bearing.toDouble() else null,
                        keptBearing = kept?.takeIf { it.hasBearing() }?.bearing?.toDouble(),
                        speed = speed,
                    )
                ) {
                    record(loc, t, speed, act, wifi)
                }
                if (moved && (acc ?: 999.0) <= 50.0) {
                    anchor = loc
                    lastMoveAt = t
                }
                trackWalk(loc, t, act, acc)
                val want = ShareClassify.movingMode(act)
                if (act != ShareActivity.STILL && want != mode) setMode(want, now)
                if (inZone != null && (ShareClassify.zoneOnWifi(wifi, zones) != null || t - lastMoveAt >= 2 * 60_000L)) {
                    rest(inZone, now)
                } else if (t - lastMoveAt >= ShareClassify.STOP_AFTER_MS) {
                    resetWalk()
                    setMode(ShareMode.STOPPED, now)
                    flushNow = true
                }
            }
            ShareMode.STOPPED -> {
                if (inZone != null) {
                    record(loc, t, speed, act, wifi)
                    rest(inZone, now)
                } else if (moved && (acc ?: 999.0) <= 50.0 && a != null && isRealMove(loc, a, perMin)) {
                    record(loc, t, speed, act, wifi)
                    anchor = loc
                    lastMoveAt = t
                    setMode(ShareClassify.movingMode(act), now)
                } else {
                    if (a == null && (acc ?: 999.0) <= 50.0) anchor = loc
                    // Hold the spot (0.630): the stop's own point, one every 5
                    // minutes (every fix while someone has the map open), not
                    // each fix: other apps' fixes arrive about every minute and
                    // indoor drift wandered 30-80 m.
                    val due = liveUntil > now || now - lastPointAt >= ShareMode.STOPPED.everyMs - 15_000L
                    if (due) record(heldAt(loc, anchor), t, 0.0, ShareActivity.STILL, wifi)
                }
            }
            ShareMode.QUIET, null -> Unit
        }
    }

    /**
     * Real movement out of a stop (0.630), not indoor drift: steps (20+ a
     * minute), the phone's own measured speed (walking pace or more), or a
     * jump past [ShareClassify.HOLD_M]. Drift of 30-80 m with none of these
     * stays put.
     */
    private fun isRealMove(loc: Location, from: Location, perMin: Int): Boolean =
        perMin >= 20 ||
            (loc.hasSpeed() && loc.speed >= 1.2f) ||
            loc.distanceTo(from) > ShareClassify.HOLD_M

    /** This fix moved to the stop's spot (0.630), keeping its time and fuzz. */
    private fun heldAt(loc: Location, spot: Location?): Location =
        if (spot == null) loc else Location(loc).apply {
            latitude = spot.latitude
            longitude = spot.longitude
            removeSpeed()
            removeBearing()
        }

    private fun record(loc: Location, t: Long, speed: Double?, act: ShareActivity, wifi: String?) {
        val counted = synchronized(stepTimes) { stepsSincePoint.also { stepsSincePoint = 0 } }
        lastPointAt = System.currentTimeMillis()
        lastSent = Location(loc).apply { time = t }
        val point = AppPointDto(
            t = t,
            lat = loc.latitude,
            lng = loc.longitude,
            acc = if (loc.hasAccuracy()) loc.accuracy.toDouble() else null,
            // Only the phone's own measured speed goes to the server (0.605.3):
            // one worked out from the jump since the last fix turned a bad fix
            // into "100 mph". The worked-out one still helps decide walking
            // or driving here.
            speed = if (loc.hasSpeed()) loc.speed.toDouble() else null,
            course = if (loc.hasBearing()) loc.bearing.toDouble() else null,
            alt = if (loc.hasAltitude()) loc.altitude else null,
            bat = battery(),
            steps = if (stepSensorOn) counted else null,
            act = act.wire,
            wifi = wifi,
        )
        scope.launch { ShareLocation.add(this@ShareService, point) }
    }

    /** "Still here" from the last spot (or the zone's centre), no GPS. */
    private fun stillHere(now: Long) {
        val l = last
        val z = quiet
        val lat = if (z != null && (l == null || ShareClassify.metres(l.latitude, l.longitude, z.lat, z.lng) > z.radiusM)) z.lat else l?.latitude
        val lng = if (z != null && (l == null || ShareClassify.metres(l.latitude, l.longitude, z.lat, z.lng) > z.radiusM)) z.lng else l?.longitude
        if (lat == null || lng == null) return
        val counted = synchronized(stepTimes) { stepsSincePoint.also { stepsSincePoint = 0 } }
        lastPointAt = now
        val point = AppPointDto(
            t = now,
            lat = lat,
            lng = lng,
            acc = l?.takeIf { it.hasAccuracy() }?.accuracy?.toDouble(),
            speed = 0.0,
            bat = battery(),
            steps = if (stepSensorOn) counted else null,
            act = ShareActivity.STILL.wire,
            wifi = currentWifi(),
        )
        ShareLocation.update { it.copy(activity = ShareActivity.STILL) }
        scope.launch { ShareLocation.add(this@ShareService, point) }
    }

    // --- A walk that left a quiet zone -------------------------------------

    private fun trackWalk(loc: Location, t: Long, act: ShareActivity, acc: Double?) {
        val onFoot = act == ShareActivity.WALKING || act == ShareActivity.RUNNING
        if (onFoot) {
            // Only a walk that began within 3 minutes of leaving a quiet zone.
            if (footSince == 0L) {
                if (leftZoneAt == 0L || t - leftZoneAt > 3 * 60_000L) return
                footSince = leftZoneAt
            }
            footFixes++
            if (act == ShareActivity.RUNNING) footRunning++
            if ((acc ?: 999.0) <= 30.0) footPoints.add(TrackPoint(lat = loc.latitude, lng = loc.longitude, t = t))
        } else if (footSince != 0L && act != ShareActivity.STILL) {
            otherFixes++
            // In a car now: not a walk.
            if (otherFixes >= 3 && otherFixes > footFixes / 4) resetWalk()
        }
    }

    private fun resetWalk() {
        leftZoneAt = 0L
        footSince = 0L
        footFixes = 0
        otherFixes = 0
        footRunning = 0
        footPoints.clear()
        asked = false
    }

    private fun askAboutWalk(now: Long) {
        if (asked || footSince == 0L || now - footSince < 10 * 60_000L || footFixes < 20) return
        if (ActivityTrack.session.value != null) return
        asked = true
        if (!Notifications.hasPermission(this)) return
        val run = footRunning * 2 > footFixes
        val b = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(this, ASK_CHANNEL) else Notification.Builder(this))
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(if (run) "Running?" else "Walking?")
            .setContentText("Save it as a workout")
            .setAutoCancel(true)
            .addAction(Notification.Action.Builder(null as android.graphics.drawable.Icon?, if (run) "Save run" else "Save walk", self(ACTION_SAVE_WALK, 1)).build())
            .addAction(Notification.Action.Builder(null as android.graphics.drawable.Icon?, "No", self(ACTION_NOT_WALK, 2)).build())
        getSystemService(NotificationManager::class.java)?.notify(ASK_ID, b.build())
    }

    /** "Save walk": a tracked walk from when they left, with the path so far. */
    private fun saveWalk() {
        getSystemService(NotificationManager::class.java)?.cancel(ASK_ID)
        if (footSince == 0L || ActivityTrack.session.value != null) return
        val kind = if (footRunning * 2 > footFixes) "run" else "walk"
        ActivityTrack.startFrom(this, kind, footSince, footPoints.toList())
        resetWalk()
        asked = true
    }

    // --- GPS, sensors, Wi-Fi ----------------------------------------------

    private fun setMode(next: ShareMode, now: Long) {
        if (next == mode) return
        mode = next
        if (next != ShareMode.QUIET) quiet = if (next == ShareMode.CHECK) quiet else null
        ShareLocation.update { it.copy(mode = next, quietZone = quiet?.name) }
        if (next == ShareMode.VEHICLE) {
            deliveries = 0
            biggest = 0
        }
        applyRequest(next, now)
        if (next == ShareMode.CHECK) checkUntil = maxOf(checkUntil, now + ShareClassify.CHECK_FOR_MS)
    }

    // SOS pace: which [fix, send] band it's in, and when it last moved.
    private var sosBand: Pair<Long, Long>? = null
    private var sosMovedAt = 0L

    private fun sosMoving(now: Long): Boolean = now - sosMovedAt < 60_000L || spm(now) >= 20

    private fun sosBandNow(now: Long): Pair<Long, Long>? {
        val s = Sos.active(this) ?: return null
        return ShareClassify.sosEvery(now - s.startedAt, sosMoving(now), Sos.battery(this))
    }

    /** Ask the phone for fixes to suit the mode (and live, and SOS). */
    @SuppressLint("MissingPermission")
    private fun applyRequest(m: ShareMode, now: Long) {
        val lm = getSystemService(LocationManager::class.java) ?: return
        runCatching { lm.removeUpdates(listener) }
        val band = sosBandNow(now)
        sosBand = band
        val live = liveUntil > now || band != null
        val every = band?.first ?: if (live) ShareClassify.liveEvery(m) else m.everyMs
        if (every <= 0L) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
        // Only a drive is batched: fixes taken on time, handed over every
        // couple of minutes so the phone sleeps in between. Never while live.
        val batch = if (m == ShareMode.VEHICLE && !live) m.sendEveryMs else 0L
        if (band != null) runCatching { getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, build()) }
        val minDist = if (live) 0f else m.minDistanceM
        if (Build.VERSION.SDK_INT >= 31 && lm.hasProvider(LocationManager.FUSED_PROVIDER)) {
            val req = LocationRequest.Builder(every)
                .setQuality(if (m == ShareMode.STOPPED && !live) LocationRequest.QUALITY_BALANCED_POWER_ACCURACY else LocationRequest.QUALITY_HIGH_ACCURACY)
                .setMinUpdateIntervalMillis(every / 2)
                .setMinUpdateDistanceMeters(minDist)
                .setMaxUpdateDelayMillis(batch)
                .build()
            runCatching { lm.requestLocationUpdates(LocationManager.FUSED_PROVIDER, req, mainExecutor, listener) }
        } else {
            runCatching { lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, every, minDist, listener, Looper.getMainLooper()) }
            if (lm.allProviders.contains(LocationManager.NETWORK_PROVIDER)) {
                runCatching { lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, every, minDist, listener, Looper.getMainLooper()) }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun listenPassive() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
        val lm = getSystemService(LocationManager::class.java) ?: return
        runCatching { lm.requestLocationUpdates(LocationManager.PASSIVE_PROVIDER, 60_000L, 0f, passive, Looper.getMainLooper()) }
    }

    private fun listenSteps() {
        if (Build.VERSION.SDK_INT >= 29 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val sm = getSystemService(SensorManager::class.java) ?: return
        val sensor = sm.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) ?: return
        stepSensorOn = runCatching { sm.registerListener(steps, sensor, SensorManager.SENSOR_DELAY_NORMAL) }.getOrDefault(false)
    }

    private fun armMotion() {
        val sm = getSystemService(SensorManager::class.java) ?: return
        val sensor = sm.getDefaultSensor(Sensor.TYPE_SIGNIFICANT_MOTION) ?: return
        runCatching { sm.requestTriggerSensor(motion, sensor) }
    }

    private fun watchWifi() {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return
        val req = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
        runCatching { cm.registerNetworkCallback(req, wifiWatch) }
    }

    @Suppress("DEPRECATION")
    private fun currentWifi(): String? {
        val wm = applicationContext.getSystemService(WifiManager::class.java) ?: return null
        val ssid = runCatching { wm.connectionInfo?.ssid }.getOrNull() ?: return null
        val clean = ssid.trim().removeSurrounding("\"")
        return clean.takeIf { it.isNotBlank() && it != "<unknown ssid>" && it.length <= 64 }
    }

    private fun battery(): Int? =
        getSystemService(BatteryManager::class.java)?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 }

    private fun self(action: String, code: Int): PendingIntent =
        PendingIntent.getService(
            this,
            41130 + code,
            Intent(this, ShareService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun open(): PendingIntent =
        PendingIntent.getActivity(
            this,
            41120,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(Notifications.EXTRA_OPEN, "share-location"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun build(): Notification =
        (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(this, CHANNEL_ID) else Notification.Builder(this))
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(if (Sos.active(this) != null) "SOS on · sending your location" else "Sharing location with family")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setContentIntent(open())
            .build()

    override fun onDestroy() {
        runCatching { getSystemService(LocationManager::class.java)?.removeUpdates(listener) }
        runCatching { getSystemService(LocationManager::class.java)?.removeUpdates(passive) }
        runCatching { getSystemService(SensorManager::class.java)?.unregisterListener(steps) }
        runCatching {
            val sm = getSystemService(SensorManager::class.java)
            sm?.getDefaultSensor(Sensor.TYPE_SIGNIFICANT_MOTION)?.let { sm.cancelTriggerSensor(motion, it) }
        }
        runCatching { getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(wifiWatch) }
        val ctx = applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { ShareLocation.flush(ctx) }
        scope.cancel()
        ShareLocation.update { it.copy(on = false) }
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "share_location"
        private const val ASK_CHANNEL = "share_walk_ask"
        private const val NOTIFICATION_ID = 4112
        private const val ASK_ID = 4113
        internal const val ACTION_SAVE_WALK = "com.kairos.app.share.SAVE_WALK"
        internal const val ACTION_NOT_WALK = "com.kairos.app.share.NOT_WALK"
        internal const val ACTION_LIVE = "com.kairos.app.share.LIVE"
        internal const val ACTION_SOS = "com.kairos.app.share.SOS"
        internal const val ACTION_SOS_END = "com.kairos.app.share.SOS_END"
        /** How long one "live" ping lasts; the server repeats them every
         *  ~90 s while the map is open. */
        private const val LIVE_FOR_MS = 3 * 60_000L

        private fun ensureChannels(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val mgr = context.getSystemService(NotificationManager::class.java) ?: return
            if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
                mgr.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "Sharing location", NotificationManager.IMPORTANCE_MIN).apply {
                        description = "Shown while this phone shares its location with the family."
                        setShowBadge(false)
                    },
                )
            }
            if (mgr.getNotificationChannel(ASK_CHANNEL) == null) {
                mgr.createNotificationChannel(
                    NotificationChannel(ASK_CHANNEL, "Walk questions", NotificationManager.IMPORTANCE_DEFAULT).apply {
                        description = "\"Walking? Save it as a workout\""
                    },
                )
            }
        }
    }
}
