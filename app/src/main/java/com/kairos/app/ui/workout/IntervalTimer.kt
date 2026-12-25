package com.kairos.app.ui.workout

import android.os.SystemClock
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay

/** A movement done on a clock: its open sets, reps, and seconds per set. */
internal data class IntervalMove(val name: String, val sets: Int, val reps: Int, val every: Int)

/** The rest between one clocked movement and the next (S&S: a minute). */
private const val CLOCK_REST = 60

/**
 * Sets on a clock (0.659, the web's IntervalTimer; Simple & Sinister): each
 * set starts on the clock, one every `every` seconds, hands switching each
 * set; a minute's rest, then the next movement. Each set is logged and
 * ticked at its target as its time runs out, so Stop keeps what was done.
 */
@Composable
internal fun IntervalTimer(
    title: String,
    moves: List<IntervalMove>,
    onSet: (Int) -> Unit,
    onClose: () -> Unit,
) {
    val settings = rememberTimerSettings()
    val cues = rememberTimerCues(settings)
    // idle, lead, run, rest, done
    var phase by remember { mutableStateOf("idle") }
    var move by remember { mutableIntStateOf(0) }
    var set by remember { mutableIntStateOf(0) }
    var endsAt by remember { mutableLongStateOf(0L) }
    var shown by remember { mutableIntStateOf(moves.firstOrNull()?.every ?: 0) }

    fun remaining(): Int = (((endsAt - SystemClock.elapsedRealtime()) + 999) / 1000).toInt().coerceAtLeast(0)
    fun startSet(m: Int, s: Int) {
        cues.work()
        move = m
        set = s
        endsAt = SystemClock.elapsedRealtime() + moves[m].every * 1000L
        shown = moves[m].every
        phase = "run"
    }

    LaunchedEffect(phase, move, set) {
        var lastTick = -1
        while (phase == "run" || phase == "lead" || phase == "rest") {
            delay(200)
            val left = remaining()
            shown = left
            if (left > 0) {
                if (left <= 3 && left != lastTick) {
                    lastTick = left
                    cues.tick()
                }
                continue
            }
            when (phase) {
                "lead" -> startSet(move, set)
                "rest" -> startSet(move, 0)
                else -> {
                    // This set's time is up: it's done.
                    onSet(move)
                    if (set + 1 < moves[move].sets) {
                        startSet(move, set + 1)
                    } else if (move + 1 < moves.size) {
                        cues.rest()
                        move += 1
                        set = 0
                        endsAt = SystemClock.elapsedRealtime() + CLOCK_REST * 1000L
                        shown = CLOCK_REST
                        phase = "rest"
                    } else {
                        cues.finish()
                        phase = "done"
                    }
                }
            }
            break
        }
    }

    val cur = moves.getOrNull(move)
    fun hand(s: Int): String = if ((s % 2 == 0) == settings.rightFirst) "Right" else "Left"
    fun what(m: Int, s: Int): String = moves[m].name + " \u00b7 " + (if (moves[m].reps > 1) "${moves[m].reps} " else "") + hand(s)
    val span = when (phase) {
        "rest" -> CLOCK_REST
        "lead" -> settings.lead
        else -> cur?.every ?: 1
    }
    val buttons = when (phase) {
        "idle" -> listOf(
            TimerButton(label = "Start", filled = true, onClick = {
                if (settings.lead > 0) {
                    endsAt = SystemClock.elapsedRealtime() + settings.lead * 1000L
                    shown = settings.lead
                    phase = "lead"
                } else {
                    startSet(0, 0)
                }
            }),
        )
        "done" -> listOf(TimerButton(label = "Close", filled = true, onClick = onClose))
        else -> listOf(TimerButton(label = "Stop", filled = true, onClick = { phase = "done" }))
    }

    Dialog(onDismissRequest = { if (phase == "idle" || phase == "done") onClose() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        TimerFace(
            family = false,
            caption = cur?.let { "${it.name} \u00b7 set ${minOf(set + 1, it.sets)} of ${it.sets}" } ?: title,
            heading = title,
            clock = clockText(if (phase == "done") 0 else shown),
            state = when (phase) {
                "idle" -> TimerState.IDLE
                "done" -> TimerState.DONE
                "rest" -> TimerState.REST
                "lead" -> TimerState.READY
                else -> TimerState.WORK
            },
            word = when (phase) {
                "idle" -> "Ready"
                "lead" -> "Get ready"
                "rest" -> "Rest"
                "done" -> "Done"
                else -> hand(set)
            },
            progress = if (phase == "idle" || phase == "done") null else if (span > 0) shown / span.toFloat() else 0f,
            bar = null,
            now = if (phase == "run") what(move, set) else null,
            next = when (phase) {
                "run" -> if (cur != null && set + 1 < cur.sets) what(move, set + 1) else moves.getOrNull(move + 1)?.let { "Rest, then ${it.name}" }
                "rest", "lead" -> if (cur != null) what(move, 0) else null
                else -> null
            },
            buttons = buttons,
            onBack = { if (phase == "idle" || phase == "done") onClose() else phase = "done" },
        ) { ink ->
            if (phase == "idle") {
                Text(
                    moves.joinToString(", then ") { "${it.sets} \u00d7 ${it.reps} ${it.name}, one every ${it.every} s" } + ". A minute's rest between.",
                    color = ink.soft,
                    fontSize = 13.sp,
                )
                Text("Get ready", color = ink.soft, fontSize = 13.sp)
                SecondChips(options = TIMER_LEADS, value = settings.lead, ink = ink) { settings.saveLead(it) }
            }
        }
    }
}
