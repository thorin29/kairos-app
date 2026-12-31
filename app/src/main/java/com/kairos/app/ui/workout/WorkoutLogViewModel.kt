package com.kairos.app.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kairos.app.data.remote.ApiException
import com.kairos.app.data.remote.ApiClient
import com.kairos.app.data.remote.PendingWrite
import com.kairos.app.data.remote.dto.WorkoutDateRequest
import com.kairos.app.data.remote.dto.WorkoutConflictDto
import com.kairos.app.data.remote.dto.WorkoutLogRequest
import com.kairos.app.data.remote.dto.WorkoutPlanDto
import com.kairos.app.data.remote.dto.WorkoutBlockDto
import com.kairos.app.data.remote.dto.PlannedEntryDto
import com.kairos.app.data.session.SessionRepository
import com.kairos.app.data.local.PayloadCacheStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import com.kairos.app.data.remote.dto.PoolExerciseDto
import kotlinx.coroutines.launch

/** One editable movement row: a value typed by the movement's metric, plus a
 *  skipped flag (the user is doing part of the workout and skipping this one). */
data class MovementInput(
    val poolExerciseId: String,
    val name: String,
    val metric: String,
    val unit: String,
    val value: String,
    /** Seconds for a DURATION movement; `value` holds the minutes. The server
     *  stores duration in seconds, and a single "time" box could not say
     *  whether 2 meant minutes or seconds — the web read it one way and this
     *  read it the other, so the same plank logged twice differed by 60x. */
    val seconds: String = "",
    /** Reps for the top set, WEIGHT movements only. Optional: blank logs exactly
     *  as it always did, and the weight remains the record either way. */
    val reps: String = "",
    val skipped: Boolean = false,
    /** Set when this row has been swapped for a variation TODAY ONLY — holds the
     *  planned movement's name so the row can say what it replaced and offer to
     *  put it back. The weekly plan is never touched. */
    val swappedFromName: String? = null,
    /** The planned movement's id, kept so an undo restores exactly it. */
    val plannedExerciseId: String? = null,
    /** Record / best reps / last, straight from the server. Appended last. */
    val stats: com.kairos.app.data.remote.dto.MovementStatsDto? = null,
    /** This movement's own Log button is mid-save. Per movement, not per block:
     *  a card holding two movements used to put BOTH buttons into the spinner
     *  when either was pressed. */
    val saving: Boolean = false,
    /** Already recorded for the day — from the server on load, or from a save
     *  made here. Turns this movement's button into "edit weight". */
    val logged: Boolean = false,
    /** Bumped by a save made on this screen, so the button can flash "logged"
     *  briefly afterwards. Deliberately separate from [logged]: a movement that
     *  arrives already logged should not flash on every page open. */
    val savedAt: Int = 0,
    /** False for a movement the plan lists without asking a number for. It
     *  never holds up the plan's tick. */
    val tracked: Boolean = true,
    /** Sets logged for the day, and the day's sets / last time's in a few
     *  words. Appended last; read by the set-logger rows. */
    val setCount: Int = 0,
    val summary: String = "",
    val last: String = "",
    /** Sets logged but not finished (server 0.716): not done yet. */
    val open: Boolean = false,
    /** On an earlier card today (server 0.736): that card's name. */
    val repeatOf: String? = null,
)

/** One planned workout for the day (e.g. Core, Arms). A day can have several. */
data class WorkoutBlock(
    val plannedWorkoutId: String,
    val name: String,
    /** Plans sharing this are drawn on one card (two chest workouts together). */
    val muscleGroup: String? = null,
    val inputs: List<MovementInput>,
    val saving: Boolean = false,
    val logged: Boolean = false,
    // Unique row id (plannedWorkoutId, or plannedWorkoutId@date for an overdue
    // day, since a past day can share a weekday's plan with today).
    val key: String = plannedWorkoutId,
    // The day this block logs to (null = the screen's date).
    val date: String? = null,
    val isOverdue: Boolean = false,
    /** A late workout finished today (0.678.0): listed with the late ones, no longer late. */
    val lateDone: Boolean = false,
    /** The plan's category; strength plans open each movement's set logger. */
    val category: String? = null,
    /** A Core day: one card, opening every movement on one screen (v0.446). */
    val core: Boolean = false,
    /** The month's plank test's pool id on a core day: its own card (v0.453). */
    val coreTest: String? = null,
    /** Every test movement (v0.471): the plank, or Isometric's three holds. */
    val coreTests: List<String> = emptyList(),
    val coreTestName: String? = null,
    /** Added to this day only (v0.477): optional, never counted toward done. */
    val extra: Boolean = false,
    /** The month's test card (v0.507): its hints are the last test's. */
    val isTest: Boolean = false,
)

data class WorkoutLogUiState(
    val loading: Boolean = true,
    val loggable: Boolean = false,
    val date: String? = null,
    val planName: String? = null,
    val saving: Boolean = false,
    val blocks: List<WorkoutBlock> = emptyList(),
    val loadError: String? = null,
    val actionError: String? = null,
    val done: Boolean = false,
    val conflict: WorkoutConflictDto? = null,
    val conflictPlanId: String? = null,
    /** Which movement's save hit the conflict, so "Update" retries exactly that
     *  one rather than re-sending every movement on the card. */
    val conflictExerciseId: String? = null,
    val savedTick: Int = 0,
    val expiring: Boolean = false,
    /** Movement pool for the swap picker. Loaded on first use, not at startup —
     *  most logging never opens it. */
    val pool: List<PoolExerciseDto> = emptyList(),
    val poolLoading: Boolean = false,
    /** "Chest · Legs": the server's day title (blank on an older server). */
    val title: String = "",
    /** The last 8 days, for the week strip. */
    val strip: com.kairos.app.data.remote.dto.WorkoutStripDto? = null,
    /** Other 8-day pages of the strip, by page (v0.461): + ahead, - back. */
    val stripPages: Map<Int, com.kairos.app.data.remote.dto.WorkoutStripDto> = emptyMap(),
    /** "Strength waves · Week 2 of 4", when a program is running. */
    val programLine: String = "",
    /** A program day after its cycle ended, before What's next was chosen
     *  (v0.542): the program's name; the day waits for the choice. */
    val programWait: String? = null,
    /** 5/3/1's 7th week, not picked yet (v0.561): its program id and name. */
    val programAsk: Pair<String, String>? = null,
    /** One per program when two run today (v0.544): each its own workout. */
    val programBlocks: List<com.kairos.app.data.remote.dto.DayProgramBlockDto> = emptyList(),
    /** The day's suggestion card, hidden once answered (server 0.612+). */
    val suggestion: com.kairos.app.data.remote.dto.SuggestionDto? = null,
    /** Areas marked sore (server 0.675+): Adjust today opens Hurt on the first. */
    val sore: List<String> = emptyList(),
    /** The weekday this day traded plans with this week (server 0.677+). */
    val swappedWith: String? = null,
    /** Swap day (0.646.0, server 0.883.0): today's choices; empty hides the button. */
    val swapOptions: List<com.kairos.app.data.remote.dto.SwapOptionDto> = emptyList(),
    /** "Workouts paused · Sick through Fri, Nov 14" (server 0.678+). */
    val paused: String? = null,
    /** Today was made lighter: the share of the usual weights. */
    val light: Double? = null,
    /** A Go light day (v0.464): the option chosen. */
    val adjusted: com.kairos.app.data.remote.dto.AdjustedDto? = null,
    /** A sport on the day (v0.472): the warm-up switch and its optional warm-up. */
    val sportDay: com.kairos.app.data.remote.dto.SportDayDto? = null,
    /** The day's sport events, each its own workout (v0.538). */
    val sports: List<com.kairos.app.data.remote.dto.DaySportDto> = emptyList(),
    /** When the planned workout is done that day (v0.538). */
    val workoutTime: com.kairos.app.data.remote.dto.WorkoutTimeDto? = null,
    /** The day's rows from Concept2, when connected (server 0.614+). */
    val concept2: com.kairos.app.data.remote.dto.Concept2DayDto? = null,
    val concept2Checking: Boolean = false,
    /** The day [concept2] belongs to. */
    val concept2Day: String? = null,
    /** Section order for the day (server 0.615+; empty = the default). */
    val order: List<String> = emptyList(),
    /** The day's Warm-up and Cardio plans. */
    val simple: List<com.kairos.app.data.remote.dto.SimplePlanDto> = emptyList(),
    /** Late days for the list, oldest first (0.679.0): date to finished
     *  (done late, kept on the day it was done). A day can have no lifts left
     *  to list, only its warm-up or cardio. */
    val lateDays: List<Pair<String, Boolean>> = emptyList(),
    /** Each late day's cardio, by date (0.679.0): covered by any cardio that day. */
    val lateCardio: Map<String, List<com.kairos.app.data.remote.dto.SimplePlanDto>> = emptyMap(),
    /** The days this day's own workout was logged late on (0.679.0). */
    val loggedLateOn: List<String> = emptyList(),
    /** Lift more on a late workout finished today, by its date (0.678.0). */
    val lateLiftMore: Map<String, com.kairos.app.data.remote.dto.LiftMoreDto> = emptyMap(),
    /** Each late day's warm-up, by date (0.676.0): shown when it's opened. */
    val lateWarmups: Map<String, List<com.kairos.app.data.remote.dto.SimplePlanDto>> = emptyMap(),
    /** The day's cardio entries, Concept2 rows included. */
    val cardio: List<com.kairos.app.data.remote.dto.CardioEntryDto> = emptyList(),
    val cardioSaving: Boolean = false,
    val cardioError: String? = null,
    /** The day's planned conditioning workouts (server 0.616+). */
    val conditioning: List<com.kairos.app.data.remote.dto.ConditioningPlanDto> = emptyList(),
    /** Conditioning plans picked on the day (server 0.617+). */
    val picks: List<com.kairos.app.data.remote.dto.PickPlanDto> = emptyList(),
    /** USMC HITT entries that day (server 0.902+). */
    val hitt: List<com.kairos.app.data.remote.dto.HittDayEntryDto> = emptyList(),
    /** Lift more (server 0.903+): extra lifts once the day's lifting is done. */
    val liftMore: com.kairos.app.data.remote.dto.LiftMoreDto? = null,
    /** The monthly benchmark card, if any. */
    val benchmark: com.kairos.app.data.remote.dto.BenchmarkDto? = null,
    /** Every conditioning result logged that day (server 0.619+). */
    val conditioningDone: List<com.kairos.app.data.remote.dto.PickDoneDto> = emptyList(),
    /** Logged outside the day's plans (v0.431). */
    val loggedOther: List<com.kairos.app.data.remote.dto.LoggedOtherDto> = emptyList(),
    /** Program lifts done together (0.655): opened as one screen. */
    val flows: List<com.kairos.app.data.remote.dto.DayFlowDto> = emptyList(),
    /** Tracked walks, runs, rucks and hikes (v0.585): listed with the day's workouts. */
    val tracked: List<com.kairos.app.data.remote.dto.TrackedItemDto> = emptyList(),
    val loggedAny: Boolean = false,
    val rested: Boolean = false,
    /** A rest day in the plan (v0.456). */
    val restPlanned: Boolean = false,
    /** The day's family WOD (server 0.679+). */
    val familyWod: com.kairos.app.data.remote.dto.FamilyWodDto? = null,
    /** Pick one's list, loaded when it opens. */
    val choices: com.kairos.app.data.remote.dto.ConditioningChoicesDto? = null,
    val choicesError: String? = null,
    /** Build one's current idea, with its Rx and Scaled lines. */
    val built: com.kairos.app.data.remote.dto.BuildResponseDto? = null,
    val building: Boolean = false,
    val builtSaved: Boolean = false,
    /** Bumped when a picked or built workout is logged, to close the sheet. */
    val conditioningTick: Int = 0,
)

/**
 * Logging state for a day's planned workouts — every planned block (Core, Arms)
 * with one value per movement. [initialDate] null means "today"; the server
 * resolves it and returns the concrete date used for writes.
 */
class WorkoutLogViewModel(
    private val session: SessionRepository,
    private val initialDate: String?,
    private val cache: PayloadCacheStore,
) : ViewModel() {

    private val _ui = MutableStateFlow(WorkoutLogUiState())
    val ui: StateFlow<WorkoutLogUiState> = _ui.asStateFlow()

    private var date: String? = initialDate
    private var requestedDate: String? = initialDate

    init {
        load()
    }

    /** The last Concept2 check (0.643.8). */
    private var concept2CheckedAt = System.currentTimeMillis()

    /**
     * Concept2 every 15 minutes, run by the day screen only while it's on
     * screen (0.643.8): it used to keep going behind other screens and with
     * the app in the background. Back on screen after 15 minutes or more, it
     * checks at once.
     */
    suspend fun pollConcept2() {
        while (true) {
            val wait = 15 * 60_000L - (System.currentTimeMillis() - concept2CheckedAt)
            if (wait > 0) kotlinx.coroutines.delay(wait)
            checkConcept2(force = false)
        }
    }

    /** Check Concept2 for the day; new rows reload the day (Cardio counts done). */
    fun checkConcept2(force: Boolean) {
        concept2CheckedAt = System.currentTimeMillis()
        val d = date ?: return
        if (force) _ui.update { it.copy(concept2Checking = true) }
        viewModelScope.launch {
            val r = runCatching { session.syncConcept2(date = d, force = force) }.getOrNull()
            _ui.update {
                it.copy(
                    concept2 = if (r != null && r.connected) r else if (r != null) null else it.concept2,
                    concept2Checking = false,
                )
            }
            if (r != null && r.added > 0) load()
        }
    }

    /** Put back rowing entered by hand that a Concept2 row replaced. */
    fun undoConcept2(resultId: String) {
        viewModelScope.launch {
            runCatching { session.undoConcept2(resultId = resultId) }
            checkConcept2(force = false)
            load()
        }
    }

    fun load() {
        _ui.update { it.copy(loading = it.blocks.isEmpty(), loadError = null) }
        viewModelScope.launch {
            val pid = session.currentPersonId() ?: PayloadCacheStore.HOUSEHOLD
            val key = requestedDate ?: "today"
            // Cold-start seed: last plan for this day, with the offline write queue
            // overlaid so an offline edit isn't briefly lost on restart.
            if (_ui.value.blocks.isEmpty()) {
                runCatching { cache.readAs("workout", key, pid, WorkoutPlanDto.serializer()) }.getOrNull()
                    ?.let { applyPlan(applyPending(it, session.pendingWrites())) }
            }
            try {
                val raw = session.loadWorkout(requestedDate)
                val dayChanged = raw.date != _ui.value.concept2Day
                applyPlan(applyPending(raw, session.pendingWrites()))
                if (dayChanged) {
                    _ui.update { it.copy(concept2Day = raw.date, concept2 = null) }
                    checkConcept2(force = false)
                }
                launch { runCatching { cache.writeAs("workout", key, pid, WorkoutPlanDto.serializer(), raw) } }
                // Swap day's choices, today only (an older server: none).
                val today = raw.strip?.today?.takeIf { it.isNotBlank() }
                launch {
                    val opts = if (today != null && raw.date == today) {
                        runCatching { session.swapOptions() }.getOrNull()?.takeIf { it.canSwap }?.options.orEmpty()
                    } else {
                        emptyList()
                    }
                    _ui.update { it.copy(swapOptions = opts) }
                }
            } catch (e: ApiException) {
                _ui.update {
                    if (it.blocks.isEmpty()) it.copy(loading = false, loadError = e.error.message)
                    else it.copy(loading = false)
                }
            }
        }
    }

    /** Build the UI state (blocks/loggable/planName) from a plan. Shared by the
     *  Room seed and the live fetch. */
    private fun applyPlan(plan: WorkoutPlanDto) {
        date = plan.date
        val src: List<WorkoutBlockDto> = plan.workouts
        fun toBlock(b: WorkoutBlockDto, blockKey: String, day: String?, overdue: Boolean) =
            WorkoutBlock(
                plannedWorkoutId = b.plannedWorkoutId,
                name = b.name,
                muscleGroup = b.muscleGroup,
                core = b.core,
                coreTest = b.coreTest,
                coreTests = b.coreTests.ifEmpty { listOfNotNull(b.coreTest) },
                coreTestName = b.coreTestName,
                extra = b.extra,
                inputs = b.exercises.map { e ->
                    // A slot already logged with a swapped movement comes back as
                    // that movement, still showing what it replaced — so a reload
                    // after logging matches what was actually done.
                    val swapped = e.loggedAs?.takeIf {
                        it.poolExerciseId.isNotBlank() && it.poolExerciseId != e.poolExerciseId
                    }
                    MovementInput(
                        poolExerciseId = swapped?.poolExerciseId ?: e.poolExerciseId,
                        name = swapped?.name?.takeIf { it.isNotBlank() } ?: e.name,
                        metric = e.metric,
                        unit = e.unit,
                        // The server stores a DURATION in seconds, so split it
                        // back into the minutes and seconds boxes. Dropping the
                        // whole number into the minutes box would reload a
                        // 45-second plank as 45 minutes.
                        value = if (e.metric == "DURATION") {
                            e.value?.let { (it.toInt() / 60).toString() } ?: ""
                        } else {
                            e.value?.let { fmt(it) } ?: ""
                        },
                        seconds = if (e.metric == "DURATION") {
                            e.value?.let { (it.toInt() % 60).toString().padStart(2, '0') } ?: ""
                        } else {
                            ""
                        },
                        // Reps come back with the weight now, so a reopened day
                        // refills both boxes instead of the weight alone.
                        reps = if (e.metric == "WEIGHT") e.reps?.takeIf { it > 0 }?.toString() ?: "" else "",
                        skipped = e.skipped,
                        plannedExerciseId = if (swapped != null) e.poolExerciseId else null,
                        swappedFromName = if (swapped != null) e.name else null,
                        stats = e.stats,
                        tracked = e.tracked,
                        // A value coming back from the server means this slot is
                        // already recorded for the day, so its button offers an
                        // edit rather than a first log — the same reading the
                        // web takes from its prefill.
                        logged = e.value != null || e.setCount > 0,
                        setCount = e.setCount,
                        summary = e.summary,
                        last = e.last,
                        open = e.open,
                        repeatOf = e.repeatOf,
                    )
                },
                category = b.category,
                key = blockKey,
                date = day,
                isOverdue = overdue,
                // The tick beside the plan name, restored on reload rather than
                // only after a save made in this session.
                // A skipped movement counts as done, the same rule the server
                // uses to decide whether the day is complete.
                logged = b.exercises.filter { it.tracked }.let { t ->
                    t.isNotEmpty() && t.all { (it.value != null && !it.open) || it.skipped }
                },
            )
        val overdueBlocks = plan.overdue.flatMap { od ->
            od.workouts.map { b -> toBlock(b, "${b.plannedWorkoutId}@${od.date}", od.date, true) }
        } + plan.lateDone.flatMap { od ->
            od.workouts.map { b -> toBlock(b, "${b.plannedWorkoutId}@${od.date}", od.date, true).copy(lateDone = true) }
        }
        val todayBlocks = src.map { b -> toBlock(b, b.plannedWorkoutId, null, false) }
        val blocks = overdueBlocks + todayBlocks
        // Each name once: two Core plans on a day are two blocks but one name to
        // the reader ("Core \u00b7 Core \u00b7 Legs" said nothing the single "Core" did).
        val planName = if (todayBlocks.isEmpty()) null
        else todayBlocks.map { it.name }.distinctBy { it.lowercase() }.joinToString(" \u00b7 ")
        _ui.update {
            it.copy(
                loading = false,
                loggable = plan.loggable,
                date = plan.date,
                blocks = blocks,
                planName = planName,
                title = plan.title,
                strip = plan.strip.also { stripFetched.clear() },
                // The title is the program's name (server, v0.625); this line is its week.
                programLine = plan.program?.label ?: "",
                programWait = plan.program?.takeIf { it.blockDone }?.name,
                programAsk = plan.program?.takeIf { it.seventhAsk }?.let { it.id to it.name },
                programBlocks = plan.programBlocks.takeIf { it.size >= 2 }.orEmpty(),
                suggestion = plan.suggestion,
                sore = plan.sore,
                swappedWith = plan.swappedWith,
                paused = plan.paused,
                light = plan.light,
                adjusted = plan.adjusted,
                sportDay = plan.sportDay,
                sports = plan.sports,
                workoutTime = plan.workoutTime,
                order = plan.order,
                simple = plan.simple,
                lateWarmups = (plan.overdue + plan.lateDone).associate { od -> od.date to od.warmups },
                lateCardio = (plan.overdue + plan.lateDone).associate { od -> od.date to od.cardio },
                lateDays = (plan.overdue.map { it.date to false } + plan.lateDone.map { it.date to true }).sortedBy { it.first },
                loggedLateOn = plan.loggedLateOn,
                lateLiftMore = (plan.overdue + plan.lateDone).mapNotNull { od -> od.liftMore?.let { od.date to it } }.toMap(),
                cardio = plan.cardio,
                conditioning = plan.conditioning,
                picks = plan.picks,
                hitt = plan.hitt,
                liftMore = plan.liftMore,
                benchmark = plan.benchmark,
                conditioningDone = plan.conditioningDone,
                loggedOther = plan.loggedOther,
                flows = plan.flows,
                tracked = plan.tracked,
                loggedAny = plan.loggedAny,
                rested = plan.rested,
                restPlanned = plan.restPlanned,
                familyWod = plan.familyWod,
            )
        }
    }

    /** Log a row, run, ruck or other cardio for the screen's day. */
    fun logCardio(activity: String, meters: Double?, distance: Double?, seconds: Int?, carried: Double?, onDone: () -> Unit) {
        val d = date ?: return
        val today = java.time.LocalDate.now().toString()
        _ui.update { it.copy(cardioSaving = true, cardioError = null) }
        viewModelScope.launch {
            try {
                val list = session.logCardio(
                    com.kairos.app.data.remote.dto.CardioLogRequest(
                        date = d,
                        activity = activity,
                        meters = meters,
                        distance = distance,
                        seconds = seconds,
                        load = carried,
                        completedOn = if (d < today) today else null,
                    ),
                )
                _ui.update { it.copy(cardio = list, cardioSaving = false) }
                onDone()
                load()
            } catch (e: ApiException) {
                _ui.update { it.copy(cardioSaving = false, cardioError = e.error.message) }
            }
        }
    }

    fun removeCardio(sessionId: String) {
        val d = date ?: return
        viewModelScope.launch {
            try {
                val list = session.removeCardio(date = d, sessionId = sessionId)
                _ui.update { it.copy(cardio = list) }
                load()
            } catch (e: ApiException) {
                _ui.update { it.copy(cardioError = e.error.message) }
            }
        }
    }

    /** How a cardio entry felt, and anything that hurt (feeds the suggestions). */
    fun cardioFeedback(sessionId: String, effort: String?, hurt: String?) {
        val d = date ?: return
        _ui.update { u ->
            u.copy(cardio = u.cardio.map { if (it.sessionId == sessionId) it.copy(effort = effort, hurt = hurt) else it })
        }
        viewModelScope.launch {
            runCatching {
                session.saveFeedback(
                    com.kairos.app.data.remote.dto.FeedbackRequest(
                        date = d,
                        slot = "cardio:$sessionId",
                        effort = effort,
                        hurt = hurt,
                    ),
                )
            }
        }
    }

    /** Log a conditioning result (from the timer or typed): one per workout a
     *  day, in a version when the workout has one. A planned, picked or built
     *  workout all log the same way. */
    fun logConditioning(
        hiitWorkoutId: String?,
        built: com.kairos.app.data.remote.dto.BuiltWorkoutDto?,
        value: Int,
        version: String?,
    ) {
        val d = date ?: return
        val today = java.time.LocalDate.now().toString()
        viewModelScope.launch {
            try {
                session.logConditioning(
                    com.kairos.app.data.remote.dto.ConditioningLogRequest(
                        date = d,
                        value = value.toDouble(),
                        version = version,
                        completedOn = if (d < today) today else null,
                        hiitWorkoutId = hiitWorkoutId,
                        built = if (hiitWorkoutId == null) built else null,
                    ),
                )
                _ui.update { it.copy(conditioningTick = it.conditioningTick + 1) }
                load()
            } catch (e: ApiException) {
                _ui.update { it.copy(actionError = e.error.message) }
            }
        }
    }

    /** Join the day's family WOD, or leave one you joined (v0.489). */
    fun joinFamilyWod(id: String, on: Boolean) {
        viewModelScope.launch {
            try {
                session.familyWodAction(com.kairos.app.data.remote.dto.FamilyWodRequest(join = id, on = on))
            } catch (e: ApiException) {
                _ui.update { it.copy(actionError = e.error.message) }
            }
            load()
        }
    }

    /** Pick one: the workouts to choose from. */
    fun loadChoices() {
        val d = date ?: return
        _ui.update { it.copy(choicesError = null) }
        viewModelScope.launch {
            try {
                val c = session.conditioningChoices(d)
                _ui.update { it.copy(choices = c) }
            } catch (e: ApiException) {
                _ui.update { it.copy(choicesError = e.error.message) }
            }
        }
    }

    /** Build one: a fresh idea for the length, format and focus. */
    fun build(minutes: Int, format: String, focus: String, seed: Int) {
        _ui.update { it.copy(building = true, builtSaved = false) }
        viewModelScope.launch {
            try {
                val b = session.buildConditioning(minutes = minutes, format = format, focus = focus, seed = seed)
                _ui.update { it.copy(built = b, building = false) }
            } catch (e: ApiException) {
                _ui.update { it.copy(building = false, choicesError = e.error.message) }
            }
        }
    }

    /** Keep the built workout as one of the person's own. */
    fun saveBuilt() {
        val b = _ui.value.built?.built ?: return
        viewModelScope.launch {
            try {
                session.saveBuilt(b)
                _ui.update { it.copy(builtSaved = true) }
            } catch (e: ApiException) {
                _ui.update { it.copy(actionError = e.error.message) }
            }
        }
    }

    /** The monthly benchmark: yes, later, never, or skip this month's. */
    /** A USMC HITT session (0.660): its card and state, or null. */
    suspend fun loadHitt(plannedWorkoutId: String): com.kairos.app.data.remote.dto.HittSessionDto? {
        val date = _ui.value.date ?: return null
        return runCatching { session.hittSession(date = date, plannedWorkoutId = plannedWorkoutId) }.getOrNull()
    }

    /** Save it as it goes; `finish` logs it and reloads the day. */
    suspend fun saveHitt(plannedWorkoutId: String, state: com.kairos.app.data.remote.dto.HittStateDto, finish: Boolean): com.kairos.app.data.remote.dto.HittSessionDto? {
        val date = _ui.value.date ?: return null
        val out = runCatching { session.saveHitt(date = date, plannedWorkoutId = plannedWorkoutId, state = state, finish = finish) }.getOrNull()
        if (finish) load()
        return out
    }

    fun answerBenchmark(answer: String) {
        val d = date ?: return
        _ui.update { it.copy(benchmark = null) }
        viewModelScope.launch {
            try {
                val b = session.answerBenchmark(date = d, answer = answer)
                _ui.update { it.copy(benchmark = b) }
            } catch (e: ApiException) {
                _ui.update { it.copy(actionError = e.error.message) }
            }
        }
    }

    /** A "pick on the day" Conditioning plan skipped (or not). */
    fun setPickSkipped(plannedWorkoutId: String, skipped: Boolean) {
        val d = date ?: return
        _ui.update { u ->
            u.copy(picks = u.picks.map { if (it.plannedWorkoutId == plannedWorkoutId) it.copy(skipped = skipped) else it })
        }
        viewModelScope.launch {
            runCatching { session.workoutSkip(d, plannedWorkoutId, "", skipped) }
            load()
        }
    }

    /** How a picked-on-the-day Conditioning plan felt. */
    fun pickFeedback(plannedWorkoutId: String, effort: String?, hurt: String?) {
        val d = date ?: return
        _ui.update { u ->
            u.copy(picks = u.picks.map { if (it.plannedWorkoutId == plannedWorkoutId) it.copy(effort = effort, hurt = hurt) else it })
        }
        viewModelScope.launch {
            runCatching {
                session.saveFeedback(
                    com.kairos.app.data.remote.dto.FeedbackRequest(
                        date = d,
                        slot = "hiit:$plannedWorkoutId",
                        effort = effort,
                        hurt = hurt,
                    ),
                )
            }
        }
    }

    /** How a conditioning workout felt. */
    fun conditioningFeedback(plannedWorkoutId: String, effort: String?, hurt: String?) {
        val d = date ?: return
        _ui.update { u ->
            u.copy(
                conditioning = u.conditioning.map {
                    if (it.plannedWorkoutId == plannedWorkoutId) it.copy(effort = effort, hurt = hurt) else it
                },
            )
        }
        viewModelScope.launch {
            runCatching {
                session.saveFeedback(
                    com.kairos.app.data.remote.dto.FeedbackRequest(
                        date = d,
                        slot = "hiit:$plannedWorkoutId",
                        effort = effort,
                        hurt = hurt,
                    ),
                )
            }
        }
    }

    /** A sport day's Warm-up: for the sport, or the planned workout (v0.472). */
    fun setWarmupForSport(forSport: Boolean) {
        val d = date ?: return
        _ui.update { u -> u.copy(sportDay = u.sportDay?.copy(forSport = forSport)) }
        viewModelScope.launch {
            runCatching { session.setWarmupForSport(date = d, forSport = forSport) }
            load()
        }
    }

    /** One day's workout time, minutes from midnight; null for the usual (v0.538). */
    fun setWorkoutTime(time: Int?) {
        val d = date ?: return
        viewModelScope.launch {
            runCatching { session.setWorkoutTime(date = d, time = time) }
                .onSuccess { t -> _ui.update { it.copy(workoutTime = t) } }
                .onFailure { e -> _ui.update { it.copy(actionError = (e as? ApiException)?.error?.message ?: "Couldn't change the time.") } }
        }
    }

    /** One program's workout skipped on its own (v0.544). */
    fun skipProgramDay(programId: String, skipped: Boolean) {
        val d = date ?: return
        viewModelScope.launch {
            runCatching { session.workoutProgramSkip(date = d, programId = programId, skipped = skipped) }
                .onFailure { e -> _ui.update { it.copy(actionError = (e as? ApiException)?.error?.message ?: "Couldn't save that.") } }
            load()
        }
    }

    /** Pick 5/3/1's 7th week (v0.561). */
    fun pickSeventhWeek(programId: String, kind: String) {
        viewModelScope.launch {
            runCatching { session.seventhWeek(programId = programId, kind = kind) }
                .onFailure { e -> _ui.update { it.copy(actionError = (e as? ApiException)?.error?.message ?: "Couldn't save that.") } }
            load()
        }
    }

    /** "Did you play?" for a sport event that day (v0.538). */
    fun answerSport(eventId: String, went: Boolean) {
        val d = date ?: return
        _ui.update { u ->
            u.copy(sports = u.sports.map { if (it.eventId == eventId) it.copy(state = if (went) "went" else "skipped") else it })
        }
        viewModelScope.launch {
            runCatching { if (went) session.sportConfirm(eventId, d) else session.sportDecline(eventId, d) }
                .onFailure { e -> _ui.update { it.copy(actionError = (e as? ApiException)?.error?.message ?: "Couldn't save that.") } }
            load()
        }
    }

    /** Playing / Not playing on one of the day's games before it (0.677.0). */
    fun setSportPlaying(eventId: String, playing: Boolean) {
        val d = date ?: return
        _ui.update { u ->
            u.copy(sports = u.sports.map { if (it.eventId == eventId) it.copy(state = if (playing) "open" else "skipped") else it })
        }
        viewModelScope.launch {
            runCatching { session.sportPlaying(eventId = eventId, dateISO = d, playing = playing, userId = null) }
                .onFailure { e -> _ui.update { it.copy(actionError = (e as? ApiException)?.error?.message ?: "Couldn't save that.") } }
            load()
        }
    }

    /** The sport warm-up done, skipped, or neither (null) (v0.481). */
    fun setSportWarmupState(state: String?) {
        val d = date ?: return
        _ui.update { u -> u.copy(sportDay = u.sportDay?.copy(state = state)) }
        viewModelScope.launch {
            runCatching { session.setSportWarmupState(date = d, state = state ?: "") }
            load()
        }
    }

    /** Add a routine or an isometric workout to this day only (v0.477). */
    fun addExtra(kind: String, ref: String) {
        val d = date ?: return
        viewModelScope.launch {
            runCatching { session.addDayExtra(date = d, kind = kind, ref = ref) }
                .onFailure { e -> _ui.update { it.copy(actionError = (e as? ApiException)?.error?.message ?: "Couldn't add that.") } }
            load()
        }
    }

    /** Lift more (server 0.903+): add the picked lifts to the day only. */
    fun addLiftMore(group: String, ids: List<String>) {
        val d = date ?: return
        _ui.update { it.copy(liftMore = null) }
        viewModelScope.launch {
            runCatching { session.liftMore(date = d, group = group, ids = ids) }
                .onFailure { e -> _ui.update { it.copy(actionError = (e as? ApiException)?.error?.message ?: "Couldn't add those.") } }
            load()
        }
    }

    /** Lift more on a late workout (0.678.0): the lifts go on that late day. */
    fun addLateLiftMore(day: String, group: String, ids: List<String>) {
        _ui.update { it.copy(lateLiftMore = it.lateLiftMore - day) }
        viewModelScope.launch {
            runCatching { session.liftMore(date = day, group = group, ids = ids) }
                .onFailure { e -> _ui.update { it.copy(actionError = (e as? ApiException)?.error?.message ?: "Couldn't add those.") } }
            load()
        }
    }

    /** "Not today" on a late workout's Lift more (0.678.0). */
    fun dismissLateLiftMore(day: String) {
        _ui.update { it.copy(lateLiftMore = it.lateLiftMore - day) }
        viewModelScope.launch {
            runCatching { session.liftMoreDismiss(date = day) }
        }
    }

    /** Lift more's "Not today". */
    fun dismissLiftMore() {
        val d = date ?: return
        _ui.update { it.copy(liftMore = null) }
        viewModelScope.launch {
            runCatching { session.liftMoreDismiss(date = d) }
        }
    }

    /** Take a day extra off the day; anything logged for it stays. */
    fun removeExtra(id: String) {
        viewModelScope.launch {
            runCatching { session.removeDayExtra(id = id) }
            load()
        }
    }

    fun setWarmup(plannedWorkoutId: String, done: Boolean) {
        val d = date ?: return
        val today = java.time.LocalDate.now().toString()
        _ui.update { u ->
            u.copy(simple = u.simple.map { if (it.plannedWorkoutId == plannedWorkoutId) it.copy(done = done) else it })
        }
        viewModelScope.launch {
            runCatching {
                session.setWarmup(
                    date = d,
                    plannedWorkoutId = plannedWorkoutId,
                    done = done,
                    completedOn = if (d < today) today else null,
                )
            }
            load()
        }
    }

    /** A late day's warm-up done (0.676.0): counted for that day, done today. */
    fun setLateWarmup(day: String, plannedWorkoutId: String, done: Boolean) {
        val today = java.time.LocalDate.now().toString()
        updateLateWarmup(day = day, plannedWorkoutId = plannedWorkoutId) { it.copy(done = done) }
        viewModelScope.launch {
            runCatching {
                session.setWarmup(
                    date = day,
                    plannedWorkoutId = plannedWorkoutId,
                    done = done,
                    completedOn = if (day < today) today else null,
                )
            }
            load()
        }
    }

    /** Skip (or un-skip) a late day's warm-up (0.676.0). */
    fun setLateWarmupSkipped(day: String, plannedWorkoutId: String, skipped: Boolean) {
        updateLateWarmup(day = day, plannedWorkoutId = plannedWorkoutId) { it.copy(skipped = skipped) }
        viewModelScope.launch {
            runCatching { session.workoutSkip(date = day, plannedWorkoutId = plannedWorkoutId, poolExerciseId = "", skipped = skipped) }
            load()
        }
    }

    private fun updateLateWarmup(
        day: String,
        plannedWorkoutId: String,
        change: (com.kairos.app.data.remote.dto.SimplePlanDto) -> com.kairos.app.data.remote.dto.SimplePlanDto,
    ) {
        _ui.update { u ->
            val list = u.lateWarmups[day] ?: return@update u
            u.copy(lateWarmups = u.lateWarmups + (day to list.map { if (it.plannedWorkoutId == plannedWorkoutId) change(it) else it }))
        }
    }

    /** Skip (or un-skip) a Warm-up or Cardio plan for the day. */
    fun setSimpleSkipped(plannedWorkoutId: String, skipped: Boolean) {
        val d = date ?: return
        _ui.update { u ->
            u.copy(simple = u.simple.map { if (it.plannedWorkoutId == plannedWorkoutId) it.copy(skipped = skipped) else it })
        }
        viewModelScope.launch {
            runCatching { session.workoutSkip(d, plannedWorkoutId, "", skipped) }
            load()
        }
    }

    /** Clear every still-pending overdue day in one go: the user is declaring
     *  they are not going back to do them. Today is untouched. */
    fun restOverdue() {
        val days = _ui.value.lateDays.filter { !it.second }.map { it.first }
        if (days.isEmpty()) return
        _ui.update { it.copy(saving = true, actionError = null) }
        viewModelScope.launch {
            try {
                days.forEach { session.workoutRest(it) }
                _ui.update { it.copy(saving = false, savedTick = it.savedTick + 1) }
                load()
            } catch (e: ApiException) {
                _ui.update { it.copy(saving = false, actionError = e.error.message) }
            }
        }
    }

    /** Answer the day's suggestion: hides it; "light" / "ease" make the day
     *  lighter (the loggers' hints come back at 80% / 90%). */
    fun answerDaySuggestion(answer: String) {
        val s = _ui.value.suggestion ?: return
        val d = _ui.value.date ?: return
        _ui.update {
            it.copy(
                suggestion = null,
                light = when (answer) {
                    "light", "lightweek" -> 0.8
                    "ease" -> 0.9
                    else -> it.light
                },
            )
        }
        viewModelScope.launch {
            val ok = runCatching {
                session.answerSuggestion(
                    com.kairos.app.data.remote.dto.SuggestionAnswerRequest(date = d, key = s.key, answer = answer),
                )
            }.isSuccess
            // "Work around it", lighter or swapped legs, or a movement added
            // (server 0.675+/0.676+) changed today's plan: reload it.
            if (ok && (answer.contains(":") || answer == "lightweek")) load()
        }
    }

    /** Switch the day being logged (from the date picker) and reload its plan. */
    /** Strip pages fetched since the day last loaded (v0.463): scrolling asks
     *  often, each page goes once; a day load starts over (dots can change). */
    private val stripFetched = java.util.Collections.synchronizedSet(HashSet<Int>())

    /** Fetch (or refresh) one page of the week strip; page 0 comes with the
     *  day. The old copy stays up until the new one lands. */
    fun loadStripPage(page: Int) {
        if (page == 0 || !stripFetched.add(page)) return
        viewModelScope.launch {
            val got = runCatching { session.loadWorkoutStrip(page = page) }.getOrNull()
                ?: run { stripFetched.remove(page); return@launch }
            _ui.update { it.copy(stripPages = it.stripPages + (page to got)) }
        }
    }

    fun setDate(iso: String) {
        if (iso == date) return
        requestedDate = iso
        date = iso
        load()
    }

    private fun <T> parse(body: String?, ser: kotlinx.serialization.KSerializer<T>): T? =
        body?.let { runCatching { ApiClient.json.decodeFromString(ser, it) }.getOrNull() }

    private fun applyPending(plan: WorkoutPlanDto, pending: List<PendingWrite>): WorkoutPlanDto {
        var loggable = plan.loggable
        var out = plan
        for (w in pending) {
            if (w.url.substringAfter("/api/v1/", "").substringBefore("?") == "workouts/suggestion") {
                // An answer still queued offline: the card stays hidden.
                parse(w.body, com.kairos.app.data.remote.dto.SuggestionAnswerRequest.serializer())
                    ?.takeIf { it.date == out.date && it.slot.isEmpty() }
                    ?.let { a -> out = out.copy(suggestion = out.suggestion?.takeIf { it.key != a.key }) }
                continue
            }
            if (w.url.substringAfter("/api/v1/", "").substringBefore("?") == "workouts/sets") {
                parse(w.body, com.kairos.app.data.remote.dto.SaveSetsRequest.serializer())?.let { out = withQueuedSets(out, it) }
                continue
            }
            val path = w.url.substringAfter("/api/v1/", "")
            val d = when (path) {
                "workouts/complete", "workouts/uncomplete", "workouts/rest", "workouts/expire" ->
                    parse(w.body, WorkoutDateRequest.serializer())?.date
                "workouts/log" -> parse(w.body, WorkoutLogRequest.serializer())?.date
                else -> null
            }
            if (d != null && d == plan.date) {
                loggable = path == "workouts/uncomplete"
            }
        }
        return out.copy(loggable = loggable)
    }

    /** A set-logger save still queued offline: show its set count on the row. */
    private fun withQueuedSets(
        plan: WorkoutPlanDto,
        q: com.kairos.app.data.remote.dto.SaveSetsRequest,
    ): WorkoutPlanDto {
        fun patch(b: WorkoutBlockDto) =
            if (b.plannedWorkoutId != q.plannedWorkoutId) b
            else b.copy(
                exercises = b.exercises.map { e ->
                    if (e.poolExerciseId != q.slotId) e
                    else e.copy(
                        setCount = q.sets.size,
                        open = q.open && q.sets.isNotEmpty(),
                        summary = if (q.sets.isEmpty()) "" else if (q.sets.size == 1) "1 set" else "${q.sets.size} sets",
                    )
                },
            )
        return if (q.date == plan.date) plan.copy(workouts = plan.workouts.map { patch(it) })
        else plan.copy(
            overdue = plan.overdue.map { od ->
                if (od.date == q.date) od.copy(workouts = od.workouts.map { patch(it) }) else od
            },
            lateDone = plan.lateDone.map { od ->
                if (od.date == q.date) od.copy(workouts = od.workouts.map { patch(it) }) else od
            },
        )
    }

    /** Reps for a movement's top set. Digits only, two of them — nobody logs a
     *  hundred-rep set, and it keeps the box small enough to sit beside the
     *  weight. */
    /** Seconds box for a DURATION movement; minutes live in `onValue`. */
    fun onSeconds(key: String, exId: String, v: String) {
        val clean = v.filter { it.isDigit() }.take(2)
        _ui.update { s ->
            s.copy(
                blocks = s.blocks.map { b ->
                    if (b.key != key) b
                    else b.copy(inputs = b.inputs.map { if (it.poolExerciseId == exId) it.copy(seconds = clean) else it })
                },
                actionError = null,
            )
        }
    }

    fun onReps(key: String, exId: String, v: String) {
        val clean = v.filter { it.isDigit() }.take(2)
        _ui.update { s ->
            s.copy(
                blocks = s.blocks.map { b ->
                    if (b.key != key) b
                    else b.copy(inputs = b.inputs.map { if (it.poolExerciseId == exId) it.copy(reps = clean) else it })
                },
                actionError = null,
            )
        }
    }

    /** Fetch the movement pool once, for the swap picker. */
    fun loadPool() {
        if (_ui.value.pool.isNotEmpty() || _ui.value.poolLoading) return
        _ui.update { it.copy(poolLoading = true) }
        viewModelScope.launch {
            val items = runCatching { session.loadWorkoutPool().exercises }.getOrDefault(emptyList())
            _ui.update { it.copy(pool = items, poolLoading = false) }
        }
    }

    /**
     * Swap a planned movement for a variation for THIS DAY ONLY — back squat for
     * front squat, flat bench for incline. Nothing is written until the block is
     * logged, and the weekly plan is never edited: the log simply carries the
     * chosen movement's id, which the server accepts because it validates the
     * plan's owner, not which movements the plan contains.
     *
     * Typed value and reps are kept: you swapped the movement, not the effort.
     */
    fun swapMovement(key: String, exId: String, to: PoolExerciseDto) {
        _ui.update { s ->
            val block = s.blocks.firstOrNull { it.key == key }
            // Swapping onto a movement the block already has would collapse two
            // rows onto one id and log only one of them.
            if (block != null && block.inputs.any { it.poolExerciseId == to.id && it.poolExerciseId != exId }) {
                return@update s.copy(actionError = "${to.name} is already in this workout.")
            }
            s.copy(
                blocks = s.blocks.map { b ->
                    if (b.key != key) b
                    else b.copy(
                        inputs = b.inputs.map { m ->
                            if (m.poolExerciseId != exId) m
                            else m.copy(
                                poolExerciseId = to.id,
                                name = to.name,
                                plannedExerciseId = m.plannedExerciseId ?: m.poolExerciseId,
                                swappedFromName = m.swappedFromName ?: m.name,
                            )
                        },
                    )
                },
                actionError = null,
            )
        }
    }

    /** Put the planned movement back. */
    fun undoSwap(key: String, exId: String) {
        _ui.update { s ->
            s.copy(
                blocks = s.blocks.map { b ->
                    if (b.key != key) b
                    else b.copy(
                        inputs = b.inputs.map { m ->
                            val planned = m.plannedExerciseId
                            val plannedName = m.swappedFromName
                            if (m.poolExerciseId != exId || planned == null || plannedName == null) m
                            else m.copy(
                                poolExerciseId = planned,
                                name = plannedName,
                                plannedExerciseId = null,
                                swappedFromName = null,
                            )
                        },
                    )
                },
                actionError = null,
            )
        }
    }

    fun onValue(key: String, exId: String, v: String) {
        _ui.update { s ->
            s.copy(
                blocks = s.blocks.map { b ->
                    if (b.key != key) b
                    else b.copy(inputs = b.inputs.map { if (it.poolExerciseId == exId) it.copy(value = v) else it })
                },
                actionError = null,
            )
        }
    }

    /** Skip (or un-skip) one movement for the day. Saved on the server, where a
     *  skip counts as done for that movement: the day completes once every
     *  movement is logged or skipped. Keyed on the block's row key, not its plan
     *  id: an overdue block lives on an earlier date and the two differ there. */
    fun setMovementSkipped(key: String, exId: String, skipped: Boolean) {
        val block = _ui.value.blocks.find { it.key == key } ?: return
        val d = block.date ?: date ?: return
        // A swapped row is skipped under the PLANNED movement — the slot it fills.
        val slot = block.inputs.firstOrNull { it.poolExerciseId == exId }
            ?.let { it.plannedExerciseId ?: it.poolExerciseId } ?: exId
        applySkip(key, exId, skipped)
        viewModelScope.launch {
            try {
                session.workoutSkip(d, block.plannedWorkoutId, slot, skipped)
                _ui.update { it.copy(savedTick = it.savedTick + 1) }
                cacheCurrentPlan()
            } catch (e: ApiException) {
                applySkip(key, exId, !skipped)
                _ui.update { it.copy(actionError = e.error.message) }
            }
        }
    }

    /** Skip or un-skip a block with no movements to enter, as a whole. */
    fun setBlockSkipped(key: String, skipped: Boolean) {
        val block = _ui.value.blocks.find { it.key == key } ?: return
        val d = block.date ?: date ?: return
        applySkip(key, null, skipped)
        viewModelScope.launch {
            try {
                session.workoutSkip(d, block.plannedWorkoutId, "", skipped)
                _ui.update { it.copy(savedTick = it.savedTick + 1) }
                cacheCurrentPlan()
            } catch (e: ApiException) {
                applySkip(key, null, !skipped)
                _ui.update { it.copy(actionError = e.error.message) }
            }
        }
    }

    /** Local half of a skip: flag the movement (or every movement when [exId] is
     *  null) and recompute the plan's tick. Typed values are kept — skipping
     *  doesn't delete anything already logged. */
    private fun applySkip(key: String, exId: String?, skipped: Boolean) {
        _ui.update { s ->
            s.copy(
                blocks = s.blocks.map { b ->
                    if (b.key != key) b
                    else {
                        val inputs = b.inputs.map {
                            if (exId != null && it.poolExerciseId != exId) it
                            else it.copy(skipped = skipped)
                        }
                        b.copy(inputs = inputs, logged = blockDone(inputs, b.logged))
                    }
                },
                actionError = null,
            )
        }
    }

    /** The tick beside a plan's name: every tracked movement logged or skipped.
     *  With nothing tracked, whatever the block already said stands. */
    private fun blockDone(inputs: List<MovementInput>, fallback: Boolean): Boolean {
        val tracked = inputs.filter { it.tracked }
        return if (tracked.isEmpty()) fallback else tracked.all { it.logged || it.skipped }
    }

    /**
     * Mark a block (or one movement in it) as saving / saved. `exId` null means
     * the whole block, which is only the shape with no movements to hang a
     * button on.
     */
    private fun markSaving(key: String, exId: String?, busy: Boolean, saved: Boolean) {
        _ui.update { s ->
            s.copy(
                blocks = s.blocks.map { b ->
                    if (b.key != key) return@map b
                    val inputs = b.inputs.map { m ->
                        if (exId != null && m.poolExerciseId != exId) m
                        else m.copy(
                            saving = busy,
                            logged = if (saved) true else m.logged,
                            savedAt = if (saved) m.savedAt + 1 else m.savedAt,
                            // Logging un-skips on the server; match it here.
                            skipped = if (saved) false else m.skipped,
                        )
                    }
                    // The tick by the plan name means the whole plan is in, so it
                    // waits for the last movement rather than lighting up as soon
                    // as one of several is logged.
                    val allIn =
                        if (inputs.isEmpty()) saved || b.logged
                        else blockDone(inputs, saved || b.logged)
                    b.copy(
                        inputs = inputs,
                        saving = if (exId == null) busy else b.saving,
                        logged = allIn,
                    )
                },
                actionError = null,
            )
        }
    }

    /**
     * Log a block's entered (non-skipped) movements, or just one of them when
     * [exId] is given — which is how every card with movements now saves, since
     * each movement carries its own Log button. The server replaces only the
     * movements a submission covers, so logging the bench press leaves the
     * incline press on the same plan untouched. Other blocks stay open.
     */
    fun saveBlock(key: String, exId: String? = null, replace: Boolean = false) {
        val block = _ui.value.blocks.find { it.key == key } ?: return
        val d = block.date ?: date ?: return
        val targets =
            if (exId == null) block.inputs else block.inputs.filter { it.poolExerciseId == exId }
        // One movement with nothing typed: nothing to send. An empty log used to
        // reach the server and clear every movement already logged on the plan.
        if (exId != null && targets.none { it.hasEntry() }) return
        markSaving(key, exId, busy = true, saved = false)
        viewModelScope.launch {
            try {
                // A movement Logged while marked skipped is being un-skipped by
                // the log itself, so its value is sent like any other.
                val entries = targets.filter { exId != null || !it.skipped }.mapNotNull { m ->
                    val raw = if (m.metric == "DURATION") {
                        val mins = m.value.trim().toDoubleOrNull() ?: 0.0
                        val secs = m.seconds.trim().toDoubleOrNull() ?: 0.0
                        (mins * 60 + secs).takeIf { it > 0 }
                    } else {
                        m.value.trim().toDoubleOrNull()
                    }
                    raw?.let { v ->
                        PlannedEntryDto(
                            m.poolExerciseId,
                            m.metric,
                            v,
                            m.unit,
                            // The planned slot this fills, when swapped for the day.
                            swappedFrom = m.plannedExerciseId,
                            // Reps ride along with a weight; everything else ignores them.
                            reps = if (m.metric == "WEIGHT") m.reps.trim().toIntOrNull()?.takeIf { it > 0 } else null,
                        )
                    }
                }
                // `d` is the day the workout counts for; this is the day it is
                // being logged on. Captured HERE rather than when an offline
                // write is replayed — a log queued on Tuesday and synced on
                // Thursday was still done on Tuesday.
                val loggedOn = java.time.LocalDate.now().toString()
                val ack = session.logWorkout(
                    d,
                    block.plannedWorkoutId,
                    entries,
                    replace = replace,
                    detectConflict = true,
                    completedOn = if (loggedOn != d) loggedOn else null,
                )
                if (ack.status == "conflict" && ack.conflict != null) {
                    markSaving(key, exId, busy = false, saved = false)
                    _ui.update {
                        it.copy(
                            conflict = ack.conflict,
                            conflictPlanId = key,
                            conflictExerciseId = exId,
                        )
                    }
                } else {
                    markSaving(key, exId, busy = false, saved = true)
                    _ui.update { it.copy(savedTick = it.savedTick + 1) }
                    cacheCurrentPlan()
                }
            } catch (e: ApiException) {
                markSaving(key, exId, busy = false, saved = false)
                _ui.update { it.copy(actionError = e.error.message) }
            }
        }
    }

    /** "Update" on the already-logged prompt: overwrite the existing entry. */
    fun confirmReplace() {
        val planId = _ui.value.conflictPlanId ?: return
        val exId = _ui.value.conflictExerciseId
        _ui.update { it.copy(conflict = null, conflictPlanId = null, conflictExerciseId = null) }
        saveBlock(planId, exId, replace = true)
    }

    fun dismissConflict() =
        _ui.update { it.copy(conflict = null, conflictPlanId = null, conflictExerciseId = null) }

    /** Mark the day a rest day (SKIPPED). Used from the workouts overview. */
    /** Re-fetch the raw plan for this date and refresh the "workout" cache, so a
     *  successful log/expire keeps Room current (mirrors what load() does). */
    private fun cacheCurrentPlan() {
        viewModelScope.launch {
            runCatching { session.loadWorkout(requestedDate) }.getOrNull()?.let { raw ->
                runCatching {
                    cache.writeAs("workout", requestedDate ?: "today", session.currentPersonId() ?: PayloadCacheStore.HOUSEHOLD, WorkoutPlanDto.serializer(), raw)
                }
            }
        }
    }

    /**
     * Mark a day rest/skip. [day] names the day to clear; null means the screen's
     * own day. An overdue workout lives on an EARLIER date, so resting it has to
     * send that date — resting "today" left the overdue task PENDING, which is
     * why the late count and the overdue entry survived a skip.
     */
    fun restDay(day: String? = null) {
        val d = day ?: date ?: return
        _ui.update { it.copy(saving = true, actionError = null) }
        viewModelScope.launch {
            try {
                session.workoutRest(d)
                _ui.update { it.copy(saving = false, done = true, savedTick = it.savedTick + 1) }
                load()
            } catch (e: ApiException) {
                _ui.update { it.copy(saving = false, actionError = e.error.message) }
            }
        }
    }

    /** Adjust today, Short on time: estimates and the preview (v0.468). */
    fun adjustShort(minutes: Int, picks: List<String>, cardioMin: Int, onAnswer: (com.kairos.app.data.remote.dto.ShortAnswerDto) -> Unit) {
        viewModelScope.launch {
            try {
                onAnswer(session.adjustShort(minutes = minutes, picks = picks, cardioMin = cardioMin))
            } catch (e: ApiException) {
                _ui.update { it.copy(actionError = e.error.message) }
            }
        }
    }

    /** Adjust today: the preview for Low energy, Sick or Hurt. */
    fun adjustPreview(
        mode: String,
        how: String?,
        area: String?,
        replace: Boolean? = null,
        onPreview: (com.kairos.app.data.remote.dto.AdjustPreviewDto) -> Unit,
    ) {
        viewModelScope.launch {
            try {
                onPreview(session.adjustPreview(mode = mode, how = how, area = area, replace = replace))
            } catch (e: ApiException) {
                _ui.update { it.copy(actionError = e.error.message) }
            }
        }
    }

    /** Change a confirmed game from the Additional card (v0.466). */
    fun editSport(sessionId: String, minutes: Int?, effort: String?, hurt: String?) {
        viewModelScope.launch {
            try {
                session.editSportSession(sessionId = sessionId, minutes = minutes, effort = effort, hurt = hurt)
                load()
            } catch (e: ApiException) {
                _ui.update { it.copy(actionError = e.error.message) }
            }
        }
    }

    /** Undo this week's swap of this day with another weekday (server 0.677+). */
    /** Swap today with a later day this week (server 0.883.0), then reload. */
    fun swapDay(withDow: Int) {
        viewModelScope.launch {
            _ui.update { it.copy(saving = true) }
            runCatching { session.swapDay(withDow = withDow) }
                .onFailure { e -> _ui.update { it.copy(actionError = (e as? ApiException)?.error?.message ?: "Couldn't swap.") } }
            _ui.update { it.copy(saving = false) }
            load()
        }
    }

    fun undoDaySwap() {
        val d = _ui.value.date ?: return
        viewModelScope.launch {
            val ok = runCatching {
                session.answerSuggestion(
                    com.kairos.app.data.remote.dto.SuggestionAnswerRequest(date = d, key = "swap", answer = "undo"),
                )
            }.isSuccess
            if (ok) load()
        }
    }

    /** Adjust today with [req], or undo it (null). */
    fun adjust(req: com.kairos.app.data.remote.dto.AdjustRequest?) {
        _ui.update { it.copy(saving = true, actionError = null) }
        viewModelScope.launch {
            try {
                session.adjust(req)
                _ui.update { it.copy(saving = false, savedTick = it.savedTick + 1) }
                load()
            } catch (e: ApiException) {
                _ui.update { it.copy(saving = false, actionError = e.error.message) }
            }
        }
    }

    /** Close a missed/overdue workout for the day so it stops showing. */
    fun expire() {
        val d = date ?: return
        _ui.update { it.copy(expiring = true, actionError = null) }
        viewModelScope.launch {
            try {
                session.workoutExpire(d)
                _ui.update { it.copy(expiring = false, done = true, savedTick = it.savedTick + 1) }
                cacheCurrentPlan()
            } catch (e: ApiException) {
                _ui.update { it.copy(expiring = false, actionError = e.error.message) }
            }
        }
    }

    private fun MovementInput.hasEntry(): Boolean =
        if (metric == "DURATION") {
            ((value.trim().toDoubleOrNull() ?: 0.0) * 60 + (seconds.trim().toDoubleOrNull() ?: 0.0)) > 0
        } else {
            (value.trim().toDoubleOrNull() ?: 0.0) > 0
        }

    private fun fmt(d: Double): String =
        if (d == d.toLong().toDouble()) d.toLong().toString() else d.toString()
}
