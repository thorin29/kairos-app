package com.kairos.app.ui.workout

import android.content.Context
import android.os.SystemClock
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay

/** One movement of a pyramid (0.650): its name, today's rungs (0 for a set
 *  already ticked, which the timer skips: 0.652), and how its holds go
 *  (0.652, owner) — "alternate" (one hold at a time, switching every hold:
 *  the curl-up's bent knee), "each" (both sides every rep, switching every
 *  hold: bird dog), "block" (the set on one side, then the other: side
 *  plank) or null. */
internal data class PyramidMove(val name: String, val rungs: List<Int>, val side: String?)

/** One step of the guided pyramid: a hold, or a reset / rest between. */
internal data class PyramidStep(
    val hold: Boolean,
    val seconds: Int,
    val move: Int = -1,
    val round: Int = -1,
    val rep: Int = 0,
    val of: Int = 0,
    val side: String? = null,
    /** A rest's kind: "holds", "sides" or "sets". */
    val between: String = "",
)

internal val PYRAMID_RESETS = listOf(3, 5, 10)
internal val PYRAMID_ROUND_RESTS = listOf(15, 30, 45, 60)

/**
 * The steps, one movement at a time (the web's pyramidSteps, 0.652): each of
 * its open sets in turn, a short reset between holds, a longer rest between
 * sets and before the next movement.
 */
internal fun pyramidSteps(moves: List<PyramidMove>, hold: Int, reset: Int, roundRest: Int, rightFirst: Boolean): List<PyramidStep> {
    val a = if (rightFirst) "Right" else "Left"
    val b = if (rightFirst) "Left" else "Right"
    val out = mutableListOf<PyramidStep>()
    moves.forEachIndexed { move, m ->
        m.rungs.forEachIndexed { round, of ->
            if (of <= 0) return@forEachIndexed
            if (out.isNotEmpty()) out.add(PyramidStep(hold = false, seconds = roundRest, between = "sets"))
            val holds = mutableListOf<Pair<Int, String?>>()
            when (m.side) {
                "alternate" -> for (rep in 1..of) holds.add(rep to "${if (rep % 2 == 1) a else b} knee")
                "each" -> for (rep in 1..of) {
                    holds.add(rep to a)
                    holds.add(rep to b)
                }
                "block" -> {
                    for (rep in 1..of) holds.add(rep to a)
                    for (rep in 1..of) holds.add(rep to b)
                }
                else -> for (rep in 1..of) holds.add(rep to null)
            }
            holds.forEachIndexed { i, (rep, side) ->
                if (i > 0) {
                    val switching = m.side == "block" && i == of
                    out.add(PyramidStep(hold = false, seconds = reset, between = if (switching) "sides" else "holds"))
                }
                out.add(PyramidStep(hold = true, seconds = hold, move = move, round = round, rep = rep, of = of, side = side))
            }
        }
    }
    return out
}

/** Reps done per movement and set from the first [finished] steps; a rep on
 *  both sides counts once both are held (the fewer of the two); a set not
 *  reached is null, so done sets aren't touched. */
internal fun pyramidDone(moves: List<PyramidMove>, steps: List<PyramidStep>, finished: Int): List<List<Int?>> {
    val counts = HashMap<Pair<Int, Int>, HashMap<String, Int>>()
    steps.take(finished).filter { it.hold }.forEach { s ->
        val bySide = counts.getOrPut(s.move to s.round) { HashMap() }
        bySide[s.side ?: ""] = (bySide[s.side ?: ""] ?: 0) + 1
    }
    return moves.mapIndexed { move, m ->
        m.rungs.indices.map { round ->
            counts[move to round]?.let { bySide ->
                if (m.side == "each" || m.side == "block") (if (bySide.size < 2) 0 else bySide.values.minOf { it }) else bySide.values.sum()
            }
        }
    }
}

/**
 * The guided pyramid (0.650), the McGill Big 3 way, one movement at a time
 * (0.652): each open set's holds counted down — a hold, a short reset, the
 * next hold, sides as the movement goes — then a rest before the next set.
 * It starts at the first open set. Stop any time: the holds finished fill
 * the sets, the rest stay open.
 */
@Composable
internal fun PyramidTimer(
    title: String,
    moves: List<PyramidMove>,
    hold: Int,
    onDone: (List<List<Int?>>) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val settings = rememberTimerSettings()
    val cues = rememberTimerCues(settings)
    val prefs = remember { context.getSharedPreferences("kairos_pyramid", Context.MODE_PRIVATE) }
    var reset by remember { mutableIntStateOf(prefs.getInt("reset", 5).takeIf { it in PYRAMID_RESETS } ?: 5) }
    var roundRest by remember { mutableIntStateOf(prefs.getInt("round", 30).takeIf { it in PYRAMID_ROUND_RESTS } ?: 30) }
    val steps = remember(moves, hold, reset, roundRest, settings.rightFirst) {
        pyramidSteps(moves = moves, hold = hold, reset = reset, roundRest = roundRest, rightFirst = settings.rightFirst)
    }
    val holdsTotal = steps.count { it.hold }

    // idle, lead, run, paused, done
    var phase by remember { mutableStateOf("idle") }
    var at by remember { mutableIntStateOf(0) }
    var endsAt by remember { mutableLongStateOf(0L) }
    var leftMs by remember { mutableLongStateOf(0L) }
    var shown by remember { mutableIntStateOf(hold) }

    fun remaining(): Int = (((endsAt - SystemClock.elapsedRealtime()) + 999) / 1000).toInt().coerceAtLeast(0)
    fun finish(finished: Int) {
        phase = "done"
        cues.finish()
        TimerLive.clear(context)
        onDone(pyramidDone(moves = moves, steps = steps, finished = finished))
    }
    // In few words (0.652): "Right knee bent · 2 of 4", "Left · 3 of 6".
    fun describe(s: PyramidStep?, withMove: Boolean = false): String? =
        if (s == null || !s.hold) null
        else (if (withMove) "${moves[s.move].name} \u00b7 " else "") +
            (s.side?.let { "$it${if (moves[s.move].side == "alternate") " bent" else ""} \u00b7 " } ?: "") +
            "${s.rep} of ${s.of}"
    fun publish() {
        if (phase == "idle" || phase == "done") {
            TimerLive.clear(context)
            return
        }
        val s = steps.getOrNull(at)
        TimerLive.publish(
            context,
            LiveTimer(
                title = title,
                status = when {
                    phase == "lead" -> "Get ready"
                    s?.hold == true -> describe(s, withMove = true) ?: "Hold"
                    s?.between == "sets" -> "Rest"
                    s?.between == "sides" -> "Switch sides"
                    else -> "Reset"
                },
                clock = clockText(remaining()),
                endAt = if (phase == "paused") null else TimerLive.wallAt(endsAt),
                startedAt = null,
                running = phase != "paused",
            ),
        )
    }
    fun enter(i: Int) {
        if (i >= steps.size) {
            finish(finished = steps.size)
            return
        }
        if (steps[i].hold) cues.work() else cues.rest()
        at = i
        endsAt = SystemClock.elapsedRealtime() + steps[i].seconds * 1000L
        shown = steps[i].seconds
        phase = "run"
        publish()
    }

    LaunchedEffect(phase, at) {
        var lastTick = -1
        while (phase == "run" || phase == "lead") {
            delay(200)
            val left = remaining()
            shown = left
            if (left <= 0) {
                if (phase == "lead") enter(i = 0) else enter(i = at + 1)
                break
            } else if (left <= 3 && left != lastTick) {
                lastTick = left
                cues.tick()
            }
        }
    }
    DisposableEffect(Unit) { onDispose { TimerLive.clear(context) } }

    val step = if (phase == "run" || phase == "paused") steps.getOrNull(at) else null
    val holdStep = step?.takeIf { it.hold }
    val nextHold = steps.drop(if (step == null) 0 else at + (if (step.hold) 1 else 0)).firstOrNull { it.hold }
    val cur = holdStep ?: nextHold
    val holdsDone = steps.take(if (step != null) at else if (phase == "done") steps.size else 0).count { it.hold }
    val stop = { finish(finished = if (phase == "idle" || phase == "lead") 0 else at) }

    val buttons = when (phase) {
        "idle" -> listOf(
            TimerButton(label = "Start", filled = true, onClick = {
                if (settings.lead > 0) {
                    endsAt = SystemClock.elapsedRealtime() + settings.lead * 1000L
                    shown = settings.lead
                    phase = "lead"
                    publish()
                } else {
                    enter(i = 0)
                }
            }),
        )
        "done" -> listOf(TimerButton(label = "Close", filled = true, onClick = onClose))
        else -> listOf(
            TimerButton(label = "Stop", onClick = stop),
            if (phase == "paused") {
                TimerButton(label = "Resume", filled = true, weight = 1.4f, onClick = {
                    endsAt = SystemClock.elapsedRealtime() + leftMs
                    phase = "run"
                    publish()
                })
            } else {
                TimerButton(label = "Pause", filled = true, weight = 1.4f, enabled = phase == "run", onClick = {
                    leftMs = (endsAt - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                    phase = "paused"
                    publish()
                })
            },
            TimerButton(label = "Skip", enabled = phase != "lead", onClick = { enter(i = at + 1) }),
        )
    }

    Dialog(onDismissRequest = { if (phase == "idle" || phase == "done") onClose() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        TimerFace(
            family = false,
            caption = when {
                phase == "done" -> "$holdsDone of $holdsTotal holds"
                cur != null -> "Set ${cur.round + 1} of ${moves[cur.move].rungs.size} \u00b7 ${cur.of} holds"
                else -> title
            },
            heading = cur?.let { moves[it.move].name } ?: title,
            clock = clockText(shown),
            state = when {
                phase == "idle" -> TimerState.IDLE
                phase == "done" -> TimerState.DONE
                phase == "paused" -> TimerState.PAUSED
                phase == "lead" -> TimerState.READY
                holdStep != null -> TimerState.WORK
                else -> TimerState.REST
            },
            word = when {
                phase == "idle" -> "Ready"
                phase == "lead" -> "Get ready"
                phase == "done" -> "Done"
                phase == "paused" -> "Paused"
                holdStep != null -> "Hold"
                step?.between == "sets" -> "Rest"
                step?.between == "sides" -> "Switch sides"
                else -> "Reset"
            },
            progress = when (phase) {
                "lead" -> if (settings.lead > 0) shown / settings.lead.toFloat() else 0f
                "run", "paused" -> step?.let { if (it.seconds > 0) shown / it.seconds.toFloat() else 0f }
                else -> null
            },
            bar = holdsDone to holdsTotal,
            now = describe(holdStep),
            next = describe(nextHold?.takeIf { it !== holdStep }, withMove = nextHold != null && nextHold.move != cur?.move),
            buttons = buttons,
            onBack = { if (phase == "idle" || phase == "done") onClose() else stop() },
        ) { ink ->
            if (phase == "idle") {
                val total = steps.sumOf { it.seconds }
                Text(
                    "$hold s holds \u00b7 about ${(total + 30) / 60} min",
                    color = ink.soft,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
                Text("Get ready", color = ink.soft, fontSize = 13.sp)
                SecondChips(options = TIMER_LEADS, value = settings.lead, ink = ink) { settings.saveLead(it) }
                Text("Reset between holds", color = ink.soft, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
                SecondChips(options = PYRAMID_RESETS, value = reset, ink = ink) { v ->
                    reset = v
                    prefs.edit().putInt("reset", v).apply()
                }
                Text("Rest between sets", color = ink.soft, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
                SecondChips(options = PYRAMID_ROUND_RESTS, value = roundRest, ink = ink) { v ->
                    roundRest = v
                    prefs.edit().putInt("round", v).apply()
                }
            }
        }
    }
}
