package com.kairos.app.ui.workout

/**
 * The order a pair or circuit workout's sets are done in (0.654, the web's
 * flowOrder): "pairs" — movements 1+2, then 3+4 …, a set of each in turn (a
 * longer one finishes on its own); "circuit" — every movement once a round;
 * otherwise each movement's sets in turn. Steps are (movement, set).
 */
internal data class WorkoutFlowLayout(val groups: List<List<Int>>, val steps: List<Pair<Int, Int>>)

internal fun workoutFlowLayout(flow: String?, counts: List<Int>): WorkoutFlowLayout {
    val idx = counts.indices.toList()
    val groups = when (flow) {
        "pairs" -> idx.filter { it % 2 == 0 }.map { i -> idx.subList(i, minOf(i + 2, idx.size)) }
        "circuit" -> listOf(idx)
        else -> idx.map { listOf(it) }
    }
    val steps = mutableListOf<Pair<Int, Int>>()
    groups.forEach { g ->
        val rounds = g.maxOfOrNull { counts[it] } ?: 0
        for (set in 0 until rounds) g.forEach { move -> if (set < counts[move]) steps.add(move to set) }
    }
    return WorkoutFlowLayout(groups = groups, steps = steps)
}
