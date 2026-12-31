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
import androidx.compose.material3.IconButton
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
import com.kairos.app.data.remote.dto.ExtraListDto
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
@Composable
internal fun ExtraLiftsCard(
    /** Only these muscle groups (program setup's Lift more step, 0.667.0). */
    groups: List<String>? = null,
    /** Edit plan's card has its title and note; setup's step doesn't. */
    titled: Boolean = true,
) {
    val container = rememberContainer()
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<ExtraListsDto?>(null) }
    var reloadKey by remember { mutableStateOf(0) }
    var editing by remember { mutableStateOf<String?>(null) }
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
    val lists = if (groups == null) d.lists else d.lists.filter { it.group in groups }
    // On a card (0.682.0); each group a row to tap.
    OutlinedCard(Modifier.fillMaxWidth()) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (titled) {
            Text(
                "EXTRA LIFTS",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "Offered after your last lift. Kept when you change programs.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        lists.forEach { l ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClickLabel = "Edit") { editing = l.group }
                    .padding(vertical = 8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(l.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (l.lifts.isEmpty()) "None" else l.lifts.joinToString(" \u00b7 ") { it.name },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(KairosIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
    }
    }
    // Its own page (0.667.0), not an editor opening inside the card.
    lists.firstOrNull { it.group == editing }?.let { l ->
        ExtraLiftsPage(
            list = l,
            choices = d.choices[l.group].orEmpty(),
            onSave = { ids -> save(group = l.group, ids = ids) },
            onClose = { editing = null },
        )
    }
}

/** One muscle group's extra lifts, in order: × to remove, Add a lift, Save. */
@Composable
private fun ExtraLiftsPage(list: ExtraListDto, choices: List<ChoiceDto>, onSave: (List<String>?) -> Unit, onClose: () -> Unit) {
    val draft = remember(list) { mutableStateListOf<ChoiceDto>().apply { addAll(list.lifts.map { ChoiceDto(id = it.id, name = it.name) }) } }
    var picking by remember { mutableStateOf(false) }
    val left = choices.filter { c -> draft.none { it.id == c.id } }
    com.kairos.app.ui.common.FullPage(
        title = "Extra lifts \u00b7 ${list.label}",
        onBack = onClose,
        card = true,
        footer = {
            Button(
                onClick = { onSave(draft.map { it.id }) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            ) { Text("Save") }
        },
    ) {
        if (draft.isEmpty()) {
            Text("None yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        draft.forEachIndexed { i, c ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(24.dp))
                Text(c.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = { draft.remove(c) }) {
                    Icon(KairosIcons.Close, contentDescription = "Remove ${c.name}", modifier = Modifier.size(18.dp))
                }
            }
        }
        if (draft.size < 6 && left.isNotEmpty()) {
            TextButton(onClick = { picking = true }) {
                Icon(KairosIcons.Plus, contentDescription = null, modifier = Modifier.size(16.dp))
                Text("Add a lift", modifier = Modifier.padding(start = 6.dp))
            }
        }
        if (list.saved) {
            TextButton(onClick = { onSave(null) }) { Text("Back to defaults") }
        }
    }
    if (picking) {
        com.kairos.app.ui.common.OptionPickerOverlay(
            title = "Add a lift",
            options = left.map { it.id to it.name },
            selectedKey = null,
            onPick = { id ->
                left.firstOrNull { it.id == id }?.let { draft.add(it) }
                picking = false
            },
            onClose = { picking = false },
        )
    }
}
