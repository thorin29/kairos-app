package com.kairos.app.ui.games

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kairos.app.data.remote.dto.GameSessionDto
import com.kairos.app.data.remote.dto.GameWeekDayDto
import com.kairos.app.data.remote.dto.GameWeekDto
import com.kairos.app.ui.common.rememberContainer
import com.kairos.app.ui.nav.KairosIcons
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Green = Color(0xFF107C10)

/** A colour per game, the same for the whole week (no teal). */
private val GameColors = listOf(
    Color(0xFF534AB7), Color(0xFFD85A30), Color(0xFFBA7517), Color(0xFFD4537E),
    Color(0xFF378ADD), Color(0xFF639922), Color(0xFF993556), Color(0xFF5E5E5E),
)

private fun hm(m: Int): String {
    val h = m / 60
    val mm = m % 60
    return if (h == 0) "${mm}m" else if (mm == 0) "${h}h" else "${h}h ${mm}m"
}

private val SourceLabel = mapOf("xbox" to "Xbox", "steam" to "Steam", "ally" to "Ally")

/** "9:00 – 10:30 am", "11:30 am – 1:05 pm", in the phone's time zone. */
private fun spanLabel(s: GameSessionDto): String {
    val zone = ZoneId.systemDefault()
    fun parts(iso: String): Pair<String, String>? = runCatching {
        val t = Instant.parse(iso).atZone(zone)
        val h = t.hour
        "${if (h % 12 == 0) 12 else h % 12}:${"%02d".format(t.minute)}" to (if (h < 12) "am" else "pm")
    }.getOrNull()
    val a = parts(s.start) ?: return ""
    if (s.live) return "${a.first} ${a.second} \u2013 now"
    // Cut at screen time (0.904.4): the window the game was open; sent before
    // that, only when it opened.
    if (s.capped && s.openEnd == null) return "from ${a.first} ${a.second}"
    val b = parts(if (s.capped) s.openEnd ?: s.end else s.end) ?: return "${a.first} ${a.second}"
    return if (a.second == b.second) "${a.first} \u2013 ${b.first} ${b.second}" else "${a.first} ${a.second} \u2013 ${b.first} ${b.second}"
}

/** Minutes after local midnight of [date], clamped to the day. */
private fun dayMinute(iso: String, date: String): Float = runCatching {
    val zone = ZoneId.systemDefault()
    val midnight = LocalDate.parse(date).atStartOfDay(zone).toInstant().toEpochMilli()
    ((Instant.parse(iso).toEpochMilli() - midnight) / 60000f).coerceIn(0f, 1440f)
}.getOrDefault(0f)

/**
 * Past weeks and sessions (server 0.904+): the person's week, a week back at
 * a time by the arrows or a swipe on the chart; tapping a day shows its
 * sessions with start and end times, else its games.
 */
@Composable
internal fun WeekBrowser(userId: String) {
    val container = rememberContainer()
    var offset by remember(userId) { mutableStateOf(0) }
    var week by remember(userId) { mutableStateOf<GameWeekDto?>(null) }
    var picked by remember(userId) { mutableStateOf<String?>(null) }
    var failed by remember(userId) { mutableStateOf(false) }
    LaunchedEffect(userId, offset) {
        val w = runCatching { container.sessionRepository.loadGameWeek(userId = userId, offset = offset) }.getOrNull()
        if (w == null) {
            failed = week == null
            return@LaunchedEffect
        }
        week = w
        picked = w.days.lastOrNull { it.minutes > 0 }?.date
    }
    val w = week
    if (w == null) {
        if (failed) Text("Couldn\u2019t load this week.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    fun move(dir: Int) {
        if (dir < 0 && w.older) offset += 1
        if (dir > 0 && w.newer) offset = (offset - 1).coerceAtLeast(0)
    }
    val order = (w.games.map { it.game } + w.days.flatMap { d -> d.sessions.map { it.game } }).distinct()
    fun colorOf(game: String) = GameColors[order.indexOf(game).coerceAtLeast(0) % GameColors.size]
    val max = (w.days.maxOfOrNull { it.minutes } ?: 0).coerceAtLeast(1)
    val diff = w.total - w.previous

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(w.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (w.label != w.range) {
                    Text(w.range, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = { move(dir = -1) }, enabled = w.older) {
                Icon(KairosIcons.ChevronLeft, contentDescription = "Previous week")
            }
            IconButton(onClick = { move(dir = 1) }, enabled = w.newer) {
                Icon(KairosIcons.ChevronRight, contentDescription = "Next week")
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            WeekStat(label = "Week", value = hm(m = w.total))
            WeekStat(label = "Daily average", value = hm(m = w.average))
            WeekStat(label = "Vs week before", value = if (diff == 0) "Same" else (if (diff > 0) "+" else "\u2212") + hm(m = kotlin.math.abs(diff)))
        }
        // The chart: tap a day; swipe right for the week before, left for the next.
        Column(
            Modifier.pointerInput(w.start) {
                var dx = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dx = 0f },
                    onDragEnd = { if (kotlin.math.abs(dx) > 60f) move(dir = if (dx > 0) -1 else 1) },
                ) { _, amount -> dx += amount }
            },
        ) {
            Row(Modifier.fillMaxWidth().height(140.dp), verticalAlignment = Alignment.Bottom) {
                w.days.forEach { d ->
                    val on = d.date == picked
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { picked = d.date }
                            .padding(horizontal = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        if (d.minutes > 0) {
                            Text(hm(m = d.minutes), fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(2.dp))
                        }
                        val h = (d.minutes.toFloat() / max * 110f).dp
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(if (d.minutes > 0) h.coerceAtLeast(3.dp) else 0.dp)
                                .alpha(if (picked != null && !on) 0.55f else 1f)
                                .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                .background(Green),
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                w.days.forEach { d ->
                    val on = d.date == picked
                    Text(
                        d.label,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        fontSize = 10.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        w.days.firstOrNull { it.date == picked }?.let { DayDetail(day = it, colorOf = ::colorOf) }
        if (w.games.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text("TOP GAMES", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            w.games.forEach { g ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(colorOf(game = g.game)))
                    Text(
                        g.game,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(start = 8.dp, end = 12.dp),
                    )
                    Text(hm(m = g.minutes), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun WeekStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DayDetail(day: GameWeekDayDto, colorOf: (String) -> Color) {
    val long = runCatching {
        LocalDate.parse(day.date).format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))
    }.getOrDefault(day.date)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.fillMaxWidth()) {
            Text(long, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(hm(m = day.minutes), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        when {
            day.sessions.isNotEmpty() -> {
                // The day as a 24-hour bar, each session where it fell.
                BoxWithConstraints(
                    Modifier
                        .fillMaxWidth()
                        .height(20.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    day.sessions.forEach { s ->
                        val a = dayMinute(iso = s.start, date = day.date)
                        // A cut session: the whole window it was open, pale with an
                        // outline, as which minutes were play isn't known (0.904.4).
                        val open = s.capped && s.openEnd != null
                        val b = dayMinute(iso = if (open) s.openEnd.orEmpty() else s.end, date = day.date)
                        val c = colorOf(s.game)
                        Box(
                            Modifier
                                .offset(x = maxWidth * (a / 1440f))
                                .width((maxWidth * ((b - a) / 1440f)).coerceAtLeast(3.dp))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (open) c.copy(alpha = 0.25f) else c)
                                .then(if (open) Modifier.border(width = 1.dp, color = c, shape = RoundedCornerShape(3.dp)) else Modifier),
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf("12a", "6a", "12p", "6p", "12a").forEach {
                        Text(it, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                day.sessions.forEach { s ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            spanLabel(s = s),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(118.dp),
                        )
                        Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(colorOf(s.game)))
                        Column(Modifier.weight(1f).padding(start = 8.dp, end = 8.dp)) {
                            Text(s.game, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val counted = when {
                                !s.capped -> null
                                s.openEnd != null -> "open, ${hm(m = s.minutes)} counted"
                                else -> "cut at screen time"
                            }
                            val note = listOfNotNull(s.source?.let { SourceLabel[it] ?: it }, counted).joinToString(" \u00b7 ")
                            if (note.isNotEmpty()) {
                                Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text(hm(m = s.minutes), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                    }
                }
            }
            day.games.isNotEmpty() -> {
                day.games.forEach { g ->
                    Row(Modifier.fillMaxWidth()) {
                        Text(g.game, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 12.dp))
                        Text(hm(m = g.minutes), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                    }
                }
                Text("No start and end times for this day.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            else -> Text("No games.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
