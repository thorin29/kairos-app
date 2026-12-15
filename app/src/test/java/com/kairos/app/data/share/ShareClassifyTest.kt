package com.kairos.app.data.share

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShareClassifyTest {
    @Test
    fun walkingRunningAndStill() {
        assertEquals(ShareActivity.WALKING, ShareClassify.activity(104.0, 1.3, true))
        assertEquals(ShareActivity.RUNNING, ShareClassify.activity(160.0, 3.0, true))
        assertEquals(ShareActivity.STILL, ShareClassify.activity(5.0, 0.2, true))
    }

    @Test
    fun vehiclesHaveNoSteps() {
        assertEquals(ShareActivity.DRIVING, ShareClassify.activity(0.0, 17.0, true))
        assertEquals(ShareActivity.RIDING, ShareClassify.activity(0.0, 4.0, true))
        assertEquals(ShareActivity.WALKING, ShareClassify.activity(90.0, 1.5, true))
    }

    @Test
    fun withoutAStepSensorSpeedDecides() {
        assertEquals(ShareActivity.WALKING, ShareClassify.activity(0.0, 1.2, false))
        assertEquals(ShareActivity.DRIVING, ShareClassify.activity(0.0, 12.0, false))
    }

    @Test
    fun movingModeFollowsTheActivity() {
        assertEquals(ShareMode.ON_FOOT, ShareClassify.movingMode(ShareActivity.WALKING))
        assertEquals(ShareMode.VEHICLE, ShareClassify.movingMode(ShareActivity.DRIVING))
        assertEquals(ShareMode.MOVING, ShareClassify.movingMode(ShareActivity.STILL))
    }

    // Invented coordinates; 0.0009° latitude ≈ 100 m.
    private val home = ShareZone(name = "Home", lat = 10.0, lng = 20.0, radiusM = 50.0, wifi = "Example-WiFi")
    private val campus = ShareZone(name = "Campus", lat = 10.01, lng = 20.0, radiusM = 300.0, trackInside = true)
    private val zones = listOf(home, campus)

    @Test
    fun quietZonesRestButTrackedOnesDont() {
        assertEquals("Home", ShareClassify.quietZone(10.0003, 20.0, 10.0, null, zones, null)?.name)
        assertNull(ShareClassify.quietZone(10.01, 20.0, 10.0, null, zones, null))
    }

    @Test
    fun theZoneWifiCountsAsHome() {
        assertEquals("Home", ShareClassify.quietZone(10.005, 20.0, 80.0, "Example-WiFi", zones, null)?.name)
        assertEquals("Home", ShareClassify.zoneOnWifi("Example-WiFi", zones)?.name)
        assertNull(ShareClassify.zoneOnWifi("Other", zones))
    }

    @Test
    fun leavingNeedsToBeClearlyOutside() {
        // 80 m out: past the 50 m circle but inside its 40 m margin.
        assertEquals("Home", ShareClassify.quietZone(10.00072, 20.0, 10.0, null, zones, "Home")?.name)
        assertNull(ShareClassify.quietZone(10.00072, 20.0, 10.0, null, zones, null))
        assertNull(ShareClassify.quietZone(10.0012, 20.0, 10.0, null, zones, "Home"))
    }

    @Test
    fun countsTheLastMinuteOfSteps() {
        val now = 1_000_000L
        assertEquals(2.0, ShareClassify.stepsPerMin(listOf(now - 70_000, now - 30_000, now - 1_000), now), 0.0)
    }

    @Test
    fun sendsMoreOftenWhenItMatters() {
        assertEquals(10_000L, ShareClassify.sendEvery(ShareMode.STOPPED, live = true, inTracked = false))
        assertEquals(30_000L, ShareClassify.sendEvery(ShareMode.ON_FOOT, live = false, inTracked = true))
        assertEquals(60_000L, ShareClassify.sendEvery(ShareMode.ON_FOOT, live = false, inTracked = false))
        assertEquals(2 * 60_000L, ShareClassify.sendEvery(ShareMode.VEHICLE, live = false, inTracked = false))
    }

    @Test
    fun liveNeedsNoGpsAtHome() {
        assertEquals(0L, ShareClassify.liveEvery(ShareMode.QUIET))
        assertEquals(30_000L, ShareClassify.liveEvery(ShareMode.STOPPED))
        assertEquals(5_000L, ShareClassify.liveEvery(ShareMode.ON_FOOT))
    }

    @Test
    fun batchingIsSeenNotAssumed() {
        assertNull(ShareClassify.batchingSeen(deliveries = 2, biggest = 1))
        assertEquals(false, ShareClassify.batchingSeen(deliveries = 6, biggest = 1))
        assertEquals(true, ShareClassify.batchingSeen(deliveries = 1, biggest = 12))
    }

    @Test
    fun trackedZonesAreKnown() {
        assertEquals(true, ShareClassify.inTrackedZone(10.01, 20.0, zones))
        assertEquals(false, ShareClassify.inTrackedZone(10.0, 20.0, zones))
    }

    @Test
    fun sosPaceFollowsMovementAndBattery() {
        // First 5 minutes: fast whatever.
        assertEquals(1_500L to 5_000L, ShareClassify.sosEvery(sinceStartMs = 60_000, moving = false, battery = 80))
        // Later and still: slow; moving again: fast.
        assertEquals(30_000L to 60_000L, ShareClassify.sosEvery(sinceStartMs = 10 * 60_000, moving = false, battery = 80))
        assertEquals(1_500L to 5_000L, ShareClassify.sosEvery(sinceStartMs = 10 * 60_000, moving = true, battery = 80))
        // Low battery stretches it.
        assertEquals(10_000L to 10_000L, ShareClassify.sosEvery(sinceStartMs = 10 * 60_000, moving = true, battery = 18))
        assertEquals(5 * 60_000L to 5 * 60_000L, ShareClassify.sosEvery(sinceStartMs = 10 * 60_000, moving = false, battery = 8))
    }

    @Test fun aDriveKeepsOnlyWhatShapesItsPath() {
        val keep = { since: Long?, m: Double, b: Double?, kb: Double?, v: Double? ->
            ShareClassify.keepDriveFix(sinceKeptMs = since, metresFromKept = m, bearing = b, keptBearing = kb, speed = v)
        }
        assertEquals(true, keep(null, 0.0, null, null, 20.0))
        // Straight at speed, 5 s on: dropped.
        assertEquals(false, keep(5_000L, 100.0, 90.0, 92.0, 20.0))
        // 30 s, 400 m, a 20° turn (across north too), or slow: kept.
        assertEquals(true, keep(30_000L, 100.0, 90.0, 90.0, 20.0))
        assertEquals(true, keep(10_000L, 400.0, 90.0, 90.0, 20.0))
        assertEquals(true, keep(5_000L, 100.0, 10.0, 350.0, 20.0))
        assertEquals(false, keep(5_000L, 100.0, 5.0, 355.0, 20.0))
        assertEquals(true, keep(5_000L, 20.0, 90.0, 90.0, 2.0))
    }
}
