package com.kairos.app.ui.workout

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.os.Build

/*
 * Elevation from the phone's barometer (v0.598), for Track (walk, run, ruck,
 * hike) and backpacking trips.
 *
 * Air pressure falls about 0.12 hPa per metre climbed, so the barometer reads
 * small height changes well — but the weather moves pressure too. The rule
 * that keeps weather out: height only changes while you're moving. Standing
 * at a viewpoint or asleep at camp, any pressure change is weather, and the
 * height is held where it was. The server then checks the whole route
 * against the map's terrain (offset plus slow drift) and keeps the barometer
 * only if it agrees.
 */

/** Height from pressure, held still while not moving. Pure, for the tests. */
internal class BaroAlt {
    private var refP: Double? = null
    private var base = 0.0
    private var current = 0.0

    /** Metres above where it started; null before the first reading. */
    val height: Double? get() = if (refP == null) null else current

    fun feed(hPa: Double, moving: Boolean): Double {
        val ref = refP
        if (ref == null) {
            refP = hPa
            base = 0.0
            current = 0.0
            return 0.0
        }
        if (moving) {
            current = base + (metresAt(hPa) - metresAt(ref))
        } else {
            // Weather, not climbing: start again from here at the same height.
            base = current
            refP = hPa
        }
        return current
    }

    companion object {
        /** The standard atmosphere's height for a pressure (only differences are used). */
        fun metresAt(hPa: Double): Double = 44_330.0 * (1.0 - Math.pow(hPa / 1013.25, 1.0 / 5.255))
    }
}

internal object Baro {
    private var users = 0
    private val lock = Any()
    private var alt = BaroAlt()
    private var smoothed: Double? = null
    private var lastMoveAt = 0L
    private val gps = mutableListOf<Double>()
    private var anchor: Double? = null

    /** How long after the last move it still counts as moving. */
    private const val MOVING_MS = 45_000L

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val p = event.values.firstOrNull()?.toDouble() ?: return
            if (p < 300 || p > 1100) return
            // Smooth the reading's jitter (about a metre of noise).
            val s = smoothed?.let { it + (p - it) * 0.2 } ?: p
            smoothed = s
            synchronized(lock) { alt.feed(s, System.currentTimeMillis() - lastMoveAt < MOVING_MS) }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    fun has(context: Context): Boolean =
        context.getSystemService(SensorManager::class.java)?.getDefaultSensor(Sensor.TYPE_PRESSURE) != null

    /** Start reading (counted: Track and a trip can both use it). */
    @Synchronized
    fun start(context: Context) {
        users++
        if (users > 1) return
        val sm = context.getSystemService(SensorManager::class.java) ?: return
        val sensor = sm.getDefaultSensor(Sensor.TYPE_PRESSURE) ?: return
        // Once a second, handed over every 10 seconds so the phone can sleep.
        runCatching { sm.registerListener(listener, sensor, 1_000_000, 10_000_000) }
    }

    @Synchronized
    fun stop(context: Context) {
        if (users == 0) return
        users--
        if (users > 0) return
        runCatching { context.getSystemService(SensorManager::class.java)?.unregisterListener(listener) }
        // A fresh start for the next outing.
        synchronized(lock) {
            alt = BaroAlt()
            smoothed = null
            gps.clear()
            anchor = null
        }
    }

    /** The phone moved (a new track point): height may change again. */
    fun noteMove(now: Long = System.currentTimeMillis()) {
        lastMoveAt = now
    }

    /** Metres above the start, or null with no barometer reading yet. */
    fun relative(): Double? = synchronized(lock) { alt.height }

    /**
     * Learn the real height from GPS (sea-level altitude where the phone
     * gives it), from the first few sharp readings, so "Now" shows a real
     * elevation. The server sets it properly from the map afterwards.
     */
    fun noteGps(loc: Location) {
        if (anchor != null || !loc.hasAltitude()) return
        val rel = relative() ?: return
        if (Build.VERSION.SDK_INT >= 26 && (!loc.hasVerticalAccuracy() || loc.verticalAccuracyMeters > 12f)) return
        val h = if (Build.VERSION.SDK_INT >= 34 && loc.hasMslAltitude()) loc.mslAltitudeMeters else loc.altitude
        gps.add(h - rel)
        if (gps.size >= 3) anchor = gps.sorted()[gps.size / 2]
    }

    /** Offset from relative to real height, once known. */
    fun anchor(): Double? = anchor
}
