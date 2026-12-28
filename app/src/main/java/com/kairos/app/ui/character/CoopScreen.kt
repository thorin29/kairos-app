package com.kairos.app.ui.character
import com.kairos.app.ui.nav.KairosIcons

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kairos.app.data.remote.dto.CoopChildDto
import com.kairos.app.data.remote.dto.CoopDto
import com.kairos.app.data.remote.dto.CoopProposalDto
import com.kairos.app.data.remote.dto.CoopGoalDto
import com.kairos.app.data.remote.dto.CoopHistoryDto
import com.kairos.app.data.remote.dto.CoopTieDto
import com.kairos.app.ui.common.AnimatedDialog
import com.kairos.app.ui.common.QuickDatePickerDialog
import com.kairos.app.ui.common.TimeFmt
import com.kairos.app.ui.common.rememberContainer
import com.kairos.app.ui.common.SentenceCaps


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoopScreen(onBack: () -> Unit) {
    val container = rememberContainer()
    val vm: CoopViewModel = viewModel(
        factory = viewModelFactory { initializer { CoopViewModel(container.sessionRepository, container.payloadCache) } },
    )
    val ui by vm.ui.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Family goal") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(KairosIcons.ArrowBack, "Back") } },
            )
        },
    ) { inner ->
        Box(Modifier.padding(inner).fillMaxSize()) {
            val data = ui.data
            when {
                ui.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                data == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(ui.error ?: "Couldn't load the family goal.")
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { vm.load() }) { Text("Retry") }
                    }
                }
                else -> CoopContent(data, ui, vm)
            }
        }
    }
}

@Composable
private fun CoopContent(data: CoopDto, ui: CoopUiState, vm: CoopViewModel) {
    var planning by remember { mutableStateOf<CoopGoalDto?>(null) }
    val winner = data.winner
    val others = data.proposals.filter { it.id != winner?.id }.sortedByDescending { it.votes }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ui.message?.let { msg ->
            Text(msg, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.fillMaxWidth())
        }

        // A tie waits on a parent, so it comes first (v0.605).
        data.tie?.let { t -> TieCard(t, data.isAdmin, ui.busy, onPick = { vm.select(it) }) }

        // Earned and not done yet.
        if (data.todo.isNotEmpty()) {
            SectionLabel("Still to do")
            data.todo.forEach { g ->
                TodoCard(g, data.isAdmin, ui.busy, onPlan = { planning = g }, onDone = { vm.grant(g.id) }, onRename = { t -> vm.rename(g.id, t) })
            }
        }

        // This month
        SectionLabel(data.seasonLabel)
        OutlinedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    winner?.title ?: "Family goal",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    when {
                        winner != null && winner.status == "GRANTED" -> "Done" + (winner.doneLabel?.let { " $it" } ?: "")
                        winner != null -> "Winner \u00b7 ${winner.votes} vote${if (winner.votes == 1) "" else "s"}"
                        data.votingOpen -> "Voting ends ${data.closeLabel}. Most votes wins."
                        data.tie != null -> "Tie \u2014 a parent picks the winner."
                        else -> "Voting closed ${data.closeLabel}."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "${data.childrenMeeting} of ${data.childrenTotal} finished their month",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Bar(data.familyPct.toFloat() / 100f, if (data.gateMet) Color(0xFF10B981) else GOLD, Modifier.fillMaxWidth())
                data.children.forEach { c -> ChildRow(c, data.target) }
                if (winner?.status == "SELECTED" && !data.gateMet) {
                    Text("Earned when every kid finishes their month.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Ideas
        Text(
            if (data.votingOpen) "Ideas" else "This month\u2019s ideas",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        if (others.isEmpty()) {
            Text(
                if (data.votingOpen) "No ideas yet \u2014 add one below." else "No other ideas.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        others.forEach { p -> ProposalCard(p, data, ui.busy, vm) }
        if (data.votingOpen) ProposeForm(ui.busy) { title, detail -> vm.propose(title, detail) }

        if (data.history.isNotEmpty()) {
            SectionLabel("Past rewards")
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column {
                    data.history.forEachIndexed { i, h ->
                        if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
                        HistoryRow(h)
                    }
                }
            }
        }
    }

    planning?.let { g ->
        PlanDialog(
            goal = g,
            onSave = { date, time, cal -> vm.plan(g.id, date, time, cal); planning = null },
            onDismiss = { planning = null },
        )
    }
}

private val GOLD = Color(0xFFCA8A04)

@Composable
private fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** A month whose top was a tie: parents pick; everyone sees who's tied. */
@Composable
private fun TieCard(t: CoopTieDto, isAdmin: Boolean, busy: Boolean, onPick: (String) -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth().border(1.5.dp, GOLD.copy(alpha = 0.45f), RoundedCornerShape(12.dp))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${t.seasonLabel} \u00b7 it\u2019s a tie", style = MaterialTheme.typography.labelMedium, color = Color(0xFFA16207))
            Text(
                if (isAdmin) "Pick the winner." else "A parent picks the winner.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            t.candidates.forEach { c ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(c.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("${c.votes} vote${if (c.votes == 1) "" else "s"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (isAdmin) {
                        Button(
                            onClick = { onPick(c.id) },
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(containerColor = GOLD),
                        ) { Text("Pick") }
                    }
                }
            }
        }
    }
}

/** An earned reward not done yet: plan it, then mark it done. */
/** A reward's name with a pencil for parents (0.627): fix it before or after
 *  it's picked; its calendar event is renamed too. */
@Composable
private fun RewardTitle(title: String, canEdit: Boolean, busy: Boolean, onRename: (String) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f, fill = false))
        if (canEdit) {
            androidx.compose.material3.IconButton(onClick = { editing = true }, enabled = !busy, modifier = Modifier.size(32.dp)) {
                Icon(KairosIcons.Pencil, contentDescription = "Edit name", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            }
        }
    }
    if (editing) {
        var draft by remember(title) { mutableStateOf(title) }
        // The app's own pop-up (0.664.1), not Material's stock one.
        com.kairos.app.ui.common.AnimatedDialog(
            onDismissRequest = { editing = false },
            title = "Reward name",
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        onRename(draft.trim())
                        editing = false
                    },
                    enabled = draft.isNotBlank(),
                ) { Text("Save") }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { editing = false }) { Text("Cancel") } },
        ) {
            androidx.compose.material3.OutlinedTextField(
                value = draft,
                onValueChange = { draft = it.take(80) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun TodoCard(g: CoopGoalDto, isAdmin: Boolean, busy: Boolean, onPlan: () -> Unit, onDone: () -> Unit, onRename: (String) -> Unit = {}) {
    OutlinedCard(Modifier.fillMaxWidth().border(1.5.dp, GOLD.copy(alpha = 0.45f), RoundedCornerShape(12.dp))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(KairosIcons.Trophy, contentDescription = null, tint = GOLD, modifier = Modifier.size(20.dp))
                Column(Modifier.weight(1f)) {
                    RewardTitle(title = g.title, canEdit = isAdmin, busy = busy, onRename = onRename)
                    Text("Earned \u00b7 ${g.seasonLabel}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            g.plannedLabel?.let { label ->
                Text(
                    "Planned $label" + if (g.onCalendar) " (on the calendar)" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
            }
            if (isAdmin) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onPlan, enabled = !busy) {
                        Text(if (g.plannedLabel != null) "Change plan" else "Plan it")
                    }
                    Button(
                        onClick = onDone,
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                    ) {
                        Icon(KairosIcons.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("We did it")
                    }
                }
            }
        }
    }
}

/** Plan it: a day, an optional time, and whether it goes on the family calendar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlanDialog(goal: CoopGoalDto, onSave: (String, String?, Boolean) -> Unit, onDismiss: () -> Unit) {
    val today = remember { java.time.LocalDate.now() }
    var date by remember { mutableStateOf(goal.plannedDate ?: "") }
    var timeMin by remember {
        mutableStateOf(goal.plannedTime?.split(":")?.let { (h, m) -> h.toInt() * 60 + m.toInt() })
    }
    var cal by remember { mutableStateOf(if (goal.plannedDate != null) goal.onCalendar else true) }
    var pickingDay by remember { mutableStateOf(false) }
    var pickingTime by remember { mutableStateOf(false) }

    AnimatedDialog(
        onDismissRequest = onDismiss,
        title = "Plan it",
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            TextButton(
                onClick = { onSave(date, timeMin?.let { "%02d:%02d".format(it / 60, it % 60) }, cal) },
                enabled = date.isNotEmpty(),
            ) { Text("Save") }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(goal.title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            PickRow(
                label = "Day",
                value = runCatching { java.time.LocalDate.parse(date) }.getOrNull()
                    ?.format(java.time.format.DateTimeFormatter.ofPattern("EEE, MMM d", java.util.Locale.US)) ?: "Pick",
                onClick = { pickingDay = true },
            )
            PickRow(
                label = "Time",
                value = timeMin?.let { TimeFmt.clock(it) } ?: "Optional",
                onClick = { pickingTime = true },
            )
            if (timeMin != null) {
                TextButton(onClick = { timeMin = null }) { Text("No time (all day)") }
            }
            Row(
                Modifier.fillMaxWidth().clickable { cal = !cal },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.material3.Checkbox(checked = cal, onCheckedChange = { cal = it })
                Text("Add to family calendar", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }

    if (pickingDay) {
        QuickDatePickerDialog(
            initial = runCatching { java.time.LocalDate.parse(date) }.getOrNull(),
            minDate = today.minusDays(30),
            maxDate = today.plusDays(365),
            title = "Day",
            onPick = {
                date = it.toString()
                pickingDay = false
            },
            onDismiss = { pickingDay = false },
        )
    }
    if (pickingTime) {
        val state = androidx.compose.material3.rememberTimePickerState(
            initialHour = (timeMin ?: 18 * 60) / 60,
            initialMinute = (timeMin ?: 0) % 60,
            is24Hour = TimeFmt.military,
        )
        androidx.compose.ui.window.Dialog(onDismissRequest = { pickingTime = false }) {
            androidx.compose.material3.Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    androidx.compose.material3.TimePicker(state = state)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { pickingTime = false }) { Text("Cancel") }
                        TextButton(onClick = { timeMin = state.hour * 60 + state.minute; pickingTime = false }) { Text("OK") }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, fontWeight = FontWeight.Medium)
    }
}

/** One past month: who won, by how much, and how it ended. */
@Composable
private fun HistoryRow(h: CoopHistoryDto) {
    val w = h.winner
    val (pill, color) = when (h.outcome) {
        "DONE" -> ("Done" + (w?.doneLabel?.let { " $it" } ?: "")) to Color(0xFF10B981)
        "EARNED" -> "Earned" to Color(0xFFA16207)
        "MISSED" -> "Missed" to MaterialTheme.colorScheme.onSurfaceVariant
        "TIE" -> "Tie" to Color(0xFFA16207)
        else -> "No ideas" to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(h.seasonLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(w?.title ?: "\u2014", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (w != null) {
                Text(
                    "${w.votes} vote${if (w.votes == 1) "" else "s"}" +
                        (h.runnerUp?.let { " \u00b7 runner-up ${it.title} (${it.votes})" } ?: ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        StatusPill(pill, color)
    }
}

@Composable
private fun ChildRow(c: CoopChildDto, target: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(999.dp)).background(parseChildColor(c.color)))
        Text(c.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(
            if (c.meets) "\u2713" else "${c.credit?.let { fmtDays(it) } ?: c.cleanDays} / $target",
            style = MaterialTheme.typography.labelMedium,
            color = if (c.meets) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ProposalCard(p: CoopProposalDto, data: CoopDto, busy: Boolean, vm: CoopViewModel) {
    val granted = p.status == "GRANTED"
    val selected = p.status == "SELECTED"
    OutlinedCard(
        Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    RewardTitle(title = p.title, canEdit = data.isAdmin, busy = busy, onRename = { t -> vm.rename(p.id, t) })
                }
                if (granted) StatusPill("Done", Color(0xFF10B981))
                else if (selected) StatusPill("Winner", GOLD)
            }
            if (!p.detail.isNullOrBlank()) {
                Text(p.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("Proposed by ${p.proposedByName} \u00b7 ${p.votes} vote${if (p.votes == 1) "" else "s"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // Parents see who voted (v0.520).
            if (p.voterNames.isNotEmpty()) {
                Text("Voted: ${p.voterNames.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // One vote a month: with my vote on another idea, this moves it.
                // Votes count until voting closes (v0.605).
                if (data.votingOpen) {
                    val votedElsewhere = !p.iVoted && data.proposals.any { it.iVoted }
                    OutlinedButton(onClick = { vm.vote(p.id) }, enabled = !busy) {
                        Text(
                            when {
                                p.iVoted -> "Voted \u2713"
                                votedElsewhere -> "Move my vote here"
                                else -> "Vote"
                            },
                        )
                    }
                }
                if (data.isAdmin && !granted) {
                    OutlinedButton(onClick = { vm.remove(p.id) }, enabled = !busy) {
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProposeForm(busy: Boolean, onPropose: (String, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var detail by remember { mutableStateOf("") }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Propose a reward", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Field(title, { title = it.take(80) }, "Reward (e.g. movie night)")
            Field(detail, { detail = it.take(200) }, "Details (optional)")
            OutlinedButton(
                onClick = { onPropose(title.trim(), detail.trim()); title = ""; detail = "" },
                enabled = !busy && title.trim().isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Propose") }
        }
    }
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, placeholder: String) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 11.dp),
    ) {
        BasicTextField(
            value = value,
            onValueChange = onChange,
            keyboardOptions = SentenceCaps,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                inner()
            },
        )
    }
}

@Composable
private fun StatusPill(label: String, color: Color) {
    Text(
        label,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(color.copy(alpha = 0.12f)).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
private fun Bar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    val f = fraction.coerceIn(0f, 1f)
    Box(modifier.height(6.dp).clip(RoundedCornerShape(999.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f))) {
        Box(Modifier.fillMaxWidth(f).height(6.dp).clip(RoundedCornerShape(999.dp)).background(color))
    }
}

private fun parseChildColor(hex: String?): Color {
    val s = hex?.trim()?.removePrefix("#") ?: return Color(0xFF94A3B8)
    return try {
        when (s.length) {
            6 -> Color(("FF$s").toLong(16))
            8 -> Color(s.toLong(16))
            else -> Color(0xFF94A3B8)
        }
    } catch (_: NumberFormatException) {
        Color(0xFF94A3B8)
    }
}
