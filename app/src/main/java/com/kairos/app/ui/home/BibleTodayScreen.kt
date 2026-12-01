package com.kairos.app.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kairos.app.data.remote.dto.ReadingTodayDto
import com.kairos.app.ui.bible.formatShortISO
import com.kairos.app.ui.common.rememberContainer
import com.kairos.app.ui.nav.KairosIcons
import com.kairos.app.ui.nav.sectionFor
import com.kairos.app.ui.theme.KairosThemeState
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ReadGreen = Color(0xFF16A34A)
private val MinePurple = Color(0xFF7C3AED)

/**
 * Today's reading (0.604), opened from the Bible home tile: one card per plan
 * (the family's, then the person's own), today's reading with a big check, and
 * missed days inside that plan's card. Plans and progress stay on the Bible
 * reading page.
 */
@Composable
fun BibleTodayScreen(onBack: () -> Unit, onOpenPlans: () -> Unit) {
    val container = rememberContainer()
    val repo = container.sessionRepository
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<ReadingTodayDto?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    suspend fun reload() {
        runCatching { repo.readingToday() }
            .onSuccess { data = it; error = null }
            .onFailure { if (data == null) error = "Couldn't load today's reading." }
    }
    fun act(work: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            runCatching { work() }.onFailure { error = "Couldn't save. Try again." }
            reload()
            busy = false
        }
    }
    LaunchedEffect(Unit) { reload() }
    BackHandler(onBack = onBack)

    WorkDetailScaffold("Today's reading", KairosIcons.Bible, sectionFor("bible").color, onBack) {
        val d = data
        val todayLabel = LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US))
        Text("Today · $todayLabel", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        if (d == null) {
            if (error == null) {
                Text("Loading…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@WorkDetailScaffold
        }
        val fam = d.family
        val mine = d.personal
        val hasFamily = fam.today.isNotEmpty() || fam.late.isNotEmpty()
        val hasMine = mine != null && (mine.today != null || mine.late.isNotEmpty())

        if (hasFamily) {
            PlanCard("Family plan", KairosThemeState.accent, fam.plan) {
                fam.today.forEach { r ->
                    ReadingRow(r.passage, "Today", done = r.done, big = true, busy = busy) {
                        act { if (r.done) repo.uncompleteTask(r.id) else repo.completeTask(r.id) }
                    }
                }
                if (fam.late.isNotEmpty()) {
                    CatchUp(fam.late.size, busy, onAll = { act { fam.late.forEach { repo.completeTask(it.id) } } }) {
                        fam.late.forEachIndexed { i, r ->
                            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.error.copy(alpha = 0.15f))
                            ReadingRow(r.passage, formatShortISO(r.dueISO), done = false, late = true, busy = busy) {
                                act { repo.completeTask(r.id) }
                            }
                        }
                    }
                }
            }
        }
        if (mine != null && hasMine) {
            PlanCard("Your plan", MinePurple, mine.plan.ifBlank { null }) {
                mine.today?.let { t ->
                    ReadingRow(t.passage, "Today", done = t.read, big = true, busy = busy) {
                        act { repo.markReading(t.passage, !t.read, t.iso) }
                    }
                }
                if (mine.late.isNotEmpty()) {
                    CatchUp(mine.late.size, busy, onAll = { act { mine.late.forEach { repo.markReading(it.passage, true, it.iso) } } }) {
                        mine.late.forEachIndexed { i, r ->
                            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.error.copy(alpha = 0.15f))
                            ReadingRow(r.passage, formatShortISO(r.iso), done = false, late = true, busy = busy) {
                                act { repo.markReading(r.passage, true, r.iso) }
                            }
                        }
                    }
                }
            }
        }
        if (!hasFamily && !hasMine) {
            Text("No reading today.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = onOpenPlans, modifier = Modifier.fillMaxWidth()) {
            Text("Plans and progress ›", fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun PlanCard(label: String, color: Color, right: String?, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(color))
            Text(
                label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            right?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        content()
    }
}

@Composable
private fun CatchUp(count: Int, busy: Boolean, onAll: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val red = MaterialTheme.colorScheme.error
    Column(
        Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(red.copy(alpha = 0.05f))
            .border(1.dp, red.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "$count day${if (count == 1) "" else "s"} to catch up",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = red,
                modifier = Modifier.weight(1f),
            )
            Text(
                when (count) {
                    1 -> "Mark read"
                    2 -> "Mark both read"
                    else -> "Mark all read"
                },
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = KairosThemeState.accent,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(enabled = !busy, onClick = onAll).padding(4.dp),
            )
        }
        content()
    }
}

@Composable
private fun ReadingRow(
    title: String,
    sub: String,
    done: Boolean,
    busy: Boolean,
    big: Boolean = false,
    late: Boolean = false,
    onTap: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = !busy, onClick = onTap)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (done) {
            Box(Modifier.size(28.dp).clip(CircleShape).background(ReadGreen), contentAlignment = Alignment.Center) {
                Icon(KairosIcons.Check, contentDescription = "Read", tint = Color.White, modifier = Modifier.size(16.dp))
            }
        } else {
            Box(Modifier.size(28.dp).clip(CircleShape).border(2.dp, MaterialTheme.colorScheme.outline, CircleShape))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = if (big) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                fontWeight = if (big) FontWeight.Bold else FontWeight.SemiBold,
                color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (done) TextDecoration.LineThrough else null,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                sub,
                style = MaterialTheme.typography.labelSmall,
                color = if (late) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
