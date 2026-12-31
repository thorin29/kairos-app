package com.kairos.app.ui.workout

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kairos.app.data.remote.dto.PoolExerciseDto
import com.kairos.app.ui.common.AnimatedDialog
import com.kairos.app.ui.common.rememberContainer
import com.kairos.app.ui.nav.KairosIcons
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * One planned movement's sets for a day, laid out as the mockup: the movement's
 * name in the top bar with Swap beside it and "Last: Oct 23" under it; each set
 * a small card reading "[165] lb × [3]" (the boxes fill the row), last time's
 * numbers greyed inside them and never typed over.
 * ✓ saves a set, × removes one (a saved set asks first). Skip / Calculator /
 * Log stay along the bottom, above the system bar. Log and Back both keep
 * anything typed but not ticked.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MovementSetsScreen(
    date: String,
    plannedWorkoutId: String,
    slotId: String,
    name: String,
    metric: String,
    unit: String,
    late: Boolean,
    onDone: () -> Unit,
    /** The use button's label and the weight to start on (0 = empty bar). */
    /** Label, weight, bar ("ez" for an EZ bar movement, v0.515, or ""). */
    onOpenCalculator: (String, Double, String) -> Unit,
    usedWeight: String?,
    onWeightConsumed: () -> Unit,
    onOpenPrograms: () -> Unit = {},
) {
    val container = rememberContainer()
    val vm: MovementSetsViewModel = viewModel(
        key = "sets:$date:$plannedWorkoutId:$slotId",
        factory = viewModelFactory {
            initializer {
                MovementSetsViewModel(
                    session = container.sessionRepository,
                    date = date,
                    plannedWorkoutId = plannedWorkoutId,
                    slotId = slotId,
                    metric = metric,
                    unit = unit,
                    late = late,
                )
            }
        },
    )
    val ui by vm.ui.collectAsState()
    val sideSettings = rememberTimerSettings()
    // A day still to come (v0.527): the planned sets and weights, read-only —
    // nothing to log, swap or skip, and leaving saves nothing.
    val preview = date > java.time.LocalDate.now().toString()
    var swapping by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    // Log with sets still to do asks first (v0.439); yes logs without them and
    // finishes the movement (v0.569).
    var confirmLeave by remember { mutableStateOf(false) }
    if (confirmLeave) {
        val left = vm.unfinishedCount()
        AnimatedDialog(
            onDismissRequest = { confirmLeave = false },
            title = "Log with missed sets?",
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { confirmLeave = false }) { Text("Keep going") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = {
                    confirmLeave = false
                    vm.leave(logTyped = true)
                }) { Text("Log") }
            },
        ) {
            Text("$left ${if (left == 1) "set isn't" else "sets aren't"} done. ${if (left == 1) "It won't" else "They won't"} be logged, and this movement will be finished.")
        }
    }
    // A timed movement's timer (v0.427): its time fills the set.
    // The rows one timer run fills (0.634): one set, or a pair of sides.
    var timing by remember { mutableStateOf<List<Int>?>(null) }

    LaunchedEffect(ui.done) { if (ui.done) onDone() }
    LaunchedEffect(usedWeight) {
        val w = usedWeight
        if (w != null) {
            vm.useWeight(w)
            onWeightConsumed()
        }
    }
    BackHandler { if (preview) onDone() else vm.leave() }

    val isWeight = metric == "WEIGHT"
    // An EZ bar movement (v0.515): plates instead of remove, on the EZ bar.
    val ez = isEzBar(name = ui.doingName ?: name, metric = metric) || (metric == "WEIGHT" && ui.bar == "ez")
    // A lift on a bar (v0.569): plates in place of remove, like a program's fixed sets.
    val onBar = metric == "WEIGHT" && ui.bar != null
    val swapped = ui.doingId != null && ui.doingId != slotId

    Scaffold(
        topBar = {
            // The movement is the page: its name up top with Swap beside it
            // (you're swapping what the title says), and when it was last done
            // or the save status under it.
            TopAppBar(
                title = {
                    Column {
                        // A long name shrinks to fit on one line before it's cut
                        // off (v0.473), so the bar keeps its height.
                        FitTitle(text = if (swapped) ui.doingName ?: name else name)
                        val status = when {
                            preview -> "Preview \u00b7 ${dayName(date)}"
                            ui.status.isNotBlank() -> ui.status
                            // How it felt after the date (v0.632): "Last: Dec 1 · Solid".
                            ui.lastDate != null -> "Last: ${shortDate(ui.lastDate!!)}" +
                                (EFFORTS.firstOrNull { it.first == ui.lastEffort }?.let { " · ${it.second}" } ?: "")
                            else -> ""
                        }
                        val sub = listOfNotNull(
                            if (swapped) "instead of $name" else null,
                            status.ifBlank { null },
                        ).joinToString(" · ")
                        if (sub.isNotBlank()) {
                            Text(
                                sub,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (status.startsWith("Not")) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { if (preview) onDone() else vm.leave() }) {
                        Icon(KairosIcons.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    MovementInfoButton(
                        name = if (swapped) ui.doingName ?: name else name,
                        onClick = { showInfo = true },
                    )
                    if (!preview) Box(Modifier.padding(end = 12.dp)) {
                        if (swapped) {
                            SmallPill(label = "Undo", icon = false) { vm.swapTo(null) }
                        } else if (!ui.skipped && !ui.loading) {
                            // Just the icon (v0.473): more room for the name.
                            SwapIconButton { vm.loadPool(); swapping = true }
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (!ui.loading && !preview) {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    // Above the gesture bar, so rounded screen corners never
                    // clip the tiles.
                    Column(Modifier.navigationBarsPadding()) {
                        HorizontalDivider()
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            WorkoutActionTile(
                                icon = KairosIcons.Moon,
                                label = if (ui.skipped) "Skipped" else "Skip",
                                modifier = Modifier.weight(1f),
                                highlighted = !ui.skipped,
                                fixedHeight = 64.dp,
                            ) { vm.toggleSkip() }
                            val timed = metric == "DURATION"
                            WorkoutActionTile(
                                icon = if (timed) KairosIcons.Timer else KairosIcons.Dumbbell,
                                label = if (timed) "Timer" else "Calculator",
                                modifier = Modifier.weight(1f),
                                highlighted = (isWeight || timed) && !ui.skipped,
                                enabled = (isWeight || timed) && !ui.skipped,
                                fixedHeight = 64.dp,
                            ) {
                                if (timed) {
                                    vm.openToolFor(null)
                                    timing = vm.nextTimerKeys().takeIf { it.isNotEmpty() }
                                } else {
                                    vm.openToolFor(null)
                                    onOpenCalculator("Use for set ${vm.nextUnsavedIndex()}", 0.0, if (ez) "ez" else "")
                                }
                            }
                            WorkoutActionTile(
                                icon = KairosIcons.Check,
                                label = "Log",
                                modifier = Modifier.weight(1f),
                                highlighted = !ui.skipped,
                                enabled = !ui.leaving,
                                loading = ui.leaving,
                                filled = true,
                                fixedHeight = 64.dp,
                            ) { if (vm.unfinishedCount() > 0) confirmLeave = true else vm.leave(logTyped = true) }
                        }
                    }
                }
            }
        },
    ) { inner ->
        Box(Modifier.padding(inner).fillMaxSize()) {
            if (ui.loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                        .then(
                            if (preview) {
                                Modifier
                                    .alpha(0.55f)
                                    .pointerInput(Unit) { swallowPresses() }
                            } else {
                                Modifier
                            },
                        ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Only while nothing is logged that day (v0.455): a day already
                    // logged isn't late, as on the day page (v0.431). Skipped on
                    // purpose isn't late either (0.641): it says so, with Undo.
                    if (ui.skipped) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                if (late) "${dayName(date)} · skipped" else "Skipped",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (!preview) SmallPill(label = "Undo", icon = false) { vm.toggleSkip() }
                        }
                    } else if (late && ui.rows.none { it.saved }) {
                        Text(
                            "${dayName(date)} · logging late",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    // Best weight at the usual rep counts; a chip turns green
                    // with today's weight once it's beaten.
                    ui.suggestion?.takeIf { !ui.skipped && !preview }?.let { sg ->
                        SuggestionCard(
                            title = sg.title,
                            why = sg.why,
                            actions = sg.actions.map { it.answer to it.label },
                        ) { answer ->
                            vm.answerSuggestion(answer)
                            when (answer) {
                                "swap" -> { vm.loadPool(); swapping = true }
                                "programs" -> onOpenPrograms()
                            }
                        }
                    }

                    // The program, its week and cycle (v0.561: no "Today <sets>"
                    // on a program's lift); a lift without a program shows its sets.
                    val targetLine = ui.targetTitle.ifBlank { ui.targetScheme }
                    if (targetLine.isNotBlank()) {
                        Text(targetLine, style = MaterialTheme.typography.labelLarge)
                    }
                    if (ui.targetUp.isNotBlank()) {
                        Text(
                            ui.targetUp,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF047857),
                        )
                    }

                    // A hold's best time (0.685.0), green once beaten today.
                    val holdBest = ui.bestSeconds
                    val holdTop = vm.holdTop()
                    if (holdBest != null && holdTop != null) {
                        HoldBestChip(seconds = holdTop, beaten = holdTop > holdBest)
                    }
                    val chips = if (isWeight && ui.repsUnit == null) vm.recordChips() else emptyList()
                    if (chips.isNotEmpty()) {
                        val now = vm.todayAt()
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            chips.forEach { c ->
                                val today = now[c.reps]
                                RecordChip(
                                    reps = c.reps,
                                    weight = if (today != null && today > c.weight) today else c.weight,
                                    beaten = today != null && today > c.weight,
                                )
                            }
                        }
                    }

                    // Warm-up, main and supplemental sets each under their own
                    // heading, numbered from 1 (v0.431).
                    fun groupOf(r: SetRow): String = if (r.warmup) "warm" else if (r.supplemental) "supp" else "main"
                    val grouped = ui.rows.any { it.warmup || it.supplemental }
                    val supp = ui.rows.filter { it.supplemental }
                    val suppLabel = if (supp.isNotEmpty()) "${supp.size} \u00d7 ${supp.first().hintR ?: ""}" else ""
                    // A side-at-a-time movement's two sides are one set (0.634).
                    val paired = ui.sides && !grouped
                    @Composable
                    fun setRow(i: Int) {
                        val r = ui.rows[i]
                        val grp = groupOf(r)
                        val second = paired && i % 2 == 1
                        if (grouped && (i == 0 || groupOf(ui.rows[i - 1]) != grp)) {
                            Text(
                                when (grp) {
                                    "warm" -> "WARM-UP"
                                    "supp" -> suppLabel
                                    else -> "MAIN SETS"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = if (i == 0) 0.dp else 10.dp),
                            )
                        }
                        // Greyed out while skipped (0.641).
                        Box(Modifier.alpha(if (ui.skipped) 0.4f else 1f)) {
                        SetCard(
                            index = if (grouped) ui.rows.take(i).count { groupOf(it) == grp } + 1 else if (paired) i / 2 + 1 else i + 1,
                            row = r,
                            vm = vm,
                            metric = metric,
                            unit = unit,
                            sub = withSide(
                                side = if (ui.sides && !grouped) sideOf(i, sideSettings.rightFirst) else null,
                                sub = when {
                                    r.added -> "Added today"
                                    ui.lastSets.getOrNull(i) != null ->
                                        "Last time " + MovementSetsViewModel.fmtSet(ui.lastSets[i], metric, unit = ui.holdUnit)
                                    else -> ""
                                },
                            ),
                            newBest = if (r.saved && vm.isNewBest(r)) vm.valueOf(r).reps else null,
                            holdBest = vm.isHoldBest(r),
                            jump = vm.jumpFor(r),
                            enabled = !ui.skipped,
                            strict = vm.strict() || ez || onBar,
                            onPlates = { w ->
                                vm.openToolFor(r.key)
                                onOpenCalculator("Use for set ${i + 1}", w, if (ez) "ez" else "")
                            },
                            repsUnit = ui.repsUnit,
                            holdUnit = ui.holdUnit,
                            onTimer = if (metric == "DURATION" && !preview && !second) ({ timing = vm.timerKeys(r.key) }) else null,
                            pairSecond = second,
                            shape = pairShape(sides = paired, i = i, size = ui.rows.size),
                        )
                        }
                    }
                    if (paired) {
                        for (a in ui.rows.indices step 2) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                setRow(a)
                                if (a + 1 < ui.rows.size) setRow(a + 1)
                            }
                        }
                    } else {
                        ui.rows.indices.forEach { i -> setRow(i) }
                    }

                    if (!ui.skipped) {
                        Row(
                            Modifier.padding(top = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PillButton(label = "Add set", icon = true) { vm.addSet() }
                            if (!vm.anyEntered() && vm.hasHints()) {
                                PillButton(label = "Same as last time", tinted = true) { vm.sameAsLast() }
                            }
                        }
                    }

                    if (!ui.skipped && ui.rows.any { it.saved }) {
                        FeedbackCard(
                            name = if (swapped) ui.doingName ?: name else name,
                            effort = ui.effort,
                            hurt = ui.hurt,
                            onChange = { e, h -> vm.setFeedback(e, h) },
                        )
                    }
                }
            }
        }
    }

    ui.confirmKey?.let { key ->
        val i = ui.rows.indexOfFirst { it.key == key }
        val row = ui.rows.getOrNull(i)
        AnimatedDialog(
            onDismissRequest = { vm.keep() },
            title = "Remove set ${i + 1}?",
            confirmButton = {
                TextButton(onClick = { vm.remove(key) }) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { vm.keep() }) { Text("Keep") } },
        ) { if (row != null) Text(MovementSetsViewModel.fmtSet(vm.valueOf(row), metric)) }
    }

    if (swapping) {
        SetsSwapDialog(
            pool = ui.pool,
            slotId = slotId,
            title = "Swap $name",
            onPick = { vm.swapTo(it); swapping = false },
            onDismiss = { swapping = false },
        )
    }
    if (showInfo) {
        MovementInfoDialog(
            name = if (swapped) ui.doingName ?: name else name,
            about = ui.about,
            onDismiss = { showInfo = false },
        )
    }
    timing?.let { keys ->
        // One set (0.634): a get-ready, the hold (each side, with the time to
        // switch), then it ends and its time fills that set to tick.
        SidesTimer(
            name = if (swapped) ui.doingName ?: name else name,
            sets = keys.size,
            onDone = { list ->
                timing = null
                vm.fillSecondsFor(keys, list)
            },
            onClose = { timing = null },
            sides = ui.sides,
            setNo = ui.rows.indexOfFirst { it.key == keys.first() }.let { if (ui.sides) it / 2 + 1 else it + 1 },
        )
    }
}

/** One set: its number, "[165] lb × [3]", ✓ and ×, and last time's set. */
@Composable
private fun SetCard(
    index: Int,
    row: SetRow,
    vm: MovementSetsViewModel,
    metric: String,
    unit: String,
    sub: String,
    /** Reps of a set no earlier set matched, or null. */
    newBest: Int?,
    /** A hold longer than any before (0.685.0): "New best". */
    holdBest: Boolean = false,
    /** Percent over the recent top, when it's a big jump. */
    jump: Int? = null,
    enabled: Boolean,
    /** A program fixed this set's weight, or it's on a bar (v0.569): plates
     *  instead of remove. */
    strict: Boolean = false,
    onPlates: (Double) -> Unit = {},
    /** A carry's reps are a distance (v0.447): "yd" / "m". */
    repsUnit: String? = null,
    /** A timed hold with a weight in hand (v0.487.1): a weight beside the time. */
    holdUnit: String? = null,
    /** A timed set (0.634): its own timer where × was; a long press still removes it. */
    onTimer: (() -> Unit)? = null,
    /** The second side of a pair (0.634): the pair's timer is on the first row. */
    pairSecond: Boolean = false,
    shape: androidx.compose.ui.graphics.Shape = CardDefaults.outlinedShape,
    /** A pyramid's set (0.652): its sets are the rungs, so no remove. */
    fixed: Boolean = false,
) {
    OutlinedCard(
        Modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (row.saved) MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)
            else MaterialTheme.colorScheme.surface,
        ),
    ) {
        Column(
            Modifier.padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Column(Modifier.width(if (row.pct != null) 34.dp else 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (pairSecond) "" else "$index", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                    row.pct?.let { p ->
                        Text(
                            "${kotlin.math.round(p * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                    }
                }
                when (metric) {
                    "WEIGHT" -> {
                        SetField(
                            value = row.w,
                            hint = vm.hintW(row)?.let { MovementSetsViewModel.fmt(it) } ?: "wt",
                            label = "Weight, set $index",
                            decimal = true,
                            enabled = enabled,
                            modifier = Modifier.width(88.dp),
                        ) { vm.onWeight(row.key, it) }
                        UnitText(unit)
                        UnitText("×")
                        SetField(
                            value = row.r,
                            hint = row.hintR?.let { "$it${if (row.plus) "+" else ""}" } ?: "rep",
                            label = if (repsUnit == "lengths") "Lengths, set $index" else if (repsUnit != null) "Distance, set $index" else "Reps, set $index",
                            decimal = false,
                            enabled = enabled,
                            modifier = Modifier.width(if (repsUnit != null) 76.dp else 68.dp),
                        ) { vm.onReps(row.key, it) }
                        if (repsUnit != null) UnitText(repsUnit)
                        Spacer(Modifier.weight(1f))
                    }
                    "DURATION" -> {
                        if (holdUnit != null) {
                            SetField(
                                value = row.w,
                                hint = vm.hintW(row)?.let { MovementSetsViewModel.fmt(it) } ?: "wt",
                                label = "Weight, set $index",
                                decimal = true,
                                enabled = enabled,
                                modifier = Modifier.width(76.dp),
                            ) { vm.onWeight(row.key, it) }
                            UnitText(holdUnit)
                        }
                        // Minutes and seconds, typed like a microwave (v0.449).
                        ClockField(
                            seconds = row.s,
                            hint = row.hintS?.let { clockOf(it) } ?: "0:00",
                            label = "Time, set $index",
                            enabled = enabled,
                            modifier = Modifier.width(96.dp),
                        ) { vm.onSeconds(row.key, it) }
                        Spacer(Modifier.weight(1f))
                    }
                    else -> {
                        SetField(
                            value = row.r,
                            hint = row.hintR?.toString() ?: "0",
                            label = "Reps, set $index",
                            decimal = false,
                            enabled = enabled,
                            modifier = Modifier.width(68.dp),
                        ) { vm.onReps(row.key, it) }
                        UnitText("reps")
                        Spacer(Modifier.weight(1f))
                    }
                }
                // A Max test single (0.683.0): ✕ marks it missed, beside its ✓.
                if (row.attempt) {
                    val missRed = Color(0xFFB91C1C)
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (row.missed) missRed else MaterialTheme.colorScheme.surface)
                            .border(1.dp, if (row.missed) missRed else MaterialTheme.colorScheme.outlineVariant, CircleShape)
                            .clickable(enabled = enabled) { vm.miss(row.key) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            KairosIcons.Close,
                            contentDescription = if (row.missed) "Undo missed: set $index" else "Missed: set $index",
                            tint = if (row.missed) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                // ✓ fills in once the set is saved (made, not missed).
                val made = row.saved && !row.missed
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (made) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                        .border(
                            1.dp,
                            if (made) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                            CircleShape,
                        )
                        .clickable(enabled = enabled) { vm.tick(row.key) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        KairosIcons.Check,
                        contentDescription = if (made) "Undo set $index" else "Done: set $index",
                        tint = if (made) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                // A pair's or circuit's set on a bar keeps its plates (0.662.2);
                // only removing is off there.
                // A Max test single's ✕ takes the plates' place (0.683.0): no room for both.
                if (row.attempt) {
                    // nothing more
                } else if (fixed && !strict) Box(Modifier.size(36.dp)) else if (onTimer != null || pairSecond) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .then(
                                if (onTimer == null) Modifier
                                else Modifier.combinedClickable(
                                    enabled = enabled,
                                    onClick = onTimer,
                                    onLongClick = { vm.askRemove(row.key) },
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (onTimer != null) {
                            Icon(
                                KairosIcons.Timer,
                                contentDescription = "Timer for set $index",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                } else Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(enabled = enabled) {
                            if (strict) onPlates(vm.valueOf(row).weight ?: 0.0) else vm.askRemove(row.key)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (strict) KairosIcons.Dumbbell else KairosIcons.Close,
                        contentDescription = if (strict) "Plates for set $index" else "Remove set $index",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(if (strict) 18.dp else 16.dp),
                    )
                }
            }
            if (sub.isNotBlank() || newBest != null || holdBest) {
                Row(Modifier.fillMaxWidth().padding(start = 28.dp, end = 8.dp)) {
                    Text(
                        sub,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    if (holdBest && newBest == null) {
                        Text(
                            "New best",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = goodGreen(),
                        )
                    }
                    if (newBest != null) {
                        Text(
                            // A carry's "reps" are a distance (0.681.0): "for 40 yd".
                            "New best for $newBest " + when {
                                repsUnit != null -> repsUnit
                                newBest == 1 -> "rep"
                                else -> "reps"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = goodGreen(),
                        )
                    }
                }
            }
            if (jump != null) {
                Text(
                    "$jump% over your recent top. Make sure it's the weight you meant.",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = warnAmber(),
                    modifier = Modifier.padding(start = 28.dp, end = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun UnitText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** The Log workout card's number box: same width, hint greyed inside. */
@Composable
private fun SetField(
    value: String,
    hint: String,
    label: String,
    decimal: Boolean,
    enabled: Boolean,
    modifier: Modifier,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        placeholder = { Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)) },
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        modifier = modifier.semantics { contentDescription = label },
    )
}

/** Seconds as m:ss ("2:06"). */
internal fun clockOf(seconds: Int): String = "${seconds / 60}:" + (seconds % 60).toString().padStart(2, '0')

/** What was typed ("2:06", "2:065") → seconds as text; digits fill from the right. */
internal fun secondsFromTyped(typed: String): String {
    val d = typed.filter { it.isDigit() }.trimStart('0').take(4)
    if (d.isEmpty()) return ""
    val n = d.toInt()
    return ((n / 100) * 60 + n % 100).toString()
}

/** A time in minutes and seconds: shows m:ss, typed digits fill from the right. */
@Composable
private fun ClockField(
    seconds: String,
    hint: String,
    label: String,
    enabled: Boolean,
    modifier: Modifier,
    onChange: (String) -> Unit,
) {
    val shown = seconds.toIntOrNull()?.let { clockOf(it) } ?: ""
    OutlinedTextField(
        value = androidx.compose.ui.text.input.TextFieldValue(
            text = shown,
            selection = androidx.compose.ui.text.TextRange(shown.length),
        ),
        onValueChange = { v -> onChange(secondsFromTyped(v.text)) },
        placeholder = { Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)) },
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier.semantics { contentDescription = label },
    )
}

/** Add set / Same as last time: the Swap pill's shape, a size up. */
@Composable
private fun PillButton(label: String, icon: Boolean = false, tinted: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .heightIn(min = 36.dp)
            .clip(shape)
            .background(
                if (tinted) MaterialTheme.colorScheme.primary.copy(alpha = 0.07f)
                else MaterialTheme.colorScheme.surface,
            )
            // Accent-outlined like every secondary button (v0.435).
            .border(1.dp, MaterialTheme.colorScheme.primary, shape)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon) {
            Icon(KairosIcons.Plus, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
        }
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** Amber for a check-this note, as on the web. */
@Composable
private fun warnAmber() = if (com.kairos.app.ui.theme.KairosThemeState.dark) Color(0xFFFCD34D) else Color(0xFFB45309)

/**
 * One suggestion: what and why, with its choices (the first filled). Never
 * applied on its own; answering hides it for the day. Shared with the log page.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SuggestionCard(
    title: String,
    why: String,
    actions: List<Pair<String, String>>,
    onAnswer: (String) -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val accent = MaterialTheme.colorScheme.primary
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            // Stands out from the grey page and the white cards (0.642.1):
            // white, an accent edge and a stripe down the left.
            .background(MaterialTheme.colorScheme.surface)
            .drawBehind { drawRect(color = accent, size = androidx.compose.ui.geometry.Size(4.dp.toPx(), size.height)) }
            .border(1.dp, accent.copy(alpha = 0.45f), shape)
            .padding(start = 18.dp, top = 14.dp, end = 14.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(why, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            actions.forEachIndexed { i, (answer, label) ->
                ChoicePill(label = label, selected = i == 0) { onAnswer(answer) }
            }
        }
    }
}

/** Green for a record, as on the web (emerald). */
@Composable
private fun goodGreen() = if (com.kairos.app.ui.theme.KairosThemeState.dark) Color(0xFF6EE7B7) else Color(0xFF047857)

/** "Best 0:52": a hold's longest time (0.685.0). */
@Composable
private fun HoldBestChip(seconds: Int, beaten: Boolean) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .clip(shape)
            .background(if (beaten) goodGreen().copy(alpha = 0.10f) else MaterialTheme.colorScheme.surface)
            .border(1.dp, if (beaten) goodGreen().copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text("Best", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (beaten) goodGreen() else MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** "5 reps 165": a best at one rep count. */
@Composable
private fun RecordChip(reps: Int, weight: Double, beaten: Boolean) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .clip(shape)
            .background(
                if (beaten) goodGreen().copy(alpha = 0.10f) else MaterialTheme.colorScheme.surface,
            )
            .border(1.dp, if (beaten) goodGreen().copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            "$reps ${if (reps == 1) "rep" else "reps"}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            MovementSetsViewModel.fmt(weight),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (beaten) goodGreen() else MaterialTheme.colorScheme.onSurface,
        )
    }
}

internal val EFFORTS = listOf("EASY" to "Easy", "SOLID" to "Solid", "HARD" to "Hard", "TOO_HARD" to "Too hard")
internal val HURT_AREAS = listOf(
    "NECK" to "Neck",
    "SHOULDER" to "Shoulder",
    "ELBOW" to "Elbow",
    "WRIST" to "Wrist",
    "UPPER_BACK" to "Upper back",
    "LOWER_BACK" to "Lower back",
    "HIP" to "Hip",
    "KNEE" to "Knee",
    "ANKLE" to "Ankle",
    "OTHER" to "Somewhere else",
)

/** "How did bench feel?" Easy / Solid / Hard / Too hard, and Something hurt?
 *  opening the areas. Same words and keys as the web (catalog.ts). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeedbackCard(
    name: String,
    effort: String?,
    hurt: String?,
    onChange: (String?, String?) -> Unit,
) {
    OutlinedCard(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Column(Modifier.padding(14.dp)) {
            EffortChooser(
                question = "How did ${name.lowercase()} feel?",
                effort = effort,
                hurt = hurt,
                onChange = onChange,
            )
        }
    }
}

/**
 * "How did it feel?" for any workout (v0.426.1, the web's EffortPicker): a
 * four-step slider (Easy, Solid, Hard, Too hard) with a check to lock it in,
 * and a small bandage for "something hurt" that opens the areas in a dialog.
 * Moving the slider after locking asks for the check again.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EffortChooser(
    question: String,
    effort: String?,
    hurt: String?,
    onChange: (String?, String?) -> Unit,
) {
    val saved = EFFORTS.indexOfFirst { it.first == effort }
    var draft by remember(effort) { mutableStateOf<Float?>(null) }
    var open by remember { mutableStateOf(false) }
    val value = draft ?: (if (saved >= 0) saved.toFloat() else 1f)
    val unset = saved < 0 && draft == null
    val index = kotlin.math.round(value).toInt().coerceIn(0, EFFORTS.lastIndex)
    val locked = saved >= 0 && (draft == null || index == saved)
    val hurtLabel = HURT_AREAS.firstOrNull { it.first == hurt }?.second
    val primary = MaterialTheme.colorScheme.primary

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(question, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            if (hurtLabel != null) {
                Text(hurtLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
            }
            IconButton(onClick = { open = true }) {
                Icon(
                    KairosIcons.Bandage,
                    contentDescription = if (hurtLabel != null) "Hurt: $hurtLabel" else "Something hurt?",
                    tint = if (hurtLabel != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                androidx.compose.material3.Slider(
                    value = value,
                    onValueChange = { draft = it },
                    valueRange = 0f..EFFORTS.lastIndex.toFloat(),
                    steps = EFFORTS.size - 2,
                    colors = androidx.compose.material3.SliderDefaults.colors(
                        thumbColor = if (unset) MaterialTheme.colorScheme.outline else primary,
                        activeTrackColor = if (unset) MaterialTheme.colorScheme.outlineVariant else primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant,
                        activeTickColor = Color.Transparent,
                        inactiveTickColor = Color.Transparent,
                    ),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    EFFORTS.forEachIndexed { i, (_, label) ->
                        val on = !unset && i == index
                        Text(
                            label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (on) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.clickable { draft = i.toFloat() },
                        )
                    }
                }
            }
            if (locked) {
                androidx.compose.material3.FilledIconButton(onClick = {}, modifier = Modifier.size(44.dp)) {
                    Icon(KairosIcons.Check, contentDescription = "Saved: ${EFFORTS[saved].second}")
                }
            } else {
                androidx.compose.material3.OutlinedIconButton(
                    onClick = {
                        onChange(EFFORTS[index].first, hurt)
                        draft = null
                    },
                    border = androidx.compose.foundation.BorderStroke(2.dp, primary),
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(KairosIcons.Check, contentDescription = "Save: ${EFFORTS[index].second}", tint = primary)
                }
            }
        }
    }

    if (open) {
        AnimatedDialog(
            onDismissRequest = { open = false },
            title = "Something hurt?",
            confirmButton = { TextButton(onClick = { open = false }) { Text("Close") } },
            dismissButton = if (hurt != null) {
                {
                    TextButton(onClick = {
                        onChange(effort, null)
                        open = false
                    }) { Text("Nothing hurt") }
                }
            } else {
                null
            },
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HURT_AREAS.forEach { (key, label) ->
                    ChoicePill(label = label, selected = false, warn = hurt == key) {
                        onChange(effort, key)
                        open = false
                    }
                }
            }
        }
    }
}

/** A choice pill: filled when chosen, red-tinted for a hurt area. */
@Composable
internal fun ChoicePill(label: String, selected: Boolean, warn: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    val err = MaterialTheme.colorScheme.error
    Box(
        Modifier
            .heightIn(min = 40.dp)
            .clip(shape)
            .background(
                when {
                    selected -> MaterialTheme.colorScheme.primary
                    warn -> err.copy(alpha = 0.08f)
                    else -> MaterialTheme.colorScheme.surface
                },
            )
            .border(
                1.dp,
                when {
                    selected -> MaterialTheme.colorScheme.primary
                    warn -> err.copy(alpha = 0.4f)
                    else -> MaterialTheme.colorScheme.outline
                },
                shape,
            )
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = when {
                selected -> MaterialTheme.colorScheme.onPrimary
                warn -> err
                else -> MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

/** The top bar's title: one line, shrinking from the bar's size down to 15 sp
 *  before it ends in "…". */
@Composable
private fun FitTitle(text: String) {
    val base = MaterialTheme.typography.titleLarge.fontSize
    var fs by remember(text) { mutableStateOf(base) }
    Text(
        text,
        fontSize = fs,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { r ->
            if ((r.hasVisualOverflow || r.isLineEllipsized(0)) && fs.value > 15f) fs = (fs.value - 1f).sp
        },
    )
}

/** Swap as an outlined icon (v0.473). */
@Composable
private fun SwapIconButton(onClick: () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.primary, CircleShape)
            .clickable(onClickLabel = "Swap") { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(KairosIcons.Swap, contentDescription = "Swap", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
    }
}

/** The Log workout card's Swap pill. */
@Composable
private fun SmallPill(label: String, icon: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon) {
            Icon(KairosIcons.Swap, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    }
}

/** "2026-10-19" -> "Oct 19". */
private fun shortDate(iso: String): String = try {
    LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("MMM d"))
} catch (_: Exception) {
    iso
}

/** "Thursday, October 29". */
private fun dayName(iso: String): String = try {
    LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("EEEE, MMMM d"))
} catch (_: Exception) {
    iso
}

/** Same-category movements, by muscle group, with a search box — the log
 *  page's swap picker. */
@Composable
private fun SetsSwapDialog(
    pool: List<PoolExerciseDto>,
    slotId: String,
    title: String,
    onPick: (PoolExerciseDto) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var peek by remember { mutableStateOf<String?>(null) }
    val current = pool.firstOrNull { it.id == slotId }
    val q = query.trim().lowercase()
    val groups = remember(pool, q, current?.id) {
        pool.asSequence()
            .filter { it.id != slotId }
            .filter { current == null || it.category == current.category }
            .filter { q.isEmpty() || it.name.lowercase().contains(q) }
            .groupBy { it.muscleGroup }
            .map { (mg, items) ->
                val label = mg?.split('_')?.joinToString(" ") { it.lowercase() }?.replaceFirstChar { it.uppercase() } ?: "Other"
                Triple(mg == null, label, items.sortedBy { it.name.lowercase() })
            }
            .sortedWith(compareBy<Triple<Boolean, String, List<PoolExerciseDto>>> { it.first }.thenBy { it.second.lowercase() })
    }
    // A full page (v0.491; was a pop-up): search on the top card.
    com.kairos.app.ui.common.FullPage(title = title, onBack = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            com.kairos.app.ui.common.PageCard {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search movements") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (groups.isEmpty()) {
                Text(
                    if (pool.isEmpty()) "Loading movements…" else "No movements match.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column {
                    groups.forEach { (_, label, items) ->
                        Text(
                            label.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 2.dp),
                        )
                        items.forEach { ex ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    ex.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onPick(ex) }
                                        .padding(horizontal = 8.dp, vertical = 10.dp),
                                )
                                MovementInfoButton(
                                    name = ex.name,
                                    onClick = { peek = if (peek == ex.id) null else ex.id },
                                    tint = if (peek == ex.id) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (peek == ex.id) {
                                MovementAboutInline(name = ex.name, about = ex.about)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One movement of a Core day's screen: what [CoreWorkoutScreen] needs to open its logger. */
/** `test`: from the month's test card (v0.507), so hints are the last test's. */
data class CoreMoveRef(
    val slotId: String,
    val name: String,
    val metric: String,
    val unit: String,
    val test: Boolean = false,
    /** Its own planned workout (0.655: a program's lifts done together can sit
     *  in different ones); blank: the screen's. */
    val workoutId: String = "",
)

/** Route-safe form of the moves: one per line, fields tab-separated. */
fun encodeCoreMoves(moves: List<CoreMoveRef>): String =
    moves.joinToString("\n") { listOf(it.slotId, it.name, it.metric, it.unit, if (it.test) "1" else "", it.workoutId).joinToString("\t") { f -> f.replace('\t', ' ').replace('\n', ' ') } }

fun decodeCoreMoves(raw: String): List<CoreMoveRef> =
    raw.split('\n').mapNotNull { line ->
        val f = line.split('\t')
        if (f.size < 4) null else CoreMoveRef(slotId = f[0], name = f[1], metric = f[2], unit = f[3], test = f.getOrNull(4) == "1", workoutId = f.getOrNull(5).orEmpty())
    }

/**
 * A Core day on one screen (v0.446, v0.447): each movement under its own
 * heading, the way 5/3/1's warm-up and main sets are, with Skip, Timer and
 * Log once at the bottom and one "how did it feel" for the workout. Each
 * movement keeps its own logger state (the same one its own page uses), so
 * sets save as they're ticked; Log saves anything typed and goes back.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoreWorkoutScreen(
    date: String,
    plannedWorkoutId: String,
    title: String,
    moves: List<CoreMoveRef>,
    late: Boolean,
    onDone: () -> Unit,
    /** Movements left to an earlier card today (v0.532), one line. */
    note: String = "",
    /** The plate calculator for a set (v0.515): label, weight, bar ("ez" or ""). */
    onOpenCalculator: (String, Double, String) -> Unit = { _, _, _ -> },
    /** The calculator's weight on the way back, for the movement it was opened from. */
    usedWeight: String? = null,
    onWeightConsumed: () -> Unit = {},
) {
    val container = rememberContainer()
    val vms = moves.map { m ->
        key(m.slotId) {
            viewModel<MovementSetsViewModel>(
                key = "sets:$date:${m.workoutId.ifBlank { plannedWorkoutId }}:${m.slotId}" + if (m.test) ":test" else "",
                factory = viewModelFactory {
                    initializer {
                        MovementSetsViewModel(
                            session = container.sessionRepository,
                            date = date,
                            plannedWorkoutId = m.workoutId.ifBlank { plannedWorkoutId },
                            slotId = m.slotId,
                            metric = m.metric,
                            unit = m.unit,
                            late = late,
                            test = m.test,
                        )
                    }
                },
            )
        }
    }
    val states = vms.map { it.ui.collectAsState().value }
    // A day still to come (0.588): the planned sets and weights, read-only,
    // as one movement's preview (v0.527) — nothing to log, and Back saves nothing.
    val preview = date > java.time.LocalDate.now().toString()
    var calcFor by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(-1) }
    LaunchedEffect(usedWeight) {
        val w = usedWeight
        if (w != null) {
            vms.getOrNull(calcFor)?.useWeight(w)
            onWeightConsumed()
        }
    }
    var finishing by remember { mutableStateOf(false) }
    // One set at a time (0.634): the movement and the rows its timer fills —
    // one set, or a side-at-a-time movement's pair. It never runs on.
    var timing by remember { mutableStateOf<Pair<Int, List<Int>>?>(null) }
    val allDone = states.all { it.done }
    val allSkipped = states.isNotEmpty() && states.all { it.skipped }
    val timed = moves.any { it.metric == "DURATION" }
    // Pyramid holds (0.650): the McGill Big 3, round by round with its own timer.
    val pyramidAt = moves.indices.filter { j -> states[j].pyramidHold != null }
    var guided by remember { mutableStateOf(false) }
    // Sets on a clock (0.659, Simple & Sinister): swings then get-ups.
    val clockAt = moves.indices.filter { j -> states[j].intervalEvery != null }
    var clockOn by remember { mutableStateOf(false) }
    // Pairs and circuits (0.654): every set in the order it's done.
    val flowRaw = states.firstNotNullOfOrNull { it.flow }
    // A density pair (0.655) alternates sets like a pair, against the clock.
    val density = flowRaw == "density"
    val flow = if (density) "pairs" else flowRaw
    val densityMinutes = if (density) {
        states.firstNotNullOfOrNull { st -> Regex("(\\d+) min").find(st.targetScheme)?.groupValues?.get(1)?.toIntOrNull() } ?: 15
    } else 0
    var densityOn by remember { mutableStateOf(false) }
    val flowPlan = if (flow != null) workoutFlowLayout(flow = flow, counts = states.map { it.rows.size }) else null
    val nextStep = flowPlan?.steps?.firstOrNull { (j, set) -> !states[j].skipped && states[j].rows.getOrNull(set)?.saved != true }
    LaunchedEffect(finishing, allDone) { if (finishing && allDone) onDone() }
    // Log logs what's typed; Back keeps it as a draft (v0.475).
    val finish = { logTyped: Boolean ->
        if (!finishing) {
            finishing = true
            vms.forEach { it.leave(logTyped = logTyped) }
        }
    }
    BackHandler { if (preview) onDone() else finish(false) }
    // Log with sets still to do (v0.569): yes logs what's done and finishes
    // the workout; the rest aren't logged.
    var confirmMissed by remember { mutableStateOf(false) }
    if (confirmMissed) {
        val left = vms.indices.sumOf { j -> if (states[j].skipped) 0 else vms[j].unfinishedCount() }
        AnimatedDialog(
            onDismissRequest = { confirmMissed = false },
            title = "Log with missed sets?",
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { confirmMissed = false }) { Text("Keep going") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = {
                    confirmMissed = false
                    finish(true)
                }) { Text("Log") }
            },
        ) {
            Text("$left ${if (left == 1) "set isn't" else "sets aren't"} done. ${if (left == 1) "It won't" else "They won't"} be logged, and the workout will be finished.")
        }
    }
    // One answer for the workout, saved against each movement.
    var effort by remember { mutableStateOf<String?>(null) }
    var hurt by remember { mutableStateOf<String?>(null) }
    val shownEffort = effort ?: states.firstNotNullOfOrNull { it.effort }
    val shownHurt = hurt ?: states.firstNotNullOfOrNull { it.hurt }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (preview) {
                            Text(
                                "Preview \u00b7 ${dayName(date)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { if (preview) onDone() else finish(false) }) { Icon(KairosIcons.ArrowBack, contentDescription = "Back") }
                },
            )
        },
        bottomBar = {
            if (!preview) Surface(color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.navigationBarsPadding()) {
                    HorizontalDivider()
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WorkoutActionTile(
                            icon = KairosIcons.Moon,
                            label = if (allSkipped) "Skipped" else "Skip",
                            modifier = Modifier.weight(1f),
                            highlighted = !allSkipped,
                            fixedHeight = 64.dp,
                        ) {
                            val want = !allSkipped
                            vms.forEachIndexed { i, vm -> if (states[i].skipped != want) vm.toggleSkip() }
                        }
                        if (density) WorkoutActionTile(
                            icon = KairosIcons.Timer,
                            label = "Start",
                            modifier = Modifier.weight(1f),
                            highlighted = !allSkipped,
                            enabled = !allSkipped,
                            fixedHeight = 64.dp,
                        ) { densityOn = true } else if (pyramidAt.isNotEmpty()) WorkoutActionTile(
                            icon = KairosIcons.Timer,
                            label = "Start",
                            modifier = Modifier.weight(1f),
                            highlighted = !allSkipped,
                            enabled = !allSkipped,
                            fixedHeight = 64.dp,
                        ) { guided = true } else if (clockAt.isNotEmpty()) WorkoutActionTile(
                            icon = KairosIcons.Timer,
                            label = "Start",
                            modifier = Modifier.weight(1f),
                            highlighted = !allSkipped,
                            enabled = !allSkipped,
                            fixedHeight = 64.dp,
                        ) { clockOn = true } else WorkoutActionTile(
                            icon = KairosIcons.Timer,
                            label = "Timer",
                            modifier = Modifier.weight(1f),
                            highlighted = timed && !allSkipped,
                            enabled = timed && !allSkipped,
                            fixedHeight = 64.dp,
                        ) {
                            // In a pair or circuit (0.654), the next timed set in
                            // the workout's order; else the first movement with one open.
                            val flowNext = flowPlan?.steps?.firstOrNull { (j, set) ->
                                moves[j].metric == "DURATION" && !states[j].skipped &&
                                    states[j].rows.getOrNull(set)?.let { r -> !r.saved && r.s.isBlank() } == true
                            }
                            timing = if (flowNext != null) {
                                val (j, set) = flowNext
                                j to vms[j].timerKeys(states[j].rows[set].key)
                            } else moves.indices.firstOrNull { j ->
                                moves[j].metric == "DURATION" && !states[j].skipped && vms[j].openTimed() > 0
                            }?.let { j -> j to vms[j].nextTimerKeys() }
                        }
                        WorkoutActionTile(
                            icon = KairosIcons.Check,
                            label = "Log",
                            modifier = Modifier.weight(1f),
                            highlighted = true,
                            enabled = !finishing,
                            loading = finishing,
                            filled = true,
                            fixedHeight = 64.dp,
                        ) {
                            // Sets still to do ask first (v0.569), as on one movement.
                            if (vms.indices.sumOf { j -> if (states[j].skipped) 0 else vms[j].unfinishedCount() } > 0) confirmMissed = true
                            else finish(true)
                        }
                    }
                }
            }
        },
    ) { inner ->
        Column(
            Modifier
                .padding(inner)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .then(if (preview) Modifier.alpha(0.55f).pointerInput(Unit) { swallowPresses() } else Modifier),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Skipped on purpose isn't late (0.641).
            if (late && !allSkipped && states.none { st -> st.rows.any { it.saved } }) {
                Text(
                    "${dayName(date)} · logging late",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (note.isNotEmpty()) {
                Text(
                    note,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (pyramidAt.isNotEmpty() && !allSkipped) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text("One exercise at a time", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Every rep is a ${states[pyramidAt.first()].pyramidHold}-second hold: 6, then 4, then 2, then the next exercise. " +
                                "Start runs it from your first open set.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (flowPlan != null) {
                if (states.any { it.loading }) CircularProgressIndicator(Modifier.size(20.dp))
                flowPlan.groups.forEach { g ->
                    val rounds = g.maxOfOrNull { states[it].rows.size } ?: 0
                    if (rounds > 0) Surface(
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(width = 1.dp, color = MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(
                                (if (density) "Density pair \u00b7 $densityMinutes min" else if (flow == "circuit") "Circuit \u00b7 $rounds rounds" else "Alternate sets").uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            for (set in 0 until rounds) {
                                if (set > 0) HorizontalDivider(Modifier.padding(top = 10.dp, bottom = 2.dp), thickness = 2.dp)
                                if (flow == "circuit") {
                                    Text(
                                        "Round ${set + 1}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 6.dp),
                                    )
                                }
                                g.filter { set < states[it].rows.size }.forEach { j ->
                                    val next = nextStep == (j to set)
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .then(
                                                if (next) Modifier.background(
                                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.07f),
                                                    shape = RoundedCornerShape(12.dp),
                                                ) else Modifier,
                                            )
                                            .padding(horizontal = 4.dp, vertical = 2.dp),
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            CoreMoveSection(
                                                vm = vms[j],
                                                name = moves[j].name,
                                                metric = moves[j].metric,
                                                unit = moves[j].unit,
                                                first = false,
                                                preview = preview,
                                                onPlates = { label, w, bar ->
                                                    calcFor = j
                                                    onOpenCalculator(label, w, bar)
                                                },
                                                onTimer = { keys -> if (keys.isNotEmpty()) timing = j to keys },
                                                onlyRow = set,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else moves.forEachIndexed { i, m ->
                CoreMoveSection(
                    vm = vms[i],
                    name = m.name,
                    metric = m.metric,
                    unit = m.unit,
                    first = i == 0,
                    preview = preview,
                    onPlates = { label, w, bar ->
                        calcFor = i
                        onOpenCalculator(label, w, bar)
                    },
                    onTimer = { keys -> if (keys.isNotEmpty()) timing = i to keys },
                )
            }
            if (!allSkipped && !preview) {
                Box(Modifier.padding(top = 12.dp)) {
                    FeedbackCard(
                        name = title.removePrefix("Core · "),
                        effort = shownEffort,
                        hurt = shownHurt,
                        onChange = { e, h ->
                            effort = e
                            hurt = h
                            vms.forEach { it.setFeedback(e, h) }
                        },
                    )
                }
            }
        }
    }
    if (densityOn) {
        DensityTimer(
            minutes = densityMinutes,
            names = moves.indices.map { j -> states[j].doingName ?: moves[j].name },
            onRound = { vms.forEachIndexed { j, vm -> if (!states[j].skipped) vm.logNext() } },
            onClose = { densityOn = false },
        )
    }
    if (clockOn) {
        val list = clockAt.filter { j -> !states[j].skipped && states[j].rows.any { r -> !r.saved } }
        IntervalTimer(
            title = title,
            moves = list.map { j ->
                IntervalMove(
                    name = states[j].doingName ?: moves[j].name,
                    sets = states[j].rows.count { r -> !r.saved },
                    reps = states[j].intervalReps,
                    every = states[j].intervalEvery ?: 30,
                )
            },
            onSet = { k -> list.getOrNull(k)?.let { j -> vms[j].logNext() } },
            onClose = { clockOn = false },
        )
    }
    if (guided) {
        val list = pyramidAt.filter { j ->
            !states[j].skipped && states[j].pyramidRungs.indices.any { k -> states[j].rows.getOrNull(k)?.saved != true }
        }
        PyramidTimer(
            title = title.removePrefix("Core · "),
            moves = list.map { j ->
                PyramidMove(
                    name = states[j].doingName ?: moves[j].name,
                    // A ticked set is 0: the timer starts at the first open one (0.652).
                    rungs = states[j].pyramidRungs.mapIndexed { k, n -> if (states[j].rows.getOrNull(k)?.saved == true) 0 else n },
                    side = states[j].pyramidSide,
                )
            },
            hold = list.firstNotNullOfOrNull { j -> states[j].pyramidHold } ?: 10,
            onDone = { done -> list.forEachIndexed { k, j -> vms[j].fillReps(done.getOrNull(k) ?: emptyList()) } },
            onClose = { guided = false },
        )
    }
    timing?.let { (i, keys) ->
        val shownName = states[i].doingName ?: moves[i].name
        // A get-ready, then the set; a side-at-a-time one switches sides and
        // ends after the second (0.634). Its time fills that set to tick.
        SidesTimer(
            name = shownName,
            sets = keys.size,
            onDone = { list ->
                timing = null
                vms[i].fillSecondsFor(keys, list)
            },
            onClose = { timing = null },
            sides = states[i].sides,
            setNo = states[i].rows.indexOfFirst { it.key == keys.first() }.let { if (states[i].sides) it / 2 + 1 else it + 1 },
        )
    }
}

/** An EZ bar lift by its name, weighed (v0.515). */
internal fun isEzBar(name: String, metric: String): Boolean =
    metric == "WEIGHT" && Regex("\\bEZ[ -]?bar\\b", RegexOption.IGNORE_CASE).containsMatchIn(name)

/** One movement under its heading on the Core day screen: today's target and its set cards. */
@Composable
private fun CoreMoveSection(
    vm: MovementSetsViewModel,
    name: String,
    metric: String,
    unit: String,
    first: Boolean,
    preview: Boolean = false,
    onPlates: (String, Double, String) -> Unit = { _, _, _ -> },
    /** A timed set's own timer (0.634): the rows it fills. */
    onTimer: (List<Int>) -> Unit = {},
    /** A pair or circuit (0.654): only this set, under the movement's name,
     *  placed in the workout's order by the day's screen. */
    onlyRow: Int? = null,
) {
    val ui by vm.ui.collectAsState()
    val sideSettings = rememberTimerSettings()
    var showInfo by remember { mutableStateOf(false) }
    val shown = ui.doingName ?: name
    val ez = isEzBar(name = shown, metric = metric) || (metric == "WEIGHT" && ui.bar == "ez")
    val onBar = metric == "WEIGHT" && ui.bar != null
    if (onlyRow != null) Row(
        Modifier.fillMaxWidth().padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            shown,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (onlyRow == 0) {
            if (ui.targetScheme.isNotBlank()) {
                Text(
                    ui.targetScheme,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 4.dp),
                )
            }
            MovementInfoButton(name = shown, onClick = { showInfo = true })
        }
    } else Row(
        Modifier.fillMaxWidth().padding(top = if (first) 0.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            shown.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (ui.targetScheme.isNotBlank()) {
            Text(
                ui.targetScheme,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 4.dp),
            )
        }
        MovementInfoButton(name = shown, onClick = { showInfo = true })
    }
    when {
        ui.loading -> if (onlyRow == null || onlyRow == 0) CircularProgressIndicator(Modifier.size(20.dp))
        ui.skipped && onlyRow != null && onlyRow > 0 -> Unit
        ui.skipped -> Text(
            "Skipped",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        else -> {
            @Composable
            fun card(i: Int) {
                val r = ui.rows[i]
                val second = ui.sides && i % 2 == 1
                SetCard(
                    index = if (ui.sides) i / 2 + 1 else i + 1,
                    row = r,
                    vm = vm,
                    metric = metric,
                    unit = unit,
                    sub = withSide(
                        side = if (ui.sides) sideOf(i, sideSettings.rightFirst) else null,
                        sub = when {
                            r.added -> "Added today"
                            ui.lastSets.getOrNull(i) != null ->
                                "Last time " + MovementSetsViewModel.fmtSet(ui.lastSets[i], metric, unit = ui.holdUnit)
                            else -> ""
                        },
                    ),
                    newBest = if (r.saved && vm.isNewBest(r)) vm.valueOf(r).reps else null,
                            holdBest = vm.isHoldBest(r),
                    jump = vm.jumpFor(r),
                    enabled = true,
                    strict = vm.strict() || ez || onBar,
                    onPlates = { w ->
                        vm.openToolFor(r.key)
                        onPlates("Use for set ${i + 1}", w, if (ez) "ez" else "")
                    },
                    repsUnit = ui.repsUnit,
                    holdUnit = ui.holdUnit,
                    onTimer = if (metric == "DURATION" && !preview && !second) ({ onTimer(vm.timerKeys(r.key)) }) else null,
                    pairSecond = second,
                    shape = pairShape(sides = ui.sides, i = i, size = ui.rows.size),
                    fixed = ui.pyramidHold != null || onlyRow != null,
                )
            }
            if (onlyRow != null) {
                if (onlyRow in ui.rows.indices) card(onlyRow)
            } else if (ui.sides) {
                // A side-at-a-time movement's two sides are one set (0.634):
                // one card each, joined, with one timer for both.
                for (a in ui.rows.indices step 2) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        card(a)
                        if (a + 1 < ui.rows.size) card(a + 1)
                    }
                }
            } else {
                ui.rows.indices.forEach { i -> card(i) }
            }
            // A pyramid's sets are its rungs (0.652), and a pair's or circuit's
            // are its rounds (0.654): none added.
            if (!preview && ui.pyramidHold == null && onlyRow == null) PillButton(label = "Add set", icon = true) { vm.addSet() }
        }
    }
    ui.confirmKey?.let { k ->
        val i = ui.rows.indexOfFirst { it.key == k }
        val row = ui.rows.getOrNull(i)
        AnimatedDialog(
            onDismissRequest = { vm.keep() },
            title = "Remove set ${i + 1}?",
            confirmButton = { TextButton(onClick = { vm.remove(k) }) { Text("Remove", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { vm.keep() }) { Text("Keep") } },
        ) { if (row != null) Text(MovementSetsViewModel.fmtSet(vm.valueOf(row), metric)) }
    }
    if (showInfo) {
        MovementInfoDialog(name = shown, about = ui.about, onDismiss = { showInfo = false })
    }
}

/** A preview's content (v0.527): presses never reach it, scrolling still works. */
private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.swallowPresses() {
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                .changes.forEach { if (it.pressed != it.previousPressed) it.consume() }
        }
    }
}

/**
 * A movement done a side at a time (a suitcase or overhead carry, a side
 * plank) has a set per side, in pairs (0.605.2): each set says which side,
 * in the order the timer uses (Left first unless Right is set in its settings).
 */
private fun sideOf(i: Int, rightFirst: Boolean): String =
    if ((i % 2 == 0) != rightFirst) "Left side" else "Right side"

/** A pair's joined corners (0.634): rounded on the outside, tight between. */
@Composable
private fun pairShape(sides: Boolean, i: Int, size: Int): androidx.compose.ui.graphics.Shape {
    if (!sides) return CardDefaults.outlinedShape
    val big = 12.dp
    val small = 3.dp
    return when {
        i % 2 == 0 && i + 1 < size -> RoundedCornerShape(topStart = big, topEnd = big, bottomStart = small, bottomEnd = small)
        i % 2 == 1 -> RoundedCornerShape(topStart = small, topEnd = small, bottomStart = big, bottomEnd = big)
        else -> CardDefaults.outlinedShape
    }
}

private fun withSide(side: String?, sub: String): String =
    listOfNotNull(side, sub.takeIf { it.isNotBlank() }).joinToString(" \u00b7 ")
