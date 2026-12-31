package com.kairos.app.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.rememberDatePickerState
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kairos.app.data.remote.dto.PlanDayDto
import com.kairos.app.data.remote.dto.PlanWorkoutDto
import com.kairos.app.ui.common.rememberContainer
import com.kairos.app.ui.nav.KairosIcons
import java.time.LocalDate
import com.kairos.app.ui.common.AnimatedDialog

private val DAY_NAMES = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditPlanScreen(
    onBack: () -> Unit,
    onOpenRotation: () -> Unit,
    /** A running program's setup (v0.540): Change movements; its id when
     *  it runs beside the first (v0.543), else null. */
    onEditProgram: (String?) -> Unit = {},
    /** Bumped when the program's setup saved, so the plan reloads. */
    refreshKey: Int = 0,
    /** 0.619: Build my plan from the plan as it is. */
    onRebuild: () -> Unit = {},
) {
    val container = rememberContainer()
    val vm: EditPlanViewModel = viewModel(
        factory = viewModelFactory { initializer { EditPlanViewModel(container.sessionRepository) } },
    )
    val ui by vm.ui.collectAsState()
    // The running program, for the Program section (v0.540).
    var programs by remember { mutableStateOf<com.kairos.app.data.remote.dto.ProgramsDto?>(null) }
    androidx.compose.runtime.LaunchedEffect(refreshKey) {
        if (refreshKey > 0) vm.reload()
        programs = runCatching { container.sessionRepository.loadPrograms() }.getOrNull() ?: programs
    }
    val todayDow = remember { LocalDate.now().dayOfWeek.value % 7 }
    var addingDay by remember { mutableStateOf<Int?>(null) }
    // A Core day whose rotation is being changed (v0.444).
    var editingCore by remember { mutableStateOf<com.kairos.app.data.remote.dto.PlanWorkoutDto?>(null) }
    // Goalie splits (0.611): tapping one of its days opens its setup.
    var splitsOpen by remember { mutableStateOf(0) }
    // General stretching (0.612): the same, for its days.
    var stretchOpen by remember { mutableStateOf(0) }
    val coreActions = remember(vm) {
        object : CoreActions {
            override fun save(
                id: String?,
                name: String,
                moves: List<com.kairos.app.data.remote.dto.CoreMoveIn>,
                onSaved: (String) -> Unit,
                onError: (String) -> Unit,
                kind: String,
            ) = vm.saveCoreWorkout(id = id, name = name, moves = moves, onSaved = onSaved, onError = onError, kind = kind)

            override fun delete(id: String, onDone: () -> Unit) = vm.deleteCoreWorkout(id = id, onDone = onDone)
        }
    }
    var showStart by remember { mutableStateOf(false) }
    var showEnd by remember { mutableStateOf(false) }

    // Every change saves as it's made (v0.454): "Saved" confirms each one,
    // and Done at the bottom leaves.
    val snackbar = remember { androidx.compose.material3.SnackbarHostState() }
    androidx.compose.runtime.LaunchedEffect(ui.savedAt) {
        if (ui.savedAt > 0L) {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message = "Saved", duration = androidx.compose.material3.SnackbarDuration.Short)
        }
    }
    Scaffold(
        snackbarHost = { androidx.compose.material3.SnackbarHost(hostState = snackbar) },
        bottomBar = {
            androidx.compose.material3.Button(
                onClick = onBack,
                enabled = !ui.busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) { Text(if (ui.busy) "Saving…" else "Done") }
        },
        topBar = {
            TopAppBar(
                title = { Text("Your plan") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(KairosIcons.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { inner ->
        Box(Modifier.padding(inner).fillMaxSize()) {
            if (showStart) {
                PlanDatePick(
                    iso = ui.weeklyStart,
                    onPick = { vm.setStartDate(it); showStart = false },
                    onDismiss = { showStart = false },
                )
            }
            if (showEnd) {
                PlanDatePick(
                    iso = ui.weeklyEnd,
                    onPick = { vm.setEndDate(it); showEnd = false },
                    onDismiss = { showEnd = false },
                )
            }
            when {
                ui.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                ui.error != null && ui.days.isEmpty() -> Text(
                    ui.error!!,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                )
                else -> LazyColumn(
                    Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    programs?.active?.let { a ->
                        item(key = "program") {
                            ProgramSection(info = a, canChange = programs?.setup != null, onChange = { onEditProgram(null) })
                        }
                    }
                    // Programs beside the first (v0.543), each its own.
                    programs?.also.orEmpty().forEach { x ->
                        item(key = "program-${x.id}") {
                            ProgramSection(info = x, canChange = x.setup != null, onChange = { onEditProgram(x.id) })
                        }
                    }
                    // Dates (0.682.0): on a card, each a row to tap.
                    item(key = "starts-on") {
                        androidx.compose.material3.OutlinedCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                Text(
                                    "DATES",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                PlanDateRow(
                                    label = "Starts on",
                                    note = null,
                                    value = ui.weeklyStart.ifEmpty { "Active now" },
                                    enabled = !ui.busy,
                                    onOpen = { showStart = true },
                                    onClear = if (ui.weeklyStart.isNotEmpty()) ({ vm.setStartDate("") }) else null,
                                )
                                HorizontalDivider()
                                // With no end date, where the program's cycle ends (0.671.0):
                                // the plan carries on after it, so it's shown, not set.
                                val a = programs?.active
                                val on = a?.spanEndsOn ?: a?.endsOn
                                PlanDateRow(
                                    label = "Ends on",
                                    note = if (ui.weeklyEnd.isEmpty() && a != null && on != null) {
                                        "${a.name} ${if (a.spanEndsOn != null) "7th week" else "cycle"} ends ${com.kairos.app.ui.common.dueDateShort(on)}"
                                    } else null,
                                    value = ui.weeklyEnd.ifEmpty { "No end" },
                                    enabled = !ui.busy,
                                    onOpen = { showEnd = true },
                                    onClear = if (ui.weeklyEnd.isNotEmpty()) ({ vm.setEndDate("") }) else null,
                                )
                                HorizontalDivider()
                                Row(
                                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Weekly plan", style = MaterialTheme.typography.bodyLarge)
                                        if (!ui.weeklyActive) {
                                            Text(
                                                "Paused \u2014 no weekly prompts. A rotation, if any, still runs.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    com.kairos.app.ui.common.AccentOutlinedButton(
                                        onClick = { vm.setWeeklyActive(!ui.weeklyActive) },
                                        enabled = !ui.busy,
                                    ) {
                                        Text(if (ui.weeklyActive) "Pause" else "Resume")
                                    }
                                }
                            }
                        }
                    }
                    ui.orders?.let { orders ->
                        item(key = "order") {
                            EveryDayOrder(order = orders.everyDay, onSave = { vm.saveOrder(day = null, order = it) })
                        }
                    }
                    // Parts (0.613): what the plan is made of, each changed on its own.
                    item(key = "parts") {
                        PlanPartsCard(refreshKey = refreshKey, onChanged = { vm.reload() }, openKey = splitsOpen, openStretchKey = stretchOpen)
                    }
                    // Lift more's lists (server 0.903+).
                    item(key = "extra-lifts") { ExtraLiftsCard() }
                    // Start over (0.682.0): its own card, a real button.
                    item(key = "rebuild") {
                        androidx.compose.material3.OutlinedCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Start over", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Answer a few questions and build a new plan.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                com.kairos.app.ui.common.AccentOutlinedButton(onClick = onRebuild, modifier = Modifier.fillMaxWidth()) {
                                    Text("Rebuild with Build my plan")
                                }
                            }
                        }
                    }
                    item(key = "each-day") {
                        Text(
                            "EACH DAY",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                        )
                    }
                    items(ui.days, key = { it.day }) { d ->
                        DayCard(
                            order = ui.orders?.let { o -> o.days[d.day.toString()] },
                            everyDay = ui.orders?.everyDay,
                            onOrder = { vm.saveOrder(day = d.day, order = it) },
                            schemes = ui.options?.schemes.orEmpty(),
                            onScheme = { pw, ex, sc -> vm.setScheme(plannedWorkoutId = pw, poolExerciseId = ex, scheme = sc) },
                            day = d,
                            isToday = d.day == todayDow,
                            others = ui.days.filter { it.day != d.day && it.workouts.isNotEmpty() },
                            onCopyFrom = { from -> vm.copyDay(from, d.day) },
                            onRemove = { id -> vm.remove(id) },
                            onMarkRest = { vm.markRest(d.day) },
                            onAdd = { addingDay = d.day },
                            onWarmupChanged = { vm.reload() },
                            onCoreRotation = { editingCore = it },
                        )
                    }
                    // Save, share, export and import moved to Saved plans (v0.540).
                }
            }

            val opts = ui.options
            val ad = addingDay
            if (ad != null && opts != null) {
                AddWorkoutSheet(
                    day = ad,
                    options = opts,
                    busy = ui.busy,
                    onAddPool = { vm.addPool(it); addingDay = null },
                    onAddHiit = { hid -> vm.addHiit(ad, hid); addingDay = null },
                    onMarkRest = { vm.markRest(ad); addingDay = null },
                    onDismiss = { addingDay = null },
                    onAddCore = { rot, test, kind ->
                        vm.setCoreDay(plannedWorkoutId = null, day = ad, rotation = rot, test = test, kind = kind)
                        addingDay = null
                    },
                    coreActions = coreActions,
                )
            }
            val ec = editingCore
            if (ec != null && ec.core?.kind == "splits") {
                // A splits day is changed for the whole week.
                androidx.compose.runtime.LaunchedEffect(ec.id) {
                    splitsOpen++
                    editingCore = null
                }
            } else if (ec != null && ec.core?.kind == "stretch") {
                // So is a General stretching day.
                androidx.compose.runtime.LaunchedEffect(ec.id) {
                    stretchOpen++
                    editingCore = null
                }
            } else if (ec != null && opts != null) {
                CoreRotationDialog(
                    w = ec,
                    workouts = when (ec.core?.kind) {
                        "arms" -> opts.armsWorkouts
                        "iso" -> opts.isoWorkouts
                        else -> opts.coreWorkouts
                    },
                    exercises = opts.exercises,
                    busy = ui.busy,
                    actions = coreActions,
                    onSave = { rot, test ->
                        vm.setCoreDay(plannedWorkoutId = ec.id, day = null, rotation = rot, test = test, kind = ec.core?.kind ?: "core")
                        editingCore = null
                    },
                    onDismiss = { editingCore = null },
                )
            }
        }
    }
}

@Composable
private fun DayCard(
    /** This day's own order, or null for every day's; [everyDay] null = an older server. */
    order: List<String>?,
    everyDay: List<String>?,
    onOrder: (List<String>?) -> Unit,
    schemes: List<com.kairos.app.data.remote.dto.SchemeChoiceDto>,
    onScheme: (String, String, String) -> Unit,
    day: PlanDayDto,
    isToday: Boolean,
    others: List<PlanDayDto>,
    onCopyFrom: (Int) -> Unit,
    onRemove: (String) -> Unit,
    onMarkRest: () -> Unit,
    onAdd: () -> Unit,
    onWarmupChanged: () -> Unit,
    onCoreRotation: (com.kairos.app.data.remote.dto.PlanWorkoutDto) -> Unit = {},
) {
    val hasRest = day.workouts.any { it.isRest }
    var pendingRemove by remember { mutableStateOf<Pair<String, String>?>(null) }
    // A movement's how-to (name, about), from its ⓘ (v0.434).
    var info by remember { mutableStateOf<Pair<String, String?>?>(null) }
    info?.let { (n, about) -> MovementInfoDialog(name = n, about = about, onDismiss = { info = null }) }
    var ordering by remember { mutableStateOf(false) }
    val dayOrder = order ?: everyDay ?: PLAN_KINDS
    // Listed the way the day shows them: by section, in this day's order.
    val listed = day.workouts.sortedBy { w -> if (w.isRest) -1 else dayOrder.indexOf(w.kind.ifBlank { "STRENGTH" }) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                1.dp,
                if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(14.dp),
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(DAY_NAMES[day.day], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (isToday) {
                Text(
                    "  today",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Box(Modifier.weight(1f))
            if (everyDay != null && day.workouts.any { !it.isRest }) {
                Text(
                    if (order != null) "Own order" else "Order",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable { ordering = !ordering }.padding(4.dp),
                )
            }
            if (others.isNotEmpty()) {
                CopyFromMenu(others, onCopyFrom)
            }
        }

        if (ordering && everyDay != null) {
            Text(
                "${DAY_NAMES[day.day].uppercase()} ONLY",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OrderList(order = dayOrder, onSave = { onOrder(it) })
            if (order != null) {
                TextButton(onClick = { onOrder(null) }) { Text("Use the order of every day") }
            }
        }

        listed.forEach { w ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    val kindLabel = KIND_LABELS[w.kind]?.takeIf { w.kind != "STRENGTH" && it != w.name }
                    Text(
                        when {
                            // Like Warm-up: the kind, then the workout as a link (v0.453).
                            w.core != null -> "${rotationWord(w.core.kind)} rotation"
                            kindLabel != null -> "${w.name}  ·  $kindLabel"
                            else -> w.name
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    val withSchemes = schemes.isNotEmpty() && w.exercises.any { it.weights }
                    if (w.core != null) {
                        CorePlanLine(w = w, onRotation = { onCoreRotation(w) })
                    } else if (withSchemes) {
                        w.exercises.forEach { e ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (e.tracked) e.name else "${e.name} (no log)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                MovementInfoButton(name = e.name, onClick = { info = e.name to e.about })
                                if (e.weights) {
                                    SchemeMenu(
                                        schemes = schemes,
                                        selected = e.scheme,
                                        onPick = { onScheme(w.id, e.poolExerciseId, it) },
                                    )
                                }
                            }
                        }
                    } else if (w.category == "WARMUP" || w.category == "MOBILITY" || (w.category == "STRETCHING" && w.exercises.isEmpty())) {
                        WarmupPlanLine(
                            plannedWorkoutId = w.id,
                            warmup = w.warmup,
                            onChanged = onWarmupChanged,
                            kind = routineKindOf(w.category),
                        )
                    } else if (w.detail.isNotBlank()) {
                        Text(w.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                IconButton(onClick = { pendingRemove = w.id to w.name }) {
                    Icon(KairosIcons.Trash, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onAdd) { Text("Add workout") }
            if (!hasRest) {
                TextButton(onClick = onMarkRest) { Text("Mark rest") }
            }
        }
    }

    pendingRemove?.let { (id, name) ->
        AnimatedDialog(
            onDismissRequest = { pendingRemove = null },
            title = "Remove workout?",
            confirmButton = {
                TextButton(onClick = {
                    onRemove(id)
                    pendingRemove = null
                }) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemove = null }) { Text("Cancel") }
            },
        ) { Text("Remove \"$name\" from ${DAY_NAMES[day.day]}?") }
    }
}

/** The sections a day can hold, in the default order (the web's blocks.ts). */
private val PLAN_KINDS = listOf("WARMUP", "CARDIO", "STRENGTH", "CONDITIONING", "MOBILITY", "STRETCH", "SPORT")

private val KIND_LABELS = mapOf(
    "WARMUP" to "Warm-up",
    "CARDIO" to "Cardio",
    "STRENGTH" to "Strength (each muscle group)",
    "CONDITIONING" to "Conditioning",
    "MOBILITY" to "Mobility",
    "STRETCH" to "Stretching",
    "SPORT" to "Sport",
)

/** "Order of the day": every day's section order, opened to change it. */
@Composable
private fun EveryDayOrder(order: List<String>, onSave: (List<String>) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.fillMaxWidth().clickable { open = !open }) {
            Text("Order of the day", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                order.joinToString(" → ") { (KIND_LABELS[it] ?: it).removeSuffix(" (each muscle group)") },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (open) OrderList(order = order, onSave = onSave)
    }
}

/** The sections in order, each with up and down. */
@Composable
private fun OrderList(order: List<String>, onSave: (List<String>) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        order.forEachIndexed { i, k ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    .padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${i + 1}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    KIND_LABELS[k] ?: k,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f).padding(start = 10.dp),
                )
                TextButton(
                    onClick = { onSave(order.toMutableList().also { it[i] = order[i - 1]; it[i - 1] = k }) },
                    enabled = i > 0,
                ) { Text("↑") }
                TextButton(
                    onClick = { onSave(order.toMutableList().also { it[i] = order[i + 1]; it[i + 1] = k }) },
                    enabled = i < order.size - 1,
                ) { Text("↓") }
            }
        }
    }
}

/** A weights movement's set structure: Any sets, 3 × 5, 5/3/1 wave… */
@Composable
private fun SchemeMenu(
    schemes: List<com.kairos.app.data.remote.dto.SchemeChoiceDto>,
    selected: String,
    onPick: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        Text(
            (schemes.firstOrNull { it.key == selected }?.label ?: "Any sets") + "  \u203A",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable { open = true }.padding(horizontal = 6.dp, vertical = 4.dp),
        )
        if (open) {
            com.kairos.app.ui.common.OptionPickerOverlay(
                title = "Sets",
                options = schemes.map { it.key to it.label },
                selectedKey = selected,
                onPick = onPick,
                onClose = { open = false },
            )
        }
    }
}

@Composable
private fun CopyFromMenu(others: List<PlanDayDto>, onCopyFrom: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Text(
            "Copy from…",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable { open = true }.padding(4.dp),
        )
        if (open) {
            com.kairos.app.ui.common.OptionPickerOverlay(
                title = "Copy from",
                options = others.map { it.day.toString() to DAY_NAMES[it.day] },
                selectedKey = null,
                onPick = { onCopyFrom(it.toInt()) },
                onClose = { open = false },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlanDatePick(iso: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = planIsoToMillis(iso))
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                onPick(state.selectedDateMillis?.let { planMillisToIso(it) } ?: iso)
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) { DatePicker(state = state) }
}

private fun planIsoToMillis(iso: String): Long =
    try {
        LocalDate.parse(iso, DateTimeFormatter.ISO_DATE).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    } catch (_: Exception) {
        Instant.now().toEpochMilli()
    }

private fun planMillisToIso(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().format(DateTimeFormatter.ISO_DATE)



/** The program on the plan page (v0.540): its week, training maxes and
 *  Change movements, the one way to change a program's movements. */
@Composable
private fun ProgramSection(
    info: com.kairos.app.data.remote.dto.ProgramInfoDto,
    canChange: Boolean,
    onChange: () -> Unit,
) {
    androidx.compose.material3.OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "PROGRAM",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(info.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                // When this cycle ends (0.669.0); the program carries on after it.
                Text(
                    info.spanEndsOn?.let { "${info.label} \u00b7 7th week ends ${com.kairos.app.ui.common.dueDateShort(it)}" }
                        ?: info.endsOn?.let { "${info.label} \u00b7 cycle ends ${com.kairos.app.ui.common.dueDateShort(it)}" } ?: info.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // The Max test week (0.683.0): the training max beside the estimated max.
            if (info.maxes.any { it.est != null }) {
                Text(
                    "Training max \u00b7 Est. max",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                )
            }
            info.maxes.forEach { m ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(m.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    val est = m.est
                    if (est != null) {
                        Text(MovementSetsViewModel.fmt(m.weight) + " \u00b7 ", style = MaterialTheme.typography.bodyMedium)
                        Text(MovementSetsViewModel.fmt(est), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    } else {
                        Text(
                            MovementSetsViewModel.fmt(m.weight),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            // A 5 × 10 with another lift (0.672.0).
            info.supplemental.forEach { m ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${m.name} \u00b7 5 \u00d7 10", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(
                        MovementSetsViewModel.fmt(m.weight),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            if (canChange) {
                com.kairos.app.ui.common.AccentOutlinedButton(onClick = onChange, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Text("Change movements")
                }
            }
        }
    }
}


/** A date on Your plan's Dates card (0.682.0): label, the day (or its
 *  default), tap to pick, Clear when one is set. */
@Composable
private fun PlanDateRow(
    label: String,
    note: String?,
    value: String,
    enabled: Boolean,
    onOpen: () -> Unit,
    onClear: (() -> Unit)?,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onOpen() }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (note != null) {
                Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (onClear != null) TextButton(onClick = onClear, enabled = enabled) { Text("Clear") }
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Icon(KairosIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}
