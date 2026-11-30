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
}
