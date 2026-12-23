package com.kairos.app.ui.workout

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay

/**
 * A timed movement done a side at a time (v0.449), like a side plank: a
 * stopwatch with Switch. Switch keeps this side's time, counts down the pause,
 * then times the next side, until each of the movement's open sets has a
 * time — then they fill its sets in order. Only this movement: it never runs
 * on into the next one. v0.585: the shared timer face, cues and settings — a
 * get-ready before the first side, 3-2-1 into each side, the floating timer.
 * 0.605.3: also every timed hold on a Core or Isometric day (`sides` false),
 * so each set gets the get-ready and the time to switch.
 * 0.634: one set per run — a single hold, or a side-at-a-time pair (Left,
 * switch, Right) — then it ends and fills that set; sets never run on.
 * The notification and floating window are told at each change from here,
 * not from the screen, so they follow along while the app is in the background.
 */
@Composable
internal fun SidesTimer(
    name: String,
    sets: Int,
    onDone: (List<Int>) -> Unit,
    onClose: () -> Unit,
    /** False (0.605.3): a hold done with both sides at once (a horse stance,
     *  a wall sit). Same get-ready and time to switch between sets; the sets
     *  are numbered instead of Left/Right. */
    sides: Boolean = true,
    /** The set being timed (0.634): "Set 2" on the face. */
    setNo: Int? = null,
) {
    val context = LocalContext.current
    val settings = rememberTimerSettings()
    val cues = rememberTimerCues(settings)
    val gap = settings.switchTime
    val lead = settings.lead
    val leftFirst = !settings.rightFirst
    // idle, lead, run, gap, done
    var phase by remember { mutableStateOf("idle") }
    val times = remember { mutableListOf<Int>() }
    var count by remember { mutableIntStateOf(0) }
    var start by remember { mutableLongStateOf(0L) }
    var shown by remember { mutableIntStateOf(0) }

    fun secs(): Int = ((SystemClock.elapsedRealtime() - start) / 1000).toInt()
    val sideName = { i: Int -> if (!sides) "Set ${i + 1}" else if ((i % 2 == 0) == !settings.rightFirst) "Left" else "Right" }
    // Outside the app: told at each change, from here (0.634).
    fun publish() {
        if (phase == "idle" || phase == "done") {
            TimerLive.clear(context)
            return
        }
        val wait = if (phase == "lead") lead else gap
        val word = when (phase) {
            "lead" -> "Get ready"
            "gap" -> if (sides) "Switch to ${sideName(count)}" else "Next: ${sideName(count)}"
            else -> if (sets > 1) sideName(count) else "Hold"
        }
        TimerLive.publish(
            context,
            LiveTimer(
                title = name,
                status = word,
                clock = clockText(if (phase == "run") secs() else wait - secs()),
                endAt = if (phase == "run") null else TimerLive.wallAt(start + wait * 1000L),
                startedAt = if (phase == "run") System.currentTimeMillis() - (SystemClock.elapsedRealtime() - start) else null,
                running = true,
            ),
        )
    }
    fun finish() {
        phase = "done"
        cues.finish()
        publish()
        onDone(times.toList())
    }
    fun go() {
        cues.work()
        start = SystemClock.elapsedRealtime()
        shown = 0
        phase = "run"
        publish()
    }

    LaunchedEffect(phase) {
        var lastLeft = -1
        while (phase == "run" || phase == "gap" || phase == "lead") {
            delay(200)
            if (phase == "run") {
                shown = secs()
            } else {
                val wait = if (phase == "lead") lead else gap
                val left = wait - secs()
                shown = left.coerceAtLeast(0)
                if (left <= 0) {
                    go()
                } else if (left != lastLeft) {
                    if (left <= 3) cues.tick()
                    lastLeft = left
                }
            }
        }
    }
    val side = { i: Int -> if (!sides) "Set ${i + 1}" else if ((i % 2 == 0) == leftFirst) "Left" else "Right" }
    // "Left side" / "Set 2"
    val label = { i: Int -> if (sides) "${side(i)} side" else side(i) }
    val n = count + 1
    val status = when (phase) {
        "idle" -> "Ready"
        "lead" -> "Get ready"
        "gap" -> if (sides) "Switch to ${side(count)}" else "Next: ${side(count)}"
        "done" -> "Done"
        else -> if (!sides && sets == 1) "Hold" else side(count)
    }

    DisposableEffect(Unit) { onDispose { TimerLive.clear(context) } }

    val buttons = when (phase) {
        "idle" -> listOf(
            TimerButton(label = "Start", filled = true, onClick = {
                if (lead > 0) {
                    start = SystemClock.elapsedRealtime()
                    shown = lead
                    phase = "lead"
                    publish()
                } else {
                    go()
                }
            }),
        )
        "done" -> listOf(TimerButton(label = "Close", filled = true, onClick = onClose))
        // One hold (0.634), or the last side (0.652: Done and Finish did the
        // same): one button ends it.
        else -> if (sets == 1 || n >= sets) listOf(
            TimerButton(label = "Done", filled = true, enabled = phase == "run" || sets > 1, weight = 1.4f, onClick = {
                if (phase == "run") times.add(maxOf(1, secs()))
                count = times.size
                finish()
            }),
        ) else listOf(
            TimerButton(label = "Done", onClick = {
                if (phase == "run") times.add(maxOf(1, secs()))
                count = times.size
                finish()
            }),
            TimerButton(
                label = if (n >= sets) "Finish" else if (sides) "Switch" else "Next set",
                filled = true,
                enabled = phase == "run",
                weight = 1.4f,
                onClick = {
                    times.add(maxOf(1, secs()))
                    count = times.size
                    if (times.size >= sets) {
                        finish()
                    } else {
                        cues.rest()
                        start = SystemClock.elapsedRealtime()
                        shown = gap
                        phase = "gap"
                        publish()
                    }
                },
            ),
        )
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        TimerFace(
            family = false,
            caption = when {
                setNo != null -> "Set $setNo"
                else -> "Set ${minOf(n, sets)} of $sets"
            },
            heading = name,
            clock = clockText(shown),
            state = when (phase) {
                "idle" -> TimerState.IDLE
                "lead", "gap" -> TimerState.READY
                "done" -> TimerState.DONE
                else -> TimerState.WORK
            },
            word = status,
            progress = when (phase) {
                "lead" -> if (lead > 0) shown / lead.toFloat() else 0f
                "gap" -> if (gap > 0) shown / gap.toFloat() else 0f
                else -> null
            },
            bar = if (sets > 1) (if (phase == "done") sets else count) to sets else null,
            now = if (sets > 1 && (phase == "run" || phase == "gap" || phase == "lead")) label(count) else null,
            next = if ((phase == "run" || phase == "gap" || phase == "lead") && n < sets) label(count + 1) else null,
            buttons = buttons,
            onBack = onClose,
        ) { ink ->
            if (phase == "idle") {
                // On the face, like every timer (0.643.4): the get-ready, and
                // the time to switch for a side-at-a-time hold only.
                Text("Get ready", color = ink.soft, fontSize = 13.sp)
                SecondChips(options = TIMER_LEADS, value = settings.lead, ink = ink) { settings.saveLead(it) }
                if (sides) {
                    Text("Time to switch sides", color = ink.soft, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
                    SecondChips(options = SWITCH_TIMES, value = gap, ink = ink) { settings.saveSwitchTime(it) }
                }
            }
            if (count > 0) {
                Text(
                    times.mapIndexed { i, t -> "${side(i)} ${clockText(t)}" }.joinToString(" \u00b7 "),
                    color = ink.soft,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }
}
