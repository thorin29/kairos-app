package com.kairos.app.data.share

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.kairos.app.KairosApp
import com.kairos.app.data.remote.dto.SosRequest
import com.kairos.app.ui.workout.Baro
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/*
 * SOS (v0.601). Held from the Family map title bar, or the Quick Settings
 * tile: this phone tells the family and sends its exact location fast —
 * every second or two for the first 5 minutes, then slower while it isn't
 * moving and fast again the moment it moves, slower still on a low battery
 * (ShareClassify.sosEvery). An hour unless a parent keeps it going; ends with
 * I'm safe here, or Found from a parent. Works whether or not Share my
 * location is switched on.
 */

internal data class SosState(
    val startedAt: Long,
    /** Long.MAX_VALUE = until found. */
    val until: Long,
    val silent: Boolean,
    /** The server has it (the family were told). */
    val sent: Boolean = false,
)

internal object Sos {
    private const val PREFS = "sos"
    private const val HOUR = 3_600_000L
    private val _state = MutableStateFlow<SosState?>(null)
    val state: StateFlow<SosState?> = _state.asStateFlow()
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun active(context: Context): SosState? {
        _state.value?.let { if (it.until > System.currentTimeMillis()) return it }
        val p = prefs(context)
        val started = p.getLong("started", 0L)
        val until = p.getLong("until", 0L)
        if (started == 0L || until <= System.currentTimeMillis()) return null
        return SosState(startedAt = started, until = until, silent = p.getBoolean("silent", false), sent = p.getBoolean("sent", false))
            .also { _state.value = it }
    }

    /** The barometer, held once for an SOS however often it's restored
     *  (0.643.6: each app start added a hold, so it never let go). */
    @Volatile private var baroHeld = false

    fun holdBaro(context: Context) {
        if (baroHeld) return
        baroHeld = true
        Baro.start(context)
    }

    /** Ask for help. */
    fun start(context: Context, silent: Boolean) {
        val now = System.currentTimeMillis()
        val s = SosState(startedAt = now, until = now + HOUR, silent = silent)
        save(context, s)
        holdBaro(context)
        ContextCompat.startForegroundService(context, Intent(context, ShareService::class.java).setAction(ShareService.ACTION_SOS))
        send(context)
    }

    /** A start is on its way (0.643.7): the 5-second tick doesn't send
     *  another while it waits, so a slow signal can't alert the family twice. */
    private val starting = java.util.concurrent.atomic.AtomicBoolean(false)

    /** Tell the server (again, until it's had it). */
    fun send(context: Context) {
        val s = active(context) ?: return
        if (s.sent) return
        if (!starting.compareAndSet(false, true)) return
        val app = context.applicationContext
        io.launch {
            try {
                val r = runCatching {
                    repo(app).sos(
                        SosRequest(action = "start", silent = s.silent, battery = battery(app), floors = floors(), climbM = Baro.relative()),
                    )
                }.getOrNull() ?: return@launch
                val cur = active(app) ?: return@launch
                save(app, cur.copy(sent = true, until = r.until ?: cur.until))
            } finally {
                starting.set(false)
            }
        }
    }

    /** Battery and floors while it's on (the service calls this when it sends). */
    fun update(context: Context) {
        val s = active(context) ?: return
        if (!s.sent) return send(context)
        val app = context.applicationContext
        io.launch {
            runCatching { repo(app).sos(SosRequest(action = "update", battery = battery(app), floors = floors(), climbM = Baro.relative())) }
        }
    }

    /** I'm safe: ends it for everyone. */
    fun safe(context: Context) {
        val app = context.applicationContext
        finish(app)
        io.launch { runCatching { repo(app).sos(SosRequest(action = "safe")) } }
    }

    /** A parent kept it going (push {k: sos, a: extend}). */
    fun extend(context: Context, until: Long?) {
        val s = active(context) ?: return
        save(context, s.copy(until = until ?: Long.MAX_VALUE))
        ContextCompat.startForegroundService(context, Intent(context, ShareService::class.java).setAction(ShareService.ACTION_SOS))
    }

    /** Ended by a parent (Found), or its time ran out. */
    fun finish(context: Context) {
        if (prefs(context).getLong("started", 0L) == 0L && _state.value == null) return
        prefs(context).edit().clear().apply()
        _state.value = null
        if (baroHeld) {
            baroHeld = false
            Baro.stop(context)
        }
        runCatching { context.startService(Intent(context, ShareService::class.java).setAction(ShareService.ACTION_SOS_END)) }
    }

    private fun save(context: Context, s: SosState) {
        prefs(context).edit()
            .putLong("started", s.startedAt)
            .putLong("until", s.until)
            .putBoolean("silent", s.silent)
            .putBoolean("sent", s.sent)
            .apply()
        _state.value = s
    }

    private fun repo(app: Context) = (app as KairosApp).container.sessionRepository

    internal fun battery(context: Context): Int? =
        context.getSystemService(android.os.BatteryManager::class.java)
            ?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
            ?.takeIf { it in 0..100 }

    /** About 3 m a floor. */
    private fun floors(): Double? = Baro.relative()?.let { Math.round(it / 3.0 * 10) / 10.0 }
}
