package com.kairos.app.ui.home
import com.kairos.app.ui.common.dueDate
import com.kairos.app.ui.common.dueDateShort

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kairos.app.data.remote.dto.CategoryBarDto
import com.kairos.app.data.remote.dto.ChoreBadgeDto
import com.kairos.app.data.remote.dto.GetAheadChoreDto
import com.kairos.app.data.remote.dto.PersonDto
import com.kairos.app.data.remote.dto.ReadingProgressDto
import com.kairos.app.data.remote.dto.SchoolCardProgressDto
import com.kairos.app.data.remote.dto.TaskDto
import com.kairos.app.data.remote.dto.WorkoutBlocksDto
import com.kairos.app.data.remote.dto.WorkoutCardDto
import com.kairos.app.data.remote.dto.UpForGrabsDto
import com.kairos.app.ui.common.LogoMenuButton
import com.kairos.app.ui.common.AnimatedDialog
import com.kairos.app.ui.common.AttendanceIcon
import com.kairos.app.ui.common.AttendeesColumn
import com.kairos.app.ui.common.rememberContainer
import androidx.navigation.NavBackStackEntry
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.kairos.app.ui.character.CoopViewModel
import com.kairos.app.ui.nav.KairosIcons
import com.kairos.app.ui.nav.sectionFor
import com.kairos.app.ui.theme.KairosThemeState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    person: PersonDto,
    onOpenDrawer: () -> Unit,
    onLogWorkout: (String) -> Unit,
    onOpenMoney: () -> Unit = {},
    onAssignTask: () -> Unit = {},
    onOpenChores: () -> Unit = {},
    onOpenReading: () -> Unit = {},
    onOpenSchoolWork: () -> Unit = {},
    onOpenBibleToday: () -> Unit = {},
    onOpenCoop: () -> Unit = {},
    onOpenPrograms: () -> Unit = {},
    refreshKey: Int = 0,
    onOpenGroceries: () -> Unit = {},
    onOpenTasks: () -> Unit = {},
    /** 0.625: the Action items page. */
    onOpenActions: () -> Unit = {},
) {
    val container = rememberContainer()
    // "Start a workout program?" for someone with no plan and nothing logged
    // lately (server 0.611+). Its own small read; the card appears when it lands.
    var invite by remember { mutableStateOf(false) }
    val inviteScope = rememberCoroutineScope()
    LaunchedEffect(refreshKey) {
        invite = runCatching { container.sessionRepository.loadPrograms().invite }.getOrDefault(false)
    }
    val vm: HomeViewModel = viewModel(
        factory = viewModelFactory {
            initializer { HomeViewModel(container.sessionRepository, container.payloadCache) }
        },
    )
    // The family goal rides its own view-model rather than the dashboard payload.
    // It needs the progression read, which is the heaviest query on the server,
    // and the home screen must not wait on it: the card appears when it arrives.
    // Cache-backed, so it paints immediately on a return visit and offline.
    val coopVm: CoopViewModel = viewModel(
        factory = viewModelFactory {
            initializer { CoopViewModel(container.sessionRepository, container.payloadCache) }
        },
    )
    val ui by vm.ui.collectAsState()
    val coopUi by coopVm.ui.collectAsState()
    val snackbar = remember { SnackbarHostState() }

    // Load on first show (refreshKey starts at 0) and again whenever we return to
    // Home (AppRoot bumps refreshKey). The ViewModel does not load in init, so this
    // is the sole trigger — reliable under our drawer navigation.
    LaunchedEffect(refreshKey) {
        vm.load()
        coopVm.load()
    }

    LaunchedEffect(ui.actionError) {
        ui.actionError?.let {
            snackbar.showSnackbar(it)
            vm.clearActionError()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Home") },
                navigationIcon = { LogoMenuButton(onClick = onOpenDrawer) },
                actions = {
                    IconButton(onClick = onAssignTask) {
                        Icon(KairosIcons.Plus, contentDescription = "Assign a task")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { inner ->
        Box(
            Modifier
                .padding(inner)
                .fillMaxSize(),
        ) {
            when {
                ui.loading && ui.dashboard == null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                ui.dashboard == null -> ErrorState(ui.loadError, onRetry = vm::load)
                else -> DashboardContent(
                    person, ui, vm, onOpenMoney, onOpenChores, onOpenSchoolWork,
                    onLogWorkout, onOpenReading,
                    coopUi.data, coopUi.busy, coopVm::grant, onOpenCoop,
                    invite = invite,
                    onOpenPrograms = onOpenPrograms,
                    onOpenBibleToday = onOpenBibleToday,
                    onOpenGroceries = onOpenGroceries,
                    onOpenTasks = onOpenTasks,
                    onOpenActions = onOpenActions,
                    onAnswerInvite = { answer ->
                        invite = false
                        inviteScope.launch {
                            runCatching { container.sessionRepository.answerProgramInvite(answer) }
                        }
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DashboardContent(
    person: PersonDto,
    ui: HomeUiState,
    vm: HomeViewModel,
    onOpenMoney: () -> Unit = {},
    onOpenChores: () -> Unit = {},
    onOpenSchoolWork: () -> Unit = {},
    onLogWorkout: (String) -> Unit = {},
    onOpenReading: () -> Unit = {},
    coop: com.kairos.app.data.remote.dto.CoopDto? = null,
    coopBusy: Boolean = false,
    onCheckOffGoal: (String) -> Unit = {},
    onOpenCoop: () -> Unit = {},
    invite: Boolean = false,
    onOpenPrograms: () -> Unit = {},
    onAnswerInvite: (String) -> Unit = {},
    // Last, so the positional arguments before it still line up (0.604.2).
    onOpenBibleToday: () -> Unit = {},
    onOpenGroceries: () -> Unit = {},
    onOpenTasks: () -> Unit = {},
    onOpenActions: () -> Unit = {},
) {
    val d = ui.dashboard!!
    var scheduleDetail by remember { mutableStateOf<com.kairos.app.data.remote.dto.ScheduleItemDto?>(null) }
    // The Action items question open in the pop-up (0.606), by key.
    var asking by remember { mutableStateOf<String?>(null) }
    // The dashboard is computed per day on the server. When it can't be reached we
    // paint the last cached copy, which may be an earlier day — say so plainly
    // instead of letting yesterday pass for today. (Computed here: `remember` is
    // not legal inside the LazyColumn's LazyListScope.)
    val staleDay = remember(d.date) {
        runCatching {
            val shown = java.time.LocalDate.parse(d.date)
            if (shown == java.time.LocalDate.now()) null else shown
        }.getOrNull()
    }
    PullToRefreshBox(
        isRefreshing = ui.refreshing,
        onRefresh = vm::refresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // The greeting with the day's progress and a chip per area (v0.566).
            item(key = "header") { GreetingCard(name = person.name, dateISO = d.date, bars = d.categories, holiday = d.holiday) }

            if (staleDay != null) {
                item(key = "stale-day") { StaleDayNotice(staleDay) }
            }

            // Money, the sport questions and the rest now live in the Action
            // items tile (0.606), first among the tiles.

            // Overdue ("carried over") work now sits under its own category —
            // oldest first, above today's items — instead of one lumped list.
            run {
                val catOrder = LinkedHashSet<String>()
                d.groups.forEach { catOrder.add(it.category) }
                d.overdue.forEach { catOrder.add(it.category) }
                if (d.personalReading != null) catOrder.add("BIBLE")
                if (d.workoutOverdue > 0 || d.workoutRest != null) catOrder.add("EXERCISE")
                // 0.640: books without a goal keep the tile too.
                if (d.reading.isNotEmpty() || d.readingBooks.isNotEmpty()) catOrder.add("READING")
                if (d.getAhead.isNotEmpty()) catOrder.add("CHORE")
                if (d.alwaysOpen.isNotEmpty()) catOrder.add("CHORE")
                if (d.upForGrabs.isNotEmpty()) catOrder.add("CHORE")
                if (d.choresDoneToday > 0) catOrder.add("CHORE")
                if (d.upcomingTasks.isNotEmpty()) catOrder.add("OTHER")
                if (d.workoutPause != null) catOrder.add("EXERCISE")

                // Fixed order, matching the web dashboard: Bible reading, Chores,
                // School, Workouts, then anything else (in its arrival order).
                val homeOrder =
                    listOf("BIBLE", "READING", "CHORE", "SCHOOL", "EXERCISE", "WORK", "APPOINTMENT", "OTHER")
                // The areas as tiles (v0.566), two across, in the same order.
                val tiles = mutableListOf<@Composable (Modifier) -> Unit>()
                catOrder
                    .sortedBy { c ->
                        homeOrder.indexOf(c).let { if (it < 0) Int.MAX_VALUE else it }
                    }
                    .forEach { cat ->
                        when (cat) {
                            "READING" -> tiles.add { m -> ReadingHomeSection(d.reading, onOpenReading, modifier = m, books = d.readingBooks) }
                            "CHORE" -> tiles.add { m ->
                                WorkSummaryCard(
                                    title = "Chores",
                                    category = "CHORE",
                                    overdue = d.overdue.filter { it.category == "CHORE" },
                                    today = d.groups.firstOrNull { it.category == "CHORE" }?.items ?: emptyList(),
                                    getAheadCount = d.getAhead.size,
                                    upForGrabs = d.upForGrabs,
                                    badges = d.choreBadges,
                                    doneToday = d.choresDoneToday,
                                    onOpen = onOpenChores,
                                    modifier = m,
                                )
                            }
                            "SCHOOL" -> tiles.add { m ->
                                WorkSummaryCard(
                                    title = "School",
                                    category = "SCHOOL",
                                    overdue = d.overdue.filter { it.category == "SCHOOL" },
                                    today = d.groups.firstOrNull { it.category == "SCHOOL" }?.items ?: emptyList(),
                                    getAheadCount = 0,
                                    onOpen = onOpenSchoolWork,
                                    modifier = m,
                                )
                            }
                            "EXERCISE" -> tiles.add { m ->
                                WorkoutSummaryCard(
                                    today = d.groups.firstOrNull { it.category == "EXERCISE" }?.items ?: emptyList(),
                                    overdueCount = d.workoutOverdue,
                                    rest = d.workoutRest,
                                    extraLogged = d.workoutExtraLogged,
                                    remaining = d.workoutRemaining.orEmpty(),
                                    blocks = d.workoutBlocks,
                                    card = d.workoutCard,
                                    onOpen = { onLogWorkout(d.date) },
                                    modifier = m,
                                    paused = d.workoutPause,
                                )
                            }
                            // A summary tile (0.604): Today's reading is where it's ticked.
                            "BIBLE" -> tiles.add { m ->
                                BibleSummaryTile(
                                    overdue = d.overdue.filter { it.category == "BIBLE" },
                                    today = d.groups.firstOrNull { it.category == "BIBLE" }?.items ?: emptyList(),
                                    personal = d.personalReading,
                                    onOpen = onOpenBibleToday,
                                    modifier = m,
                                )
                            }
                            // Late, today, then upcoming (0.607).
                            "OTHER" -> tiles.add { m ->
                                TasksHomeTile(
                                    late = d.overdue.filter { it.category == "OTHER" }.sortedBy { it.dueDate },
                                    today = d.groups.firstOrNull { it.category == "OTHER" }?.items ?: emptyList(),
                                    upcoming = d.upcomingTasks,
                                    upcomingTotal = d.upcomingTaskCount,
                                    todayISO = d.date,
                                    onOpen = onOpenTasks,
                                    modifier = m,
                                )
                            }
                            else -> {
                                val group = d.groups.firstOrNull { it.category == cat }
                                val label = when (cat) {
                                    "BIBLE" -> "Bible"
                                    "WORK" -> "Tasks"
                                    else -> group?.label ?: labelForCategory(cat)
                                }
                                tiles.add { m ->
                                    TaskTile(
                                        category = cat,
                                        label = label,
                                        overdue = d.overdue.filter { it.category == cat }.sortedBy { it.dueDate },
                                        today = group?.items ?: emptyList(),
                                        personal = if (cat == "BIBLE") d.personalReading else null,
                                        busyIds = ui.busyIds,
                                        vm = vm,
                                        onLogWorkout = onLogWorkout,
                                        modifier = m,
                                    )
                                }
                            }
                        }
                    }
                // Action items go last (0.621), and are always there (0.625):
                // the page they open also holds Go shopping.
                tiles.add { m -> ActionItemsTile(d = d, onOpen = onOpenActions, modifier = m) }
                if (tiles.isNotEmpty()) {
                    item(key = "tiles") { TileGrid(tiles) }
                }
            }

            // One state at a time, as the server decides (card, v0.605): a tie,
            // an earned reward to plan, a planned one, a missed month, voting,
            // the month's winner, or done. No card when there's nothing to show.
            coop
                ?.takeIf { c -> c.card != null }
                ?.let { c ->
                    item(key = "family-goal") {
                        FamilyGoalCard(c, coopBusy, onCheckOffGoal, onOpenCoop)
                    }
                }


            if (invite) {
                item(key = "program-invite") {
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "Start a workout plan?",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                com.kairos.app.ui.workout.ProgramPill("Build my plan", filled = true, onClick = onOpenPrograms)
                                Text(
                                    "Not now",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.clickable { onAnswerInvite("later") }.padding(8.dp),
                                )
                                Text(
                                    "Don't ask again",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.clickable { onAnswerInvite("never") }.padding(8.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (d.overdue.isEmpty() && d.groups.isEmpty() && d.personalReading == null) {
                item(key = "empty") { EmptyDay() }
            }

            item(key = "schedule") {
                SectionBlock("Today's schedule", category = "APPOINTMENT", edge = false) {
                    if (d.schedule.isEmpty()) {
                        Text(
                            "Nothing scheduled today.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                        )
                    } else {
                        d.schedule.forEachIndexed { i, ev ->
                            if (i > 0) {
                                Box(
                                    Modifier.fillMaxWidth().height(1.dp)
                                        .background(MaterialTheme.colorScheme.outlineVariant),
                                )
                            }
                            ScheduleRow(ev) { scheduleDetail = ev }
                        }
                    }
                }
            }
        }
    }

    scheduleDetail?.let { ScheduleDetailDialog(it) { scheduleDetail = null } }
    asking?.let { key ->
        ActionAskDialog(
            d = d,
            key = key,
            ui = ui,
            vm = vm,
            onGo = { asking = it },
        )
    }
}

/** A centered detail popup for a home-dashboard schedule item — the same info
 *  as a calendar event's detail (everyone on it, time, location, notes). */
@Composable
private fun ScheduleDetailDialog(
    ev: com.kairos.app.data.remote.dto.ScheduleItemDto,
    onDismiss: () -> Unit,
) {
    AnimatedDialog(
        onDismissRequest = onDismiss,
        confirmButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Close") } },
    ) {
        androidx.compose.runtime.DisposableEffect(Unit) {
            com.kairos.app.data.diag.Breadcrumbs.drop("open ScheduleDetail")
            onDispose { com.kairos.app.data.diag.Breadcrumbs.drop("close ScheduleDetail") }
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(4.dp).height(20.dp).clip(RoundedCornerShape(2.dp)).background(parseScheduleColor(ev.color)))
                Spacer(Modifier.width(8.dp))
                Text(com.kairos.app.ui.common.rewardTitle(ev.title, ev.reward), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailLine("When", if (ev.allDay) "All day" else ev.timeLabel)
                if (ev.attendees.any { it.state.isNotBlank() }) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Who", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        ev.attendees.forEach { a ->
                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AttendanceIcon(a.state, Modifier.size(18.dp))
                                Text(a.name, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                } else if (ev.attendees.isNotEmpty()) {
                    DetailLine("Who", ev.attendees.joinToString("\n") { it.name })
                } else if (ev.ownerName.isNotBlank()) {
                    DetailLine("Who", ev.ownerName)
                }
                if (!ev.location.isNullOrBlank()) DetailLine("Where", ev.location!!)
                if (!ev.notes.isNullOrBlank()) DetailLine("Notes", ev.notes!!)
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

private fun sportDayLabel(iso: String): String = try {
    java.time.LocalDate.parse(iso)
        .dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault())
} catch (e: Exception) { "" }

/** Shown when Home is painting a cached day that isn't today — the server was
 *  unreachable, so there is no way to compute today's page on the phone. */
@Composable
private fun StaleDayNotice(shown: java.time.LocalDate) {
    val label = shown.format(java.time.format.DateTimeFormatter.ofPattern("EEEE, MMM d"))
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            KairosIcons.Clock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Text(
            "Showing $label \u2014 the server is unreachable, so today's page hasn't loaded. " +
                "Anything you tap is saved and sent when it's back.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}


private val ChoresGreen = Color(0xFF059669)

/** A compact home card for an interactive category (School work / Chores): a
 *  header + one-line summary that opens the full-screen detail on tap. */
@Composable
private fun WorkSummaryCard(
    title: String,
    category: String,
    overdue: List<TaskDto>,
    today: List<TaskDto>,
    getAheadCount: Int,
    upForGrabs: List<UpForGrabsDto> = emptyList(),
    badges: List<ChoreBadgeDto> = emptyList(),
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    /** Chores finished today, up-for-grabs included (server 0.904.5+). */
    doneToday: Int = 0,
) {
    val pendingOverdue = overdue.filter { it.status != "COMPLETE" }
    val pendingToday = today.filter { it.status != "COMPLETE" }
    // Only personally-assigned work blocks "Complete for today!" — an
    // always-open or up-for-grabs chore left undone doesn't.
    // ...unless one was finished anyway (0.662.4): an up-for-grabs chore done
    // on a day with nothing assigned turns it green too.
    val hadWork = overdue.isNotEmpty() || today.isNotEmpty() || doneToday > 0
    val completeForToday = pendingOverdue.isEmpty() && pendingToday.isEmpty() && hadWork
    val summary = buildList {
        if (pendingOverdue.isNotEmpty()) add("${pendingOverdue.size} overdue")
        if (pendingToday.isNotEmpty()) add("${pendingToday.size} today")
        if (pendingOverdue.isEmpty() && pendingToday.isEmpty() && getAheadCount > 0) add("$getAheadCount to get ahead")
    }.joinToString(" \u00b7 ").ifEmpty { "All caught up" }
    // A shared chore where I'm the one who did it longest ago (and the admin
    // hasn't left me off its Turn reminder) is called out, not left in the grey
    // line — the server decides who that is (furthestBehind).
    val myTurn = upForGrabs.filter { it.furthestBehind }
    val others = upForGrabs.filterNot { it.furthestBehind }

    // A tile (v0.566): green when done, red with a count when overdue.
    HomeTile(
        sectionKey = sectionKeyForCategory(category),
        label = title,
        state = when {
            completeForToday -> TileState.DONE
            pendingOverdue.isNotEmpty() -> TileState.OVERDUE
            else -> TileState.NORMAL
        },
        badge = pendingOverdue.size.takeIf { it > 0 }?.toString(),
        onClick = onOpen,
        modifier = modifier,
    ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (completeForToday) "All caught up" else summary,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (completeForToday) ChoresGreen else MaterialTheme.colorScheme.onSurface,
                    )
                    ChoreBadgesRow(badges)
                }
                // Your turn (red) and Up for grabs (amber), 0.610: the same
                // colors as the Chores page's cards.
                if (myTurn.isNotEmpty()) {
                    TileBox(edge = TileRed, text = MaterialTheme.colorScheme.error, label = "YOUR TURN", titles = myTurn.map { it.title }) {
                        Box(Modifier.size(12.dp).clip(CircleShape).background(TileRed), contentAlignment = Alignment.Center) {
                            Text("!", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 8.sp)
                        }
                    }
                }
                if (myTurn.isNotEmpty() && others.isNotEmpty()) {
                    // Only one box fits the tile (0.621): the rest as a count.
                    Text(
                        "${others.size} up for grabs",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = UfgAmberText,
                    )
                } else if (others.isNotEmpty()) {
                    TileBox(edge = UfgAmber, text = UfgAmberText, label = "UP FOR GRABS", titles = others.map { it.title }) {
                        Icon(KairosIcons.Hand, contentDescription = null, tint = UfgAmberText, modifier = Modifier.size(12.dp))
                    }
                }
    }
}

/** A labeled box on the Chores tile: a colored bar, a label, the first chore
 *  and "+N more". */
@Composable
private fun TileBox(edge: Color, text: Color, label: String, titles: List<String>, leading: @Composable () -> Unit) {
    Row(
        Modifier
            .padding(top = 4.dp)
            .fillMaxWidth()
            .height(androidx.compose.foundation.layout.IntrinsicSize.Min)
            .clip(RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp))
            .background(edge.copy(alpha = 0.10f)),
    ) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(edge))
        Column(Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                leading()
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 13.sp),
                    fontWeight = FontWeight.Bold,
                    color = text,
                )
            }
            Text(
                titles.first() + if (titles.size > 1) " +${titles.size - 1} more" else "",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val UfgAmber = Color(0xFFF59E0B)
private val UfgAmberText = Color(0xFFB45309)

/** Every home card is at least this tall (v0.458): the workout card's size
 *  (v0.436), so Chores, School, Workouts, Reading and the rest line up. */
private val HOME_CARD_MIN = 64.dp

@Composable
private fun WorkoutSummaryCard(
    today: List<TaskDto>,
    overdueCount: Int,
    rest: String? = null,
    extraLogged: Boolean = false,
    /** Started and not finished (v0.516): what's left, in place of the names. */
    remaining: List<String> = emptyList(),
    /** Two or more workouts today (v0.540): "1 of 2 workouts"; a skipped one counts. */
    blocks: WorkoutBlocksDto? = null,
    /** Two or more workouts (server 0.798+): each by name, and the plan's kinds. */
    card: WorkoutCardDto? = null,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    /** A paused day (0.609.0): grey tile, pause badge, until when and why. */
    paused: com.kairos.app.data.remote.dto.WorkoutPauseTileDto? = null,
) {
    if (paused != null && today.isEmpty() && blocks == null) {
        HomeTile(sectionKey = "workouts", label = "Workouts", state = TileState.PAUSED, onClick = onOpen, modifier = modifier) {
            Text(paused.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            paused.note?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        return
    }
    // A rest day reads "Rest day!" (v0.460): the plan's Rest, or Rest / skip
    // pressed. A skipped day where something else got done (a game, another
    // workout) reads "Complete for today!" instead.
    val restDay = blocks == null && rest != null && !(rest == "skipped" && extraLogged)
    val todayNames = if (rest != null) emptyList() else today.filter { it.status != "COMPLETE" }.map { it.title }
    // What else the day holds, under the title (server 0.628+): conditioning,
    // cardio, a game on the calendar ("Hockey game 7:30 PM").
    val extras = today.mapNotNull { it.subtitle?.takeIf { s -> s.isNotBlank() } }.distinct()
    val hadWork = today.isNotEmpty() || overdueCount > 0
    val completeForToday =
        if (blocks != null) {
            blocks.done >= blocks.total && overdueCount == 0
        } else {
            !restDay && todayNames.isEmpty() && overdueCount == 0 && (hadWork || (rest == "skipped" && extraLogged))
        }
    val blocksLine: @Composable () -> Unit = {
        if (blocks != null && blocks.total >= 2) {
            Text(
                "${blocks.done} of ${blocks.total} workouts",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    // A tile (v0.566): green when done, red with a count when overdue.
    HomeTile(
        sectionKey = "workouts",
        label = "Workouts",
        state = when {
            completeForToday -> TileState.DONE
            overdueCount > 0 -> TileState.OVERDUE
            else -> TileState.NORMAL
        },
        badge = overdueCount.takeIf { it > 0 }?.toString(),
        onClick = onOpen,
        modifier = modifier,
    ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (restDay) {
                        Text(
                            "Rest day",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (overdueCount > 0) {
                            Text(
                                "$overdueCount overdue",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    } else if (card != null && card.items.size >= 2) {
                        blocksLine()
                        // Each workout on its own line (v0.574), a ring before it
                        // (a check once done). 0.621, for the fixed tile size: two fit,
                        // only the first with its detail line; past that, one and "+N more".
                        val shown = if (card.items.size > 2) card.items.take(1) else card.items
                        shown.forEachIndexed { i, item -> WorkoutNameLine(name = item.name, done = item.done, detail = if (i == 0) item.detail else null, inProgress = remaining.isNotEmpty(), skipped = item.skipped) }
                        if (card.items.size > 2) {
                            Text(
                                "+${card.items.size - 1} more",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        // Older servers send no detail: the kinds go at the end.
                        if (card.kinds.isNotEmpty() && card.items.none { it.detail != null }) {
                            Text(
                                card.kinds.joinToString(" \u00b7 "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (overdueCount > 0) {
                            Text(
                                "$overdueCount overdue",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    } else if (completeForToday) {
                        Text(
                            "Complete for today!",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = ChoresGreen,
                        )
                    } else if (remaining.isNotEmpty()) {
                        // Started, not finished (v0.581): the workout and "In
                        // progress" in italics, not its remaining parts.
                        blocksLine()
                        val one = todayNames.singleOrNull()
                        Text(
                            one?.substringAfter(" \u00b7 ") ?: todayNames.firstOrNull() ?: "Workout",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "In progress",
                            style = MaterialTheme.typography.labelSmall,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (overdueCount > 0) {
                            Text(
                                "$overdueCount overdue",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    } else {
                        blocksLine()
                        val one = todayNames.singleOrNull()
                        if (one != null && one.contains(" \u00b7 ")) {
                            // One workout (v0.568): its lifts as the line ("Bench press"),
                            // the program under it with the day's extras ("5/3/1 · Rowing").
                            Text(
                                one.substringAfter(" \u00b7 "),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                (listOf(one.substringBefore(" \u00b7 ")) + extras).joinToString(" \u00b7 "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            // Today's workout names, up to two per line, "·"-separated.
                            todayNames.chunked(2).forEach { pair ->
                                Text(
                                    pair.joinToString(" \u00b7 "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        if (todayNames.isEmpty() && overdueCount == 0 && blocks == null) {
                            Text(
                                "No workout today",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (one == null || !one.contains(" \u00b7 ")) extras.forEach { line ->
                            Text(
                                line,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        // Overdue on its own line, in red.
                        if (overdueCount > 0) {
                            Text(
                                "$overdueCount overdue",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
    }
}

/**
 * One workout on the home tile (v0.574): a tiny bullet and the name, both
 * green once done (v0.581), and its details under the name, lined up with it;
 * "In progress" in italics there while it's started and not done.
 */
@Composable
private fun WorkoutNameLine(name: String, done: Boolean, detail: String?, inProgress: Boolean, skipped: Boolean = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier
                .padding(top = 9.dp)
                .size(3.dp)
                .clip(CircleShape)
                .background(
                    // Skipped reads grey even though it counts (0.641.1), never green.
                    if (done && !skipped) ChoresGreen
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (skipped) 0.3f else 0.5f),
                ),
        )
        Column {
            // Didn't play (v0.582): greyed out, still listed.
            Text(
                name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = when {
                    skipped -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                    done -> ChoresGreen
                    else -> MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail != null) {
                val started = inProgress && !done
                Text(
                    if (started) "In progress" else detail,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 13.sp),
                    fontStyle = if (started) androidx.compose.ui.text.font.FontStyle.Italic else null,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ReadingHomeSection(
    reading: List<ReadingProgressDto>,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    /** Books without a goal (0.640): a grey bar, how far through. After the goal books. */
    books: List<com.kairos.app.data.remote.dto.ReadingBookDto> = emptyList(),
) {
    // A tile (v0.566): its books with their bars; behind is the red %.
    HomeTile(
        sectionKey = "reading",
        label = "Reading",
        state = TileState.NORMAL,
        onClick = onOpen,
        modifier = modifier,
    ) {
                // Each book: the full title, then its bar and how far to the goal
                // (0.592.3) — red, with what's left, once a goal date is missed.
                // Two books fit the tile (0.621); past that, one and "+N more".
                val total = reading.size + books.size
                val shownBooks = if (total > 2) reading.take(1) else reading
                val shownPlain = if (total > 2) books.take(1 - shownBooks.size) else books
                shownBooks.forEach { r ->
                    val p = r.pace
                    // Red only once a goal's date passed short of it (0.592.2).
                    val late = p?.missedDue != null
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            r.title,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.weight(1f)) {
                                if (p != null) PaceBar(barPct = p.barPct, late = late) else ReadingBar(r.pct, r.behind)
                            }
                            Text(
                                // 0.604.4: the % of this goal read (the owner wants the
                                // % whenever it isn't behind); once a goal date is
                                // missed, how far behind, in red. Pages a day lives on
                                // the Reading page.
                                when {
                                    p == null -> "${kotlin.math.abs(r.pct)}%"
                                    late -> "${p.behind} behind"
                                    else -> "${p.barPct}%"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (late || (p == null && r.behind)) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                // A fixed width (v0.570), so every book's bar is the same length.
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                modifier = Modifier.width(64.dp),
                            )
                        }
                    }
                }
                shownPlain.forEach { b ->
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            b.title,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(999.dp))
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)),
                            ) {
                                Box(
                                    Modifier.fillMaxWidth(b.pct.coerceIn(0, 100) / 100f).fillMaxHeight().clip(RoundedCornerShape(999.dp))
                                        .background(MaterialTheme.colorScheme.onSurfaceVariant),
                                )
                            }
                            Text(
                                "${b.pct}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                modifier = Modifier.width(64.dp),
                            )
                        }
                    }
                }
                if (total > 2) {
                    Text(
                        "+${total - 1} more",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
    }
}

/** A goal's bar (0.591): the way to the goal's page (0.592.2: no tick). */
@Composable
internal fun PaceBar(barPct: Int, late: Boolean, thick: Boolean = false) {
    val h = if (thick) 10.dp else 6.dp
    Box(
        Modifier.fillMaxWidth().height(h).clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)),
    ) {
        Box(
            Modifier.fillMaxWidth(barPct.coerceIn(0, 100) / 100f).fillMaxHeight().clip(RoundedCornerShape(999.dp))
                .background(if (late) MaterialTheme.colorScheme.error else KairosThemeState.accent),
        )
    }
}

/** "Nov 30, 2026" from an ISO date (0.605.1; was "Nov 30"). */
internal fun shortMonthDay(iso: String): String = dueDate(iso)

@Composable
private fun ReadingBar(pct: Int, behind: Boolean) {
    Box(
        Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)),
    ) {
        val frac = (if (behind) kotlin.math.abs(pct) else pct).coerceIn(0, 100) / 100f
        Box(
            Modifier.fillMaxWidth(frac).fillMaxHeight().clip(RoundedCornerShape(999.dp))
                .background(if (behind) MaterialTheme.colorScheme.error else KairosThemeState.accent),
        )
    }
}

private data class ChoreBadgeSpec(val icon: androidx.compose.ui.graphics.vector.ImageVector, val color: Color, val label: String)

private val CHORE_BADGE_ICONS: Map<String, ChoreBadgeSpec> = mapOf(
    "grass" to ChoreBadgeSpec(KairosIcons.Grass, Color(0xFF16A34A), "Grass"),
    "water" to ChoreBadgeSpec(KairosIcons.Water, Color(0xFF2563EB), "Water"),
)

/** Inline badges after the Chores summary line: one tinted glyph per icon done
 *  today, with \u00d7N for always-open repeats. Unknown icons are skipped. */
@Composable
private fun ChoreBadgesRow(badges: List<ChoreBadgeDto>) {
    val shown = badges.filter { CHORE_BADGE_ICONS.containsKey(it.icon) }
    if (shown.isEmpty()) return
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        shown.forEach { b ->
            val spec = CHORE_BADGE_ICONS.getValue(b.icon)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(spec.icon, contentDescription = spec.label, tint = spec.color, modifier = Modifier.size(16.dp))
                if (b.count > 1) {
                    Text(
                        "\u00d7${b.count}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = spec.color,
                    )
                }
            }
        }
    }
}

/** Full-screen interactive Chores detail (Overdue / Today / Get ahead / Always
 *  open). Shares the home's ViewModel via [parentEntry] so completions here
 *  update the home behind it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChoresDetailScreen(parentEntry: NavBackStackEntry?, onBack: () -> Unit, onOpenAll: () -> Unit = {}) {
    val container = rememberContainer()
    val owner = parentEntry ?: LocalViewModelStoreOwner.current
    if (owner == null) {
        // Should not happen inside a NavHost, but never leave a blank surface —
        // show a recoverable scaffold instead of a white screen.
        WorkDetailScaffold("Chores", KairosIcons.Chores, sectionFor("chores").color, onBack) {
            Text(
                "Couldn't open this screen. Go back and try again.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    val vm: HomeViewModel = viewModel(
        viewModelStoreOwner = owner,
        factory = viewModelFactory { initializer { HomeViewModel(container.sessionRepository, container.payloadCache) } },
    )
    val ui by vm.ui.collectAsState()
    val d = ui.dashboard
    // Late work has its own page (v0.576), opened from the Late card.
    val color = sectionFor("chores").color

    // Today's reading's style (0.608): Today with late chores inside it, then
    // Always open, Up for grabs and Get ahead, each its own card.
    WorkDetailScaffold("Chores", KairosIcons.Chores, color, onBack) {
        if (d == null) {
            Text("Loading\u2026", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            val late = d.overdue.filter { it.category == "CHORE" && it.status != "COMPLETE" }.sortedBy { it.dueDate }
            val today = d.groups.firstOrNull { it.category == "CHORE" }?.items ?: emptyList()
            val open = (late + today).count { it.status != "COMPLETE" && !it.stale }
            CheckTodayLine(allDone = today.isNotEmpty() && open == 0)

            if (today.isNotEmpty() || late.isNotEmpty()) {
                CheckCard("Today", color) {
                    today.forEach { t -> ChoreCheckRow(t, ui.busyIds, vm, isLate = false) }
                    if (today.isEmpty()) {
                        Text("Nothing new today.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
                    }
                    if (late.isNotEmpty()) {
                        CatchUpBox(late.size, "chore", "chores") {
                            late.forEachIndexed { i, t ->
                                if (i > 0) CatchUpDivider()
                                ChoreCheckRow(t, ui.busyIds, vm, isLate = true)
                            }
                        }
                    }
                }
            }
            if (d.alwaysOpen.isNotEmpty()) {
                CheckCard("Always open", color) {
                    d.alwaysOpen.forEach { c ->
                        val wait = c.readyAtMs != null && c.readyAtMs > System.currentTimeMillis()
                        CheckRow(
                            title = c.title,
                            sub = if (wait) "Not back yet" else null,
                            done = false,
                            enabled = !ui.busyIds.contains("always-${c.id}") && !wait,
                            onTap = { vm.completeAlwaysOpen(c.id) },
                            big = true,
                            count = c.myCount,
                            countColor = c.icon?.let { CHORE_BADGE_ICONS[it]?.color } ?: color,
                        )
                    }
                }
            }
            // Your turn (red) and Up for grabs (amber), 0.610; one tap claims
            // and completes, as the Done button did.
            val turn = d.upForGrabs.filter { it.isShared && it.furthestBehind }
            val grabs = d.upForGrabs.filterNot { it.isShared && it.furthestBehind }
            if (turn.isNotEmpty()) {
                CheckCard("Your turn", color, tone = CheckTone.TURN) {
                    turn.forEach { g -> GrabRow(g, mine = true, busy = ui.busyIds.contains("claim-${g.id}"), vm = vm) }
                }
            }
            if (grabs.isNotEmpty()) {
                CheckCard("Up for grabs", color, tone = CheckTone.GRABS) {
                    grabs.forEach { g -> GrabRow(g, mine = false, busy = ui.busyIds.contains("claim-${g.id}"), vm = vm) }
                }
            }
            if (d.getAhead.isNotEmpty()) {
                CheckCard("Get ahead", color) {
                    d.getAhead.forEach { c -> ChoreAheadRow(c, ui.busyIds.contains(c.taskId), vm) }
                }
            }
            if (late.isEmpty() && today.isEmpty() && d.getAhead.isEmpty() && d.alwaysOpen.isEmpty() && d.upForGrabs.isEmpty()) {
                Text("No chores right now.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            CheckMoreLink("All chores", onOpenAll)
        }
    }
}

private val BonusOrange = Color(0xFFEA580C)

private fun formatBonus(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else v.toString()

@Composable
private fun ChoreCheckRow(task: TaskDto, busyIds: Set<String>, vm: HomeViewModel, isLate: Boolean) {
    val done = task.status == "COMPLETE"
    CheckRow(
        title = task.title,
        sub = when {
            task.stale -> "Expired"
            isLate -> dueDateShortLabel(task.dueDate)
            else -> null
        },
        done = done,
        enabled = !busyIds.contains(task.id) && task.completable,
        onTap = { vm.toggle(task.id, done) },
        big = !isLate,
        late = isLate,
    )
}

private fun dueDateShortLabel(iso: String): String = com.kairos.app.ui.common.dueDateShort(iso)

@Composable
private fun ChoreAheadRow(chore: GetAheadChoreDto, busy: Boolean, vm: HomeViewModel) {
    CheckActionRow(
        title = chore.title,
        sub = "Due ${homeShortDate(chore.dueDateISO)}",
        button = "Do it now",
        enabled = !busy,
        onClick = { vm.toggle(chore.taskId, false) },
    ) {
        if (chore.bonus > 0) {
            Icon(KairosIcons.Flame, contentDescription = null, tint = BonusOrange, modifier = Modifier.size(16.dp))
            Text("+${formatBonus(chore.bonus)}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = BonusOrange)
        }
    }
}

@Composable
private fun GrabRow(item: UpForGrabsDto, mine: Boolean, busy: Boolean, vm: HomeViewModel) {
    val days = item.lastDoneISO?.let { iso ->
        runCatching { java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.parse(iso), java.time.LocalDate.now()) }.getOrNull()
    }
    val ago = days?.let { if (it <= 0L) "today" else if (it == 1L) "1 day ago" else "$it days ago" }
    var sub = when {
        mine -> if (ago != null) "You last did it $ago, longer than anyone else" else "You've never done it"
        item.isShared -> if (ago != null) "Shared \u00b7 you last did it $ago" else "Shared \u00b7 you've never done it"
        else -> "Released by ${item.releasedByName}"
    }
    if (item.isOverdue) sub += " \u00b7 due ${homeShortDate(item.dueDate)}"
    CheckRow(
        title = item.title,
        sub = sub,
        done = false,
        enabled = !busy,
        onTap = { vm.claimChore(item.id) },
        big = true,
        late = item.isOverdue,
    )
}

/** Full-screen interactive School work detail (Overdue / Today) for the person's
 *  own school work. Progress lives on the School tab (informational). */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SchoolWorkDetailScreen(parentEntry: NavBackStackEntry?, onBack: () -> Unit, onAdd: () -> Unit = {}) {
    val container = rememberContainer()
    val owner = parentEntry ?: LocalViewModelStoreOwner.current
    if (owner == null) {
        // Should not happen inside a NavHost, but never leave a blank surface —
        // show a recoverable scaffold instead of a white screen.
        WorkDetailScaffold(
            title = "School",
            icon = KairosIcons.School,
            iconColor = Color(0xFF4F46E5),
            onBack = onBack,
        ) {
            Text(
                "Couldn't open this screen. Go back and try again.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    val vm: HomeViewModel = viewModel(
        viewModelStoreOwner = owner,
        factory = viewModelFactory { initializer { HomeViewModel(container.sessionRepository, container.payloadCache) } },
    )
    val ui by vm.ui.collectAsState()
    val d = ui.dashboard
    var extraSubject by remember { mutableStateOf<String?>(null) }
    // Late work has its own page (v0.576), opened from the Late card, with the
    // classes to filter by.
    var showLate by remember { mutableStateOf(false) }
    val lateSchool = d?.overdue?.filter { it.category == "SCHOOL" }?.sortedBy { it.dueDate }.orEmpty()
    if (showLate && lateSchool.isNotEmpty()) {
        androidx.activity.compose.BackHandler { showLate = false }
        LateWorkPage(
            items = lateSchool,
            groupOf = { schoolClassOf(it) },
            onBack = { showLate = false },
        ) { t -> SchoolCheckRow(t, ui.busyIds.contains(t.id), vm) }
        return
    }

    WorkDetailScaffold(
        title = "School",
        icon = KairosIcons.School,
        iconColor = Color(0xFF4F46E5),
        onBack = onBack,
        actions = {
            IconButton(onClick = onAdd) { Icon(KairosIcons.Plus, contentDescription = "Add assignment or test") }
        },
    ) {
        if (d == null) {
            Text("Loading\u2026", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            val school = d.school
            val overdue = d.overdue.filter { it.category == "SCHOOL" }.sortedBy { it.dueDate }
            val today = d.groups.firstOrNull { it.category == "SCHOOL" }?.items ?: emptyList()
            val pending = overdue.count { it.status != "COMPLETE" } + today.count { it.status != "COMPLETE" }

            if (school?.targetISO != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("School year ends ", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(homeShortDate(school.targetISO), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = KairosThemeState.accent)
                }
            }
            if (pending == 0 && (overdue.isNotEmpty() || today.isNotEmpty())) {
                Text("Complete for today!", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ChoresGreen)
            }
            LateCard(items = overdue, groups = overdue.map { schoolClassOf(it) }) { showLate = true }
            if (today.isNotEmpty()) {
                DetailSection("Today") {
                    today.forEachIndexed { i, t ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SchoolCheckRow(t, ui.busyIds.contains(t.id), vm)
                    }
                }
            }
            if (school?.progress?.isNotEmpty() == true) {
                DetailSection("Progress") {
                    school.progress.forEachIndexed { i, pr ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SchoolProgressRow(pr)
                    }
                }
            }
            if (school?.getAhead?.isNotEmpty() == true) {
                DetailSection("Do some extra work") {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Pick a subject to pull its next lesson into today \u2014 do a little extra to finish on time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            school.getAhead.forEach { sub ->
                                OutlinedButton(onClick = { extraSubject = sub.subject }, enabled = sub.items.isNotEmpty()) {
                                    Text(sub.subject)
                                }
                            }
                        }
                    }
                }
            }
            if (overdue.isEmpty() && today.isEmpty() && school?.progress.isNullOrEmpty() && school?.getAhead.isNullOrEmpty()) {
                Text("No school work due.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // "Do some extra work" pop-up: the subject's next lesson with Add to
            // today / Subjects, mirroring the web. It advances (or closes) as the
            // dashboard refreshes after adding.
            extraSubject?.let { subjName ->
                val sub = school?.getAhead?.firstOrNull { it.subject == subjName }
                val item = sub?.items?.firstOrNull()
                if (item == null) {
                    LaunchedEffect(subjName) { extraSubject = null }
                } else {
                    val busy = ui.busyIds.contains("add-${item.taskId}")
                    com.kairos.app.ui.common.AnimatedDialog(onDismissRequest = { extraSubject = null }, title = subjName) {
                        androidx.compose.runtime.DisposableEffect(Unit) {
                            com.kairos.app.data.diag.Breadcrumbs.drop("open SchoolExtraWork")
                            onDispose { com.kairos.app.data.diag.Breadcrumbs.drop("close SchoolExtraWork") }
                        }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(item.title, style = MaterialTheme.typography.bodyLarge)
                                Text("due ${homeShortDate(item.dueISO)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(10.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { extraSubject = null }, modifier = Modifier.weight(1f)) { Text("Subjects") }
                                    Button(onClick = { vm.addSchoolToToday(item.taskId) }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Add to today") }
                                }
                            }
                    }
                }
            }
        }
    }
}

/** Section label + a bordered white card holding the rows (dividers between). */
@Composable
private fun DetailSection(label: String, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedCard(Modifier.fillMaxWidth()) { Column(Modifier.fillMaxWidth(), content = content) }
    }
}

/** A school row's class: the first part of its subtitle, else its title. */
private fun schoolClassOf(task: TaskDto): String =
    (task.subtitle ?: "").split(" \u00b7 ").firstOrNull()?.takeIf { it.isNotBlank() } ?: task.title

/**
 * Late work at the top of an area page (v0.576): red, with the count, how far
 * back it goes and what it's in. Tap it for the Late page. Nothing still
 * late, no card.
 */
@Composable
private fun LateCard(items: List<TaskDto>, groups: List<String>, onClick: () -> Unit) {
    val open = items.filter { it.status != "COMPLETE" }
    if (open.isEmpty()) return
    val red = MaterialTheme.colorScheme.error
    val oldest = open.minOf { it.dueDate }
    val names = groups.filterIndexed { i, _ -> items[i].status != "COMPLETE" }.distinct()
    val what = names.take(3).joinToString(", ") + if (names.size > 3) " +${names.size - 3}" else ""
    androidx.compose.material3.Card(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.5.dp, red.copy(alpha = 0.45f)),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(red),
                contentAlignment = Alignment.Center,
            ) {
                Text("${open.size}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color.White)
            }
            Column(Modifier.weight(1f)) {
                Text("Late work", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = red)
                Text(
                    "Oldest from ${homeShortDate(oldest)}" + if (what.isNotBlank()) " \u00b7 $what" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(KairosIcons.ChevronRight, contentDescription = "Open late work", tint = red, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * The Late page (v0.576): every late item, oldest first, filtered by class
 * when [groupOf] gives one. Checking one off leaves it in place until the
 * next refresh, so the list doesn't jump under a finger.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LateWorkPage(
    items: List<TaskDto>,
    groupOf: (TaskDto) -> String?,
    onBack: () -> Unit,
    row: @Composable (TaskDto) -> Unit,
) {
    val red = MaterialTheme.colorScheme.error
    val open = items.count { it.status != "COMPLETE" }
    val groups = items.mapNotNull(groupOf).groupingBy { it }.eachCount().entries.sortedByDescending { it.value }
    var filter by remember { mutableStateOf<String?>(null) }
    val shown = if (filter == null) items else items.filter { groupOf(it) == filter }
    WorkDetailScaffold(
        title = "Late work",
        icon = KairosIcons.Clock,
        iconColor = red,
        onBack = onBack,
        actions = {
            Text(
                "$open",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(end = 12.dp).clip(RoundedCornerShape(999.dp)).background(red).padding(horizontal = 10.dp, vertical = 2.dp),
            )
        },
    ) {
        if (groups.size > 1) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LateChip("All ${items.size}", filter == null) { filter = null }
                groups.forEach { (g, n) -> LateChip("$g $n", filter == g) { filter = g } }
            }
        }
        DetailSection("Oldest first") {
            shown.forEachIndexed { i, t ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                row(t)
            }
        }
    }
}

@Composable
private fun LateChip(label: String, on: Boolean, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = if (on) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surface)
            .border(1.dp, if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun SchoolCheckRow(task: TaskDto, busy: Boolean, vm: HomeViewModel) {
    val done = task.status == "COMPLETE"
    val enabled = !busy && task.completable
    val parts = (task.subtitle ?: "").split(" \u00b7 ")
    val className = parts.firstOrNull()?.takeIf { it.isNotBlank() } ?: task.title
    val detail = (listOf(task.title) + parts.drop(1)).joinToString(" \u00b7 ")
    // Behind work carries a tint, not just red text on one line. The detail line
    // was already red when overdue, but it reads as emphasis on a date rather
    // than as a state the whole row is in. Cleared once it is done: a finished
    // assignment is not behind anything.
    val behind = task.isOverdue && !done
    Row(
        Modifier
            .fillMaxWidth()
            .then(
                if (behind) {
                    Modifier.background(MaterialTheme.colorScheme.error.copy(alpha = 0.06f))
                } else {
                    Modifier
                },
            )
            .clickable(enabled = enabled) { vm.toggle(task.id, done) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = done, onCheckedChange = null)
        Spacer(Modifier.width(4.dp))
        Column(Modifier.weight(1f)) {
            Text(
                className,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                textDecoration = if (done) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
                color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = if (task.isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SchoolProgressRow(pr: SchoolCardProgressDto) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(999.dp)).background(parseHex(pr.color)))
                Text(
                    pr.className,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (pr.paused) {
                    SchoolPaceTag(text = "paused", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                when (pr.pace) {
                    "behind" -> SchoolPaceTag("falling behind", SchoolAmber)
                    "ahead" -> SchoolPaceTag("getting ahead!", ChoresGreen)
                }
            }
            if (pr.paused) {
                Text(
                    "${pr.done}/${pr.total}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (pr.finishISO != null) {
                Text(
                    "finishes ${homeShortDate(pr.finishISO)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = if (pr.onTrack) MaterialTheme.colorScheme.onSurfaceVariant else SchoolAmber,
                    textDecoration = if (!pr.onTrack) androidx.compose.ui.text.style.TextDecoration.Underline else null,
                )
            }
        }
        if (pr.catchUpRate != null) {
            val note = if (pr.catchUpDays != null) {
                "Do ${pr.catchUpRate} a day for the next ${pr.catchUpDays} school day" +
                    (if (pr.catchUpDays == 1) "" else "s") + " to finish on time."
            } else {
                "Do ${pr.catchUpRate} a day to finish on time."
            }
            Text(
                note,
                style = MaterialTheme.typography.labelSmall,
                color = SchoolAmber,
                modifier = Modifier.padding(start = 18.dp, top = 2.dp),
            )
        }
    }
}

@Composable
private fun SchoolPaceTag(text: String, color: Color) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.15f))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

private val SchoolAmber = Color(0xFFD97706)

private fun parseHex(hex: String?): Color {
    val s = hex?.trim()?.removePrefix("#") ?: return Color(0xFF94A3B8)
    return try {
        when (s.length) {
            6 -> Color(("FF$s").toLong(16))
            8 -> Color(s.toLong(16))
            else -> Color(0xFF94A3B8)
        }
    } catch (_: NumberFormatException) {
        Color(0xFF94A3B8)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WorkDetailScaffold(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconColor: Color,
    onBack: () -> Unit,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
    body: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(22.dp))
                        Text(title)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(KairosIcons.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { inner ->
        Column(
            Modifier.padding(inner).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            body()
        }
    }
}

@Composable
private fun ChoreOverlaySection(label: String, color: Color, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        MiniLabel(label, color)
        content()
    }
}

@Composable
private fun MiniLabel(text: String, color: Color = Color.Unspecified) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = if (color == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else color,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun AheadChoreRow(chore: GetAheadChoreDto, busy: Boolean, vm: HomeViewModel) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.size(20.dp).clip(RoundedCornerShape(999.dp))
                .border(2.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(999.dp))
                .clickable(enabled = !busy) { vm.toggle(chore.taskId, false) },
        )
        Column(Modifier.weight(1f)) {
            Text(chore.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                "due ${homeShortDate(chore.dueDateISO)}" + if (chore.bonus > 0) " \u00b7 +${if (chore.bonus % 1.0 == 0.0) chore.bonus.toInt().toString() else chore.bonus.toString()} bonus" else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun homeShortDate(iso: String): String = dueDateShort(iso)

/** Whole days between an ISO date and today, or null if it can't be parsed. */
private fun homeDaysSince(iso: String): Long? =
    try {
        java.time.LocalDate.now().toEpochDay() - java.time.LocalDate.parse(iso).toEpochDay()
    } catch (_: Exception) {
        null
    }

/** A titled section: a small uppercase header above a card holding the rows,
 *  matching the web home so sections read as distinct blocks. */
@Composable
private fun SectionBlock(
    header: String,
    category: String? = null,
    edge: Boolean = true,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Column {
        SectionHeader(header, category)
        Card(Modifier.fillMaxWidth()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .then(if (category != null && edge) Modifier.sectionEdge(sectionKeyForCategory(category)) else Modifier)
                    .heightIn(min = HOME_CARD_MIN)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.Center,
                content = content,
            )
        }
    }
}

/** Maps a task category to the matching side-menu section (icon + brand color). */
// --- The home page's tiles (v0.566) ------------------------------------------

private enum class TileState { NORMAL, DONE, OVERDUE, ACTION, PAUSED }

private val TileGreen = Color(0xFF16A34A)
private val TileRed = Color(0xFFDC2626)
private val TilePausedGrey = Color(0xFF64748B)
/** Action items' own color (0.628): royal blue, used by no other Home tile. */
private val TileRoyal = Color(0xFF1D4ED8)

/**
 * One area of the day as a tile: its icon in the section's color, its name,
 * then what's left. 0.628: a normal tile is white with a light border in the
 * section's color. 0.628.1 (owner): the border always stays the section's
 * color; only the face takes a hue: light green when done, light red when
 * overdue, light grey when paused. Action items has no hue.
 */
@Composable
private fun HomeTile(
    sectionKey: String,
    label: String,
    state: TileState,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    badge: String? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val section = if (sectionKey == "actions") {
        // Action items (0.606): a bell; royal blue since 0.628 (was amber).
        com.kairos.app.ui.nav.AppSection("actions", label, TileRoyal, KairosIcons.Bell)
    } else {
        sectionFor(sectionKey)
    }
    val shape = RoundedCornerShape(18.dp)
    val tint = when (state) {
        TileState.DONE -> TileGreen.copy(alpha = 0.10f)
        TileState.OVERDUE -> TileRed.copy(alpha = 0.06f)
        TileState.PAUSED -> TilePausedGrey.copy(alpha = 0.10f)
        TileState.ACTION, TileState.NORMAL -> Color.Transparent
    }
    val edge = section.color.copy(alpha = 0.40f)
    Column(
        modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .background(tint)
            .border(1.dp, edge, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // The area name is the tile's title (v0.568): larger than the text under it.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(section.color.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    section.icon,
                    contentDescription = null,
                    tint = if (state == TileState.PAUSED) section.color.copy(alpha = 0.5f) else section.color,
                    modifier = Modifier.size(17.dp),
                )
            }
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            when {
                state == TileState.DONE -> Box(
                    Modifier.size(22.dp).clip(CircleShape).background(TileGreen),
                    contentAlignment = Alignment.Center,
                ) { Icon(KairosIcons.Check, contentDescription = "Done", tint = Color.White, modifier = Modifier.size(14.dp)) }
                state == TileState.PAUSED -> Box(
                    Modifier.size(22.dp).clip(CircleShape).background(TilePausedGrey),
                    contentAlignment = Alignment.Center,
                ) { Icon(KairosIcons.Pause, contentDescription = "Paused", tint = Color.White, modifier = Modifier.size(13.dp)) }
                (state == TileState.OVERDUE || state == TileState.ACTION) && badge != null -> Text(
                    badge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (state == TileState.ACTION) TileRoyal else TileRed)
                        .padding(horizontal = 7.dp, vertical = 1.dp),
                )
            }
        }
        content()
    }
}

/** Every home tile is exactly this tall (0.621): no smaller, no bigger. Each
 *  tile caps what it lists so its content fits; anything past the edge is
 *  clipped by the tile's shape. */
private val TILE_HEIGHT = 156.dp

/**
 * Tiles two across, all one size (0.621): half the width, TILE_HEIGHT tall.
 * An odd one at the end keeps the tile size, not the full width.
 */
@Composable
private fun TileGrid(tiles: List<@Composable (Modifier) -> Unit>) {
    androidx.compose.ui.layout.Layout(
        content = { tiles.forEach { tile -> tile(Modifier) } },
    ) { measurables, constraints ->
        val gap = 10.dp.roundToPx()
        val w = ((constraints.maxWidth - gap) / 2).coerceAtLeast(0)
        val h = TILE_HEIGHT.roundToPx()
        val placeables = measurables.map { it.measure(androidx.compose.ui.unit.Constraints.fixed(w, h)) }
        val rows = (placeables.size + 1) / 2
        layout(constraints.maxWidth, rows * h + (rows - 1).coerceAtLeast(0) * gap) {
            placeables.forEachIndexed { i, p -> p.place((i % 2) * (w + gap), (i / 2) * (h + gap)) }
        }
    }
}

/**
 * The Bible tile (0.604): two lines at most — today's family reading, then
 * how many days to catch up (red) or your own plan's reading. Green when all
 * of it is read; red with the count when behind. Opens Today's reading.
 */
@Composable
private fun BibleSummaryTile(
    overdue: List<TaskDto>,
    today: List<TaskDto>,
    personal: com.kairos.app.data.remote.dto.PersonalReadingDto?,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val late = overdue.count { it.status != "COMPLETE" }
    val fam = today.firstOrNull()
    val famDone = fam?.status == "COMPLETE"
    val allDone = late == 0 && (fam == null || famDone) && (personal == null || personal.read) && (fam != null || personal != null)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    HomeTile(
        sectionKey = "bible",
        label = "Bible",
        state = when {
            allDone -> TileState.DONE
            late > 0 -> TileState.OVERDUE
            else -> TileState.NORMAL
        },
        badge = late.takeIf { it > 0 }?.toString(),
        onClick = onOpen,
        modifier = modifier,
    ) {
        if (allDone) {
            Text("All read today", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = ChoresGreen)
            Text(
                listOfNotNull(fam?.title, personal?.passage).joinToString(" \u00b7 "),
                style = MaterialTheme.typography.labelSmall,
                color = muted,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        } else {
            val firstTitle = fam?.title ?: personal?.passage ?: "Catch up"
            val firstDone = if (fam != null) famDone else personal?.read == true
            Text(
                firstTitle,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (firstDone) muted else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (firstDone) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            when {
                late > 0 -> Text(
                    "+$late day${if (late == 1) "" else "s"} to catch up",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.error,
                )
                fam != null && personal != null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF7C3AED)))
                    Text(
                        "Mine: ${personal.passage}",
                        style = MaterialTheme.typography.labelSmall,
                        color = muted,
                        textDecoration = if (personal.read) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * A list area (Bible reading, Tasks…) as a tile. One thing to do: tap the
 * tile and it's done (tap again to undo). Several: each line taps on its own.
 */
@Composable
private fun TaskTile(
    category: String,
    label: String,
    overdue: List<TaskDto>,
    today: List<TaskDto>,
    personal: com.kairos.app.data.remote.dto.PersonalReadingDto?,
    busyIds: Set<String>,
    vm: HomeViewModel,
    onLogWorkout: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    data class Line(val id: String, val title: String, val sub: String?, val done: Boolean, val late: Boolean, val tap: (() -> Unit)?)
    val lines = buildList {
        (overdue + today).forEach { t ->
            val done = t.status == "COMPLETE"
            val tap: (() -> Unit)? = when {
                busyIds.contains(t.id) -> null
                t.isWorkout -> ({ onLogWorkout(t.dueDate) })
                t.completable -> ({ vm.toggle(t.id, done) })
                else -> null
            }
            add(Line(id = t.id, title = t.title, sub = buildSecondary(t), done = done, late = t.isOverdue && !done, tap = tap))
        }
        personal?.let { pr ->
            add(
                Line(
                    id = "personal-reading",
                    title = "Personal bible reading",
                    sub = pr.passage,
                    done = pr.read,
                    late = false,
                    tap = if (busyIds.contains("personal-reading")) null else ({ vm.togglePersonalReading(pr.passage, pr.read) }),
                ),
            )
        }
    }
    val late = lines.count { it.late }
    val allDone = lines.isNotEmpty() && lines.all { it.done }
    val single = lines.singleOrNull()
    HomeTile(
        sectionKey = sectionKeyForCategory(category),
        label = label,
        state = when {
            allDone -> TileState.DONE
            late > 0 -> TileState.OVERDUE
            else -> TileState.NORMAL
        },
        badge = late.takeIf { it > 0 }?.toString(),
        onClick = single?.tap,
        modifier = modifier,
    ) {
        if (single != null) {
            Text(
                single.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (single.done) ChoresGreen else MaterialTheme.colorScheme.onSurface,
            )
            single.sub?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (single.late) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
        } else {
            val color = sectionFor(sectionKeyForCategory(category)).color
            // Three fit the tile (0.621); past that, two and "+N more".
            val shownLines = if (lines.size > 3) lines.take(2) else lines
            shownLines.forEach { l ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .then(if (l.tap != null) Modifier.clickable(onClick = l.tap) else Modifier)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (l.done) {
                        Icon(KairosIcons.Check, contentDescription = "Done", tint = TileGreen, modifier = Modifier.size(18.dp))
                    } else {
                        Box(Modifier.size(18.dp).border(2.dp, if (l.late) TileRed else color, RoundedCornerShape(5.dp)))
                    }
                    Text(
                        l.title,
                        style = MaterialTheme.typography.bodySmall,
                        textDecoration = if (l.done) TextDecoration.LineThrough else null,
                        color = when {
                            l.done -> MaterialTheme.colorScheme.onSurfaceVariant
                            l.late -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
            }
            if (lines.size > 3) {
                Text(
                    "+${lines.size - 2} more",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * The Tasks tile (0.607), the same as the web's: late tasks (red), today's,
 * then what's coming up, each with when it's due ("Tomorrow · 7:00 PM"). A
 * repeating task shows once, at its next date. Three lines, then "+N more".
 */
@Composable
private fun TasksHomeTile(
    late: List<TaskDto>,
    today: List<TaskDto>,
    upcoming: List<com.kairos.app.data.remote.dto.UpcomingTileTaskDto>,
    upcomingTotal: Int,
    todayISO: String,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    data class TaskTileLine(val id: String, val title: String, val dueISO: String, val dueMinute: Int?, val done: Boolean, val late: Boolean)
    val shown = 2
    val now = (late + today).map { t ->
        val done = t.status == "COMPLETE"
        TaskTileLine(
            id = t.id,
            title = t.title,
            dueISO = t.dueDate,
            dueMinute = t.dueMinute,
            done = done,
            late = t.isOverdue && !done,
        )
    }
    val ahead = upcoming.map { u ->
        TaskTileLine(
            id = u.id,
            title = u.title,
            dueISO = u.dueISO,
            dueMinute = u.dueMinute,
            done = false,
            late = false,
        )
    }
    // Sized like the Workouts tile (0.608.1): two tasks, then "+N more"
    // (0.609.0), each a small dot, the title and when it's due.
    val all = now + ahead
    val total = now.size + upcomingTotal.coerceAtLeast(ahead.size)
    val shownLines = all.take(shown)
    val more = total - shownLines.size
    val lateCount = now.count { it.late }
    val allDone = lateCount == 0 && today.isNotEmpty() && today.all { it.status == "COMPLETE" }
    val day = remember(todayISO) { runCatching { java.time.LocalDate.parse(todayISO) }.getOrDefault(java.time.LocalDate.now()) }

    HomeTile(
        sectionKey = sectionKeyForCategory("OTHER"),
        label = "Tasks",
        state = when {
            allDone -> TileState.DONE
            lateCount > 0 -> TileState.OVERDUE
            else -> TileState.NORMAL
        },
        badge = lateCount.takeIf { it > 0 }?.toString(),
        onClick = onOpen,
        modifier = modifier,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            shownLines.forEach { l ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        Modifier
                            .padding(top = 9.dp)
                            .size(3.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    l.done -> ChoresGreen
                                    l.late -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                },
                            ),
                    )
                    Column {
                        Text(
                            l.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (l.done) ChoresGreen else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            com.kairos.app.ui.tasks.TaskReminders.whenLabel(l.dueISO, day, l.dueMinute),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 13.sp),
                            color = if (l.late) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (more > 0) {
                Text(
                    "+$more more",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** "Morning" 4 AM – noon, "Afternoon" noon – 5 PM, "Evening" 5 PM – 4 AM (v0.566). */
private fun partOfDay(hour: Int): String = when (hour) {
    in 4..11 -> "Morning"
    in 12..16 -> "Afternoon"
    else -> "Evening"
}

/**
 * The top card (v0.568): the date, a greeting and a chip per area on the left
 * (green with a check when done, red when something's overdue), the day's
 * progress as a ring on the right.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun GreetingCard(
    name: String,
    dateISO: String,
    bars: List<CategoryBarDto>,
    /** A holiday's greeting and icon (0.657). */
    holiday: com.kairos.app.data.remote.dto.HolidayGreetingDto? = null,
) {
    val hour = remember { java.time.LocalTime.now().hour }
    val date = remember(dateISO) {
        runCatching {
            java.time.LocalDate.parse(dateISO).format(java.time.format.DateTimeFormatter.ofPattern("EEEE, MMMM d", java.util.Locale.US))
        }.getOrDefault("")
    }
    val total = bars.sumOf { it.total }
    val done = bars.sumOf { it.complete }
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column {
                    if (date.isNotBlank()) {
                        Text(date, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (holiday != null) HolidayMark(holiday = holiday)
                        Text(
                            holiday?.text?.replace("{name}", name) ?: "${partOfDay(hour)}, $name",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (total == 0) {
                    Text("Nothing scheduled yet today.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        bars.filter { it.total > 0 || it.overdue > 0 }.forEach { b -> AreaChip(b) }
                    }
                }
            }
            if (total > 0) DayRing(done = done, total = total)
        }
    }
}

/** The day's progress as a ring with "done/total" inside (v0.568). */
@Composable
private fun DayRing(done: Int, total: Int) {
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val fill = KairosThemeState.accent
    val frac = (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    Box(
        Modifier.size(56.dp).drawBehind {
            val w = 6.dp.toPx()
            val inset = w / 2f
            val arcSize = androidx.compose.ui.geometry.Size(size.width - w, size.height - w)
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
            val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = w, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawArc(color = track, startAngle = 0f, sweepAngle = 360f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
            if (frac > 0f) {
                drawArc(color = fill, startAngle = -90f, sweepAngle = 360f * frac, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Text("$done/$total", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AreaChip(b: CategoryBarDto) {
    val section = sectionFor(sectionKeyForCategory(b.category))
    val short = when (b.category) {
        "BIBLE" -> "Bible"
        "EXERCISE" -> "Workout"
        "CHORE" -> "Chores"
        "SCHOOL" -> "School"
        "WORK" -> "Tasks"
        else -> b.label
    }
    val complete = b.total > 0 && b.complete >= b.total && b.overdue == 0
    val (color, text) = when {
        b.overdue > 0 -> TileRed to "$short \u00b7 ${b.overdue} overdue"
        complete -> TileGreen to short
        else -> section.color to "$short ${b.complete}/${b.total}"
    }
    Row(
        Modifier.clip(RoundedCornerShape(999.dp)).background(color.copy(alpha = 0.10f)).padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(if (complete) KairosIcons.Check else section.icon, contentDescription = null, tint = color, modifier = Modifier.size(13.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

/** A home card's left edge in its section's side-menu color (v0.563).
 *  Today's schedule has none: each event keeps its calendar's color. */
private fun Modifier.sectionEdge(key: String): Modifier {
    val color = sectionFor(key).color
    return drawBehind { drawRect(color = color, size = androidx.compose.ui.geometry.Size(4.dp.toPx(), size.height)) }
}

private fun sectionKeyForCategory(category: String): String = when (category) {
    "BIBLE" -> "bible"
    "CHORE" -> "chores"
    "SCHOOL" -> "school"
    "EXERCISE" -> "workouts"
    "WORK" -> "tasks"
    "APPOINTMENT" -> "calendar"
    else -> "tasks"
}

/** Fallback label for a category that only has overdue (carried-over) items and
 *  so has no group row from the server. */
private fun labelForCategory(category: String): String = when (category) {
    "BIBLE" -> "Bible reading"
    "CHORE" -> "Chores"
    "SCHOOL" -> "School"
    "EXERCISE" -> "Workouts"
    "WORK" -> "Tasks"
    "APPOINTMENT" -> "Appointments"
    else -> "Other"
}

@Composable
private fun SectionHeader(label: String, category: String? = null) {
    val section = category?.let { sectionFor(sectionKeyForCategory(it)) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
    ) {
        if (section != null) {
            Icon(
                section.icon,
                contentDescription = null,
                tint = section.color,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun TaskRow(task: TaskDto, busy: Boolean, vm: HomeViewModel, onLogWorkout: (String) -> Unit) {
    val done = task.status == "COMPLETE"
    // Workouts render like the Chores/School summary rows: no checkbox marker,
    // a "Log" affordance on the right, and "Complete for today!" when done.
    if (task.isWorkout) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !busy) { onLogWorkout(task.dueDate) }
                .padding(vertical = 12.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                if (done) {
                    Text(
                        "Complete for today!",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = ChoresGreen,
                    )
                } else {
                    Text(task.title, style = MaterialTheme.typography.bodyLarge)
                }
            }
            Text(
                "Log",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        return
    }
    // Workout prompts open the action sheet; ordinary completable rows toggle.
    val tappable = !busy && (task.isWorkout || task.completable)
    // A check-and-replace task opens its dates (0.688.0) instead of ticking.
    var sheet by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (sheet && task.check != null) {
        com.kairos.app.ui.tasks.CheckTaskSheet(
            task.title, task.dueDate, task.check, busy,
            onStillGood = { vm.toggle(task.id, false) },
            onReplaced = { vm.replaced(task.id) },
            onClose = { sheet = false },
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = tappable) {
                when {
                    task.isWorkout -> onLogWorkout(task.dueDate)
                    task.check != null && !done -> sheet = true
                    else -> vm.toggle(task.id, done)
                }
            }
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            when {
                done -> Icon(
                    KairosIcons.Check,
                    contentDescription = "Done",
                    tint = MaterialTheme.colorScheme.primary,
                )
                task.isWorkout -> HollowMarker()
                task.completable -> Checkbox(checked = false, onCheckedChange = null)
                else -> HollowMarker()
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                task.title,
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = if (done || task.stale) TextDecoration.LineThrough else null,
                color = if (done || task.stale) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            val secondary = buildSecondary(task)
            if (secondary != null) {
                Text(
                    secondary,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (task.isOverdue) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
private fun ScheduleRow(ev: com.kairos.app.data.remote.dto.ScheduleItemDto, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier.padding(top = 2.dp).width(4.dp).height(36.dp)
                .clip(RoundedCornerShape(2.dp)).background(parseScheduleColor(ev.color)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(com.kairos.app.ui.common.rewardTitle(ev.title, ev.reward), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = buildString {
                append(if (ev.allDay) "All day" else ev.timeLabel)
                if (!ev.location.isNullOrBlank()) append(" \u00b7 ${ev.location}")
            }
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        AttendeesColumn(
            attendees = com.kairos.app.ui.common.everyoneAttendees(ev.attendees, ev.everyone),
            fallbackLabel = if (ev.everyone) "Everyone" else ev.ownerName,
            modifier = Modifier.widthIn(max = 130.dp),
        )
    }
}

private fun parseScheduleColor(hex: String?): Color {
    val s = hex?.trim()?.removePrefix("#") ?: return Color(0xFF64748B)
    return try {
        when (s.length) {
            6 -> Color(("FF$s").toLong(16))
            8 -> Color(s.toLong(16))
            else -> Color(0xFF64748B)
        }
    } catch (_: NumberFormatException) {
        Color(0xFF64748B)
    }
}

@Composable
private fun PersonalReadingRow(reading: com.kairos.app.data.remote.dto.PersonalReadingDto, busy: Boolean, vm: HomeViewModel) {
    val done = reading.read
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !busy) { vm.togglePersonalReading(reading.passage, done) }
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            when {
                busy -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                done -> Icon(
                    KairosIcons.Check,
                    contentDescription = "Done",
                    tint = MaterialTheme.colorScheme.primary,
                )
                else -> Checkbox(checked = false, onCheckedChange = null)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "Personal bible reading",
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = if (done) TextDecoration.LineThrough else null,
                color = if (done) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                reading.passage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A small hollow circle used where a checkbox would be, for non-toggle rows. */
@Composable
private fun HollowMarker() {
    Box(
        Modifier
            .size(18.dp)
            .border(2.dp, MaterialTheme.colorScheme.outline, CircleShape),
    )
}

/** Secondary line: school detail, workout state, and/or an overdue due-date. */
private fun buildSecondary(task: TaskDto): String? {
    val parts = mutableListOf<String>()
    task.subtitle?.let { parts += it }
    if (task.stale) parts += "expired"
    if (task.isWorkout) {
        when (task.status) {
            "SKIPPED" -> parts += "rest day"
            "COMPLETE" -> {} // strike-through already conveys done
            else -> parts += "tap to log"
        }
    }
    if (task.isOverdue) parts += "due ${shortDate(task.dueDate)}"
    return parts.joinToString(" · ").ifBlank { null }
}

/** "Dec 30" (0.605.1; was "12/30"). */
private fun shortDate(iso: String): String = dueDateShort(iso)

@Composable
private fun EmptyDay() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "All clear — nothing left today.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ErrorState(message: String?, onRetry: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            message ?: "Couldn't load your day.",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.size(16.dp))
        Button(onClick = onRetry) { Text("Try again") }
    }
}

/**
 * The family goal on the home screen: one state at a time (v0.605), as the
 * server's card says. Since 0.619 it only shows where things stand: picking,
 * planning and "We did it" are in the parents' Action items. It opens the
 * goal page.
 */
@Composable
private fun FamilyGoalCard(
    c: com.kairos.app.data.remote.dto.CoopDto,
    busy: Boolean,
    onCheckOff: (String) -> Unit,
    onOpen: () -> Unit,
) {
    val card = c.card ?: return
    val goal = card.goal
    val n = c.proposals.size
    val finished = "${c.childrenMeeting} of ${c.childrenTotal} finished their month"
    val tie = c.tie
    val title = when (card.state) {
        "tie" -> if (c.isAdmin) "Tie: pick the winner" else "It\u2019s a tie"
        "voting" -> "Family goal"
        else -> goal?.title ?: "Family goal"
    }
    val sub = when (card.state) {
        "tie" -> "${tie?.seasonLabel ?: ""} \u00b7 ${tie?.candidates?.joinToString(" or ") { it.title } ?: ""}"
        "earned" -> "Earned \u00b7 ${goal?.seasonLabel ?: ""}"
        "planned" -> "Planned \u00b7 ${goal?.plannedLabel ?: ""}"
        "missed" -> "Missed \u00b7 ${goal?.seasonLabel ?: ""}"
        "voting" -> "$n idea${if (n == 1) "" else "s"} \u00b7 voting ends ${c.closeLabel}"
        "working" -> finished
        "done" -> "Done" + (goal?.doneLabel?.let { " \u00b7 $it" } ?: "")
        else -> ""
    }
    // Picking, planning and "We did it" are in the parents' Action items (0.619).
    val pill = when (card.state) {
        "voting" -> if (c.homeNudge == "vote") "Vote" else null
        else -> null
    }
    val done = card.state == "done"
    val missed = card.state == "missed"

    // White with a light gold outline and a soft gold glow at the edges
    // (v0.568) — Summary's gold, where the goal's progress lives.
    val gold = sectionFor("summary").color
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .drawBehind {
                // Strokes centred on the edge; the clip keeps only the inner half,
                // so stacking them fades the gold inward.
                listOf(28.dp, 18.dp, 10.dp).forEach { w ->
                    drawRoundRect(
                        color = gold.copy(alpha = 0.05f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(18.dp.toPx()),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = w.toPx()),
                    )
                }
            }
            .border(1.5.dp, gold.copy(alpha = 0.35f), shape)
            .clickable { onOpen() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(
                    KairosIcons.Trophy,
                    contentDescription = null,
                    tint = when {
                        done -> Color(0xFF10B981)
                        missed -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> gold
                    },
                    modifier = Modifier.size(22.dp),
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                    Text(
                        sub,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
                pill?.let { label ->
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(gold)
                            .clickable { onOpen() }
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }

            if (card.state == "working") {
                // A plain bar that fills from the left (v0.568) \u2014 no end dot.
                val frac = if (c.childrenTotal > 0) (c.childrenMeeting.toFloat() / c.childrenTotal.toFloat()).coerceIn(0f, 1f) else 0f
                Box(
                    Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)),
                ) {
                    Box(
                        Modifier.fillMaxWidth(frac).fillMaxHeight().clip(RoundedCornerShape(999.dp))
                            .background(gold),
                    )
                }
            }
    }
}

// --- Action items (0.606) ------------------------------------------------------

/** A question in the Action items pop-up: after a class, or after a sport. */
private sealed interface Ask {
    val key: String
    val dateISO: String
    data class Class(val c: com.kairos.app.data.remote.dto.ClassPromptDto) : Ask {
        override val key = "c|${c.classId}|${c.dateISO}"
        override val dateISO = c.dateISO
    }
    data class Sport(val s: com.kairos.app.data.remote.dto.SportPromptDto) : Ask {
        override val key = "s|${s.eventId}|${s.dateISO}"
        override val dateISO = s.dateISO
    }
}

/** The questions waiting, oldest first. */
private fun actionAsks(d: com.kairos.app.data.remote.dto.DashboardDto): List<Ask> =
    (d.classPrompts.map { Ask.Class(it) } + d.sportPrompts.map { Ask.Sport(it) }).sortedBy { it.dateISO }

/** "Yesterday", "Tuesday", "Dec 1" for a sport day (the server labels classes). */
private fun askWhen(a: Ask, today: String): String = when (a) {
    is Ask.Class -> a.c.whenLabel
    is Ask.Sport -> if (a.s.dateISO == today || a.s.dateISO.isBlank()) "Today" else sportDayLabel(a.s.dateISO)
}

/** One line each for what's waiting (0.625: shared by the tile and its page):
 *  what, when or what's wanted, and the kind it belongs to. */
private data class ActionLine(val kind: String, val title: String, val sub: String)

/** The program's Action items line (0.642, server 0.875): "Plan what's next · 5/3/1 ends Sat". */
private fun programPlanLine(p: com.kairos.app.data.remote.dto.ProgramPlanItemDto): Pair<String, String> = when {
    p.state == "plan" -> {
        val day = try {
            java.time.LocalDate.parse(p.endsOn).dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.US)
        } catch (_: Exception) {
            ""
        }
        "Plan what's next" to "${p.name} ends $day".trim()
    }
    p.continuing -> "Confirm raises" to "${p.name} \u00b7 cycle done"
    else -> "Pick what's next" to "${p.name} is done"
}

private fun actionLines(d: com.kairos.app.data.remote.dto.DashboardDto): List<ActionLine> = buildList {
    d.shoppingTrips.forEach { t -> add(ActionLine(kind = "shop", title = "Shopping ${t.storeName}", sub = "${t.got} of ${t.total} in the cart")) }
    actionAsks(d).forEach { a ->
        add(
            ActionLine(
                kind = "ask",
                title = when (a) {
                    is Ask.Class -> "After ${a.c.className}"
                    is Ask.Sport -> a.s.title
                },
                sub = askWhen(a, d.date),
            ),
        )
    }
    d.familyReward?.let { r -> add(ActionLine(kind = "reward", title = r.title, sub = r.sub)) }
    d.money?.takeIf { it.pendingApprovals > 0 || it.rewardMonths > 0 }?.let { m ->
        val parts = listOfNotNull(
            if (m.pendingApprovals > 0) "${m.pendingApprovals} to approve" else null,
            if (m.rewardMonths > 0) "Bible ${if (m.rewardMonths == 1) "reward" else "rewards"}" else null,
        )
        add(ActionLine(kind = "money", title = "Money", sub = parts.joinToString(" \u00b7 ")))
    }
    d.programPlan?.let { p ->
        val (title, sub) = programPlanLine(p)
        add(ActionLine(kind = "program", title = title, sub = sub))
    }
    d.rollover?.let { add(ActionLine(kind = "school", title = "Start the new school term", sub = "On the website")) }
}

/**
 * Everything waiting on this person (0.606), as a tile like the others. 0.625:
 * a preview that opens the Action items page, always shown (the page holds Go
 * shopping). Two lines each like the Tasks tile: two fit, then "+N more".
 */
@Composable
private fun ActionItemsTile(
    d: com.kairos.app.data.remote.dto.DashboardDto,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val rows = actionLines(d)
    // The lists' line (0.629): last, under what needs the person; a parent's
    // tile always keeps it in view. Shown, not counted. 0.639: totals, which
    // always fit ("4 items · 3 stores"); one store is named ("Costco · 2 items").
    val lists = d.shoppingStores.filter { it.count > 0 }
    val itemCount = lists.sumOf { it.count }
    val itemWord = "$itemCount ${if (itemCount == 1) "item" else "items"}"
    val listsLine = if (lists.isEmpty()) {
        null
    } else {
        ActionLine(
            kind = "lists",
            title = "Shopping lists",
            sub = if (lists.size == 1) "${lists[0].storeName} \u00b7 $itemWord" else "$itemWord \u00b7 ${lists.size} stores",
        )
    }
    val all = rows.size + (if (listsLine != null) 1 else 0)
    val visible = when {
        listsLine == null -> rows.take(2)
        d.shoppingPinned || rows.size <= 1 -> rows.take(1) + listsLine
        else -> rows.take(2)
    }
    HomeTile(
        sectionKey = "actions",
        label = "Action items",
        state = if (rows.isEmpty()) TileState.NORMAL else TileState.ACTION,
        onClick = onOpen,
        modifier = modifier,
    ) {
        if (all == 0) {
            Text("Nothing waiting", style = MaterialTheme.typography.bodyMedium, color = muted)
        }
        // The Tasks tile's format and spacing (0.665.1): a dot, the title, a
        // small line under it, 2dp apart, so "+N more" fits.
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            visible.forEach { r ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        Modifier
                            .padding(top = 9.dp)
                            .size(3.dp)
                            .clip(CircleShape)
                            .background(muted.copy(alpha = 0.5f)),
                    )
                    Column {
                        Text(r.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (r.sub.isNotBlank()) {
                            Text(
                                r.sub,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 13.sp),
                                color = muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            if (all > visible.size) {
                Text("+${all - visible.size} more", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = muted)
            }
        }
    }
}

/**
 * The Action items page (0.625; 0.626 in the check-off style of Bible, Chores
 * and Tasks): a card per group, rows with the big round check. Questions: the
 * check is Yes (a sport then asks how hard right under its row, the same
 * slider as everywhere; a class asks about work), the red pill is No. Family
 * goal: the check is We did it once its day is over; Not yet picks a new day.
 * Money: Review. Shopping is always here: trips and Go shopping. Shares the
 * home's ViewModel via [parentEntry].
 */
@Composable
fun ActionItemsScreen(
    parentEntry: NavBackStackEntry?,
    onBack: () -> Unit,
    onOpenGroceries: () -> Unit,
    onOpenMoney: () -> Unit,
    onOpenCoop: () -> Unit,
    /** Plan what's next (0.642): Workouts. */
    onOpenWorkouts: () -> Unit = {},
    /** Plan what's next (0.660.1): Programs, opened on the planner. */
    onPlanNext: () -> Unit = onOpenWorkouts,
) {
    val container = rememberContainer()
    val amber = TileRoyal
    val owner = parentEntry ?: LocalViewModelStoreOwner.current
    if (owner == null) {
        WorkDetailScaffold("Action items", KairosIcons.Bell, amber, onBack) {
            Text("Couldn't open this screen. Go back and try again.", style = MaterialTheme.typography.bodyMedium)
        }
        return
    }
    val vm: HomeViewModel = viewModel(
        viewModelStoreOwner = owner,
        factory = viewModelFactory { initializer { HomeViewModel(container.sessionRepository, container.payloadCache) } },
    )
    val ui by vm.ui.collectAsState()
    val d = ui.dashboard
    val scope = rememberCoroutineScope()
    var planning by remember { mutableStateOf(false) }
    var classOpen by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    fun act(block: suspend () -> Unit) {
        scope.launch {
            busy = true
            error = null
            try {
                block()
                vm.load()
            } catch (e: com.kairos.app.data.remote.ApiException) {
                error = e.error.message
            } finally {
                busy = false
            }
        }
    }

    WorkDetailScaffold("Action items", KairosIcons.Bell, amber, onBack) {
        if (d == null) {
            Text("Loading\u2026", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@WorkDetailScaffold
        }
        val asks = actionAsks(d)
        // Sports checked Yes, waiting on "how hard?" (they stay, checked).
        val feels = ui.sportFeel.filter { f -> asks.none { it.key == "s|${f.eventId}|${f.dateISO}" } }
        val money = d.money?.takeIf { it.pendingApprovals > 0 || it.rewardMonths > 0 }
        val r = d.familyReward
        val nothing = asks.isEmpty() && feels.isEmpty() && r == null && money == null && d.rollover == null && d.programPlan == null && d.shoppingTrips.isEmpty()
        CheckTodayLine(allDone = false)
        if (nothing) {
            Text("All caught up", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TileGreen)
        }

        if (asks.isNotEmpty() || feels.isNotEmpty()) {
            CheckCard("Questions", Color(0xFF2563EB)) {
                feels.forEach { f ->
                    CheckRow(title = f.title, sub = (if (f.dateISO == d.date) "Today" else sportDayLabel(f.dateISO)), done = true, enabled = false, onTap = {})
                    Column(Modifier.padding(start = 40.dp, bottom = 6.dp)) {
                        com.kairos.app.ui.workout.EffortChooser(
                            question = "How hard was it?",
                            effort = f.effort,
                            hurt = f.hurt,
                            onChange = { e, h ->
                                vm.sportFeedback(eventId = f.eventId, effort = e, hurt = h)
                                if (e != null && e != f.effort) vm.closeSportFeel(f.eventId)
                            },
                        )
                        androidx.compose.material3.TextButton(onClick = { vm.closeSportFeel(f.eventId) }) { Text("Skip") }
                    }
                }
                asks.forEach { a ->
                    when (a) {
                        is Ask.Sport -> {
                            val rowBusy = ui.busyIds.contains("sport-${a.s.eventId}-${a.s.dateISO}")
                            CheckRow(
                                title = a.s.title,
                                sub = askWhen(a, d.date),
                                done = false,
                                enabled = !rowBusy,
                                onTap = { vm.answerSport(a.s.eventId, a.s.dateISO, true) },
                                trailing = { NoPill(label = "Didn't play", enabled = !rowBusy) { vm.answerSport(a.s.eventId, a.s.dateISO, false) } },
                            )
                        }
                        is Ask.Class -> {
                            val open = classOpen == a.key
                            val rowBusy = ui.busyIds.contains("class-${a.c.classId}-${a.c.dateISO}")
                            CheckRow(
                                title = "After ${a.c.className}",
                                sub = askWhen(a, d.date),
                                done = open,
                                enabled = !rowBusy,
                                onTap = { classOpen = if (open) null else a.key },
                                trailing = {
                                    if (!open) {
                                        NoPill(label = "Missed", enabled = !rowBusy) {
                                            vm.answerClass(
                                                com.kairos.app.data.remote.dto.ClassPromptAnswer(
                                                    classId = a.c.classId,
                                                    dateISO = a.c.dateISO,
                                                    attended = false,
                                                    work = null,
                                                ),
                                            )
                                        }
                                    }
                                },
                            )
                            if (open) {
                                Column(Modifier.padding(start = 40.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ClassAsk(a.c, d.date, ui, vm, onDone = { classOpen = null }, attendedPreset = true)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (r != null) {
            val goalTitle = "\uD83C\uDFC6 " + (r.goal?.title ?: r.title)
            CheckCard("Family goal", Color(0xFFD4A017)) {
                when (r.state) {
                    "tie" -> r.candidates.forEach { c ->
                        CheckRow(title = c.title, sub = null, done = false, enabled = !busy, onTap = { act { container.sessionRepository.selectCoop(c.id) } })
                    }
                    "earned" -> CheckActionRow(
                        title = goalTitle,
                        sub = "Earned",
                        button = "Plan it",
                        enabled = !busy && r.goal != null,
                        onClick = { planning = true },
                    )
                    "planned" -> CheckRow(
                        title = goalTitle,
                        sub = r.goal?.plannedLabel ?: r.sub,
                        done = false,
                        enabled = r.passed && !busy && r.proposalId != null,
                        onTap = { r.proposalId?.let { id -> act { container.sessionRepository.grantCoop(id) } } },
                        trailing = {
                            if (r.goal != null) {
                                if (r.passed) {
                                    NoPill(label = "Not yet", enabled = !busy) { planning = true }
                                } else {
                                    androidx.compose.material3.IconButton(onClick = { planning = true }) {
                                        Icon(KairosIcons.Calendar, contentDescription = "Change day", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            } else {
                                androidx.compose.material3.TextButton(onClick = onOpenCoop) { Text("Open") }
                            }
                        },
                    )
                }
                error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
        }

        money?.let { m ->
            CheckCard("Money", TileGreen) {
                CheckActionRow(
                    title = if (m.pendingApprovals > 0) "${m.pendingApprovals} to approve" else "Bible rewards",
                    sub = when {
                        m.pendingApprovals > 0 && m.rewardMonths > 0 -> "And Bible rewards to grant"
                        m.pendingApprovals > 0 -> "Transactions"
                        else -> "To grant"
                    },
                    button = "Review",
                    enabled = true,
                    onClick = onOpenMoney,
                )
            }
        }

        // Always here (0.625): the quick way to go shopping.
        CheckCard("Shopping", Color(0xFFF59E0B)) {
            // Rows tap through to that store's list (0.633), chevron on the right.
            d.shoppingTrips.forEach { t ->
                StoreRow(
                    name = t.storeName,
                    sub = "${t.got} of ${t.total} in the cart",
                    onClick = {
                        container.pendingGroceryStore.value = t.storeId
                        onOpenGroceries()
                    },
                )
            }
            // Each store's list size when no one's shopping it (0.627), to keep
            // an eye on the lists and jump in to add things.
            d.shoppingStores.forEach { st ->
                StoreRow(
                    name = st.storeName,
                    sub = if (st.count == 0) "Nothing on the list" else "${st.count} ${if (st.count == 1) "item" else "items"}",
                    onClick = {
                        container.pendingGroceryStore.value = st.storeId
                        onOpenGroceries()
                    },
                )
            }
            // Someone else shopping (0.639) shows in Go shopping's place; Go
            // shopping stays, quieter, while another store is free to shop.
            d.shoppingOthers.forEach { o ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFFF59E0B).copy(alpha = 0.12f))
                        .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.4f), RoundedCornerShape(50))
                        .clickable {
                            container.pendingGroceryStore.value = o.storeId
                            onOpenGroceries()
                        }
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFF59E0B)))
                    Spacer(Modifier.width(8.dp))
                    Text("${o.shopperName} is shopping ${o.storeName}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(8.dp))
                    Text("${o.got} of ${o.total}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (d.shoppingOthers.isEmpty()) {
                Button(
                    onClick = {
                        container.pendingShopPick.value = true
                        onOpenGroceries()
                    },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).heightIn(min = 48.dp),
                ) { Text("Go shopping") }
            } else if (d.shoppingStores.isNotEmpty()) {
                OutlinedButton(
                    onClick = {
                        container.pendingShopPick.value = true
                        onOpenGroceries()
                    },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).heightIn(min = 48.dp),
                ) { Text("Go shopping") }
            }
        }

        d.programPlan?.let { p ->
            val (title, sub) = programPlanLine(p)
            CheckCard("Workouts", Color(0xFF9F1239)) {
                CheckActionRow(
                    title = title,
                    sub = sub,
                    button = if (p.state == "plan") "Plan" else "Open",
                    enabled = true,
                    onClick = if (p.state == "plan") onPlanNext else onOpenWorkouts,
                )
            }
        }

        d.rollover?.let { ro ->
            CheckCard("School", Color(0xFF7C3AED)) {
                Column(Modifier.padding(vertical = 8.dp)) {
                    Text("Start the new school term", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        "On the website" + (ro.fromTermName?.let { " \u00b7 after $it" } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    val goal = d?.familyReward?.goal
    if (planning && goal != null) {
        com.kairos.app.ui.character.PlanDialog(
            goal = goal,
            onSave = { date, time, cal ->
                planning = false
                act { container.sessionRepository.planCoop(proposalId = goal.id, date = date, time = time, addToCalendar = cal) }
            },
            onDismiss = { planning = false },
        )
    }
}

/** "Didn't go", "Missed", "Not yet" (0.626): the small red pill beside a check. */
@Composable
private fun NoPill(label: String, enabled: Boolean, onClick: () -> Unit) {
    val red = MaterialTheme.colorScheme.error
    Text(
        label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = if (enabled) red else red.copy(alpha = 0.4f),
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .border(1.dp, red.copy(alpha = 0.3f), RoundedCornerShape(999.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

/**
 * One question at a time (0.606). A class: did you attend, and any work
 * assigned. A sport: did you go; Yes logs it, then how hard it was. Skip for
 * now moves on; answering moves to the next.
 */
@Composable
private fun ActionAskDialog(
    d: com.kairos.app.data.remote.dto.DashboardDto,
    key: String,
    ui: HomeUiState,
    vm: HomeViewModel,
    onGo: (String?) -> Unit,
) {
    val asks = actionAsks(d)
    // A sport answered Yes leaves the list but stays here for "how hard?".
    val feel = ui.sportFeel.firstOrNull { "s|${it.eventId}|${it.dateISO}" == key }
    val ask = asks.firstOrNull { it.key == key }
    if (ask == null && feel == null) {
        // Answered (or gone): on to the next, outside composition.
        androidx.compose.runtime.LaunchedEffect(key) { onGo(asks.firstOrNull()?.key) }
        return
    }
    val idx = asks.indexOfFirst { it.key == key }
    val next = asks.getOrNull(idx + 1)?.key ?: asks.firstOrNull { it.key != key }?.key
    com.kairos.app.ui.common.AnimatedDialog(onDismissRequest = {
        feel?.let { vm.closeSportFeel(it.eventId) }
        onGo(null)
    }) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (asks.isNotEmpty() && idx >= 0) {
                    Text("${idx + 1} of ${asks.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                when {
                    feel != null -> {
                        com.kairos.app.ui.workout.EffortChooser(
                            question = "How hard was ${feel.title.ifBlank { "it" }}?",
                            effort = feel.effort,
                            hurt = feel.hurt,
                            onChange = { e, h ->
                                vm.sportFeedback(eventId = feel.eventId, effort = e, hurt = h)
                                if (e != null && e != feel.effort) {
                                    vm.closeSportFeel(feel.eventId)
                                    onGo(asks.firstOrNull { it.key != key }?.key)
                                }
                            },
                        )
                        androidx.compose.material3.TextButton(onClick = {
                            vm.closeSportFeel(feel.eventId)
                            onGo(asks.firstOrNull { it.key != key }?.key)
                        }) { Text("Skip") }
                    }
                    ask is Ask.Sport -> {
                        val busy = ui.busyIds.contains("sport-${ask.s.eventId}-${ask.s.dateISO}")
                        Text(ask.s.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(askWhen(ask, d.date), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Did you play?", style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { vm.answerSport(ask.s.eventId, ask.s.dateISO, true) },
                                enabled = !busy,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) { Text("Yes") }
                            OutlinedButton(
                                onClick = {
                                    vm.answerSport(ask.s.eventId, ask.s.dateISO, false)
                                    onGo(next)
                                },
                                enabled = !busy,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) { Text("No") }
                        }
                    }
                    ask is Ask.Class -> ClassAsk(ask.c, d.date, ui, vm, onDone = { onGo(next) })
                }
                if (feel == null && asks.size > 1) {
                    androidx.compose.material3.TextButton(onClick = { onGo(next) }) { Text("Skip for now") }
                }
            }
    }
}

/** "After class": attended, and any work assigned (it becomes a school item). */
@Composable
private fun ClassAsk(
    c: com.kairos.app.data.remote.dto.ClassPromptDto,
    today: String,
    ui: HomeUiState,
    vm: HomeViewModel,
    onDone: () -> Unit,
    /** 0.626: already answered (the check on the Action items page): no
     *  heading or "Did you attend?", just the work. */
    attendedPreset: Boolean? = null,
) {
    var attended by remember(c.classId, c.dateISO) { mutableStateOf(attendedPreset) }
    var hasWork by remember(c.classId, c.dateISO) { mutableStateOf(false) }
    var title by remember(c.classId, c.dateISO) { mutableStateOf("") }
    var type by remember(c.classId, c.dateISO) { mutableStateOf("HOMEWORK") }
    var due by remember(c.classId, c.dateISO) { mutableStateOf(today) }
    var pickingDue by remember { mutableStateOf(false) }
    val busy = ui.busyIds.contains("class-${c.classId}-${c.dateISO}")
    val ready = attended != null && (!hasWork || (title.trim().length >= 2 && due.isNotBlank())) && !busy

    if (attendedPreset == null) {
        Text("After ${c.className}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(c.whenLabel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Did you attend?", style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(true to "Yes", false to "No").forEach { (v, label) ->
                if (attended == v) {
                    Button(onClick = { attended = v }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(label) }
                } else {
                    OutlinedButton(onClick = { attended = v }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(label) }
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth().clickable { hasWork = !hasWork }, verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.Checkbox(checked = hasWork, onCheckedChange = { hasWork = it })
        Text("Work was assigned", style = MaterialTheme.typography.bodyMedium)
    }
    if (hasWork) {
        androidx.compose.material3.OutlinedTextField(
            value = title,
            onValueChange = { title = it.take(120) },
            placeholder = { Text("What's the assignment?") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("HOMEWORK" to "Homework", "ASSIGNMENT" to "Assignment", "TEST" to "Test", "PROJECT" to "Project").forEach { (k, label) ->
                androidx.compose.material3.FilterChip(selected = type == k, onClick = { type = k }, label = { Text(label) })
            }
        }
        OutlinedButton(onClick = { pickingDue = true }) {
            Text("Due ${runCatching { com.kairos.app.ui.common.dueDateShort(due) }.getOrDefault(due)}")
        }
    }
    Button(
        onClick = {
            vm.answerClass(
                com.kairos.app.data.remote.dto.ClassPromptAnswer(
                    classId = c.classId,
                    dateISO = c.dateISO,
                    attended = attended == true,
                    work = if (hasWork) com.kairos.app.data.remote.dto.ClassPromptWork(title = title.trim(), type = type, dueDate = due) else null,
                ),
            )
            onDone()
        },
        enabled = ready,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) { Text("Done") }
    if (pickingDue) {
        val today0 = remember { java.time.LocalDate.now() }
        com.kairos.app.ui.common.QuickDatePickerDialog(
            initial = runCatching { java.time.LocalDate.parse(due) }.getOrNull(),
            minDate = today0.minusDays(30),
            maxDate = today0.plusDays(365),
            title = "Due",
            onPick = {
                due = it.toString()
                pickingDue = false
            },
            onDismiss = { pickingDue = false },
        )
    }
}

/** A store on Action items (0.633): the whole row opens its list. */
@Composable
private fun StoreRow(name: String, sub: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(KairosIcons.ChevronRight, contentDescription = "Open list", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A holiday's icon by the greeting (0.657): the owner's picture, else the
 *  drawn icon's path stroked in the holiday color. */
@Composable
private fun HolidayMark(holiday: com.kairos.app.data.remote.dto.HolidayGreetingDto) {
    val container = com.kairos.app.ui.common.rememberContainer()
    val base = container.sessionRepository.baseUrlRaw
    val image = holiday.image
    if (image != null && base != null) {
        coil.compose.AsyncImage(
            model = com.kairos.app.data.remote.ApiClient.resolveUrl(base, image),
            imageLoader = container.imageLoader,
            contentDescription = holiday.label,
            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            modifier = Modifier.size(34.dp),
        )
        return
    }
    val d = holiday.icon ?: return
    val path = remember(d) { runCatching { androidx.compose.ui.graphics.vector.PathParser().parsePathString(d).toPath() }.getOrNull() } ?: return
    val color = remember(holiday.color) { runCatching { Color(android.graphics.Color.parseColor(holiday.color)) }.getOrDefault(Color(0xFFB45309)) }
    androidx.compose.foundation.Canvas(Modifier.size(30.dp)) {
        // The icon is drawn on a 24 × 24 grid: scaled to the mark's size
        // (DrawTransform's own scale, 0.657.1 — the drawscope extension isn't
        // callable fully qualified).
        val k = size.minDimension / 24f
        drawContext.transform.scale(scaleX = k, scaleY = k, pivot = androidx.compose.ui.geometry.Offset.Zero)
        drawPath(
            path = path,
            color = color,
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = 1.6f,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round,
            ),
        )
    }
}
