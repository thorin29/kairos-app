package com.kairos.app.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kairos.app.data.remote.dto.SplitsSetupDto
import com.kairos.app.ui.common.rememberContainer
import com.kairos.app.ui.nav.KairosIcons
import kotlinx.coroutines.launch

/*
 * Part setups on Your plan (0.611): Goalie splits, General stretching (0.612)
 * and, from 0.613, every part (server 0.845), set up like the web's. What
 * it is, then where it fits: Kairos reads the week (lifting days, rest days,
 * hockey) and proposes a role per day with the reason; any day can be changed
 * before saving.
 */

private val SplitsPurple = Color(0xFF7C3AED)
private val StretchLilac = Color(0xFFA78BFA)
private val SplitsGrey = Color(0xFF64748B)
private val DAY_FULL = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")

/** One part's setup: its roles, labels and minutes, and how it's saved. */
private data class PartSpec(
    val title: String,
    val intro: String,
    val about: List<String>,
    val roles: List<String>,
    val label: Map<String, String>,
    val minutes: Map<String, Int>,
    val summary: (List<String>) -> String,
    /** Cardio (0.615): offers a program to follow on its first step. */
    val plans: Boolean = false,
)

/** Cardio programs (server 0.847): key, name, what it is. */
private val CARDIO_PLANS = listOf(
    Triple("any", "Any cardio", "A row, run, ruck, bike or walk counts. No set sessions."),
    Triple("c25k", "Couch to 5K", "The NHS plan: 9 weeks, 3 runs a week, from 1-minute runs to 30 minutes running. Every run starts and ends with a 5-minute walk."),
    Triple(
        "base",
        "Aerobic base",
        "8 weeks, 3 days, any cardio. Two easy days (you can talk) and, from week 3, one day of 4 × 4 minutes hard with 3 minutes easy between, after 10 easy minutes.",
    ),
)

private val SPLITS_SPEC = PartSpec(
    title = "Goalie splits",
    intro = "Middle and front splits, with the stretches and strength that support them and your butterfly.",
    about = listOf(
        "Long sessions (30 min), twice a week: contract-relax at your deepest point, then Cossack squats, Copenhagen work, horse stance and active hip rotation.",
        "Split holds (8–10 min) on most other days, after that day's workout: just the split positions held. Doing it most days moves the needle more than long sessions.",
        "Hockey on your calendar moves a long session: that day is split holds, and the long one goes to a free day that week.",
        "Holds and reps are ranges. Reach the top on every set, then go a little deeper or heavier, like lifting.",
        "Go to a strong stretch, not pain. A pinch at the front of the hip means back off; rotation is never forced.",
    ),
    roles = listOf("long", "short", "middle", "off"),
    label = mapOf("long" to "Long", "short" to "Split holds", "middle" to "Middle only", "off" to "Off"),
    minutes = mapOf("long" to 30, "short" to 10, "middle" to 8, "off" to 0),
    summary = { r ->
        "${r.count { it != "off" }} days of splits · ${r.count { it == "long" }} long · about ${r.sumOf { mapOf("long" to 30, "short" to 10, "middle" to 8).getOrDefault(it, 0) }} min a week"
    },
)

private fun stretchSpec(splits: Boolean) = PartSpec(
    title = "General stretching",
    intro = "Ten-minute routines that rotate through the body, after that day's workout. Each hold is timed and logged.",
    about = listOfNotNull(
        "Upper back and shoulders, calves and quads, hamstrings and low back, hips, hockey legs, full body and a desk reset.",
        "A few days a week is enough: about 10 minutes per area a week, and more in one session adds little.",
        if (splits) "On a Goalie splits day it leaves the hips alone, since splits already works them." else null,
        "Strong stretch, not pain. Breathe and let it settle.",
    ),
    roles = listOf("on", "off"),
    label = mapOf("on" to "Stretch", "off" to "Off"),
    minutes = mapOf("on" to 10, "off" to 0),
    summary = { r -> "${r.count { it == "on" }} days · about ${r.count { it == "on" } * 10} min a week" },
)

/** The other parts' setups (server 0.845), "on" / "off" per day. */
private fun onOffSpec(kind: String, label: String, intro: String, about: List<String>, minutes: Int) = PartSpec(
    title = label,
    intro = intro,
    about = about + "Nothing else in your plan changes.",
    roles = listOf("on", "off"),
    label = mapOf("on" to label, "off" to "Off"),
    minutes = mapOf("on" to minutes, "off" to 0),
    summary = { r -> "${r.count { it == "on" }} day${if (r.count { it == "on" } == 1) "" else "s"} · about ${r.count { it == "on" } * minutes} min a week" },
)

private fun specFor(kind: String, splits: Boolean): PartSpec = when (kind) {
    "splits" -> SPLITS_SPEC
    "stretch" -> stretchSpec(splits = splits)
    "core" -> onOffSpec(
        kind = kind,
        label = "Core",
        intro = "Core workouts that rotate week to week: bracing, anti-rotation, side planks, carries and leg raises.",
        about = listOf("Twice a week, spread out, after that day's workout. The first core day of the month starts with a plank test."),
        minutes = 15,
    )
    "arms" -> onOffSpec(
        kind = kind,
        label = "Arms",
        intro = "Arm workouts that rotate week to week: curls, presses and extensions.",
        about = listOf("Once a week, on a day without pressing or pulling, so your arms are fresh."),
        minutes = 20,
    )
    "iso" -> onOffSpec(
        kind = kind,
        label = "Isometric",
        intro = "Holds that rotate week to week: wall sits, split squat holds, push-up holds and hangs.",
        about = listOf("Once a week, away from leg days. The first one of the month starts with three max holds."),
        minutes = 15,
    )
    "cardio" -> onOffSpec(
        kind = kind,
        label = "Cardio",
        intro = "A cardio day: a row, run, ruck, bike or walk all count.",
        about = listOf("Twice a week, not on a leg day or the day before one, and not on hockey days: hockey is cardio too."),
        minutes = 30,
    ).copy(plans = true)
    else -> onOffSpec(
        kind = kind,
        label = "Conditioning",
        intro = "A HIIT or CrossFit-style workout, picked on the day or ahead.",
        about = listOf("Once a week, away from leg days and the day before hockey."),
        minutes = 20,
    )
}

private val PART_COLORS = mapOf(
    "program" to Color(0xFF1D4ED8),
    "core" to Color(0xFFEA580C),
    "arms" to Color(0xFFDB2777),
    "iso" to Color(0xFF0891B2),
    "endurance" to Color(0xFF0D9488),
    "carry" to Color(0xFF92400E),
    "cardio" to Color(0xFF16A34A),
    "conditioning" to Color(0xFFDC2626),
    "splits" to SplitsPurple,
    "stretch" to StretchLilac,
    "mobility" to Color(0xFF9AA3AD),
    "stretching" to Color(0xFFC4B5FD),
)
private fun partColor(key: String) = PART_COLORS[if (key.startsWith("program:")) "program" else key] ?: SplitsGrey
private val EDITABLE = setOf("core", "arms", "iso", "cardio", "conditioning", "splits", "stretch")

/*
 * Your plan's parts (0.613, server 0.845): what the plan is made of, each
 * with its days. Change opens a part's "where it fits" and nothing else in
 * the plan moves; "+ Add a part" offers the ones not in the plan.
 */
@Composable
internal fun PlanPartsCard(refreshKey: Int, onChanged: () -> Unit, openKey: Int = 0, openStretchKey: Int = 0) {
    val container = rememberContainer()
    val scope = rememberCoroutineScope()
    var parts by remember { mutableStateOf<com.kairos.app.data.remote.dto.PlanPartsDto?>(null) }
    var adding by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf<Pair<String, SplitsSetupDto>?>(null) }
    var reloadKey by remember { mutableStateOf(0) }
    LaunchedEffect(refreshKey, reloadKey) {
        parts = runCatching { container.sessionRepository.planParts() }.getOrNull() ?: parts
    }
    fun openPart(kind: String) {
        adding = false
        scope.launch {
            runCatching { container.sessionRepository.partSetup(kind = kind) }.onSuccess { open = kind to it }
        }
    }
    LaunchedEffect(openKey) { if (openKey > 0) openPart(kind = "splits") }
    LaunchedEffect(openStretchKey) { if (openStretchKey > 0) openPart(kind = "stretch") }
    val p = parts
    // On a card (0.682.0), like the rest of Your plan.
    androidx.compose.material3.OutlinedCard(Modifier.fillMaxWidth()) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            "PARTS",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (p != null && p.parts.isEmpty()) {
            Text("Nothing in your plan yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        p?.parts?.forEach { part ->
            PartRow(
                color = partColor(key = part.key),
                name = part.label,
                line = part.line,
                action = if (part.editable && part.key in EDITABLE) "Change" else null,
                onAction = { openPart(kind = part.key) },
            )
        }
        if (p != null && p.addable.isNotEmpty()) {
            com.kairos.app.ui.common.AccentOutlinedButton(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) {
                Text("+ Add a part")
            }
        }
    }
    }
    if (adding && p != null) {
        com.kairos.app.ui.common.AnimatedDialog(onDismissRequest = { adding = false }, title = "Add a part", confirmButton = { TextButton(onClick = { adding = false }) { Text("Close") } }) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    p.addable.forEach { a ->
                        Box(Modifier.fillMaxWidth().clickable { openPart(kind = a.key) }.padding(vertical = 6.dp)) {
                            PartRow(color = partColor(key = a.key), name = a.label, line = a.line, action = null, onAction = {})
                        }
                    }
                }
        }
    }
    val o = open
    if (o != null) {
        PartSetupDialog(
            spec = specFor(kind = o.first, splits = p?.parts?.any { it.key == "splits" } == true),
            setup = o.second,
            onDismiss = { open = null },
            onSave = { roles, plan -> container.sessionRepository.savePart(kind = o.first, roles = roles, plan = plan) },
            onPlan = { plan -> container.sessionRepository.partSetup(kind = o.first, plan = plan) },
            onSaved = {
                open = null
                reloadKey++
                onChanged()
            },
        )
    }
}

@Composable
private fun PartRow(color: Color, name: String, line: String, action: String?, onAction: () -> Unit) {
    // A row to tap (0.682.0), not a Change link beside it.
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .then(if (action != null) Modifier.clickable(onClickLabel = action) { onAction() } else Modifier)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(width = 6.dp, height = 36.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (action != null) {
            Icon(KairosIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PartSetupDialog(
    spec: PartSpec,
    setup: SplitsSetupDto,
    onDismiss: () -> Unit,
    onSave: suspend (List<String>, String?) -> Unit,
    onSaved: () -> Unit,
    /** Cardio (0.615): the proposal for a program picked on the first step. */
    onPlan: suspend (String) -> SplitsSetupDto = { setup },
) {
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(if (setup.active && !spec.plans) "fit" else "about") }
    var current by remember { mutableStateOf(setup) }
    var plan by remember { mutableStateOf(setup.cardioPlan ?: "any") }
    val roles = remember { mutableStateListOf<String>().apply { addAll(setup.days.sortedBy { it.dow }.map { it.role }) } }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    fun save(next: List<String>) {
        saving = true
        error = null
        scope.launch {
            runCatching { onSave(next, if (spec.plans) plan else null) }
                .onSuccess { onSaved() }
                .onFailure { error = it.message ?: "Couldn't save." }
            saving = false
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { if (step == "fit" && (!setup.active || spec.plans)) step = "about" else onDismiss() }) {
                        Icon(KairosIcons.ChevronLeft, contentDescription = "Back")
                    }
                    Text(
                        if (step == "about") spec.title else "Where it fits",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (step == "about") {
                        Text(spec.intro)
                        spec.about.forEach { line ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("•", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (spec.plans) {
                            Text("Follow a program?", fontWeight = FontWeight.SemiBold)
                            CARDIO_PLANS.forEach { (key, name, about) ->
                                val on = plan == key
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (on) SplitsPurple.copy(alpha = 0.08f) else Color.Transparent)
                                        .border(2.dp, if (on) SplitsPurple else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                                        .clickable {
                                            plan = key
                                            if (!setup.active) {
                                                scope.launch {
                                                    runCatching { onPlan(key) }.onSuccess { s ->
                                                        current = s
                                                        roles.clear()
                                                        roles.addAll(s.days.sortedBy { it.dow }.map { it.role })
                                                    }
                                                }
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    Text(name, fontWeight = FontWeight.SemiBold, color = if (on) SplitsPurple else MaterialTheme.colorScheme.onSurface)
                                    Text(about, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (plan != "any") {
                                Text(
                                    "Each cardio day you log moves you to the next session; a missed day repeats it. The day's card names the session.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        if (!setup.active) {
                            Text(
                                "Kairos looked at ${current.lookedAt.replaceFirstChar { it.lowercase() }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        current.days.sortedBy { it.dow }.forEachIndexed { i, d ->
                            if (i > 0) HorizontalDivider()
                            Column(Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(DAY_FULL[d.dow], fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    Text(d.holds, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    spec.roles.forEach { r ->
                                        val sel = roles.getOrNull(i) == r
                                        val tint = if (r == "off") SplitsGrey else SplitsPurple
                                        val mins = spec.minutes[r] ?: 0
                                        Box(
                                            Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(if (sel) tint else Color.Transparent)
                                                .border(1.dp, if (sel) tint else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50))
                                                .clickable { if (i < roles.size) roles[i] = r }
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                        ) {
                                            Text(
                                                (spec.label[r] ?: r) + if (sel && mins > 0) " · $mins min" else "",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                }
                                if (d.why.isNotBlank() && roles.getOrNull(i) == d.role) {
                                    Text(d.why, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        Text(
                            spec.summary(roles.toList()),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (step == "about") {
                        Button(onClick = { step = "fit" }, modifier = Modifier.fillMaxWidth()) { Text("Next: where it fits") }
                    } else {
                        if (setup.active) {
                            OutlinedButton(onClick = { save(roles.map { "off" }) }, enabled = !saving) {
                                Text("Remove", color = MaterialTheme.colorScheme.error)
                            }
                        }
                        Box(Modifier.weight(1f))
                        Button(onClick = { save(roles.toList()) }, enabled = !saving && roles.any { it != "off" }) {
                            Text(if (saving) "Saving…" else if (setup.active) "Save" else "Start")
                        }
                    }
                }
            }
        }
    }
}
