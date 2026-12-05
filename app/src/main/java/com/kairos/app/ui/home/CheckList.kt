package com.kairos.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kairos.app.ui.nav.KairosIcons
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * The check-off pages' pieces (0.608), taken from Today's reading so Bible,
 * Chores and Tasks look and tick the same: a card per group with a dot and a
 * small label, rows with a big round check (tap anywhere on the row), and late
 * items in a red "N to catch up" box inside the card. No "mark all" here;
 * that's Bible's alone.
 */

private val CheckGreen = Color(0xFF16A34A)

/** "Today · Fri, Dec 4", and a green line when everything's done. */
@Composable
internal fun CheckTodayLine(allDone: Boolean) {
    val label = LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US))
    Column {
        Text("Today · $label", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        if (allDone) {
            Text("All done today", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = CheckGreen)
        }
    }
}

/** Up for grabs (amber, a hand) or Your turn (red, "!"), 0.610: the same
 *  colors as the boxes on the Chores tile. */
internal enum class CheckTone { PLAIN, GRABS, TURN }

private val TurnRed = Color(0xFFDC2626)
private val GrabsAmber = Color(0xFFF59E0B)
private val GrabsText = Color(0xFFB45309)

@Composable
internal fun CheckCard(label: String, color: Color, tone: CheckTone = CheckTone.PLAIN, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val edge = when (tone) {
        CheckTone.TURN -> TurnRed
        CheckTone.GRABS -> GrabsAmber
        CheckTone.PLAIN -> null
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(androidx.compose.foundation.layout.IntrinsicSize.Min)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .then(if (edge != null) Modifier.background(edge.copy(alpha = if (tone == CheckTone.TURN) 0.06f else 0.10f)) else Modifier)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
    ) {
        if (edge != null) Box(Modifier.width(4.dp).fillMaxHeight().background(edge))
        Column(Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (tone) {
                    CheckTone.TURN -> Box(Modifier.size(16.dp).clip(CircleShape).background(TurnRed), contentAlignment = Alignment.Center) {
                        Text("!", color = Color.White, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelSmall)
                    }
                    CheckTone.GRABS -> Icon(KairosIcons.Hand, contentDescription = null, tint = GrabsText, modifier = Modifier.size(14.dp))
                    CheckTone.PLAIN -> Box(Modifier.size(7.dp).clip(CircleShape).background(color))
                }
                Text(
                    label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = when (tone) {
                        CheckTone.TURN -> TurnRed
                        CheckTone.GRABS -> GrabsText
                        CheckTone.PLAIN -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            content()
        }
    }
}

/** A row with the big round check; [trailing] sits outside the tap area. */
@Composable
internal fun CheckRow(
    title: String,
    sub: String?,
    done: Boolean,
    enabled: Boolean,
    onTap: () -> Unit,
    big: Boolean = false,
    late: Boolean = false,
    trailing: @Composable RowScope.() -> Unit = {},
    /** Always open (0.610): times done today, in the circle, in [countColor]. */
    count: Int = 0,
    countColor: Color = Color.Unspecified,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .clickable(enabled = enabled, onClick = onTap)
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (done) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(CheckGreen), contentAlignment = Alignment.Center) {
                    Icon(KairosIcons.Check, contentDescription = "Done", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            } else if (count > 0) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape).background(countColor.copy(alpha = 0.08f)).border(2.dp, countColor, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("$count", color = countColor, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelLarge)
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
                if (!sub.isNullOrBlank()) {
                    Text(
                        sub,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (late) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        trailing()
    }
}

/** A row with a button instead of a check (Done, Claim, Do it now). */
@Composable
internal fun CheckActionRow(
    title: String,
    sub: String?,
    button: String,
    enabled: Boolean,
    onClick: () -> Unit,
    subColor: Color = Color.Unspecified,
    extra: @Composable RowScope.() -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!sub.isNullOrBlank()) {
                Text(
                    sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (subColor == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else subColor,
                )
            }
        }
        extra()
        Button(onClick = onClick, enabled = enabled, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
            Text(button)
        }
    }
}

/** Late items inside their card: "2 chores to catch up". */
@Composable
internal fun CatchUpBox(count: Int, one: String, many: String, content: @Composable ColumnScope.() -> Unit) {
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
        Text(
            "$count ${if (count == 1) one else many} to catch up",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = red,
        )
        content()
    }
}

/** A thin divider between rows in a catch-up box. */
@Composable
internal fun CatchUpDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.error.copy(alpha = 0.15f))
}

/** "All chores ›" at the bottom, to the full list. */
@Composable
internal fun CheckMoreLink(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text("$label ›", fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}
