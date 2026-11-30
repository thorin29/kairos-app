package com.kairos.app.ui.workout

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.kairos.app.data.remote.dto.ElevationDto
import com.kairos.app.ui.common.AnimatedDialog
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Up = Color(0xFF2F6B3A)
private val Down = Color(0xFF8A5A2B)

private fun ft(v: Int): String = String.format(java.util.Locale.US, "%,d ft", v)

/**
 * Elevation on the Track screen (v0.598), from the barometer: climb,
 * descent and height now while going (with grade and climbing pace), the
 * profile with a "you are here" dot; on the summary the highest and lowest
 * points and the steepest stretch instead.
 */
@Composable
internal fun ElevCard(e: ElevStats, live: Boolean) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("ELEVATION", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth()) {
                ElevStat(value = "↑ ${ft(e.gainFt)}", label = "Climb", color = Up, modifier = Modifier.weight(1f))
                ElevStat(value = "↓ ${ft(e.lossFt)}", label = "Descent", color = Down, modifier = Modifier.weight(1f))
                if (live) ElevStat(value = e.nowFt?.let { ft(it) } ?: "—", label = "Now", modifier = Modifier.weight(1f))
            }
            if (!live && e.highFt != null && e.lowFt != null) {
                Row(Modifier.fillMaxWidth()) {
                    ElevStat(value = ft(e.highFt), label = "Highest", modifier = Modifier.weight(1f))
                    ElevStat(value = ft(e.lowFt), label = "Lowest", modifier = Modifier.weight(1f))
                }
            }
            if (live) {
                val g = e.gradePct
                val line = when {
                    g == null -> null
                    g >= 2 -> "Climbing $g%" + if (e.climbFtPerHr > 0) " · ${String.format(java.util.Locale.US, "%,d", e.climbFtPerHr)} ft/hr" else ""
                    g <= -2 -> "Descending ${-g}%"
                    else -> "Level"
                }
                if (line != null) {
                    Text(
                        line,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
            }
            ElevProfile(points = e.profile, here = live)
            if (!live) {
                if (e.steepestPct > 0) ElevRow(label = "Steepest stretch", value = "${e.steepestPct}% · mile ${e.steepestAtMi}")
                if (e.climbFtPerHr > 0) ElevRow(label = "Climbing pace", value = String.format(java.util.Locale.US, "%,d ft/hr", e.climbFtPerHr))
            }
        }
    }
}

@Composable
private fun ElevStat(value: String, label: String, modifier: Modifier, color: Color = Color.Unspecified) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace, color = color, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ElevRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

/** Height over distance; `here` marks the end (where they are now). */
@Composable
internal fun ElevProfile(points: List<Pair<Double, Double>>, here: Boolean) {
    if (points.size < 2) return
    val dot = MaterialTheme.colorScheme.onSurface
    Column {
        Canvas(Modifier.fillMaxWidth().height(96.dp)) {
            val maxX = points.maxOf { it.first }.takeIf { it > 0 } ?: 1.0
            val lo = points.minOf { it.second } - 20
            val hi = points.maxOf { it.second } + 20
            fun at(p: Pair<Double, Double>) = Offset(
                (p.first / maxX * size.width).toFloat(),
                (size.height - (p.second - lo) / (hi - lo) * size.height).toFloat(),
            )
            val line = Path().apply {
                points.forEachIndexed { i, p -> if (i == 0) moveTo(at(p).x, at(p).y) else lineTo(at(p).x, at(p).y) }
            }
            val area = Path().apply {
                addPath(line)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(area, Up.copy(alpha = 0.13f))
            drawPath(line, Up, style = Stroke(width = 2.dp.toPx()))
            if (here) {
                val end = at(points.last())
                drawCircle(Color.White, radius = 6.dp.toPx(), center = end)
                drawCircle(dot, radius = 4.dp.toPx(), center = end)
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text("0 mi", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(
                String.format(java.util.Locale.US, "%.1f mi", points.last().first),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * A tracked outing's or trip day's elevation, opened from Recent workouts
 * (v0.598): climb, descent, high, low, the profile, steepest stretch and
 * climbing pace.
 */
@Composable
internal fun ElevationDialog(title: String, sessionId: String, load: suspend (String) -> ElevationDto?, onDismiss: () -> Unit) {
    var state by remember { mutableStateOf<Result<ElevationDto?>?>(null) }
    LaunchedEffect(sessionId) { state = runCatching { load(sessionId) } }
    AnimatedDialog(
        onDismissRequest = onDismiss,
        title = title,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    ) {
        val e = state?.getOrNull()
        when {
            state == null -> Text("Loading elevation…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            state?.isFailure == true -> Text("Couldn't load it. Try again.", color = MaterialTheme.colorScheme.error)
            e == null -> Text("No elevation for this one.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    ElevStat(value = "↑ ${ft(e.gainFt)}", label = "Climb", color = Up, modifier = Modifier.weight(1f))
                    ElevStat(value = "↓ ${ft(e.lossFt)}", label = "Descent", color = Down, modifier = Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth()) {
                    ElevStat(value = ft(e.highFt), label = "Highest", modifier = Modifier.weight(1f))
                    ElevStat(value = ft(e.lowFt), label = "Lowest", modifier = Modifier.weight(1f))
                }
                ElevProfile(points = e.profile.mapNotNull { p -> if (p.size >= 2) p[0] to p[1] else null }, here = false)
                if (e.steepestPct > 0) ElevRow(label = "Steepest stretch", value = "${e.steepestPct}% · mile ${e.steepestAtMi}")
                if (e.climbFtPerHr > 0) ElevRow(label = "Climbing pace", value = String.format(java.util.Locale.US, "%,d ft/hr", e.climbFtPerHr))
                Text(
                    if (e.source == "baro") "From the phone's barometer" else "From the map's terrain",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
