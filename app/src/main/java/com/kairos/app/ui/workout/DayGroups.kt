package com.kairos.app.ui.workout

/**
 * The groups the Workout days grid colors a day by (0.651, server 0.889): the
 * main lift groups and nothing else. Lower back counts as Back (owner). A
 * movement with no group — a weighted hold, a slam — stays off the grid and
 * is charted under Other training.
 */
internal val DAY_GROUPS = listOf("ARMS", "BACK", "CHEST", "CORE", "DEADLIFT", "FULL_BODY", "LEGS", "SHOULDERS")

internal fun dayGroupOf(group: String?): String? = when {
    group == null -> null
    group == "LOWER_BACK" -> "BACK"
    group in DAY_GROUPS -> group
    else -> null
}

/** The progress block a movement sits in: its day group, else Other training. */
internal const val OTHER_BLOCK = "__other"
internal const val OTHER_TRAINING_LABEL = "Other training"
internal fun blockOf(group: String?): String = dayGroupOf(group) ?: OTHER_BLOCK
