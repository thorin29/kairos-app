package com.kairos.app.ui.tasks
import com.kairos.app.ui.nav.KairosIcons

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavBackStackEntry
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.window.Dialog
import androidx.compose.material3.Surface
import com.kairos.app.ui.common.TimeFmt
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.LaunchedEffect
import com.kairos.app.ui.common.RollPicker
import com.kairos.app.ui.common.rememberContainer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import com.kairos.app.ui.common.SentenceCaps
import com.kairos.app.ui.common.AnimatedDialog

private val ISO = DateTimeFormatter.ISO_LOCAL_DATE
private val NICE = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", java.util.Locale.US)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssignTaskScreen(parentEntry: NavBackStackEntry?, editTaskId: String? = null, onClose: () -> Unit) {
    val container = rememberContainer()
    val context = androidx.compose.ui.platform.LocalContext.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val owner = parentEntry ?: LocalViewModelStoreOwner.current!!
    val vm: TasksViewModel = viewModel(
        viewModelStoreOwner = owner,
        factory = viewModelFactory { initializer { TasksViewModel(container.sessionRepository, container.payloadCache) } },
    )
    val ui by vm.ui.collectAsState()
    val scope = rememberCoroutineScope()
    val data = ui.data

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (editTaskId != null) "Edit task" else "Assign a task") },
                navigationIcon = { IconButton(onClick = onClose) { Icon(KairosIcons.ArrowBack, "Back") } },
            )
        },
    ) { inner ->
        if (data == null) {
            Box(Modifier.padding(inner).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }

        // Put the current user (a parent/admin) first and default to them, rather
        // than whichever person the server happened to list first (often a child).
        val orderedPeople = remember(data.canActFor, data.meId) {
            data.canActFor.filter { it.id == data.meId } +
                data.canActFor.filter { it.id != data.meId }
        }
        var selectedPerson by remember { mutableStateOf<String?>(null) }
        val personId = selectedPerson ?: orderedPeople.firstOrNull()?.id ?: data.meId
        var title by remember { mutableStateOf("") }
        var hasDue by remember { mutableStateOf(false) }
        var dueDate by remember { mutableStateOf(LocalDate.now().toString()) }
        var showDate by remember { mutableStateOf(false) }

        // Advanced (optional): due date + recurrence, mirroring web admin.
        var advanced by remember { mutableStateOf(false) }
        var repeats by remember { mutableStateOf(false) }
        // Repeats (v0.478): DAILY / WEEKLY / MONTHLY / YEARLY mean every one,
        // counted from the first due date; CUSTOM uses freq / interval / byday.
        var repeatChoice by remember { mutableStateOf("WEEKLY") }
        var freq by remember { mutableStateOf("DAILY") }
        var interval by remember { mutableStateOf("1") }
        var byday by remember { mutableStateOf(emptySet<String>()) }
        var showCustom by remember { mutableStateOf(false) }
        var endMode by remember { mutableStateOf("NEVER") }
        var count by remember { mutableStateOf("10") }
        var until by remember { mutableStateOf(LocalDate.now().plusMonths(1).toString()) }
        var showUntil by remember { mutableStateOf(false) }
        // Due time and reminders (v0.607): several per task; with no due time
        // they're by day ("1 day before at 7:00 PM"). See TaskReminders.
        var hasTime by remember { mutableStateOf(false) }
        var dueMin by remember { mutableStateOf(17 * 60) }
        var showDueTime by remember { mutableStateOf(false) }
        var reminders by remember { mutableStateOf(emptyList<Int>()) }
        var pickReminder by remember { mutableStateOf(false) }
        // A day reminder waiting for its time: days before, starting time.
        var dayPick by remember { mutableStateOf<Pair<Int, Int>?>(null) }
        var customReminder by remember { mutableStateOf(false) }
        var showDeleteConfirm by remember { mutableStateOf(false) }

        // Edit mode: load the task's form and pre-fill everything once.
        // Check and replace (0.673.0): months to check, to replace by, and when last replaced.
        var checkOn by remember { mutableStateOf(false) }
        var checks by remember { mutableStateOf(listOf(6, 9)) }
        var replaceBy by remember { mutableStateOf(12) }
        var lastReplaced by remember { mutableStateOf(LocalDate.now().toString()) }
        var showReplaced by remember { mutableStateOf(false) }
        var prefilled by remember { mutableStateOf(false) }
        LaunchedEffect(editTaskId) {
            if (editTaskId == null || prefilled) return@LaunchedEffect
            val e = runCatching { container.sessionRepository.loadTaskEdit(editTaskId) }.getOrNull()
                ?: return@LaunchedEffect
            selectedPerson = e.userId
            title = e.title
            advanced = e.recurring || e.dueDate != null || e.notifyMinutes != null || e.reminders.isNotEmpty()
            hasDue = !e.recurring && e.dueDate != null
            if (e.dueDate != null) dueDate = e.dueDate
            // A repeating task's first due date is its start.
            if (e.recurring && e.startDate.isNotBlank()) dueDate = e.startDate
            repeats = e.recurring
            freq = e.freq
            interval = e.interval.toString()
            if (e.byday.isNotEmpty()) byday = e.byday.toSet()
            val startDow = runCatching { dowCode(LocalDate.parse(dueDate).dayOfWeek) }.getOrNull()
            val plain = e.interval <= 1 && (e.freq != "WEEKLY" || e.byday.isEmpty() || e.byday.toSet() == setOfNotNull(startDow))
            repeatChoice = if (plain) e.freq else "CUSTOM"
            endMode = e.endMode
            if (e.maxCount != null) count = e.maxCount.toString()
            if (e.until.isNotBlank()) until = e.until
            hasTime = e.dueMinute != null
            if (e.dueMinute != null) dueMin = e.dueMinute
            reminders = e.reminders.ifEmpty { TaskReminders.fromNotifyMinutes(e.notifyMinutes) }
            e.check?.let { c ->
                checkOn = true
                advanced = false
                repeats = false
                checks = c.checks
                replaceBy = c.replace
                c.lastReplaced?.let { lastReplaced = it }
            }
            prefilled = true
        }

        val personName = orderedPeople.firstOrNull { it.id == personId }?.name ?: ""
        val dueLabel = try { LocalDate.parse(dueDate).format(NICE) } catch (_: Exception) { dueDate }
        val untilLabel = try { LocalDate.parse(until).format(NICE) } catch (_: Exception) { until }
        val startDow = runCatching { dowCode(LocalDate.parse(dueDate).dayOfWeek) }.getOrDefault("SU")
        val outFreq = if (repeatChoice == "CUSTOM") freq else repeatChoice
        val outInterval = if (repeatChoice == "CUSTOM") interval.toIntOrNull()?.coerceIn(1, 999) ?: 1 else 1
        val outByday = when {
            outFreq != "WEEKLY" -> emptyList()
            repeatChoice == "CUSTOM" && byday.isNotEmpty() -> WEEKDAYS.map { it.first }.filter { it in byday }
            else -> listOf(startDow)
        }
        val period = if (advanced && repeats) TaskReminders.period(outFreq, outInterval, outByday) else null
        val outDueMinute = if (hasTime) dueMin else null

        Column(
            Modifier.padding(inner).fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        focusManager.clearFocus()
                    }
                }
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (orderedPeople.size > 1) {
                        RollPicker("For", personName, orderedPeople.map { it.id to it.name }, { selectedPerson = it }, !ui.busy, Modifier.fillMaxWidth())
                    }
                    Labeled("Task") { Field(title, { title = it.take(120) }, "e.g. Wash the car") }

                    // Check and replace (0.673.0): one task through its checks,
                    // starting over when replaced.
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Check & replace", style = MaterialTheme.typography.bodyLarge)
                            Text("Checks at set months, starts over when replaced", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = checkOn, onCheckedChange = { on ->
                            checkOn = on
                            if (on) {
                                advanced = false
                                repeats = false
                            }
                        })
                    }
                    if (checkOn) {
                        val months = listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 15, 18, 24, 30, 36, 48, 60)
                        fun label(n: Int) = if (n == 1) "1 month" else "$n months"
                        checks.forEachIndexed { i, m ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                RollPicker(
                                    "Check",
                                    label(m),
                                    months.filter { it < replaceBy }.map { it.toString() to label(it) },
                                    { v -> checks = checks.mapIndexed { j, x -> if (j == i) v.toInt() else x }.distinct().sorted() },
                                    !ui.busy,
                                    Modifier.weight(1f),
                                )
                                TextButton(onClick = { checks = checks.filterIndexed { j, _ -> j != i } }) { Text("\u2715") }
                            }
                        }
                        RollPicker(
                            "Replace by",
                            label(replaceBy),
                            months.map { it.toString() to label(it) },
                            { v -> replaceBy = v.toInt(); checks = checks.filter { it < replaceBy } },
                            !ui.busy,
                            Modifier.fillMaxWidth(),
                        )
                        val free = months.filter { it < replaceBy && it !in checks }
                        if (checks.size < 6 && free.isNotEmpty()) {
                            TextButton(onClick = {
                                val next = free.firstOrNull { it > (checks.lastOrNull() ?: 0) } ?: free.first()
                                checks = (checks + next).sorted()
                            }) { Text("+ Add a check") }
                        }
                        Labeled("Last replaced") {
                            Box(
                                Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                                    .clickable { showReplaced = true }.padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                Text(runCatching { LocalDate.parse(lastReplaced).format(NICE) }.getOrDefault(lastReplaced), style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                        val first = runCatching { LocalDate.parse(lastReplaced).plusMonths((checks.firstOrNull() ?: replaceBy).toLong()).format(NICE) }.getOrDefault("")
                        Text(
                            "${if (checks.isNotEmpty()) "First check" else "Replace by"} $first",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (!checkOn) Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Advanced", style = MaterialTheme.typography.bodyLarge)
                            Text("Due date, recurrence, and reminders", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = advanced, onCheckedChange = { advanced = it })
                    }

                    // A check-and-replace task (0.674.0) keeps only the reminders below.
                    if (advanced || checkOn) {
                        if (repeats && !checkOn) {
                            Labeled("First due") {
                                Box(
                                    Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                                        .clickable { showDate = true }.padding(horizontal = 14.dp, vertical = 12.dp),
                                ) {
                                    Text(dueLabel, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                        }
                        if (!repeats && !checkOn) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Due date", style = MaterialTheme.typography.bodyLarge)
                                Text("Optional \u2014 otherwise it's due today", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = hasDue, onCheckedChange = { hasDue = it })
                        }
                        if (hasDue) {
                            Box(
                                Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                                    .clickable { showDate = true }.padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                Text(dueLabel, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                        }

                        if (!checkOn) Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Repeat", style = MaterialTheme.typography.bodyLarge)
                                Text("Make this a recurring task", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = repeats, onCheckedChange = { on ->
                                repeats = on
                                // The due date already picked becomes the first due date.
                                if (on && !hasDue) dueDate = LocalDate.now().toString()
                            })
                        }

                        if (repeats && !checkOn) {
                            val presets = listOf("DAILY", "WEEKLY", "MONTHLY", "YEARLY").map { f ->
                                f to taskRecurLabel(freq = f, interval = 1, byday = emptyList(), startISO = dueDate)
                            }
                            RollPicker(
                                "Repeats",
                                taskRecurLabel(freq = outFreq, interval = outInterval, byday = outByday, startISO = dueDate),
                                presets + ("CUSTOM" to "Custom\u2026"),
                                { if (it == "CUSTOM") showCustom = true else repeatChoice = it },
                                !ui.busy,
                                Modifier.fillMaxWidth(),
                            )
                            RollPicker("Ends", endLabel(endMode), listOf("NEVER" to "Never", "COUNT" to "After a number of times", "UNTIL" to "On a date"), { endMode = it }, !ui.busy, Modifier.fillMaxWidth())
                            if (endMode == "COUNT") {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("After", style = MaterialTheme.typography.bodyLarge)
                                    Box(Modifier.width(72.dp)) {
                                        Field(count, { count = it.filter { c -> c.isDigit() }.take(3) }, "10")
                                    }
                                    Text("times", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (endMode == "UNTIL") {
                                Box(
                                    Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                                        .clickable { showUntil = true }.padding(horizontal = 14.dp, vertical = 12.dp),
                                ) {
                                    Text(untilLabel, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                        }

                        if (checkOn || repeats || hasDue) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Due time", style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "Optional \u2014 otherwise any time that day",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(checked = hasTime, onCheckedChange = { on ->
                                    // Reminders count from the due time or the day, so
                                    // switching changes what each one means: start over.
                                    if (on != hasTime) reminders = emptyList()
                                    hasTime = on
                                })
                            }
                            if (hasTime) {
                                Box(
                                    Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                                        .clickable { showDueTime = true }.padding(horizontal = 14.dp, vertical = 12.dp),
                                ) {
                                    Text(TimeFmt.clock(dueMin), style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                            Column {
                                Text(if (checkOn) "Reminders for each check" else "Reminders", style = MaterialTheme.typography.bodyLarge)
                                reminders.forEach { r ->
                                    val ok = TaskReminders.fits(r, outDueMinute, period)
                                    Row(
                                        Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Icon(KairosIcons.Bell, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(TaskReminders.label(r, outDueMinute), style = MaterialTheme.typography.bodyLarge)
                                            if (!ok) {
                                                Text("Too early for how often it repeats", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                        Box(Modifier.size(32.dp).clickable { reminders = reminders - r }, contentAlignment = Alignment.Center) {
                                            Text("\u2715", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                                if (reminders.size < TaskReminders.MAX) {
                                    Row(
                                        Modifier.fillMaxWidth().clickable { pickReminder = true }.padding(vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Icon(KairosIcons.Plus, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                        Text("Add reminder", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val wantReminders = checkOn || (advanced && (repeats || hasDue))
                    val sendMinute = if (wantReminders) outDueMinute else null
                    val sendReminders = if (wantReminders) reminders.filter { TaskReminders.fits(it, sendMinute, period) } else emptyList()
                    val recur = if (advanced && repeats) {
                        com.kairos.app.data.remote.dto.RecurRequest(
                            freq = outFreq,
                            interval = outInterval,
                            byday = outByday,
                            startDate = dueDate,
                            endMode = endMode,
                            maxCount = if (endMode == "COUNT") count.toIntOrNull() else null,
                            until = if (endMode == "UNTIL") until else "",
                            notifyMinutes = null,
                            dueMinute = sendMinute,
                            reminders = sendReminders,
                        )
                    } else {
                        null
                    }
                    val due = if (advanced && hasDue && !repeats) dueDate else null
                    // Its reminders go on every check (0.674.0).
                    val check = if (checkOn) com.kairos.app.data.remote.dto.CheckSpecDto(checks, replaceBy, lastReplaced, dueMinute = sendMinute, reminders = sendReminders) else null
                    if (editTaskId != null) {
                        scope.launch {
                            runCatching {
                                container.sessionRepository.updateTask(
                                    editTaskId, personId, title.trim(), due, if (check != null) null else recur, null,
                                    dueMinute = if (recur == null) sendMinute else null,
                                    reminders = if (recur == null) sendReminders else null,
                                    check = check,
                                )
                            }
                            com.kairos.app.data.notifications.NotificationWorker.enqueueOnce(context)
                            onClose()
                        }
                    } else {
                        vm.add(
                            personId, title.trim(), due, if (check != null) null else recur, null,
                            dueMinute = if (recur == null) sendMinute else null,
                            reminders = if (recur == null) sendReminders else null,
                            check = check,
                        ) {
                            if (sendReminders.isNotEmpty()) {
                                com.kairos.app.data.notifications.NotificationWorker.enqueueOnce(context)
                            }
                            onClose()
                        }
                    }
                },
                enabled = !ui.busy && personId.isNotBlank() && title.trim().length >= 2,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (editTaskId != null) "Save" else "Assign") }

            if (editTaskId != null) {
                TextButton(
                    onClick = { showDeleteConfirm = true },
                    enabled = !ui.busy,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Delete task", color = MaterialTheme.colorScheme.error) }
            }
        }

        if (showReplaced) {
            val st = rememberDatePickerState(
                initialSelectedDateMillis = runCatching { LocalDate.parse(lastReplaced).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }.getOrDefault(System.currentTimeMillis()),
            )
            DatePickerDialog(
                onDismissRequest = { showReplaced = false },
                confirmButton = {
                    TextButton(onClick = {
                        st.selectedDateMillis?.let { ms -> lastReplaced = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().format(ISO) }
                        showReplaced = false
                    }) { Text("OK") }
                },
                dismissButton = { TextButton(onClick = { showReplaced = false }) { Text("Cancel") } },
            ) { DatePicker(state = st) }
        }

        if (showDate) {
            val state = rememberDatePickerState(
                initialSelectedDateMillis = try {
                    LocalDate.parse(dueDate).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                } catch (_: Exception) {
                    System.currentTimeMillis()
                },
            )
            DatePickerDialog(
                onDismissRequest = { showDate = false },
                confirmButton = {
                    TextButton(onClick = {
                        state.selectedDateMillis?.let { ms ->
                            dueDate = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().format(ISO)
                        }
                        showDate = false
                    }) { Text("OK") }
                },
                dismissButton = { TextButton(onClick = { showDate = false }) { Text("Cancel") } },
            ) {
                DatePicker(state = state)
            }
        }

        if (showDueTime) {
            TaskTimePickerDialog(
                initialMin = dueMin,
                onConfirm = { dueMin = it; showDueTime = false },
                onDismiss = { showDueTime = false },
            )
        }

        if (pickReminder) {
            ReminderOverlay(onClose = { pickReminder = false }) {
                if (hasTime) {
                    TaskReminders.TIMED.filter { it !in reminders && TaskReminders.fits(it, dueMin, period) }.forEach { r ->
                        ReminderOption(TaskReminders.label(r, dueMin)) {
                            reminders = TaskReminders.add(reminders, r)
                            pickReminder = false
                        }
                    }
                    ReminderOption("Custom\u2026") {
                        pickReminder = false
                        customReminder = true
                    }
                } else {
                    TaskReminders.DAYS.filter { (days, _) -> period == null || days * 1440 < period }.forEach { (days, start) ->
                        val name = when (days) { 0 -> "On the day"; 1 -> "1 day before"; 7 -> "1 week before"; else -> "$days days before" }
                        ReminderOption("$name\u2026") {
                            pickReminder = false
                            dayPick = days to start
                        }
                    }
                }
            }
        }

        dayPick?.let { (days, start) ->
            TaskTimePickerDialog(
                initialMin = start,
                onConfirm = { m ->
                    val r = TaskReminders.dayReminder(days, m)
                    if (TaskReminders.fits(r, null, period)) reminders = TaskReminders.add(reminders, r)
                    dayPick = null
                },
                onDismiss = { dayPick = null },
            )
        }

        if (customReminder) {
            CustomReminderDialog(
                fits = { TaskReminders.fits(it, dueMin, period) },
                onAdd = { r -> reminders = TaskReminders.add(reminders, r); customReminder = false },
                onDismiss = { customReminder = false },
            )
        }

        if (showDeleteConfirm && editTaskId != null) {
            AnimatedDialog(
                onDismissRequest = { showDeleteConfirm = false },
                title = "Delete this task?",
                confirmButton = {
                    TextButton(onClick = {
                        showDeleteConfirm = false
                        scope.launch {
                            runCatching { container.sessionRepository.deleteTask(editTaskId) }
                            com.kairos.app.data.notifications.NotificationWorker.enqueueOnce(context)
                            onClose()
                        }
                    }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
                },
            ) {
                Text(
                    if (repeats) "This removes the whole repeating series."
                    else "This removes the task.",
                )
            }
        }

        if (showCustom) {
            CustomRecurrenceDialog(
                freq = if (repeatChoice == "CUSTOM") freq else repeatChoice,
                interval = if (repeatChoice == "CUSTOM") interval else "1",
                byday = if (repeatChoice == "CUSTOM" && byday.isNotEmpty()) byday else setOf(startDow),
                endMode = endMode,
                count = count,
                untilLabel = untilLabel,
                onPickUntil = { showUntil = true },
                onDismiss = { showCustom = false },
                onDone = { f, n, days, end, c ->
                    freq = f
                    interval = n
                    byday = days
                    endMode = end
                    count = c
                    repeatChoice = "CUSTOM"
                    showCustom = false
                },
            )
        }

        if (showUntil) {
            val ustate = rememberDatePickerState(
                initialSelectedDateMillis = try {
                    LocalDate.parse(until).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                } catch (_: Exception) {
                    System.currentTimeMillis()
                },
            )
            DatePickerDialog(
                onDismissRequest = { showUntil = false },
                confirmButton = {
                    TextButton(onClick = {
                        ustate.selectedDateMillis?.let { ms ->
                            until = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().format(ISO)
                        }
                        showUntil = false
                    }) { Text("OK") }
                },
                dismissButton = { TextButton(onClick = { showUntil = false }) { Text("Cancel") } },
            ) {
                DatePicker(state = ustate)
            }
        }
    }
}

/** The "Add reminder" pick list, full screen like the event form's. */
@Composable
private fun ReminderOverlay(onClose: () -> Unit, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Dialog(
        onDismissRequest = onClose,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onClose) {
                        Icon(KairosIcons.ChevronLeft, contentDescription = "Back", tint = MaterialTheme.colorScheme.onSurface)
                    }
                    Text("Add reminder", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                }
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    content = content,
                )
            }
        }
    }
}

@Composable
private fun ReminderOption(label: String, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 14.dp),
    )
}

/** A reminder some amount before the due time: minutes, hours, days or weeks. */
@Composable
private fun CustomReminderDialog(fits: (Int) -> Boolean, onAdd: (Int) -> Unit, onDismiss: () -> Unit) {
    var amount by remember { mutableStateOf("30") }
    var unit by remember { mutableStateOf(1) }
    val minutes = amount.toIntOrNull()?.takeIf { it > 0 }?.let { (it * unit).coerceAtMost(40320) }
    val tooEarly = minutes != null && !fits(minutes)
    AnimatedDialog(
        onDismissRequest = onDismiss,
        title = "Custom reminder",
        confirmButton = {
            TextButton(onClick = { minutes?.let(onAdd) }, enabled = minutes != null && !tooEarly) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.width(88.dp)) {
                    Field(value = amount, onChange = { v -> amount = v.filter { it.isDigit() }.take(4) }, placeholder = "30")
                }
                Text("before it's due", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1 to "Minutes", 60 to "Hours", 1440 to "Days", 10080 to "Weeks").forEach { (mult, label) ->
                    val sel = unit == mult
                    Box(
                        Modifier
                            .weight(1f)
                            .border(1.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                            .background(if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(8.dp))
                            .clickable { unit = mult }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium, color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            if (tooEarly) {
                Text("Too early for how often it repeats", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun TaskTimePickerDialog(initialMin: Int, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    val state = androidx.compose.material3.rememberTimePickerState(
        initialHour = initialMin / 60,
        initialMinute = initialMin % 60,
        is24Hour = TimeFmt.military,
    )
    com.kairos.app.ui.common.AnimatedDialog(onDismissRequest = onDismiss) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                androidx.compose.material3.TimePicker(state = state)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) { Text("OK") }
                }
            }
    }
}

private val WEEKDAYS = listOf(
    "SU" to "Su", "MO" to "Mo", "TU" to "Tu", "WE" to "We", "TH" to "Th", "FR" to "Fr", "SA" to "Sa",
)

private fun dowCode(d: java.time.DayOfWeek): String =
    listOf("MO", "TU", "WE", "TH", "FR", "SA", "SU")[d.value - 1]

private val DAY_SHORT = mapOf("SU" to "Sun", "MO" to "Mon", "TU" to "Tue", "WE" to "Wed", "TH" to "Thu", "FR" to "Fri", "SA" to "Sat")
private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

private fun ordinal(n: Int): String {
    val s = if (n % 100 in 11..13) "th" else when (n % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }
    return "$n$s"
}

/** The web's recurLabel: "Every 90 days", "Weekly on Wed", "Monthly on the 30th", "Yearly on Jan 30". */
internal fun taskRecurLabel(freq: String, interval: Int, byday: List<String>, startISO: String): String {
    val n = interval.coerceAtLeast(1)
    val start = runCatching { LocalDate.parse(startISO) }.getOrNull() ?: LocalDate.now()
    return when (freq) {
        "DAILY" -> if (n > 1) "Every $n days" else "Daily"
        "MONTHLY" -> (if (n > 1) "Every $n months" else "Monthly") + " on the ${ordinal(start.dayOfMonth)}"
        "YEARLY" -> (if (n > 1) "Every $n years" else "Yearly") + " on ${MONTHS[start.monthValue - 1]} ${start.dayOfMonth}"
        else -> {
            val days = byday.ifEmpty { listOf(dowCode(start.dayOfWeek)) }.joinToString(", ") { DAY_SHORT[it] ?: it }
            (if (n > 1) "Every $n weeks" else "Weekly") + " on $days"
        }
    }
}

/** Custom recurrence (v0.478; a full screen, v0.479): repeats every N days,
 *  weeks, months or years, weekdays for weeks, and when it ends. Done keeps
 *  it; back drops it. */
@Composable
private fun CustomRecurrenceDialog(
    freq: String,
    interval: String,
    byday: Set<String>,
    endMode: String,
    count: String,
    untilLabel: String,
    onPickUntil: () -> Unit,
    onDismiss: () -> Unit,
    onDone: (freq: String, interval: String, byday: Set<String>, endMode: String, count: String) -> Unit,
) {
    var f by remember { mutableStateOf(freq) }
    var n by remember { mutableStateOf(interval) }
    var days by remember { mutableStateOf(byday) }
    var end by remember { mutableStateOf(endMode) }
    var c by remember { mutableStateOf(count) }
    val plural = (n.toIntOrNull() ?: 1) != 1
    val units = listOf("DAILY" to "day", "WEEKLY" to "week", "MONTHLY" to "month", "YEARLY" to "year")
    val done = {
        val num = (n.toIntOrNull() ?: 1).coerceIn(1, 999).toString()
        onDone(f, num, if (f == "WEEKLY") days else emptySet(), end, c)
    }
    Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(
                Modifier.fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) { Icon(KairosIcons.ArrowBack, contentDescription = "Back") }
                    Text(
                        "Custom recurrence",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = done) { Text("Done") }
                }
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("Repeats every", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Box(Modifier.width(80.dp)) {
                    Field(n, { n = it.filter { ch -> ch.isDigit() }.take(3) }, "1")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    units.forEach { (code, label) ->
                        val on = code == f
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                                .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { f = code }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                if (plural) "${label}s" else label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (f == "WEEKLY") {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        WEEKDAYS.forEach { (code, label) ->
                            val on = code in days
                            Box(
                                Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                                    .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { days = if (on) days - code else days + code }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(label, style = MaterialTheme.typography.labelSmall, color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                androidx.compose.material3.HorizontalDivider()
                Text("Ends", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.RadioButton(selected = end == "NEVER", onClick = { end = "NEVER" })
                    Text("Never")
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.RadioButton(selected = end == "UNTIL", onClick = { end = "UNTIL" })
                    Text("On")
                    Box(
                        Modifier.border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                            .clickable {
                                end = "UNTIL"
                                onPickUntil()
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(untilLabel, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.RadioButton(selected = end == "COUNT", onClick = { end = "COUNT" })
                    Text("After")
                    Box(Modifier.width(72.dp)) {
                        Field(c, { c = it.filter { ch -> ch.isDigit() }.take(3) }, "10")
                    }
                    Text(if ((c.toIntOrNull() ?: 1) == 1) "occurrence" else "occurrences")
                }
            }
            }
        }
    }
}

private fun endLabel(e: String) = when (e) { "COUNT" -> "After a number of times"; "UNTIL" -> "On a date"; else -> "Never" }

@Composable
private fun Labeled(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium)
        content()
    }
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, placeholder: String) {
    Box(
        Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        BasicTextField(
            value = value,
            onValueChange = onChange,
            keyboardOptions = SentenceCaps,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                inner()
            },
        )
    }
}
