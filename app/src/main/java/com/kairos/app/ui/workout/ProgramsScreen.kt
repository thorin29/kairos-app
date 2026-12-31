package com.kairos.app.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kairos.app.data.remote.ApiException
import com.kairos.app.data.remote.dto.AddedLiftRequest
import com.kairos.app.data.remote.dto.CurrentExtrasDto
import com.kairos.app.data.remote.dto.ImportPreviewDto
import com.kairos.app.data.remote.dto.ProgramChoiceDto
import com.kairos.app.data.remote.dto.ProgramInfoDto
import com.kairos.app.data.remote.dto.ProgramsDto
import com.kairos.app.data.remote.dto.StartProgramRequest
import com.kairos.app.ui.common.rememberContainer
import com.kairos.app.ui.nav.KairosIcons
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.kairos.app.ui.common.AnimatedDialog

private val WEEKDAYS = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
private val SETUP_STEPS = listOf("Days", "Other days", "Lifts", "Warm-up", "Cardio", "Finishers", "Lift more", "Maxes", "Review")
/** The plan-wide steps, left to the first program beside another (v0.543). */
internal val PLAN_WIDE = setOf("Other days", "Warm-up", "Cardio", "Finishers")

/** A companion lift's set choices (the web's SCHEME_CHOICES without the wave). */
private val COMPANION_SCHEMES = listOf(
    "" to "Any sets",
    "same:3x5" to "3 × 5",
    "same:5x5" to "5 × 5",
    "range:3x8-12" to "3 × 8–12",
    "range:3x10-15" to "3 × 10–15",
)

/** "same:5x15" → "5 × 15", "range:5x10-20" → "5 × 10–20". */
private fun schemeText(key: String): String {
    Regex("^same:(\\d+)x(\\d+)$").find(key)?.let { return "${it.groupValues[1]} × ${it.groupValues[2]}" }
    Regex("^range:(\\d+)x(\\d+)-(\\d+)$").find(key)?.let {
        return "${it.groupValues[1]} × ${it.groupValues[2]}–${it.groupValues[3]}"
    }
    return if (key.isBlank()) "Any sets" else key
}

/** A main lift's tag: 5/3/1, or Waves for wave loading. */
private fun mainTag(programKey: String): String = when {
    programKey.startsWith("wendler") -> "5/3/1"
    programKey == "wave-loading" -> "Waves"
    programKey == "max-test" -> "Test"
    else -> "Main"
}

/**
 * Programs: the running one (its week, training maxes, Change and End, and
 * the end-of-cycle window), or choosing one: Kairos programs, My plans or the
 * household's plans (server 0.620). A program is set up a step at a time —
 * days, lifts, extras, training maxes — and starting it opens the plan editor.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgramsScreen(
    onBack: () -> Unit,
    onDone: () -> Unit,
    startPicking: Boolean = false,
    onEditPlan: () -> Unit = onDone,
    /** A rotation is chosen with the programs, not in the plan editor (v0.432). */
    onOpenRotation: (() -> Unit)? = null,
    /** Opened from the plan page's Change movements (v0.540): straight into
     *  the running program's setup; saving goes back. */
    startEditing: Boolean = false,
    /** Build my own (v0.540): the plan page, no program. */
    onBuildOwn: (() -> Unit)? = null,
    /** With startEditing: which running program (v0.543); the first when null. */
    editProgramId: String? = null,
    /** Add a program beside the running one (v0.543). */
    startAdding: Boolean = false,
    /** Straight into this program's setup (v0.546: the plateau card's Try). */
    startKey: String? = null,
    /** Build my plan (0.614): goals and days, then the program's setup, then the parts. */
    startBuilding: Boolean = false,
    /** 0.619: Build my plan from the plan as it is (Your plan's Rebuild). */
    rebuild: Boolean = false,
    /** 0.642: open on Plan what's next (the cycle's last week). */
    startPlanning: Boolean = false,
) {
    val container = rememberContainer()
    val session = container.sessionRepository
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<ProgramsDto?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(startPicking || startAdding) }
    // Beside the running program (v0.543): only Programs to pick, and the
    // setup without the plan-wide steps.
    var adding by remember { mutableStateOf(startAdding) }
    // Which program beside the first is ending or choosing What's next.
    var endingAlso by remember { mutableStateOf<String?>(null) }
    var nextAlso by remember { mutableStateOf<String?>(null) }
    // A third program asks first (v0.543).
    var askThird by remember { mutableStateOf(false) }
    var thirdAsked by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf("programs") }
    var setupKey by remember { mutableStateOf<String?>(null) }
    // A program with the person's own version: Your version or Default first (v0.476).
    var asking by remember { mutableStateOf<String?>(null) }
    var useVersion by remember { mutableStateOf(false) }
    var ending by remember { mutableStateOf(false) }
    var cycleOpen by remember { mutableStateOf(false) }
    // "Next cycle, with changes": the next cycle's training maxes, with the
    // setup opened on the plan as it is (v0.434).
    var changing by remember { mutableStateOf<Map<String, Double>?>(null) }
    // Build my plan (0.614): its steps, then what it built while the program is set up.
    var building by remember { mutableStateOf(startBuilding) }
    // Plan what's next (0.642, server 0.875): its pop-up, and a program set up
    // to start when the cycle ends (the setup's Start reads "Plan it").
    var planOpen by remember { mutableStateOf(false) }
    // Next cycle's lifts (0.644.0), from Plan what's next.
    var liftsOpen by remember { mutableStateOf(false) }
    var planAsked by remember { mutableStateOf(false) }
    var planning by remember { mutableStateOf(false) }
    var built by remember {
        mutableStateOf<Pair<com.kairos.app.data.remote.dto.PlanBuildRequest, com.kairos.app.data.remote.dto.BuildPlanDto>?>(null)
    }

    fun reload() {
        scope.launch {
            try {
                val d = session.loadPrograms()
                data = d
                cycleOpen = d.active?.blockDone == true && d.active.next?.kind != "switch"
                if (!cycleOpen) nextAlso = d.also.firstOrNull { it.blockDone }?.id
                // Opened on Plan what's next: once, while it can still be planned.
                if (startPlanning && !planAsked && d.active?.lastWeek == true) {
                    planAsked = true
                    planOpen = true
                }
                // Opened to add one while two already run: ask first.
                if (startAdding && !thirdAsked && d.also.isNotEmpty()) {
                    thirdAsked = true
                    askThird = true
                    adding = false
                    picking = false
                }
                error = null
            } catch (e: ApiException) {
                error = e.error.message
            }
        }
    }
    LaunchedEffect(Unit) { reload() }

    fun act(block: suspend () -> Unit, after: () -> Unit = { reload() }) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                block()
                after()
            } catch (e: ApiException) {
                error = e.error.message
            } finally {
                busy = false
            }
        }
    }

    val setup = data?.choices?.firstOrNull { it.key == setupKey }
    val version = setup?.let { s -> data?.versions?.get(s.key) }?.takeIf { useVersion }
    fun pick(key: String) {
        useVersion = false
        if (data?.versions?.containsKey(key) == true) asking = key else setupKey = key
    }
    // The plateau card's Try (v0.546): open that program once the list is in.
    var startDone by remember { mutableStateOf(false) }
    LaunchedEffect(data) {
        if (startKey != null && !startDone && data?.choices?.any { it.key == startKey } == true) {
            startDone = true
            pick(startKey)
        }
    }
    val nextSetup = data?.setup?.takeIf { changing != null }
    val nextProgram = nextSetup?.let { ns -> data?.choices?.firstOrNull { it.key == ns.key } }
    // A program edits in place, same week (v0.528; every program v0.540).
    var editing by remember { mutableStateOf(startEditing) }
    // A program beside the first edits its own setup (v0.543).
    val editAlso = data?.also?.firstOrNull { it.id == editProgramId && editProgramId != null }
    val editSetup = (if (editAlso != null) editAlso.setup else data?.setup)?.takeIf { editing }
    val editProgram = editSetup?.let { es -> data?.choices?.firstOrNull { it.key == es.key } }
    val editId = editAlso?.id ?: data?.active?.id
    val afterEdit: () -> Unit = {
        editing = false
        if (startEditing) onDone() else reload()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (building) "Build my plan" else editProgram?.name ?: nextProgram?.name ?: setup?.name ?: if (planning && picking) "Plan what's next" else if (picking) "New plan" else "Programs",
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            when {
                                building -> onBack()
                                editProgram != null -> if (startEditing) onBack() else editing = false
                                nextProgram != null -> changing = null
                                setup != null -> {
                                    setupKey = null
                                    if (built != null) {
                                        built = null
                                        building = true
                                    }
                                }
                                planning && picking -> {
                                    picking = false
                                    planning = false
                                    planOpen = true
                                }
                                picking && data?.active != null && !startPicking -> picking = false
                                else -> onBack()
                            }
                        },
                    ) {
                        Icon(KairosIcons.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { inner ->
        Box(Modifier.padding(inner).fillMaxSize()) {
            val d = data
            when {
                d == null && error == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                d == null -> Text(
                    error ?: "",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                )
                building -> BuildPlanContent(
                    busy = busy,
                    rebuild = rebuild,
                    onDone = { req0, plan ->
                        val req = if (rebuild) req0.copy(rebuild = true) else req0
                        val prog = plan.program
                        // Rebuilding with the program that's running keeps it as it is.
                        val same = rebuild && prog != null && req.programDays != null
                        if (prog != null && !same) {
                            built = req to plan
                            building = false
                            useVersion = false
                            setupKey = prog.key
                        } else {
                            act(block = { session.startBuild(body = req) }) { onEditPlan() }
                        }
                    },
                )
                editProgram != null && editSetup != null && !editProgram.builder -> ProgramSetup(
                    program = editProgram,
                    current = d.current,
                    warmups = d.warmups,
                    otherDays = d.otherDays,
                    busy = busy,
                    error = error,
                    initial = editSetup,
                    // The 5 × 10 lifts' own too (0.672.0).
                    nextMaxes = (editAlso ?: d.active)?.let { a -> a.maxes.associate { it.poolExerciseId to it.weight } + a.supplemental.associate { it.poolExerciseId to it.weight } },
                    editMode = true,
                    alongside = editAlso != null,
                    onStart = { req -> act(block = { session.startProgram(req.copy(programId = editId)) }) { afterEdit() } },
                )
                editProgram != null && editSetup != null -> BlockBuilder(
                    program = editProgram,
                    garageFeet = d.garageFeet.takeIf { d.canEditGarage },
                    onGarage = { feet -> act(block = { session.setGarageFeet(feet) }) },
                    current = d.current,
                    warmups = d.warmups,
                    otherDays = d.otherDays,
                    busy = busy,
                    error = error,
                    initial = editSetup,
                    nextMaxes = (editAlso ?: d.active)?.maxes?.associate { it.poolExerciseId to it.weight },
                    alongside = editAlso != null,
                    onStart = { req -> act(block = { session.startProgram(req.copy(programId = editId)) }) { afterEdit() } },
                )
                nextProgram != null && nextSetup != null && nextProgram.builder -> BlockBuilder(
                    program = nextProgram,
                    garageFeet = d.garageFeet.takeIf { d.canEditGarage },
                    onGarage = { feet -> act(block = { session.setGarageFeet(feet) }) },
                    current = d.current,
                    warmups = d.warmups,
                    otherDays = d.otherDays,
                    busy = busy,
                    error = error,
                    initial = nextSetup,
                    nextMaxes = changing,
                    onStart = { req ->
                        act(block = { session.startProgram(req.copy(next = true)) }) {
                            changing = null
                            reload()
                        }
                    },
                )
                setup != null && setup.builder -> key(setup.key) {
                    BlockBuilder(
                        program = setup,
                        garageFeet = d.garageFeet.takeIf { d.canEditGarage },
                        onGarage = { feet -> act(block = { session.setGarageFeet(feet) }) },
                        current = d.current,
                        warmups = d.warmups,
                    otherDays = d.otherDays,
                        busy = busy,
                        error = error,
                        alongside = adding,
                        planMode = planning,
                        onStart = { req ->
                            val running = data?.active
                            if (planning && running != null) {
                                act(block = { session.startProgram(req.copy(plan = true, programId = running.id.ifBlank { null })) }) {
                                    setupKey = null
                                    picking = false
                                    planning = false
                                    reload()
                                }
                            } else {
                                act(block = { session.startProgram(if (adding) req.copy(add = true) else req) }) {
                                    setupKey = null
                                    picking = false
                                    if (adding) {
                                        adding = false
                                        if (startAdding) onDone() else reload()
                                    } else {
                                        onEditPlan()
                                    }
                                }
                            }
                        },
                    )
                }
                nextProgram != null && nextSetup != null -> ProgramSetup(
                    program = nextProgram,
                    current = d.current,
                    warmups = d.warmups,
                    otherDays = d.otherDays,
                    busy = busy,
                    error = error,
                    initial = nextSetup,
                    nextMaxes = changing,
                    onStart = { req ->
                        act(block = { session.startProgram(req.copy(next = true)) }) {
                            changing = null
                            reload()
                        }
                    },
                )
                setup != null -> key(setup.key, version != null) {
                    ProgramSetup(
                        program = setup,
                        current = version?.extras ?: d.current,
                        warmups = d.warmups,
                    otherDays = d.otherDays,
                        busy = busy,
                        error = error,
                        initial = version?.setup,
                        nextMaxes = version?.setup?.maxes,
                        fromVersion = version != null,
                        alongside = adding,
                        partDays = d.partDays,
                        presetDays = built?.second?.program?.takeIf { it.key == setup.key }?.days,
                        planMode = planning,
                        onStart = { req ->
                            val b = built
                            val running = data?.active
                            if (planning && running != null) {
                                act(block = { session.startProgram(req.copy(plan = true, programId = running.id.ifBlank { null })) }) {
                                    setupKey = null
                                    picking = false
                                    planning = false
                                    reload()
                                }
                            } else if (b != null) {
                                act(block = {
                                    session.startProgram(req)
                                    session.startBuild(body = b.first)
                                }) {
                                    setupKey = null
                                    built = null
                                    onEditPlan()
                                }
                            } else {
                                act(block = { session.startProgram(if (adding) req.copy(add = true) else req) }) {
                                    setupKey = null
                                    picking = false
                                    if (adding) {
                                        adding = false
                                        if (startAdding) onDone() else reload()
                                    } else {
                                        onEditPlan()
                                    }
                                }
                            }
                        },
                    )
                }
                else -> Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val a = d.active
                    if (a != null && !picking) {
                        val builder = d.choices.any { it.key == a.key && it.builder }
                        ActiveProgramCard(
                            info = a,
                            builder = builder,
                            onEdit = if (d.setup != null) ({ editing = true }) else null,
                            onCycle = { cycleOpen = true },
                            onChange = { picking = true },
                            onEnd = { ending = true },
                            onPlan = { planOpen = true },
                        )
                        // Programs beside the first (v0.543): each its own What's next and End.
                        d.also.forEach { x ->
                            OutlinedCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(x.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                        Text(x.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (x.blockDone) ProgramPill(label = "What's next?", filled = true, modifier = Modifier.fillMaxWidth(), onClick = { nextAlso = x.id })
                                    TextButton(onClick = { endingAlso = x.id }) { Text("End ${x.name}") }
                                }
                            }
                        }
                        ProgramPill(
                            label = "Add program",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                if (d.also.isNotEmpty()) askThird = true
                                else {
                                    adding = true
                                    picking = true
                                }
                            },
                        )
                    } else if (planning) {
                        // The next program (0.642): set up now, started when the cycle ends.
                        Text("Pick the next program", style = MaterialTheme.typography.titleMedium)
                        d.choices.filter { c -> c.key != d.active?.key && c.key != "max-test" }.forEach { c ->
                            ProgramChoiceCard(c = c, edited = d.versions.containsKey(c.key), onPick = { pick(c.key) })
                        }
                    } else if (adding) {
                        // Only programs to add, none already running.
                        d.choices.filter { c -> c.key != d.active?.key && d.also.none { it.key == c.key } }.forEach { c ->
                            ProgramChoiceCard(c = c, edited = d.versions.containsKey(c.key), onPick = { pick(c.key) })
                        }
                    } else {
                        ChooserTabs(selected = tab, onSelect = { tab = it })
                        when (tab) {
                            "programs" -> {
                                d.choices.forEach { c ->
                                    ProgramChoiceCard(c = c, edited = d.versions.containsKey(c.key), onPick = { pick(c.key) })
                                }
                                onBuildOwn?.let { own ->
                                    OutlinedCard(onClick = own, modifier = Modifier.fillMaxWidth()) {
                                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("Build my own", style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "No program: pick each day yourself.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                                onOpenRotation?.let { open ->
                                    OutlinedCard(onClick = open, modifier = Modifier.fillMaxWidth()) {
                                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("Rolling plan", style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "Workouts in a set order every few days, whatever the weekday.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                            else -> PlanLibrary(mine = tab == "mine", onUsed = onDone)
                        }
                    }
                    error?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }

    val askingChoice = asking?.let { k -> data?.choices?.firstOrNull { it.key == k } }
    val askingVersion = asking?.let { k -> data?.versions?.get(k) }
    if (askingChoice != null && askingVersion != null) {
        AnimatedDialog(
            onDismissRequest = { asking = null },
            title = askingChoice.name,
            dismissButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        val k = askingChoice.key
                        act(block = { session.forgetProgramVersion(k) }) {
                            useVersion = false
                            setupKey = k
                            asking = null
                            reload()
                        }
                    },
                ) {
                    Text("Forget my version")
                }
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ProgramPill(
                    label = "Your version · ${shortDate(askingVersion.savedOn)}",
                    filled = true,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        useVersion = true
                        setupKey = askingChoice.key
                        asking = null
                    },
                )
                ProgramPill(
                    label = "Default",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        useVersion = false
                        setupKey = askingChoice.key
                        asking = null
                    },
                )
            }
        }
    }

    // With another program running (v0.543), ending the first takes only its days.
    if (ending && data?.also?.isNotEmpty() == true) {
        AnimatedDialog(
            onDismissRequest = { ending = false },
            title = "End ${data?.active?.name ?: "program"}?",
            confirmButton = {
                TextButton(onClick = { ending = false; act(block = { session.endProgram(restore = false, programId = data?.active?.id) }) { onDone() } }) {
                    Text("End")
                }
            },
            dismissButton = { TextButton(onClick = { ending = false }) { Text("Cancel") } },
        ) {}
    }
    if (ending && data?.also?.isNotEmpty() != true) {
        AnimatedDialog(
            onDismissRequest = { ending = false },
            title = "End ${data?.active?.name ?: "program"}?",
            confirmButton = {
                TextButton(onClick = { ending = false; act(block = { session.endProgram(restore = true) }) { onDone() } }) {
                    Text("Go back to my old plan")
                }
            },
            dismissButton = {
                TextButton(onClick = { ending = false; act(block = { session.endProgram(restore = false) }) { onDone() } }) {
                    Text("Keep this plan")
                }
            },
        ) {}
    }

    val active = data?.active
    if (cycleOpen && active != null && active.blockDone) {
        WhatsNextDialog(
            info = active,
            busy = busy,
            onClose = { cycleOpen = false },
            onContinue = { raises ->
                cycleOpen = false
                act(block = { session.nextProgramBlock(raise = false, raises = raises, programId = active.id.ifBlank { null }) })
            },
            onNewPlan = {
                cycleOpen = false
                picking = true
            },
            onTry = { key ->
                cycleOpen = false
                picking = true
                pick(key)
            },
            onSaveTest = { use ->
                cycleOpen = false
                act(block = { session.answerMaxTest(programId = active.id.ifBlank { null }, use = use) }) { reload(); picking = true }
            },
            onMaxTestWeek = {
                cycleOpen = false
                picking = true
                pick("max-test")
            },
        )
    }
    if (planOpen && active != null && active.endsOn != null) {
        PlanNextDialog(
            info = active,
            busy = busy,
            onClose = { planOpen = false },
            onContinue = {
                planOpen = false
                act(block = { session.planNext(programId = active.id.ifBlank { null }, kind = "continue") })
            },
            onClear = {
                planOpen = false
                act(block = { session.planNext(programId = active.id.ifBlank { null }, kind = "clear") })
            },
            onDeload = { act(block = { session.seventhWeek(programId = active.id.ifBlank { null }, kind = "deload") }) },
            onMaxTestWeek = {
                planOpen = false
                planning = true
                picking = true
                pick("max-test")
            },
            onSwitch = {
                planOpen = false
                planning = true
                picking = true
            },
            onLifts = data?.choices?.firstOrNull { it.key == active.key }
                ?.takeIf { c -> data?.setup != null && c.days.any { d -> d.roles.any { !it.main } } }
                ?.let { { planOpen = false; liftsOpen = true } },
        )
    }
    val liftsChoice = data?.choices?.firstOrNull { it.key == active?.key }
    val liftsSetup = data?.setup
    if (liftsOpen && active != null && active.endsOn != null && liftsChoice != null && liftsSetup != null) {
        NextLiftsDialog(
            info = active,
            choice = liftsChoice,
            setup = liftsSetup,
            busy = busy,
            onBack = { liftsOpen = false; planOpen = true },
            onClose = { liftsOpen = false },
            onSave = { lifts ->
                liftsOpen = false
                act(block = { session.planNext(programId = active.id.ifBlank { null }, kind = "continue", lifts = lifts) })
            },
        )
    }
    data?.also?.firstOrNull { it.id == nextAlso }?.let { x ->
        WhatsNextDialog(
            info = x,
            busy = busy,
            onClose = { nextAlso = null },
            onContinue = { raises ->
                nextAlso = null
                act(block = { session.nextProgramBlock(raise = false, raises = raises, programId = x.id) })
            },
            onNewPlan = {
                nextAlso = null
                endingAlso = x.id
            },
            onTry = { key ->
                nextAlso = null
                adding = true
                picking = true
                pick(key)
            },
            onSaveTest = { use ->
                nextAlso = null
                act(block = { session.answerMaxTest(programId = x.id, use = use) }) { reload(); endingAlso = x.id }
            },
        )
    }
    if (askThird) {
        val names = listOfNotNull(data?.active?.name) + data?.also.orEmpty().map { it.name }
        AnimatedDialog(
            onDismissRequest = { askThird = false },
            title = "Add a third program?",
            confirmButton = {
                TextButton(onClick = {
                    askThird = false
                    adding = true
                    picking = true
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { askThird = false }) { Text("Cancel") } },
        ) {
            Text("You already have 2 programs: ${names.joinToString(" and ")}.", style = MaterialTheme.typography.bodyMedium)
        }
    }
    data?.also?.firstOrNull { it.id == endingAlso }?.let { x ->
        AnimatedDialog(
            onDismissRequest = { endingAlso = null },
            title = "End ${x.name}?",
            confirmButton = {
                TextButton(onClick = {
                    endingAlso = null
                    act(block = { session.endProgram(restore = false, programId = x.id) })
                }) { Text("End") }
            },
            dismissButton = { TextButton(onClick = { endingAlso = null }) { Text("Cancel") } },
            content = {},
        )
    }
}

@Composable
internal fun ChooserTabs(
    selected: String,
    onSelect: (String) -> Unit,
    tabs: List<Pair<String, String>> = listOf("programs" to "Programs", "mine" to "My plans", "household" to "Household"),
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        tabs.forEach { (key, label) ->
            val on = key == selected
            Box(
                Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (on) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onSelect(key) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ActiveProgramCard(
    info: ProgramInfoDto,
    /** A builder program (Odd squad): its weights are for 5 reps, and Edit. */
    builder: Boolean = false,
    onEdit: (() -> Unit)? = null,
    onCycle: () -> Unit,
    onChange: () -> Unit,
    onEnd: () -> Unit,
    /** Plan what's next (0.642): from the cycle's last week. */
    onPlan: () -> Unit = {},
) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(info.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(
                    info.spanEndsOn?.let { "${info.label} \u00b7 7th week ends ${com.kairos.app.ui.common.dueDateShort(it)}" }
                        ?: info.endsOn?.let { "${info.label} \u00b7 cycle ends ${com.kairos.app.ui.common.dueDateShort(it)}" } ?: info.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val next = info.next
            if (info.blockDone && next != null && next.kind == "switch") {
                Text("${next.name} starts shortly", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            } else if (info.blockDone) {
                ProgramPill(label = if (next?.kind == "continue") "Confirm raises" else "Cycle done · what's next?", filled = true, onClick = onCycle)
            }
            PlanNextLine(info = info, onPlan = onPlan)
            if (info.maxes.isNotEmpty()) {
                Text(
                    if (builder) "WEIGHT FOR 5 REPS" else "TRAINING MAXES",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
                info.maxes.forEachIndexed { i, m ->
                    if (i > 0) HorizontalDivider()
                    MaxRow(name = m.name, weight = m.weight, est = m.est)
                }
                // A 5 × 10 with another lift (0.672.0).
                info.supplemental.forEach { m ->
                    HorizontalDivider()
                    MaxRow(name = "${m.name} \u00b7 5 \u00d7 10", weight = m.weight)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                onEdit?.let { edit ->
                    Text(
                        "Edit",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { edit() }.padding(vertical = 6.dp),
                    )
                }
                Text(
                    "Change program",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { onChange() }.padding(vertical = 6.dp),
                )
                Text(
                    "End program",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable { onEnd() }.padding(vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
/** A training max, shown only (v0.495): it holds for the program and changes
 *  at the end of a cycle (Next cycle, or with changes) or by restarting. */
private fun MaxRow(name: String, weight: Double, est: Double? = null) {
    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        if (est != null) {
            Text(MovementSetsViewModel.fmt(weight) + " \u00b7 ", style = MaterialTheme.typography.bodyLarge)
        }
        Text(MovementSetsViewModel.fmt(est ?: weight), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun NumberField(value: String, label: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter { c -> c.isDigit() || c == '.' }.take(6)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.width(88.dp).semantics { contentDescription = label },
    )
}

/**
 * What's next at the end of a cycle (v0.542; the web's WhatsNext): each main
 * lift with the suggested raise or Same (tap to change), Continue (every
 * other day as it is) or Switch program (0.663.1); a harder program to preview
 * when the cycle felt easy.
 */
@Composable
private fun WhatsNextDialog(
    info: ProgramInfoDto,
    busy: Boolean,
    onClose: () -> Unit,
    onContinue: (Map<String, Double>) -> Unit,
    onNewPlan: () -> Unit,
    onTry: (String) -> Unit,
    /** The Max test week's results (0.638): saves them, then the next program. */
    onSaveTest: ((Map<String, Boolean>) -> Unit)? = null,
    /** Set up the Max test week next (0.638). */
    onMaxTestWeek: (() -> Unit)? = null,
) {
    // The Max test week (0.638, server 0.869): its results, then a new program.
    info.maxTest?.let { t ->
        AnimatedDialog(onDismissRequest = onClose, title = "${info.name}: results") {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                MaxTestCard(test = t, busy = busy, onSave = { use -> onSaveTest?.invoke(use) })
            }
        }
        return
    }
    fun by(id: String): Double {
        val c = info.check.firstOrNull { it.poolExerciseId == id }
        // A raise, or a drop after a missed + set (v0.548).
        return if (c != null && c.suggest != 0.0) c.suggest else info.maxes.firstOrNull { it.poolExerciseId == id }?.step ?: 5.0
    }
    val on = remember(info) {
        mutableStateMapOf<String, Boolean>().apply {
            info.maxes.forEach { m ->
                val c = info.check.firstOrNull { it.poolExerciseId == m.poolExerciseId }
                put(m.poolExerciseId, (c?.suggest ?: m.step) != 0.0)
            }
        }
    }
    var preview by remember { mutableStateOf(false) }
    val h = info.harder
    AnimatedDialog(
        onDismissRequest = onClose,
        title = "${info.name}: what's next?",
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            info.maxes.forEach { m ->
                val c = info.check.firstOrNull { it.poolExerciseId == m.poolExerciseId }
                val up = on[m.poolExerciseId] == true
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(m.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            (c?.reason?.takeIf { it.isNotBlank() }?.let { "$it · " } ?: "") +
                                "${MovementSetsViewModel.fmt(m.weight)} → ${MovementSetsViewModel.fmt(if (up) m.weight + by(m.poolExerciseId) else m.weight)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (!up) MaterialTheme.colorScheme.surface else if (by(m.poolExerciseId) < 0) Color(0xFFD97706) else Color(0xFF059669))
                            .border(1.dp, if (!up) MaterialTheme.colorScheme.outlineVariant else if (by(m.poolExerciseId) < 0) Color(0xFFD97706) else Color(0xFF059669), RoundedCornerShape(50))
                            .clickable { on[m.poolExerciseId] = !up }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            when {
                                !up -> "Same"
                                by(m.poolExerciseId) < 0 -> "\u2212${MovementSetsViewModel.fmt(-by(m.poolExerciseId))}"
                                else -> "+${MovementSetsViewModel.fmt(by(m.poolExerciseId))}"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (up) Color.White else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            if (h != null) {
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Try ${h.name}?", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text("${h.days.size} days · ${h.weeks} weeks", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        ProgramPill(label = "Preview", onClick = { preview = true })
                    }
                }
            }
            ProgramPill(
                label = "Continue ${info.name} · cycle ${info.cycle + 1}",
                filled = true,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
                onClick = { onContinue(info.maxes.associate { it.poolExerciseId to if (on[it.poolExerciseId] == true) by(it.poolExerciseId) else 0.0 }) },
            )
            onMaxTestWeek?.let { test ->
                ProgramPill(label = "Max test week · find your 1-rep maxes", modifier = Modifier.fillMaxWidth(), onClick = test)
                if (info.seventh == "test") {
                    Text(
                        "You just tested your training maxes. A deload week first usually gives better numbers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            ProgramPill(label = "Switch program", modifier = Modifier.fillMaxWidth(), onClick = onNewPlan)
        }
    }
    if (preview && h != null) {
        AnimatedDialog(onDismissRequest = { preview = false }, title = h.name) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(h.blurb, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                h.days.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                ProgramPill(label = "Start ${h.name}", filled = true, modifier = Modifier.fillMaxWidth(), onClick = { onTry(h.key) })
            }
        }
    }
}

@Composable
private fun ProgramChoiceCard(c: ProgramChoiceDto, edited: Boolean = false, onPick: () -> Unit) {
    OutlinedCard(onClick = onPick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(c.name, style = MaterialTheme.typography.titleMedium)
                    if (edited) {
                        Text(
                            "EDITED",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    "${c.days.size} days · ${c.weeks} wk",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(c.blurb, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Filled (the main choice) or outlined pill, like the set logger's. */
@Composable
internal fun ProgramPill(
    label: String,
    filled: Boolean = false,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .heightIn(min = 40.dp)
            .clip(shape)
            .background(if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .border(1.dp, if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, shape)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (filled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** Every setup's step header (v0.540): bars, then "2 OF 5 · LIFTS". */
@Composable
internal fun SetupStepHeader(steps: List<String>, step: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            steps.forEachIndexed { i, _ ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (i <= step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                )
            }
        }
        Text(
            "${step + 1} of ${steps.size} \u00b7 ${steps[step]}".uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// --- Shared setup steps (v0.542; the web's setup-parts) ----------------------

/** Sunday first, for the weekday lists (0.668.0: the week starts on Sunday everywhere). */
internal val WEEK_ORDER = listOf(0, 1, 2, 3, 4, 5, 6)
private val SETUP_DAY = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
private val OTHER_ADDS = listOf("core", "arms", "iso", "mobility", "stretching", "cardio", "conditioning", "strength", "endurance")
private val OTHER_LABEL = mapOf(
    "rest" to "Rest", "skip" to "Skip", "core" to "Core", "arms" to "Arms", "iso" to "Isometric",
    "mobility" to "Mobility", "stretching" to "Stretching", "cardio" to "Cardio",
    "conditioning" to "Conditioning", "strength" to "Strength", "endurance" to "Endurance", "custom" to "As it is",
)
private val STRENGTH_GROUPS = listOf(
    "CHEST" to "Chest", "BACK" to "Back", "SHOULDERS" to "Shoulders", "LEGS" to "Legs",
    "DEADLIFT" to "Deadlift", "ARMS" to "Arms", "FULL_BODY" to "Full body",
)

/** "arms@a,b|notest" → arms, [a, b], false (v0.547; the web's splitOther). */
internal data class OtherPick(val kind: String, val ids: List<String>, val test: Boolean?)
internal fun splitOther(v: String): OtherPick {
    val at = v.indexOf('@')
    if (at < 0) return OtherPick(kind = v, ids = emptyList(), test = null)
    val parts = v.substring(at + 1).split('|')
    val ids = parts[0].split(',').filter { it.isNotBlank() }.distinct().take(12)
    val test = when (parts.getOrNull(1)) { "test" -> true; "notest" -> false; else -> null }
    return OtherPick(kind = v.substring(0, at), ids = ids, test = test)
}
internal fun joinOther(kind: String, ids: List<String>, test: Boolean? = null): String =
    if (ids.isEmpty()) kind else "$kind@${ids.joinToString(",")}" + when (test) { true -> "|test"; false -> "|notest"; null -> "" }

/** A day can hold several adds (0.663; the web's other-days): "core@a;iso". */
internal const val MAX_DAY_ADDS = 4
internal fun otherItems(raw: String): List<String> = raw.split(';').filter { it.isNotBlank() }
internal fun joinItems(items: List<String>): String = if (items.isEmpty()) "skip" else items.joinToString(";")
internal fun hasItemKind(raw: String, kind: String): Boolean = otherItems(raw).any { splitOther(it).kind == kind }

/** A kind's words: "Core", "Strength · Legs", "As it is"; several: "Core + Isometric". */
internal fun otherWords(raw: String): String =
    if (otherItems(raw).size > 1) otherItems(raw).joinToString(" + ") { otherWord(it) } else otherWord(raw)

private fun otherWord(raw: String): String = splitOther(raw).kind.let { kind ->
    if (kind.startsWith("strength:")) "Strength · " + (STRENGTH_GROUPS.firstOrNull { it.first == kind.removePrefix("strength:") }?.second ?: "")
    else OTHER_LABEL[kind] ?: kind
}

/** The other days to start from: the same program keeps what each day holds;
 *  a new one keeps the rest days only. */
internal fun startOther(had: List<String>, same: Boolean): Map<Int, String> =
    had.mapIndexed { d, k -> d to if (same) k else if (k == "rest") "rest" else "skip" }.toMap()

/** What the setup sends: the other days only; cardio and conditioning days
 *  picked there go into those steps' days. */
internal data class OtherPayload(val other: Map<String, String>, val cardioDays: List<Int>, val conditioningDays: List<Int>)
internal fun otherPayload(programDays: List<Int>, other: Map<Int, String>, cardio: List<Int>, conditioning: List<Int>): OtherPayload {
    val out = (0..6).filter { it !in programDays }.associate { it.toString() to (other[it] ?: "skip") }
    // A day with several adds (0.663) counts for each.
    fun pick(k: String) = out.filter { hasItemKind(raw = it.value, kind = k) }.keys.map { it.toInt() }
    return OtherPayload(
        other = out,
        cardioDays = (cardio + pick("cardio")).distinct().sorted(),
        conditioningDays = (conditioning + pick("conditioning")).distinct().sorted(),
    )
}

@Composable
private fun SetupChip(on: Boolean, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .border(1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, RoundedCornerShape(50))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
    }
}

/** Other days (v0.542): each weekday the program doesn't use is Rest, Skip
 *  or something added; "As it is" for a day built by hand. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OtherDaysStep(
    programDays: List<Int>,
    other: Map<Int, String>,
    onChange: (Int, String) -> Unit,
    had: List<String>? = null,
) {
    // An add's own window (v0.547): the day, which of its adds (0.663), the add.
    var win by remember { mutableStateOf<Triple<Int, Int, String>?>(null) }
    // Days showing the kinds to add another (0.663).
    var adding by remember { mutableStateOf(setOf<Int>()) }
    val open = WEEK_ORDER.filter { it !in programDays }
    if (open.isEmpty()) {
        Text("Every day has the program.", style = MaterialTheme.typography.bodyMedium)
        return
    }
    fun addKind(d: Int, items: List<String>, a: String) {
        val item = if (a == "strength") "strength:CHEST" else a
        val next = items + item
        onChange(d, joinItems(items = next))
        adding = adding - d
        if (hasOtherWindow(item)) win = Triple(d, next.size - 1, item)
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        open.forEachIndexed { i, d ->
            if (i > 0) HorizontalDivider()
            val raw = other[d] ?: "skip"
            val k = splitOther(raw).kind
            val added = k != "rest" && k != "skip"
            val custom = had?.getOrNull(d) == "custom"
            val items = if (k == "rest" || k == "skip" || k == "custom") emptyList() else otherItems(raw)
            val kinds = items.map { splitOther(it).kind }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(SETUP_DAY[d], style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(40.dp).align(Alignment.CenterVertically))
                SetupChip(on = k == "rest", label = "Rest", onClick = { onChange(d, "rest") })
                SetupChip(on = k == "skip", label = "Skip", onClick = { onChange(d, "skip") })
                SetupChip(on = added, label = "Add", onClick = {
                    if (!added) {
                        if (custom) onChange(d, "custom") else addKind(d = d, items = emptyList(), a = "core")
                    }
                })
            }
            if (added) {
                Column(Modifier.padding(start = 46.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (custom) SetupChip(on = k == "custom", label = OTHER_LABEL.getValue("custom"), onClick = { onChange(d, "custom") })
                    // What the day holds (0.663: one or more), each opening its window.
                    items.forEachIndexed { at, item ->
                        val ik = splitOther(item).kind
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(start = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                if (hasOtherWindow(ik)) "${otherWords(item)} \u00b7 ${pickedShort(raw = item)}" else otherWords(item),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = hasOtherWindow(ik)) { win = Triple(d, at, item) }
                                    .padding(vertical = 10.dp),
                            )
                            IconButton(onClick = { onChange(d, joinItems(items = items.filterIndexed { j, _ -> j != at })) }) {
                                Icon(KairosIcons.Close, contentDescription = "Remove ${otherWords(item)}", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    if (k != "custom" && (items.isEmpty() || d in adding)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OTHER_ADDS.filter { a -> kinds.none { x -> if (a == "strength") x.startsWith("strength:") else x == a } }.forEach { a ->
                                SetupChip(on = false, label = OTHER_LABEL.getValue(a), onClick = { addKind(d = d, items = items, a = a) })
                            }
                        }
                    } else if (items.isNotEmpty() && items.size < MAX_DAY_ADDS) {
                        Text(
                            "+ Add another",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable { adding = adding + d }
                                .padding(vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
    win?.let { (d, at, raw) ->
        OtherDayWindow(
            day = d,
            raw = raw,
            onDismiss = { win = null },
            onDone = { v ->
                // Put the window's pick in the add's place on the day (0.663).
                val items = otherItems(other[d] ?: "skip").filter { splitOther(it).kind !in listOf("rest", "skip", "custom") }.toMutableList()
                if (at in items.indices) items[at] = v else items.add(v)
                onChange(d, joinItems(items = items))
                win = null
            },
        )
    }
}

/** An add's pick beside its name (0.663): "4 rotating", "2 picked", "Row 40 min", or "Choose". */
private fun pickedShort(raw: String): String {
    val p = splitOther(raw)
    if (p.kind == "endurance" && p.ids.isNotEmpty()) {
        val e = enduranceOf(p.ids)
        return if (e.mode == "circuit") "circuits \u00b7 ${p.ids.size} rotating" else enduranceName(e).substringAfter(" \u00b7 ")
    }
    if (p.ids.isEmpty()) return "Choose"
    val rotating = p.kind in listOf("core", "arms", "iso", "carry", "mobility")
    return if (rotating && p.ids.size > 1) "${p.ids.size} rotating" else "${p.ids.size} picked"
}

private fun hasOtherWindow(k: String) = k in listOf("core", "arms", "iso", "mobility", "stretching", "endurance", "carry") || k.startsWith("strength:")

// --- Endurance days and finishers (v0.548; the web's other-days) -------------

private val ENDURANCE_CARDIO = listOf("ROW" to "Row", "RUN" to "Run", "RUCK" to "Ruck", "BIKE" to "Bike", "WALK" to "Walk", "HIKE" to "Hike", "ROPE" to "Jump rope")
private fun enduranceClock(sec: Int) = "${sec / 60}:${(sec % 60).toString().padStart(2, '0')}"

/** "steady.ROW.40", "int.BIKE.8.60.60", else circuit ids. */
private data class EndurancePick(val mode: String, val cardio: String = "ROW", val minutes: Int = 30, val rounds: Int = 8, val work: Int = 60, val rest: Int = 60, val ids: List<String> = emptyList())
private fun enduranceOf(ids: List<String>): EndurancePick {
    val p = ids.firstOrNull().orEmpty().split('.')
    val cardio = p.getOrNull(1)?.takeIf { c -> ENDURANCE_CARDIO.any { it.first == c } } ?: "ROW"
    fun n(i: Int, lo: Int, hi: Int, d: Int) = p.getOrNull(i)?.toIntOrNull()?.takeIf { it in lo..hi } ?: d
    return when {
        p.firstOrNull() == "steady" -> EndurancePick(mode = "steady", cardio = cardio, minutes = n(2, 5, 240, 30))
        p.firstOrNull() == "int" -> EndurancePick(mode = "int", cardio = cardio, rounds = n(2, 1, 40, 8), work = n(3, 10, 1200, 60), rest = n(4, 0, 1200, 60))
        ids.isNotEmpty() -> EndurancePick(mode = "circuit", ids = ids)
        else -> EndurancePick(mode = "steady")
    }
}
private fun enduranceIds(p: EndurancePick): List<String> = when (p.mode) {
    "steady" -> listOf("steady.${p.cardio}.${p.minutes}")
    "int" -> listOf("int.${p.cardio}.${p.rounds}.${p.work}.${p.rest}")
    else -> p.ids
}
private fun enduranceName(p: EndurancePick): String {
    val c = ENDURANCE_CARDIO.firstOrNull { it.first == p.cardio }?.second ?: "Cardio"
    return if (p.mode == "steady") "Long steady \u00b7 $c ${p.minutes} min" else "Intervals \u00b7 $c ${p.rounds} \u00d7 ${enduranceClock(p.work)} / ${enduranceClock(p.rest)}"
}
internal val FINISH_LABEL = mapOf("none" to "None", "core" to "Core", "iso" to "Holds", "carry" to "Carries")

/** What a day's window picked: "Long steady · Row 40 min", "Core · 2 picked", or "Choose". */
private fun pickedWords(raw: String): String {
    val p = splitOther(raw)
    if (p.kind == "endurance" && p.ids.isNotEmpty()) {
        val e = enduranceOf(p.ids)
        return if (e.mode == "circuit") "Circuits \u00b7 ${p.ids.size} picked" else enduranceName(e)
    }
    return if (p.ids.isNotEmpty()) "${FINISH_LABEL[p.kind] ?: otherWords(p.kind)} \u00b7 ${p.ids.size} picked" else "Choose"
}

/**
 * An added other day's own window (v0.547): the Core, Arms or Isometric
 * workouts to rotate (with the monthly test), a Mobility or Stretching
 * routine, or a muscle group and its movements. Done sends them with the
 * day; Back keeps the day as it was.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OtherDayWindow(day: Int, raw: String, onDismiss: () -> Unit, onDone: (String) -> Unit, title: String? = null) {
    val session = rememberContainer().sessionRepository
    val start = remember(raw) { splitOther(raw) }
    val kind = start.kind
    val end = kind == "endurance"
    val rot = kind == "core" || kind == "arms" || kind == "iso" || kind == "carry" || end
    // Endurance (v0.548): Long steady, Intervals, or circuits to rotate.
    val first = remember(raw) { enduranceOf(if (end) start.ids else emptyList()) }
    var mode by remember { mutableStateOf(first.mode) }
    var cardio by remember { mutableStateOf(first.cardio) }
    var minutes by remember { mutableStateOf(first.minutes) }
    var rounds by remember { mutableStateOf(first.rounds) }
    var work by remember { mutableStateOf(first.work) }
    var rest by remember { mutableStateOf(first.rest) }
    var ids by remember { mutableStateOf(if (end) first.ids else start.ids) }
    var test by remember { mutableStateOf(start.test ?: (kind == "core" || kind == "iso")) }
    var group by remember { mutableStateOf(if (kind.startsWith("strength:")) kind.removePrefix("strength:") else "CHEST") }
    var items by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var pool by remember { mutableStateOf<List<com.kairos.app.data.remote.dto.PoolExerciseDto>?>(null) }
    LaunchedEffect(kind) {
        when {
            rot -> items = runCatching { session.coreWorkouts(kind) }.getOrDefault(emptyList()).map { it.id to it.name }
            kind == "mobility" || kind == "stretching" ->
                items = runCatching { session.warmupRoutines(kind) }.getOrDefault(emptyList()).map { it.id to it.name }
            else -> pool = runCatching { session.loadWorkoutPool().exercises }.getOrDefault(emptyList())
        }
    }
    val strength = kind.startsWith("strength:")
    val list = if (strength) pool?.filter { it.category == "WEIGHTS" && it.muscleGroup == group }?.map { it.id to it.name } else items
    // Its own page (0.663.2): a list to pick from, like the other pickers.
    com.kairos.app.ui.common.FullPage(
        card = true,
        onBack = onDismiss,
        title = title ?: "${SETUP_DAY[day]} \u00b7 ${otherWords(kind)}",
        footer = {
            androidx.compose.material3.Button(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                onClick = {
                onDone(
                    when {
                        end && mode == "circuit" -> if (ids.isEmpty()) "endurance" else joinOther("endurance", ids)
                        end -> joinOther(
                            "endurance",
                            enduranceIds(EndurancePick(mode = mode, cardio = cardio, minutes = minutes, rounds = rounds, work = work, rest = rest)),
                        )
                        rot -> joinOther(kind, ids, if (kind == "core" || kind == "iso") test else null)
                        strength -> joinOther("strength:$group", ids)
                        // Mobility rotates (0.663): every routine picked, in order.
                        kind == "mobility" -> joinOther(kind, ids)
                        else -> joinOther(kind, ids.take(1))
                    },
                )
            }) { Text("Done") }
        },
        content = {
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (end) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("steady" to "Long steady", "int" to "Intervals", "circuit" to "Circuit").forEach { (m, l) ->
                            SetupChip(on = mode == m, label = l, onClick = { mode = m })
                        }
                    }
                }
                if (end && mode != "circuit") {
                    Dropdown(
                        label = "Cardio",
                        selected = ENDURANCE_CARDIO.firstOrNull { it.first == cardio }?.second ?: "Row",
                        options = ENDURANCE_CARDIO,
                        onSelect = { cardio = it },
                    )
                    if (mode == "steady") {
                        val mins = listOf(10, 15, 20, 25, 30, 35, 40, 45, 50, 60, 75, 90, 120)
                        Dropdown(label = "Minutes", selected = "$minutes min", options = mins.map { "$it" to "$it min" }, onSelect = { minutes = it.toInt() })
                    } else {
                        Dropdown(label = "Rounds", selected = "$rounds", options = (1..20).map { "$it" to "$it" }, onSelect = { rounds = it.toInt() })
                        Dropdown(
                            label = "Work",
                            selected = enduranceClock(work),
                            options = listOf(20, 30, 40, 45, 60, 90, 120, 180, 240, 300).map { "$it" to enduranceClock(it) },
                            onSelect = { work = it.toInt() },
                        )
                        Dropdown(
                            label = "Rest",
                            selected = enduranceClock(rest),
                            options = listOf(10, 15, 20, 30, 45, 60, 90, 120, 180).map { "$it" to enduranceClock(it) },
                            onSelect = { rest = it.toInt() },
                        )
                    }
                }
                if (strength) {
                    Dropdown(
                        label = "Muscle group",
                        selected = STRENGTH_GROUPS.firstOrNull { it.first == group }?.second ?: "",
                        options = STRENGTH_GROUPS,
                        onSelect = {
                            group = it
                            ids = emptyList()
                        },
                    )
                }
                if (end && mode != "circuit") {
                    // Long steady and Intervals pick no workouts.
                } else if (list == null) {
                    Text("Loading\u2026", style = MaterialTheme.typography.bodyMedium)
                } else {
                    if (kind == "mobility") {
                        Text("Pick the routines to rotate, one a week, in order.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    list.forEach { (id, name) ->
                        val n = ids.indexOf(id)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    ids = when {
                                        !rot && !strength && kind != "mobility" -> listOf(id)
                                        n >= 0 -> ids - id
                                        else -> ids + id
                                    }
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SetupChip(on = n >= 0, label = if (n >= 0 && (rot || strength || kind == "mobility")) "${n + 1}" else " ", onClick = {
                                ids = when {
                                    !rot && !strength && kind != "mobility" -> listOf(id)
                                    n >= 0 -> ids - id
                                    else -> ids + id
                                }
                            })
                            Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                if (kind == "core" || kind == "iso") {
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (kind == "iso") "Monthly test" else "Plank test",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        androidx.compose.material3.Switch(checked = test, onCheckedChange = { test = it })
                    }
                }
            }
        },
    )
}

/** Warm-up: None, a plain check, or a routine, on every workout day; with a
 *  routine, the days picked below match their workout instead (0.667.0). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WarmupStep(
    warmups: List<com.kairos.app.data.remote.dto.WarmupRoutineDto>,
    warmup: String,
    onWarmup: (String) -> Unit,
    days: List<Pair<Int, String>> = emptyList(),
    matchDays: List<Int> = emptyList(),
    onMatchDays: ((List<Int>) -> Unit)? = null,
) {
    // Match the day (0.667.0): each day's routine follows its muscle group.
    val warmupOptions = listOf("none" to "None", "" to "Just a check", "match" to "Match the day") + warmups.map { it.id to it.name }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Dropdown(
            label = "Warm-up",
            selected = warmupOptions.firstOrNull { it.first == warmup }?.second ?: "Just a check",
            options = warmupOptions,
            onSelect = onWarmup,
        )
        if (onMatchDays != null && days.isNotEmpty() && warmup != "none" && warmup != "match") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Match the day instead", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    days.forEach { (d, label) ->
                        SetupChip(on = d in matchDays, label = label, onClick = { onMatchDays(toggled(matchDays, d)) })
                    }
                }
            }
        }
    }
}

private fun toggled(list: List<Int>, d: Int): List<Int> = if (d in list) list - d else (list + d).sorted()

/** Days with cardio; none leaves it out. */
@Composable
internal fun CardioStep(days: List<Int>, onDays: (List<Int>) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Cardio days", style = MaterialTheme.typography.titleSmall)
        DayChips(value = days, onToggle = { d -> onDays(toggled(days, d)) })
    }
}

/** Finishers: a Core, Holds or Carries rotation after the lifts on each lift
 *  day (v0.548), and conditioning days (picked on the day); None leaves
 *  either out. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FinishersStep(
    days: List<Int>,
    onDays: (List<Int>) -> Unit,
    /** Lift days (v0.548): weekday and the program day's name. */
    liftDays: List<Pair<Int, String>> = emptyList(),
    finishers: Map<Int, String> = emptyMap(),
    onFinisher: ((Int, String) -> Unit)? = null,
) {
    var win by remember { mutableStateOf<Pair<Int, String>?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (liftDays.isNotEmpty() && onFinisher != null) {
            Text("After the lifts", style = MaterialTheme.typography.titleSmall)
            liftDays.forEachIndexed { i, (d, name) ->
                if (i > 0) HorizontalDivider()
                val raw = finishers[d] ?: "none"
                val k = splitOther(raw).kind
                Text("${SETUP_DAY[d]} \u00b7 $name", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("none", "core", "iso", "carry").forEach { f ->
                        SetupChip(on = k == f, label = FINISH_LABEL.getValue(f), onClick = {
                            when {
                                f == "none" -> onFinisher(d, "none")
                                k == f -> win = d to raw
                                else -> {
                                    onFinisher(d, f)
                                    win = d to f
                                }
                            }
                        })
                    }
                }
                if (k != "none") {
                    Text(
                        pickedWords(raw),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { win = d to raw }.padding(vertical = 4.dp),
                    )
                }
            }
        }
        Text("Conditioning days", style = MaterialTheme.typography.titleSmall)
        DayChips(value = days, onToggle = { d -> onDays(toggled(days, d)) })
    }
    win?.let { (d, raw) ->
        OtherDayWindow(
            day = d,
            raw = raw,
            title = "${SETUP_DAY[d]} \u00b7 ${FINISH_LABEL[splitOther(raw).kind] ?: ""}",
            onDismiss = { win = null },
            onDone = { v ->
                onFinisher?.invoke(d, v)
                win = null
            },
        )
    }
}

/** The week before Start: each weekday and what's on it. */
@Composable
internal fun ReviewWeek(days: Map<Int, List<String>>) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
            WEEK_ORDER.forEachIndexed { i, d ->
                if (i > 0) HorizontalDivider()
                val parts = days[d].orEmpty()
                Row(Modifier.padding(vertical = 8.dp)) {
                    Text(SETUP_DAY[d], style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(44.dp))
                    Text(
                        if (parts.isEmpty()) "Nothing" else parts.joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (parts.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

/** A row of the seven weekdays; `value` holds the ones on. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DayChips(value: List<Int>, onToggle: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        WEEKDAYS.forEachIndexed { d, label ->
            val on = d in value
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                    .border(1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
                    .clickable { onToggle(d) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

private fun MutableList<AddedLift>.update(n: Int, change: (AddedLift) -> AddedLift) {
    val i = indexOfFirst { it.n == n }
    if (i >= 0) this[i] = change(this[i])
}

private data class AddedLift(val n: Int, val day: Int, val poolExerciseId: String = "", val scheme: String = "range:3x8-12")

/**
 * Setting a program up, a step at a time (the web's ProgramSetup): a weekday
 * for each program day (two may share one); the lifts — main lifts, then
 * companion lifts with their own sets, swapped, removed or added to; extras
 * (warm-up, cardio and conditioning days, starting from the plan you have);
 * and training maxes (90% of the heaviest you've logged, editable).
 */
@Composable
private fun ProgramSetup(
    program: ProgramChoiceDto,
    current: CurrentExtrasDto,
    warmups: List<com.kairos.app.data.remote.dto.WarmupRoutineDto>,
    busy: Boolean,
    error: String?,
    /** Open on the running program's plan (the next cycle, with changes). */
    initial: com.kairos.app.data.remote.dto.CurrentSetupDto? = null,
    /** The next cycle's training maxes: the Maxes step edits these directly. */
    nextMaxes: Map<String, Double>? = null,
    /** Started from the person's own version (v0.476): its training maxes, and
     *  90% of the best logged for a lift it has none for. */
    fromVersion: Boolean = false,
    /** Changing the running program from the plan page (v0.540): "Save changes". */
    editMode: Boolean = false,
    /** What each weekday holds now, Sunday first (v0.542): the other days start
     *  from it (the same program) or from its rest days (a new one). */
    otherDays: List<String> = emptyList(),
    /** Beside the running program (v0.543): its own days, lifts and maxes only. */
    alongside: Boolean = false,
    onStart: (StartProgramRequest) -> Unit,
    /** Each weekday without any program's entries (0.614, server 0.846): a
     *  new program's other days start from these, so the rest of the plan stays. */
    partDays: List<String>? = null,
    /** Build my plan (0.614): the program's weekdays, already placed. Days,
     *  Other days, Cardio and Finishers are skipped; the parts go in after. */
    presetDays: List<Int>? = null,
    /** Planned to start when the running cycle ends (0.642): "Plan it". */
    planMode: Boolean = false,
) {
    var step by remember(program.key) { mutableStateOf(0) }
    // A new program, not the running one again (0.635): "Weights" in place of
    // "Maxes", every lift's week 1 worked out from real sets.
    val newStart = nextMaxes == null || fromVersion
    val steps = when {
        presetDays != null -> SETUP_STEPS.filter { it !in setOf("Days", "Other days", "Cardio", "Finishers") }
        alongside -> SETUP_STEPS.filter { it !in PLAN_WIDE }
        else -> SETUP_STEPS
    }
        // USMC HITT (0.660): the cards are the lifts, warm-up and finishers.
        .filter { !program.hitt || it !in setOf("Lifts", "Warm-up", "Finishers", "Maxes") }
        // Lift more (0.667.0): the extra-lifts lists for the groups it trains.
        .filter { it != "Lift more" || (program.liftGroups.isNotEmpty() && !alongside) }
        .map { if (it == "Maxes" && newStart) "Weights" else it }
    val cur = steps.getOrElse(step) { "" }
    val days = remember(program.key) {
        mutableStateListOf<Int>().apply {
            addAll(presetDays?.takeIf { it.size == program.days.size } ?: initial?.days?.takeIf { it.size == program.days.size } ?: program.defaultDays)
        }
    }
    val picks = remember(program.key) {
        mutableStateMapOf<String, String?>().apply {
            if (initial != null) putAll(initial.picks)
            else program.days.forEachIndexed { i, d -> d.roles.forEach { r -> put("$i:${r.key}", r.defaultId) } }
        }
    }
    val removed = remember(program.key) { mutableStateListOf<String>().apply { addAll(initial?.removed.orEmpty()) } }
    // The Max test week (0.638): days whose lift sits the week out. They hold
    // nothing; sent on a tested day's weekday, as the server keeps them.
    val skip = remember(program.key) { mutableStateListOf<Int>() }
    val liveDays = days.filterIndexed { i, _ -> i !in skip }
    val firstLive = days.indices.firstOrNull { it !in skip } ?: 0
    val sentDays = days.mapIndexed { i, d -> if (i in skip) days[firstLive] else d }
    fun sentPicks(): Map<String, String?> =
        picks.mapValues { (k, v) -> if (k in removed || (k.substringBefore(":").toIntOrNull() ?: -1) in skip) null else v }
    val schemes = remember(program.key) { mutableStateMapOf<String, String>().apply { putAll(initial?.schemes.orEmpty()) } }
    val added = remember(program.key) {
        mutableStateListOf<AddedLift>().apply {
            initial?.added.orEmpty().forEachIndexed { n, a ->
                add(AddedLift(n = n + 1, day = a.day, poolExerciseId = a.poolExerciseId, scheme = a.scheme ?: ""))
            }
        }
    }
    // "none", "" (just a check) or a routine id; starts from the plan's own (v0.430).
    var warmup by remember(program.key) { mutableStateOf(if (current.warmup) current.warmupRoutine ?: "" else "") }
    // Days whose warm-up matches the day instead (0.667.0).
    var matchDays by remember(program.key) { mutableStateOf(current.warmupMatchDays) }
    var cardio by remember(program.key) { mutableStateOf<List<Int>?>(null) }
    // A new program starts from its own suggestion (0.669.0), not the old plan's.
    var conditioning by remember(program.key) {
        mutableStateOf(if (!newStart) current.conditioningDays else program.conditioningDays)
    }
    var other by remember(program.key) {
        mutableStateOf(
            when {
                presetDays != null -> emptyMap()
                editMode -> startOther(had = otherDays, same = true)
                partDays != null -> startOther(had = partDays, same = true)
                else -> startOther(had = otherDays, same = false)
            },
        )
    }
    // Finishers after the lifts (v0.548), by weekday; the running program's own when changing it.
    // A new program starts from the plan's finishers (0.635), moved to its days.
    var finishers by remember(program.key) {
        mutableStateOf<Map<Int, String>>(
            if (initial != null) {
                initial.finishers.mapNotNull { (k, v) -> k.toIntOrNull()?.let { it to v } }.toMap()
            } else if (alongside) {
                emptyMap<Int, String>()
            } else {
                carryFinishers(
                    current = current.finishers.mapNotNull { (k, v) -> k.toIntOrNull()?.let { it to v } }.toMap(),
                    programDays = presetDays ?: program.defaultDays,
                )
            },
        )
    }
    // The Weights step (0.635): numbers changed there, and what it showed.
    val session = rememberContainer().sessionRepository
    val maxOver = remember(program.key) {
        mutableStateMapOf<String, Double>().apply { if (fromVersion) putAll(nextMaxes.orEmpty()) }
    }
    val startOver = remember(program.key) { mutableStateMapOf<String, Double>() }
    var preview by remember(program.key) { mutableStateOf<List<com.kairos.app.data.remote.dto.StartDayDto>?>(null) }
    var previewFailed by remember(program.key) { mutableStateOf(false) }
    val maxText = remember(program.key) { mutableStateMapOf<String, String>() }
    var tmHelp by remember { mutableStateOf(false) }
    if (tmHelp) {
        AnimatedDialog(
            onDismissRequest = { tmHelp = false },
            title = "Training max",
            confirmButton = { TextButton(onClick = { tmHelp = false }) { Text("OK") } },
        ) {
            Text(
                "The program works from 90% of your max, its training max. Every set is a share of it (65%, 75%, 85%\u2026), " +
                    "which keeps the weights ones you can lift well and leaves room to keep going up. Enter your best; the app does the rest.",
            )
        }
    }
    // The days that get a warm-up (0.667.2), as the server does: the
    // program's days, and other days with work (core, arms, holds, strength,
    // as it is). The warm-up step's "Match the day instead" lists them all.
    val warmDays = (
        days.withIndex()
            .filter { it.index !in skip }
            .map { (i, d) -> d to "${SETUP_DAY[d]} \u00b7 ${program.days.getOrNull(i)?.name.orEmpty()}" } +
            other.filterKeys { it !in days }
                .filter { (_, v) -> otherItems(v).any { x -> splitOther(x).kind.let { k -> k in listOf("core", "arms", "iso", "custom") || k.startsWith("strength:") } } }
                .map { (d, v) -> d to "${SETUP_DAY[d]} \u00b7 ${otherWords(v)}" }
        ).distinctBy { it.first }.sortedBy { it.first }

    val allOptions = remember(program.key) {
        program.days.flatMap { d -> d.roles.flatMap { it.options } }.distinctBy { it.id }.sortedBy { it.name.lowercase() }
    }
    val bestOf = remember(program.key) { allOptions.mapNotNull { o -> o.best?.let { o.id to it } }.toMap() }
    val rowDays = program.days.mapIndexedNotNull { i, d -> if (d.row) days.getOrNull(i) else null }
    val cardioDays = cardio ?: ((if (!newStart) current.cardioDays else program.cardioDays) + rowDays).distinct().sorted()
    val payload = otherPayload(liveDays, other, cardioDays, conditioning)
    // The week before Start (v0.542).
    val review = WEEK_ORDER.associateWith { d ->
        val prog = program.days.filterIndexed { i, _ -> days.getOrNull(i) == d && i !in skip }.map { it.name }
        // A day can hold several adds (0.663).
        val kinds = otherItems(other[d] ?: "skip").map { splitOther(it).kind }
        val k = kinds.firstOrNull() ?: "skip"
        val work = prog.isNotEmpty() || (k != "rest" && k != "skip")
        buildList {
            if (warmup != "none" && work && k != "mobility" && k != "stretching") add("Warm-up")
            addAll(prog)
            val fin = if (prog.isNotEmpty()) splitOther(finishers[d] ?: "none").kind else "none"
            if (fin != "none") add(FINISH_LABEL[fin] ?: fin)
            if (prog.isEmpty()) kinds.filter { it != "skip" && it != "cardio" && it != "conditioning" }.forEach { add(otherWords(it)) }
            if (d in payload.cardioDays) add("Cardio")
            if (d in payload.conditioningDays) add("Conditioning")
        }
    }
    val mains = program.days.flatMapIndexed { i, d ->
        d.roles.filter { it.main && "$i:${it.key}" !in removed }.mapNotNull { r ->
            val id = picks["$i:${r.key}"] ?: return@mapNotNull null
            r.options.firstOrNull { it.id == id }?.let { id to it.name }
        }
    }.distinctBy { it.first }
    // The max asked for is your best (pre-filled from what you've logged); the
    // training max is 90% of it, shown under the field (v0.429).
    // The next cycle: the field is the training max itself, already raised.
    fun maxFor(id: String): String = maxText[id]
        ?: if (nextMaxes != null) {
            nextMaxes[id]?.let { MovementSetsViewModel.fmt(it) }
                ?: bestOf[id]?.takeIf { fromVersion }?.let { MovementSetsViewModel.fmt(((it * 0.9) / 5.0).roundToInt() * 5.0) }
                ?: ""
        }
        else bestOf[id]?.let { MovementSetsViewModel.fmt(it) } ?: ""
    fun tmOf(id: String): Double? = maxFor(id).toDoubleOrNull()?.takeIf { it > 0 }?.let {
        if (nextMaxes != null) it else ((it * 0.9) / 5.0).roundToInt() * 5.0
    }
    // BBB's 5 × 10 lifts (0.672.0): lift id, name, the main lift it follows.
    val supps = program.days.flatMapIndexed { i, d ->
        d.roles.filter { it.main && it.suppOptions.isNotEmpty() && "$i:${it.key}" !in removed }.mapNotNull { r ->
            val main = picks["$i:${r.key}"] ?: return@mapNotNull null
            val id = picks["$i:${r.key}:supp"]?.takeIf { it != main } ?: return@mapNotNull null
            r.suppOptions.firstOrNull { it.id == id }?.let { Triple(id, it.name, main) }
        }
    }.distinctBy { it.first }
    // Its field is the training max itself; new to this setup, 85% of the main lift's.
    fun suppFor(id: String, of: String): String = maxText[id]
        ?: nextMaxes?.get(id)?.let { MovementSetsViewModel.fmt(it) }
        ?: tmOf(of)?.let { MovementSetsViewModel.fmt(((it * 0.85) / 5.0).roundToInt() * 5.0) }
        ?: ""

    // The Weights step's week 1 (0.635), asked again a moment after any change.
    val previewAsk = com.kairos.app.data.remote.dto.ProgramPreviewRequest(
        key = program.key,
        days = sentDays,
        picks = sentPicks(),
        schemes = schemes.toMap(),
        added = added.filter { it.poolExerciseId.isNotBlank() && it.day !in skip }.map {
            AddedLiftRequest(day = it.day, poolExerciseId = it.poolExerciseId, scheme = it.scheme.ifBlank { null })
        },
        maxes = maxOver.toMap(),
        startWeights = startOver.toMap(),
    )
    LaunchedEffect(cur == "Weights", previewAsk) {
        if (cur != "Weights") return@LaunchedEffect
        kotlinx.coroutines.delay(300)
        val got = runCatching { session.previewProgram(previewAsk) }.getOrNull()
        preview = got?.days
        previewFailed = got == null
    }

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SetupStepHeader(steps = steps, step = step)
            when (cur) {
                "Days" -> {
                    Text(program.blurb, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    // USMC HITT (0.660): the gear its cards call for.
                    val missingGear = program.gear.filter { !it.have }
                    if (missingGear.isNotEmpty()) {
                        androidx.compose.material3.OutlinedCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Gear you don't have yet", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(missingGear.joinToString(", ") { it.label }, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Stand-ins until you add them on the Equipment page.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    program.days.forEachIndexed { i, d ->
                        Text(d.name, style = MaterialTheme.typography.titleSmall)
                        if (i !in skip) DayChips(value = listOfNotNull(days.getOrNull(i)), onToggle = { w -> days[i] = w })
                        if (program.maxTest) {
                            TextButton(
                                enabled = i in skip || liveDays.size > 1,
                                onClick = { if (i in skip) skip.remove(i) else skip.add(i) },
                            ) { Text(if (i in skip) "Skipped this week · add it back" else "Skip this test") }
                        }
                    }
                }
                // In weekday order, whatever order the program lists its days (v0.432).
                "Other days" -> OtherDaysStep(
                    programDays = liveDays,
                    other = other,
                    onChange = { d, k -> other = other + (d to k) },
                    had = if (editMode) otherDays else null,
                )
                "Lifts" -> program.days.withIndex().filter { it.index !in skip }.sortedWith(compareBy<IndexedValue<com.kairos.app.data.remote.dto.ProgramDayDto>>({ days[it.index] }, { it.index })).forEach { (i, d) ->
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${d.name} · ${WEEKDAYS[days[i]]}", style = MaterialTheme.typography.titleSmall)
                            val roles = d.roles.filter { "$i:${it.key}" !in removed }
                            roles.filter { it.main }.forEach { r ->
                                val k = "$i:${r.key}"
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        mainTag(program.key),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                    Box(Modifier.weight(1f)) {
                                        Dropdown(
                                            label = "",
                                            title = r.label,
                                            selected = r.options.firstOrNull { it.id == picks[k] }?.name ?: "${r.label}: choose",
                                            options = r.options.map { it.id to it.name },
                                            onSelect = { picks[k] = it.ifBlank { null } },
                                        )
                                    }
                                    r.options.firstOrNull { it.id == picks[k] }?.let { o -> PickedInfo(name = o.name, about = o.about) }
                                }
                                // BBB's 5 × 10 (0.672.0): the same lift, or another as a variation.
                                val main = picks[k]
                                if (r.suppOptions.isNotEmpty() && main != null) {
                                    val sk = "$k:supp"
                                    val chosen = picks[sk]?.takeIf { it != main }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            "5 \u00d7 10",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                        Box(Modifier.weight(1f)) {
                                            Dropdown(
                                                label = "",
                                                title = "${r.label} 5 \u00d7 10 with",
                                                selected = r.suppOptions.firstOrNull { it.id == chosen }?.name ?: "Same lift",
                                                options = listOf("" to "Same lift") + r.suppOptions.filter { it.id != main }.map { it.id to it.name },
                                                onSelect = { picks[sk] = it.ifBlank { null } },
                                            )
                                        }
                                    }
                                    if (chosen != null) {
                                        Text(
                                            "Variation \u00b7 Wendler does the 5 \u00d7 10 with the same lift",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            val companions = roles.filter { !it.main }
                            val extras = added.filter { it.day == i }
                            if (companions.isNotEmpty() || extras.isNotEmpty()) {
                                Text(
                                    "Companion exercises",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            companions.forEach { r ->
                                val k = "$i:${r.key}"
                                CompanionRow(
                                    label = r.label,
                                    options = r.options.map { it.id to (if (it.add) "${it.name} \u00b7 new" else it.name) },
                                    timedIds = r.options.filter { it.timed }.map { it.id }.toSet(),
                                    abouts = r.options.associate { it.id to (it.name to it.about) },
                                    value = picks[k] ?: "",
                                    scheme = schemes[k] ?: r.scheme,
                                    onPick = { picks[k] = it.ifBlank { null } },
                                    onScheme = { schemes[k] = it },
                                    onRemove = { removed.add(k) },
                                )
                            }
                            extras.forEach { a ->
                                CompanionRow(
                                    label = "Added exercise",
                                    options = allOptions.map { it.id to it.name },
                                    timedIds = allOptions.filter { it.timed }.map { it.id }.toSet(),
                                    abouts = allOptions.associate { it.id to (it.name to it.about) },
                                    value = a.poolExerciseId,
                                    scheme = a.scheme,
                                    onPick = { id -> added.update(n = a.n) { it.copy(poolExerciseId = id) } },
                                    onScheme = { s -> added.update(n = a.n) { it.copy(scheme = s) } },
                                    onRemove = { added.removeAll { it.n == a.n } },
                                )
                            }
                            Text(
                                "+ Add exercise",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clickable { added.add(AddedLift(n = (added.maxOfOrNull { it.n } ?: 0) + 1, day = i)) }
                                    .padding(vertical = 6.dp),
                            )
                        }
                    }
                }
                "Warm-up" -> WarmupStep(
                    warmups = warmups,
                    warmup = warmup,
                    onWarmup = { warmup = it },
                    days = warmDays,
                    matchDays = matchDays,
                    onMatchDays = { matchDays = it },
                )
                "Lift more" -> ExtraLiftsCard(groups = program.liftGroups, titled = false)
                "Cardio" -> CardioStep(days = cardioDays, onDays = { cardio = it })
                "Finishers" -> FinishersStep(
                    days = conditioning,
                    onDays = { conditioning = it },
                    liftDays = WEEK_ORDER.mapNotNull { d ->
                        program.days.filterIndexed { i, _ -> days.getOrNull(i) == d && i !in skip }.map { it.name }
                            .takeIf { it.isNotEmpty() }?.let { d to it.joinToString(" + ") }
                    },
                    finishers = finishers,
                    onFinisher = { d, v -> finishers = finishers + (d to v) },
                )
                "Weights" -> StartWeightsStep(
                    days = preview,
                    failed = previewFailed,
                    maxOver = maxOver,
                    startOver = startOver,
                )
                "Maxes" -> {
                    if (mains.isEmpty()) {
                        Text("No main lifts.", style = MaterialTheme.typography.bodyMedium)
                    }
                    mains.forEachIndexed { i, (id, name) ->
                        if (i > 0) HorizontalDivider()
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                bestOf[id]?.let {
                                    Text(
                                        "Best ${MovementSetsViewModel.fmt(it)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                NumberField(value = maxFor(id), label = if (nextMaxes != null) "$name training max" else "$name max", onChange = { maxText[id] = it })
                                if (nextMaxes != null) {
                                    Text(
                                        "Training max",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                } else tmOf(id)?.let {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.clickable { tmHelp = true }.padding(top = 2.dp),
                                    ) {
                                        Text(
                                            "Training max ${MovementSetsViewModel.fmt(it)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Icon(
                                            KairosIcons.Info,
                                            contentDescription = "What's a training max?",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(start = 4.dp).size(14.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                "Review" -> ReviewWeek(days = review)
            }
            // The 5 × 10 lifts' own training maxes (0.672.0), under the main lifts'.
            if (cur == "Maxes") {
                supps.forEach { (id, name, of) ->
                    HorizontalDivider()
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                "For the 5 \u00d7 10 \u00b7 moves with ${mains.firstOrNull { it.first == of }?.second ?: "its main lift"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            NumberField(value = suppFor(id, of), label = "$name training max", onChange = { maxText[id] = it })
                            Text(
                                "Training max",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }
        HorizontalDivider()
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (step > 0) ProgramPill(label = "Back", onClick = { step -= 1 })
            if (step < steps.size - 1) {
                ProgramPill(label = "Next", filled = true, modifier = Modifier.weight(1f), onClick = { step += 1 })
            } else {
                ProgramPill(
                    label = if (busy) {
                        if (planMode) "Saving…" else "Starting…"
                    } else if (planMode) {
                        "Plan it"
                    } else if (editMode) {
                        "Save changes"
                    } else if (nextMaxes != null && !fromVersion) {
                        "Start next cycle"
                    } else {
                        "Start program"
                    },
                    filled = true,
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onStart(
                            StartProgramRequest(
                                key = program.key,
                                days = sentDays,
                                picks = sentPicks(),
                                tops = emptyMap(),
                                // A new program (0.635): what the Weights step showed;
                                // with no preview the server works them out the same way.
                                maxes = if (newStart) {
                                    preview?.let { startMaxes(it) } ?: maxOver.toMap()
                                } else {
                                    mains.mapNotNull { (id, _) -> tmOf(id)?.let { id to it } }.toMap() +
                                        supps.mapNotNull { (id, _, of) -> suppFor(id, of).toDoubleOrNull()?.takeIf { it > 0 }?.let { id to it } }.toMap()
                                },
                                schemes = schemes.toMap(),
                                added = added.filter { it.poolExerciseId.isNotBlank() && it.day !in skip }.map {
                                    AddedLiftRequest(day = it.day, poolExerciseId = it.poolExerciseId, scheme = it.scheme.ifBlank { null })
                                },
                                warmup = warmup != "none",
                                warmupRoutine = warmup.takeIf { it != "none" },
                                warmupMatchDays = if (warmup != "none" && warmup != "match") matchDays.filter { d -> warmDays.any { it.first == d } } else null,
                                cardioDays = payload.cardioDays,
                                conditioningDays = payload.conditioningDays,
                                other = payload.other,
                                finishers = if (alongside) null else liveDays.toSet().associate { d -> d.toString() to (finishers[d] ?: "none") },
                                startWeights = if (newStart) (preview?.let { startWeightsOf(it) }.orEmpty() + startOver) else null,
                            ),
                        )
                    },
                )
            }
        }
    }
}

/** ⓘ beside a chosen movement: its how-to and "Watch how" (v0.434). */
@Composable
private fun PickedInfo(name: String, about: String?) {
    var open by remember { mutableStateOf(false) }
    MovementInfoButton(name = name, onClick = { open = true })
    if (open) MovementInfoDialog(name = name, about = about, onDismiss = { open = false })
}

/**
 * Next cycle's companion lifts (0.644.0, server 0.879): each companion slot
 * with the same choices as the setup, main lifts shown but fixed. Saved as
 * the plan to continue; they go into the plan when this cycle ends.
 */
@Composable
private fun NextLiftsDialog(
    info: ProgramInfoDto,
    choice: ProgramChoiceDto,
    setup: com.kairos.app.data.remote.dto.CurrentSetupDto,
    busy: Boolean,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onSave: (com.kairos.app.data.remote.dto.NextLiftsDto?) -> Unit,
) {
    val had = if (info.next?.kind == "continue") info.next?.lifts else null
    val picks = remember { mutableStateMapOf<String, String>().apply { putAll(had?.picks ?: emptyMap()) } }
    val schemes = remember { mutableStateMapOf<String, String>().apply { putAll(had?.schemes ?: emptyMap()) } }
    fun isChanged(k: String) = (picks[k] != null && picks[k] != setup.picks[k]) || schemes[k] != null
    val starts = info.endsOn?.let { planDayDate(planDayAfter(it)) } ?: ""
    // Its own page (0.663.2): a lift per row to change.
    com.kairos.app.ui.common.FullPage(
        card = true,
        onBack = onClose,
        title = "Lifts for cycle ${info.cycle + 1}",
        footer = {
            androidx.compose.material3.OutlinedButton(
                enabled = !busy,
                onClick = { onSave(null) },
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
            ) { Text("Keep as is") }
            androidx.compose.material3.Button(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                enabled = !busy, onClick = {
                val keys = (picks.keys + schemes.keys).filter { isChanged(it) }.toSet()
                val p = keys.associateWith { k -> picks[k] ?: setup.picks[k].orEmpty() }.filterValues { it.isNotBlank() }
                val sc = schemes.filterKeys { it in p.keys }
                onSave(if (p.isEmpty()) null else com.kairos.app.data.remote.dto.NextLiftsDto(picks = p, schemes = sc))
            }) { Text("Save for cycle ${info.cycle + 1}") }
        },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Main lifts and training maxes stay. Changes start $starts.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onBack) { Text("Back") }
            choice.days.indices
                .filter { it < setup.days.size }
                .sortedWith(compareBy<Int>({ setup.days[it] }, { it }))
                .forEach { i ->
                    val d = choice.days[i]
                    val companions = d.roles.filter { !it.main && setup.picks["$i:${it.key}"] != null }
                    if (companions.isEmpty()) return@forEach
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${d.name} · ${WEEKDAYS[setup.days[i]]}", style = MaterialTheme.typography.titleSmall)
                        d.roles.filter { it.main }.forEach { r ->
                            val id = setup.picks["$i:${r.key}"]
                            val n = r.options.firstOrNull { it.id == id }?.name
                            if (n != null) {
                                Text("Main: $n", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        companions.forEach { r ->
                            val k = "$i:${r.key}"
                            val now = setup.picks[k].orEmpty()
                            val value = picks[k] ?: now
                            CompanionRow(
                                label = if (isChanged(k)) "${r.label} \u00b7 changed" else r.label,
                                options = r.options.map { it.id to (if (it.add) "${it.name} \u00b7 new" else it.name) },
                                timedIds = r.options.filter { it.timed }.map { it.id }.toSet(),
                                abouts = r.options.associate { it.id to (it.name to it.about) },
                                value = value,
                                scheme = schemes[k] ?: setup.schemes[k] ?: r.scheme,
                                onPick = { id ->
                                    if (id.isBlank() || id == now) {
                                        picks.remove(k)
                                    } else {
                                        picks[k] = id
                                    }
                                },
                                onScheme = { s ->
                                    if (s == (setup.schemes[k] ?: r.scheme)) {
                                        schemes.remove(k)
                                    } else {
                                        schemes[k] = s
                                    }
                                },
                            )
                        }
                    }
                }
        }
    }
}

/** A companion lift: what kind it is, its movement, its sets (Time for a
 *  timed one), and remove. */
@Composable
private fun CompanionRow(
    label: String,
    options: List<Pair<String, String>>,
    timedIds: Set<String>,
    /** Each option's name and how-to, for the ⓘ beside the chosen one. */
    abouts: Map<String, Pair<String, String?>>,
    value: String,
    scheme: String,
    onPick: (String) -> Unit,
    onScheme: (String) -> Unit,
    /** Null (next cycle's lifts, 0.644.0): a slot can't be left out there. */
    onRemove: (() -> Unit)? = null,
) {
    val schemeOptions = if (COMPANION_SCHEMES.any { it.first == scheme }) COMPANION_SCHEMES else listOf(scheme to schemeText(scheme)) + COMPANION_SCHEMES
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.weight(1f)) {
                Dropdown(
                    label = "",
                    title = label,
                    selected = options.firstOrNull { it.first == value }?.second ?: "Choose",
                    options = options,
                    onSelect = onPick,
                )
            }
            abouts[value]?.let { (n, about) -> PickedInfo(name = n, about = about) }
            if (value in timedIds) {
                Text(
                    "Time",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            } else {
                Dropdown(
                    label = "",
                    title = "Sets",
                    selected = schemeText(scheme),
                    options = schemeOptions,
                    onSelect = onScheme,
                    compact = true,
                )
            }
            if (onRemove != null) {
                IconButton(onClick = onRemove) {
                    Icon(KairosIcons.Close, contentDescription = "Remove $label", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/**
 * My plans (saved for later, only yours) or the household's approved plans:
 * a list, and picking one shows what it holds with Replace / Add. My plans
 * also saves the current plan, and renames or deletes a saved one.
 */
@Composable
internal fun PlanLibrary(mine: Boolean, onUsed: () -> Unit) {
    val session = rememberContainer().sessionRepository
    val scope = rememberCoroutineScope()
    var rows by remember(mine) { mutableStateOf<List<Triple<String, String, String>>?>(null) }
    var error by remember(mine) { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var preview by remember { mutableStateOf<ImportPreviewDto?>(null) }
    var renaming by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var deleting by remember { mutableStateOf<Triple<String, String, String>?>(null) }

    fun load() {
        scope.launch {
            try {
                rows = if (mine) {
                    session.savedPlans().map { Triple(it.id, it.name, it.summary) }
                } else {
                    session.sharedPlans().filter { it.status == "APPROVED" }
                        .map { Triple(it.id, it.name, listOf(it.by, it.summary).filter { s -> s.isNotBlank() }.joinToString(" · ")) }
                }
                error = null
            } catch (e: ApiException) {
                error = e.error.message
            }
        }
    }
    LaunchedEffect(mine) { load() }

    fun act(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                block()
            } catch (e: ApiException) {
                error = e.error.message
            } finally {
                busy = false
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (mine) {
            // On a white card like every other section (v0.563).
            val boxShape = RoundedCornerShape(16.dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(boxShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, boxShape)
                    .padding(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    placeholder = { Text("Name this plan") },
                    singleLine = true,
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                    modifier = Modifier.weight(1f),
                )
                ProgramPill(
                    label = "Save",
                    filled = true,
                    enabled = !busy && name.trim().length >= 2,
                    onClick = { act { session.savePlan(name.trim()); name = ""; load() } },
                )
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        val list = rows
        when {
            list == null && error == null -> CircularProgressIndicator(Modifier.padding(8.dp))
            list != null && list.isEmpty() -> Text(
                if (mine) "No saved plans yet." else "No household plans yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            list != null -> list.forEach { p ->
                val shape = RoundedCornerShape(12.dp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                        .clickable {
                            picked = p
                            preview = null
                            act { preview = session.previewSharedPlan(p.first) }
                        }
                        .padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                ) {
                    Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                        Text(p.second, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (p.third.isNotBlank()) {
                            Text(
                                p.third,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (mine) {
                        IconButton(onClick = { renaming = p }) {
                            Icon(KairosIcons.Pencil, contentDescription = "Rename ${p.second}", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { deleting = p }) {
                            Icon(KairosIcons.Trash, contentDescription = "Delete ${p.second}", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    picked?.let { p ->
        val pv = preview
        AnimatedDialog(
            onDismissRequest = { picked = null },
            title = p.second,
            confirmButton = {
                if (pv != null && pv.entries > 0) {
                    TextButton(enabled = !busy, onClick = { act { session.useSharedPlan(p.first, "replace"); picked = null; onUsed() } }) {
                        Text("Replace my plan")
                    }
                }
            },
            dismissButton = {
                if (pv != null) {
                    TextButton(enabled = !busy, onClick = { act { session.useSharedPlan(p.first, "add"); picked = null; onUsed() } }) {
                        Text(if (pv.entries > 0) "Add to my plan" else "Add the workouts")
                    }
                }
            },
        ) {
            if (pv == null) {
                CircularProgressIndicator(Modifier.padding(8.dp))
            } else {
                Text(pv.summary.ifBlank { "No plan, workouts only." }, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }

    renaming?.let { p ->
        var newName by remember(p.first) { mutableStateOf(p.second) }
        AnimatedDialog(
            onDismissRequest = { renaming = null },
            title = "Rename",
            confirmButton = {
                TextButton(
                    enabled = !busy && newName.trim().length >= 2,
                    onClick = { act { session.renameSavedPlan(p.first, newName.trim()); renaming = null; load() } },
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Cancel") } },
        ) {
            OutlinedTextField(value = newName, onValueChange = { newName = it.take(60) }, singleLine = true)
        }
    }

    deleting?.let { p ->
        AnimatedDialog(
            onDismissRequest = { deleting = null },
            title = "Delete ${p.second}?",
            confirmButton = {
                TextButton(enabled = !busy, onClick = { act { session.deleteSavedPlan(p.first); deleting = null; load() } }) {
                    Text("Delete")
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        ) {}
    }
}

/** "2026-11-01" → "Nov 1". */
private fun shortDate(iso: String): String {
    val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    val parts = iso.split("-").mapNotNull { it.toIntOrNull() }
    if (parts.size != 3 || parts[1] !in 1..12) return iso
    return "${months[parts[1] - 1]} ${parts[2]}"
}


/** The Max test week's results (0.638, server 0.869; the web's MaxTestResults):
 *  each tested lift's best single and the training max it would make; per
 *  lift, use it (90% of it) or keep the training max carried in. Then a new
 *  program, which starts from these. */
@Composable
private fun MaxTestCard(test: com.kairos.app.data.remote.dto.MaxTestDto, busy: Boolean, onSave: (Map<String, Boolean>) -> Unit) {
    val use = remember(test) {
        mutableStateMapOf<String, Boolean>().apply {
            test.results.forEach { r -> put(r.poolExerciseId, r.best != null) }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        test.results.forEachIndexed { i, r ->
            if (i > 0) HorizontalDivider()
            val best = r.best
            val tm = r.tm
            val on = use[r.poolExerciseId] == true
            val tmText = tm?.let { MovementSetsViewModel.fmt(it) } ?: "none"
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(r.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (best == null) {
                            "Not tested" + (tm?.let { " · training max ${MovementSetsViewModel.fmt(it)}" } ?: "")
                        } else {
                            "Best ${MovementSetsViewModel.fmt(best)} · training max $tmText \u2192 " +
                                (if (on) r.newTm?.let { MovementSetsViewModel.fmt(it) } ?: tmText else tmText)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (best != null) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (on) Color(0xFF059669) else MaterialTheme.colorScheme.surface)
                            .border(1.dp, if (on) Color(0xFF059669) else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50))
                            .clickable { use[r.poolExerciseId] = !on }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            if (on) "Use it" else "Keep",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (on) Color.White else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
        ProgramPill(
            label = "Save, then pick your next program",
            filled = true,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
            onClick = { onSave(use.toMap()) },
        )
    }
}
