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
 * Stretching on the plan page (0.611): Goalie splits, set up like the web's
 * (server 0.843). What it is, then where it fits: Kairos reads the week
 * (lifting days, rest days, hockey) and proposes a role per day with the
 * reason; any day can be changed before saving.
 */

private val SplitsPurple = Color(0xFF7C3AED)
private val SplitsGrey = Color(0xFF64748B)
private val ROLES = listOf("long", "short", "middle", "off")
private val ROLE_LABEL = mapOf("long" to "Long", "short" to "Practice", "middle" to "Middle only", "off" to "Off")
private val ROLE_MIN = mapOf("long" to 30, "short" to 10, "middle" to 8, "off" to 0)
private val DAY_FULL = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")

@Composable
internal fun SplitsCard(refreshKey: Int, onChanged: () -> Unit, openKey: Int = 0) {
    val container = rememberContainer()
    var setup by remember { mutableStateOf<SplitsSetupDto?>(null) }
    var open by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableStateOf(0) }
    LaunchedEffect(refreshKey, reloadKey) {
        setup = runCatching { container.sessionRepository.splitsSetup() }.getOrNull() ?: setup
    }
    LaunchedEffect(openKey) { if (openKey > 0) open = true }
    val s = setup
    val longs = s?.days?.filter { it.role == "long" }?.map { DAY_FULL[it.dow].take(3) }.orEmpty()
    val practice = s?.days?.count { it.role == "short" || it.role == "middle" } ?: 0
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "STRETCHING",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { open = true }, enabled = s != null) { Text(if (s?.active == true) "Change" else "Set up") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.padding(top = 7.dp).size(8.dp).clip(CircleShape).background(SplitsPurple))
            Column {
                Text("Goalie splits", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    if (s?.active == true) {
                        "Long on ${longs.joinToString(" and ").ifEmpty { "no days" }} · practice $practice day${if (practice == 1) "" else "s"}"
                    } else {
                        "Middle and front splits with the hip work around them, a little most days."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    if (open && s != null) {
        SplitsSetupDialog(
            setup = s,
            onDismiss = { open = false },
            onSaved = {
                open = false
                reloadKey++
                onChanged()
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SplitsSetupDialog(setup: SplitsSetupDto, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val container = rememberContainer()
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(if (setup.active) "fit" else "about") }
    val roles = remember { mutableStateListOf<String>().apply { addAll(setup.days.sortedBy { it.dow }.map { it.role }) } }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    fun save(next: List<String>) {
        saving = true
        error = null
        scope.launch {
            runCatching { container.sessionRepository.saveSplits(next) }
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
                        if (step == "about") "Goalie splits" else "Where it fits",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (step == "about") {
                        Text("Middle and front splits, with the stretches and strength that support them and your butterfly.")
                        listOf(
                            "Long sessions (30 min), twice a week: contract-relax at your deepest point, then Cossack squats, Copenhagen work, horse stance and active hip rotation.",
                            "Practice (8–10 min) on most other days, after that day's workout: just the split positions. Regular practice moves the needle more than long sessions.",
                            "Holds and reps are ranges. Reach the top on every set, then go a little deeper or heavier, like lifting.",
                            "Go to a strong stretch, not pain. A pinch at the front of the hip means back off; rotation is never forced.",
                        ).forEach { line ->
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
                                    ROLES.forEach { r ->
                                        val sel = roles.getOrNull(i) == r
                                        val tint = if (r == "off") SplitsGrey else SplitsPurple
                                        Box(
                                            Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(if (sel) tint else Color.Transparent)
                                                .border(1.dp, if (sel) tint else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50))
                                                .clickable { if (i < roles.size) roles[i] = r }
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                        ) {
                                            Text(
                                                ROLE_LABEL.getValue(r) + if (sel && r != "off") " · ${ROLE_MIN.getValue(r)} min" else "",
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
                        val days = roles.count { it != "off" }
                        Text(
                            "$days days of practice · ${roles.count { it == "long" }} long · about ${roles.sumOf { ROLE_MIN.getValue(it) }} min a week",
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
