package com.kairos.app.ui.bible

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * "Log a reading" (0.886.0): a passage read outside any plan, on a day. It
 * counts toward times read and the totals and never moves a plan.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LogPassageCard(vm: BibleViewModel, today: String, busy: Boolean) {
    val todayISO = today.ifBlank { java.time.LocalDate.now().toString() }
    var passage by remember { mutableStateOf("") }
    var dateISO by remember { mutableStateOf(todayISO) }
    var showDate by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier
            .fillMaxWidth()
            .border(width = 1.dp, color = MaterialTheme.colorScheme.outlineVariant, shape = RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Log a passage", fontWeight = FontWeight.Medium)
        OutlinedTextField(
            value = passage,
            onValueChange = { passage = it.take(200) },
            placeholder = { Text("John 3-4") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Read on $dateISO",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .weight(1f)
                    .clickable { showDate = true },
            )
            Button(
                onClick = {
                    vm.logReading(passage = passage.trim(), dateISO = dateISO) { error ->
                        note = error ?: "Logged."
                        if (error == null) passage = ""
                    }
                },
                enabled = !busy && passage.isNotBlank(),
            ) { Text("Log") }
        }
        Text(
            text = note ?: "Counts toward times read. It doesn't change your plan.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (showDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = isoToUtcMillis(dateISO))
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { picked ->
                        val iso = utcMillisToIso(picked)
                        dateISO = if (iso > todayISO) todayISO else iso
                    }
                    showDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Cancel") } },
        ) {
            DatePicker(state = state)
        }
    }
}
