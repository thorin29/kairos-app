package com.kairos.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Wire shapes for the /api/v1 surface, matching docs/API.md exactly. Success
 * responses are the raw object (no envelope); only errors are wrapped. The
 * client tolerates unknown fields (configured on the Json instance), so the
 * server adding fields within v1 never breaks us.
 */

@Serializable
data class MetaDto(
    val apiVersion: Int,
    val appVersion: String,
    val minClient: Int,
)

@Serializable
data class PersonDto(
    val id: String,
    val name: String,
    val shortName: String,
    val avatarUrl: String? = null,
    val avatarPosition: String? = null,
    val avatarIcon: String? = null,
    val color: String? = null,
    val role: String,
    val kind: String,
    /** A companion chosen as the profile picture (web 0.582+). Drawn whole via
     *  CompanionAvatarArt, never cropped like a photo. Appended + defaulted. */
    val avatarCompanion: AvatarCompanionDto? = null,
)

@Serializable
data class AvatarCompanionDto(
    val species: String = "",
    /** 0 hatchling, 1 juvenile, 2 adult. */
    val stage: Int = 0,
    /** Device-authed sprite URL, relative to the API base. */
    val image: String = "",
)

/** Use an owned companion, at a reached stage, as the profile picture. */
@Serializable
data class CompanionAvatarRequest(val species: String = "", val stage: Int = 0)

@Serializable
data class CompanionAvatarAckDto(val person: PersonDto? = null)


@Serializable
data class LoginRequest(
    val identifier: String,
    val password: String,
)

@Serializable
data class LoginResponse(
    // Legacy proof field. The app never reads it; kept optional so the server can
    // stop sending it without breaking this client's response parsing.
    val loginToken: String? = null,
    val person: PersonDto? = null,
)

@Serializable
data class ReauthRequest(
    val password: String,
)

@Serializable
data class ReauthResponse(
    val person: PersonDto? = null,
)

@Serializable
data class DeviceDto(
    val id: String,
    val name: String? = null,
    val enrolledAt: String,
    val lastSeenAt: String? = null,
    val status: String,
    val current: Boolean = false,
)

@Serializable
data class DevicesResponse(
    val devices: List<DeviceDto> = emptyList(),
)

@Serializable
data class RevokeDeviceResponse(
    val id: String,
    val revoked: Boolean = false,
)

@Serializable
data class EnrollResponse(
    val token: String,
    val expiresAt: String,
    val person: PersonDto,
)

@Serializable
data class JoinCheckRequest(val token: String)

@Serializable
data class JoinCheckResponse(
    val valid: Boolean = false,
    val hasPassword: Boolean = false,
    val name: String = "",
    val purpose: String = "join",
)

@Serializable
data class ForgotRequest(val identifier: String)

@Serializable
data class JoinRequest(
    val token: String,
    val password: String,
    val deviceName: String? = null,
)

@Serializable
data class TokenResponse(
    val token: String,
    val expiresAt: String,
)

@Serializable
data class RevokeResponse(
    val revoked: Boolean,
)

// --- Dashboard (GET /dashboard) ---

@Serializable
data class DashboardDto(
    val date: String,
    val percent: Int? = null,
    val money: DashboardMoneyDto? = null,
    val categories: List<CategoryBarDto> = emptyList(),
    /** A holiday's greeting and icon (server 0.897+), null on other days. */
    val holiday: HolidayGreetingDto? = null,
    val overdue: List<TaskDto> = emptyList(),
    val workoutOverdue: Int = 0,
    /** A rest day (server 0.650+): "planned" (the plan's Rest) or "skipped"
     *  (Rest / skip pressed); null otherwise. */
    val workoutRest: String? = null,
    /** Something else was logged that day (a game, a row, another workout). */
    val workoutExtraLogged: Boolean = false,
    /** Started, not finished (server 0.716): what's left. Null otherwise. */
    val workoutRemaining: List<String>? = null,
    /** Two or more workouts today (server 0.745+): how many are done or skipped. */
    val workoutBlocks: WorkoutBlocksDto? = null,
    /** The home tile (server 0.798+): each workout by name, and the plan's kinds. */
    val workoutCard: WorkoutCardDto? = null,
    val reading: List<ReadingProgressDto> = emptyList(),
    val groups: List<TaskGroupDto> = emptyList(),
    val personalReading: PersonalReadingDto? = null,
    val upForGrabs: List<UpForGrabsDto> = emptyList(),
    val alwaysOpen: List<AlwaysOpenDashDto> = emptyList(),
    val getAhead: List<GetAheadChoreDto> = emptyList(),
    val school: SchoolDashDto? = null,
    val schedule: List<ScheduleItemDto> = emptyList(),
    val sportPrompts: List<SportPromptDto> = emptyList(),
    val choreBadges: List<ChoreBadgeDto> = emptyList(),
    /** Chores finished that day, up-for-grabs included (server 0.904.5+). */
    val choresDoneToday: Int = 0,
    // ---- Tasks tile (0.607, server 0.839), appended ----
    val upcomingTasks: List<UpcomingTileTaskDto> = emptyList(),
    val upcomingTaskCount: Int = 0,
    // ---- Paused workouts tile (0.609.0, server 0.841), appended ----
    val workoutPause: WorkoutPauseTileDto? = null,
    // ---- Action items (0.606, server 0.838), appended ----
    val classPrompts: List<ClassPromptDto> = emptyList(),
    val shoppingTrips: List<ShoppingTripDto> = emptyList(),
    val rollover: RolloverDto? = null,
    val actionCount: Int = 0,
    // ---- Family reward in Action items (0.619, server 0.851), appended ----
    val familyReward: FamilyRewardItemDto? = null,
    // ---- Store list sizes for Action items (0.627, server 0.856), appended ----
    val shoppingStores: List<ShoppingStoreCountDto> = emptyList(),
    /** A parent: the Action items tile always shows its Shopping lists row (server 0.858). */
    val shoppingPinned: Boolean = false,
    /** Someone else's shopping run under way (server 0.870+), in Go shopping's place. */
    val shoppingOthers: List<ShoppingOtherDto> = emptyList(),
    /** Books being read with no open goal (server 0.872+): the Reading tile shows them too. */
    val readingBooks: List<ReadingBookDto> = emptyList(),
    /** Plan what's next for the person's program (server 0.875+), for Action items. */
    val programPlan: ProgramPlanItemDto? = null,
)

/** The program's Action items line (server 0.875+): state "plan" (its last
 *  week, nothing planned) or "done" (ended, waiting; continuing: raises left). */
@Serializable
data class ProgramPlanItemDto(
    val name: String = "",
    val endsOn: String = "",
    val state: String = "plan",
    val continuing: Boolean = false,
)

/** A book being read with no open goal (server 0.872+): how far through it. */
@Serializable
data class ReadingBookDto(
    val bookId: String = "",
    val title: String = "",
    val unit: String = "PAGES",
    val pct: Int = 0,
)

/** Someone else shopping a store right now (server 0.870+). */
@Serializable
data class ShoppingOtherDto(
    val storeId: String = "",
    val storeName: String = "",
    val shopperName: String = "",
    val got: Int = 0,
    val total: Int = 0,
)

/** A store with no trip under way and how many lines are on its list. */
@Serializable
data class ShoppingStoreCountDto(val storeId: String = "", val storeName: String = "", val count: Int = 0)

/** Fix a reward's name (server 0.856+). */
@Serializable
data class CoopRenameRequest(val proposalId: String, val title: String)

/** A family reward waiting on a parent: pick a tie, plan it, or say it happened. */
@Serializable
data class FamilyRewardItemDto(
    val state: String = "",
    val title: String = "",
    val sub: String = "",
    /** Server 0.854+: the reward to plan, re-plan or check off (null on a tie). */
    val proposalId: String? = null,
    /** Server 0.854+: the reward with its plan split, for Plan it. */
    val goal: CoopGoalDto? = null,
    /** Server 0.854+: planned and its day is over (We did it / Not yet). */
    val passed: Boolean = false,
    /** Server 0.854+: a tie's ideas to pick from. */
    val candidates: List<RewardCandidateDto> = emptyList(),
)

@Serializable
data class RewardCandidateDto(val id: String = "", val title: String = "")

/** "After class": did you attend, and was work assigned. */
@Serializable
data class ClassPromptDto(
    val classId: String = "",
    val className: String = "",
    val dateISO: String = "",
    /** "Yesterday", "Tuesday", "Dec 1". */
    val whenLabel: String = "",
)

/** A shopping run in progress, for its shopper. */
@Serializable
data class ShoppingTripDto(
    val storeId: String = "",
    val storeName: String = "",
    val got: Int = 0,
    val total: Int = 0,
)

/** Admins: a new school term to set up (on the website). */
@Serializable
data class RolloverDto(val fromTermName: String? = null)

@Serializable
data class ClassPromptAnswer(
    val classId: String,
    val dateISO: String,
    val attended: Boolean,
    val work: ClassPromptWork? = null,
)

@Serializable
data class ClassPromptWork(val title: String, val type: String, val dueDate: String)

@Serializable
data class ReadingProgressDto(
    val bookId: String = "",
    val title: String = "",
    val unit: String = "PAGES",
    val pct: Int = 0,
    val behind: Boolean = false,
    val target: Int = 0,
    val dueDate: String = "",
    /** 0.591: pages a day and how far on or off pace. */
    val pace: BookPaceDto? = null,
)

/** A book's goal as pages a day (server 0.817): the pages left to the goal in
 *  play (catch-up included) over the days left, where steady reading would
 *  have you today, and how far behind (short of [missedDue]'s goal if one was
 *  missed) or ahead. [barPct] is the share of this stretch read, from the last
 *  goal reached (server 0.830); [tickPct] where on pace sits on it. */
@Serializable
data class BookPaceDto(
    val perDay: Int = 0,
    val left: Int = 0,
    val daysLeft: Int = 0,
    val target: Int = 0,
    val dueDate: String = "",
    val position: Int = 0,
    val onPace: Int = 0,
    val behind: Int = 0,
    val missedDue: String? = null,
    val ahead: Int = 0,
    val barPct: Int = 0,
    val tickPct: Int = 0,
    /** Every goal's date passed short of it (server 0.830): no pages a day. */
    val overdue: Boolean = false,
)

@Serializable
data class DashboardMoneyDto(
    val pendingApprovals: Int = 0,
    val rewardMonths: Int = 0,
)

@Serializable
data class SportPromptDto(
    val eventId: String = "",
    val title: String = "",
    val dateISO: String = "",
)

@Serializable
data class SportAnswerRequest(
    val eventId: String,
    val dateISO: String? = null,
)

@Serializable
data class ScheduleItemDto(
    val title: String = "",
    val allDay: Boolean = false,
    val timeLabel: String = "",
    val startMin: Int = 0,
    val color: String = "#64748b",
    val ownerName: String = "",
    val location: String? = null,
    val notes: String? = null,
    val didNotAttend: Boolean = false,
    val attendees: List<AttendeeDto> = emptyList(),
    /** A family reward's event: gold trophy (server 0.852+). */
    val reward: Boolean = false,
    /** Covers the whole household: show "Everyone" (server 0.852+). */
    val everyone: Boolean = false,
)

@Serializable
data class UpForGrabsDto(
    val id: String = "",
    val title: String = "",
    val isShared: Boolean = false,
    val releasedByName: String = "",
    val isOverdue: Boolean = false,
    val dueDate: String = "",
    val lastDoneISO: String? = null,
    val intervalDays: Int = 0,
    val furthestBehind: Boolean = false,
)

@Serializable
data class AlwaysOpenDashDto(
    val id: String = "",
    val title: String = "",
    val readyAtMs: Long? = null,
    val myCount: Int = 0,
    /** Its badge key (server 0.842), for the count circle's color. */
    val icon: String? = null,
)

@Serializable
data class ChoreBadgeDto(
    val icon: String = "",
    val count: Int = 0,
)

@Serializable
data class GetAheadChoreDto(
    val taskId: String = "",
    val title: String = "",
    val dueDateISO: String = "",
    val bonus: Double = 0.0,
)

@Serializable
data class SchoolDashDto(
    val targetISO: String? = null,
    val progress: List<SchoolCardProgressDto> = emptyList(),
    val getAhead: List<SchoolAheadDto> = emptyList(),
)

@Serializable
data class PersonalReadingDto(
    val passage: String = "",
    val read: Boolean = false,
)

@Serializable
data class CategoryBarDto(
    val category: String,
    val label: String,
    val total: Int,
    val complete: Int,
    val overdue: Int,
    val percent: Int,
)

@Serializable
data class TaskGroupDto(
    val category: String,
    val label: String,
    val items: List<TaskDto> = emptyList(),
)

@Serializable
data class TaskDto(
    val id: String,
    val title: String,
    val category: String,
    val status: String,
    val dueDate: String,
    val subtitle: String? = null,
    val isOverdue: Boolean = false,
    val stale: Boolean = false,
    val locked: Boolean = false,
    val isWorkout: Boolean = false,
    val completable: Boolean = false,
    val test: TaskTestDto? = null,
    /** Due time, minutes after midnight (server 0.839); null = any time that day. */
    val dueMinute: Int? = null,
    /** A check-and-replace task (server 0.918+): `last` has only Replaced. */
    val check: TaskCheckDto? = null,
)

/** A check-and-replace task's open check (server 0.918+). */
@Serializable
data class TaskCheckDto(
    val last: Boolean = false,
    /** Server 0.931+: when it was last replaced and when to replace it by. */
    val lastReplaced: String? = null,
    val replaceBy: String? = null,
    /** Server 0.931+: its check isn't due yet, so Still good changes nothing. */
    val early: Boolean = false,
)

/** A check-and-replace task's points (server 0.918+): months to check, to
 *  replace by, and when it was last replaced. */
@Serializable
data class CheckSpecDto(
    val checks: List<Int> = emptyList(),
    // No default, so it's always sent (0.674.1): the JSON leaves defaults
    // out, and the server took a missing one as "not a check".
    val replace: Int,
    val lastReplaced: String? = null,
    /** Each check's due time and reminders (server 0.919+). */
    val dueMinute: Int? = null,
    val reminders: List<Int>? = null,
)

/** A paused workout day, for the grey Workouts tile (server 0.841). */
@Serializable
data class WorkoutPauseTileDto(
    val title: String = "",
    val note: String? = null,
)

/** A task due after today, for the Tasks tile (server 0.839). */
@Serializable
data class UpcomingTileTaskDto(
    val id: String = "",
    val title: String = "",
    val dueISO: String = "",
    val dueMinute: Int? = null,
)

@Serializable
data class TaskTestDto(
    val score: Int? = null,
    val scoreMax: Int = 100,
)

/** Response of the task complete/uncomplete endpoints. */
@Serializable
data class TaskStatusDto(
    val id: String = "",
    val status: String = "",
)

/** Body for the day-level workout endpoints. */
@Serializable
data class WorkoutDateRequest(
    val date: String,
)

/** One program's workout on a day two programs share (server 0.750+). */
@Serializable
data class DayProgramBlockDto(
    val programId: String = "",
    val name: String = "",
    val plannedWorkoutIds: List<String> = emptyList(),
    val parts: List<String> = emptyList(),
    val done: Boolean = false,
    val skipped: Boolean = false,
    val doneCount: Int = 0,
    val total: Int = 0,
)

/** Body for skipping one program's workout for a day (server 0.750+). */
@Serializable
data class ProgramSkipRequest(
    val date: String,
    val programId: String,
    val skipped: Boolean,
)

/** Body for skipping one planned movement for a day. An empty
 *  [poolExerciseId] skips a plan logged as a single result (HIIT). */
@Serializable
data class WorkoutSkipRequest(
    val date: String,
    val plannedWorkoutId: String,
    val poolExerciseId: String,
    val skipped: Boolean,
)

/** Response of the workout complete/uncomplete/rest endpoints. */
@Serializable
data class WorkoutAckDto(
    val date: String = "",
    val status: String = "",
    val conflict: WorkoutConflictDto? = null,
)

@Serializable
data class WorkoutConflictDto(
    val name: String,
    val summary: String,
)

// --- Detailed workout logging (planned workouts) ---

@Serializable
data class WorkoutBlockDto(
    val plannedWorkoutId: String,
    val name: String,
    /** Plans sharing a muscle group are shown on one card. */
    val muscleGroup: String? = null,
    val exercises: List<PlannedMovementDto> = emptyList(),
    /** The plan's category (WEIGHTS, ROWING, HIIT...). Decides whether its
     *  movements open the set logger. Appended, nullable: older servers omit it. */
    val category: String? = null,
    /** A Core day (server 0.639+): its movements log together on one screen. */
    val core: Boolean = false,
    /** The month's plank test on a core day (server 0.644+): its pool id. It
     *  gets its own card, apart from the workout. */
    val coreTest: String? = null,
    /** The month's test movements (server 0.661+): the plank, or an
     *  Isometric day's three holds. One card for all of them. */
    val coreTests: List<String> = emptyList(),
    /** "Plank test" or "Monthly test" (server 0.661+). */
    val coreTestName: String? = null,
    /** Added to this day only from "+ Additional" (server 0.667+). */
    val extra: Boolean = false,
)

/** The cardio that covered a day's (server 0.924+): its name and the day it was done. */
@Serializable
data class CoveredByDto(
    val name: String = "",
    val date: String = "",
)

@Serializable
data class WorkoutPlanDto(
    val date: String,
    val loggable: Boolean = false,
    // All of the day's planned workouts (Core, Arms, ...).
    val workouts: List<WorkoutBlockDto> = emptyList(),
    // Past days whose workout is still pending, each with its own plan.
    val overdue: List<OverdueWorkoutDto> = emptyList(),
    /** Late workouts finished on this day (server 0.923+ today, 0.924+ any day). */
    val lateDone: List<OverdueWorkoutDto> = emptyList(),
    /** The days this day's own workout was logged late on (server 0.924+). */
    val loggedLateOn: List<String> = emptyList(),
    /** "Chest · Legs · Arms": the same title the web's day page shows. */
    val title: String = "",
    /** The last 8 days for the week strip (server 0.608+). */
    val strip: WorkoutStripDto? = null,
    /** The person's program and its week on this day (server 0.611+). */
    val program: ProgramInfoDto? = null,
    /** The day's suggestion card (server 0.612+). */
    val suggestion: SuggestionDto? = null,
    /** Today was made lighter: the share of the usual weights. */
    val light: Double? = null,
    /** Areas marked sore (server 0.675+): Adjust today opens Hurt on the first. */
    val sore: List<String> = emptyList(),
    /** The weekday this day traded plans with this week (server 0.677+). */
    val swappedWith: String? = null,
    /** "Workouts paused · Sick through Fri, Nov 14" (server 0.678+), or null. */
    val paused: String? = null,
    /** Today's adjustment (server 0.658+): which, its header, what it drops. */
    val adjusted: AdjustedDto? = null,
    /** A sport on the calendar that day (server 0.662+): the warm-up switch. */
    val sportDay: SportDayDto? = null,
    /** The day's sport events, each its own workout (server 0.744+). */
    val sports: List<DaySportDto> = emptyList(),
    /** One per program when two run that day (server 0.750+). */
    val programBlocks: List<DayProgramBlockDto> = emptyList(),
    /** When the planned workout is done that day (server 0.744+). */
    val workoutTime: WorkoutTimeDto? = null,
    /** Section order for this weekday: WARMUP, CARDIO, STRENGTH, CONDITIONING,
     *  STRETCH, SPORT (server 0.615+; empty on an older server). */
    val order: List<String> = emptyList(),
    /** The day's Warm-up and Cardio plans, which hold no movements. */
    val simple: List<SimplePlanDto> = emptyList(),
    /** Everything rowed, run, rucked or otherwise done that day. */
    val cardio: List<CardioEntryDto> = emptyList(),
    /** The day's planned conditioning workouts, for the timer (server 0.616+). */
    val conditioning: List<ConditioningPlanDto> = emptyList(),
    /** Conditioning plans picked on the day (server 0.617+). */
    val picks: List<PickPlanDto> = emptyList(),
    /** USMC HITT entries that day (server 0.902+), each its own card. */
    val hitt: List<HittDayEntryDto> = emptyList(),
    /** Lift more (server 0.903+): extra lifts once the day's lifting is done. */
    val liftMore: LiftMoreDto? = null,
    /** The monthly benchmark: offered, or this month's due (server 0.617+). */
    val benchmark: BenchmarkDto? = null,
    /** Every conditioning result logged that day (server 0.619+). */
    val conditioningDone: List<PickDoneDto> = emptyList(),
    /** What was logged that day outside its plans, so a past day shows what
     *  was done (server 0.623+). */
    val loggedOther: List<LoggedOtherDto> = emptyList(),
    /** Program lifts done together today (server 0.894+): opening one opens
     *  them all, in the order they're done. */
    val flows: List<DayFlowDto> = emptyList(),
    /** Walks, runs, rucks and hikes tracked in the app, listed with the day's
     *  workouts (server 0.813+). */
    val tracked: List<TrackedItemDto> = emptyList(),
    /** Anything at all logged that day (server 0.623+). */
    val loggedAny: Boolean = false,
    /** Marked a rest day (server 0.624+). */
    val rested: Boolean = false,
    /** The plan makes this weekday a rest day (server 0.646+): no Rest / skip
     *  and no sections; `loggedOther` lists rows and conditioning too. */
    val restPlanned: Boolean = false,
    /** The day's family WOD (server 0.679+), or null. */
    val familyWod: FamilyWodDto? = null,
)

@Serializable
data class ConditioningMoveDto(
    val name: String = "",
    val reps: Int? = null,
    val distance: Double? = null,
    val weight: Double? = null,
    /** "10 Kettlebell swing @ 35 lb". */
    val line: String = "",
)

@Serializable
data class ConditioningBestDto(val name: String = "", val result: String = "")

/** A planned conditioning workout (server 0.616+). */
@Serializable
data class ConditioningPlanDto(
    val plannedWorkoutId: String = "",
    val hiitWorkoutId: String = "",
    val name: String = "",
    /** AMRAP, EMOM, TABATA, FOR_TIME, TIMED_STATIONS… */
    val type: String = "",
    val capSec: Int? = null,
    val movements: List<ConditioningMoveDto> = emptyList(),
    val resultLabel: String = "",
    /** REPS or DURATION: how the result is logged. */
    val resultMetric: String = "REPS",
    val today: String? = null,
    val last: String? = null,
    val best: ConditioningBestDto? = null,
    /** The person's own best (server 0.849): Rx, or Scaled if never done Rx. */
    val myBest: String? = null,
    val effort: String? = null,
    val hurt: String? = null,
    /** The Scaled version's movements, when it differs (server 0.617+). */
    val scaled: List<ConditioningMoveDto>? = null,
    /** How it's done. */
    val about: String? = null,
    /** RX or SCALED: the version to start on. */
    val version: String = "RX",
)

/** Something logged on a "pick on the day" Conditioning plan. */
@Serializable
data class PickDoneDto(val name: String = "", val result: String? = null)

/** A Conditioning plan with no workout chosen ahead (server 0.617+): done by
 *  any conditioning logged that day. */
@Serializable
data class PickPlanDto(
    val plannedWorkoutId: String = "",
    val name: String = "",
    val done: List<PickDoneDto> = emptyList(),
    val effort: String? = null,
    val hurt: String? = null,
    val skipped: Boolean = false,
    /** The conditioning rotation's pick for the day (server 0.899+): done
     *  longest ago, not the same kind as the last one. */
    val suggest: RotationPickDto? = null,
)

@Serializable
data class RotationPickDto(
    val hiitWorkoutId: String = "",
    val name: String = "",
    val type: String = "",
    val minutes: Int? = null,
)

@Serializable
data class BenchmarkWorkoutDto(
    val hiitWorkoutId: String = "",
    val name: String = "",
    val about: String? = null,
    val minutes: Int? = null,
)

/** OFFER (ask once) or SUGGEST (this month's is due). */
@Serializable
data class BenchmarkDto(val state: String = "", val workout: BenchmarkWorkoutDto? = null)

/** POST workouts/benchmark. answer: yes, later, never, skip. */
@Serializable
data class BenchmarkRequest(val date: String, val answer: String)

@Serializable
data class BenchmarkAnswerDto(val date: String = "", val benchmark: BenchmarkDto? = null)

/** A workout that can be picked for the day (server 0.617+). */
@Serializable
data class ConditioningChoiceDto(
    val hiitWorkoutId: String = "",
    val name: String = "",
    val type: String = "",
    val capSec: Int? = null,
    val minutes: Int? = null,
    /** DAILY, BENCHMARK, HERO, BUILT or null. */
    val kind: String? = null,
    val mine: Boolean = false,
    val about: String? = null,
    val equipment: List<String> = emptyList(),
    val movements: List<ConditioningMoveDto> = emptyList(),
    val scaled: List<ConditioningMoveDto>? = null,
    val resultLabel: String = "",
    val resultMetric: String = "REPS",
    val last: String? = null,
    val lastDate: String? = null,
    val best: ConditioningBestDto? = null,
    /** The person's own best (server 0.849). */
    val myBest: String? = null,
)

@Serializable
data class EquipmentDto(
    val key: String = "",
    val label: String = "",
    val have: Boolean = true,
    val sizes: List<Double> = emptyList(),
    val unit: String = "",
)

@Serializable
data class ConditioningChoicesDto(
    val date: String = "",
    val choices: List<ConditioningChoiceDto> = emptyList(),
    val version: String = "RX",
    val equipment: List<EquipmentDto> = emptyList(),
)

@Serializable
data class BuiltMoveDto(
    val name: String = "",
    val reps: Int? = null,
    val distance: Double? = null,
    val weight: Double? = null,
)

@Serializable
data class BuiltScaledDto(
    val reps: Int? = null,
    val distance: Double? = null,
    val weight: Double? = null,
)

/** A Build one workout: made on the server, sent back to log or save. */
@Serializable
data class BuiltWorkoutDto(
    val name: String = "",
    val type: String = "",
    val capSec: Int? = null,
    val minutes: Int = 12,
    val about: String = "",
    val moves: List<BuiltMoveDto> = emptyList(),
    val scaled: List<BuiltScaledDto> = emptyList(),
)

/** POST workouts/conditioning/build. format: AMRAP, EMOM, TABATA, FOR_TIME,
 *  CHIPPER; focus: ANY, KETTLEBELL, CLUBS, BALL, BODYWEIGHT. */
@Serializable
data class BuildRequest(val minutes: Int, val format: String, val focus: String, val seed: Int)

@Serializable
data class BuildResponseDto(
    val built: BuiltWorkoutDto? = null,
    /** Rx and Scaled lines to show. */
    val movements: List<ConditioningMoveDto> = emptyList(),
    val scaled: List<ConditioningMoveDto> = emptyList(),
)

/** POST workouts/conditioning/log: a named workout or a built one. */
@Serializable
data class ConditioningLogRequest(
    val date: String,
    val value: Double,
    val version: String? = null,
    val completedOn: String? = null,
    val hiitWorkoutId: String? = null,
    val built: BuiltWorkoutDto? = null,
)

@Serializable
data class SaveBuiltRequest(val built: BuiltWorkoutDto)

@Serializable
data class SaveBuiltDto(val hiitWorkoutId: String = "")

/** A Warm-up or Cardio plan for the day (server 0.615+). */
@Serializable
data class SimplePlanDto(
    val plannedWorkoutId: String = "",
    val name: String = "",
    /** WARMUP or CARDIO. */
    val category: String = "",
    val done: Boolean = false,
    val skipped: Boolean = false,
    /** A Warm-up's routine; null: a plain check (server 0.622+). */
    val routine: WarmupRoutineDto? = null,
    /** Added to this day only from "+ Additional" (server 0.667+). */
    val extra: Boolean = false,
    /** Cardio covered by cardio logged for another day (server 0.924+). */
    val coveredBy: CoveredByDto? = null,
)

/** POST workouts/extras (server 0.667+): kind "mobility", "stretching" or "iso". */
@Serializable
data class AddDayExtraRequest(val date: String, val kind: String, val ref: String)

@Serializable
data class DayExtraIdRequest(val id: String)

/** GET workouts/swap (server 0.883.0): today's Swap day choices. */
@Serializable
data class SwapOptionsDto(val canSwap: Boolean = false, val options: List<SwapOptionDto> = emptyList())

@Serializable
data class SwapOptionDto(
    val dow: Int,
    val date: String,
    /** "Wed". */
    val label: String,
    val title: String,
    val game: Boolean = false,
)

/** POST workouts/swap: one of the options' weekdays (0 = Sunday). */
@Serializable
data class SwapDayRequest(val withDow: Int)

@Serializable
data class CardioConcept2Dto(
    val resultId: String = "",
    /** The hand entry it replaced ("1,500 m"): Undo puts it back. */
    val replaced: String? = null,
)

/** One cardio session on the day (server 0.615+). */
@Serializable
data class CardioEntryDto(
    val sessionId: String = "",
    val name: String = "",
    /** "2,000 m · 7:45 · 1:56.3 /500m". */
    val summary: String = "",
    val concept2: CardioConcept2Dto? = null,
    val effort: String? = null,
    val hurt: String? = null,
)

/** POST workouts/cardio. activity: row, run, ruck, hike, walk, jump_rope, bike, other. */
@Serializable
data class CardioLogRequest(
    val date: String,
    val activity: String,
    val meters: Double? = null,
    val distance: Double? = null,
    val seconds: Int? = null,
    val load: Double? = null,
    val completedOn: String? = null,
)

/** POST workouts/track (server 0.777+): path is [[lat, lng, ms], …]. */
@Serializable
data class TrackSaveRequest(
    val clientId: String,
    val activity: String,
    val startAt: String,
    val endAt: String,
    val movingSec: Int,
    val distanceM: Double,
    val load: Double? = null,
    val path: List<List<Double>> = emptyList(),
)

/** Today on a backpacking trip (server 0.778+): status asked, hiking, skip or null. */
@Serializable
data class BackpackTodayDto(
    val date: String = "",
    val day: Int = 0,
    val of: Int = 0,
    val status: String? = null,
    val miles: Double = 0.0,
    /** The trip's calendar event (server 0.787+): Trip opens it. */
    val eventId: String? = null,
    val title: String? = null,
)

/** A finished trip's totals (server 0.779+). */
@Serializable
data class TripSummaryDto(
    val from: String = "",
    val to: String = "",
    val days: Int = 0,
    val miles: Double = 0.0,
    val minutes: Int = 0,
    val gainFt: Int? = null,
    val lossFt: Int? = null,
)

@Serializable
data class BackpackDto(val today: BackpackTodayDto? = null, val lastTrip: TripSummaryDto? = null)

/** POST places/phone-points (server 0.779+): t is wall-clock ms. */
@Serializable
data class PhonePointDto(
    val t: Long,
    val lat: Double,
    val lng: Double,
    val acc: Double? = null,
    val speed: Double? = null,
    val alt: Double? = null,
    /** The barometer's elevation, metres (server 0.823+). */
    val baro: Double? = null,
)

@Serializable
data class PhonePointsRequest(val points: List<PhonePointDto>)

@Serializable
data class PhonePointsDto(val stored: Int = 0)

/** POST places/app-points (server 0.819+): everyday location sharing. t is
 *  wall-clock ms; act is still/walking/running/riding/driving; wifi only
 *  places the phone in a zone (the server doesn't keep it). */
@Serializable
data class AppPointDto(
    val t: Long,
    val lat: Double,
    val lng: Double,
    val acc: Double? = null,
    val speed: Double? = null,
    val course: Double? = null,
    val alt: Double? = null,
    val bat: Int? = null,
    val steps: Int? = null,
    val act: String? = null,
    val wifi: String? = null,
)

@Serializable
data class AppPointsRequest(val points: List<AppPointDto>)

/** POST places/sos (server 0.825+): start | update | safe | extend | found. */
@Serializable
data class SosRequest(
    val action: String,
    val silent: Boolean? = null,
    val battery: Int? = null,
    val floors: Double? = null,
    val climbM: Double? = null,
    val userId: String? = null,
    val mode: String? = null,
)

@Serializable
data class SosStartedDto(val id: String = "", val until: Long? = null)

/** An open SOS (GET places/sos). */
@Serializable
data class SosDto(
    val id: String,
    val userId: String,
    val name: String = "",
    val silent: Boolean = false,
    val startedAt: String = "",
    val until: String? = null,
    val battery: Int? = null,
    val floors: Double? = null,
    val climbFt: Int? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    val accuracyM: Double? = null,
    val lastAt: String? = null,
)

@Serializable
data class SosListDto(val sos: List<SosDto> = emptyList())

/** POST places/alarm (server 0.825+): effects siren, strobe, flash, vibrate. */
@Serializable
data class AlarmRequest(val userId: String, val effects: List<String> = emptyList(), val stop: Boolean = false)

/** POST places/app-sharing (server 0.824+): Share my location on or off; reason "off" or "permission". */
@Serializable
data class AppSharingRequest(val on: Boolean, val reason: String = "off")

/** GET places/app-zones (server 0.820+): zones placed in Kairos. */
@Serializable
data class AppZoneDto(
    val name: String,
    val lat: Double,
    val lng: Double,
    val radiusM: Double,
    val wifi: String? = null,
    val trackInside: Boolean = false,
)

@Serializable
data class AppZonesDto(val zones: List<AppZoneDto> = emptyList())

/** zone: the newest point's zone, for the Share my location page. */
@Serializable
data class AppPointsDto(val stored: Int = 0, val zone: String? = null)

/** POST workouts/backpacking: hiking answers "Hiking today?"; start + until starts a trip. */
@Serializable
data class BackpackRequest(val hiking: Boolean? = null, val start: Boolean? = null, val until: String? = null, val finish: Boolean? = null)

/** Saved, or queued offline ("{}": all defaults). */
@Serializable
data class TrackSavedDto(val sessionId: String = "", val date: String = "", val trackId: String = "")

/** Start or Stop pressed late (server 0.818): what Home Assistant saw. */
@Serializable
data class TrackFixStartDto(val fromISO: String = "", val addMin: Int = 0, val addM: Int = 0)

@Serializable
data class TrackFixEndDto(val toISO: String = "", val cutMin: Int = 0, val cutM: Int = 0)

@Serializable
data class TrackFixDto(val start: TrackFixStartDto? = null, val end: TrackFixEndDto? = null)

@Serializable
data class TrackFixResponse(val fix: TrackFixDto? = null)

@Serializable
data class TrackFixRequest(val id: String, val start: Boolean? = null, val end: Boolean? = null)

@Serializable
data class CardioRemoveRequest(val date: String, val sessionId: String)

@Serializable
data class CardioDayDto(val date: String = "", val cardio: List<CardioEntryDto> = emptyList())

@Serializable
data class WarmupRequest(
    val date: String,
    val plannedWorkoutId: String,
    val done: Boolean,
    val completedOn: String? = null,
)

/** Section orders: every day's, and weekdays ("0".."6") with their own. */
@Serializable
data class DayOrdersDto(
    val everyDay: List<String> = emptyList(),
    val days: Map<String, List<String>> = emptyMap(),
)

/** POST workouts/order. day null = every day; order null = reset. */
@Serializable
data class DayOrderRequest(val day: Int? = null, val order: List<String>? = null)

/** POST workouts/plan/scheme. scheme "" = any sets. */
@Serializable
data class PlanSchemeRequest(val plannedWorkoutId: String, val poolExerciseId: String, val scheme: String)

@Serializable
data class SchemeChoiceDto(val key: String = "", val label: String = "")

@Serializable
data class WorkoutStripDto(
    val today: String = "",
    val days: List<WorkoutStripDayDto> = emptyList(),
    /** Past days still open for logging (inside the overdue window). */
    val overdue: List<String> = emptyList(),
)

@Serializable
data class WorkoutStripDayDto(
    val date: String = "",
    /** The day's workout task: PENDING, COMPLETE, SKIPPED, or null (nothing planned). */
    val task: String? = null,
    val rested: Boolean = false,
    val logged: Boolean = false,
    /** The plan makes this weekday a rest day (server 0.650+). */
    val restPlanned: Boolean = false,
    /** The plan has a workout that weekday (server 0.651+). */
    val planned: Boolean = false,
)

/** One set as stored: weight and reps, reps alone, or seconds. */
@Serializable
data class MovementSetDto(
    val weight: Double? = null,
    val reps: Int? = null,
    val seconds: Int? = null,
    /** A Max test single tried and not made (server 0.928+). */
    val missed: Boolean = false,
)

@Serializable
data class MovementLastDto(
    val date: String = "",
    val sets: List<MovementSetDto> = emptyList(),
    /** How that day felt (server 0.862+). */
    val effort: String? = null,
)

/** GET workouts/sets: one planned movement's sets for a day, and last time's. */
@Serializable
data class MovementLogDto(
    val sets: List<MovementSetDto> = emptyList(),
    val loggedAs: LoggedAsDto? = null,
    val last: MovementLastDto? = null,
    val skipped: Boolean = false,
    /** Best weight at each rep count before this day (server 0.610+). */
    val records: List<RepRecordDto> = emptyList(),
    /** A hold's longest time before this day, seconds (server 0.929+). */
    val bestSeconds: Int? = null,
    /** How it felt and anything that hurt, once answered (server 0.610+). */
    val feedback: MovementFeedbackDto? = null,
    /** The sets to aim for when the planned movement has a set scheme (a
     *  program wrote it). Fills the hints in place of last time (server 0.611+). */
    val target: MovementTargetDto? = null,
    /** One suggestion card for this movement (server 0.612+). */
    val suggestion: SuggestionDto? = null,
    /** Heaviest weight in the two weeks before today, for the big-jump note. */
    val recentTop: Double? = null,
    /** The movement being done and its how-to, for ⓘ (server 0.613+). */
    val name: String = "",
    val about: String? = null,
    /** What the reps field counts when not reps: "yd" / "m" for a carry (server 0.640+). */
    val repsUnit: String? = null,
    /** A timed hold with a weight in hand (server 0.677.1+): the weight's unit. */
    val holdUnit: String? = null,
    /** Done a side at a time, a set per side (server 0.642+): its timer switches sides. */
    val sides: Boolean = false,
    /** Loaded on a bar (server 0.791+): "barbell" or "ez"; null otherwise. */
    val bar: String? = null,
    /** A weighted hold's newest weight on any earlier day (server 0.864+). */
    val holdWeight: Double? = null,
    /** Pyramid holds (server 0.888+): each rep's seconds and how the sides go;
     *  null when not a pyramid. */
    val pyramid: MovementPyramidDto? = null,
    /** The order its workout is done in (server 0.893+): "pairs", "circuit" or null. */
    val flow: String? = null,
    /** Sets on a clock (server 0.901+, Simple & Sinister): one set every
     *  `every` seconds, hands switching each set; null otherwise. */
    val interval: MovementIntervalDto? = null,
)

@Serializable
data class MovementIntervalDto(val every: Int = 30, val reps: Int = 1)

/** A pyramid movement (server 0.888+), the McGill Big 3 way. */
@Serializable
data class MovementPyramidDto(
    val hold: Int = 10,
    /** "each" (left and right every rep), "legs" (switch the bent knee halfway) or null. */
    val side: String? = null,
)

/** A suggestion: what, why, and the choices. Never applied on its own. */
@Serializable
data class SuggestionDto(
    val key: String = "",
    val title: String = "",
    val why: String = "",
    val actions: List<SuggestionActionDto> = emptyList(),
    /** "Use 190": the weight it suggests for the top set. */
    val weight: Double? = null,
)

@Serializable
data class SuggestionActionDto(
    val answer: String = "",
    val label: String = "",
)

/** POST workouts/suggestion: hides that card for the day; "light"/"ease" make
 *  the day lighter. Safe to replay. */
@Serializable
data class SuggestionAnswerRequest(
    val date: String,
    val key: String,
    val slot: String = "",
    val answer: String,
)

@Serializable
data class MovementTargetDto(
    /** "Strength waves · Week 2 of 4"; blank outside a program. */
    val title: String = "",
    /** "↑ 5 from cycle 1": a main lift raised for this cycle (server 0.748+). */
    val up: String? = null,
    /** "Work up to a top set", "3 × 8–12". */
    val scheme: String = "",
    val sets: List<TargetSetDto> = emptyList(),
)

@Serializable
data class TargetSetDto(
    /** Null: no training max yet, so last time's weight fills it. */
    val weight: Double? = null,
    val reps: Int = 0,
    val top: Boolean = false,
    /** A 5/3/1 set's share of the training max, shown under the set number (server 0.619+). */
    val pct: Double? = null,
    /** A 5/3/1 "+" set: as many good reps as you can (server 0.620+). */
    val plus: Boolean = false,
    /** A warm-up set before the main sets (server 0.621+). */
    val warmup: Boolean = false,
    /** A supplemental set after them, BBB or FSL (server 0.623+). */
    val supplemental: Boolean = false,
    /** A Max test single (server 0.928+): made, or marked missed. */
    val attempt: Boolean = false,
    /** A timed hold's target in seconds (server 0.637+); reps is 0 then. */
    val seconds: Int? = null,
)

/** A person's running program, as the day page and Workouts page show it. */
@Serializable
data class ProgramInfoDto(
    /** The program row, when two run at once (server 0.749+). */
    val id: String = "",
    val key: String = "",
    val name: String = "",
    val week: Int = 1,
    val weeks: Int = 1,
    /** "Week 2 of 4", "Week 4 of 4 · light". */
    val label: String = "",
    val intent: String? = null,
    val blockDone: Boolean = false,
    val maxes: List<TrainingMaxDto> = emptyList(),
    /** A 5 × 10 done with another lift (server 0.915+): its training max, and
     *  `of`, the main lift it follows. */
    val supplemental: List<SupplementalMaxDto> = emptyList(),
    /** The cycle, and what each main lift went up by when it began (server 0.748+). */
    val cycle: Int = 1,
    val lastRaises: Map<String, Double> = emptyMap(),
    /** With blockDone: each main lift's suggestion for the next cycle (server 0.748+). */
    val check: List<LiftCheckDto> = emptyList(),
    /** With blockDone, when the cycle felt easy: a harder program to try. */
    val harder: HarderProgramDto? = null,
    /** In `also` only: the program's setup, for Change movements (server 0.749+). */
    val setup: CurrentSetupDto? = null,
    /** 5/3/1's 7th week under way, not picked yet (server 0.783+). */
    val seventhAsk: Boolean = false,
    /** The Max test week program (server 0.869+): its results so far. */
    val maxTest: MaxTestDto? = null,
    /** This cycle's 7th week (server 0.875+): "ask", "deload", "test", or null. */
    val seventh: String? = null,
    /** The cycle's last week is under way (server 0.875+): plan what's next. */
    val lastWeek: Boolean = false,
    /** The cycle's last day (server 0.875+). */
    val endsOn: String? = null,
    /** 5/3/1 (server 0.912+): when its 7 weeks end, the 7th week's last day. */
    val spanEndsOn: String? = null,
    /** What's planned after this cycle (server 0.875+). */
    val next: ProgramNextDto? = null,
)

/** A 5 × 10 lift's training max (server 0.915+). */
@Serializable
data class SupplementalMaxDto(
    val poolExerciseId: String = "",
    val name: String = "",
    val weight: Double = 0.0,
    val of: String = "",
)

/** What's planned after a cycle (server 0.875+): kind "continue" or "switch". */
@Serializable
data class ProgramNextDto(
    val kind: String = "",
    val key: String = "",
    val name: String = "",
    /** Next cycle's changed companion lifts, with "continue" (server 0.879+). */
    val lifts: NextLiftsDto? = null,
)

/** Companion lifts changed for the next cycle (server 0.879+), by slot
 *  "<day index>:<role key>": the movement id ("lib:<key>" adds from the
 *  library), and its sets when changed. */
@Serializable
data class NextLiftsDto(
    val picks: Map<String, String> = emptyMap(),
    val schemes: Map<String, String> = emptyMap(),
)

/** POST workouts/programs/plan (server 0.875+): kind "continue" or "clear";
 *  `lifts` with "continue" (server 0.879+). */
@Serializable
data class PlanNextRequest(val programId: String? = null, val kind: String, val lifts: NextLiftsDto? = null)

@Serializable
data class MaxTestDto(
    val week: String = "",
    val inWeek: Boolean = false,
    val results: List<MaxTestResultDto> = emptyList(),
)

/** A main lift's best single in the max-test week, and the training max it makes. */
@Serializable
data class MaxTestResultDto(
    val poolExerciseId: String = "",
    val name: String = "",
    val tm: Double? = null,
    val best: Double? = null,
    val newTm: Double? = null,
)

/** POST workouts/programs/maxtest (server 0.869+): per lift, use the result or keep the training max. */
@Serializable
data class MaxTestAnswerRequest(val programId: String? = null, val use: Map<String, Boolean>)

/** POST workouts/programs/seventh (server 0.783+). */
@Serializable
data class SeventhWeekRequest(val programId: String? = null, val kind: String)

@Serializable
data class SeventhWeekDto(val kind: String = "")

@Serializable
data class LiftCheckDto(val poolExerciseId: String = "", val suggest: Double = 0.0, val reason: String = "")

@Serializable
data class HarderProgramDto(
    val key: String = "",
    val name: String = "",
    val blurb: String = "",
    val days: List<String> = emptyList(),
    val weeks: Int = 1,
)

@Serializable
data class TrainingMaxDto(
    val poolExerciseId: String = "",
    val name: String = "",
    val weight: Double = 0.0,
    /** The end-of-cycle raise it starts at: 10 lower body, 5 upper (server 0.620+). */
    val step: Double = 5.0,
    /** The Max test week (server 0.928+): the estimated max its singles work from. */
    val est: Double? = null,
)

/** GET workouts/programs. */
@Serializable
data class ProgramsDto(
    val choices: List<ProgramChoiceDto> = emptyList(),
    val active: ProgramInfoDto? = null,
    val invite: Boolean = false,
    /** What the plan has now, for the setup's Extras step (server 0.620+). */
    val current: CurrentExtrasDto = CurrentExtrasDto(),
    /** Warm-up routines to choose from (server 0.622+). */
    val warmups: List<WarmupRoutineDto> = emptyList(),
    /** The running program as its setup shows it, for "Next cycle, with
     *  changes" (server 0.626+). */
    val setup: CurrentSetupDto? = null,
    /** The person's own version of each program they changed, by key (server 0.666+). */
    val versions: Map<String, ProgramVersionDto> = emptyMap(),
    /** The garage's length for a shuttle carry; a parent may change it (server 0.734+). */
    val garageFeet: Int = 20,
    val canEditGarage: Boolean = false,
    /** The plan card: the week at a glance, last day, other days (server 0.747+). */
    val plan: PlanSummaryDto? = null,
    /** What each weekday holds now, Sunday first (server 0.748+). */
    val otherDays: List<String> = emptyList(),
    /** Each weekday without any program's entries (server 0.846+). */
    val partDays: List<String>? = null,
    /** Programs running beside the first, each with its setup (server 0.749+). */
    val also: List<ProgramInfoDto> = emptyList(),
    /** No new best in 2+ main groups for 4 weeks (server 0.752+), or null. */
    val plateau: PlateauDto? = null,
    /** Compact form (server 0.876.3+, asked with compact=1): each movement
     *  once, by id; slots list `optionIds`. [withOptions] puts them back. */
    val moves: Map<String, ProgramOptionDto> = emptyMap(),
) {
    /** Each slot's options filled in from [moves] (0.643.1); as is when not compact. */
    fun withOptions(): ProgramsDto = if (moves.isEmpty()) {
        this
    } else {
        copy(
            choices = choices.map { c ->
                c.copy(
                    days = c.days.map { d ->
                        d.copy(
                            roles = d.roles.map { r ->
                                if (r.optionIds.isEmpty()) r else r.copy(options = r.optionIds.mapNotNull { id -> moves[id]?.copy(id = id) })
                            },
                        )
                    },
                )
            },
            moves = emptyMap(),
        )
    }
}

/** The plateau card (server 0.752+). `program`: one to try with your own
 *  plan; null when a program that runs on is the plan (New plan instead). */
@Serializable
data class PlateauDto(
    val title: String = "",
    val why: String = "",
    val groups: List<PlateauGroupDto> = emptyList(),
    val program: PlateauProgramDto? = null,
)

@Serializable
data class PlateauGroupDto(val group: String = "", val movement: PlateauMoveDto = PlateauMoveDto())

@Serializable
data class PlateauMoveDto(
    val poolExerciseId: String = "",
    val name: String = "",
    val weight: Double = 0.0,
    val reps: Int = 0,
    val since: String = "",
)

@Serializable
data class PlateauProgramDto(
    val key: String = "",
    val name: String = "",
    val blurb: String = "",
    val days: List<String> = emptyList(),
    val weeks: Int = 0,
)

/** POST workouts/plateau (server 0.752+): light, swap or keep. */
@Serializable
data class PlateauAnswerRequest(val answer: String)

@Serializable
data class PlateauAnswerDto(val answer: String = "")

/** strip: Sunday first; ends: the plan's last day or null; others: the other
 *  days' workouts when a program runs ("Arms", "Core"). */
@Serializable
data class PlanSummaryDto(
    val strip: List<StripDayDto> = emptyList(),
    val ends: String? = null,
    val hasPlan: Boolean = false,
    val others: List<String> = emptyList(),
)

/** kind: lift, core, iso, conditioning, cardio, other, rest or none. */
@Serializable
data class StripDayDto(val day: Int = 0, val label: String = "", val kind: String = "none", val program: Boolean = false)

/** A person's own version of a program: its setup and extras when they ended it. */
@Serializable
data class ProgramVersionDto(
    val savedOn: String = "",
    val setup: CurrentSetupDto = CurrentSetupDto(),
    val extras: CurrentExtrasDto = CurrentExtrasDto(),
)

@Serializable
data class ForgetProgramVersionRequest(val key: String)

@Serializable
data class CurrentSetupDto(
    val key: String = "",
    val days: List<Int> = emptyList(),
    val picks: Map<String, String?> = emptyMap(),
    val removed: List<String> = emptyList(),
    val schemes: Map<String, String> = emptyMap(),
    val added: List<AddedLiftRequest> = emptyList(),
    val maxes: Map<String, Double> = emptyMap(),
    /** Finishers after the lifts, by weekday (server 0.754+). */
    val finishers: Map<String, String> = emptyMap(),
)

@Serializable
data class CurrentExtrasDto(
    val warmup: Boolean = false,
    /** The plan's warm-up routine, if any (server 0.622+). */
    val warmupRoutine: String? = null,
    /** Weekdays whose warm-up matches the day instead (server 0.909+). */
    val warmupMatchDays: List<Int> = emptyList(),
    val cardioDays: List<Int> = emptyList(),
    val conditioningDays: List<Int> = emptyList(),
    /** The Core day's weekday, for the block builder (server 0.732+). */
    val coreDay: Int? = null,
    /** Finishers after the lifts now, weekday → kind (server 0.866+). */
    val finishers: Map<String, String> = emptyMap(),
)

@Serializable
data class ProgramChoiceDto(
    val key: String = "",
    val name: String = "",
    val blurb: String = "",
    val weeks: Int = 1,
    val defaultDays: List<Int> = emptyList(),
    val days: List<ProgramDayDto> = emptyList(),
    /** The muscle groups it trains, for setup's Lift more step (server 0.909+). */
    val liftGroups: List<String> = emptyList(),
    /** Easy-cardio and conditioning weekdays it suggests (server 0.899+): a
     *  new program's setup starts from these, not the old plan's (0.669.0). */
    val cardioDays: List<Int> = emptyList(),
    val conditioningDays: List<Int> = emptyList(),
    /** Set up with the block builder, Odd squad (server 0.732+). */
    val builder: Boolean = false,
    /** The Max test week (server 0.869+): a test can be skipped for the week. */
    val maxTest: Boolean = false,
    /** USMC HITT (server 0.902+): no lifts to pick; each day is its session card. */
    val hitt: Boolean = false,
    /** USMC HITT's gear (server 0.902+), and what the household has. */
    val gear: List<HittGearDto> = emptyList(),
)

@Serializable
data class ProgramDayDto(
    val name: String = "",
    val row: Boolean = false,
    val roles: List<ProgramRoleDto> = emptyList(),
)

@Serializable
data class ProgramRoleDto(
    val key: String = "",
    val label: String = "",
    val muscleGroup: String = "",
    val main: Boolean = false,
    val optional: Boolean = false,
    val scheme: String = "",
    val defaultId: String? = null,
    val options: List<ProgramOptionDto> = emptyList(),
    /** The builder's block, "A" "B" or "C" (server 0.732+). */
    val block: String? = null,
    /** A finisher's sets by option id, when they differ (server 0.732+). */
    val schemes: Map<String, String> = emptyMap(),
    /** The compact form's choices, ids into ProgramsDto.moves (server 0.876.3+). */
    val optionIds: List<String> = emptyList(),
    /** BBB's main lifts (server 0.915+): what its 5 × 10 can be done with
     *  instead of the same lift, a variation. Empty: it can't move. */
    val suppOptions: List<ProgramOptionDto> = emptyList(),
)

@Serializable
data class ProgramOptionDto(
    val id: String = "",
    val name: String = "",
    /** The heaviest weight the person has logged on it (server 0.619+). */
    val best: Double? = null,
    /** Logs by time (a plank): the setup shows Time, not sets (server 0.621+). */
    val timed: Boolean = false,
    /** A library movement not in the household's pool yet ("lib:<key>"),
     *  added when the program starts (server 0.624+). */
    val add: Boolean = false,
    /** Its how-to, for the ⓘ (server 0.626+). */
    val about: String? = null,
)

@Serializable
data class StartProgramRequest(
    val key: String,
    val days: List<Int>,
    /** "<day index>:<slot>" to a pool movement id, or null to leave it out. */
    val picks: Map<String, String?>,
    val tops: Map<String, Double>,
    /** Server 0.620+: training maxes as set, a companion lift's own sets,
     *  lifts added to a day, and the extras. */
    val maxes: Map<String, Double>? = null,
    val schemes: Map<String, String>? = null,
    val added: List<AddedLiftRequest>? = null,
    val warmup: Boolean? = null,
    /** The warm-up's routine, "" for a plain check (server 0.622+). */
    val warmupRoutine: String? = null,
    /** Weekdays whose warm-up is "match" instead (server 0.909+). */
    val warmupMatchDays: List<Int>? = null,
    val cardioDays: List<Int>? = null,
    val conditioningDays: List<Int>? = null,
    /** The running program's next cycle with these changes (server 0.626+). */
    val next: Boolean? = null,
    /** The builder's Core day weekday (server 0.732+). */
    val coreDay: Int? = null,
    /** The days the program doesn't use, weekday → kind (server 0.748+). */
    val other: Map<String, String>? = null,
    /** Finishers after the lifts, program weekday → "none" or core/iso/carry with picks (server 0.754+). */
    val finishers: Map<String, String>? = null,
    /** Beside the running program (server 0.749+). */
    val add: Boolean? = null,
    /** Which running program this changes or replaces (server 0.749+). */
    val programId: String? = null,
    /** Starting weights from the Weights step, pool id → weight (server 0.866+). */
    val startWeights: Map<String, Double>? = null,
    /** Planned, not started (server 0.875+): it starts when programId's cycle ends. */
    val plan: Boolean? = null,
)

/** A new program's week 1, before Start (server 0.866+). */
@Serializable
data class ProgramPreviewRequest(
    val key: String,
    val days: List<Int>,
    val picks: Map<String, String?>,
    val schemes: Map<String, String>? = null,
    val added: List<AddedLiftRequest>? = null,
    val maxes: Map<String, Double>? = null,
    val startWeights: Map<String, Double>? = null,
)

@Serializable
data class ProgramPreviewDto(val days: List<StartDayDto> = emptyList())

@Serializable
data class StartDayDto(val day: Int = 0, val weekday: Int = 0, val name: String = "", val lifts: List<StartLiftDto> = emptyList())

@Serializable
data class StartLiftDto(
    val key: String = "",
    val poolExerciseId: String = "",
    val name: String = "",
    /** "tm" (a training max), "start" (a starting weight) or "own" (its own sets). */
    val kind: String = "own",
    val value: Double? = null,
    val unit: String = "lb",
    val sets: List<TargetSetDto> = emptyList(),
    val from: String? = null,
    val then: String = "",
    /** Kept as last time: nothing to send back. */
    val same: Boolean = false,
)

@Serializable
data class AddedLiftRequest(val day: Int, val poolExerciseId: String, val scheme: String? = null)

@Serializable
data class EndProgramRequest(
    val restore: Boolean,
    /** Which program, when two run (server 0.749+). */
    val programId: String? = null,
)

@Serializable
data class NextBlockRequest(
    val raise: Boolean,
    /** Each lift's raise, 0 holding it (server 0.620+). */
    val raises: Map<String, Double>? = null,
    /** Which program, when two run (server 0.749+). */
    val programId: String? = null,
)

@Serializable
data class TrainingMaxRequest(val poolExerciseId: String, val weight: Double)

@Serializable
data class InviteAnswerRequest(val answer: String)

@Serializable
data class RepRecordDto(
    val reps: Int = 0,
    val weight: Double = 0.0,
    val date: String = "",
)

@Serializable
data class MovementFeedbackDto(
    val effort: String? = null,
    val hurt: String? = null,
)

/** POST workouts/feedback: the whole answer each time; both null clears it. */
@Serializable
data class FeedbackRequest(
    val date: String,
    val slot: String,
    val effort: String? = null,
    val hurt: String? = null,
)

/** GET workouts/weekly: the last 12 weeks, oldest first. */
@Serializable
data class WeeklyTrainingDto(
    val weeks: List<TrainingWeekDto> = emptyList(),
    val inARow: Int = 0,
)

@Serializable
data class TrainingWeekDto(
    val start: String = "",
    val days: Int = 0,
    val sets: Int = 0,
    val minutes: Int = 0,
    val trained: Boolean = false,
    /** Days of each kind (server 0.671+); null from an older server. */
    val kinds: TrainingKindsDto? = null,
    /** Workout days the plan had that week (server 0.671+). */
    val planned: Int = 0,
    /** Planned parts plus sport events (server 0.745+): the chart's Planned
     *  line; null before they were saved or from an older server. */
    val plannedParts: Int? = null,
    /** Sunday to Saturday (server 0.671+). */
    val dayList: List<TrainingDayDto> = emptyList(),
)

@Serializable
data class TrainingKindsDto(
    val lift: Int = 0,
    /** Core and holds (server 0.744+). */
    val core: Int = 0,
    val iso: Int = 0,
    val cardio: Int = 0,
    val conditioning: Int = 0,
    val sport: Int = 0,
    val other: Int = 0,
)

/** One day of a week: its kinds (lift, cardio, conditioning, sport, other),
 *  a few words, and done / planned / missed / rest or null. */
@Serializable
data class TrainingDayDto(
    val date: String = "",
    val kinds: List<String> = emptyList(),
    val label: String = "",
    val status: String? = null,
    /** Done on a later day (server 0.930+): a red outline around the day. */
    val late: Boolean = false,
)

/** POST workouts/sets: every saved set of one planned movement, in order.
 *  Replaces what the movement had, so a queued copy is safe to replay. */
@Serializable
data class SaveSetsRequest(
    val date: String,
    val plannedWorkoutId: String,
    val slotId: String,
    val loggedId: String,
    val metric: String,
    val unit: String,
    val sets: List<MovementSetDto>,
    val completedOn: String? = null,
    /** Sets still to tick and Log not pressed (server 0.716). */
    val open: Boolean = false,
)

@Serializable
data class OverdueWorkoutDto(
    val date: String = "",
    val workouts: List<WorkoutBlockDto> = emptyList(),
    /** That day's Warm-up, Mobility and Stretching (server 0.921+). */
    val warmups: List<SimplePlanDto> = emptyList(),
    /** A late workout finished today (server 0.923+, `lateDone`): Lift more for that day. */
    val liftMore: LiftMoreDto? = null,
    /** That day's cardio (server 0.924+): done when any cardio covered it. */
    val cardio: List<SimplePlanDto> = emptyList(),
)

@Serializable
data class PlannedMovementDto(
    val poolExerciseId: String,
    val name: String,
    val metric: String,
    val unit: String,
    val value: Double? = null,
    /** Set when this slot was logged with a swapped-in movement for the day:
     *  what was actually done. Null means the planned movement itself. */
    val loggedAs: LoggedAsDto? = null,
    /** Record, best rep count and most recent set for this movement. Computed
     *  on the server so the phone and the web cannot disagree about someone's
     *  best lift. Null for anything not measured in weight, and for a movement
     *  with nothing logged yet. Appended at the END, and nullable, so an older
     *  server that omits it decodes rather than failing. */
    val stats: MovementStatsDto? = null,
    /** False for a movement the plan lists without asking for a number; it
     *  never holds up the day. Appended with a default, like everything here. */
    val tracked: Boolean = true,
    /** Reps logged with a WEIGHT value, so a reopened day refills the reps box. */
    val reps: Int? = null,
    /** Skipped for this day. Counts as done for this movement. */
    val skipped: Boolean = false,
    /** Sets logged for the day (every-set logging, server 0.608+). */
    val setCount: Int = 0,
    /** Sets logged but not finished (server 0.716): sets left, Log not pressed. */
    val open: Boolean = false,
    /** Planned on an earlier card the same day (server 0.736): that card's
     *  name. Off this card for the day; the server counts it as skipped. */
    val repeatOf: String? = null,
    /** The day's sets in a few words: "5 sets · top 185 × 1". */
    val summary: String = "",
    /** Last time's sets in a few words, for a movement not done yet. */
    val last: String = "",
)

/** The three-line history summary under a movement's entry fields. */
@Serializable
data class MovementStatsDto(
    val bestWeight: Double = 0.0,
    val bestWeightReps: Int? = null,
    val bestOn: String = "",
    val bestReps: Int? = null,
    val bestRepsWeight: Double? = null,
    val lastWeight: Double = 0.0,
    val lastReps: Int? = null,
    val lastOn: String = "",
)

@Serializable
data class LoggedAsDto(
    val poolExerciseId: String = "",
    val name: String = "",
)

@Serializable
data class WorkoutLogRequest(
    val date: String,
    val plannedWorkoutId: String,
    val entries: List<PlannedEntryDto>,
    val replace: Boolean = false,
    val detectConflict: Boolean = false,
    /** The day this was actually logged ON, when it differs from [date].
     *  [date] stays the day the workout COUNTS for — adherence is keyed on
     *  it — and this is only what gets displayed in the grid, the charts
     *  and Recent workouts. Null for a same-day log and for a deliberate
     *  back-date from the date picker, which is why the server cannot just
     *  infer it from a past [date].
     *
     *  Appended at the END, and every call site below uses NAMED arguments:
     *  this request was being built positionally, so inserting it mid-
     *  declaration would have silently shifted `replace` and `detectConflict`.
     *  Omitted by an older build, which the server treats as absent. */
    val completedOn: String? = null,
)

@Serializable
data class PlannedEntryDto(
    val poolExerciseId: String,
    val metric: String,
    val value: Double,
    val unit: String,
    /** The planned movement this stands in for, when swapped for the day. */
    val swappedFrom: String? = null,
    /** Reps for a WEIGHT entry. Optional — the weight is still the record. */
    val reps: Int? = null,
)

// --- Workout history + progress ---

@Serializable
data class WorkoutProgressDto(
    val series: List<ProgressSeriesDto> = emptyList(),
    val defaultId: String? = null,
    /** Muscle group to open the progress view on. */
    val defaultGroup: String? = null,
    val history: List<WorkoutHistoryDto> = emptyList(),
    /** Weekdays (0 = Sunday) the plan uses, with the muscle groups on each. */
    val planDays: List<PlanWeekdayDto> = emptyList(),
    /** The body map's heat view (server 0.635+). Null from older servers. */
    val heat: HeatMapDto? = null,
)

/** Hard sets a week per muscle group, for each range (v0.442). */
@Serializable
data class HeatMapDto(
    val unit: String = "",
    val ranges: List<HeatRangeDto> = emptyList(),
    /** Days a group was trained without weights (server 0.636+), for Workout days. */
    val days: List<HeatDayDto> = emptyList(),
    /** Each day's longest plank, oldest first (server 0.643+): core's benchmark. */
    val plank: List<PlankTestDto> = emptyList(),
    /** The training heat map (server 0.664+): warmth by consistency and progress. */
    val training: TrainingHeatDto? = null,
    /** Days made lighter or changed (server 0.670+): "Sick", "Hurt"…, for a lift's chart. */
    val marks: List<HeatMarkDto> = emptyList(),
    /** Core's movements by time or reps (server 0.671+), for Core's rows. */
    val coreMoves: List<CoreProgressMoveDto> = emptyList(),
    /** Core in one picture (server 0.673+): progress against each move's start. */
    val coreSummary: CoreSummaryDto? = null,
    /** Cardio and conditioning charts (server 0.674+). */
    val cardioCharts: CardioChartsDto? = null,
    val conditioningCharts: ConditioningChartsDto? = null,
    /** Sore spots (server 0.675+), until marked better. */
    val sore: List<SoreSpotDto> = emptyList(),
    /** Days rested on purpose (server 0.753+): the moon on Workout days. */
    val restDays: List<String> = emptyList(),
)

/** An area marked sore (server 0.675+): NECK, SHOULDER, ELBOW, WRIST,
 *  UPPER_BACK, LOWER_BACK, HIP, KNEE or ANKLE. */
@Serializable
data class SoreSpotDto(val area: String = "", val since: String = "", val from: String? = null)

@Serializable
data class SoreRequest(val area: String, val sore: Boolean)

/** A workout pause (server 0.678+): kind "household" (Admin) or "personal";
 *  reason SICK, HURT or OTHER for a personal one. */
@Serializable
data class WorkoutPauseDto(
    val kind: String = "",
    val id: String = "",
    val label: String = "",
    val reason: String? = null,
    val from: String = "",
    val to: String = "",
)

@Serializable
data class WorkoutPauseListDto(val pauses: List<WorkoutPauseDto> = emptyList())

/** Who's in a family WOD: how is ASSIGNED (a parent) or JOINED. */
@Serializable
data class FamilyWodMemberDto(val userId: String = "", val name: String = "", val how: String = "ASSIGNED")

/** A board row: Rx ranks above Scaled; version null when there's one version. */
@Serializable
data class FamilyBoardRowDto(
    val userId: String = "",
    val name: String = "",
    val result: String = "",
    val version: String? = null,
    val rank: Int = 0,
    val bestYet: Boolean = false,
)

/** A family WOD (server 0.679+). On the day, `plan` is its conditioning card
 *  (id "fwod_<id>") when the person is in it; `inPlan` when their own plan
 *  already has the workout. */
@Serializable
data class FamilyWodDto(
    val id: String = "",
    val date: String = "",
    val hiitWorkoutId: String = "",
    val name: String = "",
    val type: String = "",
    val typeLabel: String = "",
    val movements: List<String> = emptyList(),
    /** Each line's movement name, for its ⓘ (server 0.743). */
    val moveNames: List<String> = emptyList(),
    val members: List<FamilyWodMemberDto> = emptyList(),
    val who: String = "",
    val mine: String? = null,
    val board: List<FamilyBoardRowDto> = emptyList(),
    val waiting: String? = null,
    val logged: Int = 0,
    val plan: ConditioningPlanDto? = null,
    val inPlan: Boolean = false,
)

@Serializable
data class FamilyWodSuggestionDto(
    val id: String = "",
    val date: String = "",
    val hiitWorkoutId: String = "",
    val name: String = "",
    val byId: String = "",
    val by: String = "",
    val note: String? = null,
)

@Serializable
data class FamilyWodPersonDto(val userId: String = "", val name: String = "")

@Serializable
data class FamilyWodChoiceDto(
    val hiitWorkoutId: String = "",
    val name: String = "",
    val typeLabel: String = "",
    val minutes: Int? = null,
    val kind: String? = null,
    /** What it is, for its ⓘ (server 0.680+). */
    val movements: List<String> = emptyList(),
    /** Each line's movement name, for its ⓘ (server 0.743). */
    val moveNames: List<String> = emptyList(),
    val about: String? = null,
)

/** The Family WOD section: what's ahead, past boards, suggestions waiting. */
@Serializable
data class FamilyWodOverviewDto(
    val parent: Boolean = false,
    val next: FamilyWodDto? = null,
    val ahead: List<FamilyWodDto> = emptyList(),
    val past: List<FamilyWodDto> = emptyList(),
    val suggestions: List<FamilyWodSuggestionDto> = emptyList(),
    val people: List<FamilyWodPersonDto> = emptyList(),
    val choices: List<FamilyWodChoiceDto>? = null,
)

@Serializable
data class FamilyWodSuggestBody(val date: String, val hiitWorkoutId: String, val note: String? = null)

@Serializable
data class FamilyWodSetBody(val date: String, val hiitWorkoutId: String, val users: List<String>, val suggestionId: String? = null)

/** One of: join (+ on), suggest, withdraw; a parent's set, remove, decline. */
@Serializable
data class FamilyWodRequest(
    val join: String? = null,
    val on: Boolean? = null,
    val suggest: FamilyWodSuggestBody? = null,
    val withdraw: String? = null,
    val set: FamilyWodSetBody? = null,
    val remove: String? = null,
    val decline: String? = null,
)

/** Start a pause from today (reason, until), or end one (end = its id). */
@Serializable
data class WorkoutPauseRequest(val reason: String? = null, val until: String? = null, val end: String? = null, val from: String? = null)

@Serializable
data class SoreListDto(val sore: List<SoreSpotDto> = emptyList())

@Serializable
data class WorkoutBlocksDto(val done: Int = 0, val total: Int = 0)

@Serializable
data class WorkoutCardItemDto(val name: String = "", val done: Boolean = false, val detail: String? = null, val skipped: Boolean = false)

@Serializable
data class WorkoutCardDto(val items: List<WorkoutCardItemDto> = emptyList(), val kinds: List<String> = emptyList())

/** Cardio by activity (server 0.674+). */
@Serializable
data class CardioChartsDto(
    val activities: List<CardioActivityDto> = emptyList(),
    val weeks: List<WeekMinutesDto> = emptyList(),
    val thisWeek: CardioThisWeekDto = CardioThisWeekDto(),
    val last: CardioLastDto? = null,
)

/** parts: each kind's minutes that week, bottom first (server 0.745+). */
@Serializable
data class WeekMinutesDto(val start: String = "", val minutes: Int = 0, val parts: List<CardioPartDto> = emptyList())

/** color: "#rrggbb" (server 0.745+). */
@Serializable
data class CardioPartDto(val key: String = "", val minutes: Int = 0, val color: String = "")

@Serializable
data class CardioThisWeekDto(val minutes: Int = 0, val lines: List<CardioLineDto> = emptyList())

@Serializable
data class CardioLineDto(val key: String = "", val label: String = "", val detail: String = "", val color: String = "")

@Serializable
data class CardioLastDto(val date: String = "", val label: String = "")

/** measure: "m", "mi", "km" or "min". */
@Serializable
data class CardioActivityDto(
    val key: String = "",
    val label: String = "",
    /** "#rrggbb" (server 0.745+); empty from an older server. */
    val color: String = "",
    val measure: String = "min",
    val weeks: List<WeekValueDto> = emptyList(),
    val thisWeek: CardioActivityWeekDto = CardioActivityWeekDto(),
    val pace: CardioPaceDto? = null,
    val longest: CardioLongestDto? = null,
    val sessions30: Int = 0,
    /** Every session, the first one's day, the last one, weeks since the best (server 0.674.1+). */
    val count: Int = 0,
    val firstDate: String = "",
    val last: CardioRecentDto? = null,
    val sinceBestWeeks: Int? = null,
    val recent: List<CardioRecentDto> = emptyList(),
    /** Rows: best time at each set distance, most meters in each timed piece (server 0.856+). */
    val distanceBests: List<CardioDistanceBestDto> = emptyList(),
    val timeBests: List<CardioTimeBestDto> = emptyList(),
)

@Serializable
data class WeekValueDto(val start: String = "", val value: Double = 0.0)

@Serializable
data class CardioActivityWeekDto(val value: Double = 0.0, val count: Int = 0, val minutes: Int = 0)

/** per: "500 m", "mi" or "km"; change in seconds, negative is faster. */
@Serializable
data class CardioPaceDto(
    val per: String = "",
    val points: List<CardioPacePointDto> = emptyList(),
    val best: CardioPaceBestDto? = null,
    val change: Int? = null,
)

@Serializable
data class CardioPacePointDto(
    val date: String = "",
    val sec: Double = 0.0,
    val effort: String? = null,
    /** Under the best's floor (1,000 m / 1 mi): drawn hollow (server 0.856+). */
    val short: Boolean = false,
)

/** A set-distance row's best time (server 0.856+). */
@Serializable
data class CardioDistanceBestDto(val meters: Int = 0, val sec: Int = 0, val date: String = "")

/** A timed row's most meters (server 0.856+). */
@Serializable
data class CardioTimeBestDto(val minutes: Int = 0, val meters: Int = 0, val date: String = "")

@Serializable
data class CardioPaceBestDto(val date: String = "", val sec: Double = 0.0)

@Serializable
data class CardioLongestDto(val date: String = "", val minutes: Int = 0)

@Serializable
data class CardioRecentDto(val date: String = "", val text: String = "")

/** Conditioning by workout (server 0.674+). */
@Serializable
data class ConditioningChartsDto(
    val weeks: List<WeekCountDto> = emptyList(),
    val month: CondTotalsDto = CondTotalsDto(),
    val newBests30: Int = 0,
    val repeats: List<CondRepeatDto> = emptyList(),
    val once: List<CondOnceDto> = emptyList(),
    val thisWeek: CondTotalsDto = CondTotalsDto(),
    /** The last five sessions (server 0.674.1+). */
    val recent: List<CondRecentDto> = emptyList(),
)

@Serializable
data class CondRecentDto(val date: String = "", val name: String = "", val text: String = "")

@Serializable
data class WeekCountDto(val start: String = "", val count: Int = 0)

@Serializable
data class CondTotalsDto(val count: Int = 0, val minutes: Int = 0)

@Serializable
data class CondRepeatDto(
    val key: String = "",
    val name: String = "",
    val kind: String = "",
    val timed: Boolean = false,
    val results: List<CondResultDto> = emptyList(),
    val last: String = "",
    val newBest: Boolean = false,
    val best: String = "",
)

@Serializable
data class CondResultDto(val date: String = "", val text: String = "", val value: Double = 0.0, val best: Boolean = false)

@Serializable
data class CondOnceDto(val name: String = "", val date: String = "", val text: String = "")

/** Core's progress (server 0.673+): percent against each move's first session. */
@Serializable
data class CoreSummaryDto(
    val change: Int? = null,
    val since: String? = null,
    val series: List<CorePctDto> = emptyList(),
    val tests: List<CorePctDto> = emptyList(),
    val plankBest: CorePlankDto? = null,
    val daysThisWeek: Int = 0,
    val daysThisMonth: Int = 0,
    val newBests30: Int = 0,
    val recent: Int = 0,
    val improving: Int = 0,
    val groups: List<CoreGroupDto> = emptyList(),
    val idle: List<String> = emptyList(),
    /** The last five core days with the moves done (server 0.674.1+). */
    val recentDays: List<CoreRecentDayDto> = emptyList(),
)

@Serializable
data class CoreRecentDayDto(val date: String = "", val moves: List<String> = emptyList())

@Serializable
data class CorePctDto(val date: String = "", val value: Int = 0)

@Serializable
data class CorePlankDto(val seconds: Int = 0, val pft: Int? = null)

@Serializable
data class CoreGroupDto(
    val key: String = "",
    val label: String = "",
    val change: Int? = null,
    val moves: List<CoreGroupMoveDto> = emptyList(),
)

/** tag: "up", "flat", "down" or "new". */
@Serializable
data class CoreGroupMoveDto(val movement: String = "", val change: Int? = null, val tag: String = "new")

@Serializable
data class HeatMarkDto(val date: String = "", val label: String = "")

/** A core movement by time or reps (server 0.671+). */
@Serializable
data class CoreProgressMoveDto(
    val movement: String = "",
    val name: String = "",
    /** "time" (seconds) or "reps". */
    val kind: String = "reps",
    val points: List<CorePointDto> = emptyList(),
    val best: CorePointDto? = null,
)

@Serializable
data class CorePointDto(val date: String = "", val value: Double = 0.0, val weight: Double? = null)

/** A lift's next planned top set (server 0.670+). */
@Serializable
data class LiftNextDto(val date: String = "", val weight: Double = 0.0, val reps: Int = 0)

@Serializable
data class LiftNextResponse(val next: LiftNextDto? = null)

/** A muscle group's (or endurance's) warmth, −3 cold to 5 hot, and why. */
@Serializable
data class TrainGroupDto(
    val group: String = "",
    val level: Int = 0,
    val line: String = "",
    /** This week (server 0.673+): "16 sets this week" and a row per movement or kind. */
    val week: TrainWeekDto? = null,
    /** "+31% since you started" (server 0.689+). */
    val since: String? = null,
)

@Serializable
data class TrainWeekDto(val headline: String = "", val rows: List<TrainWeekRowDto> = emptyList())

@Serializable
data class TrainWeekRowDto(val name: String = "", val detail: String = "", val amount: String = "")

@Serializable
data class TrainingHeatDto(
    val groups: List<TrainGroupDto> = emptyList(),
    val endurance: TrainGroupDto? = null,
    val paused: Boolean = false,
)

@Serializable
data class PlankTestDto(
    val date: String,
    val seconds: Int,
    val pft: Int? = null,
)

@Serializable
data class HeatDayDto(
    val date: String,
    val groups: List<String> = emptyList(),
)

@Serializable
data class HeatRangeDto(
    val key: String,
    val label: String = "",
    val groups: List<HeatGroupDto> = emptyList(),
)

@Serializable
data class HeatGroupDto(
    val group: String,
    val perWeek: Double = 0.0,
    val heavyPerWeek: Double = 0.0,
    /** 0 none, 1 under 4 a week, 2 4–9, 3 10 or more. */
    val level: Int = 0,
    val bests: List<HeatBestDto> = emptyList(),
)

/** Best weight at `reps` (kind "weight"), most reps ("reps") or longest hold
 *  in seconds ("time"), then and now. `pft`: a plank's PFT points. */
@Serializable
data class HeatBestDto(
    val name: String,
    val kind: String = "weight",
    val reps: Int? = null,
    val from: Double = 0.0,
    val to: Double = 0.0,
    val pft: Int? = null,
)

/** Weekdays the plan uses, for the attendance grid. Named for weekdays, not
 *  "PlanDay" \u2014 PlanDayDto already exists below and means the plan editor's
 *  day of workouts. */
@Serializable
data class PlanWeekdayDto(
    val day: Int = 0,
    val groups: List<String> = emptyList(),
)

@Serializable
data class ProgressSeriesDto(
    val poolExerciseId: String,
    val name: String,
    /** The muscle group this movement is planned under, for stacking one
     *  progress block per group instead of hiding them behind a picker. */
    val muscleGroup: String? = null,
    /** True when a plan marks this movement tracked. False for history-only
     *  movements, which is all a rotation or plan-less person has. */
    val tracked: Boolean = false,
    val unit: String,
    val points: List<GraphPointDto> = emptyList(),
    /** Heaviest set ever logged for this movement, with the reps it was done
     *  for. The record is the weight; the reps are context. */
    val best: BestSetDto? = null,
    /** Best weight actually lifted at each rep count. Real sets only — no
     *  estimated maxes, and a rep count with no logged set simply isn't here. */
    val repMaxes: List<RepMaxDto> = emptyList(),
    /** The one body-map region that selects this movement. Null for a movement
     *  with no group, or a full-body lift — nothing on the body reaches those,
     *  so they keep their own block below the map. Appended at the END: the
     *  app has broken once already by inserting a field mid-declaration while
     *  a call site used positional arguments. */
    val navRegion: String? = null,
    /** The group this movement lights strongly — the one it trains. */
    val shadePrimary: String? = null,
    /** The groups it lights faintly — the ones it also uses. */
    val shadeSecondary: List<String> = emptyList(),
    /** Which figure it shows on: "front", "back" or "both". */
    val view: String = "both",
    /** The line for one rep range at a time ("4–6 reps"), so sets are
     *  compared with sets like them. Server 0.610+; only ranges with points. */
    val bands: List<RepBandDto> = emptyList(),
    /** Sandbags and clubs: the chart follows reps, density or time (server 0.732+). */
    val fixed: Boolean = false,
    /** A main lift in the running program (server 0.732+). */
    val program: SeriesProgramDto? = null,
)

/** The running program for a lift's chart: its week and training max (server 0.732+). */
@Serializable
data class SeriesProgramDto(
    val name: String = "",
    val label: String = "",
    val tm: Double? = null,
    val since: String = "",
)

@Serializable
data class RepBandDto(
    val key: String = "",
    val label: String = "",
    val points: List<GraphPointDto> = emptyList(),
)

@Serializable
data class BestSetDto(
    val date: String = "",
    val value: Double = 0.0,
    val reps: Int? = null,
)

@Serializable
data class RepMaxDto(
    val reps: Int = 0,
    val value: Double = 0.0,
    val date: String = "",
)

@Serializable
data class GraphPointDto(
    val date: String,
    val value: Double,
    /** Reps for that day's top set, when they were logged. */
    val reps: Int? = null,
    /** LIGHT or TEST: a program's light or test day, drawn hollow (server 0.611+). */
    val intent: String? = null,
    /** The day's estimated max from every set, volume, total reps, seconds
     *  and reps a minute (server 0.732+). */
    val est: Double? = null,
    val volume: Double? = null,
    val total: Int? = null,
    val seconds: Int? = null,
    val density: Double? = null,
)


// --- This week + browse ---


// --- Weekly plan (Edit plan) ---


// --- Add-workout picker (plan options) ---


// --- Rotation ---

@Serializable
data class RotationSlotDto(
    val id: String,
    val position: Int = 0,
    val name: String = "",
    val label: String = "",
    val isRest: Boolean = false,
)

@Serializable
data class RotationPreviewDto(
    val date: String,
    val label: String = "",
    val rest: Boolean = false,
)

@Serializable
data class RotationDto(
    val active: Boolean = false,
    val anchorISO: String? = null,
    val restMask: Int = 0,
    val slots: List<RotationSlotDto> = emptyList(),
    val preview: List<RotationPreviewDto> = emptyList(),
)

@Serializable
data class RestDaysRequest(val mask: Int)

@Serializable
data class AnchorRequest(val date: String)

@Serializable
data class AddSlotRequest(
    val name: String,
    val category: String? = null,
    val muscleGroup: String? = null,
    val isRest: Boolean = false,
)

@Serializable
data class SlotIdRequest(val slotId: String)

@Serializable
data class MoveSlotRequest(val slotId: String, val dir: Int)

@Serializable
data class PlanMetricDto(val key: String, val label: String)

@Serializable
data class PlanCategoryDto(
    val key: String,
    val label: String,
    val kind: String,
    val metrics: List<PlanMetricDto> = emptyList(),
    val defaultMetric: String = "",
    /** Warm-up or Cardio: nothing to pick (server 0.615+). */
    val simple: Boolean = false,
)

@Serializable
data class MuscleGroupDto(val key: String, val label: String)

@Serializable
data class PlanExerciseDto(
    val id: String,
    val name: String,
    val category: String,
    val muscleGroup: String? = null,
    /** How the movement is logged (a plank is timed); null = the category's
     *  default. Server 0.609+. */
    val metric: String? = null,
    /** How-to for ⓘ (server 0.613+). */
    val about: String? = null,
)

@Serializable
data class HiitOptionDto(val id: String, val name: String, val personal: Boolean = false)

@Serializable
data class PlanOptionsDto(
    val categories: List<PlanCategoryDto> = emptyList(),
    val muscleGroups: List<MuscleGroupDto> = emptyList(),
    val exercises: List<PlanExerciseDto> = emptyList(),
    val hiitWorkouts: List<HiitOptionDto> = emptyList(),
    /** Set structures a weights movement can take (server 0.615+). */
    val schemes: List<SchemeChoiceDto> = emptyList(),
    /** Core workouts for a Core day's rotation (server 0.637+). */
    val coreWorkouts: List<CoreWorkoutDto> = emptyList(),
    /** Arms days' workouts (server 0.651+). */
    val armsWorkouts: List<CoreWorkoutDto> = emptyList(),
    /** Isometric days' workouts (server 0.661+). */
    val isoWorkouts: List<CoreWorkoutDto> = emptyList(),
)

@Serializable
data class AddPoolExercise(
    val poolExerciseId: String,
    val tracked: Boolean = true,
    val metric: String? = null,
    /** "same:3x5", "range:3x8-12", "wave"; "" = any sets (server 0.615+). */
    val scheme: String = "",
)

@Serializable
data class AddPoolRequest(
    val day: Int,
    val category: String,
    val muscleGroup: String? = null,
    /** The plan's name; the category's label when absent. */
    val name: String? = null,
    val exercises: List<AddPoolExercise> = emptyList(),
    /** A Warm-up's routine (server 0.638+): "lib:<key>" or one's own id; null a plain check. */
    val warmup: String? = null,
)

@Serializable
data class AddHiitRequest(val day: Int, val hiitWorkoutId: String)

@Serializable
data class PlanWorkoutDto(
    val id: String,
    val name: String,
    val isRest: Boolean = false,
    val detail: String = "",
    /** Its section on the day (WARMUP, CARDIO, STRENGTH…) and category (server 0.615+). */
    val kind: String = "",
    val category: String? = null,
    /** A Warm-up's routine id ("lib:<key>" or one's own); null: a plain check (server 0.622+). */
    val warmup: String? = null,
    /** A Core day's rotation (server 0.637+); null for anything else. */
    val core: CoreDayDto? = null,
    val exercises: List<PlanMovementDto> = emptyList(),
)

/** A Core day's rotation: core workout ids in order, the monthly plank test,
 *  and which one is planned now. */
@Serializable
data class CoreDayDto(
    val rotation: List<String> = emptyList(),
    val test: Boolean = true,
    val at: Int = 0,
    /** "arms" for an Arms day (server 0.651+), else "core". */
    val kind: String = "core",
)

/** A core workout (server 0.637+): the library's ("lib:<key>") or one's own. */
@Serializable
data class CoreWorkoutDto(
    val id: String,
    val name: String = "",
    val minutes: Int = 0,
    val gear: String = "",
    val mine: Boolean = false,
    val moves: List<CoreMoveDto> = emptyList(),
)

/** `kind`: REPS, TIME (min/max in seconds) or WEIGHT. `label`: "3 × 8–12", "3 × 0:30–0:45". */
@Serializable
data class CoreMoveDto(
    val name: String = "",
    val poolExerciseId: String? = null,
    val kind: String = "REPS",
    val sets: Int = 3,
    val min: Int = 10,
    val max: Int = 15,
    val label: String = "",
)

@Serializable
data class CoreWorkoutsDto(val workouts: List<CoreWorkoutDto> = emptyList())

/** Goalie splits (server 0.843): a role per weekday (Sunday first) with the
 *  reason for Kairos's proposal and what else is on the day. General
 *  stretching (server 0.844) uses the same shape with "on" / "off". */
@Serializable
data class SplitsSetupDto(
    val days: List<SplitsDayDto> = emptyList(),
    val active: Boolean = false,
    val lookedAt: String = "",
    /** Cardio (server 0.847): the program it follows, null for any cardio. */
    val cardioPlan: String? = null,
)

@Serializable
data class SplitsDayDto(
    val dow: Int = 0,
    val role: String = "off",
    val why: String = "",
    val holds: String = "",
)

@Serializable
data class SaveSplitsRequest(val roles: List<String>)

/** A part's days (server 0.845) and, for cardio (0.847), its program. */
@Serializable
data class SavePartRequest(val roles: List<String>, val plan: String? = null)

/** Your plan's parts (server 0.845): what the plan is made of, and what
 *  "+ Add a part" offers. */
@Serializable
data class PlanPartsDto(
    val parts: List<PlanPartDto> = emptyList(),
    val addable: List<AddablePartDto> = emptyList(),
)

@Serializable
data class PlanPartDto(
    val key: String = "",
    val label: String = "",
    val days: List<Int> = emptyList(),
    val line: String = "",
    val editable: Boolean = false,
)

/** Build my plan (server 0.846): hockey on the calendar to start from. */
@Serializable
data class BuildSetupDto(
    val sports: List<Int> = emptyList(),
    val sportLine: String? = null,
    /** The plan as it is (server 0.851), for rebuilding from it. */
    val current: BuildCurrentDto? = null,
)

@Serializable
data class BuildCurrentDto(
    val program: BuildProgramDto? = null,
    val days: List<Int> = emptyList(),
    val counts: Map<String, Int> = emptyMap(),
    val goalie: Boolean = false,
)

@Serializable
data class PlanBuildRequest(
    val goals: List<String>,
    val goalie: Boolean,
    val days: List<Int>,
    val minutes: Int,
    val sports: List<Int>,
    val counts: Map<String, Int> = emptyMap(),
    val program: String? = null,
    /** Rebuilding (server 0.851): the running program's days, and clear first. */
    val programDays: List<Int>? = null,
    val rebuild: Boolean = false,
)

@Serializable
data class BuildPlanDto(
    val program: BuildProgramDto? = null,
    val programChoices: List<BuildChoiceDto> = emptyList(),
    val parts: List<BuildPartDto> = emptyList(),
    val leftOut: List<BuildLeftOutDto> = emptyList(),
    val week: List<BuildDayDto> = emptyList(),
    val restDays: List<Int> = emptyList(),
)

@Serializable
data class BuildProgramDto(val key: String = "", val name: String = "", val days: List<Int> = emptyList(), val why: String = "")

@Serializable
data class BuildChoiceDto(val key: String = "", val name: String = "", val days: Int = 0)

@Serializable
data class BuildPartDto(val kind: String = "", val label: String = "", val count: Int = 0, val why: String = "", val roles: List<String> = emptyList())

@Serializable
data class BuildLeftOutDto(val kind: String = "", val label: String = "", val why: String = "")

@Serializable
data class BuildDayDto(
    val dow: Int = 0,
    val rest: Boolean = false,
    val items: List<BuildItemDto> = emptyList(),
    val why: String = "",
    val minutes: Int = 0,
)

@Serializable
data class BuildItemDto(val kind: String = "", val label: String = "", val minutes: Int = 0)

@Serializable
data class AddablePartDto(
    val key: String = "",
    val label: String = "",
    val line: String = "",
)

@Serializable
data class SetCoreDayRequest(
    val plannedWorkoutId: String? = null,
    val day: Int? = null,
    val rotation: List<String>,
    val test: Boolean,
    /** "arms" makes an Arms day (server 0.651+). */
    val kind: String = "core",
)

@Serializable
data class CoreMoveIn(
    val poolExerciseId: String,
    val kind: String,
    val sets: Int,
    val min: Int,
    val max: Int,
)

@Serializable
data class SaveCoreWorkoutRequest(
    val id: String? = null,
    val name: String,
    val moves: List<CoreMoveIn>,
    /** "arms" for an Arms workout (server 0.651+). */
    val kind: String = "core",
)

/** A movement in the plan, with its set structure (server 0.615+). */
@Serializable
data class PlanMovementDto(
    val poolExerciseId: String = "",
    val name: String = "",
    val tracked: Boolean = true,
    /** "" any sets, "same:3x5", "wave"… */
    val scheme: String = "",
    /** A weights movement logged by weight: it can take a set structure. */
    val weights: Boolean = false,
    /** Its how-to, for the ⓘ (server 0.626+). */
    val about: String? = null,
)

@Serializable
data class PlanDayDto(
    val day: Int,
    val workouts: List<PlanWorkoutDto> = emptyList(),
)

@Serializable
data class PlanResponse(
    val days: List<PlanDayDto> = emptyList(),
    val weeklyStart: String = "",
    val weeklyActive: Boolean = true,
    /** The plan's last day (server 0.686+), or "". */
    val weeklyEnd: String = "",
)

/** Set (or clear, "") the weekly plan's last day (server 0.686+). */
@Serializable
data class PlanEndRequest(val end: String)

@Serializable
data class WeeklyActiveRequest(val active: Boolean)

@Serializable
data class PlanRestRequest(val day: Int)

@Serializable
data class PlanCopyRequest(val from: Int, val to: Int)

@Serializable
data class WeeklyActivityDto(
    val label: String,
    val count: Int = 0,
    val detail: String = "",
)

@Serializable
data class WeekResponse(val items: List<WeeklyActivityDto> = emptyList())

@Serializable
data class BrowseWorkoutDto(
    val id: String,
    val name: String,
    val type: String = "",
    val typeLabel: String = "",
    val personal: Boolean = false,
    val heroWod: Boolean = false,
    val detail: String = "",
)

@Serializable
data class BrowseResponse(val items: List<BrowseWorkoutDto> = emptyList())

// --- Personal workout builder + mutations ---

@Serializable
data class WorkoutTypeOptionDto(val key: String, val label: String)

@Serializable
data class BuilderMovementDto(
    val id: String,
    val name: String,
    /** Its muscle group (server 0.907.1+), for the grouped list. */
    val muscleGroup: String? = null,
)

@Serializable
data class SharePersonDto(val id: String, val name: String)

@Serializable
data class MyWorkoutMovementDto(
    val poolExerciseId: String,
    val reps: Int? = null,
    val distance: Double? = null,
    val weight: Double? = null,
)

@Serializable
data class MyWorkoutDto(
    val id: String,
    val name: String,
    val type: String = "",
    val capSec: Int? = null,
    val notes: String? = null,
    val movements: List<MyWorkoutMovementDto> = emptyList(),
)

@Serializable
data class WorkoutBuilderDto(
    val types: List<WorkoutTypeOptionDto> = emptyList(),
    val movements: List<BuilderMovementDto> = emptyList(),
    val people: List<SharePersonDto> = emptyList(),
    val myWorkouts: List<MyWorkoutDto> = emptyList(),
    val myExercises: List<BuilderMovementDto> = emptyList(),
)

@Serializable
data class PersonalMovementReq(
    val poolExerciseId: String,
    val reps: Int? = null,
    val distance: Double? = null,
    val weight: Double? = null,
)

@Serializable
data class CreatePersonalWorkoutRequest(
    val name: String,
    val type: String,
    val capSec: Int? = null,
    val notes: String? = null,
    val movements: List<PersonalMovementReq> = emptyList(),
)

@Serializable
data class UpdatePersonalWorkoutRequest(
    val workoutId: String,
    val name: String,
    val type: String,
    val capSec: Int? = null,
    val notes: String? = null,
    val movements: List<PersonalMovementReq> = emptyList(),
)

@Serializable
data class ShareWorkoutRequest(val workoutId: String, val targetUserId: String)

@Serializable
data class WorkoutIdRequest(val workoutId: String)

@Serializable
data class AddMovementRequest(val category: String, val name: String)

@Serializable
data class RenameMovementRequest(val movementId: String, val name: String)

@Serializable
data class MovementIdRequest(val movementId: String)

@Serializable
data class AddMovementResponse(val status: String = "", val id: String? = null)

@Serializable
data class OkStatusDto(val status: String = "", val id: String? = null)

@Serializable
data class DeleteAckDto(
    val id: String = "",
    val deleted: Boolean = false,
)


// --- Log a different workout (custom) ---

@Serializable
data class WorkoutPoolDto(
    val categories: List<LogCategoryDto> = emptyList(),
    val exercises: List<PoolExerciseDto> = emptyList(),
    val hiitWorkouts: List<HiitLogOptionDto> = emptyList(),
    val muscleGroups: List<MuscleGroupDto> = emptyList(),
)

@Serializable
data class HiitLogOptionDto(
    val id: String,
    val name: String,
    val hero: Boolean = false,
    val resultMetric: String = "REPS",
    val resultLabel: String = "Result",
    val resultUnit: String = "",
)

@Serializable
data class LogCategoryDto(
    val key: String,
    val label: String,
    val isPool: Boolean = false,
    val load: Boolean = false,
    val metrics: List<MetricOptionDto> = emptyList(),
)

@Serializable
data class MetricOptionDto(
    val key: String,
    val label: String,
    val unit: String = "",
)

@Serializable
data class PoolExerciseDto(
    val id: String,
    val name: String,
    val category: String,
    val muscleGroup: String? = null,
    /** How-to for ⓘ (server 0.613+). */
    val about: String? = null,
)

@Serializable
data class CustomLogRequest(
    val date: String,
    val category: String? = null,
    val poolExerciseId: String? = null,
    val hiitWorkoutId: String? = null,
    val metric: String,
    val value: Double,
    val unit: String = "",
    val load: Double? = null,
    val notes: String? = null,
    val replace: Boolean = false,
    val detectConflict: Boolean = false,
    /** Reps for a WEIGHT log; the weight is still the record. Appended last
     *  with a default, so every existing construction is unchanged. */
    val reps: Int? = null,
)

@Serializable
data class WorkoutHistoryDto(
    val id: String,
    /** Every session that day: an entry is the whole day (server 0.627+). */
    val ids: List<String> = emptyList(),
    val date: String,
    val label: String,
    val result: String = "",
    val isRest: Boolean = false,
    /** Opens the elevation profile (server 0.823+): a tracked outing or trip day. */
    val elevId: String? = null,
)

/** GET workouts/elevation (server 0.823+). profile: [miles, feet]. */
@Serializable
data class ElevationDto(
    val source: String = "baro",
    val gainFt: Int = 0,
    val lossFt: Int = 0,
    val highFt: Int = 0,
    val lowFt: Int = 0,
    val steepestPct: Int = 0,
    val steepestAtMi: Double = 0.0,
    val climbFtPerHr: Int = 0,
    val distanceMi: Double = 0.0,
    val profile: List<List<Double>> = emptyList(),
)

@Serializable
data class ElevationResponse(val elevation: ElevationDto? = null)


/** Error envelope: { "error": { code, message, fields? } }. */
@Serializable
data class ApiErrorEnvelope(
    val error: ApiErrorBody,
)

@Serializable
data class ApiErrorBody(
    val code: String,
    val message: String,
    val fields: Map<String, String>? = null,
)

// --- Bible reading (GET /reading + reading writes) ---

@Serializable
data class ReadingGroupDto(
    val label: String = "",
    val chapters: Int = 0,
    val read: Int = 0,
    val percent: Int = 0,
)

@Serializable
data class ReadingStatsDto(
    val totalChapters: Int = 0,
    val readChapters: Int = 0,
    val wholeBible: Boolean = false,
    val ot: ReadingGroupDto = ReadingGroupDto(),
    val nt: ReadingGroupDto = ReadingGroupDto(),
    val groups: List<ReadingGroupDto> = emptyList(),
)

@Serializable
data class ReadingCardDto(
    val iso: String = "",
    val passage: String = "",
    val label: String = "",
)

@Serializable
data class ReadingFamilyDto(
    val havePlan: Boolean = false,
    val cards: List<ReadingCardDto> = emptyList(),
    val todayIndex: Int = 0,
    val remaining: Int = 0,
    val lastDayISO: String? = null,
    val stats: ReadingStatsDto = ReadingStatsDto(),
    /** The current family plan ends when its readings are done (server 0.724):
     *  added readings always push it back. */
    val endsWhenDone: Boolean = false,
)

@Serializable
data class PersonalPlanDayDto(
    val iso: String = "",
    val label: String = "",
    val passage: String = "",
    val read: Boolean = false,
)

@Serializable
data class PersonalPlanDto(
    val id: String = "",
    val name: String = "",
    /** "DONE": ends when its readings are done (server 0.724). */
    val endKind: String = "DATE",
    val remaining: Int = 0,
    val days: List<PersonalPlanDayDto> = emptyList(),
)

@Serializable
data class ReadingPersonalDto(
    val color: String = "#0f5c63",
    val stats: ReadingStatsDto = ReadingStatsDto(),
    val plan: PersonalPlanDto? = null,
    val readKeys: List<String> = emptyList(),
    val havePlan: Boolean = false,
    val cards: List<ReadingCardDto> = emptyList(),
    val todayIndex: Int = 0,
    val remaining: Int = 0,
    val lastDayISO: String? = null,
)

@Serializable
data class ReadingDto(
    val today: String = "",
    val family: ReadingFamilyDto = ReadingFamilyDto(),
    val personal: ReadingPersonalDto? = null,
)

@Serializable
data class PersonalPlanRequest(
    val name: String,
    val bookNames: List<String>,
    val startISO: String,
    val chaptersPerDay: Int,
    val endISO: String? = null,
)

@Serializable
data class PlanPreviewDto(
    val dayCount: Int = 0,
    val totalChapters: Int = 0,
    val startISO: String? = null,
    val endISO: String? = null,
    val days: List<PlanPreviewDayDto> = emptyList(),
)

@Serializable
data class PlanPreviewDayDto(
    val iso: String = "",
    val passage: String = "",
)

// ---- Reading eras, adding readings, import / export (v0.521) ----

@Serializable
data class TrackerLevelDto(
    val key: String = "",
    val label: String = "",
    val kind: String = "",
    val testament: String? = null,
    val chapters: Int = 0,
    val times: Int = 0,
    val ahead: Int = 0,
    val progress: Int = 0,
    val sinceISO: String? = null,
)

@Serializable
data class MilestoneDto(
    val atISO: String? = null,
    val kind: String = "",
    val label: String = "",
    val detail: String = "",
    val days: Int? = null,
)

@Serializable
data class BestDto(val label: String = "", val days: Int = 0)

@Serializable
data class ManualRunDto(
    val open: Boolean = false,
    val startedISO: String? = null,
    val untimed: Boolean = false,
    val chapters: Int = 0,
)

@Serializable
data class TrackerDto(
    val bible: TrackerLevelDto = TrackerLevelDto(),
    val ot: TrackerLevelDto = TrackerLevelDto(),
    val nt: TrackerLevelDto = TrackerLevelDto(),
    val sections: List<TrackerLevelDto> = emptyList(),
    val books: List<TrackerLevelDto> = emptyList(),
    val milestones: List<MilestoneDto> = emptyList(),
    val bests: List<BestDto> = emptyList(),
    val plansCompleted: Int = 0,
    /** Lifetime (0.886.0): every chapter read and whole books read. */
    val totals: TrackerTotalsDto = TrackerTotalsDto(),
    val manual: ManualRunDto = ManualRunDto(),
)

@Serializable
data class TrackerTotalsDto(val chapters: Int = 0, val books: Int = 0)

/** The plan library (0.887.0): ready-made plans to pick and start. */
@Serializable
data class LibraryDto(val plans: List<LibraryPlanDto> = emptyList(), val canFamily: Boolean = false)

/** `fit`: "both" (extend or stay), "weekly" or "monthly" (stay only). */
@Serializable
data class LibraryPlanDto(
    val key: String,
    val name: String,
    val blurb: String = "",
    val kind: String = "bible",
    val fit: String = "both",
    val length: String = "",
    val perDay: Double = 0.0,
)

@Serializable
data class LibraryStartRequest(
    val key: String,
    val scope: String,
    val startISO: String,
    val weekdays: List<Int>,
    val fit: String,
    val preview: Boolean = false,
)

@Serializable
data class LibraryFitDto(val endISO: String = "", val perDay: Double = 0.0)

@Serializable
data class LibraryPreviewDto(
    val asWritten: LibraryFitDto = LibraryFitDto(),
    val extend: LibraryFitDto = LibraryFitDto(),
    val stay: LibraryFitDto = LibraryFitDto(),
)

@Serializable
data class LibraryStartedDto(val endISO: String? = null)

/** "Log a reading" (0.886.0): a passage read outside any plan. */
@Serializable
data class LogReadingRequest(val passage: String, val date: String, val clientId: String)

@Serializable
data class TrackerActionRequest(val scope: String, val action: String)

@Serializable
data class AddReadingsRequest(
    val scope: String,
    val readings: List<String>,
    val startISO: String,
    val mode: String,
    val ownDays: Int = 0,
    val preview: Boolean = false,
    /** 0.590: what to read, at [pace]; then [readings] is ignored. */
    val passages: List<String>? = null,
    val pace: ReadingPaceDto? = null,
    val byVerses: Boolean? = null,
)

/** A reading pace (0.590): "weekly" with chapters per weekday ("0" = Sunday;
 *  absent = none), or "finish" by [endISO] on [weekdays]. */
@Serializable
data class ReadingPaceDto(
    val kind: String,
    val perWeekday: Map<String, Int>? = null,
    val endISO: String? = null,
    val weekdays: List<Int>? = null,
)

/** One day's added reading and its verses (0.590). */
@Serializable
data class AddedReadingDto(
    val iso: String = "",
    val passage: String = "",
    val verses: Int = 0,
)

@Serializable
data class EditedDayDto(
    val iso: String = "",
    val passage: String = "",
    val tag: String = "",
    val fromISO: String? = null,
)

@Serializable
data class AddReadingsDto(
    val planName: String = "",
    val oldEndISO: String? = null,
    val endISO: String? = null,
    val rows: List<EditedDayDto> = emptyList(),
    val added: List<AddedReadingDto> = emptyList(),
    val planWeekdays: List<Int> = emptyList(),
    val chapters: Int = 0,
    val verses: Int = 0,
)

@Serializable
data class ImportPlanRequest(
    val scope: String,
    val text: String,
    val startISO: String? = null,
    val weekdays: List<Int>? = null,
    val preview: Boolean = false,
)

@Serializable
data class ImportPlanDto(
    val name: String? = null,
    val dated: Boolean = false,
    val count: Int = 0,
    val firstISO: String? = null,
    val lastISO: String? = null,
    val days: List<PlanPreviewDayDto> = emptyList(),
    val skipped: List<String> = emptyList(),
    val saved: Boolean = false,
)

@Serializable
data class ExportPlanDto(
    val name: String = "",
    val fileName: String = "",
    val text: String = "",
)

@Serializable
data class MarkReadingRequest(
    val passage: String,
    val read: Boolean,
    /** The day's date (server 0.724), so the day itself is marked. */
    val iso: String? = null,
)

@Serializable
data class SaveBookRequest(
    val bookName: String,
    val chapters: List<Int>,
)

@Serializable
data class SaveBooksRequest(
    val bookNames: List<String>,
    val read: Boolean,
)

// --- Chores overview (GET /chores, read-only) ---

@Serializable
data class ChorePauseDto(
    val name: String = "",
    val startISO: String = "",
    val endISO: String = "",
)

@Serializable
data class ChoreStatsDto(
    val due: Int = 0,
    val done: Int = 0,
    val open: Int = 0,
    val missed: Int = 0,
)

@Serializable
data class RotationDayDto(
    val dayOfWeek: Int = 0,
    val label: String = "",
    val chore: String = "",
    val complete: Boolean = false,
    val pastDue: Boolean = false,
)

@Serializable
data class ChorePersonDto(
    val person: PersonDto? = null,
    val stats: ChoreStatsDto = ChoreStatsDto(),
    val rotation: List<RotationDayDto> = emptyList(),
)

@Serializable
data class AlwaysOpenChoreDto(
    val id: String = "",
    val title: String = "",
    val today: Int = 0,
    val week: Int = 0,
)

@Serializable
data class PoolParticipantDto(
    val name: String = "",
    val color: String = "#64748b",
    val count: Int = 0,
    val lastDoneISO: String? = null,
)

@Serializable
data class PoolChoreDto(
    val id: String = "",
    val title: String = "",
    val intervalDays: Int = 0,
    val isPaused: Boolean = false,
    val nextDueISO: String? = null,
    val outstanding: Boolean = false,
    val claimedByName: String? = null,
    val alwaysOpen: Boolean = false,
    val cooldownMinutes: Int = 0,
    val effort: Int = 0,
    val effortLocked: Boolean = false,
    val icon: String? = null,
    val people: List<PoolParticipantDto> = emptyList(),
)

@Serializable
data class PoolTallyDto(
    val name: String = "",
    val color: String = "#64748b",
    val count: Int = 0,
)

@Serializable
data class AlwaysOpenWeeklyDto(
    val id: String = "",
    val title: String = "",
    val icon: String? = null,
    val people: List<PoolTallyDto> = emptyList(),
)

@Serializable
data class PoolBlockDto(
    val chores: List<PoolChoreDto> = emptyList(),
    val alwaysOpenWeekly: List<AlwaysOpenWeeklyDto> = emptyList(),
)

@Serializable
data class ChoresDto(
    val today: String = "",
    val scope: String = "self",
    val pause: ChorePauseDto? = null,
    val people: List<ChorePersonDto> = emptyList(),
    val alwaysOpen: List<AlwaysOpenChoreDto> = emptyList(),
    val pool: PoolBlockDto = PoolBlockDto(),
)

@Serializable
data class ClaimChoreRequest(
    val taskId: String,
)

@Serializable
data class ReleaseChoreRequest(
    val taskId: String,
)

@Serializable
data class AlwaysOpenRequest(
    val choreId: String,
)

@Serializable
data class AddToTodayRequest(
    val taskId: String,
)

// --- Calendar (GET /calendar, read-only Phase 1) ---

@Serializable
data class AttendeeDto(val name: String = "", val state: String = "")

/** Who's playing a sport calendar's game (server 0.920+). */
@Serializable
data class PlayDto(val userId: String = "", val name: String = "", val playing: Boolean = false)

/** Playing / Not playing on one game (server 0.920+). */
@Serializable
data class SportPlayingRequest(val eventId: String, val dateISO: String, val playing: Boolean, val userId: String? = null)

@Serializable
data class CalEventDto(
    val id: String = "",
    val eventId: String = "",
    val title: String = "",
    val location: String? = null,
    val dayISO: String = "",
    val allDay: Boolean = false,
    val startMin: Int = 0,
    val endMin: Int = 0,
    val startDayISO: String = "",
    val startMinExact: Int = 0,
    val endDayISO: String = "",
    val endMinExact: Int = 0,
    val timeLabel: String = "",
    val color: String = "#64748b",
    val memberColors: List<String> = emptyList(),
    val isFamily: Boolean = false,
    val shade: Boolean = false,
    val kind: String = "",
    val bgKey: String? = null,
    val ownerName: String = "",
    val whoLabel: String = "",
    val notes: String? = null,
    val didNotAttend: Boolean = false,
    val attendees: List<AttendeeDto> = emptyList(),
    /** A sport calendar's game (server 0.920+): each of its people and whether they're playing. */
    val play: List<PlayDto> = emptyList(),
    val ownerId: String? = null,
    val eventTypeId: String? = null,
    /** This viewer's reminders (server 0.774+: their own if set, else the event's). */
    val reminders: List<Int> = emptyList(),
    /** The event's own (suggested) reminders, for editing; null from older servers. */
    val eventReminders: List<Int>? = null,
    /** True when the viewer set their own reminders on this event. */
    val myReminders: Boolean = false,
    val reminderUserIds: List<String> = emptyList(),
    val memberIds: List<String> = emptyList(),
    val calendarName: String? = null,
    val recurring: Boolean = false,
    val recurLabel: String? = null,
    val external: Boolean = false,
    val schoolType: String? = null,
    val schoolClassName: String? = null,
    /** Work or backpacking (server 0.788+): drawn behind the day. */
    val background: Boolean = false,
    /** A work feed's own title when `title` is the feed's name (server 0.788+). */
    val feedTitle: String? = null,
    /** A family reward's event: gold trophy (server 0.852+). */
    val reward: Boolean = false,
    /** Covers the whole household: show "Everyone" (server 0.852+). */
    val everyone: Boolean = false,
)

@Serializable
data class CalOptionPersonDto(
    val id: String = "",
    val name: String = "",
    val color: String = "#64748b",
)

@Serializable
data class CalOptionSubDto(
    val id: String = "",
    val name: String = "",
    val ownerName: String? = null,
    val color: String = "#64748b",
)

@Serializable
data class CalEventTypeDto(
    val id: String = "",
    val name: String = "",
    val color: String = "#64748b",
    val defaultMinutes: Int? = null,
    val defaultReminder: Int? = null,
    /** The Backpacking type (server 0.787+), for Start a… → Backpacking trip. */
    val backpacking: Boolean = false,
)

@Serializable
data class CalOptionsDto(
    val people: List<CalOptionPersonDto> = emptyList(),
    val subscriptions: List<CalOptionSubDto> = emptyList(),
    val shownPeople: List<String> = emptyList(),
    val shownSubs: List<String> = emptyList(),
    val showFamily: Boolean = false,
    val showSchoolWork: Boolean = false,
    val canManageFamily: Boolean = false,
    val eventTypes: List<CalEventTypeDto> = emptyList(),
    val colorPrefs: ColorPrefsDto = ColorPrefsDto(),
    val meColor: String = "#2563eb",
    val holidaySystemColor: String = "#0f5c63",
    val familySystemColor: String = "#0f5c63",
    val nowSystemColor: String = "#dc2626",
)

@Serializable
data class ColorPrefsDto(
    val personalizeColors: Boolean = false,
    val othersMode: String = "own",
    val othersColor: String? = null,
    val holidayColor: String? = null,
    val familyColor: String? = null,
    val nowColor: String? = null,
    val kindColors: Map<String, String> = emptyMap(),
    val eventTypeColors: Map<String, String> = emptyMap(),
    val subColors: Map<String, String> = emptyMap(),
)

@Serializable
data class CalendarDto(
    val today: String = "",
    val view: String = "agenda",
    val date: String = "",
    val heading: String = "",
    val timezone: String = "UTC",
    val rangeDays: List<String> = emptyList(),
    val prevDate: String = "",
    val nextDate: String = "",
    val events: List<CalEventDto> = emptyList(),
    val nowColor: String = "#ef4444",
    val monthDays: List<String> = emptyList(),
    val monthDots: Map<String, List<String>> = emptyMap(),
    val options: CalOptionsDto = CalOptionsDto(),
)

@Serializable
data class SubscribedRemindersRequest(
    val eventId: String,
    val reminders: List<Int>,
    /** Go back to the event's own reminders (server 0.774+). */
    val reset: Boolean = false,
)

@Serializable
data class CalendarPrefsRequest(
    val shownPeople: List<String>? = null,
    val shownSubs: List<String>? = null,
    val showFamily: Boolean? = null,
    val showSchoolWork: Boolean? = null,
    val view: String? = null,
    val personalizeColors: Boolean? = null,
    val othersMode: String? = null,
    val othersColor: String? = null,
    val holidayColor: String? = null,
    val familyColor: String? = null,
    val nowColor: String? = null,
    val kindColors: Map<String, String>? = null,
    val eventTypeColors: Map<String, String>? = null,
    val subColors: Map<String, String>? = null,
)

@Serializable
data class CreateEventRequest(
    val title: String,
    val allDay: Boolean,
    val date: String,
    val start: String? = null,
    val end: String? = null,
    val endDate: String? = null,
    val location: String? = null,
    val timezone: String? = null,
    val repeat: String? = null,
    val isFamily: Boolean? = null,
    val kind: String? = null,
    val eventTypeId: String? = null,
    val participants: List<String>? = null,
    val reminders: List<Int>? = null,
    val reminderUserIds: List<String>? = null,
    val clientId: String? = null,
    /** A short free-text note. The server keeps it only on the kinds that take
     *  one (Event, Medical / Dental) and drops it on every other kind. */
    val notes: String? = null,
    /** Whose event this is, when a parent is filing it under someone else from
     *  the calendar picker. Null means the person on this device. */
    val ownerId: String? = null,
)

@Serializable
data class DeleteEventRequest(
    val eventId: String,
    val scope: String? = null,
    val occurrenceISO: String? = null,
    val isFamily: Boolean? = null,
    val kind: String? = null,
    val eventTypeId: String? = null,
    val participants: List<String>? = null,
)

@Serializable
data class UpdateEventRequest(
    val eventId: String,
    val title: String,
    val allDay: Boolean,
    val date: String,
    val start: String? = null,
    val end: String? = null,
    val endDate: String? = null,
    val location: String? = null,
    val timezone: String? = null,
    val scope: String? = null,
    val occurrenceISO: String? = null,
    val isFamily: Boolean? = null,
    val kind: String? = null,
    val eventTypeId: String? = null,
    val participants: List<String>? = null,
    val reminders: List<Int>? = null,
    val reminderUserIds: List<String>? = null,
    /** A short free-text note; see CreateEventRequest. */
    val notes: String? = null,
    /** Whose event this is after the edit; see CreateEventRequest. */
    val ownerId: String? = null,
)

// ---- Money (GET /money, POST /money/entry, reward approvals) ----

@Serializable
data class MoneyDto(
    val today: String = "",
    val participants: List<MoneyParticipantDto> = emptyList(),
    val selectedId: String? = null,
    val rows: List<MoneyRowDto> = emptyList(),
    val roster: List<PersonDto> = emptyList(),
    val frequentPayments: List<String> = emptyList(),
    val isAdmin: Boolean = false,
    val canApproveRewards: Boolean = false,
    val rewardMonths: List<MoneyRewardMonthDto> = emptyList(),
    val pendingApprovals: List<MoneyPendingDto> = emptyList(),
)

@Serializable
data class MoneyPendingDto(
    val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val date: String = "",
    val direction: String = "DEPOSIT",
    val category: String? = null,
    val detail: String? = null,
    val amountCents: Long = 0,
    val status: String = "PENDING",
    val kind: String = "MANUAL",
)

@Serializable
data class MoneyParticipantDto(
    val person: PersonDto? = null,
    val balanceCents: Long = 0,
)

@Serializable
data class MoneyRowDto(
    val id: String = "",
    val date: String = "",
    val direction: String = "DEPOSIT",
    val category: String? = null,
    val detail: String? = null,
    val amountCents: Long = 0,
    val status: String = "PENDING",
    val kind: String = "MANUAL",
)

@Serializable
data class MoneyRewardMonthDto(
    val periodKey: String = "",
    val label: String = "",
    val bonusAvailable: Boolean = false,
    val bonusCents: Long = 0,
    val completers: List<MoneyRewardCompleterDto> = emptyList(),
)

@Serializable
data class MoneyRewardCompleterDto(
    val userId: String = "",
    val name: String = "",
    val baseCents: Long = 0,
    val needsBase: Boolean = false,
)

@Serializable
data class AddMoneyRequest(
    val userId: String,
    val direction: String,
    val amountCents: Long,
    val category: String? = null,
    val detail: String? = null,
    val date: String? = null,
    val clientId: String? = null,
)

@Serializable
data class RewardApproveMonthRequest(
    val periodKey: String,
)

@Serializable
data class RewardApproveBaseRequest(
    val userId: String,
    val periodKey: String,
)

@Serializable
data class MoneyIdRequest(
    val id: String,
)

@Serializable
data class UpdateMoneyRequest(
    val id: String,
    val direction: String,
    val amountCents: Long,
    val category: String? = null,
    val detail: String? = null,
    val date: String? = null,
)

@Serializable
data class StartingFundsRequest(
    val userId: String,
    val amountCents: Long,
    val date: String? = null,
)

// ---- Reading (leisure book-tracker; self-only) ----

@Serializable
data class BooksDto(
    val books: List<BookDto> = emptyList(),
)

@Serializable
data class BookDto(
    val id: String = "",
    val title: String = "",
    val author: String? = null,
    val unit: String = "PAGES",
    val length: Int = 0,
    val pages: Int? = null,
    val chapters: Int? = null,
    val position: Int = 0,
    val read: Int = 0,
    val finished: Boolean = false,
    val shelved: Boolean = false,
    val goals: List<ReadingGoalDto> = emptyList(),
    val pace: BookPaceDto? = null,
)

@Serializable
data class ReadingReminderDto(val leadDays: Int = 0)

@Serializable
data class SetReadingReminderRequest(val leadDays: Int)

@Serializable
data class ReadingGoalItemDto(
    val bookId: String = "",
    val bookTitle: String = "",
    val unit: String = "PAGES",
    val length: Int = 0,
    val position: Int = 0,
    val goalId: String = "",
    val target: Int = 0,
    val dueDate: String = "",
    val upcoming: Boolean = false,
)

@Serializable
data class ReadingGoalsResponse(
    val items: List<ReadingGoalItemDto> = emptyList(),
)

@Serializable
data class ReadingGoalDto(
    val id: String = "",
    val target: Int = 0,
    val dueDate: String = "", // ISO date to reach it by
    val completed: Boolean = false,
)

/** A goal as sent on add/edit: no id creates it, an existing id updates it. */
@Serializable
data class GoalInputDto(
    val id: String? = null,
    val target: Int = 0,
    val dueDate: String = "",
)

@Serializable
data class AddBookRequest(
    val title: String,
    val author: String? = null,
    val pages: Int? = null,
    val chapters: Int? = null,
    val goals: List<GoalInputDto> = emptyList(),
    val clientId: String? = null,
)

@Serializable
data class LogBookRequest(
    val id: String,
    val page: Int,
)

@Serializable
data class UpdateBookRequest(
    val id: String,
    val title: String? = null,
    val author: String? = null,
    val pages: Int? = null,
    val chapters: Int? = null,
    val position: Int? = null,
    val goals: List<GoalInputDto>? = null,
)

@Serializable
data class BookFinishRequest(
    val id: String,
    val finished: Boolean,
)

@Serializable
data class BookShelfRequest(
    val id: String,
    val shelved: Boolean,
)

@Serializable
data class BookIdRequest(
    val id: String,
)

// ---- Groceries (shared family shopping list) ----

@Serializable
data class GroceryStoreDto(
    val id: String = "",
    val name: String = "",
    val icon: String = "",
)

@Serializable
data class GroceryPersonDto(
    val id: String = "",
    val name: String = "",
    val color: String? = null,
    val avatarPath: String? = null,
    val avatarPosition: String? = null,
)

@Serializable
data class GroceryLineDto(
    val id: String = "",
    val name: String = "",
    val icon: String = "",
    val storeId: String = "",
    val note: String? = null,
    /** 1-99, or null for no quantity — the line then reads as a plain name. */
    val quantity: Int? = null,
    val purchased: Boolean = false,
    val assignee: GroceryPersonDto? = null,
)

@Serializable
data class GroceryTripDto(
    val id: String = "",
    val storeId: String = "",
    val shopper: GroceryPersonDto = GroceryPersonDto(),
    val items: List<GroceryLineDto> = emptyList(),
    val total: Int = 0,
    val got: Int = 0,
)

@Serializable
data class GroceryCatalogDto(
    val id: String = "",
    val name: String = "",
    val icon: String = "",
    val defaultStoreId: String? = null,
)

@Serializable
data class GroceriesDto(
    val stores: List<GroceryStoreDto> = emptyList(),
    val saved: List<GroceryLineDto> = emptyList(),
    val trips: List<GroceryTripDto> = emptyList(),
    val catalog: List<GroceryCatalogDto> = emptyList(),
    val roster: List<GroceryPersonDto> = emptyList(),
)

@Serializable
data class AddGroceryRequest(
    val name: String,
    val storeId: String,
    val note: String? = null,
    val clientId: String? = null,
)

@Serializable
data class AddCatalogRequest(
    val catalogId: String,
    val storeId: String? = null,
    val clientId: String? = null,
)

@Serializable
data class GroceryIdRequest(
    val id: String,
)

@Serializable
data class GroceryPurchasedRequest(
    val id: String,
    val purchased: Boolean,
)

@Serializable
data class StartTripRequest(
    val storeId: String,
    val shopperId: String? = null,
)

@Serializable
data class StartTripDto(
    val ok: Boolean = false,
    val reason: String? = null,
)

@Serializable
data class CompleteTripRequest(
    val tripId: String,
)

@Serializable
data class MoveGroceryRequest(
    val id: String,
    val storeId: String,
)

@Serializable
data class GroceryQuantityRequest(
    val id: String,
    /** null clears the quantity. */
    val quantity: Int? = null,
)

@Serializable
data class CharacterDto(
    val seasonName: String = "",
    val familyGoal: FamilyGoalDto = FamilyGoalDto(),
    val className: String = "",
    val level: CharLevelDto = CharLevelDto(),
    val season: CharSeasonDto = CharSeasonDto(),
    val stats: List<CharStatDto> = emptyList(),
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val milestones: List<Int> = emptyList(),
    val perfectWeeks: Int = 0,
    val bestWeekPct: Double? = null,
    val masteries: List<CharMasteryDto> = emptyList(),
    val companion: CharCompanionDto = CharCompanionDto(),
    /** This month's days of work against the family-goal target (web 0.603+).
     *  Null from an older server, which falls back to the season tier. */
    val month: CharMonthDto? = null,
)

@Serializable
data class CharMonthDto(val credit: Double = 0.0, val target: Int = 0)

@Serializable
data class CharLevelDto(val level: Int = 1, val pct: Double = 0.0, val toNext: Int = 0)

@Serializable
data class CharSeasonDto(val tier: Int = 0, val maxTier: Int = 10, val pct: Double = 0.0, val complete: Boolean = false)

@Serializable
data class CharStatDto(val label: String = "", val level: Int = 0, val pct: Double = 0.0)

@Serializable
data class CharMasteryDto(val chore: String = "", val title: String = "", val count: Int = 0)

@Serializable
data class CharCompanionDto(
    val active: Boolean = false,
    val speciesName: String? = null,
    val stageName: String? = null,
    val shiny: Boolean = false,
    val incubationPct: Int = 0,
    val eggReady: Boolean = false,
    val luck: Double = 0.0,
    val image: String = "",
    val color: String = "#94a3b8",
    val xpCells: List<String> = emptyList(),
    /** growing | adult | deepening | shiny \u2014 what [incubationPct] is measuring.
     *  Appended at the END and defaulted, so an older server that omits it
     *  decodes and the card falls back to the flags. */
    val phase: String = "",
    /** Cell counts to break [xpCells] after, so one row of squares shows where
     *  each stage ends. Empty from an older server, which just draws no breaks. */
    val cellGaps: List<Int> = emptyList(),
    /** Squares from this index on are today's growth, drawn lighter (web 0.603+).
     *  Defaults past the end, so an older server draws everything solid. */
    val pendingFrom: Int = Int.MAX_VALUE,
    /** "7.4 / 12" while growing or deepening; null otherwise (web 0.603+). */
    val growthLabel: String? = null,
)

@Serializable
data class FamilyGoalDto(
    val text: String = "",
    val kids: String? = null,
    /** Family rewards done, for the gold count on Summary (server 0.852+). */
    val rewardsDone: Int = 0,
)

@Serializable
data class HatchRequest(val mode: String = "new")

@Serializable
data class HatchResultDto(val hatched: String? = null)

@Serializable
data class CollectionDto(val eras: List<EraDto> = emptyList())

@Serializable
data class EraDto(
    val key: String = "",
    val label: String = "",
    val total: Int = 0,
    val unlocked: Int = 0,
    val species: List<CollectSpeciesDto> = emptyList(),
)

/** Bring an owned companion out of the gallery and make it the active one. */
@Serializable
data class ActivateCompanionRequest(val species: String = "")

@Serializable
data class ActivateResultDto(val activated: String? = null)

@Serializable
data class CollectSpeciesDto(
    val id: String = "",
    val rarity: String = "common",
    val owned: Boolean = false,
    val name: String? = null,
    val image: String? = null,
    /** Deepened at some point — permanent, and shown wherever the creature is. */
    val shiny: Boolean = false,
    /** How far it has been raised: 0 hatchling, 1 juvenile, 2 adult. */
    val stage: Int? = null,
    /** The one currently with you. Appended at the END and defaulted, so an
     *  older server simply never marks one and the action stays available. */
    val isActive: Boolean = false,
    /** Art for each stage reached so far (index = stage), for choosing a
     *  profile picture. Unreached stages are absent. Empty from an older server. */
    val stageImages: List<String> = emptyList(),
)

@Serializable
data class CoopDto(
    val seasonLabel: String = "",
    val floor: Int = 0,
    val target: Int = 0,
    val familyPct: Double = 0.0,
    val childrenMeeting: Int = 0,
    val childrenTotal: Int = 0,
    val gateMet: Boolean = false,
    val meId: String = "",
    val isAdmin: Boolean = false,
    val children: List<CoopChildDto> = emptyList(),
    val proposals: List<CoopProposalDto> = emptyList(),
    /** A goal picked in an EARLIER month that was never checked off. It stays
     *  live until a parent marks it done, so a goal the family chose doesn't
     *  vanish because a month ended.
     *
     *  Appended at the END and nullable: an older server simply omits it and
     *  this decodes as null rather than failing. Its gate is its OWN month's,
     *  not [gateMet] — September's goal is judged on September. */
    /** While no goal is chosen: "vote" (I haven't voted this month), "pick" (a
     *  parent/admin — choosing is their job), or null (nothing to nudge). The
     *  server's coopHomeNudge decides, the same rule as the web banner. */
    val homeNudge: String? = null,
    // ---- v0.605 (server 0.830): the goal's lifecycle. Appended at the end. ----
    /** The day voting closes this month ("Dec 20") and whether it's still open. */
    val closeLabel: String = "",
    val votingOpen: Boolean = false,
    /** What the home card shows, one state at a time: tie, planned, earned,
     *  missed, voting, working, done. Null: nothing to show. */
    val card: CoopCardDto? = null,
    /** This month's winner once voting closed. */
    val winner: CoopGoalDto? = null,
    /** A month whose top was a tie, waiting on a parent. */
    val tie: CoopTieDto? = null,
    /** Earned and not done yet, oldest first. */
    val todo: List<CoopGoalDto> = emptyList(),
    /** Past months, newest first. */
    val history: List<CoopHistoryDto> = emptyList(),
)

@Serializable
data class CoopCardDto(
    val state: String = "",
    val goal: CoopGoalDto? = null,
)

/** A reward with where it stands: plannedDate/plannedTime are the household's
 *  local day ("2026-12-13") and time ("18:00", null for a whole day). */
@Serializable
data class CoopGoalDto(
    val id: String = "",
    val title: String = "",
    val detail: String? = null,
    val seasonLabel: String = "",
    val status: String = "",
    val votes: Int = 0,
    val gateMet: Boolean = false,
    val childrenMeeting: Int = 0,
    val plannedLabel: String? = null,
    val plannedDate: String? = null,
    val plannedTime: String? = null,
    val onCalendar: Boolean = false,
    val doneLabel: String? = null,
)

@Serializable
data class CoopTieDto(
    val seasonLabel: String = "",
    val candidates: List<CoopGoalDto> = emptyList(),
)

@Serializable
data class CoopRunnerUpDto(val title: String = "", val votes: Int = 0)

/** One past month: DONE, EARNED, MISSED, TIE or NONE. */
@Serializable
data class CoopHistoryDto(
    val seasonLabel: String = "",
    val outcome: String = "",
    val winner: CoopGoalDto? = null,
    val runnerUp: CoopRunnerUpDto? = null,
)

@Serializable
data class PlanCoopRequest(
    val proposalId: String,
    val date: String,
    val time: String?,
    val addToCalendar: Boolean,
)

@Serializable
data class CoopChildDto(
    val name: String = "",
    val color: String? = null,
    val tier: Int = 0,
    val cleanDays: Int = 0,
    val meets: Boolean = false,
    /** Days of work this month, one decimal (web 0.603+); null from older servers. */
    val credit: Double? = null,
)

@Serializable
data class CoopProposalDto(
    val id: String = "",
    val title: String = "",
    val detail: String? = null,
    val proposedByName: String = "",
    val status: String = "PROPOSED",
    val votes: Int = 0,
    val iVoted: Boolean = false,
    /** Who voted (server 0.720): parents only, empty otherwise. */
    val voterNames: List<String> = emptyList(),
)

@Serializable
data class ProposeCoopRequest(val title: String, val detail: String)

@Serializable
data class CoopProposalIdRequest(val proposalId: String)

@Serializable
data class SchoolDto(
    val meId: String = "",
    val today: String = "",
    val seasonHint: String = "",
    val terms: List<SchoolTermDto> = emptyList(),
    val selectedTermId: String? = null,
    val subjects: List<String> = emptyList(),
    val types: List<SchoolTypeDto> = emptyList(),
    val canActFor: List<SchoolActorDto> = emptyList(),
    val classOptionsByUser: Map<String, List<ClassOptionDto>> = emptyMap(),
    val people: List<SchoolPersonDto> = emptyList(),
    val progress: List<SchoolProgressDto> = emptyList(),
)

@Serializable
data class SchoolTermDto(val id: String = "", val name: String = "")

@Serializable
data class SchoolTypeDto(val key: String = "", val label: String = "")

@Serializable
data class SchoolActorDto(val id: String = "", val name: String = "")

@Serializable
data class ClassOptionDto(val id: String = "", val name: String = "", val color: String? = null)

@Serializable
data class SchoolPersonDto(
    val id: String = "",
    val name: String = "",
    val color: String? = null,
    val pending: Int = 0,
    val overdue: Int = 0,
    val classes: List<SchoolClassDto> = emptyList(),
    val items: List<SchoolItemDto> = emptyList(),
    val card: SchoolCardDto? = null,
    val needsAttendance: Boolean = false,
)

@Serializable
data class SchoolCardDto(
    val targetISO: String? = null,
    val progress: List<SchoolCardProgressDto> = emptyList(),
    val getAhead: List<SchoolAheadDto> = emptyList(),
)

@Serializable
data class SchoolCardProgressDto(
    val className: String = "",
    val subject: String? = null,
    val color: String? = null,
    val finishISO: String? = null,
    val remaining: Int = 0,
    val onTrack: Boolean = true,
    val pace: String? = null, // "ahead" | "behind" | null
    val catchUpRate: Int? = null,
    val catchUpDays: Int? = null,
    // Server 0.703: a paused class has no schedule (pace/finish null); show
    // done of total instead. Defaults keep older servers working.
    val paused: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
)

@Serializable
data class SchoolAheadDto(
    val subject: String = "",
    val items: List<SchoolAheadItemDto> = emptyList(),
)

@Serializable
data class SchoolAheadItemDto(
    val taskId: String = "",
    val title: String = "",
    val dueISO: String = "",
)

@Serializable
data class SchoolClassDto(val id: String = "", val name: String = "", val color: String? = null, val meeting: String? = null)

@Serializable
data class SchoolItemDto(
    val id: String = "",
    val title: String = "",
    val type: String = "",
    val typeLabel: String = "",
    val className: String? = null,
    val classColor: String? = null,
    val dueISO: String = "",
    val overdue: Boolean = false,
    val complete: Boolean = false,
)

@Serializable
data class SchoolProgressDto(
    val id: String = "",
    val name: String = "",
    val color: String? = null,
    val pct: Int = 0,
    val completed: Int = 0,
    val total: Int = 0,
    val dueSoFar: Int = 0,
    val completedDue: Int = 0,
    val onTime: Int = 0,
    val overdue: Int = 0,
    val byClass: List<SchoolByClassDto> = emptyList(),
)

@Serializable
data class SchoolByClassDto(val key: String = "", val color: String? = null, val completed: Int = 0, val total: Int = 0, val completedDue: Int = 0, val dueSoFar: Int = 0)

@Serializable
data class AddSchoolRequest(
    val userId: String,
    val title: String,
    val type: String,
    val dueDate: String,
    val subject: String? = null,
    val classId: String? = null,
    val clientId: String? = null,
)

@Serializable
data class SchoolTaskIdRequest(val taskId: String)

@Serializable
data class SchoolRenameRequest(val taskId: String, val title: String)

@Serializable
data class TasksListDto(
    val meId: String = "",
    val isParent: Boolean = false,
    val canActFor: List<TaskActorDto> = emptyList(),
    val groups: List<TaskUserGroupDto> = emptyList(),
)

@Serializable
data class TaskActorDto(val id: String = "", val name: String = "")

@Serializable
data class TaskUserGroupDto(
    val userId: String = "",
    val name: String = "",
    val color: String? = null,
    val open: List<TaskOpenDto> = emptyList(),
    val done: List<TaskDoneDto> = emptyList(),
)

@Serializable
data class TaskOpenDto(
    val id: String = "",
    val title: String = "",
    val dueISO: String = "",
    val overdue: Boolean = false,
    val recurring: Boolean = false,
    val repeat: String = "",
    /** A check-and-replace task (server 0.918+). */
    val check: TaskCheckDto? = null,
)

@Serializable
data class TaskDoneDto(val id: String = "", val title: String = "", val dueISO: String = "", val recurring: Boolean = false, val repeat: String = "")

@Serializable
data class RecurRequest(
    val freq: String = "WEEKLY",
    val interval: Int = 1,
    val byday: List<String> = emptyList(),
    val startDate: String = "",
    val endMode: String = "NEVER",
    val maxCount: Int? = null,
    val until: String = "",
    val notifyMinutes: Int? = null,
    /** v0.607: due time (minutes after midnight, null = whole day) and
     *  reminders (signed minutes before it; see TaskReminders). */
    val dueMinute: Int? = null,
    val reminders: List<Int>? = null,
)

@Serializable
data class AddTaskRequest(
    val userId: String,
    val title: String,
    val dueDate: String? = null,
    val recur: RecurRequest? = null,
    val notifyMinutes: Int? = null,
    val clientId: String? = null,
    val dueMinute: Int? = null,
    val reminders: List<Int>? = null,
    /** Check and replace (server 0.918+). */
    val check: CheckSpecDto? = null,
)

@Serializable
data class TaskEditDataDto(
    val taskId: String = "",
    val userId: String = "",
    val title: String = "",
    val recurring: Boolean = false,
    val dueDate: String? = null,
    val notifyMinutes: Int? = null,
    val freq: String = "WEEKLY",
    val interval: Int = 1,
    val byday: List<String> = emptyList(),
    val startDate: String = "",
    val endMode: String = "NEVER",
    val maxCount: Int? = null,
    val until: String = "",
    val dueMinute: Int? = null,
    val reminders: List<Int> = emptyList(),
    /** A check-and-replace task (server 0.918+). */
    val check: CheckSpecDto? = null,
)

@Serializable
data class ColorRequest(val color: String)

@Serializable
data class ColorAckDto(val color: String = "")

@Serializable
data class AvatarAckDto(val avatarPosition: String = "0 0 1")

@Serializable
data class NotifTypeDto(val id: String = "", val name: String = "", val color: String = "#64748b")

@Serializable
data class NotifMetaDto(val eventTypes: List<NotifTypeDto> = emptyList())

@Serializable
data class UpcomingEventDto(
    val id: String = "",
    val title: String = "",
    val startMs: Long = 0,
    val reminders: List<Int> = emptyList(),
    val location: String? = null,
    val allDay: Boolean = false,
)

@Serializable
data class UpcomingTaskDto(
    val id: String = "",
    val title: String = "",
    val dueISO: String = "",
    /** v0.607: due time (null = whole day), its instant, and alert instants. */
    val dueMinute: Int? = null,
    val dueMs: Long = 0,
    val alerts: List<Long> = emptyList(),
)

@Serializable
data class UpcomingDto(
    val events: List<UpcomingEventDto> = emptyList(),
    val tasks: List<UpcomingTaskDto> = emptyList(),
)

@Serializable
data class SavedAddressDto(
    val id: String = "",
    val name: String = "",
    val address: String = "",
    val navByName: Boolean = true,
)

@Serializable
data class AddressesResponse(
    val addresses: List<SavedAddressDto> = emptyList(),
)

@Serializable
data class EventNamesResponse(
    val names: List<String> = emptyList(),
)

@Serializable
data class SubmitAddressRequest(
    val name: String,
    val address: String,
    val navByName: Boolean = true,
    val force: Boolean = false,
)

@Serializable
data class AddressDuplicateDto(
    val id: String = "",
    val name: String = "",
    val address: String = "",
)

@Serializable
data class SubmitAddressResponse(
    val ok: Boolean = false,
    val id: String = "",
    val status: String = "",
    val duplicate: AddressDuplicateDto? = null,
)

// --- Class creation (mirrors the web's class form) ---


@Serializable
data class ClassFormDto(
    val canMakeClass: Boolean = false,
    val isAdmin: Boolean = false,
    val meId: String = "",
    val meName: String? = null,
    val subjects: List<ClassOptionDto> = emptyList(),
    val classTypes: List<ClassOptionDto> = emptyList(),
    val terms: List<ClassOptionDto> = emptyList(),
    val students: List<ClassOptionDto> = emptyList(),
)

@Serializable
data class CreateClassRequest(
    val replaceEventId: String? = null,
    val newSubject: String? = null,
    val userId: String? = null,
    val classTypeId: String? = null,
    val termId: String? = null,
    val color: String? = null,
    val start: String? = null,
    val end: String? = null,
    val byday: String? = null,
    val sharedWith: String? = null,
    val meetingStartDate: String? = null,
    val meetingEndDate: String? = null,
    val location: String? = null,
    val promptHomework: Boolean = true,
    val reminders: List<Int> = emptyList(),
    val reminderBell: List<String> = emptyList(),
)

@Serializable
data class GameTimeResponseDto(
    val people: List<GamePersonDto> = emptyList(),
)

@Serializable
data class GamePersonDto(
    val userId: String = "",
    val name: String = "",
    val color: String = "#888888",
    val avatarPath: String? = null,
    val avatarPosition: String = "center",
    val today: Int = 0,
    val week: Int = 0,
    val month: Int = 0,
    val games: List<GameTitleDto> = emptyList(),
    val gamerscore: Int? = null,
    val gamerpic: String? = null,
    val hasGamePass: Boolean? = null,
    val msBalance: String? = null,
    val platforms: List<String> = emptyList(),
    val weekDaily: List<WeekDayDto> = emptyList(),
)

@Serializable
data class WeekDayDto(
    val label: String = "",
    val minutes: Int = 0,
)

@Serializable
data class GameTitleDto(
    val game: String = "",
    val minutes: Int = 0,
)

// --- Home-screen widget ---

/** The widget's feed (`GET /api/v1/widget`): the next 7 days that have
 *  something on them, events colored as this person's Calendar colors them. */
@Serializable
data class WidgetDto(
    val today: String = "",
    val scope: String = "family",
    val overdueTasks: Int = 0,
    val days: List<WidgetDayDto> = emptyList(),
)

@Serializable
data class WidgetDayDto(
    val date: String = "",
    val tasks: List<WidgetTaskDto> = emptyList(),
    val events: List<CalEventDto> = emptyList(),
)

@Serializable
data class WidgetTaskDto(
    val id: String = "",
    val title: String = "",
)

/** `/api/v1/me/birthday`, both ways: YYYY-MM-DD, or null for none. */
@Serializable
data class BirthdayDto(
    val birthday: String? = null,
)

/** GET /api/v1/scoring/guide — "How scoring works", with the live numbers. */
@Serializable
data class ScoringGuideDto(val sections: List<ScoringGuideSectionDto> = emptyList())

@Serializable
data class ScoringGuideSectionDto(val title: String = "", val lines: List<String> = emptyList())

/** GET /api/v1/nav — drawer sections to hide for this person (web 0.604+). */
@Serializable
data class NavDto(val hidden: List<String> = emptyList())

/** POST /api/v1/auth/password (web 0.605+). */
@Serializable
data class ChangePasswordRequest(val current: String, val next: String)

@Serializable
data class ChangePasswordResultDto(val ok: Boolean = false, val error: String? = null)

/** Concept2 Logbook connection (server 0.614+). The token is never sent back. */
@Serializable
data class Concept2StatusDto(
    val connected: Boolean = false,
    /** When it last checked Concept2 (ISO), and why the last check failed. */
    val checkedAt: String? = null,
    val error: String? = null,
)

@Serializable
data class Concept2RowDto(
    val resultId: String = "",
    /** "2,000 m · 7:45 · 1:56.3 /500m". */
    val summary: String = "",
    /** It replaced rowing entered by hand ("1,500 m"): Undo puts that back. */
    val replaced: String? = null,
)

@Serializable
data class Concept2DayDto(
    val added: Int = 0,
    val connected: Boolean = false,
    val checkedAt: String? = null,
    val error: String? = null,
    val rows: List<Concept2RowDto> = emptyList(),
)

@Serializable
data class Concept2ConnectRequest(val token: String)

@Serializable
data class Concept2SyncRequest(val date: String, val force: Boolean = false)

@Serializable
data class Concept2UndoRequest(val resultId: String)

// --- Workouts file and household plans (server 0.618+) ----------------------

@Serializable
data class ImportNewMovementDto(val name: String = "", val category: String = "", val muscleGroup: String? = null)

/** What a workouts file (or a household plan) holds and would add. */
@Serializable
data class ImportPreviewDto(
    val newMovements: List<ImportNewMovementDto> = emptyList(),
    val newWorkouts: List<String> = emptyList(),
    /** Plan entries in it (0 = named workouts only). */
    val entries: Int = 0,
    val days: Int = 0,
    /** "Mon Chest · Wed Legs". */
    val summary: String = "",
    val name: String? = null,
    val workoutCount: Int = 0,
    /** A file from an AI (server 0.848): parts it sets up ("Core: Tue, Fri"),
     *  what its author says, and things to look at first. */
    val parts: List<String> = emptyList(),
    val notes: String? = null,
    val checks: List<String> = emptyList(),
)

/** Export for AI (server 0.848). */
@Serializable
data class AiPackRequest(val request: String, val lifts: Boolean)

@Serializable
data class AiPackDto(val text: String = "")

@Serializable
data class ImportPreviewResponseDto(val preview: ImportPreviewDto? = null)

@Serializable
data class ImportAddedDto(val plans: Int = 0, val movements: Int = 0, val workouts: Int = 0)

@Serializable
data class ImportResultDto(val status: String = "", val added: ImportAddedDto? = null)

/** POST workouts/plan/import: the file's text; mode replace or add. */
@Serializable
data class ImportFileRequest(val file: String, val preview: Boolean? = null, val mode: String? = null)

@Serializable
data class SharePlanRequest(val name: String)

/** A household plan: APPROVED, or the person's own PENDING. */
@Serializable
data class SharedPlanDto(
    val id: String = "",
    val name: String = "",
    val by: String = "",
    val summary: String = "",
    val status: String = "",
    val mine: Boolean = false,
)

@Serializable
data class SharedPlansDto(val plans: List<SharedPlanDto> = emptyList())

/** POST workouts/plan/shared/use. */
@Serializable
data class UseSharedPlanRequest(val id: String, val preview: Boolean? = null, val mode: String? = null)

@Serializable
data class SharedPlanIdRequest(val id: String)

/** My plans: a saved plan, only the person's own (server 0.620+). */
@Serializable
data class SavedPlanDto(
    val id: String = "",
    val name: String = "",
    val summary: String = "",
    val savedOn: String = "",
)

@Serializable
data class SavedPlansDto(val plans: List<SavedPlanDto> = emptyList())

@Serializable
data class RenamePlanRequest(val id: String, val name: String)

/** A warm-up routine: the library's ("lib:<key>") or one's own (server 0.622+). */
@Serializable
data class WarmupRoutineDto(
    val id: String = "",
    val name: String = "",
    val steps: List<WarmupStepDto> = emptyList(),
    val mine: Boolean = false,
)

/** A step: REPS (amount, nothing logged) or TIME (seconds, a plain timer). */
@Serializable
data class WarmupStepDto(
    val name: String = "",
    val kind: String = "REPS",
    val amount: String? = null,
    val seconds: Int? = null,
    val sides: Boolean = false,
    /** How to do it (server 0.659+), behind an ⓘ. */
    val cue: String? = null,
)

@Serializable
data class WarmupRoutinesDto(val routines: List<WarmupRoutineDto> = emptyList())

@Serializable
data class SaveWarmupRequest(val id: String?, val name: String, val steps: List<WarmupStepDto>, val kind: String = "warmup")

@Serializable
data class SaveWarmupDto(val status: String = "", val id: String = "")

@Serializable
data class PlanWarmupRequest(val plannedWorkoutId: String, val warmup: String?)

/** A Warm-up entry's routine for one day only (server 0.711+). */
@Serializable
data class DayWarmupRequest(val date: String, val plannedWorkoutId: String, val warmup: String?)

/** A session logged outside the day's plans: its name and each movement's sets in a few words. */
@Serializable
data class LoggedOtherDto(
    val name: String = "",
    /** The short name for the page title: a game's event type ("Hockey game"), v0.625 servers. */
    val label: String? = null,
    val lines: List<LoggedLineDto> = emptyList(),
    /** A calendar-confirmed session (server 0.656+): tap to edit. */
    val sport: SportSessionDto? = null,
)

/** How hard a confirmed game was, and its minutes when its time varies. */
@Serializable
data class SportSessionDto(
    val sessionId: String = "",
    val minutes: Int? = null,
    val flexTime: Boolean = false,
    val effort: String? = null,
    val hurt: String? = null,
)

@Serializable
data class SportSessionEditRequest(
    val sessionId: String,
    val minutes: Int? = null,
    val effort: String? = null,
    val hurt: String? = null,
)

@Serializable
data class LoggedLineDto(val name: String = "", val summary: String = "")

/** A sport on the day (server 0.662+): what it's called, whether the day's
 *  Warm-up is for it, and its warm-up routine. */
@Serializable
data class DaySportDto(
    val eventId: String = "",
    val title: String = "",
    val label: String = "",
    /** Minutes from midnight. */
    val start: Int = 0,
    val end: Int = 0,
    val startLabel: String = "",
    val endLabel: String = "",
    val ended: Boolean = false,
    /** "open", "went" or "skipped". */
    val state: String = "open",
    val sessionId: String? = null,
    val minutes: Int = 0,
    val flexTime: Boolean = false,
    val effort: String? = null,
    val hurt: String? = null,
)

/** Minutes from midnight, or null (server 0.744+). */
@Serializable
data class WorkoutTimeDto(
    val time: Int? = null,
    val usual: Int? = null,
    val changed: Boolean = false,
)

@Serializable
data class WorkoutTimeRequest(val date: String, val time: Int? = null)

@Serializable
data class UsualTimesDto(val times: List<Int?> = emptyList())

@Serializable
data class SportDayDto(
    val label: String = "Hockey",
    val forSport: Boolean = false,
    val routine: WarmupRoutineDto? = null,
    /** "done", "skip" or null (server 0.671+): the sport warm-up's card. */
    val state: String? = null,
)

/** POST workouts/warmup-for with `state` (server 0.671+): "done", "skip" or "" to clear. */
@Serializable
data class SportWarmupStateRequest(val date: String, val state: String)

@Serializable
data class WarmupForRequest(val date: String, val forSport: Boolean)

/** Today's adjustment (server 0.658+). The server already leaves out what it drops. */
@Serializable
data class AdjustedDto(val mode: String = "", val label: String = "")

@Serializable
data class ShortItemDto(val label: String = "", val minutes: Int? = null)

@Serializable
data class ShortFixDto(val label: String = "", val drop: String? = null, val minutes: Int? = null)

/** Short on time: each pick's estimate, the preview, and fixes when it can't fit. */
@Serializable
data class ShortAnswerDto(
    val items: List<ShortItemDto> = emptyList(),
    val total: Int = 0,
    val fits: Boolean = true,
    val need: Int = 0,
    val fixes: List<ShortFixDto> = emptyList(),
    val weightsMin: Int = 0,
    val conditioningMin: Int = 0,
    val available: Map<String, Boolean> = emptyMap(),
)

@Serializable
data class AdjustLineDto(
    val label: String = "",
    val detail: String? = null,
    val dropped: Boolean = false,
    /** A replacement for the movement on the line before (server 0.675+). */
    val standIn: Boolean = false,
)

/** Low energy / Sick / Hurt preview; `empty` = nothing left to lift. */
@Serializable
data class AdjustPreviewDto(
    val title: String = "",
    val tag: String = "",
    val note: String? = null,
    val lines: List<AdjustLineDto> = emptyList(),
    val empty: Boolean = false,
    /** Hurt: replacements could be offered for what comes out (server 0.675+). */
    val canReplace: Boolean = false,
)

@Serializable
data class AdjustRequest(
    val action: String,
    val mode: String? = null,
    val how: String? = null,
    val area: String? = null,
    val minutes: Int? = null,
    val picks: List<String>? = null,
    val cardioMin: Int? = null,
    /** Hurt: add a replacement for each move left out (server 0.675+; default yes). */
    val replace: Boolean? = null,
)


/** Summary (server 0.733+): the family goal and the completion grid. */
@Serializable
data class SummaryDto(
    val seasonName: String = "",
    /** Left out when asked with goal=0 (server 0.740); keep the last one. */
    val familyGoal: FamilyGoalDto? = null,
    val view: String = "week",
    val from: String = "",
    val to: String = "",
    val today: String = "",
    val filter: String = "all",
    val rows: List<CompletionRowDto> = emptyList(),
)

@Serializable
data class CompletionRowDto(
    val id: String = "",
    val name: String = "",
    val color: String = "#64748b",
    val avatarPath: String? = null,
    val avatarPosition: String? = null,
    val days: List<CompletionDayDto> = emptyList(),
    val total: Int? = null,
)

/** A day: pct null when nothing was due; late when late work was finished that day. */
@Serializable
data class CompletionDayDto(
    val date: String = "",
    val pct: Int? = null,
    val done: Int = 0,
    val due: Int = 0,
    val late: Boolean = false,
    val future: Boolean = false,
)

@Serializable
data class DayLogDto(
    val items: List<DayLogItemDto> = emptyList(),
    val doneCount: Int = 0,
    val assigned: Int = 0,
)

/** doneOn: finished later on that day; from: late work from that day. */
@Serializable
data class DayLogItemDto(
    val title: String = "",
    val category: String = "",
    val done: Boolean = false,
    val skipped: Boolean = false,
    val doneOn: String? = null,
    val from: String? = null,
)

@Serializable
data class GarageRequest(val feet: Int)

@Serializable
data class GarageAckDto(val feet: Int = 20)


/** POST /api/v1/places/web (web 0.762+): a one-time page for the Places WebView. */
@Serializable
data class PlacesWebRequest(val to: String = "/places/embed")

@Serializable
data class PlacesWebDto(val state: String = "", val path: String? = null)

/** GET /api/v1/push/config (web 0.759+): Firebase values, or null without Firebase. */
@Serializable
data class PushFirebaseDto(
    val projectId: String = "",
    val applicationId: String = "",
    val apiKey: String = "",
    val senderId: String = "",
)

@Serializable
data class PushConfigDto(val firebase: PushFirebaseDto? = null)

/** POST /api/v1/push/token: this phone's Firebase token, or null to clear it. */
@Serializable
data class PushTokenRequest(val token: String? = null)

@Serializable
data class PushAckDto(val ok: Boolean = false)

/** GET /api/v1/push/inbox: waiting notifications, each handed over once. */
@Serializable
data class PushMessageDto(
    val id: String = "",
    val kind: String = "",
    val title: String = "",
    val body: String = "",
    val link: String? = null,
    val createdAt: String = "",
    /** Whom it's about, for their picture (server 0.859+). */
    val about: PersonDto? = null,
)

@Serializable
data class PushInboxDto(val messages: List<PushMessageDto> = emptyList())

/** POST push/inbox (server 0.876.13+): the ids this phone showed. */
@Serializable
data class PushAckRequest(val ids: List<String>)


/** One "tell me when" choice (server 0.772+). place: "z:Home" | "n:<id>" | "s:<id>"; about null = anyone. */
@Serializable
data class PlaceRuleDto(
    val id: String = "",
    val about: String? = null,
    val place: String = "",
    val arrive: Boolean = true,
    val leave: Boolean = false,
)

@Serializable
data class CalendarChoicesDto(val mine: Boolean = false, val family: Boolean = false, val others: Boolean = false)

@Serializable
data class SafetyChoicesDto(
    val speed: Map<String, Int> = emptyMap(),
    val noUpdateHours: Int? = null,
    val lowBattery: Int? = null,
)

@Serializable
data class QuietHoursDto(val from: String = "22:00", val to: String = "07:00")

/** A person's notification choices, saved on the server for their next phone. */
@Serializable
data class NotifyPrefsDto(
    val calendar: CalendarChoicesDto = CalendarChoicesDto(),
    val tasks: Boolean = false,
    val assigned: Boolean = false,
    val approvals: Boolean = false,
    val familyWorkout: Boolean = false,
    val choreTurn: Boolean = false,
    val places: List<PlaceRuleDto> = emptyList(),
    val safety: SafetyChoicesDto = SafetyChoicesDto(),
    /** Default reminder per event kind ("APPOINTMENT", …), minutes; -1 = none. */
    val reminderDefaults: Map<String, Int> = emptyMap(),
    val quiet: QuietHoursDto? = null,
    /** "<name> completed a 5.2 mile drive": from everyone, or picked people (server 0.859+). */
    val drives: DriveChoicesDto = DriveChoicesDto(),
)

@Serializable
data class DriveChoicesDto(val all: Boolean = false, val people: List<String> = emptyList())

@Serializable
data class NotifyPersonDto(val id: String = "", val name: String = "", val color: String = "")

@Serializable
data class NotifyPlaceDto(val key: String = "", val label: String = "")

@Serializable
data class NotifyOptionsDto(
    val familyMap: Boolean = false,
    val isParent: Boolean = false,
    val people: List<NotifyPersonDto> = emptyList(),
    val children: List<NotifyPersonDto> = emptyList(),
    val places: List<NotifyPlaceDto> = emptyList(),
)

/** GET /api/v1/notify/prefs. `saved` false = no phone has saved choices yet. */
@Serializable
data class NotifyPrefsResponse(
    val prefs: NotifyPrefsDto = NotifyPrefsDto(),
    val saved: Boolean = false,
    val options: NotifyOptionsDto = NotifyOptionsDto(),
)

@Serializable
data class NotifyPrefsRequest(val prefs: NotifyPrefsDto = NotifyPrefsDto())

@Serializable
data class NotifyPrefsSavedDto(val prefs: NotifyPrefsDto = NotifyPrefsDto())

/** A walk, run, ruck or hike tracked in the app, or a trip day (server 0.813+). */
@Serializable
data class TrackedItemDto(
    val sessionId: String? = null,
    val activity: String = "",
    val name: String = "",
    val label: String = "",
    val distance: String? = null,
    val minutes: Int? = null,
    val startAt: String? = null,
)

// ---- Today's reading (server 0.829+) ----

@Serializable
data class ReadingTodayDto(
    val family: FamilyReadingTodayDto = FamilyReadingTodayDto(),
    val personal: PersonalReadingTodayDto? = null,
)

@Serializable
data class FamilyReadingTodayDto(
    val plan: String? = null,
    val today: List<FamilyReadingItemDto> = emptyList(),
    val late: List<FamilyLateReadingDto> = emptyList(),
)

@Serializable
data class FamilyReadingItemDto(val id: String, val passage: String, val done: Boolean = false)

@Serializable
data class FamilyLateReadingDto(val id: String, val passage: String, val dueISO: String)

@Serializable
data class PersonalReadingTodayDto(
    val plan: String = "",
    val today: PersonalReadingDayDto? = null,
    val late: List<PersonalReadingDayDto> = emptyList(),
)

@Serializable
data class PersonalReadingDayDto(val passage: String, val iso: String, val read: Boolean = false)


/** The household's bars and plates (server 0.867+), for the calculator. */
@Serializable
data class CalculatorStockDto(
    val bars: List<BarStockDto> = emptyList(),
    /** Null: no plates entered, any plate goes. */
    val plates: List<PlateStockDto>? = null,
)

@Serializable
data class BarStockDto(val label: String = "", val weight: Double = 45.0, val ez: Boolean = false)

/** "bumper", "steel", "change" or "fractional"; counted in pairs. */
@Serializable
data class PlateStockDto(val kind: String = "bumper", val weight: Double = 0.0, val pairs: Int = 0)

/** A day's program lifts done together (server 0.894+): "pairs", "circuit"
 *  or "density", and the slots in order with their planned workouts. */
@Serializable
data class DayFlowDto(
    val kind: String = "",
    val title: String = "",
    val moves: List<DayFlowMoveDto> = emptyList(),
)

@Serializable
data class DayFlowMoveDto(val slot: String = "", val workoutId: String = "")

/** The home greeting on a holiday (server 0.897+): text with {name} (null: the
 *  usual greeting), the icon as one SVG path (24 × 24, stroked) in `color`,
 *  or the owner's own picture. */
@Serializable
data class HolidayGreetingDto(
    val key: String = "",
    val label: String = "",
    val text: String? = null,
    val icon: String? = null,
    val image: String? = null,
    val color: String = "#b45309",
)
