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

/**
 * A circuit on the clock (0.660, the web's CircuitTimer; USMC HITT): each
 * exercise for `work` seconds, `rest` seconds to move, round after round.
 * Stop or the end reports the rounds finished.
 */
@Composable
internal fun CircuitTimer(
    title: String,
    names: List<String>,
    work: Int,
    rest: Int,
    rounds: Int,
    onDone: (Int) -> Unit,
    onClose: () -> Unit,
) {
    val settings = rememberTimerSettings()
    val cues = rememberTimerCues(settings)
    // idle, lead, work, rest, done
    var phase by remember { mutableStateOf("idle") }
    var item by remember { mutableIntStateOf(0) }
    var round by remember { mutableIntStateOf(0) }
    var endsAt by remember { mutableLongStateOf(0L) }
    var shown by remember { mutableIntStateOf(work) }
    var reported by remember { mutableStateOf(false) }

    fun remaining(): Int = (((endsAt - SystemClock.elapsedRealtime()) + 999) / 1000).toInt().coerceAtLeast(0)
    fun go(p: String, secs: Int) {
        endsAt = SystemClock.elapsedRealtime() + secs * 1000L
        shown = secs
        phase = p
    }
    fun finish(done: Int) {
        phase = "done"
        if (!reported) {
            reported = true
            onDone(done)
        }
    }

    LaunchedEffect(phase, item, round) {
        var lastTick = -1
        while (phase == "work" || phase == "lead" || phase == "rest") {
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
            if (phase == "lead" || phase == "rest") {
                cues.work()
                go(p = "work", secs = work)
            } else {
                val lastItem = item + 1 >= names.size
                if (lastItem && round + 1 >= rounds) {
                    cues.finish()
                    finish(rounds)
                } else {
                    cues.rest()
                    if (lastItem) {
                        item = 0
                        round += 1
                    } else {
                        item += 1
                    }
                    go(p = "rest", secs = maxOf(1, rest))
                }
            }
            break
        }
    }

    val span = when (phase) {
        "rest" -> rest
        "lead" -> settings.lead
        else -> work
    }
    val buttons = when (phase) {
        "idle" -> listOf(
            TimerButton(label = "Start", filled = true, onClick = {
                if (settings.lead > 0) go(p = "lead", secs = settings.lead) else {
                    cues.work()
                    go(p = "work", secs = work)
                }
            }),
        )
        "done" -> listOf(TimerButton(label = "Close", filled = true, onClick = onClose))
        else -> listOf(TimerButton(label = "Stop", filled = true, onClick = { finish(round) }))
    }

    Dialog(onDismissRequest = { if (phase == "idle" || phase == "done") onClose() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        TimerFace(
            family = false,
            caption = "Round ${minOf(round + 1, rounds)} of $rounds",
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
                "rest" -> "Move"
                "done" -> "Done"
                else -> "Work"
            },
            progress = if (phase == "idle" || phase == "done") null else if (span > 0) shown / span.toFloat() else 0f,
            bar = null,
            now = if (phase == "work") names.getOrNull(item) else null,
            next = when (phase) {
                "rest", "lead" -> names.getOrNull(item)
                "work" -> names.getOrNull(item + 1) ?: if (round + 1 < rounds) names.firstOrNull() else null
                else -> null
            },
            buttons = buttons,
            onBack = { if (phase == "idle" || phase == "done") onClose() else finish(round) },
        ) { ink ->
            if (phase == "idle") {
                Text("${names.size} exercises \u00b7 $work s each, $rest s between \u00b7 $rounds ${if (rounds == 1) "round" else "rounds"}", color = ink.soft, fontSize = 13.sp)
                Text("Get ready", color = ink.soft, fontSize = 13.sp)
                SecondChips(options = TIMER_LEADS, value = settings.lead, ink = ink) { settings.saveLead(it) }
            }
        }
    }
}
