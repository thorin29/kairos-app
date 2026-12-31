package com.kairos.app.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kairos.app.data.remote.ApiClient
import com.kairos.app.data.remote.ApiException
import com.kairos.app.data.remote.dto.MovementLogDto
import com.kairos.app.data.remote.dto.MovementSetDto
import com.kairos.app.data.remote.dto.FeedbackRequest
import com.kairos.app.data.remote.dto.PoolExerciseDto
import com.kairos.app.data.remote.dto.RepRecordDto
import com.kairos.app.data.remote.dto.SaveSetsRequest
import com.kairos.app.data.session.SessionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

/** One set row. Typed text lives in w/r/s; "" shows the greyed hint. */
data class SetRow(
    val key: Int,
    val w: String = "",
    val r: String = "",
    val s: String = "",
    val hintW: Double? = null,
    val hintR: Int? = null,
    val hintS: Int? = null,
    /** Ticked and sent to the server (or queued, offline). */
    val saved: Boolean = false,
    /** Added today: no "last time" of its own. */
    val added: Boolean = false,
    /** The program's top set (work up to a top set). */
    val top: Boolean = false,
    /** A 5/3/1 set's share of the training max (v0.427). */
    val pct: Double? = null,
    /** A 5/3/1 "+" set: as many good reps as you can (v0.428). */
    val plus: Boolean = false,
    /** A warm-up set before the main sets (v0.429). */
    val warmup: Boolean = false,
    /** A supplemental set after them, BBB or FSL (v0.431). */
    val supplemental: Boolean = false,
    /** A Max test single (0.683.0): made (ticked) or missed. */
    val attempt: Boolean = false,
    /** Tried and not made (0.683.0): saved, never a lift or a best. */
    val missed: Boolean = false,
)

data class MovementSetsUi(
    val loading: Boolean = true,
    val loadError: String? = null,
    val rows: List<SetRow> = emptyList(),
    val lastSets: List<MovementSetDto> = emptyList(),
    val lastDate: String? = null,
    /** A swap chosen (or already logged) for the day. */
    val doingId: String? = null,
    val doingName: String? = null,
    val skipped: Boolean = false,
    /** The saved row a remove is waiting on (asks first). */
    val confirmKey: Int? = null,
    val status: String = "",
    val leaving: Boolean = false,
    val done: Boolean = false,
    val pool: List<PoolExerciseDto> = emptyList(),
    /** Best weight at each rep count before today, for the movement being done. */
    val records: List<RepRecordDto> = emptyList(),
    /** A hold's longest time before today (0.685.0), seconds. */
    val bestSeconds: Int? = null,
    /** How it felt (EASY / SOLID / HARD / TOO_HARD) and where it hurt. */
    val effort: String? = null,
    val hurt: String? = null,
    /** "Work up to a top set" and "Strength waves · Week 2 of 4", when the
     *  planned movement has a set scheme. */
    val targetScheme: String = "",
    val targetTitle: String = "",
    /** "↑ 5 from cycle 1" (v0.542). */
    val targetUp: String = "",
    /** One suggestion card (server 0.612+), hidden once answered. */
    val suggestion: com.kairos.app.data.remote.dto.SuggestionDto? = null,
    /** Heaviest weight in the last two weeks, for the big-jump note. */
    val recentTop: Double? = null,
    /** The how-to for the movement being done (server 0.613+), for ⓘ. */
    val about: String? = null,
    /** A carry's reps are a distance: "yd" / "m" (server 0.640+). */
    val repsUnit: String? = null,
    /** A timed hold with a weight in hand (server 0.677.1+): the weight's unit. */
    val holdUnit: String? = null,
    /** Done a side at a time (server 0.642+): its timer switches sides. */
    val sides: Boolean = false,
    /** Loaded on a bar (server 0.791+): "barbell" or "ez" (v0.569). */
    val bar: String? = null,
    /** How last time felt (server 0.862+): EASY, SOLID, HARD, TOO_HARD. */
    val lastEffort: String? = null,
    /** Pyramid holds (server 0.888+): each rep's seconds, how the sides go,
     *  and today's rungs (6-4-2). Null hold: not a pyramid. */
    val pyramidHold: Int? = null,
    val pyramidSide: String? = null,
    val pyramidRungs: List<Int> = emptyList(),
    /** Pairs or a circuit (server 0.893+): the day lays sets out in that order. */
    val flow: String? = null,
    /** Sets on a clock (server 0.901+): seconds per set and reps; null otherwise. */
    val intervalEvery: Int? = null,
    val intervalReps: Int = 1,
)

/**
 * Every set of one planned movement for a day — the phone side of the web's
 * set logger, with the same rules: last time's sets are hints, never values;
 * ✓ saves straight away by sending the movement's saved sets (the whole list
 * replaces what the movement had, so a write queued offline is safe to
 * replay); removing a saved set asks first; Log and Back both keep anything
 * typed but not ticked.
 */
class MovementSetsViewModel(
    private val session: SessionRepository,
    private val date: String,
    private val plannedWorkoutId: String,
    private val slotId: String,
    private val metric: String,
    private val unit: String,
    private val late: Boolean,
    /** Opened from the month's test card (v0.507): hints are the last test's. */
    private val test: Boolean = false,
) : ViewModel() {

    private val _ui = MutableStateFlow(MovementSetsUi())
    val ui: StateFlow<MovementSetsUi> = _ui.asStateFlow()
    private var nextKey = 100
    /** Where Back keeps typed-but-unlogged values (v0.475). */
    private val draftKey = "$date|$slotId"


    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            val log = try {
                session.loadMovementSets(date = date, slot = slotId, test = test)
            } catch (e: ApiException) {
                // Offline with nothing cached: start from an empty row; anything
                // queued for this movement still shows below.
                MovementLogDto()
            }
            loadQueuedAnswers()
            val queued = pendingSets()
            val today = queued ?: log.sets
            val last = log.last?.sets ?: emptyList()
            val fb = pendingFeedback() ?: log.feedback?.let { FeedbackRequest(date = date, slot = slotId, effort = it.effort, hurt = it.hurt) }
            _ui.update {
                it.copy(
                    loading = false,
                    rows = withDraft(rowsFrom(today, last, log.target?.sets ?: emptyList())).let { rows ->
                        // A weighted hold (0.634): the weight fills in like the
                        // time — last time's for that set, else its newest weight.
                        val w = log.holdWeight ?: last.lastOrNull { s -> s.weight != null }?.weight
                        if (log.holdUnit == null || w == null) rows else rows.map { r -> if (r.hintW == null) r.copy(hintW = w) else r }
                    },
                    targetScheme = log.target?.scheme ?: "",
                    suggestion = log.suggestion?.takeIf { s -> s.key !in answeredKeys() },
                    recentTop = log.recentTop,
                    about = log.about,
                    repsUnit = log.repsUnit,
                    holdUnit = log.holdUnit,
                    sides = log.sides,
                    bar = log.bar,
                    pyramidHold = log.pyramid?.hold,
                    pyramidSide = log.pyramid?.side,
                    flow = log.flow,
                    intervalEvery = log.interval?.every,
                    intervalReps = log.interval?.reps ?: 1,
                    pyramidRungs = if (log.pyramid != null) log.target?.sets?.map { t -> t.reps } ?: emptyList() else emptyList(),
                    targetTitle = log.target?.title ?: "",
                    targetUp = log.target?.up.orEmpty(),
                    lastSets = last,
                    lastDate = log.last?.date,
                    lastEffort = log.last?.effort,
                    skipped = log.skipped,
                    doingId = log.loggedAs?.poolExerciseId,
                    doingName = log.loggedAs?.name,
                    records = log.records,
                    bestSeconds = log.bestSeconds,
                    effort = fb?.effort,
                    hurt = fb?.hurt,
                )
            }
        }
    }

    /** The newest queued save for this movement, if one is still waiting to
     *  reach the server: it's what was last entered here. */
    private suspend fun pendingSets(): List<MovementSetDto>? {
        val writes = runCatching { session.pendingWrites() }.getOrDefault(emptyList())
        return writes
            .filter { it.url.substringAfter("/api/v1/", "").substringBefore("?") == "workouts/sets" }
            .mapNotNull { w ->
                w.body?.let { runCatching { ApiClient.json.decodeFromString(SaveSetsRequest.serializer(), it) }.getOrNull() }
            }
            .lastOrNull { it.date == date && it.slotId == slotId && it.plannedWorkoutId == plannedWorkoutId }
            ?.sets
    }

    private var queuedAnswers: Set<String> = emptySet()
    private fun answeredKeys(): Set<String> = queuedAnswers

    /** Suggestion answers for this movement and day still queued offline. */
    private suspend fun loadQueuedAnswers() {
        val writes = runCatching { session.pendingWrites() }.getOrDefault(emptyList())
        queuedAnswers = writes
            .filter { it.url.substringAfter("/api/v1/", "").substringBefore("?") == "workouts/suggestion" }
            .mapNotNull { w ->
                w.body?.let {
                    runCatching {
                        ApiClient.json.decodeFromString(com.kairos.app.data.remote.dto.SuggestionAnswerRequest.serializer(), it)
                    }.getOrNull()
                }
            }
            .filter { it.date == date && it.slot == slotId }
            .map { it.key }
            .toSet()
    }

    /**
     * Answer the movement's suggestion. "use" puts its weight in the top set's
     * hint; the screen opens the swap picker for "swap" and Programs for
     * "programs". Each hides the card for today.
     */
    fun answerSuggestion(answer: String) {
        val s = _ui.value.suggestion ?: return
        _ui.update { u ->
            var rows = u.rows
            val w = s.weight
            if (answer == "use" && w != null) {
                val open = rows.filter { !it.saved && it.w.isBlank() && it.hintW != null }
                val max = open.maxOfOrNull { it.hintW ?: 0.0 }
                rows = rows.map { r -> if (r in open && r.hintW == max) r.copy(hintW = w) else r }
            }
            u.copy(suggestion = null, rows = rows)
        }
        viewModelScope.launch {
            runCatching {
                session.answerSuggestion(
                    com.kairos.app.data.remote.dto.SuggestionAnswerRequest(date = date, key = s.key, slot = slotId, answer = answer),
                )
            }
        }
    }

    /** A feedback answer still queued offline for this movement and day. */
    private suspend fun pendingFeedback(): FeedbackRequest? {
        val writes = runCatching { session.pendingWrites() }.getOrDefault(emptyList())
        return writes
            .filter { it.url.substringAfter("/api/v1/", "").substringBefore("?") == "workouts/feedback" }
            .mapNotNull { w ->
                w.body?.let { runCatching { ApiClient.json.decodeFromString(FeedbackRequest.serializer(), it) }.getOrNull() }
            }
            .lastOrNull { it.date == date && it.slot == slotId }
    }

    // --- records and how it felt ----------------------------------------------

    /** The few records shown at the top: the usual rep counts first, up to four
     *  (records.ts recordChips). */
    fun recordChips(): List<RepRecordDto> {
        val usual = listOf(1, 2, 3, 5, 8, 10)
        val recs = _ui.value.records
        return (recs.filter { it.reps in usual } + recs.filter { it.reps !in usual })
            .take(4)
            .sortedBy { it.reps }
    }

    /** Today's heaviest at each exact rep count, from what's saved or typed. */
    fun todayAt(): Map<Int, Double> {
        val out = mutableMapOf<Int, Double>()
        _ui.value.rows.forEach { r ->
            if (!r.saved && !typed(r)) return@forEach
            val v = valueOf(r)
            val w = v.weight ?: return@forEach
            val reps = v.reps ?: return@forEach
            out[reps] = maxOf(out[reps] ?: 0.0, w)
        }
        return out
    }

    /** Nothing earlier as heavy for as many reps or more (records.ts isNewBest).
     *  No history at all: nothing is a "best". */
    /** A hold's best so far today (0.685.0): the longer of history and today's ticked holds. */
    fun holdTop(): Int? {
        val best = _ui.value.bestSeconds ?: return null
        if (metric != "DURATION") return null
        return maxOf(best, _ui.value.rows.filter { it.saved }.mapNotNull { valueOf(it).seconds }.maxOrNull() ?: 0)
    }

    /** A hold longer than history and today's earlier holds (0.685.0): only that one says New best. */
    fun isHoldBest(r: SetRow): Boolean {
        val best = _ui.value.bestSeconds ?: return false
        if (metric != "DURATION" || !r.saved) return false
        val sec = valueOf(r).seconds ?: return false
        val before = _ui.value.rows.takeWhile { it.key != r.key }.filter { it.saved }.mapNotNull { valueOf(it).seconds }.maxOrNull() ?: 0
        return sec > maxOf(best, before)
    }

    fun isNewBest(r: SetRow): Boolean {
        val recs = _ui.value.records
        if (recs.isEmpty() || metric != "WEIGHT" || r.missed) return false
        val v = valueOf(r)
        val w = v.weight ?: return false
        val reps = v.reps ?: return false
        if (w <= 0 || reps <= 0) return false
        val ceiling = recs.filter { it.reps >= reps }.maxOfOrNull { it.weight } ?: 0.0
        // Today's earlier ticked sets count too (0.680.0): ten sets of 10 at
        // the same weight are one new best, on the first, not ten.
        val today = _ui.value.rows.takeWhile { it.key != r.key }.filter { it.saved && !it.missed }.mapNotNull { e ->
            val ev = valueOf(e)
            val ew = ev.weight
            val er = ev.reps
            if (ew != null && er != null && er >= reps) ew else null
        }.maxOrNull() ?: 0.0
        return w > maxOf(ceiling, today)
    }

    /** Percent over the recent top when a set is more than 10% heavier
     *  (suggest.ts bigJump); null otherwise. Flagged, never blocked. */
    /**
     * The "N% over your recent top" note (0.631.1): once, on the first set over
     * it, and gone when that set is ticked (owner: not on every set).
     */
    fun jumpFor(r: SetRow): Int? {
        val first = _ui.value.rows.firstOrNull { rawJump(it) != null } ?: return null
        return if (first.key == r.key && !r.saved) rawJump(r) else null
    }

    private fun rawJump(r: SetRow): Int? {
        if (metric != "WEIGHT" || (!r.saved && !typed(r))) return null
        val top = _ui.value.recentTop ?: return null
        val w = valueOf(r).weight ?: return null
        if (top <= 0) return null
        val over = (w - top) / top
        return if (over > 0.1) kotlin.math.round(over * 100).toInt() else null
    }

    /** How it felt / where it hurt: the whole answer each time. */
    fun setFeedback(effort: String?, hurt: String?) {
        _ui.update { it.copy(effort = effort, hurt = hurt) }
        viewModelScope.launch {
            runCatching {
                session.saveFeedback(FeedbackRequest(date = date, slot = slotId, effort = effort, hurt = hurt))
            }
        }
    }

    /** What was typed but not logged before Back, put back into its rows. */
    private fun withDraft(rows: List<SetRow>): List<SetRow> {
        val d = SetDrafts.get(draftKey)
        if (d.isEmpty()) return rows
        return rows.mapIndexed { i, r ->
            val t = d[i]
            if (t == null || r.saved) r else r.copy(w = t.first, r = t.second, s = t.third)
        }
    }

    /**
     * Working up to a bodyweight target (v0.508): for a reps or timed movement
     * with no weight, a target set's hint is last time's value for that set,
     * so ticking an empty box logs what was done last time. The target stays
     * in the scheme above ("Today 5 × 10"). The first time and warm-up sets
     * keep the target. Returns (reps, seconds), or null to keep the target.
     */
    private fun workUpHint(
        t: com.kairos.app.data.remote.dto.TargetSetDto?,
        l: MovementSetDto?,
    ): Pair<Int?, Int?>? {
        if (t == null || l == null || t.warmup || metric == "WEIGHT" || t.weight != null) return null
        return if (metric == "DURATION") {
            l.seconds?.let { Pair(t.reps, it) }
        } else {
            l.reps?.let { Pair(it, t.seconds) }
        }
    }

    /** Today's sets, else the targets, else last time's: the targets fill the
     *  hints in place of last time, and a target with no weight yet (no
     *  training max) takes last time's weight. */
    private fun rowsFrom(
        today: List<MovementSetDto>,
        last: List<MovementSetDto>,
        target: List<com.kairos.app.data.remote.dto.TargetSetDto> = emptyList(),
    ): List<SetRow> {
        var k = 0
        if (today.isNotEmpty()) {
            val done = today.mapIndexed { i, s ->
                val t = target.getOrNull(i)
                SetRow(
                    key = k++,
                    w = s.weight?.let { fmt(it) } ?: "",
                    r = s.reps?.toString() ?: "",
                    s = s.seconds?.toString() ?: "",
                    hintW = t?.weight ?: last.getOrNull(i)?.weight,
                    hintR = workUpHint(t = t, l = last.getOrNull(i))?.first ?: t?.reps ?: last.getOrNull(i)?.reps,
                    hintS = workUpHint(t = t, l = last.getOrNull(i))?.second ?: t?.seconds ?: last.getOrNull(i)?.seconds,
                    saved = true,
                    added = i >= maxOf(last.size, target.size),
                    top = t?.top ?: false,
                    pct = t?.pct,
                    plus = t?.plus == true,
                    warmup = t?.warmup == true,
                    supplemental = t?.supplemental == true,
                    attempt = t?.attempt == true,
                    missed = s.missed,
                )
            }
            // The sets still to do stay after the ones logged (v0.439): leaving
            // early (or an accidental Log) never takes the rest with it. A
            // missed single ended the test (0.683.0): nothing heavier comes back.
            val rest = (if (done.any { it.missed }) emptyList() else target.drop(today.size)).mapIndexed { j, t ->
                val i = today.size + j
                SetRow(
                    key = k++,
                    hintW = t.weight ?: last.getOrNull(i)?.weight,
                    hintR = workUpHint(t = t, l = last.getOrNull(i))?.first ?: t.reps,
                    hintS = workUpHint(t = t, l = last.getOrNull(i))?.second ?: t.seconds ?: last.getOrNull(i)?.seconds,
                    top = t.top,
                    pct = t.pct,
                    plus = t.plus,
                    warmup = t.warmup,
                    supplemental = t.supplemental,
                    attempt = t.attempt,
                )
            }
            return done + rest
        }
        if (target.isNotEmpty()) {
            return target.mapIndexed { i, t ->
                SetRow(
                    key = k++,
                    hintW = t.weight ?: last.getOrNull(i)?.weight,
                    hintR = workUpHint(t = t, l = last.getOrNull(i))?.first ?: t.reps,
                    hintS = workUpHint(t = t, l = last.getOrNull(i))?.second ?: t.seconds ?: last.getOrNull(i)?.seconds,
                    top = t.top,
                    pct = t.pct,
                    plus = t.plus,
                    warmup = t.warmup,
                    supplemental = t.supplemental,
                    attempt = t.attempt,
                )
            }
        }
        if (last.isNotEmpty()) {
            return last.map { s -> SetRow(key = k++, hintW = s.weight, hintR = s.reps, hintS = s.seconds) }
        }
        return listOf(SetRow(key = 0, added = true))
    }

    // --- reading a row -------------------------------------------------------

    fun hintW(r: SetRow): Double? = r.hintW

    private fun num(v: String): Double? = v.trim().toDoubleOrNull()?.takeIf { it > 0 }

    fun valueOf(r: SetRow): MovementSetDto = MovementSetDto(
        weight = if (metric == "WEIGHT" || (metric == "DURATION" && _ui.value.holdUnit != null)) num(r.w) ?: r.hintW else null,
        reps = if (metric == "WEIGHT" || metric == "REPS") num(r.r)?.toInt() ?: r.hintR else null,
        seconds = if (metric == "DURATION") num(r.s)?.toInt() ?: r.hintS else null,
        missed = r.missed,
    )

    private fun complete(r: SetRow): Boolean {
        val v = valueOf(r)
        return when (metric) {
            "WEIGHT" -> v.weight != null
            "REPS" -> v.reps != null
            else -> v.seconds != null
        }
    }

    private fun typed(r: SetRow) = r.w.isNotBlank() || r.r.isNotBlank() || r.s.isNotBlank()

    fun anyEntered(): Boolean = _ui.value.rows.any { it.saved || typed(it) }
    fun canLog(): Boolean = _ui.value.rows.any { it.saved || (typed(it) && complete(it)) }
    fun hasHints(): Boolean = _ui.value.rows.any { it.hintW != null || it.hintR != null || it.hintS != null }

    // --- editing ---------------------------------------------------------------

    private fun clean(v: String, decimal: Boolean): String =
        if (decimal) v.filter { it.isDigit() || it == '.' }.take(6) else v.filter { it.isDigit() }.take(4)

    fun onWeight(key: Int, v: String) = edit(key) { it.copy(w = clean(v, true), saved = false) }
    fun onReps(key: Int, v: String) = edit(key) { it.copy(r = clean(v, false), saved = false) }
    fun onSeconds(key: Int, v: String) = edit(key) { it.copy(s = clean(v, false), saved = false) }

    /** The rows one timer run covers (0.634): this set, or for a side-at-a-time
     *  movement its pair (Left and Right). */
    fun timerKeys(key: Int): List<Int> {
        val rows = _ui.value.rows
        val i = rows.indexOfFirst { it.key == key }
        if (i < 0) return emptyList()
        if (!_ui.value.sides) return listOf(key)
        return rows.drop(i - i % 2).take(2).map { it.key }
    }

    /** The next open timed set's rows (0.634), for the Timer button. */
    fun nextTimerKeys(): List<Int> =
        _ui.value.rows.firstOrNull { !it.saved && it.s.isBlank() }?.let { timerKeys(it.key) } ?: emptyList()

    /** Timed sets still open (blank, not ticked). */
    fun openTimed(): Int = _ui.value.rows.count { !it.saved && it.s.isBlank() }

    /** One set's timer (0.634): its times into those sets (a side-at-a-time
     *  movement's pair), in order. */
    // A timer's sets are logged and ticked (0.654): what it timed is done.
    fun fillSecondsFor(keys: List<Int>, values: List<Int>) {
        val next = _ui.value.rows.map { r ->
            val i = keys.indexOf(r.key)
            if (i in values.indices) r.copy(s = values[i].toString(), saved = true) else r
        }
        _ui.update { it.copy(rows = next) }
        persist(next)
    }

    /** The guided pyramid's reps (0.650) into the sets in order; null leaves
     *  a set open, and a ticked set keeps what it has. */
    fun fillReps(values: List<Int?>) {
        val next = _ui.value.rows.mapIndexed { i, r ->
            val v = values.getOrNull(i)
            if (v != null && !r.saved) r.copy(r = v.toString(), saved = true) else r
        }
        _ui.update { it.copy(rows = next) }
        persist(next)
    }

    /** A density round (0.655): the next open set logged at its target and
     *  ticked, or one more like the last when all are done. */
    fun logNext() {
        val cur = _ui.value.rows
        val open = cur.firstOrNull { !it.saved }
        fun mark(r: SetRow): SetRow {
            val v = valueOf(r)
            return r.copy(
                saved = true,
                w = v.weight?.let { w -> fmt(w) } ?: r.w,
                r = v.reps?.toString() ?: r.r,
                s = v.seconds?.toString() ?: r.s,
            )
        }
        val next = if (open != null) {
            cur.map { if (it.key == open.key) mark(it) else it }
        } else {
            addSet()
            val added = _ui.value.rows
            added.mapIndexed { i, r -> if (i == added.lastIndex) mark(r) else r }
        }
        _ui.update { it.copy(rows = next) }
        persist(next)
    }

    /** A timer's times into the open timed sets, in order (v0.449). */
    fun fillSeconds(values: List<Int>) {
        val open = _ui.value.rows.filter { !it.saved && it.s.isBlank() }.map { it.key }
        val next = _ui.value.rows.map { r ->
            val i = open.indexOf(r.key)
            if (i in values.indices) r.copy(s = values[i].toString(), saved = true) else r
        }
        _ui.update { it.copy(rows = next) }
        persist(next)
    }

    private fun edit(key: Int, f: (SetRow) -> SetRow) =
        _ui.update { u -> u.copy(rows = u.rows.map { if (it.key == key) f(it) else it }) }

    /** ✓: save this set (filling it from the hints), or un-tick it. */
    /**
     * Missed (0.683.0): a Max test single tried and not made. It counts as done
     * and ends the test, so the heavier singles left go; again undoes it.
     */
    fun miss(key: Int) {
        val rows = _ui.value.rows
        val at = rows.indexOfFirst { it.key == key }
        if (at < 0) return
        val r = rows[at]
        val next = if (r.missed) {
            rows.map { if (it.key == key) it.copy(missed = false, saved = false) else it }
        } else {
            val w = valueOf(r).weight ?: return
            rows.filterIndexed { i, x -> i <= at || x.saved }
                .map { if (it.key == key) it.copy(missed = true, saved = true, w = fmt(w)) else it }
        }
        _ui.update { it.copy(rows = next) }
        persist(next)
    }

    fun tick(key: Int) {
        val rows = _ui.value.rows
        val r = rows.firstOrNull { it.key == key } ?: return
        if (r.missed) {
            // Made after all.
            val made = rows.map { if (it.key == key) it.copy(missed = false) else it }
            _ui.update { it.copy(rows = made) }
            persist(made)
            return
        }
        val next = if (r.saved) {
            rows.map { if (it.key == key) it.copy(saved = false) else it }
        } else {
            if (!complete(r)) return
            val v = valueOf(r)
            rows.map {
                if (it.key == key) {
                    it.copy(
                        saved = true,
                        w = v.weight?.let { w -> fmt(w) } ?: it.w,
                        r = v.reps?.toString() ?: it.r,
                        s = v.seconds?.toString() ?: it.s,
                    )
                } else it
            }
        }
        _ui.update { it.copy(rows = next) }
        persist(next)
    }

    /** ×: a saved set asks first; anything else just goes. */
    fun askRemove(key: Int) {
        val r = _ui.value.rows.firstOrNull { it.key == key } ?: return
        if (r.saved) _ui.update { it.copy(confirmKey = key) } else remove(key)
    }

    fun keep() = _ui.update { it.copy(confirmKey = null) }

    fun remove(key: Int) {
        val r = _ui.value.rows.firstOrNull { it.key == key } ?: return
        val next = _ui.value.rows.filter { it.key != key }
        _ui.update { it.copy(rows = next, confirmKey = null) }
        if (r.saved) persist(next)
    }

    /** Add a set at the end, its hint copied from the set above. */
    fun addSet() {
        val u = _ui.value
        val prev = u.rows.lastOrNull()
        val v = prev?.let { valueOf(it) }
        _ui.update {
            it.copy(
                rows = it.rows + SetRow(
                    key = nextKey++,
                    hintW = v?.weight,
                    hintR = v?.reps,
                    hintS = v?.seconds,
                    added = true,
                ),
            )
        }
    }

    fun sameAsLast() {
        val next = _ui.value.rows.map { r ->
            if (!complete(r)) r
            else {
                val v = valueOf(r)
                r.copy(
                    saved = true,
                    w = v.weight?.let { fmt(it) } ?: "",
                    r = v.reps?.toString() ?: "",
                    s = v.seconds?.toString() ?: "",
                )
            }
        }
        _ui.update { it.copy(rows = next) }
        persist(next)
    }

    /** The set the calculator or timer was opened for (null = the next one
     *  not ticked yet). */
    private var toolKey: Int? = null

    fun openToolFor(key: Int?) {
        toolKey = key
    }

    /** The calculator's weight, into the set it was opened for. */
    fun useWeight(w: String) {
        val target = _ui.value.rows.firstOrNull { it.key == toolKey } ?: _ui.value.rows.firstOrNull { !it.saved } ?: return
        toolKey = null
        edit(target.key) { it.copy(w = clean(w, true), saved = false) }
    }

    /** The timer's time, into the set it was opened for (v0.427). */
    fun useSeconds(seconds: Int) {
        val target = _ui.value.rows.firstOrNull { it.key == toolKey } ?: _ui.value.rows.firstOrNull { !it.saved } ?: return
        toolKey = null
        edit(target.key) { it.copy(s = seconds.toString(), saved = false) }
    }

    /** A program fixes each set's weight (5/3/1): sets aren't removed and the
     *  remaining weights aren't moved (v0.427). */
    fun strict(): Boolean = _ui.value.rows.any { it.pct != null }

    fun nextUnsavedIndex(): Int = _ui.value.rows.indexOfFirst { !it.saved }.let { if (it < 0) _ui.value.rows.size else it } + 1

    // --- server ----------------------------------------------------------------

    private fun request(rows: List<SetRow>) = SaveSetsRequest(
        date = date,
        plannedWorkoutId = plannedWorkoutId,
        slotId = slotId,
        loggedId = _ui.value.doingId ?: slotId,
        metric = metric,
        unit = unit,
        sets = rows.filter { it.saved }.map { valueOf(it) },
        completedOn = if (late) LocalDate.now().toString() else null,
        // Sets still to tick and Log not pressed (server 0.716): not done yet.
        open = !finishing && rows.any { !it.saved },
    )

    /** Log was pressed: the movement is finished whatever's left unticked. */
    private var finishing = false

    private val sending = Mutex()

    /** Saves are sent one at a time, each with the newest rows, so two quick
     *  ticks can never land out of order and leave the older list behind. */
    @Suppress("UNUSED_PARAMETER")
    private fun persist(rows: List<SetRow>, then: (() -> Unit)? = null) {
        _ui.update { it.copy(status = "Saving…") }
        viewModelScope.launch {
            val ok = try {
                sending.withLock { session.saveMovementSets(request(_ui.value.rows)) }
                true
            } catch (e: ApiException) {
                false
            }
            _ui.update { it.copy(status = if (ok) "Saved" else "Not saved. Try again.") }
            then?.invoke()
        }
    }

    /** Sets not logged and not ready to log: Log asks before leaving them (v0.439). */
    fun unfinishedCount(): Int = _ui.value.rows.count { !it.saved && !(typed(it) && complete(it)) }

    /**
     * Leave the movement. Log (`logTyped`) also logs anything typed and ready
     * but not ticked. Back never logs (v0.475): what's typed is kept as a draft
     * for this movement and day, and is back, unticked, when it's opened again.
     */
    fun leave(logTyped: Boolean = false) {
        if (_ui.value.leaving) return
        val cur = _ui.value.rows
        if (!logTyped) {
            val draft = buildMap { cur.forEachIndexed { i, r -> if (!r.saved && typed(r)) put(i, Triple(r.w, r.r, r.s)) } }
            SetDrafts.put(draftKey, draft)
            _ui.update { it.copy(leaving = true, done = true) }
            return
        }
        SetDrafts.put(draftKey, emptyMap())
        val next = cur.map { if (!it.saved && typed(it) && complete(it)) it.copy(saved = true) else it }
        val changed = next.zip(cur).any { (a, b) -> a.saved != b.saved }
        finishing = true
        _ui.update { it.copy(rows = next, leaving = true) }
        // Saved again even when nothing changed, so the movement counts as finished.
        if (changed || next.any { it.saved }) persist(next) { _ui.update { it.copy(done = true) } }
        else _ui.update { it.copy(done = true) }
    }


    fun toggleSkip() {
        val want = !_ui.value.skipped
        _ui.update { it.copy(skipped = want) }
        viewModelScope.launch {
            try {
                session.workoutSkip(date, plannedWorkoutId, slotId, want)
            } catch (e: ApiException) {
                _ui.update { it.copy(skipped = !want) }
            }
        }
    }

    fun loadPool() {
        if (_ui.value.pool.isNotEmpty()) return
        viewModelScope.launch {
            val items = runCatching { session.loadWorkoutPool().exercises }.getOrDefault(emptyList())
            _ui.update { it.copy(pool = items) }
        }
    }

    /** Swap for the day (or undo with null): hints follow the movement being done. */
    fun swapTo(p: PoolExerciseDto?) {
        _ui.update { it.copy(doingId = p?.id, doingName = p?.name, about = p?.about) }
        // Sets already saved move with the swap.
        if (_ui.value.rows.any { it.saved }) persist(_ui.value.rows)
        viewModelScope.launch {
            val log = runCatching { session.loadMovementSets(date = date, slot = slotId, doing = p?.id ?: slotId, test = test) }.getOrNull()
                ?: return@launch
            val last = log.last?.sets ?: emptyList()
            _ui.update { u ->
                u.copy(
                    lastSets = last,
                    lastDate = log.last?.date,
                    lastEffort = log.last?.effort,
                    records = log.records,
                    bestSeconds = log.bestSeconds,
                    about = log.about,
                    bar = log.bar,
                    rows = u.rows.mapIndexed { i, r ->
                        if (r.saved || typed(r)) r
                        else r.copy(hintW = last.getOrNull(i)?.weight, hintR = last.getOrNull(i)?.reps, hintS = last.getOrNull(i)?.seconds)
                    },
                )
            }
        }
    }

    companion object {
        fun fmt(d: Double): String =
            if (d % 1.0 == 0.0) d.toLong().toString() else ((d * 10).toLong() / 10.0).toString()
        /** "185 × 5", "12 reps", "45 s" — the web's lastText. */
        fun fmtSet(s: MovementSetDto, metric: String, unit: String? = null): String = when (metric) {
            "WEIGHT" -> (s.weight?.let { fmt(it) } ?: "\u2014") + (s.reps?.let { " \u00d7 $it" } ?: "")
            // A weighted hold (0.634): "40 lb · 45 s".
            "DURATION" -> listOfNotNull(
                s.weight?.takeIf { it > 0 }?.let { fmt(it) + (unit?.let { u -> " $u" } ?: "") },
                s.seconds?.let { "$it s" } ?: "\u2014",
            ).joinToString(" \u00b7 ")
            else -> s.reps?.let { "$it reps" } ?: "\u2014"
        }
    }
}

/** Typed-but-unlogged set values, per day and movement, for as long as the app
 *  runs (v0.475): Back keeps them here instead of logging them. */
internal object SetDrafts {
    private val map = java.util.concurrent.ConcurrentHashMap<String, Map<Int, Triple<String, String, String>>>()
    fun put(key: String, rows: Map<Int, Triple<String, String, String>>) {
        if (rows.isEmpty()) map.remove(key) else map[key] = rows
    }
    fun get(key: String): Map<Int, Triple<String, String, String>> = map[key].orEmpty()
}
