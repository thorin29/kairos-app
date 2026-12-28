package com.kairos.app.ui.workout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kairos.app.data.remote.dto.ChoiceDto
import com.kairos.app.data.remote.dto.ExtraListsDto
import com.kairos.app.data.remote.dto.LiftMoreDto
import com.kairos.app.ui.common.AccentOutlinedButton
import com.kairos.app.ui.common.rememberContainer
import com.kairos.app.ui.nav.KairosIcons
import kotlinx.coroutines.launch

/** "3 × 12–15" from "range:3x12-15". */
private fun setsLabel(scheme: String): String =
    Regex("""^range:(\d+)x(\d+)-(\d+)$""").find(scheme)?.destructured?.let { (s, lo, hi) -> "$s \u00d7 $lo\u2013$hi" } ?: ""

/**
 * Lift more (server 0.903+): after the day's last lift, a few more for its
 * muscle group, added to the day only. Another group is a tap away.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LiftMoreCard(liftMore: LiftMoreDto, onAdd: (String, List<String>) -> Unit, onDismiss: () -> Unit) {
    var group by remember(liftMore) { mutableStateOf(liftMore.group) }
    val current = liftMore.groups.firstOrNull { it.group == group } ?: liftMore.groups.firstOrNull() ?: return
    val off = remember(liftMore, group) { mutableStateListOf<String>() }
    val picked = current.lifts.filter { it.id !in off }
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(width = 1.5.dp, color = MaterialTheme.colorScheme.primary),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Lift more ${current.label.lowercase()}?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                if (picked.isNotEmpty()) {
                    Text("about ${picked.size * 5} min", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            current.lifts.forEach { l ->
                val on = l.id !in off
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .clickable { if (on) off.add(l.id) else off.remove(l.id) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = on, onCheckedChange = { if (it) off.remove(l.id) else off.add(l.id) })
                    Text(l.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(setsLabel(scheme = l.scheme), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = { onAdd(current.group, picked.map { it.id }) }, enabled = picked.isNotEmpty()) {
                    Text(if (picked.size == 1) "Add 1 lift" else "Add ${picked.size} lifts")
                }
                liftMore.groups.filter { it.group != current.group }.forEach { g ->
                    AccentOutlinedButton(onClick = { group = g.group }) { Text(g.label) }
                }
                TextButton(onClick = onDismiss) { Text("Not today") }
            }
        }
    }
}

/**
 * Your plan's Extra lifts (server 0.903+): each muscle group's list, offered
 * after the day's last lift; kept when the program changes.
 */
@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun ExtraLiftsCard() {
    val container = rememberContainer()
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<ExtraListsDto?>(null) }
    var reloadKey by remember { mutableStateOf(0) }
    var editing by remember { mutableStateOf<String?>(null) }
    val draft = remember { mutableStateListOf<ChoiceDto>() }
    var picking by remember { mutableStateOf(false) }
    LaunchedEffect(reloadKey) {
        data = runCatching { container.sessionRepository.extraLifts() }.getOrNull() ?: data
    }
    val d = data ?: return
    fun save(group: String, ids: List<String>?) {
        scope.launch {
            runCatching { container.sessionRepository.saveExtraLifts(group = group, ids = ids) }
            editing = null
            reloadKey++
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Extra lifts", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(
            "Offered after your last lift. Kept when you change programs.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        d.lists.forEach { l ->
            val open = editing == l.group
            Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text(l.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(88.dp))
                Text(
                    if (l.lifts.isEmpty()) "None" else l.lifts.joinToString(" \u00b7 ") { it.name },
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                if (!open) {
                    TextButton(onClick = {
                        editing = l.group
                        draft.clear()
                        draft.addAll(l.lifts.map { ChoiceDto(id = it.id, name = it.name) })
                    }) { Text("Edit") }
                }
            }
            if (open) {
                val choices = d.choices[l.group].orEmpty().filter { c -> draft.none { it.id == c.id } }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    draft.forEach { c ->
                        InputChip(
                            selected = true,
                            onClick = { draft.remove(c) },
                            label = { Text(c.name) },
                            trailingIcon = { Icon(KairosIcons.Close, contentDescription = "Remove ${c.name}", modifier = Modifier.size(16.dp)) },
                        )
                    }
                }
                if (draft.size < 6 && choices.isNotEmpty()) {
                    Box {
                        TextButton(onClick = { picking = true }) {
                            Icon(KairosIcons.Plus, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("Add a lift", modifier = Modifier.padding(start = 6.dp))
                        }
                        // The app's option picker (0.664.1), not a drop-down menu.
                        if (picking) {
                            com.kairos.app.ui.common.OptionPickerOverlay(
                                title = "Add a lift",
                                options = choices.map { it.id to it.name },
                                selectedKey = null,
                                onPick = { id ->
                                    choices.firstOrNull { it.id == id }?.let { draft.add(it) }
                                    picking = false
                                },
                                onClose = { picking = false },
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = { save(group = l.group, ids = draft.map { it.id }) }) { Text("Save") }
                    AccentOutlinedButton(onClick = { editing = null }) { Text("Cancel") }
                    if (l.saved) {
                        TextButton(onClick = { save(group = l.group, ids = null) }) { Text("Back to defaults") }
                    }
                }
            }
        }
    }
}
