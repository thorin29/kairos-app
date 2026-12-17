package com.kairos.app.ui.workout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kairos.app.data.remote.dto.ProgramInfoDto
import com.kairos.app.ui.common.AnimatedDialog

/**
 * Plan what's next (0.642, server 0.875; the web's PlanNext). From a cycle's
 * last week the person picks what comes after it: continue (raises are still
 * confirmed when it ends), the Max test week, or another program, set up now
 * and started by the server the day after. A 7th week set to "test" gets a
 * note and a one-tap deload before a Max test week; it never blocks.
 */

/** "Sat, Dec 26" for "2026-12-26". */
internal fun planDayDate(iso: String): String = try {
    java.time.LocalDate.parse(iso).format(java.time.format.DateTimeFormatter.ofPattern("EEE, MMM d", java.util.Locale.US))
} catch (_: Exception) {
    iso
}

/** The day after "2026-12-26". */
internal fun planDayAfter(iso: String): String = try {
    java.time.LocalDate.parse(iso).plusDays(1).toString()
} catch (_: Exception) {
    iso
}

/** " · 2 lifts changed" for next cycle's lift changes (0.644.0), else "". */
internal fun liftsNote(lifts: com.kairos.app.data.remote.dto.NextLiftsDto?): String {
    val n = lifts?.picks?.size ?: 0
    return if (n > 0) " \u00b7 $n ${if (n == 1) "lift" else "lifts"} changed" else ""
}

/** The program card's plan line: the last week's "Plan what's next", or what's planned with Change. */
@Composable
internal fun PlanNextLine(info: ProgramInfoDto, onPlan: () -> Unit) {
    val ends = info.endsOn ?: return
    if (!info.lastWeek || info.blockDone) return
    val next = info.next
    if (next == null) {
        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Last week · ends ${planDayDate(ends)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Pick what comes next now, not on workout day.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ProgramPill(label = "Plan what's next", filled = true, modifier = Modifier.fillMaxWidth(), onClick = onPlan)
            }
        }
    } else {
        OutlinedCard(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Next: " + if (next.kind == "continue") "cycle ${info.cycle + 1}" + liftsNote(lifts = next.lifts) else next.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "From ${planDayDate(planDayAfter(ends))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onPlan) { Text("Change") }
            }
        }
    }
}

/** One choice: a card, outlined in the accent when it's the plan. */
@Composable
private fun PlanChoice(title: String, sub: String, on: Boolean, enabled: Boolean, onClick: () -> Unit) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (on) Text("Planned", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
internal fun PlanNextDialog(
    info: ProgramInfoDto,
    busy: Boolean,
    onClose: () -> Unit,
    onContinue: () -> Unit,
    onClear: () -> Unit,
    onDeload: () -> Unit,
    onMaxTestWeek: () -> Unit,
    onSwitch: () -> Unit,
    /** Next cycle's companion lifts (0.644.0); null when the program has none. */
    onLifts: (() -> Unit)? = null,
) {
    val ends = info.endsOn ?: ""
    val next = info.next
    val switched = next?.kind == "switch" && next.key != "max-test"
    AnimatedDialog(
        onDismissRequest = onClose,
        title = "After ${info.name}",
        dismissButton = {
            if (next != null) TextButton(enabled = !busy, onClick = onClear) { Text("Clear the plan") }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Close") } },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Ends ${planDayDate(ends)}. What you pick starts ${planDayDate(planDayAfter(ends))}.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PlanChoice(
                title = "Continue · cycle ${info.cycle + 1}",
                sub = "Raises are confirmed when this cycle ends",
                on = next?.kind == "continue",
                enabled = !busy,
                onClick = onContinue,
            )
            if (onLifts != null) {
                val changed = if (next?.kind == "continue") next.lifts?.picks?.size ?: 0 else 0
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (changed > 0) {
                        Text(
                            "$changed ${if (changed == 1) "lift" else "lifts"} changed",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(enabled = !busy, onClick = onLifts) { Text("Change lifts") }
                }
            }
            PlanChoice(
                title = "Max test week",
                sub = "Find your 1-rep maxes, then pick a program",
                on = next?.key == "max-test",
                enabled = !busy,
                onClick = onMaxTestWeek,
            )
            if (info.seventh == "test") {
                Column {
                    Text(
                        "Your 7th week is a test. A deload before maxing usually gives better numbers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(enabled = !busy, onClick = onDeload) { Text("Make it a deload") }
                }
            }
            PlanChoice(
                title = if (switched) next?.name ?: "" else "Switch program",
                sub = "Set it up now; it starts by itself",
                on = switched,
                enabled = !busy,
                onClick = onSwitch,
            )
        }
    }
}
