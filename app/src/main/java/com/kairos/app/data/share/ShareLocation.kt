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
import kotlinx.serialization.json.Json
import java.io.File

/*
 * Share my location (v0.594): the phone sends its own location to Family map,
 * no Home Assistant needed. A location foreground service — the quiet
 * "Sharing location with family" notification is what keeps Android from
 * throttling it — that starts again after a restart. A fix every 10 seconds
 * on the move, every minute once still, every 5 minutes once settled, woken
 * early by steps or the significant-motion sensor. Points wait on the phone
 * when there's no signal.
 */

internal data class ShareStatus(
    val on: Boolean = false,
    val activity: ShareActivity = ShareActivity.STILL,
    val rate: ShareRate = ShareRate.MOVING,
    val stepsPerMin: Int = 0,
    val mph: Int? = null,
    val zone: String? = null,
    val unsent: Int = 0,
    val lastSentAt: Long? = null,
    val lastFixAt: Long? = null,
    val hasStepSensor: Boolean = true,
    val error: String? = null,
)

/** One setup item on the Share my location page. */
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
        prefs(context).edit().putBoolean("on", on).apply()
        if (on) start(context) else stop(context)
    }

    /** At app start, after a restart, after an update: carry on if it was on. */
    fun restore(context: Context) {
        if (!enabled(context)) return
        if (!checks(context).locationWhileUsing) return
        start(context)
    }

    private fun start(context: Context) {
        _status.value = _status.value.copy(on = true, error = null)
        runCatching { ContextCompat.startForegroundService(context, Intent(context, ShareService::class.java)) }
            .onFailure { _status.value = _status.value.copy(error = "Couldn't start: ${it.message ?: "unknown"}") }
    }

    private fun stop(context: Context) {
        _status.value = _status.value.copy(on = false)
        context.stopService(Intent(context, ShareService::class.java))
    }

    internal fun update(f: (ShareStatus) -> ShareStatus) {
        _status.value = f(_status.value)
    }

    internal suspend fun add(context: Context, p: AppPointDto) = fileLock.withLock {
        runCatching { buffer(context).appendText(json.encodeToString(AppPointDto.serializer(), p) + "\n") }
        _status.value = _status.value.copy(unsent = _status.value.unsent + 1)
    }

    /** Send what's waiting, 500 at a time; keeps what didn't go. */
    internal suspend fun flush(context: Context) {
        val repo = (context.applicationContext as KairosApp).container.sessionRepository
        while (true) {
            val batch = fileLock.withLock { read(context).take(500) }
            if (batch.isEmpty()) return
            val res = runCatching { repo.sendAppPoints(batch) }
            val sent = res.getOrNull()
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

/** The location sharing itself: GPS, steps, the motion sensor, and sending. */
class ShareService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loop: Job? = null
    private var rate: ShareRate? = null
    private var anchor: Location? = null
    private var lastMoveAt = 0L
    private var last: Location? = null
    private var lastWifi: String? = null
    private var lastFlushAt = 0L
    private var flushNow = false
    private val stepTimes = ArrayDeque<Long>()
    private var stepsSincePoint = 0
    private var stepSensorOn = false

    private val listener = LocationListener { loc: Location -> onFix(loc) }

    private val steps = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val now = System.currentTimeMillis()
            synchronized(stepTimes) {
                stepTimes.addLast(now)
                while (stepTimes.isNotEmpty() && now - stepTimes.first() > 60_000) stepTimes.removeFirst()
                stepsSincePoint++
            }
            // Walking off from a settled spot: back to a fix every 10 seconds.
            if (rate != ShareRate.MOVING && spm(now) >= 20) wake()
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private val motion = object : TriggerEventListener() {
        override fun onTrigger(event: TriggerEvent?) {
            wake()
            armMotion()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!ShareLocation.enabled(this) || !ShareLocation.checks(this).locationWhileUsing) {
            stopSelf()
            return START_NOT_STICKY
        }
        ensureChannel(this)
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        runCatching { ServiceCompat.startForeground(this, NOTIFICATION_ID, build(), type) }
            .onFailure {
                ShareLocation.update { s -> s.copy(error = "Android didn't let it start: ${it.message ?: "unknown"}") }
                stopSelf()
                return START_NOT_STICKY
            }
        ShareLocation.update { it.copy(on = true, hasStepSensor = ShareLocation.hasStepSensor(this)) }
        if (rate == null) {
            lastMoveAt = System.currentTimeMillis()
            setRate(ShareRate.MOVING)
            listenSteps()
            armMotion()
        }
        if (loop == null) {
            loop = scope.launch {
                while (true) {
                    val now = System.currentTimeMillis()
                    heartbeat(now)
                    val every = if (rate == ShareRate.MOVING) 60_000L else 5 * 60_000L
                    if (flushNow || now - lastFlushAt >= every) {
                        flushNow = false
                        lastFlushAt = now
                        ShareLocation.flush(this@ShareService)
                    }
                    delay(15_000)
                }
            }
        }
        return START_STICKY
    }

    private fun spm(now: Long): Int = synchronized(stepTimes) { ShareClassify.stepsPerMin(stepTimes.toList(), now).toInt() }

    private fun wake() {
        lastMoveAt = System.currentTimeMillis()
        if (rate != ShareRate.MOVING) {
            setRate(ShareRate.MOVING)
            flushNow = true
        }
    }

    private fun onFix(loc: Location) {
        if (loc.hasAccuracy() && loc.accuracy > 150f) return
        val now = System.currentTimeMillis()
        val t = loc.time.takeIf { it > 0 } ?: now
        val prev = last
        val speed: Double? = when {
            loc.hasSpeed() -> loc.speed.toDouble()
            prev != null && t > prev.time -> loc.distanceTo(prev) / ((t - prev.time) / 1000.0)
            else -> null
        }
        last = loc
        val perMin = spm(now)
        val act = ShareClassify.activity(perMin.toDouble(), speed, stepSensorOn)
        val a = anchor
        if (a == null || loc.distanceTo(a) > 50f) {
            if (a != null) lastMoveAt = now
            anchor = loc
        }
        if (act != ShareActivity.STILL) lastMoveAt = now
        val next = ShareClassify.rate(act, now - lastMoveAt)
        if (next != rate) {
            setRate(next)
            flushNow = true
        }
        val counted = synchronized(stepTimes) { stepsSincePoint.also { stepsSincePoint = 0 } }
        val wifi = currentWifi()
        lastWifi = wifi
        val point = AppPointDto(
            t = t,
            lat = loc.latitude,
            lng = loc.longitude,
            acc = if (loc.hasAccuracy()) loc.accuracy.toDouble() else null,
            speed = speed,
            course = if (loc.hasBearing()) loc.bearing.toDouble() else null,
            alt = if (loc.hasAltitude()) loc.altitude else null,
            bat = battery(),
            steps = if (stepSensorOn) counted else null,
            act = act.wire,
            wifi = wifi,
        )
        ShareLocation.update {
            it.copy(
                activity = act,
                stepsPerMin = perMin,
                mph = speed?.let { v -> (v * 2.23694).toInt() },
                lastFixAt = now,
            )
        }
        scope.launch { ShareLocation.add(this@ShareService, point) }
    }

    /**
     * Indoors on the same Wi-Fi the GPS can go quiet for a long time. When no
     * fix has come for 10 minutes, nothing says it moved (no steps, same
     * network as the last fix), the last spot is sent again as "still here",
     * so Family map doesn't show them as not updating.
     */
    private fun heartbeat(now: Long) {
        val l = last ?: return
        val lastAt = ShareLocation.status.value.lastFixAt ?: return
        if (now - lastAt < 10 * 60_000L || spm(now) > 0) return
        val wifi = currentWifi()
        if (wifi == null || wifi != lastWifi) return
        val point = AppPointDto(
            t = now,
            lat = l.latitude,
            lng = l.longitude,
            acc = if (l.hasAccuracy()) l.accuracy.toDouble() else null,
            speed = 0.0,
            bat = battery(),
            steps = if (stepSensorOn) 0 else null,
            act = ShareActivity.STILL.wire,
            wifi = wifi,
        )
        ShareLocation.update { it.copy(activity = ShareActivity.STILL, lastFixAt = now) }
        scope.launch { ShareLocation.add(this@ShareService, point) }
    }

    @SuppressLint("MissingPermission")
    private fun setRate(next: ShareRate) {
        rate = next
        ShareLocation.update { it.copy(rate = next) }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
        val lm = getSystemService(LocationManager::class.java) ?: return
        runCatching { lm.removeUpdates(listener) }
        // The phone's own fused provider (GPS plus Wi-Fi/cell where the OS has
        // network location) on Android 12+, else GPS and network side by side.
        if (Build.VERSION.SDK_INT >= 31 && lm.hasProvider(LocationManager.FUSED_PROVIDER)) {
            val req = LocationRequest.Builder(next.everyMs)
                .setQuality(LocationRequest.QUALITY_HIGH_ACCURACY)
                .setMinUpdateIntervalMillis(next.everyMs / 2)
                .build()
            runCatching { lm.requestLocationUpdates(LocationManager.FUSED_PROVIDER, req, mainExecutor, listener) }
        } else {
            runCatching { lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, next.everyMs, 0f, listener, Looper.getMainLooper()) }
            if (lm.allProviders.contains(LocationManager.NETWORK_PROVIDER)) {
                runCatching { lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, next.everyMs, 0f, listener, Looper.getMainLooper()) }
            }
        }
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

    @Suppress("DEPRECATION")
    private fun currentWifi(): String? {
        val wm = applicationContext.getSystemService(WifiManager::class.java) ?: return null
        val ssid = runCatching { wm.connectionInfo?.ssid }.getOrNull() ?: return null
        val clean = ssid.trim().removeSurrounding("\"")
        return clean.takeIf { it.isNotBlank() && it != "<unknown ssid>" && it.length <= 64 }
    }

    private fun battery(): Int? =
        getSystemService(BatteryManager::class.java)?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 }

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
            .setContentTitle("Sharing location with family")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setContentIntent(open())
            .build()

    override fun onDestroy() {
        runCatching { getSystemService(LocationManager::class.java)?.removeUpdates(listener) }
        runCatching { getSystemService(SensorManager::class.java)?.unregisterListener(steps) }
        runCatching {
            val sm = getSystemService(SensorManager::class.java)
            sm?.getDefaultSensor(Sensor.TYPE_SIGNIFICANT_MOTION)?.let { sm.cancelTriggerSensor(motion, it) }
        }
        val ctx = applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { ShareLocation.flush(ctx) }
        scope.cancel()
        ShareLocation.update { it.copy(on = false) }
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "share_location"
        private const val NOTIFICATION_ID = 4112

        private fun ensureChannel(context: Context) {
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
        }
    }
}
