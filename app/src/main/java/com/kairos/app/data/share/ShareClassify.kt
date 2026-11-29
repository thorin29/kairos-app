package com.kairos.app.data.share

/*
 * What the phone is doing, from its own sensors (v0.594): steps from the step
 * detector and speed from GPS. No Google activity recognition — that's Play
 * services, and it reads nothing useful with Play location off. Pure, for the
 * tests.
 */

internal enum class ShareActivity(val wire: String, val label: String) {
    STILL("still", "Still"),
    WALKING("walking", "Walking"),
    RUNNING("running", "Running"),
    RIDING("riding", "Riding"),
    DRIVING("driving", "Driving"),
}

/** How often a fix is taken. */
internal enum class ShareRate(val everyMs: Long, val label: String) {
    MOVING(10_000L, "every 10 sec"),
    NORMAL(60_000L, "every minute"),
    SETTLED(5 * 60_000L, "every 5 min"),
}

internal object ShareClassify {
    /** Steps a minute: a walk starts here, a run here. */
    const val WALK_SPM = 60.0
    const val RUN_SPM = 140.0
    /** m/s: past a run (≈ 15 mph) is a vehicle; past a fast walk with no steps is riding. */
    const val VEHICLE_MPS = 6.7
    const val RIDE_MPS = 2.2
    const val RUN_MPS = 2.4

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

    /**
     * The rate for what's happening: moving fast while on the move; every
     * minute once it's been still a few minutes; every 5 once settled.
     */
    fun rate(activity: ShareActivity, stillForMs: Long): ShareRate = when {
        activity != ShareActivity.STILL -> ShareRate.MOVING
        stillForMs >= 5 * 60_000L -> ShareRate.SETTLED
        stillForMs >= 2 * 60_000L -> ShareRate.NORMAL
        else -> ShareRate.MOVING
    }
}
