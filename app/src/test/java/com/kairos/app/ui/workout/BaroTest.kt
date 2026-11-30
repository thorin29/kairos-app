package com.kairos.app.ui.workout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BaroTest {
    @Test
    fun climbingLowersPressure() {
        val b = BaroAlt()
        b.feed(1000.0, moving = true)
        // About 0.12 hPa a metre near sea level.
        val h = b.feed(998.8, moving = true)
        assertEquals(10.0, h, 1.0)
    }

    @Test
    fun weatherWhileStillIsIgnored() {
        val b = BaroAlt()
        b.feed(1000.0, moving = true)
        b.feed(998.8, moving = true)
        // A night at camp: pressure drops 6 hPa (≈ 50 m) with no moving.
        val held = b.feed(992.8, moving = false)
        assertEquals(10.0, held, 1.0)
        // Moving again: only the new change counts.
        val after = b.feed(991.6, moving = true)
        assertEquals(20.0, after, 1.5)
    }

    private fun pt(m: Double, t: Long, rel: Double?) = TrackPoint(lat = 10.0 + m / 111_195.0, lng = 20.0, t = t, rel = rel)

    @Test
    fun climbDescentAndNoise() {
        // 1 km out climbing 50 m, then back down, with ±1 m wobble.
        val pts = (0..100).map { i ->
            val up = if (i <= 50) i.toDouble() else (100 - i).toDouble()
            pt(m = i * 20.0, t = i * 10_000L, rel = up + if (i % 2 == 0) 1.0 else -1.0)
        }
        val s = TrackElev.stats(pts, anchor = 300.0)
        assertNotNull(s)
        s!!
        assertEquals(164.0, s.gainFt.toDouble(), 15.0)
        assertEquals(164.0, s.lossFt.toDouble(), 15.0)
        assertEquals(5.5, s.steepestPct.toDouble(), 1.6)
        assertNotNull(s.nowFt)
    }

    @Test
    fun noAnchorNoRealHeights() {
        val s = TrackElev.stats(listOf(pt(0.0, 0, 0.0), pt(200.0, 60_000, 10.0)), anchor = null)
        assertNull(s!!.nowFt)
        assertEquals(1, if (s.profile.size >= 2) 1 else 0)
    }

    @Test
    fun withoutABarometerThereIsNothing() {
        assertNull(TrackElev.stats(listOf(pt(0.0, 0, null), pt(200.0, 60_000, null)), anchor = null))
    }
}
