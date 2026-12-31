package com.kairos.app.ui.workout

import com.kairos.app.ui.common.AccentOutlinedButton
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import com.kairos.app.data.remote.dto.CardioEntryDto
import com.kairos.app.data.remote.dto.Concept2DayDto
import com.kairos.app.data.remote.dto.SimplePlanDto
import com.kairos.app.ui.nav.KairosIcons
import com.kairos.app.ui.common.AnimatedDialog

/** What can be logged as cardio (the web's cardio.ts CARDIO_ACTIVITIES). */
private data class CardioKind(
    val key: String,
    val label: String,
    val meters: Boolean = false,
    val distance: Boolean = false,
    val load: Boolean = false,
)

private val CARDIO_KINDS = listOf(
    CardioKind(key = "row", label = "Row", meters = true),
    CardioKind(key = "run", label = "Run", distance = true),
    CardioKind(key = "ruck", label = "Ruck", distance = true, load = true),
    CardioKind(key = "hike", label = "Hike", distance = true),
    CardioKind(key = "walk", label = "Walk", distance = true),
    CardioKind(key = "jump_rope", label = "Jump rope"),
    CardioKind(key = "bike", label = "Bike", distance = true),
    CardioKind(key = "other", label = "Other"),
)

/** "7:45" → 465, "1:02:05" → 3725, "20" → 1200 (cardio.ts parseClock). */
internal fun parseClock(raw: String): Int? {
    val t = raw.trim()
    if (t.isEmpty()) return null
    t.toDoubleOrNull()?.let { min -> return if (min > 0 && min <= 24 * 60) Math.round(min * 60).toInt() else null }
    val m = Regex("""^(?:(\d+):)?(\d{1,2}):(\d{2})$""").find(t) ?: return null
    val h = m.groupValues[1].ifEmpty { "0" }.toInt()
    val mm = m.groupValues[2].toInt()
    val ss = m.groupValues[3].toInt()
    if (ss > 59 || (m.groupValues[1].isNotEmpty() && mm > 59)) return null
    val total = h * 3600 + mm * 60 + ss
    return if (total in 1..(24 * 3600)) total else null
}

/** A section heading with nothing from a plan under it (Warm-up, Cardio). */
@Composable
internal fun SectionLabel(title: String) {
    Text(
        title.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        letterSpacing = TextUnit(0.08f, TextUnitType.Em),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 6.dp, start = 2.dp),
    )
}

/** A Warm-up (or Mobility, v0.469) in the plan: Mark done (tap again to undo), or Skip. */
@Composable
internal fun WarmupCard(
    plan: SimplePlanDto,
    /** The day shown, for a one-day Switch (v0.510). */
    date: String?,
    onDone: (Boolean) -> Unit,
    onSkip: (Boolean) -> Unit,
    /** The routine was switched (v0.430): reload the day. */
    onChanged: () -> Unit = {},
    /** A sport on the day (v0.472): warm up for it or for the planned workout. */
    sport: SportChoice? = null,
    /** Added to this day only (v0.477): ✕ takes it off instead of Skip. */
    onRemove: (() -> Unit)? = null,
) {
    val finished = plan.done && !plan.skipped
    // Tapping the card opens its routine (steps and timers); the check
    // completes it without opening (v0.430).
    var open by remember { mutableStateOf(false) }
    if (open) {
        WarmupWindow(
            plannedWorkoutId = plan.plannedWorkoutId,
            date = date,
            routine = plan.routine,
            kind = routineKindOf(plan.category),
            sport = sport,
            done = finished,
            onDone = {
                onDone(true)
                open = false
            },
            onClose = { open = false },
            onChanged = onChanged,
        )
    }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f).clickable { open = true }.padding(vertical = 4.dp)) {
                Text(
                    plan.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                plan.routine?.takeIf { it.name != plan.name }?.let {
                    Text(
                        it.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
            }
            if (onRemove != null) {
                androidx.compose.material3.IconButton(onClick = onRemove) {
                    Icon(KairosIcons.Close, contentDescription = "Remove ${plan.name}", modifier = Modifier.size(18.dp))
                }
            } else if (!finished) {
                TextButton(onClick = { onSkip(!plan.skipped) }) { Text(if (plan.skipped) "Skipped" else "Skip") }
            }
            if (!plan.skipped) {
                // A hollow check in the theme colour that fills in once done
                // (v0.437); the card itself opens the routine.
                val primary = MaterialTheme.colorScheme.primary
                androidx.compose.foundation.layout.Box(
                    Modifier
                        .size(40.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(if (finished) primary else MaterialTheme.colorScheme.surface)
                        .border(1.5.dp, primary, androidx.compose.foundation.shape.CircleShape)
                        .clickable { onDone(!finished) }
                        .semantics { contentDescription = if (finished) "${plan.name} done" else "Mark ${plan.name} done" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        KairosIcons.Check,
                        contentDescription = null,
                        tint = if (finished) MaterialTheme.colorScheme.onPrimary else primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/**
 * The day's Cardio (the web's CardioCard): every row, run, ruck or other
 * cardio done that day, Concept2 rows included, how each felt, and adding
 * one. Any of them completes a Cardio plan.
 */
@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun CardioBlock(
    /** The card's title: the Cardio plan's name. */
    name: String,
    entries: List<CardioEntryDto>,
    concept2: Concept2DayDto?,
    checking: Boolean,
    saving: Boolean,
    error: String?,
    skippedPlan: SimplePlanDto?,
    onCheck: () -> Unit,
    onUndo: (String) -> Unit,
    onRemove: (String) -> Unit,
    onFeedback: (String, String?, String?) -> Unit,
    onLog: (String, Double?, Double?, Int?, Double?, () -> Unit) -> Unit,
    onSkip: ((Boolean) -> Unit)?,
    /** 0.623: Start the GPS tracker for a run, walk, hike or ruck. */
    onTrack: ((String) -> Unit)? = null,
    /** "Covered by Run · Wed Dec 30" (0.679.0): cardio logged for another day covers this one. */
    coveredBy: String? = null,
) {
    var adding by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<CardioEntryDto?>(null) }

    // One card for the day's cardio: the title with Concept2 (sync) and Add
    // on it, then each entry with how it felt.
    val skipped = skippedPlan != null && entries.isEmpty()
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // One row, the height of the other cards (v0.436): the title with
            // Concept2 under it, then Skip and Add — or, once something's
            // logged, a + to add another.
            Row(
                Modifier.fillMaxWidth().heightIn(min = 40.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (entries.size == 1) entries[0].name else name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                    if (entries.isEmpty() && coveredBy != null) {
                        Text(coveredBy, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (concept2?.connected == true) {
                        Row(
                            Modifier
                                .clickable(enabled = !checking) { onCheck() }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                KairosIcons.Sync,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                if (checking) "Checking Concept2\u2026" else "Check Concept2",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
                if (entries.isNotEmpty()) {
                    IconButton(onClick = { adding = true }) {
                        Icon(KairosIcons.Plus, contentDescription = "Add cardio", tint = MaterialTheme.colorScheme.primary)
                    }
                } else {
                    if (onSkip != null) {
                        TextButton(onClick = { onSkip(skippedPlan == null) }) { Text(if (skipped) "Skipped" else "Skip") }
                    }
                    if (!skipped) {
                        Button(onClick = { adding = true }) {
                            Icon(KairosIcons.Plus, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("Add", modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                }
            }
            concept2?.error?.takeIf { concept2.connected }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            entries.forEachIndexed { i, e ->
                if (i > 0 || entries.size > 1) HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        if (entries.size > 1) {
                            Text(e.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            if (e.concept2 != null) "From Concept2 · ${e.summary}" else e.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        e.concept2?.replaced?.let {
                            Text(
                                "Replaced $it",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    e.concept2?.takeIf { it.replaced != null }?.let { c ->
                        TextButton(onClick = { onUndo(c.resultId) }) { Text("Undo") }
                    }
                    // A Concept2 row comes from the rower: nothing to delete here.
                    if (e.concept2 == null) {
                        IconButton(onClick = { removing = e }) {
                            Icon(
                                KairosIcons.Trash,
                                contentDescription = "Remove ${e.name}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                EffortChooser(
                    question = "How did it feel?",
                    effort = e.effort,
                    hurt = e.hurt,
                    onChange = { eff, h -> onFeedback(e.sessionId, eff, h) },
                )
            }
        }
    }

    // Adding cardio opens its page (v0.491; was a sheet).
    if (adding) {
        AddCardioPage(saving = saving, error = error, onLog = onLog, onBack = { adding = false }, onTrack = onTrack?.let { t -> { kind: String -> adding = false; t(kind) } })
    }

    removing?.let { e ->
        AnimatedDialog(
            onDismissRequest = { removing = null },
            title = "Remove ${e.name}?",
            confirmButton = { TextButton(onClick = { onRemove(e.sessionId); removing = null }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancel") } },
        ) { Text(e.summary) }
    }
}

/** 0.623: kinds timed on the phone (Steady, Intervals, Stopwatch). */
private val CARDIO_TIMED = setOf("jump_rope", "bike", "other")

/** 0.623: what the GPS tracker records (ActivityTrack's TRACK_KINDS). */
private val CARDIO_TRACKED = setOf("run", "walk", "hike", "ruck")

/** A short how-to under the timer (0.623). Jump rope's is the warm-up library's. */
private fun cardioTip(kind: String): String? = when (kind) {
    "jump_rope" -> "Easy pace to warm up: small hops on the balls of the feet, wrists turn the rope."
    "bike" -> "Easy spin to warm up: you should be able to talk."
    else -> null
}

/** "30s", "1:00", "1:30". */
private fun shortSecs(sec: Int): String = if (sec < 60) "${sec}s" else clockText(sec)

/**
 * Add cardio, a full page (v0.491; was a sheet). 0.623: each kind gets its own
 * way in. Row: meters and time (Concept2 fills it on its own). Run, walk, hike
 * and ruck: Start the GPS tracker ([onTrack]), or type it in. Jump rope, bike
 * and other: a timer (Steady countdown, Intervals or Stopwatch) that saves the
 * time when it ends (bike fills the time and asks for the distance), or type
 * it in. The kind and each kind's timer are kept on this phone.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AddCardioPage(
    saving: Boolean,
    error: String?,
    onLog: (String, Double?, Double?, Int?, Double?, () -> Unit) -> Unit,
    onBack: () -> Unit,
    onTrack: ((String) -> Unit)? = null,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("kairos_cardio", android.content.Context.MODE_PRIVATE) }
    var kind by remember { mutableStateOf(prefs.getString("kind", "row")?.takeIf { k -> CARDIO_KINDS.any { it.key == k } } ?: "row") }
    var meters by remember { mutableStateOf("") }
    var distance by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("") }
    var load by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }
    // Typing it in: always open for Row; behind "Or enter it" for the others.
    var entering by remember { mutableStateOf(false) }
    val k = CARDIO_KINDS.first { it.key == kind }
    val timed = kind in CARDIO_TIMED
    val tracked = kind in CARDIO_TRACKED && onTrack != null
    val showForm = !(timed || tracked) || entering

    // This kind's timer, kept per kind.
    fun defMin() = if (kind == "jump_rope") 5 else 10
    fun defWork() = if (kind == "jump_rope") 30 else 60
    fun defRest() = if (kind == "jump_rope") 30 else 60
    fun defRounds() = if (kind == "jump_rope") 6 else 5
    var mode by remember(kind) { mutableStateOf(prefs.getString("$kind.mode", "COUNTDOWN") ?: "COUNTDOWN") }
    var minutes by remember(kind) { mutableStateOf(prefs.getInt("$kind.min", defMin())) }
    var work by remember(kind) { mutableStateOf(prefs.getInt("$kind.work", defWork())) }
    var rest by remember(kind) { mutableStateOf(prefs.getInt("$kind.rest", defRest())) }
    var rounds by remember(kind) { mutableStateOf(prefs.getInt("$kind.rounds", defRounds())) }
    fun saveTimer() = prefs.edit().putString("$kind.mode", mode).putInt("$kind.min", minutes)
        .putInt("$kind.work", work).putInt("$kind.rest", rest).putInt("$kind.rounds", rounds).apply()
    var running by remember { mutableStateOf(false) }
    var timerSaving by remember { mutableStateOf(false) }
    // A failed save frees Start again (the error shows on the page).
    androidx.compose.runtime.LaunchedEffect(error) { if (error != null) timerSaving = false }

    fun pickKind(key: String) {
        kind = key
        entering = false
        formError = null
        prefs.edit().putString("kind", key).apply()
    }

    com.kairos.app.ui.common.FullPage(title = "Add cardio", onBack = onBack) {
        com.kairos.app.ui.common.PageCard {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CARDIO_KINDS.forEach { c ->
                    ChoicePill(label = c.label, selected = kind == c.key) { pickKind(c.key) }
                }
            }
        }

        if (tracked) {
            com.kairos.app.ui.common.PageCard {
                SectionLabel("Track it")
                Button(
                    onClick = { onTrack?.invoke(if (ActivityTrack.session.value != null) "" else kind) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text("Start ${k.label.lowercase()}") }
                Text(
                    "GPS: distance, pace and the route. Saves when you finish.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (timed) {
            com.kairos.app.ui.common.PageCard {
                SectionLabel("Time it")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Triple("COUNTDOWN", "Steady", "$minutes min"),
                        Triple("INTERVALS", "Intervals", "${shortSecs(work)} / ${shortSecs(rest)} \u00d7 $rounds"),
                        Triple("STOPWATCH", "Stopwatch", "until you stop"),
                    ).forEach { (key, label, sub) ->
                        CardioTimerTile(
                            label = label,
                            sub = sub,
                            selected = mode == key,
                            modifier = Modifier.weight(1f),
                        ) { mode = key; saveTimer() }
                    }
                }
                when (mode) {
                    "COUNTDOWN" -> CardioStepRow(label = "Length", text = "$minutes min", onMinus = {
                        minutes = (minutes - 1).coerceAtLeast(1); saveTimer()
                    }, onPlus = { minutes = (minutes + 1).coerceAtMost(90); saveTimer() })
                    "INTERVALS" -> {
                        CardioStepRow(label = "Work", text = shortSecs(work), onMinus = {
                            work = (work - 5).coerceAtLeast(5); saveTimer()
                        }, onPlus = { work = (work + 5).coerceAtMost(600); saveTimer() })
                        CardioStepRow(label = "Rest", text = shortSecs(rest), onMinus = {
                            rest = (rest - 5).coerceAtLeast(0); saveTimer()
                        }, onPlus = { rest = (rest + 5).coerceAtMost(600); saveTimer() })
                        CardioStepRow(label = "Rounds", text = "$rounds", onMinus = {
                            rounds = (rounds - 1).coerceAtLeast(1); saveTimer()
                        }, onPlus = { rounds = (rounds + 1).coerceAtMost(50); saveTimer() })
                    }
                    else -> {}
                }
                cardioTip(kind)?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
                Button(
                    onClick = { running = true },
                    enabled = !saving && !timerSaving,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text(if (timerSaving) "Saving\u2026" else "Start") }
                Text(
                    if (k.distance) "Add the distance after, if the bike shows it." else "Saves itself when the timer ends.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (!showForm) {
            OutlinedCard(Modifier.fillMaxWidth().clickable { entering = true }) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (k.distance || k.meters) "Or enter it" else "Or enter the time", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Text("\u203a", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            com.kairos.app.ui.common.PageCard {
                if (timed || tracked) SectionLabel("Or enter it")
                if (k.meters) {
                    OutlinedTextField(
                        value = meters,
                        onValueChange = { meters = it.filter(Char::isDigit) },
                        label = { Text("Meters") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (k.distance) {
                    OutlinedTextField(
                        value = distance,
                        onValueChange = { distance = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Distance (mi)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                OutlinedTextField(
                    value = time,
                    onValueChange = { time = it.filter { ch -> ch.isDigit() || ch == ':' } },
                    label = { Text("Time (mm:ss)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (k.load) {
                    OutlinedTextField(
                        value = load,
                        onValueChange = { load = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Load (lb)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                (formError ?: error)?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Button(
                    enabled = !saving,
                    onClick = {
                        val secs = if (time.isBlank()) null else parseClock(time)
                        val m = if (k.meters) meters.toDoubleOrNull()?.takeIf { it > 0 } else null
                        val d = if (k.distance) distance.toDoubleOrNull()?.takeIf { it > 0 } else null
                        val l = if (k.load) load.toDoubleOrNull()?.takeIf { it > 0 } else null
                        formError = when {
                            time.isNotBlank() && secs == null -> "Time as mm:ss, like 7:45."
                            m == null && d == null && secs == null -> "Enter a time or a distance."
                            else -> null
                        }
                        if (formError == null) {
                            onLog(kind, m, d, secs, l) {
                                onBack()
                            }
                        }
                    },
                ) { Text(if (saving) "Saving\u2026" else "Save") }
            }
        }
        if (!showForm) {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }
    }

    if (running) {
        val plan = freeTimerPlan(type = mode, minutes = minutes, work = work, rest = rest, rounds = rounds)
        ConditioningTimer(
            workout = com.kairos.app.data.remote.dto.ConditioningPlanDto(name = k.label, type = mode),
            onLog = { _, _ -> running = false },
            onClose = { running = false },
            custom = plan,
            logging = false,
            onFinished = { secs ->
                if (secs <= 0) return@ConditioningTimer
                if (k.distance) {
                    // Bike: the time goes in the form; the distance is typed next.
                    running = false
                    time = clockText(secs)
                    entering = true
                } else {
                    timerSaving = true
                    onLog(kind, null, null, secs, null) {
                        timerSaving = false
                        running = false
                        onBack()
                    }
                }
            },
        )
    }
}

/** A timer choice on Add cardio (0.623): its name and what it runs. */
@Composable
private fun CardioTimerTile(label: String, sub: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
    val primary = MaterialTheme.colorScheme.primary
    Column(
        modifier
            .clip(shape)
            .background(if (selected) primary.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surface)
            .border(if (selected) 2.dp else 1.dp, if (selected) primary else MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(
            sub,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

/** A label with − value + (0.623). */
@Composable
private fun CardioStepRow(label: String, text: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        TextButton(onClick = onMinus) { Text("\u2212", style = MaterialTheme.typography.titleLarge) }
        Text(text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 4.dp))
        TextButton(onClick = onPlus) { Text("+", style = MaterialTheme.typography.titleLarge) }
    }
}
