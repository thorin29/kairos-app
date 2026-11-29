package com.kairos.app.data.share

import org.junit.Assert.assertEquals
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
        // Walking along fast traffic: steps win below vehicle speed.
        assertEquals(ShareActivity.WALKING, ShareClassify.activity(90.0, 1.5, true))
    }

    @Test
    fun withoutAStepSensorSpeedDecides() {
        assertEquals(ShareActivity.WALKING, ShareClassify.activity(0.0, 1.2, false))
        assertEquals(ShareActivity.DRIVING, ShareClassify.activity(0.0, 12.0, false))
    }

    @Test
    fun rateSlowsOnceStill() {
        assertEquals(ShareRate.MOVING, ShareClassify.rate(ShareActivity.WALKING, 0))
        assertEquals(ShareRate.MOVING, ShareClassify.rate(ShareActivity.STILL, 60_000))
        assertEquals(ShareRate.NORMAL, ShareClassify.rate(ShareActivity.STILL, 3 * 60_000))
        assertEquals(ShareRate.SETTLED, ShareClassify.rate(ShareActivity.STILL, 6 * 60_000))
    }

    @Test
    fun countsTheLastMinuteOfSteps() {
        val now = 1_000_000L
        assertEquals(2.0, ShareClassify.stepsPerMin(listOf(now - 70_000, now - 30_000, now - 1_000), now), 0.0)
    }
}
