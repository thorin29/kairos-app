package com.kairos.app.data.share

import kotlinx.serialization.Serializable

/*
 * What the phone is doing, from its own sensors (v0.594): steps from the step
 * detector and speed from GPS. No Google activity recognition — that's Play
 * services, and it reads nothing useful with Play location off. And (v0.595)
 * how hard to look: the GPS rests in a quiet zone and when stopped, and only
 * records closely on foot outside. Pure, for the tests.
 */

internal enum class ShareActivity(val wire: String, val label: String) {
    STILL("still", "Still"),
    WALKING("walking", "Walking"),
    RUNNING("running", "Running"),
    RIDING("riding", "Riding"),
    DRIVING("driving", "Driving"),
}

/**
 * How hard the phone looks (v0.595).
 *   QUIET    in a zone that isn't tracked inside: GPS off until it leaves
 *   STOPPED  still somewhere else: a fix every 5 minutes
 *   CHECK    something moved (steps, motion, Wi-Fi gone): fixes every 10 s
 *            for up to 2 minutes to see if it really went anywhere
 *   ON_FOOT  walking or running: a fix every 10 s, sent every minute (every
 *            30 s in a zone tracked inside), never batched — the map stays
 *            current for kids at a park or a campus
 *   VEHICLE  driving or riding: a fix every 50 m, batched (v0.596)
 *   MOVING   moving, kind not clear yet: every 30 s
 */
internal enum class ShareMode constructor(
    val label: String,
    val everyMs: Long,
    val minDistanceM: Float,
    val sendEveryMs: Long,
) {
    QUIET(label = "GPS off", everyMs = 0L, minDistanceM = 0f, sendEveryMs = 30 * 60_000L),
    STOPPED(label = "every 5 min", everyMs = 5 * 60_000L, minDistanceM = 0f, sendEveryMs = 10 * 60_000L),
    CHECK(label = "checking", everyMs = 10_000L, minDistanceM = 0f, sendEveryMs = 60_000L),
    ON_FOOT(label = "every 10 sec", everyMs = 10_000L, minDistanceM = 0f, sendEveryMs = 60_000L),
    VEHICLE(label = "every 50 m", everyMs = 5_000L, minDistanceM = 50f, sendEveryMs = 2 * 60_000L),
    MOVING(label = "every 30 sec", everyMs = 30_000L, minDistanceM = 0f, sendEveryMs = 2 * 60_000L),
}

/** A zone placed in Kairos (GET places/app-zones, server 0.820+). */
@Serializable
internal data class ShareZone(
    val name: String,
    val lat: Double,
    val lng: Double,
    val radiusM: Double,
    val wifi: String? = null,
    val trackInside: Boolean = false,
)

internal object ShareClassify {
    /** Steps a minute: a walk starts here, a run here. */
    const val WALK_SPM = 60.0
    const val RUN_SPM = 140.0
    /** m/s: past a run (≈ 15 mph) is a vehicle; past a fast walk with no steps is riding. */
    const val VEHICLE_MPS = 6.7
    const val RIDE_MPS = 2.2
    const val RUN_MPS = 2.4

    /** Farther than this from where it settled is really going somewhere. */
    const val MOVED_M = 40.0
    /** Out of a stop with no steps or speed, a jump must pass this (0.630):
     *  the test phones' indoor drift ran 30-80 m. */
    const val HOLD_M = 100.0
    /** Still this long while moving: stopped. */
    const val STOP_AFTER_MS = 3 * 60_000L
    /** A check gives up after this. */
    const val CHECK_FOR_MS = 2 * 60_000L
    /** Leaving a zone needs this far past its edge (or the fix's fuzz, up to 100 m). */
    const val LEAVE_MARGIN_M = 40.0

    /**
     * stepsPerMin: steps in the last minute. speed: m/s from GPS (null when
     * unknown). hasSteps: the phone's step detector is running (without it,
     * speed alone decides and on foot is a guess).
     */
    fun activity(stepsPerMin: Double, speed: Double?, hasSteps: Boolean): ShareActivity {
        val v = speed ?: 0.0
        if (v >= VEHICLE_MPS && stepsPerMin < WALK_SPM) return ShareActivity.DRIVING
        if (hasSteps) {
            if (stepsPerMin >= RUN_SPM) return ShareActivity.RUNNING
            if (stepsPerMin >= WALK_SPM) return if (v >= RUN_MPS * 1.4) ShareActivity.RUNNING else ShareActivity.WALKING
            // Moving with no steps: a vehicle (slow traffic) or a bike.
            if (v >= VEHICLE_MPS) return ShareActivity.DRIVING
            if (v >= RIDE_MPS) return ShareActivity.RIDING
            return ShareActivity.STILL
        }
        return when {
            v >= VEHICLE_MPS -> ShareActivity.DRIVING
            v >= RUN_MPS -> ShareActivity.RUNNING
            v >= 0.9 -> ShareActivity.WALKING
            else -> ShareActivity.STILL
        }
    }

    /** Steps in the minute before `now`, from step times (ms). */
    fun stepsPerMin(stepTimes: List<Long>, now: Long): Double = stepTimes.count { now - it in 0..60_000 }.toDouble()

    /** The mode while going somewhere, from what it's doing. */
    fun movingMode(activity: ShareActivity): ShareMode = when (activity) {
        ShareActivity.WALKING, ShareActivity.RUNNING -> ShareMode.ON_FOOT
        ShareActivity.DRIVING, ShareActivity.RIDING -> ShareMode.VEHICLE
        ShareActivity.STILL -> ShareMode.MOVING
    }

    /** Metres between two points (haversine). */
    fun metres(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6_371_000.0
        val p1 = Math.toRadians(lat1)
        val p2 = Math.toRadians(lat2)
        val dp = p2 - p1
        val dl = Math.toRadians(lng2 - lng1)
        val a = Math.sin(dp / 2) * Math.sin(dp / 2) + Math.cos(p1) * Math.cos(p2) * Math.sin(dl / 2) * Math.sin(dl / 2)
        return 2 * r * Math.asin(Math.sqrt(a.coerceIn(0.0, 1.0)))
    }

    /**
     * The quiet zone (not tracked inside) a fix is in, or null. On a zone's
     * Wi-Fi counts as in it. Already in one, it holds until clearly past the
     * edge; getting in needs a fix sharp enough to say so.
     */
    fun quietZone(lat: Double, lng: Double, accuracy: Double?, wifi: String?, zones: List<ShareZone>, was: String?): ShareZone? {
        val quiet = zones.filter { !it.trackInside }
        if (!wifi.isNullOrBlank()) quiet.firstOrNull { it.wifi?.trim() == wifi.trim() }?.let { return it }
        quiet.firstOrNull { it.name == was }?.let { z ->
            val slack = maxOf(LEAVE_MARGIN_M, minOf(accuracy ?: 0.0, 100.0))
            if (metres(lat, lng, z.lat, z.lng) <= z.radiusM + slack) return z
        }
        if (accuracy != null && accuracy > 100.0) return null
        return quiet.filter { metres(lat, lng, it.lat, it.lng) <= it.radiusM }.minByOrNull { it.radiusM }
    }

    /** Inside a zone set to track inside (a campus): send more often. */
    fun inTrackedZone(lat: Double, lng: Double, zones: List<ShareZone>): Boolean =
        zones.any { it.trackInside && metres(lat, lng, it.lat, it.lng) <= it.radiusM }

    /**
     * How often to send (v0.596): every 10 s while someone has Family map
     * open, every 30 s on foot in a tracked zone, else the mode's own.
     */
    /** A drive's kept fixes (0.643): at most this far apart in time... */
    const val DRIVE_KEEP_MS = 30_000L
    /** ...or distance, or as soon as the road turns this much. */
    const val DRIVE_KEEP_M = 400.0
    const val DRIVE_TURN_DEG = 20.0
    /** Slower than this (≈ 7 mph) every fix is kept: slowing, lights, arriving. */
    const val DRIVE_SLOW_MPS = 3.0

    /**
     * Keep this fix of a drive (0.643)? A drive used to send a fix every 5 s
     * (about 700 an hour). Like Google's timeline, only what shapes the path
     * goes: a turn, 400 m, 30 s, or anything slow. The map still gets every
     * fix while someone has Family map open (live), and so does an SOS.
     */
    fun keepDriveFix(
        sinceKeptMs: Long?,
        metresFromKept: Double,
        bearing: Double?,
        keptBearing: Double?,
        speed: Double?,
    ): Boolean {
        if (sinceKeptMs == null) return true
        if (sinceKeptMs >= DRIVE_KEEP_MS || metresFromKept >= DRIVE_KEEP_M) return true
        if (speed == null || speed < DRIVE_SLOW_MPS) return true
        if (bearing != null && keptBearing != null) {
            val d = Math.abs(((bearing - keptBearing) % 360.0 + 540.0) % 360.0 - 180.0)
            if (d >= DRIVE_TURN_DEG) return true
        }
        return false
    }

    fun sendEvery(mode: ShareMode, live: Boolean, inTracked: Boolean): Long = when {
        live -> 10_000L
        mode == ShareMode.ON_FOOT && inTracked -> 30_000L
        else -> mode.sendEveryMs
    }

    /**
     * How often to take a fix while live (Family map open): every 5 s when
     * going anywhere, every 30 s when stopped; a quiet zone needs no GPS.
     */
    fun liveEvery(mode: ShareMode): Long = when (mode) {
        ShareMode.QUIET -> 0L
        ShareMode.STOPPED -> 30_000L
        else -> 5_000L
    }

    /** What batching looks like so far: null until it's been asked for long
     *  enough to tell. Fixes arriving several at a time = batched. */
    fun batchingSeen(deliveries: Int, biggest: Int): Boolean? = when {
        biggest >= 2 -> true
        deliveries >= 6 -> false
        else -> null
    }

    /**
     * SOS (v0.601): [fix every, send every] in ms. The first 5 minutes, and
     * whenever it's moving: a fix every 1.5 s, sent every 5 s. Still after
     * that: every 30 s / sent every minute. On a low battery it stretches:
     * 20% or less moving 10 s, still 2 min; 10% or less 30 s / 5 min.
     */
    fun sosEvery(sinceStartMs: Long, moving: Boolean, battery: Int?): Pair<Long, Long> {
        val b = battery ?: 100
        val fast = moving || sinceStartMs < 5 * 60_000L
        return when {
            b <= 10 -> if (fast) 30_000L to 30_000L else 5 * 60_000L to 5 * 60_000L
            b <= 20 -> if (fast) 10_000L to 10_000L else 2 * 60_000L to 2 * 60_000L
            fast -> 1_500L to 5_000L
            else -> 30_000L to 60_000L
        }
    }

    /** The quiet zone whose Wi-Fi this is, if any. */
    fun zoneOnWifi(wifi: String?, zones: List<ShareZone>): ShareZone? =
        if (wifi.isNullOrBlank()) null else zones.firstOrNull { !it.trackInside && it.wifi?.trim() == wifi.trim() }
}
