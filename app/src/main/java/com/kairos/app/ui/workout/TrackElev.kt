package com.kairos.app.ui.workout

/*
 * Climb, descent and the profile from a track's barometer heights (v0.598),
 * for the live Track screen and its summary. Pure, for the tests. Heights are
 * metres above the start plus the GPS anchor when known; climbs and drops
 * under 3 m are noise.
 */

internal data class ElevStats(
    val gainFt: Int,
    val lossFt: Int,
    /** Real elevation now, once GPS has set the anchor. */
    val nowFt: Int?,
    val highFt: Int?,
    val lowFt: Int?,
    /** Grade over the last 100 m or more, as a percentage. */
    val gradePct: Int?,
    /** Feet climbed per hour spent climbing. */
    val climbFtPerHr: Int,
    val steepestPct: Int,
    val steepestAtMi: Double,
    /** [miles along, feet], at most 120 points. */
    val profile: List<Pair<Double, Double>>,
)

internal object TrackElev {
    private const val FT = 3.28084
    private const val MI = 1609.344
    private const val STEP_M = 3.0

    fun stats(points: List<TrackPoint>, anchor: Double?): ElevStats? {
        val pts = points.filter { it.rel != null }
        if (pts.size < 2) return null
        val h = pts.map { it.rel!! + (anchor ?: 0.0) }
        val dist = DoubleArray(pts.size)
        for (i in 1 until pts.size) {
            val step = if (pts[i].seg == pts[i - 1].seg) trackMetres(pts[i - 1].lat, pts[i - 1].lng, pts[i].lat, pts[i].lng) else 0.0
            dist[i] = dist[i - 1] + step
        }
        var gain = 0.0
        var loss = 0.0
        var climbSec = 0.0
        var ref = 0
        for (i in 1 until pts.size) {
            val d = h[i] - h[ref]
            if (d >= STEP_M) {
                gain += d
                climbSec += (pts[i].t - pts[ref].t) / 1000.0
                ref = i
            } else if (d <= -STEP_M) {
                loss += -d
                ref = i
            }
        }
        // Grade: now against the point at least 100 m back.
        val last = pts.size - 1
        var back = last
        while (back > 0 && dist[last] - dist[back] < 100.0) back--
        val grade = if (dist[last] - dist[back] >= 100.0) ((h[last] - h[back]) / (dist[last] - dist[back]) * 100).toInt() else null
        var steepest = 0.0
        var at = 0.0
        var j = 0
        for (i in pts.indices) {
            while (j < pts.size && dist[j] - dist[i] < 100.0) j++
            if (j >= pts.size) break
            val g = (h[j] - h[i]) / (dist[j] - dist[i]) * 100
            if (g > steepest) {
                steepest = g
                at = dist[i]
            }
        }
        val step = maxOf(1, (pts.size + 119) / 120)
        val profile = (pts.indices step step).map { (dist[it] / MI) to h[it] * FT } +
            if ((pts.size - 1) % step != 0) listOf((dist[last] / MI) to h[last] * FT) else emptyList()
        return ElevStats(
            gainFt = (gain * FT).toInt(),
            lossFt = (loss * FT).toInt(),
            nowFt = anchor?.let { (h[last] * FT).toInt() },
            highFt = anchor?.let { (h.max() * FT).toInt() },
            lowFt = anchor?.let { (h.min() * FT).toInt() },
            gradePct = grade,
            climbFtPerHr = if (climbSec > 60) (gain * FT / (climbSec / 3600)).toInt() else 0,
            steepestPct = steepest.toInt(),
            steepestAtMi = Math.round(at / MI * 10) / 10.0,
            profile = profile,
        )
    }
}
