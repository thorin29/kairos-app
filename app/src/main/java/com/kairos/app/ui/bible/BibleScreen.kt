package com.kairos.app.ui.bible
import com.kairos.app.ui.common.dueDate

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Card
import androidx.compose.material3.Surface
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.kairos.app.ui.theme.KairosThemeState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kairos.app.data.remote.dto.ReadingGroupDto
import com.kairos.app.data.remote.dto.ReadingStatsDto
import com.kairos.app.ui.common.LogoMenuButton
import com.kairos.app.ui.common.rememberContainer
import com.kairos.app.ui.nav.KairosIcons
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter


/** "#rrggbb" -> Color, defaulting to the family teal on anything unparseable. */
fun parseHexColor(hex: String?): Color {
    val s = hex?.trim()?.removePrefix("#") ?: return KairosThemeState.accent
    return try {
        when (s.length) {
            6 -> Color(("FF$s").toLong(16))
            8 -> Color(s.toLong(16))
            else -> KairosThemeState.accent
        }
    } catch (_: NumberFormatException) {
        KairosThemeState.accent
    }
}


internal fun formatShortISO(iso: String): String = dueDate(iso)

/** A day name relative to today, matching the web ReadingCards.relativeLabel. */
private fun relativeLabel(offset: Int): String = when {
    offset == 0 -> "Today"
    offset == 1 -> "Tomorrow"
    offset == -1 -> "Yesterday"
    offset > 1 -> "In $offset days"
    else -> "${-offset} days ago"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BibleScreen(onOpenDrawer: () -> Unit, refreshKey: Int = 0) {
    val container = rememberContainer()
    val vm: BibleViewModel = viewModel(
        factory = viewModelFactory {
            initializer { BibleViewModel(container.sessionRepository, container.payloadCache) }
        },
    )
    val ui by vm.ui.collectAsState()
    androidx.compose.runtime.LaunchedEffect(refreshKey) { if (refreshKey > 0) vm.load() }
    val snackbar = remember { SnackbarHostState() }
    var personalSub by remember { mutableStateOf<PersonalSub?>(null) }
    var confirmReset by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var exportText by remember { mutableStateOf<String?>(null) }
    val saveExport = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val text = exportText
        if (uri != null && text != null) {
            runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) } }
                .onFailure { vm.showError("Couldn't save the file.") }
        }
        exportText = null
    }
    fun export(mine: Boolean) {
        scope.launch {
            vm.exportPlan(mine)?.let { e ->
                exportText = e.text
                saveExport.launch(e.fileName)
            }
        }
    }
    val actions = PlanActions(
        add = { mine -> personalSub = if (mine) PersonalSub.ADD_MINE else PersonalSub.ADD_FAMILY },
        importExport = { personalSub = PersonalSub.IMPORT_MINE },
        startOver = { mine -> personalSub = if (mine) PersonalSub.START_OVER_MINE else PersonalSub.START_OVER_FAMILY },
        books = { mine -> personalSub = if (mine) PersonalSub.BOOKS_MINE else PersonalSub.BOOKS_FAMILY },
    )

    LaunchedEffect(ui.savedTick) {
        if (ui.savedTick > 0) snackbar.showSnackbar("Updated")
    }
    LaunchedEffect(ui.actionError) {
        ui.actionError?.let { snackbar.showSnackbar(it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Bible reading") },
                navigationIcon = { LogoMenuButton(onClick = onOpenDrawer) },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { inner ->
        Box(Modifier.padding(inner).fillMaxSize()) {
            val data = ui.data
            when {
                ui.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                data == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(ui.loadError ?: "Couldn't load reading.")
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { vm.load() }) { Text("Retry") }
                    }
                }
                else -> {
                    val personal = data.personal
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        if (personal != null) {
                            ProgressTabs(ui.tab, onSelect = vm::setTab)
                        }
                        if (personal == null || ui.tab == BibleTab.FAMILY) {
                            FamilyContent(data = data, tracker = ui.familyTracker, isAdmin = ui.isAdmin, actions = actions)
                        } else {
                            PersonalContent(
                                vm, ui,
                                onCreateEdit = { personalSub = PersonalSub.PLAN },
                                onLog = { personalSub = PersonalSub.LOG },
                                onChoose = { personalSub = PersonalSub.CHOOSE },
                                actions = actions,
                            )
                        }
                    }
                }
            }
        }
    }

    // Full-screen sub-pages opened from the views' buttons and menus.
    val personal = ui.data?.personal
    val today = ui.data?.today ?: ""
    val hasMine = personal?.plan != null
    when (personalSub) {
        PersonalSub.PLAN -> if (personal != null) PersonalSubPage("Reading plan", onBack = { personalSub = null }) {
            PlanWizard(
                vm, personal.plan, today, ui.busy,
                onDone = { personalSub = null },
                onStartOver = { personalSub = PersonalSub.START_OVER_MINE },
            )
        }
        PersonalSub.NEW_PLAN -> if (personal != null) PersonalSubPage("New plan", onBack = { personalSub = null }) {
            PlanWizard(vm, null, today, ui.busy, onDone = { personalSub = null })
        }
        PersonalSub.CHOOSE -> PersonalSubPage("Choose a plan", onBack = { personalSub = null }) {
            ChoosePlanPage(vm = vm, today = today, onDone = { personalSub = null })
        }
        PersonalSub.LOG -> if (personal != null) PersonalSubPage("Log reading", onBack = { personalSub = null }) {
            LogPassageCard(vm = vm, today = today, busy = ui.busy)
            Spacer(Modifier.height(16.dp))
            ui.myTracker?.let { t ->
                ManualRunRow(manual = t.manual, busy = ui.busy, onReset = { confirmReset = true })
                Spacer(Modifier.height(12.dp))
            }
            BookProgress(vm, personal.readKeys, parseHexColor(personal.color), ui.busy)
        }
        PersonalSub.ADD_FAMILY, PersonalSub.ADD_MINE -> PersonalSubPage("Add readings", onBack = { personalSub = null }) {
            AddReadingsPage(
                vm = vm,
                isAdmin = ui.isAdmin,
                hasMine = hasMine,
                today = today,
                startFamily = personalSub == PersonalSub.ADD_FAMILY,
                onDone = { personalSub = null },
            )
        }
        PersonalSub.IMPORT_MINE -> PersonalSubPage("Import / export", onBack = { personalSub = null }) {
            if (hasMine) {
                OutlinedButton(onClick = { export(true) }, modifier = Modifier.fillMaxWidth()) { Text("Export this plan") }
                Spacer(Modifier.height(16.dp))
            }
            ImportPlanPage(vm = vm, today = today, onDone = { personalSub = null })
        }
        PersonalSub.BOOKS_FAMILY, PersonalSub.BOOKS_MINE -> {
            val t = if (personalSub == PersonalSub.BOOKS_MINE) ui.myTracker else ui.familyTracker
            if (t != null) BooksPage(tracker = t, onBack = { personalSub = null })
        }
        PersonalSub.START_OVER_FAMILY, PersonalSub.START_OVER_MINE -> {
            val mine = personalSub == PersonalSub.START_OVER_MINE
            PersonalSubPage("Start over", onBack = { personalSub = null }) {
                StartOverPage(
                    allowNewPlan = mine && hasMine,
                    busy = ui.busy,
                    onCancel = { personalSub = null },
                    onConfirm = { endPlan ->
                        vm.startOver(mine = mine, endPlan = endPlan)
                        personalSub = if (endPlan) PersonalSub.NEW_PLAN else null
                    },
                )
            }
        }
        null -> {}
    }

    if (confirmReset) {
        val chapters = ui.myTracker?.manual?.chapters ?: 0
        com.kairos.app.ui.common.AnimatedDialog(
            onDismissRequest = { confirmReset = false },
            title = "Reset manual reading?",
            confirmButton = { TextButton(onClick = { vm.resetManual(); confirmReset = false }) { Text("Reset") } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        ) { Text("This one ends today with $chapters chapters. What's marked stays counted; the checklist clears.") }
    }
}

private enum class PersonalSub {
    PLAN, NEW_PLAN, CHOOSE, LOG, ADD_FAMILY, ADD_MINE, IMPORT_MINE, BOOKS_FAMILY, BOOKS_MINE, START_OVER_FAMILY, START_OVER_MINE,
}

/** Outlined buttons on a white surface, so they stand out from the page. */
@Composable
private fun whiteButton() = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(containerColor = Color.White)

/** What the Bible views' buttons open; `mine` picks the personal plan over the family's. */
private class PlanActions constructor(
    val add: (Boolean) -> Unit,
    val importExport: () -> Unit,
    val startOver: (Boolean) -> Unit,
    val books: (Boolean) -> Unit,
)

/** A full-screen page (back bar + a white card holding the content) for the
 *  personal reading plan editor and the reading log. */
@Composable
private fun PersonalSubPage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(KairosIcons.ChevronLeft, contentDescription = "Back")
                }
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) { content() }
                }
            }
        }
    }
}

@Composable
private fun ProgressTabs(tab: BibleTab, onSelect: (BibleTab) -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(999.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        TabPill("Family", tab == BibleTab.FAMILY) { onSelect(BibleTab.FAMILY) }
        TabPill("Personal", tab == BibleTab.PERSONAL) { onSelect(BibleTab.PERSONAL) }
    }
}

@Composable
private fun TabPill(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable { onClick() }
            .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 18.dp, vertical = 7.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
        )
    }
}

// ---- Family ----

@Composable
private fun FamilyContent(
    data: com.kairos.app.data.remote.dto.ReadingDto,
    tracker: com.kairos.app.data.remote.dto.TrackerDto?,
    isAdmin: Boolean,
    actions: PlanActions,
) {
    val family = data.family
    if (family.havePlan && family.cards.isNotEmpty()) {
        ReadingDeck(family.cards, family.todayIndex, KairosThemeState.accent)
        family.lastDayISO?.let { last ->
            Text(
                "${family.remaining} days left \u00b7 plan runs out ${formatShortISO(last)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    SectionRow("Family reading", if (family.stats.wholeBible) "Whole Bible read" else null, KairosThemeState.accent)
    // Import / export and new family plans are on the web.
    if (isAdmin && family.havePlan) {
        OutlinedButton(onClick = { actions.add(false) }, colors = whiteButton(), modifier = Modifier.fillMaxWidth()) {
            Text("Add readings")
        }
    }
    if (tracker != null) {
        TrackerSection(tracker = tracker, onOpenBooks = { actions.books(false) })
    } else {
        CoverageCards(family.stats, KairosThemeState.accent)
        GroupsCard(family.stats.groups, KairosThemeState.accent)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReadingDeck(
    cards: List<com.kairos.app.data.remote.dto.ReadingCardDto>,
    todayIndex: Int,
    accent: Color,
) {
    if (cards.isEmpty()) return
    val start = todayIndex.coerceIn(0, (cards.size - 1).coerceAtLeast(0))
    val pager = rememberPagerState(initialPage = start) { cards.size }
    val scope = rememberCoroutineScope()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // "Back to today" only when off the today card.
        Box(Modifier.fillMaxWidth().height(36.dp), contentAlignment = Alignment.CenterEnd) {
            if (pager.currentPage != todayIndex) {
                TextButton(onClick = { scope.launch { pager.animateScrollToPage(todayIndex) } }) {
                    Text("Back to today")
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { scope.launch { pager.animateScrollToPage((pager.currentPage - 1).coerceAtLeast(0)) } },
                enabled = pager.currentPage > 0,
            ) {
                Icon(KairosIcons.ChevronLeft, contentDescription = "Previous day")
            }

            HorizontalPager(
                state = pager,
                modifier = Modifier.weight(1f).height(176.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 28.dp),
                pageSpacing = 10.dp,
            ) { page ->
                val card = cards[page]
                val isActive = page == pager.currentPage
                OutlinedCard(
                    modifier = Modifier.fillMaxSize(),
                    border = androidx.compose.foundation.BorderStroke(
                        if (isActive) 1.5.dp else 1.dp,
                        if (isActive) accent else MaterialTheme.colorScheme.outlineVariant,
                    ),
                ) {
                    Column(
                        Modifier.fillMaxSize().padding(18.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            relativeLabel(page - todayIndex).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isActive) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            card.passage,
                            style = if (isActive) MaterialTheme.typography.headlineSmall
                            else MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            card.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            IconButton(
                onClick = { scope.launch { pager.animateScrollToPage((pager.currentPage + 1).coerceAtMost(cards.size - 1)) } },
                enabled = pager.currentPage < cards.size - 1,
            ) {
                Icon(KairosIcons.ChevronRight, contentDescription = "Next day")
            }
        }
    }
}

// ---- Personal ----

@Composable
private fun PersonalContent(
    vm: BibleViewModel,
    ui: BibleUiState,
    onCreateEdit: () -> Unit,
    onLog: () -> Unit,
    onChoose: () -> Unit,
    actions: PlanActions,
) {
    val data = ui.data ?: return
    val personal = data.personal ?: return
    val color = parseHexColor(personal.color)

    if (personal.havePlan && personal.cards.isNotEmpty()) {
        ReadingDeck(personal.cards, personal.todayIndex, color)
        personal.lastDayISO?.let { last ->
            Text(
                "${personal.remaining} days left \u00b7 plan runs out ${formatShortISO(last)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    SectionRow("Your reading", if (personal.stats.wholeBible) "Whole Bible read" else null, color)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onCreateEdit, colors = whiteButton(), modifier = Modifier.weight(1f)) {
                Text(if (personal.plan != null) "Edit plan" else "Create plan")
            }
            OutlinedButton(onClick = onLog, colors = whiteButton(), modifier = Modifier.weight(1f)) { Text("Log") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = { actions.add(true) },
                enabled = personal.plan != null,
                colors = whiteButton(),
                modifier = Modifier.weight(1f),
            ) { Text("Add readings") }
            OutlinedButton(onClick = actions.importExport, colors = whiteButton(), modifier = Modifier.weight(1f)) {
                Text("Import / export")
            }
        }
        OutlinedButton(onClick = onChoose, colors = whiteButton(), modifier = Modifier.fillMaxWidth()) { Text("Choose a plan") }
    }
    val tracker = ui.myTracker
    if (tracker != null) {
        TrackerSection(tracker = tracker, onOpenBooks = { actions.books(true) })
    } else {
        CoverageCards(personal.stats, color)
        GroupsCard(personal.stats.groups, color)
    }
}

// ---- Shared pieces ----

@Composable
fun SectionHeading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun SectionRow(title: String, trophy: String?, color: Color) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionHeading(title)
        if (trophy != null) TrophyPill(trophy, color)
    }
}

@Composable
private fun TrophyPill(text: String, color: Color) {
    Row(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(KairosIcons.Trophy, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun ProgressBar(percent: Int, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth((percent.coerceIn(0, 100)) / 100f)
                .clip(RoundedCornerShape(999.dp))
                .background(color),
        )
    }
}

@Composable
private fun CoverageCards(stats: ReadingStatsDto, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CoverageCard(stats.ot, color)
        CoverageCard(stats.nt, color)
    }
}

@Composable
private fun CoverageCard(g: ReadingGroupDto, color: Color) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(g.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text("${g.percent}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(8.dp))
            ProgressBar(g.percent, color)
            Spacer(Modifier.height(8.dp))
            Text(
                "${g.read} of ${g.chapters} chapters",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun GroupsCard(groups: List<ReadingGroupDto>, color: Color) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column {
            groups.forEachIndexed { i, g ->
                if (i > 0) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant),
                    )
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        g.label,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.width(104.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    ProgressBar(g.percent, color, Modifier.weight(1f))
                    Text(
                        "${g.percent}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(38.dp),
                        maxLines = 1,
                    )
                    Text(
                        "${g.read}/${g.chapters}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(52.dp),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
