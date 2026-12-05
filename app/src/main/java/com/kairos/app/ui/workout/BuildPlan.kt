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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kairos.app.data.remote.dto.BuildPlanDto
import com.kairos.app.data.remote.dto.PlanBuildRequest
import com.kairos.app.data.remote.dto.BuildSetupDto
import com.kairos.app.ui.common.rememberContainer

/*
 * Build my plan (0.614, server 0.846): goals, your week, what goes in, where
 * it fits. The proposal comes from the server; nothing is written here.
 * `onDone` gets the request and the plan: the program's setup (lifts and
 * maxes) comes next when there is one, then the parts are written.
 */

private val BuildPurple = Color(0xFF7C3AED)
private val GOALS = listOf(
    Triple("strength", "Get stronger", "Heavier lifts"),
    Triple("muscle", "Build muscle", "Size and shape"),
    Triple("endurance", "Endurance", "Run, row, ruck longer"),
    Triple("flexibility", "Flexibility", "Stretch deeper, splits"),
    Triple("hockey", "Hockey", "Skate, shoot, stay healthy"),
    Triple("healthy", "Stay healthy", "Move well, keep it simple"),
)
private val LETTER = listOf("S", "M", "T", "W", "T", "F", "S")
private val SHORT = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
private val ITEM_COLORS = mapOf(
    "program" to Color(0xFF1D4ED8),
    "core" to Color(0xFFEA580C),
    "arms" to Color(0xFFDB2777),
    "iso" to Color(0xFF0891B2),
    "cardio" to Color(0xFF16A34A),
    "conditioning" to Color(0xFFDC2626),
    "splits" to Color(0xFF7C3AED),
    "stretch" to Color(0xFFA78BFA),
    "mobility" to Color(0xFF9AA3AD),
    "sport" to Color(0xFF16A34A),
)
private fun itemColor(kind: String) = ITEM_COLORS[kind] ?: Color(0xFF64748B)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BuildPlanContent(
    busy: Boolean,
    onDone: (PlanBuildRequest, BuildPlanDto) -> Unit,
    /** 0.619: start from the plan as it is (its days, program and parts). */
    rebuild: Boolean = false,
) {
    val container = rememberContainer()
    var step by remember { mutableStateOf(0) }
    val goals = remember { mutableStateListOf<String>() }
    var goalie by remember { mutableStateOf(false) }
    val days = remember { mutableStateListOf(1, 2, 3, 4, 5) }
    var minutes by remember { mutableStateOf(45) }
    var calendar by remember { mutableStateOf<BuildSetupDto?>(null) }
    val sportDays = remember { mutableStateListOf<Int>() }
    val counts = remember { mutableStateMapOf<String, Int>() }
    var program by remember { mutableStateOf<String?>(null) }
    var plan by remember { mutableStateOf<BuildPlanDto?>(null) }
    var loading by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val s = runCatching { container.sessionRepository.buildSetup() }.getOrNull() ?: BuildSetupDto(sports = List(7) { 0 })
        calendar = s
        // Rebuilding: start from the plan as it is.
        val cur = if (rebuild) s.current else null
        if (cur != null) {
            days.clear()
            days.addAll((cur.days + (cur.program?.days ?: emptyList())).distinct().sorted())
            counts.clear()
            counts.putAll(cur.counts)
            program = cur.program?.key ?: "none"
            goalie = cur.goalie
        }
    }
    val cur = if (rebuild) calendar?.current else null
    val curProgram = cur?.program
    fun request(): PlanBuildRequest {
        val cal = calendar
        val sports = if (cal?.sportLine != null) cal.sports else (0..6).map { if (it in sportDays) 1 else 0 }
        return PlanBuildRequest(
            goals = goals.toList(),
            goalie = goalie,
            days = days.sorted(),
            minutes = minutes,
            sports = sports,
            counts = counts.toMap(),
            program = program,
            programDays = curProgram?.takeIf { it.key == program }?.days,
        )
    }
    val countsKey = counts.toMap().toString()
    LaunchedEffect(step, countsKey, program) {
        if (step >= 2) {
            loading = true
            plan = runCatching { container.sessionRepository.proposeBuild(body = request()) }.getOrNull() ?: plan
            loading = false
        }
    }
    fun count(kind: String) = counts[kind] ?: plan?.parts?.firstOrNull { it.kind == kind }?.count ?: 0
    fun setCount(kind: String, n: Int) {
        counts[kind] = n.coerceIn(0, if (kind == "splits") 6 else 7)
    }

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Step ${step + 1} of 4 · ${listOf("Goals", "Your week", "What goes in", "Where it fits")[step]}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            when (step) {
                0 -> {
                    if (rebuild) {
                        Text(
                            "Starts from your plan as it is: its days, program and parts. Your plan now is saved under Saved plans first.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text("What do you want from training? Pick up to 3.")
                    GOALS.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { (key, label, sub) ->
                                val on = key in goals
                                Column(
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (on) BuildPurple.copy(alpha = 0.08f) else Color.Transparent)
                                        .border(2.dp, if (on) BuildPurple else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                                        .clickable {
                                            if (on) goals.remove(key) else if (goals.size < 3) goals.add(key)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    Text(label, fontWeight = FontWeight.SemiBold, color = if (on) BuildPurple else MaterialTheme.colorScheme.onSurface)
                                    Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    if ("hockey" in goals) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Do you play goal?", style = MaterialTheme.typography.bodyMedium)
                            BuildChip(label = "Yes", on = goalie, onClick = { goalie = true })
                            BuildChip(label = "No", on = !goalie, onClick = { goalie = false })
                        }
                    }
                }
                1 -> {
                    BuildSection(label = "Days you can train") {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            (0..6).forEach { d ->
                                val on = d in days
                                Box(
                                    Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(if (on) BuildPurple else Color.Transparent)
                                        .border(1.5.dp, if (on) BuildPurple else MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                        .clickable { if (on) days.remove(d) else days.add(d) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(LETTER[d], fontWeight = FontWeight.Bold, color = if (on) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        val off = (0..6).filter { it !in days }
                        Text(
                            "${days.size} days" + if (off.isNotEmpty()) " · ${off.joinToString(", ") { SHORT[it] }} off" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    BuildSection(label = "Time per day") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(20, 30, 45, 60).forEach { m ->
                                BuildChip(label = if (m == 60) "60 min+" else "$m min", on = minutes == m, onClick = { minutes = m })
                            }
                        }
                    }
                    BuildSection(label = "Hockey and other sports") {
                        val line = calendar?.sportLine
                        if (line != null) {
                            Text("$line, from your calendar.", style = MaterialTheme.typography.bodyMedium)
                            Text("Change it in the calendar, not here.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            Text(
                                "Nothing on your calendar. Play a sport? Pick the usual days (optional).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                (0..6).forEach { d ->
                                    BuildChip(label = SHORT[d], on = d in sportDays, onClick = { if (d in sportDays) sportDays.remove(d) else sportDays.add(d) })
                                }
                            }
                        }
                    }
                }
                2 -> plan?.let { p ->
                    BuildSection(label = "Kairos suggests") {
                        var choosing by remember { mutableStateOf(false) }
                        BuildRow(
                            color = itemColor(kind = "program"),
                            name = p.program?.name ?: "No lifting program",
                            sub = p.program?.why ?: "Strength work twice a week is the minimum for everyone",
                        ) {
                            TextButton(onClick = { choosing = !choosing }) { Text("Change") }
                        }
                        if (choosing) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                p.programChoices.forEach { c ->
                                    BuildChip(label = "${c.name} · ${c.days}", on = p.program?.key == c.key, onClick = {
                                        program = c.key
                                        choosing = false
                                    })
                                }
                                BuildChip(label = "No program", on = p.program == null, onClick = {
                                    program = "none"
                                    choosing = false
                                })
                            }
                        }
                        p.parts.forEach { part ->
                            BuildRow(color = itemColor(kind = part.kind), name = part.label, sub = part.why) {
                                if (part.kind == "splits") {
                                    TextButton(onClick = { setCount(kind = "splits", n = 0) }) { Text("Leave out") }
                                } else {
                                    Stepper(n = count(kind = part.kind), onChange = { setCount(kind = part.kind, n = it) })
                                }
                            }
                        }
                    }
                    BuildSection(label = "Left out, and why") {
                        p.leftOut.forEach { l ->
                            BuildRow(color = itemColor(kind = l.kind), name = l.label, sub = l.why) {
                                if (l.kind != "mobility") {
                                    TextButton(onClick = { setCount(kind = l.kind, n = if (l.kind == "splits") 6 else 1) }) { Text("Add") }
                                }
                            }
                        }
                    }
                    if (loading) Text("Updating…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> plan?.let { p ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        MONDAY_FIRST.forEachIndexed { i, dow ->
                            val d = p.week.firstOrNull { it.dow == dow } ?: return@forEachIndexed
                            if (i > 0) HorizontalDivider()
                            Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(SHORT[dow], fontWeight = FontWeight.SemiBold, modifier = Modifier.width(36.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (d.rest) {
                                            Pill(color = Color(0xFF64748B), label = "Rest")
                                        } else {
                                            d.items.forEach { Pill(color = itemColor(kind = it.kind), label = it.label) }
                                        }
                                    }
                                    Text(d.why, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    val bits = listOfNotNull(p.program?.let { "${it.name} ${it.days.size}" }) + p.parts.map { "${it.label} ${it.count}" }
                    Text(
                        bits.joinToString(" · ") + " · ${p.restDays.size} day${if (p.restDays.size == 1) "" else "s"} off",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    p.program?.takeIf { it.key != curProgram?.key }?.let {
                        Text(
                            "Next you pick ${it.name}'s lifts and starting weights; then everything goes in your plan.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (rebuild) {
                        Text(
                            (if (curProgram != null && p.program?.key == curProgram.key) "${curProgram.name} carries on as it is. " else "") +
                                "Everything else in your plan is replaced by this week; warm-ups stay.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (step > 0) ProgramPill(label = "Back", onClick = { step -= 1 })
            val p = plan
            val ok = when (step) {
                0 -> goals.isNotEmpty()
                1 -> days.size >= 2
                else -> p != null && !loading
            }
            ProgramPill(
                label = when {
                    step < 3 -> "Next"
                    p?.program != null && p.program.key != curProgram?.key -> "Next: set up ${p.program.name}"
                    rebuild -> "Rebuild my plan"
                    else -> "Start"
                },
                filled = true,
                enabled = ok && !busy,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (step < 3) step += 1 else if (p != null) onDone(request(), p)
                },
            )
        }
    }
}

@Composable
private fun BuildChip(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (on) BuildPurple else Color.Transparent)
            .border(1.dp, if (on) BuildPurple else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun BuildSection(label: String, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

@Composable
private fun BuildRow(color: Color, name: String, sub: String, trailing: @Composable () -> Unit = {}) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 6.dp, height = 36.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Column(Modifier.weight(1f)) {
            Text(name, fontWeight = FontWeight.SemiBold)
            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }
}

@Composable
private fun Stepper(n: Int, onChange: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        StepButton(label = "−", onClick = { onChange(n - 1) })
        Text("$n", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(14.dp))
        StepButton(label = "+", onClick = { onChange(n + 1) })
    }
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(28.dp)
            .clip(CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Pill(color: Color, label: String) {
    Box(Modifier.clip(RoundedCornerShape(5.dp)).background(color).padding(horizontal = 6.dp, vertical = 2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White)
    }
}
