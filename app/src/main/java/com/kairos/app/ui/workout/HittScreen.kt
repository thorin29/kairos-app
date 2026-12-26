package com.kairos.app.ui.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.kairos.app.data.remote.dto.HittDayEntryDto
import com.kairos.app.data.remote.dto.HittSectionDto
import com.kairos.app.data.remote.dto.HittSessionDto
import com.kairos.app.data.remote.dto.HittSetDto
import com.kairos.app.data.remote.dto.HittStateDto
import com.kairos.app.ui.common.AccentOutlinedButton
import com.kairos.app.ui.common.FullPage
import com.kairos.app.ui.common.PageCard
import com.kairos.app.ui.nav.KairosIcons
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A USMC HITT day on the day's list (0.660, the web's HittCard). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HittCard(entry: HittDayEntryDto, onOpen: () -> Unit) {
    OutlinedCard(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("HITT \u00b7 ${entry.title}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    if (entry.done) "Done" else if (entry.started) "In progress" else "USMC session card",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (entry.done) {
                Icon(KairosIcons.Check, contentDescription = "Done", tint = MaterialTheme.colorScheme.primary)
            } else {
                Text("Open", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * The session (0.660, the web's HittScreen): the card's sections top to
 * bottom. Lists tick off, primary lifts take their sets, circuits run on a
 * timer; it saves as it goes, and Finish logs it.
 */
@Composable
internal fun HittScreen(
    plannedWorkoutId: String,
    load: suspend (String) -> HittSessionDto?,
    save: suspend (String, HittStateDto, Boolean) -> HittSessionDto?,
    onClose: () -> Unit,
) {
    var session by remember { mutableStateOf<HittSessionDto?>(null) }
    var failed by remember { mutableStateOf(false) }
    var state by remember { mutableStateOf(HittStateDto()) }
    var timer by remember { mutableStateOf<Int?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(plannedWorkoutId) {
        val s = load(plannedWorkoutId)
        if (s == null) failed = true else {
            session = s
            state = s.state
        }
    }
    fun change(next: HittStateDto) {
        state = next
        pending?.cancel()
        pending = scope.launch {
            delay(600)
            save(plannedWorkoutId, next, false)
        }
    }
    fun tick(i: Int, on: Boolean = i !in state.ticks) {
        change(state.copy(ticks = if (on) (state.ticks + i).distinct() else state.ticks - i))
    }
    fun setLift(name: String, k: Int, count: Int, weight: Double?, reps: Int?, which: String) {
        val cur = state.lifts[name] ?: List(count) { HittSetDto() }
        val sets = cur.mapIndexed { j, x -> if (j != k) x else if (which == "w") x.copy(weight = weight) else x.copy(reps = reps) }
        change(state.copy(lifts = state.lifts + (name to sets)))
    }

    val s = session
    FullPage(title = s?.card?.title ?: "HITT", onBack = onClose) {
        if (failed) {
            Text("This session couldn't be loaded.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@FullPage
        }
        if (s == null) {
            Text("Loading\u2026", color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@FullPage
        }
        Text("USMC HITT \u00b7 week ${s.n}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val missing = s.gear.filter { !it.have }
        if (missing.isNotEmpty()) {
            PageCard {
                Text(
                    "Stand-ins until you add ${missing.joinToString(", ") { it.label.lowercase() }} on the Equipment page.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        s.card.sections.forEachIndexed { i, sec ->
            HittSectionCard(
                section = sec,
                done = i in state.ticks,
                rounds = state.rounds[i.toString()],
                lifts = state.lifts,
                last = s.last,
                onTick = { tick(i) },
                onStart = { timer = i },
                onLift = { name, k, count, w, r, which -> setLift(name, k, count, w, r, which) },
            )
        }
        Button(
            onClick = {
                pending?.cancel()
                saving = true
                scope.launch {
                    save(plannedWorkoutId, state, true)
                    onClose()
                }
            },
            enabled = !saving,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (s.done) "Save" else "Finish") }
    }
    val run = timer?.let { s?.card?.sections?.getOrNull(it) }
    val c = run?.circuit
    if (run != null && c != null) {
        val at = timer ?: 0
        CircuitTimer(
            title = run.title,
            names = run.lines.map { it.standIn ?: it.name },
            work = c.work,
            rest = c.rest,
            rounds = c.rounds,
            onDone = { n ->
                val next = state.copy(rounds = state.rounds + (at.toString() to n))
                change(if (n >= c.rounds) next.copy(ticks = (next.ticks + at).distinct()) else next)
            },
            onClose = { timer = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HittSectionCard(
    section: HittSectionDto,
    done: Boolean,
    rounds: Int?,
    lifts: Map<String, List<HittSetDto>>,
    last: Map<String, List<HittSetDto>>,
    onTick: () -> Unit,
    onStart: () -> Unit,
    onLift: (String, Int, Int, Double?, Int?, String) -> Unit,
) {
    PageCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(section.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            section.circuit?.let { c ->
                Text(
                    "${c.rounds} \u00d7 ${c.work} s / ${c.rest} s",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
            FilterChip(selected = done, onClick = onTick, label = { Text("Done") })
        }
        section.text?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        if (section.part != "lifts") {
            section.lines.forEach { l ->
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            l.name,
                            style = MaterialTheme.typography.bodyMedium,
                            textDecoration = if (l.standIn != null) TextDecoration.LineThrough else null,
                            color = if (l.standIn != null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        )
                        l.standIn?.let { Text(it, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium) }
                        l.marker?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    if (section.part != "circuit" && l.shown.isNotBlank()) {
                        Text(l.shown, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            section.lines.forEach { l ->
                val name = l.standIn ?: l.name
                val count = l.sets ?: 1
                val sets = lifts[name].orEmpty()
                val prior = last[name].orEmpty()
                Row {
                    Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    Text(l.shown, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                repeat(count) { j ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${j + 1}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(20.dp))
                        OutlinedTextField(
                            value = sets.getOrNull(j)?.weight?.let { w -> if (w % 1.0 == 0.0) w.toInt().toString() else w.toString() } ?: "",
                            onValueChange = { v -> onLift(name, j, count, v.toDoubleOrNull(), null, "w") },
                            placeholder = { Text(prior.getOrNull(j)?.weight?.let { w -> "${w.toInt()} lb" } ?: "lb") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = sets.getOrNull(j)?.reps?.toString() ?: "",
                            onValueChange = { v -> onLift(name, j, count, null, v.toIntOrNull(), "r") },
                            placeholder = { Text("${l.reps ?: ""} reps") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        if (section.part == "circuit" && section.circuit != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AccentOutlinedButton(onClick = onStart) { Text("Start") }
                rounds?.let { Text("$it of ${section.circuit.rounds} rounds", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        section.notes?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
