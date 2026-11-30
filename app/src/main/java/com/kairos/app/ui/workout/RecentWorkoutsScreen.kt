package com.kairos.app.ui.workout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.kairos.app.ui.common.AnimatedDialog
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kairos.app.data.remote.dto.WorkoutHistoryDto
import com.kairos.app.ui.common.rememberContainer
import com.kairos.app.ui.nav.KairosIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentWorkoutsScreen(onBack: () -> Unit) {
    val container = rememberContainer()
    val vm: RecentWorkoutsViewModel = viewModel(
        factory = viewModelFactory {
            initializer { RecentWorkoutsViewModel(container.sessionRepository, container.payloadCache) }
        },
    )
    val ui by vm.ui.collectAsState()
    var editMode by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<WorkoutHistoryDto?>(null) }
    // A tracked outing or trip day: its elevation (v0.598).
    var elevFor by remember { mutableStateOf<WorkoutHistoryDto?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Recent workouts") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(KairosIcons.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (ui.history.isNotEmpty()) {
                        TextButton(onClick = {
                            editMode = !editMode
                            pendingDelete = null
                        }) {
                            Text(if (editMode) "Done" else "Edit")
                        }
                    }
                },
            )
        },
    ) { inner ->
        Box(Modifier.padding(inner).fillMaxSize()) {
            when {
                ui.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                ui.error != null && ui.history.isEmpty() -> Text(
                    ui.error!!,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                )
                ui.history.isEmpty() -> Text(
                    "No workouts logged yet.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                )
                else -> LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(ui.history, key = { it.id }) { h ->
                        RecentRow(
                            h = h,
                            editMode = editMode,
                            deleting = ui.deletingIds.contains(h.id),
                            onDelete = { pendingDelete = h },
                            onOpen = if (h.elevId != null && !editMode) ({ elevFor = h }) else null,
                        )
                    }
                }
            }
        }
    }

    elevFor?.let { h ->
        ElevationDialog(
            title = "${h.label} · ${shortDate(h.date)}",
            sessionId = h.elevId.orEmpty(),
            load = { id -> container.sessionRepository.elevation(id) },
            onDismiss = { elevFor = null },
        )
    }

    pendingDelete?.let { target ->
        AnimatedDialog(
            onDismissRequest = { pendingDelete = null },
            title = "Delete this workout?",
            confirmButton = {
                TextButton(onClick = {
                    vm.delete(target.id)
                    pendingDelete = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            },
        ) {
            Text("${target.label}${if (target.result.isNotBlank()) " · ${target.result}" else ""} on ${shortDate(target.date)}")
        }
    }
}

@Composable
private fun RecentRow(
    h: WorkoutHistoryDto,
    editMode: Boolean,
    deleting: Boolean,
    onDelete: () -> Unit,
    onOpen: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Weekday over the date, both hard left. The fixed height this used to
        // carry allowed one line only; the width stays so the labels beside it
        // still line up down the list.
        Column(
            modifier = Modifier.width(52.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                weekdayAbbr(h.date),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                shortDate(h.date),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text(h.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            if (h.result.isNotBlank()) {
                Text(
                    h.result,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        when {
            onOpen != null && !editMode && !deleting -> Icon(
                KairosIcons.ChevronRight,
                contentDescription = "Elevation",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            deleting -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            editMode -> IconButton(onClick = onDelete) {
                Icon(
                    KairosIcons.Trash,
                    contentDescription = "Delete",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/** "Mon" — the abbreviated weekday that sits above the date. */
private fun weekdayAbbr(iso: String): String = try {
    java.time.LocalDate.parse(iso)
        .dayOfWeek
        .getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault())
} catch (_: Exception) {
    ""
}

private fun shortDate(iso: String): String = try {
    val p = iso.split("-")
    "${p[1].toInt()}/${p[2].toInt()}"
} catch (e: Exception) {
    iso
}
