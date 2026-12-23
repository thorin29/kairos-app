package com.kairos.app.ui.bible

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kairos.app.data.remote.dto.LibraryDto
import com.kairos.app.data.remote.dto.LibraryPlanDto
import com.kairos.app.data.remote.dto.LibraryPreviewDto
import com.kairos.app.data.remote.dto.LibraryStartRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val DAY_LETTERS = listOf("S", "M", "T", "W", "T", "F", "S")
private val DAY_NAMES = listOf("Sundays", "Mondays", "Tuesdays", "Wednesdays", "Thursdays", "Fridays", "Saturdays")

private fun covers(p: LibraryPlanDto) = if (p.kind == "nt") "New Testament" else "Whole Bible"

/**
 * Choose a plan (0.887.0): the plan library, like picking a workout program.
 * Tap a plan, pick who, when and which days, then start it. The server lays
 * it out and saves an ordinary plan.
 */
@Composable
internal fun ChoosePlanPage(vm: BibleViewModel, today: String, onDone: () -> Unit) {
    var lib by remember { mutableStateOf<LibraryDto?>(null) }
    var loading by remember { mutableStateOf(true) }
    var picked by remember { mutableStateOf<LibraryPlanDto?>(null) }
    LaunchedEffect(Unit) {
        lib = vm.library()
        loading = false
    }
    val plan = picked
    if (plan != null) {
        StartPlan(
            vm = vm,
            plan = plan,
            canFamily = lib?.canFamily == true,
            today = today.ifBlank { java.time.LocalDate.now().toString() },
            onBack = { picked = null },
            onDone = onDone,
        )
        return
    }
    when {
        loading -> Text("Loading\u2026", color = MaterialTheme.colorScheme.onSurfaceVariant)
        lib == null -> Text("Couldn't load the plans. Check your connection.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                (if (lib?.canFamily == true) "Start one for yourself or the family." else "Start one for yourself.") +
                    " It becomes a normal plan: add readings, swap days and the tracker all work as usual.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            lib?.plans.orEmpty().forEach { p ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .border(width = 1.dp, color = MaterialTheme.colorScheme.outlineVariant, shape = RoundedCornerShape(16.dp))
                        .clickable { picked = p }
                        .padding(14.dp),
                ) {
                    Text(p.name, fontWeight = FontWeight.Medium)
                    Text(p.blurb, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${p.length} \u00b7 ~${Math.round(p.perDay)} chapters a day \u00b7 ${covers(p)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StartPlan(
    vm: BibleViewModel,
    plan: LibraryPlanDto,
    canFamily: Boolean,
    today: String,
    onBack: () -> Unit,
    onDone: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var family by remember { mutableStateOf(false) }
    var startISO by remember { mutableStateOf(today) }
    var days by remember { mutableStateOf(setOf(0, 1, 2, 3, 4, 5, 6)) }
    var fit by remember { mutableStateOf("extend") }
    var preview by remember { mutableStateOf<LibraryPreviewDto?>(null) }
    var busy by remember { mutableStateOf(false) }
    var showDate by remember { mutableStateOf(false) }
    val canExtend = plan.fit == "both"
    val useFit = if (canExtend) fit else "stay"
    val dropped = (0..6).filter { it !in days }

    fun request() = LibraryStartRequest(
        key = plan.key,
        scope = if (family) "family" else "mine",
        startISO = startISO,
        weekdays = days.sorted(),
        fit = useFit,
    )

    LaunchedEffect(startISO, days, plan.key) {
        delay(250)
        preview = if (days.isEmpty()) null else vm.previewLibrary(request())
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack) { Text("\u2039 All plans") }
        Column {
            Text(plan.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(
                "${plan.length} \u00b7 ~${Math.round(plan.perDay)} chapters a day",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (canFamily) {
            Text("For", fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = family, onClick = { family = true }, label = { Text("Family") })
                FilterChip(selected = !family, onClick = { family = false }, label = { Text("Just me") })
            }
        }
        Text("Starts", fontWeight = FontWeight.Medium)
        Text(
            text = startISO,
            modifier = Modifier
                .fillMaxWidth()
                .border(width = 1.dp, color = MaterialTheme.colorScheme.outlineVariant, shape = RoundedCornerShape(10.dp))
                .clickable { showDate = true }
                .padding(12.dp),
        )
        Text("Reading days", fontWeight = FontWeight.Medium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DAY_LETTERS.forEachIndexed { i, letter ->
                val on = i in days
                Surface(
                    shape = CircleShape,
                    color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .size(38.dp)
                        .border(width = 1.dp, color = MaterialTheme.colorScheme.outlineVariant, shape = CircleShape)
                        .clickable { days = if (on) days - i else days + i },
                ) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            letter,
                            fontWeight = FontWeight.SemiBold,
                            color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        val p = preview
        if (dropped.isNotEmpty() && days.isNotEmpty()) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val off = if (dropped.size == 1) "${DAY_NAMES[dropped[0]]} off." else "${dropped.size} days off."
                    Text(if (canExtend) "$off How should it fit?" else off, fontWeight = FontWeight.Medium)
                    if (canExtend) {
                        FitOption(
                            selected = fit == "extend",
                            title = "Extend the schedule",
                            detail = p?.let { "Same daily reading. Ends ${endText(it.extend.endISO)}." } ?: "Same daily reading, a later end date.",
                            onClick = { fit = "extend" },
                        )
                        FitOption(
                            selected = fit == "stay",
                            title = "Stay within the timeframe",
                            detail = p?.let {
                                "Ends ${endText(it.stay.endISO)}. About ${Math.round(it.stay.perDay)} chapters a day instead of ${Math.round(it.asWritten.perDay)}."
                            } ?: "Same end date, a little more each day.",
                            onClick = { fit = "stay" },
                        )
                    } else {
                        Text(
                            text = (if (plan.fit == "weekly") {
                                "Each weekday has its own kind of book, so a day off moves its reading to the next reading day."
                            } else {
                                "Each month's passage is read on your reading days."
                            }) + (p?.let { " Ends ${endText(it.stay.endISO)}." } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        } else if (p != null) {
            Text(
                "Ends ${endText(p.asWritten.endISO)}.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Button(
            onClick = {
                busy = true
                scope.launch {
                    val ok = vm.startLibrary(request())
                    busy = false
                    if (ok) onDone()
                }
            },
            enabled = !busy && days.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Start plan") }
        Text(
            if (family) "A family plan starts as a draft to publish." else "It becomes your plan from the start date.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (showDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = isoToUtcMillis(startISO))
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { startISO = utcMillisToIso(it) }
                    showDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Cancel") } },
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
private fun FitOption(selected: Boolean, title: String, detail: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.Top,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(Modifier.padding(top = 12.dp)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(detail, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun endText(iso: String): String = if (iso.isBlank()) "\u2014" else formatShortISO(iso)
