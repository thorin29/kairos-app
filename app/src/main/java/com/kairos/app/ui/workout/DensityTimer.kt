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
 * Odd squad's density pair (0.655, the web's DensityTimer): the block's
 * minutes counted down. Each Round done logs a set of 5 of each movement
 * (the next open set, at its target), ticked.
 */
@Composable
internal fun DensityTimer(
    minutes: Int,
    names: List<String>,
    onRound: () -> Unit,
    onClose: () -> Unit,
) {
    val settings = rememberTimerSettings()
    val cues = rememberTimerCues(settings)
    val total = minutes * 60
    // idle, lead, run, paused, done
    var phase by remember { mutableStateOf("idle") }
    var rounds by remember { mutableIntStateOf(0) }
    var endsAt by remember { mutableLongStateOf(0L) }
    var leftMs by remember { mutableLongStateOf(0L) }
    var shown by remember { mutableIntStateOf(total) }

    fun remaining(): Int = (((endsAt - SystemClock.elapsedRealtime()) + 999) / 1000).toInt().coerceAtLeast(0)

    LaunchedEffect(phase) {
        var lastTick = -1
        while (phase == "run" || phase == "lead") {
            delay(250)
            val left = remaining()
            shown = left
            if (left <= 0) {
                if (phase == "lead") {
                    cues.work()
                    endsAt = SystemClock.elapsedRealtime() + total * 1000L
                    shown = total
                    phase = "run"
                } else {
                    cues.finish()
                    phase = "done"
                }
                break
            } else if (phase == "lead" && left <= 3 && left != lastTick) {
                lastTick = left
                cues.tick()
            }
        }
    }

    val buttons = when (phase) {
        "idle" -> listOf(
            TimerButton(label = "Start", filled = true, onClick = {
                if (settings.lead > 0) {
                    endsAt = SystemClock.elapsedRealtime() + settings.lead * 1000L
                    shown = settings.lead
                    phase = "lead"
                } else {
                    cues.work()
                    endsAt = SystemClock.elapsedRealtime() + total * 1000L
                    shown = total
                    phase = "run"
                }
            }),
        )
        "done" -> listOf(TimerButton(label = "Close", filled = true, onClick = onClose))
        else -> listOf(
            TimerButton(label = "Stop", onClick = { phase = "done" }),
            TimerButton(label = "Round done", filled = true, weight = 1.6f, enabled = phase == "run", onClick = {
                onRound()
                rounds += 1
                cues.rest()
            }),
            if (phase == "paused") {
                TimerButton(label = "Resume", onClick = {
                    endsAt = SystemClock.elapsedRealtime() + leftMs
                    phase = "run"
                })
            } else {
                TimerButton(label = "Pause", enabled = phase == "run", onClick = {
                    leftMs = (endsAt - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                    phase = "paused"
                })
            },
        )
    }
    val roundsText = "$rounds ${if (rounds == 1) "round" else "rounds"} logged"

    Dialog(onDismissRequest = { if (phase == "idle" || phase == "done") onClose() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        TimerFace(
            family = false,
            caption = if (phase == "done") roundsText else "$minutes min \u00b7 sets of 5",
            heading = names.joinToString(" + "),
            clock = clockText(if (phase == "done") 0 else shown),
            state = when (phase) {
                "idle" -> TimerState.IDLE
                "done" -> TimerState.DONE
                "paused" -> TimerState.PAUSED
                "lead" -> TimerState.READY
                else -> TimerState.WORK
            },
            word = when (phase) {
                "idle" -> "Ready"
                "lead" -> "Get ready"
                "done" -> "Done"
                "paused" -> "Paused"
                else -> "Round ${rounds + 1}"
            },
            progress = if (phase == "run" || phase == "paused") shown / total.toFloat() else null,
            bar = null,
            now = if (phase == "run") "5 of each, then Round done" else null,
            next = if (rounds > 0 && phase != "done") roundsText else null,
            buttons = buttons,
            onBack = { if (phase == "idle" || phase == "done") onClose() else phase = "done" },
        ) { ink ->
            if (phase == "idle") {
                Text("Get ready", color = ink.soft, fontSize = 13.sp)
                SecondChips(options = TIMER_LEADS, value = settings.lead, ink = ink) { settings.saveLead(it) }
            }
        }
    }
}
