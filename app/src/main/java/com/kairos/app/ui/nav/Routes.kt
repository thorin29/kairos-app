package com.kairos.app.ui.nav

import kotlinx.serialization.Serializable

/**
 * Type-safe routes for the authenticated area. The NavHost that uses these grows
 * as read screens land (dashboard, chores, …); today it holds only Home. The
 * auth gate itself (setup/enroll) is not a route — it's decided by SessionState.
 */
sealed interface Route {
    @Serializable
    data object Home : Route

    @Serializable
    data object Devices : Route

    @Serializable
    data object Settings : Route

    @Serializable
    data object SettingsAppearance : Route

    @Serializable
    data object SettingsProfile : Route

    @Serializable
    data object SettingsNotifications : Route

    @Serializable
    data object SettingsUpdate : Route

    /** Find someone during an SOS (v0.601). */
    @Serializable
    data class Finder(val userId: String) : Route

    /** Share my location (v0.594). */
    @Serializable
    data object SettingsShareLocation : Route

    @Serializable
    data object SettingsReminders : Route

    @Serializable
    data object SettingsDiagnostics : Route

    @Serializable
    data object SettingsScoring : Route

    @Serializable
    data object SettingsPassword : Route

    /** Connect the person's Concept2 Logbook. */
    @Serializable
    data object SettingsConcept2 : Route

    /** Usual workout time per weekday (v0.538). */
    @Serializable
    data object SettingsWorkoutTimes : Route

    @Serializable
    data class AddClass(
        val replaceEventId: String? = null,
        val subject: String = "",
        val startMin: Int = -1,
        val endMin: Int = -1,
        val day: String? = null,
        val location: String = "",
        val sharedWith: String = "",
    ) : Route

    @Serializable
    data class WorkoutLog(val date: String) : Route

    /** One planned movement's sets for a day (every-set logging). */
    @Serializable
    data class MovementSets(
        val date: String,
        val plannedWorkoutId: String,
        val slotId: String,
        val name: String,
        val metric: String,
        val unit: String,
        /** The day is being logged late (counts for [date], done today). */
        val late: Boolean = false,
    ) : Route

    /** A Core day's movements on one screen (v0.446). `moves`: encodeCoreMoves. */
    @Serializable
    data class CoreWorkout(
        val date: String,
        val plannedWorkoutId: String,
        val title: String,
        val moves: String,
        val late: Boolean = false,
        /** Movements left off because an earlier card has them today (v0.532). */
        val note: String = "",
    ) : Route

    @Serializable
    data object RecentWorkouts : Route

    /** Family WOD, a full page (v0.490). */
    @Serializable
    data object FamilyWod : Route

    /** Set (a parent) or suggest a family WOD: a new one, one to edit
     *  ([wodId]), a suggestion to approve, or a day's from + Additional. */
    @Serializable
    data class FamilyWodEdit(
        val date: String? = null,
        val wodId: String? = null,
        val suggestionId: String? = null,
        val suggest: Boolean = false,
    ) : Route

    /** Pause workouts, a full page (v0.490). */
    @Serializable
    data object WorkoutPause : Route

    /** Workout programs: the running one, or the list to start one. */
    @Serializable
    data object Programs : Route

    /** Programs, opened on the list to change to another (v0.427). */
    @Serializable
    data object ProgramsChange : Route

    /** Build my plan (0.614): goals and days in, a plan out. */
    @Serializable
    data object ProgramsBuild : Route

    /** Build my plan from the plan as it is (0.619), from Your plan. */
    @Serializable
    data object ProgramsRebuild : Route

    /** Plan what's next (0.642): Programs, opened on the planner. */
    @Serializable
    data object ProgramsPlan : Route

    @Serializable
    data class WeightCalculator(
        val forLog: Boolean = false,
        /** The use button's label ("Use for set 3"); blank = the default. */
        val useLabel: String = "",
        /** A set's weight to load, 0 = an empty bar (v0.427). */
        val startTotal: Double = 0.0,
        /** The bar to start on: "ez" for an EZ bar movement (v0.515), else the 45. */
        val bar: String = "",
    ) : Route

    @Serializable
    data object BrowseWorkouts : Route

    @Serializable
    data object CreatePersonalWorkout : Route

    @Serializable
    data object EditPlan : Route

    /** A running program's setup, straight from the plan page (v0.540);
     *  `programId` picks one when two run (v0.543). */
    @Serializable
    data class ProgramsEdit(val programId: String? = null) : Route

    /** Add a program beside the running one (v0.543). */
    @Serializable
    data object ProgramsAdd : Route

    /** One program's setup, opened from the plateau card's Try (v0.546). */
    @Serializable
    data class ProgramsStart(val key: String) : Route

    /** My plans, Household, and save / share / export / import (v0.540). */
    @Serializable
    data object SavedPlans : Route

    /** Go for a walk, run, ruck or hike (v0.557); blank = the one going. */
    @Serializable
    data class Track(val activity: String = "") : Route

    @Serializable
    data object AddGrocery : Route

    @Serializable
    data object Gallery : Route

    @Serializable
    data object Coop : Route

    @Serializable
    data object ReadingGoals : Route

    @Serializable
    data object AddSchool : Route

    @Serializable
    data object HomeChores : Route

    @Serializable
    data object HomeSchoolWork : Route

    /** Tasks (0.608), from the Tasks home tile: today, late, upcoming. */
    @Serializable
    data object HomeTasks : Route

    /** 0.625: the Action items page, from the Home tile. */
    @Serializable
    data object HomeActions : Route

    /** Today's reading (0.604), from the Bible home tile. */
    @Serializable
    data object BibleToday : Route

    @Serializable
    data object AssignTask : Route

    @Serializable
    data class EditTask(val taskId: String) : Route

    @Serializable
    data object Rotation : Route

    /** Every warm-up, to look through, edit and create (v0.432). */
    @Serializable
    data object Warmups : Route

    /** A not-yet-built section, shown as a placeholder. `key` matches an entry
     *  in AppSections. Real sections graduate to their own route/screen. */
    @Serializable
    data class Section(val key: String) : Route
}
