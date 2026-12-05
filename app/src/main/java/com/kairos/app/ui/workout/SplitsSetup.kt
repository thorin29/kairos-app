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
 * Stretching on the plan page (0.611): Goalie splits and, from 0.612,
 * General stretching, set up like the web's (server 0.843 / 0.844). What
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
)

private val SPLITS_SPEC = PartSpec(
    title = "Goalie splits",
    intro = "Middle and front splits, with the stretches and strength that support them and your butterfly.",
    about = listOf(
        "Long sessions (30 min), twice a week: contract-relax at your deepest point, then Cossack squats, Copenhagen work, horse stance and active hip rotation.",
        "Practice (8–10 min) on most other days, after that day's workout: just the split positions. Regular practice moves the needle more than long sessions.",
        "Hockey on your calendar moves a long session: that day is practice, and the long one goes to a free day that week.",
        "Holds and reps are ranges. Reach the top on every set, then go a little deeper or heavier, like lifting.",
        "Go to a strong stretch, not pain. A pinch at the front of the hip means back off; rotation is never forced.",
    ),
    roles = listOf("long", "short", "middle", "off"),
    label = mapOf("long" to "Long", "short" to "Practice", "middle" to "Middle only", "off" to "Off"),
    minutes = mapOf("long" to 30, "short" to 10, "middle" to 8, "off" to 0),
    summary = { r ->
        "${r.count { it != "off" }} days of practice · ${r.count { it == "long" }} long · about ${r.sumOf { mapOf("long" to 30, "short" to 10, "middle" to 8).getOrDefault(it, 0) }} min a week"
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

@Composable
internal fun SplitsCard(refreshKey: Int, onChanged: () -> Unit, openKey: Int = 0, openStretchKey: Int = 0) {
    val container = rememberContainer()
    var setup by remember { mutableStateOf<SplitsSetupDto?>(null) }
    var general by remember { mutableStateOf<SplitsSetupDto?>(null) }
    var open by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }
    LaunchedEffect(refreshKey, reloadKey) {
        setup = runCatching { container.sessionRepository.splitsSetup() }.getOrNull() ?: setup
        general = runCatching { container.sessionRepository.stretchSetup() }.getOrNull() ?: general
    }
    LaunchedEffect(openKey) { if (openKey > 0) open = "splits" }
    LaunchedEffect(openStretchKey) { if (openStretchKey > 0) open = "general" }
    val s = setup
    val g = general
    val longs = s?.days?.filter { it.role == "long" }?.map { DAY_FULL[it.dow].take(3) }.orEmpty()
    val practice = s?.days?.count { it.role == "short" || it.role == "middle" } ?: 0
    val stretchDays = g?.days?.filter { it.role == "on" }?.map { DAY_FULL[it.dow].take(3) }.orEmpty()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            "STRETCHING",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PartRow(
            color = SplitsPurple,
            name = "Goalie splits",
            line = if (s?.active == true) {
                "Long on ${longs.joinToString(" and ").ifEmpty { "no days" }} · practice $practice day${if (practice == 1) "" else "s"}"
            } else {
                "Middle and front splits with the hip work around them, a little most days."
            },
            action = if (s?.active == true) "Change" else "Set up",
            enabled = s != null,
            onAction = { open = "splits" },
        )
        PartRow(
            color = StretchLilac,
            name = "General stretching",
            line = if (g?.active == true) {
                "${stretchDays.joinToString(", ")} · 10 min after your workout"
            } else {
                "Ten-minute routines for the rest of the body: shoulders, back, hamstrings, calves."
            },
            action = if (g?.active == true) "Change" else "Set up",
            enabled = g != null,
            onAction = { open = "general" },
        )
    }
    val saved = {
        open = null
        reloadKey++
        onChanged()
    }
    if (open == "splits" && s != null) {
        PartSetupDialog(
            spec = SPLITS_SPEC,
            setup = s,
            onDismiss = { open = null },
            onSave = { container.sessionRepository.saveSplits(it) },
            onSaved = saved,
        )
    }
    if (open == "general" && g != null) {
        PartSetupDialog(
            spec = stretchSpec(splits = s?.active == true),
            setup = g,
            onDismiss = { open = null },
            onSave = { container.sessionRepository.saveStretch(it) },
            onSaved = saved,
        )
    }
}

@Composable
private fun PartRow(color: Color, name: String, line: String, action: String, enabled: Boolean, onAction: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 7.dp).size(8.dp).clip(CircleShape).background(color))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = onAction, enabled = enabled) { Text(action) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PartSetupDialog(
    spec: PartSpec,
    setup: SplitsSetupDto,
    onDismiss: () -> Unit,
    onSave: suspend (List<String>) -> Unit,
    onSaved: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(if (setup.active) "fit" else "about") }
    val roles = remember { mutableStateListOf<String>().apply { addAll(setup.days.sortedBy { it.dow }.map { it.role }) } }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    fun save(next: List<String>) {
        saving = true
        error = null
        scope.launch {
            runCatching { onSave(next) }
                .onSuccess { onSaved() }
                .onFailure { error = it.message ?: "Couldn't save." }
            saving = false
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { if (step == "fit" && !setup.active) step = "about" else onDismiss() }) {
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
                    } else {
                        if (!setup.active) {
                            Text(
                                "Kairos looked at ${setup.lookedAt.replaceFirstChar { it.lowercase() }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        setup.days.sortedBy { it.dow }.forEachIndexed { i, d ->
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
