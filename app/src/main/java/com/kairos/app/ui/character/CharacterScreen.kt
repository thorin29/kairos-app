package com.kairos.app.ui.character

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.kairos.app.ui.theme.KairosThemeState
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.SubcomposeAsyncImage
import com.kairos.app.data.remote.ApiClient
import com.kairos.app.data.remote.dto.CharCompanionDto
import com.kairos.app.data.remote.dto.FamilyGoalDto
import com.kairos.app.data.remote.dto.CharacterDto
import com.kairos.app.data.remote.dto.PersonDto
import com.kairos.app.ui.common.PersonAvatar
import com.kairos.app.ui.common.rememberContainer
import com.kairos.app.ui.nav.KairosIcons
import com.kairos.app.ui.common.LogoMenuButton


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharacterScreen(person: PersonDto, onOpenDrawer: () -> Unit, onOpenGallery: () -> Unit, onOpenCoop: () -> Unit) {
    val container = rememberContainer()
    val vm: CharacterViewModel = viewModel(
        factory = viewModelFactory { initializer { CharacterViewModel(container.sessionRepository, container.payloadCache) } },
    )
    val ui by vm.ui.collectAsState()
    // A swap in the gallery changes the active companion behind this page's
    // back (the view model survives the trip there), so reload when it does.
    val companionRevision by container.companionRevision.collectAsState()
    androidx.compose.runtime.LaunchedEffect(companionRevision) {
        if (companionRevision > 0) vm.load()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(ui.data?.seasonName?.ifBlank { null }?.let { "This month \u00b7 $it" } ?: "This month") },
                navigationIcon = { LogoMenuButton(onClick = onOpenDrawer) },
            )
        },
    ) { inner ->
        Box(Modifier.padding(inner).fillMaxSize()) {
            val data = ui.data
            when {
                ui.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                data == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(ui.error ?: "Couldn't load your character.")
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { vm.load() }) { Text("Retry") }
                    }
                }
                else -> CharacterContent(person, ui, vm, onOpenGallery, onOpenCoop)
            }
        }
    }
}

@Composable
private fun CharacterContent(person: PersonDto, ui: CharacterUiState, vm: CharacterViewModel, onOpenGallery: () -> Unit, onOpenCoop: () -> Unit) {
    val data = ui.data ?: return
    val c = data.companion
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // The family goal moved to Summary (v0.529).
        CompanionCard(c)

        // Actions below the card — only what applies. Same card design throughout.
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (c.eggReady) {
                CharAction(KairosIcons.Egg, "Hatch", Modifier.weight(1f), highlighted = true, enabled = !ui.busy) { vm.hatch("new") }
            }
            // Only a fully grown, not-yet-deepened companion. One still growing
            // has not earned it; one already deepened has nothing left to deepen.
            // The server refuses both too — this just keeps the button honest.
            if (c.phase == "adult" && c.active) {
                CharAction(
                    KairosIcons.Palette,
                    "Deepen",
                    Modifier.weight(1f),
                    enabled = !ui.busy,
                ) { vm.hatch("deepen") }
            }
            CharAction(KairosIcons.Trophy, "Gallery", Modifier.weight(1f)) { onOpenGallery() }
        }

        ui.message?.let { msg ->
            Text(msg, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF047857), modifier = Modifier.fillMaxWidth())
        }

        PersonCard(person, data)
    }
}

@Composable
private fun CharAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val tint = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    OutlinedCard(onClick = onClick, enabled = enabled, modifier = modifier.height(76.dp)) {
        Column(
            Modifier.fillMaxSize().padding(8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(6.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
internal fun FamilyGoalCard(goal: FamilyGoalDto, onClick: () -> Unit) {
    OutlinedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("\uD83C\uDFC6", style = MaterialTheme.typography.titleMedium)
            Column(Modifier.weight(1f)) {
                Text("Family goal", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text(
                    goal.text.ifBlank { "Propose and vote on a family reward" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (goal.kids != null) {
                Text(goal.kids, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // v0.620: family rewards done, as a gold count pill.
            if (goal.rewardsDone > 0) {
                Text(
                    "\uD83C\uDFC6 ${goal.rewardsDone}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF7A5600),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFFFDF3D6))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun CompanionCard(c: CharCompanionDto) {
    val container = rememberContainer()
    val base = container.sessionRepository.baseUrlRaw
    val glow = parseHex(c.color)

    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(glow.copy(alpha = 0.08f))
            .border(1.5.dp, glow.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (base != null && c.image.isNotBlank()) {
            // A shiny companion is lit from behind, so it reads as rare without
            // having to spot the star. The egg itself is never shiny.
            val gild = c.shiny && c.active
            SubcomposeAsyncImage(
                model = ApiClient.resolveUrl(base, c.image),
                imageLoader = container.imageLoader,
                contentDescription = c.speciesName ?: "Companion egg",
                contentScale = ContentScale.Fit,
                colorFilter = if (gild) {
                    androidx.compose.ui.graphics.ColorFilter.tint(SHINY, androidx.compose.ui.graphics.BlendMode.Overlay)
                } else {
                    null
                },
                modifier = Modifier.fillMaxWidth().height(120.dp)
                    .then(
                        if (gild) {
                            Modifier.background(
                                androidx.compose.ui.graphics.Brush.radialGradient(
                                    listOf(SHINY.copy(alpha = 0.34f), Color.Transparent),
                                ),
                            )
                        } else {
                            Modifier
                        },
                    ),
                loading = {
                    Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                },
                error = {
                    Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                        Text("\uD83E\uDD5A", style = MaterialTheme.typography.displaySmall)
                    }
                },
            )
        }

        // Text-free odds cue: the egg meter glows in the rarity colour the
        // current streak is unlocking — slate, then blue, purple, gold.
        val luckColor = when {
            c.luck >= 0.75 -> Color(0xFFEAB308)
            c.luck >= 0.5 -> Color(0xFF7C3AED)
            c.luck >= 0.25 -> Color(0xFF2563EB)
            else -> Color(0xFF94A3B8)
        }
        if (c.active && c.speciesName != null) {
            Row {
                Text(
                    c.speciesName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (c.shiny) SHINY else MaterialTheme.colorScheme.onSurface,
                )
                if (c.stageName != null) {
                    Text("  \u00b7 ${c.stageName}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (c.shiny) Text("  \u2726", style = MaterialTheme.typography.titleSmall, color = SHINY)
            }
            // ONE row of squares. It fills with GROWTH and breaks at each stage,
            // so the cells tie directly to raising the creature instead of
            // needing a second rail underneath to say so. The colours still come
            // from what earned it, which was always the point of them.
            XpCells(c.xpCells, c.cellGaps, c.pendingFrom)
            if (c.phase == "growing" && c.growthLabel != null) {
                Text(
                    c.growthLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Deepening is the exception: a smaller, separate job, so it gets a
            // short rail of its own rather than reusing the stage row, which is
            // about growth it has already finished.
            if (c.phase == "deepening") {
                PhaseBar(
                    pct = c.incubationPct,
                    phase = c.phase,
                    luckColor = luckColor,
                    modifier = Modifier.width(110.dp),
                )
                Text(
                    if (c.growthLabel != null) "deepening \u00b7 ${c.growthLabel}" else "deepening",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (c.eggReady) {
                Text(
                    "A new egg is ready!",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF047857),
                )
            }
        } else {
            Text("Ready to hatch!", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Bar(1f, luckColor, Modifier.width(180.dp))
        }
    }
}

/** The web's segmented level bar: 20 little squares, filled ones colored by
 *  which domain earned the XP. */
@Composable
private fun XpCells(cells: List<String>, gaps: List<Int> = emptyList(), pendingFrom: Int = Int.MAX_VALUE) {
    val slots = if (cells.isEmpty()) List(20) { "" } else cells
    // The break is extra spacing after a cell rather than an inserted element:
    // an element would take its own width and knock the squares out of a grid.
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        slots.forEachIndexed { i, hex ->
            val filled = hex.isNotBlank()
            Box(
                Modifier.size(10.dp).clip(RoundedCornerShape(2.dp))
                    .background(
                        when {
                            !filled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
                            // Today's growth: lighter, it can still change today.
                            i >= pendingFrom -> parseHex(hex).copy(alpha = 0.45f)
                            else -> parseHex(hex)
                        },
                    ),
            )
            if (gaps.contains(i + 1)) Spacer(Modifier.width(5.dp))
        }
    }
}

@Composable
private fun PersonCard(person: PersonDto, data: CharacterDto) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PersonAvatar(person, size = 52.dp)
                Column(Modifier.weight(1f)) {
                    Text(person.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(data.className, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("LEVEL", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${data.level.level}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                }
            }

            // Character XP
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Bar(data.level.pct.toFloat() / 100f, KairosThemeState.accent, Modifier.fillMaxWidth())
                Text(
                    "${data.level.toNext} XP to level ${data.level.level + 1}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // This month: days of work against the family goal (web 0.603+);
            // the old season tier only for an older server.
            val month = data.month
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (month != null) {
                    val reached = month.target > 0 && month.credit >= month.target
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "This month",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "${fmtDays(month.credit)} / ${month.target} days",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (reached) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Bar(
                        if (month.target > 0) (month.credit / month.target).toFloat().coerceIn(0f, 1f) else 0f,
                        if (reached) Color(0xFF10B981) else KairosThemeState.accent,
                        Modifier.fillMaxWidth(),
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "This month \u00b7 Tier ${data.season.tier} / ${data.season.maxTier}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Bar(
                        data.season.pct.toFloat() / 100f,
                        if (data.season.complete) Color(0xFF10B981) else KairosThemeState.accent,
                        Modifier.fillMaxWidth(),
                    )
                }
            }

            // Stats grid
            if (data.stats.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    data.stats.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            pair.forEach { s ->
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row {
                                        Text(s.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                                        Text("Lv ${s.level}", style = MaterialTheme.typography.labelMedium)
                                    }
                                    Bar(s.pct.toFloat() / 100f, KairosThemeState.accent, Modifier.fillMaxWidth())
                                }
                            }
                            if (pair.size == 1) Box(Modifier.weight(1f))
                        }
                    }
                }
            }

            // Streak + badges
            val chips = buildList {
                if (data.currentStreak > 0) add("\uD83D\uDD25 ${data.currentStreak}-day streak")
                val m = data.month
                if (m != null) {
                    if (m.target > 0 && m.credit >= m.target) add("\uD83C\uDFC6 Month goal reached")
                } else if (data.season.complete) add("\uD83C\uDFC6 Month complete")
                if (data.perfectWeeks > 0) add("\u2B50 ${data.perfectWeeks} perfect ${if (data.perfectWeeks == 1) "week" else "weeks"}")
                data.milestones.forEach { add("\uD83D\uDD25 $it-day streak") }
                data.bestWeekPct?.let { add("\u2B50 Best week ${it.toInt()}%") }
            }
            if (chips.isNotEmpty()) {
                Chips(chips)
            }

            // Mastery
            if (data.masteries.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("MASTERY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    data.masteries.forEach { m ->
                        Text(
                            "${m.title} of ${m.chore}  \u00d7${m.count}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(labels: List<String>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEach { label ->
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
    }
}

@Composable
private fun Bar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    val f = fraction.coerceIn(0f, 1f)
    Box(
        modifier.height(6.dp).clip(RoundedCornerShape(999.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)),
    ) {
        Box(Modifier.fillMaxWidth(f).height(6.dp).clip(RoundedCornerShape(999.dp)).background(color))
    }
}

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

/**
 * Growth, drawn as one segment per stage with a gap between them.
 *
 * The gaps are the point: a hairline tick on a continuous rail read as a seam
 * in the bar, where separate spans say "there are stages here" without a legend
 * anyone has to be taught. While deepening there is one span, because deepening
 * is one span of work.
 *
 * Spans and fills match the web's STAGE_SPANS / spanFills, from
 * CLEAN_DAY_STAGES [0, 6, 12] — two equal stages up to adult.
 */
@Composable
private fun PhaseBar(
    pct: Int,
    phase: String,
    luckColor: Color,
    modifier: Modifier = Modifier,
) {
    val spans = if (phase == "growing") listOf(50f, 50f) else listOf(100f)
    val fillColor = if (phase == "shiny") SHINY else luckColor
    var left = pct.coerceIn(0, 100).toFloat()
    val fills = spans.map { w ->
        val take = left.coerceIn(0f, w)
        left -= take
        if (w > 0f) take / w else 0f
    }
    Row(modifier.height(8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        spans.forEachIndexed { i, w ->
            Box(
                Modifier
                    .weight(w)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0x1F000000)),
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fills[i])
                        .clip(RoundedCornerShape(999.dp))
                        .background(fillColor),
                )
            }
        }
    }
}

/** Days of work, one decimal rounded down ("7.4"; whole numbers bare). */
internal fun fmtDays(v: Double): String {
    val r = kotlin.math.floor(v * 10 + 1e-9) / 10
    return if (r == kotlin.math.floor(r)) r.toInt().toString() else "%.1f".format(r)
}
