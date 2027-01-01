package com.kairos.app.ui.tasks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kairos.app.data.remote.dto.TaskCheckDto
import com.kairos.app.ui.common.dueDateShort

/**
 * A check-and-replace task's dates and what to do (0.688.0). Tapping one opens
 * this instead of ticking it. Before it's due, "Checked, still good" changes
 * nothing; once due, Still good moves on to the next check.
 */
@Composable
fun CheckTaskSheet(
    title: String,
    dueISO: String,
    check: TaskCheckDto,
    busy: Boolean,
    onStillGood: () -> Unit,
    onReplaced: () -> Unit,
    onClose: () -> Unit,
) {
    val early = check.early
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                check.lastReplaced?.let { DateLine("Last replaced", dueDateShort(it)) }
                DateLine(if (check.last) "Replace by" else "Next check", dueDateShort(dueISO))
                if (!check.last) check.replaceBy?.let { DateLine("Replace by", dueDateShort(it)) }
                if (early) {
                    Text(
                        "Not due yet. Still good keeps ${dueDateShort(dueISO)} as the next check.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        },
        confirmButton = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val good: @Composable () -> Unit = {
                    if (!check.last) {
                        if (early) {
                            OutlinedButton(onClick = onClose, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Checked, still good") }
                        } else {
                            Button(onClick = { onStillGood(); onClose() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Still good") }
                        }
                    }
                }
                val replaced: @Composable () -> Unit = {
                    if (early || check.last) {
                        Button(onClick = { onReplaced(); onClose() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Replaced it") }
                    } else {
                        OutlinedButton(onClick = { onReplaced(); onClose() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Replaced it") }
                    }
                }
                if (early) { replaced(); good() } else { good(); replaced() }
                TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Close") }
            }
        },
    )
}

@Composable
private fun DateLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}
