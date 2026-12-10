package com.kairos.app.ui.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kairos.app.data.remote.dto.StartDayDto
import com.kairos.app.data.remote.dto.TargetSetDto

/*
 * The setup's Weights step (0.635, server 0.866): every lift's week 1 for a
 * new program, from real sets, with where each number comes from and how it
 * moves on. A training max or starting weight can be changed; the server works
 * the sets out again (the same rules as the logger).
 */

private val START_WEEKDAYS = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

@Composable
internal fun StartWeightsStep(
    days: List<StartDayDto>?,
    failed: Boolean,
    maxOver: SnapshotStateMap<String, Double>,
    startOver: SnapshotStateMap<String, Double>,
) {
    val text = remember { mutableStateMapOf<String, String>() }
    when {
        failed -> Text(
            "Couldn't work out the weights. They'll be set when the program starts.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        days == null -> Text(
            "Working out your weights…",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        else -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            days.forEach { d ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${START_WEEKDAYS.getOrElse(d.weekday) { "" }} · ${d.name}".uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    d.lifts.forEachIndexed { i, l ->
                        if (i > 0) HorizontalDivider()
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(l.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        if (l.sets.isEmpty()) "—" else startSetsText(l.sets),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                                if (l.kind != "own") {
                                    val id = l.poolExerciseId
                                    Column(horizontalAlignment = Alignment.End) {
                                        OutlinedTextField(
                                            value = text[id] ?: l.value?.let { MovementSetsViewModel.fmt(it) }.orEmpty(),
                                            onValueChange = { raw ->
                                                val t = raw.filter { c -> c.isDigit() || c == '.' }.take(6)
                                                text[id] = t
                                                val v = t.toDoubleOrNull()?.takeIf { it > 0 }
                                                val over = if (l.kind == "tm") maxOver else startOver
                                                if (v == null) over.remove(id) else over[id] = v
                                            },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier.width(88.dp).semantics {
                                                contentDescription = "${l.name} ${if (l.kind == "tm") "training max" else "starting weight"}"
                                            },
                                        )
                                        Text(
                                            "${if (l.kind == "tm") "Training max" else "Start"} (${l.unit})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            l.from?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                "Then: ${l.then}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Week 1's sets in a line, as the web shows them (start-text.ts). */
internal fun startSetsText(sets: List<TargetSetDto>): String {
    fun w(n: Double) = MovementSetsViewModel.fmt(n)
    fun clock(s: Int) = "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
    fun fold(list: List<TargetSetDto>): String {
        val runs = mutableListOf<Pair<Int, TargetSetDto>>()
        for (s in list) {
            val r = runs.lastOrNull()
            if (r != null && r.second.weight == s.weight && r.second.reps == s.reps && r.second.seconds == s.seconds && r.second.plus == s.plus) {
                runs[runs.size - 1] = (r.first + 1) to r.second
            } else {
                runs.add(1 to s)
            }
        }
        if (runs.size > 2 && runs.all { it.first == 1 }) {
            return runs.joinToString(", ") { (_, s) ->
                val reps = "${s.reps}${if (s.plus) "+" else ""}"
                s.weight?.let { "${w(it)}×$reps" } ?: reps
            }
        }
        return runs.joinToString(", ") { (n, s) ->
            val what = s.seconds?.let { clock(it) } ?: "${s.reps}${if (s.plus) "+" else ""}"
            s.weight?.let { "$n × $what @ ${w(it)}" } ?: "$n × $what"
        }
    }
    val warm = sets.filter { it.warmup }
    val main = sets.filter { !it.warmup && !it.supplemental }
    val extra = sets.filter { it.supplemental }
    return listOfNotNull(
        warm.takeIf { it.isNotEmpty() }?.let { "Warm-up ${fold(it)}" },
        fold(main).takeIf { it.isNotEmpty() },
        extra.takeIf { it.isNotEmpty() }?.let { fold(it) },
    ).joinToString(" · ")
}

/** What Start keeps: training maxes by pool id. */
internal fun startMaxes(days: List<StartDayDto>): Map<String, Double> =
    days.flatMap { it.lifts }.filter { it.kind == "tm" && (it.value ?: 0.0) > 0 }
        .distinctBy { it.poolExerciseId }.associate { it.poolExerciseId to it.value!! }

/** What Start keeps: starting weights by pool id (not ones kept as last time). */
internal fun startWeightsOf(days: List<StartDayDto>): Map<String, Double> =
    days.flatMap { it.lifts }.filter { it.kind == "start" && !it.same && (it.value ?: 0.0) > 0 }
        .distinctBy { it.poolExerciseId }.associate { it.poolExerciseId to it.value!! }

/** A new program's finishers from the plan's (0.635): kept on kept days, the
 *  rest moved in weekday order to its days with none (other-days.ts). */
internal fun carryFinishers(current: Map<Int, String>, programDays: List<Int>): Map<Int, String> {
    val days = programDays.distinct().sorted()
    val out = mutableMapOf<Int, String>()
    val left = ArrayDeque<String>()
    current.entries.sortedBy { it.key }.forEach { (d, v) -> if (d in days) out[d] = v else left.addLast(v) }
    for (d in days) if (out[d] == null && left.isNotEmpty()) out[d] = left.removeFirst()
    return out
}
