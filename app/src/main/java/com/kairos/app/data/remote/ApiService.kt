package com.kairos.app.data.remote

import com.kairos.app.data.remote.dto.AddressesResponse
import com.kairos.app.data.remote.dto.EventNamesResponse
import com.kairos.app.data.remote.dto.SubmitAddressRequest
import com.kairos.app.data.remote.dto.SubmitAddressResponse
import com.kairos.app.data.remote.dto.DashboardDto
import com.kairos.app.data.remote.dto.DeleteAckDto
import com.kairos.app.data.remote.dto.DeviceDto
import com.kairos.app.data.remote.dto.DevicesResponse
import com.kairos.app.data.remote.dto.EnrollResponse
import com.kairos.app.data.remote.dto.JoinRequest
import com.kairos.app.data.remote.dto.JoinCheckRequest
import com.kairos.app.data.remote.dto.JoinCheckResponse
import com.kairos.app.data.remote.dto.ForgotRequest
import com.kairos.app.data.remote.dto.LoginRequest
import com.kairos.app.data.remote.dto.LoginResponse
import com.kairos.app.data.remote.dto.MetaDto
import com.kairos.app.data.remote.dto.PersonDto
import com.kairos.app.data.remote.dto.ReauthRequest
import com.kairos.app.data.remote.dto.RevokeDeviceResponse
import com.kairos.app.data.remote.dto.ReauthResponse
import com.kairos.app.data.remote.dto.RevokeResponse
import com.kairos.app.data.remote.dto.TaskStatusDto
import com.kairos.app.data.remote.dto.TokenResponse
import com.kairos.app.data.remote.dto.WorkoutAckDto
import com.kairos.app.data.remote.dto.WorkoutLogRequest
import com.kairos.app.data.remote.dto.WorkoutPlanDto
import com.kairos.app.data.remote.dto.WorkoutProgressDto
import com.kairos.app.data.remote.dto.WorkoutPoolDto
import com.kairos.app.data.remote.dto.WeekResponse
import com.kairos.app.data.remote.dto.BrowseResponse
import com.kairos.app.data.remote.dto.PlanResponse
import com.kairos.app.data.remote.dto.PlanRestRequest
import com.kairos.app.data.remote.dto.PlanCopyRequest
import com.kairos.app.data.remote.dto.PlanOptionsDto
import com.kairos.app.data.remote.dto.AddPoolRequest
import com.kairos.app.data.remote.dto.AddHiitRequest
import com.kairos.app.data.remote.dto.RotationDto
import com.kairos.app.data.remote.dto.RestDaysRequest
import com.kairos.app.data.remote.dto.AddSlotRequest
import com.kairos.app.data.remote.dto.SlotIdRequest
import com.kairos.app.data.remote.dto.MoveSlotRequest
import com.kairos.app.data.remote.dto.CustomLogRequest
import com.kairos.app.data.remote.dto.WorkoutDateRequest
import com.kairos.app.data.remote.dto.ReadingDto
import com.kairos.app.data.remote.dto.PersonalPlanRequest
import com.kairos.app.data.remote.dto.MarkReadingRequest
import com.kairos.app.data.remote.dto.SaveBookRequest
import com.kairos.app.data.remote.dto.SaveBooksRequest
import com.kairos.app.data.remote.dto.ChoresDto
import com.kairos.app.data.remote.dto.ClaimChoreRequest
import com.kairos.app.data.remote.dto.AlwaysOpenRequest
import com.kairos.app.data.remote.dto.CalendarDto
import com.kairos.app.data.remote.dto.CalendarPrefsRequest
import com.kairos.app.data.remote.dto.CreateEventRequest
import com.kairos.app.data.remote.dto.DeleteEventRequest
import com.kairos.app.data.remote.dto.UpdateEventRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Part
import retrofit2.http.Multipart
import okhttp3.RequestBody
import okhttp3.MultipartBody
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * The built /api/v1 surface (docs/API.md "Auth & identity — built"). Read
 * endpoints (dashboard, chores, …) get added here as each screen lands and its
 * server endpoint is built. Responses are returned as Retrofit [Response] so
 * the calling layer can map status + body to a single [ApiError].
 *
 * The Bearer header is attached by AuthInterceptor, not declared per-method, so
 * there is one place that knows the auth rule.
 */
interface ApiService {

    @GET("meta")
    suspend fun meta(): Response<MetaDto>

    @GET("addresses")
    suspend fun addresses(): Response<AddressesResponse>

    @GET("event-names")
    suspend fun eventNames(): Response<EventNamesResponse>

    @POST("addresses")
    suspend fun submitAddress(@Body body: SubmitAddressRequest): Response<SubmitAddressResponse>

    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): Response<LoginResponse>

    @GET("tasks/{id}/edit-data")
    suspend fun taskEditData(@Path("id") id: String): Response<com.kairos.app.data.remote.dto.TaskEditDataDto>

    @POST("tasks/{id}/update")
    suspend fun updateTask(@Path("id") id: String, @Body body: com.kairos.app.data.remote.dto.AddTaskRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("tasks/{id}/delete")
    suspend fun deleteTask(@Path("id") id: String): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("auth/join")
    suspend fun join(@Body body: JoinRequest): Response<EnrollResponse>

    @POST("auth/join/check")
    suspend fun joinCheck(@Body body: JoinCheckRequest): Response<JoinCheckResponse>

    @POST("auth/forgot")
    suspend fun forgot(@Body body: ForgotRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("auth/recover")
    suspend fun recover(@Body body: LoginRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("auth/refresh")
    suspend fun refresh(): Response<TokenResponse>

    @POST("auth/revoke")
    suspend fun revoke(): Response<RevokeResponse>

    @POST("auth/reauth")
    suspend fun reauth(@Body body: ReauthRequest): Response<ReauthResponse>

    @GET("me")
    suspend fun me(): Response<PersonDto>

    @GET("notifications/meta")
    suspend fun notifMeta(): Response<com.kairos.app.data.remote.dto.NotifMetaDto>

    @GET("notifications/upcoming")
    suspend fun upcoming(): Response<com.kairos.app.data.remote.dto.UpcomingDto>

    @GET("me/birthday")
    suspend fun myBirthday(): Response<com.kairos.app.data.remote.dto.BirthdayDto>

    @POST("me/birthday")
    suspend fun setMyBirthday(@Body body: com.kairos.app.data.remote.dto.BirthdayDto): Response<com.kairos.app.data.remote.dto.BirthdayDto>

    @POST("me/color")
    suspend fun setColor(@Body body: com.kairos.app.data.remote.dto.ColorRequest): Response<com.kairos.app.data.remote.dto.ColorAckDto>

    @Multipart
    @POST("me/avatar")
    suspend fun setAvatar(
        @Part image: MultipartBody.Part?,
        @Part("position") position: RequestBody,
    ): Response<com.kairos.app.data.remote.dto.AvatarAckDto>

    @GET("dashboard")
    suspend fun dashboard(@Query("date") date: String? = null): Response<DashboardDto>

    @POST("tasks/{id}/replaced")
    suspend fun replacedTask(@Path("id") id: String): Response<TaskStatusDto>

    @POST("tasks/{id}/complete")
    suspend fun completeTask(@Path("id") id: String): Response<TaskStatusDto>

    @POST("tasks/{id}/uncomplete")
    suspend fun uncompleteTask(@Path("id") id: String): Response<TaskStatusDto>

    @POST("workouts/complete")
    suspend fun workoutComplete(@Body body: WorkoutDateRequest): Response<WorkoutAckDto>

    @POST("workouts/uncomplete")
    suspend fun workoutUncomplete(@Body body: WorkoutDateRequest): Response<WorkoutAckDto>

    @POST("workouts/rest")
    suspend fun workoutRest(@Body body: WorkoutDateRequest): Response<WorkoutAckDto>

    @GET("widget")
    suspend fun widget(@Query("scope") scope: String): Response<com.kairos.app.data.remote.dto.WidgetDto>

    @POST("workouts/skip")
    suspend fun workoutSkip(@Body body: com.kairos.app.data.remote.dto.WorkoutSkipRequest): Response<WorkoutAckDto>

    @POST("workouts/programs/seventh")
    suspend fun seventhWeek(@Body body: com.kairos.app.data.remote.dto.SeventhWeekRequest): Response<com.kairos.app.data.remote.dto.SeventhWeekDto>

    @POST("workouts/program-skip")
    suspend fun workoutProgramSkip(@Body body: com.kairos.app.data.remote.dto.ProgramSkipRequest): Response<WorkoutAckDto>

    @POST("workouts/expire")
    suspend fun workoutExpire(@Body body: WorkoutDateRequest): Response<WorkoutAckDto>

    @GET("workouts")
    suspend fun workoutPlan(@Query("date") date: String? = null): Response<WorkoutPlanDto>

    @POST("workouts/log")
    suspend fun logWorkout(@Body body: WorkoutLogRequest): Response<WorkoutAckDto>

    @GET("workouts/sets")
    suspend fun movementSets(
        @Query("date") date: String,
        @Query("slot") slot: String,
        @Query("doing") doing: String? = null,
        // "1" from the month's test card (server 0.707+): last time = last test.
        @Query("test") test: String? = null,
    ): Response<com.kairos.app.data.remote.dto.MovementLogDto>

    @POST("workouts/sets")
    suspend fun saveMovementSets(@Body body: com.kairos.app.data.remote.dto.SaveSetsRequest): Response<WorkoutAckDto>

    @POST("workouts/feedback")
    suspend fun saveFeedback(@Body body: com.kairos.app.data.remote.dto.FeedbackRequest): Response<WorkoutAckDto>

    /** compact=1 (server 0.876.3+): each movement once; see ProgramsDto.withOptions. */
    @GET("workouts/programs")
    suspend fun programs(@Query("compact") compact: Int = 1): Response<com.kairos.app.data.remote.dto.ProgramsDto>

    @GET("workouts/plates")
    suspend fun calculatorStock(): Response<com.kairos.app.data.remote.dto.CalculatorStockDto>

    @POST("workouts/programs/preview")
    suspend fun previewProgram(@Body body: com.kairos.app.data.remote.dto.ProgramPreviewRequest): Response<com.kairos.app.data.remote.dto.ProgramPreviewDto>

    @POST("workouts/programs/plan")
    suspend fun planNext(@Body body: com.kairos.app.data.remote.dto.PlanNextRequest): Response<WorkoutAckDto>

    @POST("workouts/programs/start")
    suspend fun startProgram(@Body body: com.kairos.app.data.remote.dto.StartProgramRequest): Response<WorkoutAckDto>

    @POST("workouts/programs/version/forget")
    suspend fun forgetProgramVersion(@Body body: com.kairos.app.data.remote.dto.ForgetProgramVersionRequest): Response<WorkoutAckDto>

    @POST("workouts/programs/end")
    suspend fun endProgram(@Body body: com.kairos.app.data.remote.dto.EndProgramRequest): Response<WorkoutAckDto>

    @POST("workouts/programs/block")
    suspend fun nextBlock(@Body body: com.kairos.app.data.remote.dto.NextBlockRequest): Response<WorkoutAckDto>

    @POST("workouts/programs/maxtest")
    suspend fun answerMaxTest(@Body body: com.kairos.app.data.remote.dto.MaxTestAnswerRequest): Response<WorkoutAckDto>

    @POST("workouts/programs/max")
    suspend fun trainingMax(@Body body: com.kairos.app.data.remote.dto.TrainingMaxRequest): Response<WorkoutAckDto>

    @POST("workouts/plateau")
    suspend fun answerPlateau(@Body body: com.kairos.app.data.remote.dto.PlateauAnswerRequest): Response<com.kairos.app.data.remote.dto.PlateauAnswerDto>

    @POST("workouts/invite")
    suspend fun answerInvite(@Body body: com.kairos.app.data.remote.dto.InviteAnswerRequest): Response<WorkoutAckDto>

    @POST("workouts/cardio")
    suspend fun logCardio(@Body body: com.kairos.app.data.remote.dto.CardioLogRequest): Response<com.kairos.app.data.remote.dto.CardioDayDto>

    /** A walk, run, ruck or hike tracked with GPS (server 0.777+). */
    @POST("workouts/track")
    suspend fun saveTrack(@Body body: com.kairos.app.data.remote.dto.TrackSaveRequest): Response<com.kairos.app.data.remote.dto.TrackSavedDto>

    /** Start or Stop pressed late on a tracked walk (server 0.818+). */
    @GET("workouts/elevation")
    suspend fun elevation(@retrofit2.http.Query("sessionId") sessionId: String): Response<com.kairos.app.data.remote.dto.ElevationResponse>

    @GET("workouts/track/fix")
    suspend fun trackFix(@Query("id") id: String): Response<com.kairos.app.data.remote.dto.TrackFixResponse>

    @POST("workouts/track/fix")
    suspend fun applyTrackFix(@Body body: com.kairos.app.data.remote.dto.TrackFixRequest): Response<WorkoutAckDto>

    /** Today on a backpacking trip (server 0.778+). */
    @GET("workouts/backpacking")
    suspend fun backpacking(): Response<com.kairos.app.data.remote.dto.BackpackDto>

    @POST("workouts/backpacking")
    suspend fun answerBackpacking(@Body body: com.kairos.app.data.remote.dto.BackpackRequest): Response<com.kairos.app.data.remote.dto.BackpackDto>

    /** A backpacking trip's GPS points (server 0.779+). Never queued: the trip
     *  keeps its own unsent points and tries again. */
    @retrofit2.http.Headers("X-Kairos-No-Queue: 1")
    @POST("places/phone-points")
    suspend fun phonePoints(@Body body: com.kairos.app.data.remote.dto.PhonePointsRequest): Response<com.kairos.app.data.remote.dto.PhonePointsDto>

    /** Everyday location sharing (v0.594): never queued — the app keeps its
     *  own unsent points and tries again. */
    @retrofit2.http.Headers("X-Kairos-No-Queue: 1")
    @POST("places/sos")
    suspend fun sos(@Body body: com.kairos.app.data.remote.dto.SosRequest): Response<com.kairos.app.data.remote.dto.SosStartedDto>

    @GET("places/sos")
    suspend fun sosList(): Response<com.kairos.app.data.remote.dto.SosListDto>

    @retrofit2.http.Headers("X-Kairos-No-Queue: 1")
    @POST("places/alarm")
    suspend fun alarm(@Body body: com.kairos.app.data.remote.dto.AlarmRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("places/app-sharing")
    suspend fun appSharing(@Body body: com.kairos.app.data.remote.dto.AppSharingRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @GET("places/app-zones")
    suspend fun appZones(): Response<com.kairos.app.data.remote.dto.AppZonesDto>

    @retrofit2.http.Headers("X-Kairos-No-Queue: 1")
    @POST("places/app-points")
    suspend fun appPoints(@Body body: com.kairos.app.data.remote.dto.AppPointsRequest): Response<com.kairos.app.data.remote.dto.AppPointsDto>

    @POST("workouts/cardio/remove")
    suspend fun removeCardio(@Body body: com.kairos.app.data.remote.dto.CardioRemoveRequest): Response<com.kairos.app.data.remote.dto.CardioDayDto>

    @GET("workouts/conditioning/choices")
    suspend fun conditioningChoices(@Query("date") date: String): Response<com.kairos.app.data.remote.dto.ConditioningChoicesDto>

    @POST("workouts/conditioning/build")
    suspend fun buildConditioning(@Body body: com.kairos.app.data.remote.dto.BuildRequest): Response<com.kairos.app.data.remote.dto.BuildResponseDto>

    @POST("workouts/conditioning/log")
    suspend fun logConditioning(@Body body: com.kairos.app.data.remote.dto.ConditioningLogRequest): Response<WorkoutAckDto>

    @POST("workouts/conditioning/save")
    suspend fun saveBuilt(@Body body: com.kairos.app.data.remote.dto.SaveBuiltRequest): Response<com.kairos.app.data.remote.dto.SaveBuiltDto>

    /** A USMC HITT session (server 0.902+). */
    @GET("workouts/hitt")
    suspend fun hittSession(@Query("date") date: String, @Query("plannedWorkoutId") plannedWorkoutId: String): Response<com.kairos.app.data.remote.dto.HittSessionResponse>

    @POST("workouts/hitt")
    suspend fun saveHitt(@Body body: com.kairos.app.data.remote.dto.HittSaveRequest): Response<com.kairos.app.data.remote.dto.HittSessionResponse>

    @POST("workouts/benchmark")
    suspend fun answerBenchmark(@Body body: com.kairos.app.data.remote.dto.BenchmarkRequest): Response<com.kairos.app.data.remote.dto.BenchmarkAnswerDto>

    /** The workouts file, as its text (server 0.618+). */
    @GET("workouts/plan/export")
    suspend fun exportWorkouts(@Query("history") history: String?): Response<okhttp3.ResponseBody>

    @POST("workouts/plan/import")
    suspend fun previewImport(@Body body: com.kairos.app.data.remote.dto.ImportFileRequest): Response<com.kairos.app.data.remote.dto.ImportPreviewResponseDto>

    @POST("workouts/plan/import")
    suspend fun applyImport(@Body body: com.kairos.app.data.remote.dto.ImportFileRequest): Response<com.kairos.app.data.remote.dto.ImportResultDto>

    /** Export for AI (server 0.848): the text to paste into an AI chat. */
    @POST("workouts/plan/ai")
    suspend fun aiPack(@Body body: com.kairos.app.data.remote.dto.AiPackRequest): Response<com.kairos.app.data.remote.dto.AiPackDto>

    @POST("workouts/plan/share")
    suspend fun sharePlan(@Body body: com.kairos.app.data.remote.dto.SharePlanRequest): Response<WorkoutAckDto>

    @GET("workouts/plan/shared")
    suspend fun sharedPlans(): Response<com.kairos.app.data.remote.dto.SharedPlansDto>

    @POST("workouts/plan/shared/use")
    suspend fun previewSharedPlan(@Body body: com.kairos.app.data.remote.dto.UseSharedPlanRequest): Response<com.kairos.app.data.remote.dto.ImportPreviewResponseDto>

    @POST("workouts/plan/shared/use")
    suspend fun useSharedPlan(@Body body: com.kairos.app.data.remote.dto.UseSharedPlanRequest): Response<com.kairos.app.data.remote.dto.ImportResultDto>

    @GET("workouts/plan/saved")
    suspend fun savedPlans(): Response<com.kairos.app.data.remote.dto.SavedPlansDto>

    @POST("workouts/plan/saved")
    suspend fun savePlan(@Body body: com.kairos.app.data.remote.dto.SharePlanRequest): Response<WorkoutAckDto>

    @POST("workouts/plan/saved/rename")
    suspend fun renameSavedPlan(@Body body: com.kairos.app.data.remote.dto.RenamePlanRequest): Response<WorkoutAckDto>

    @POST("workouts/plan/saved/delete")
    suspend fun deleteSavedPlan(@Body body: com.kairos.app.data.remote.dto.SharedPlanIdRequest): Response<WorkoutAckDto>

    @GET("workouts/warmups")
    suspend fun warmupRoutines(@Query("kind") kind: String = "warmup"): Response<com.kairos.app.data.remote.dto.WarmupRoutinesDto>

    @POST("workouts/warmups")
    suspend fun saveWarmupRoutine(@Body body: com.kairos.app.data.remote.dto.SaveWarmupRequest): Response<com.kairos.app.data.remote.dto.SaveWarmupDto>

    @POST("workouts/warmups/delete")
    suspend fun deleteWarmupRoutine(@Body body: com.kairos.app.data.remote.dto.SharedPlanIdRequest): Response<WorkoutAckDto>

    /** Goalie splits (server 0.843): the proposal or the current roles. */
    @GET("workouts/splits")
    suspend fun splitsSetup(): Response<com.kairos.app.data.remote.dto.SplitsSetupDto>

    @POST("workouts/splits")
    suspend fun saveSplits(@Body body: com.kairos.app.data.remote.dto.SaveSplitsRequest): Response<WorkoutAckDto>

    /** General stretching (server 0.844): same shape as splits, roles "on" / "off". */
    @GET("workouts/stretching")
    suspend fun stretchSetup(): Response<com.kairos.app.data.remote.dto.SplitsSetupDto>

    @POST("workouts/stretching")
    suspend fun saveStretch(@Body body: com.kairos.app.data.remote.dto.SaveSplitsRequest): Response<WorkoutAckDto>

    /** Build my plan (server 0.846). */
    @GET("workouts/build")
    suspend fun buildSetup(): Response<com.kairos.app.data.remote.dto.BuildSetupDto>

    @POST("workouts/build/propose")
    suspend fun proposeBuild(@Body body: com.kairos.app.data.remote.dto.PlanBuildRequest): Response<com.kairos.app.data.remote.dto.BuildPlanDto>

    @POST("workouts/build/start")
    suspend fun startBuild(@Body body: com.kairos.app.data.remote.dto.PlanBuildRequest): Response<WorkoutAckDto>

    /** Your plan's parts (server 0.845). */
    @GET("workouts/parts")
    suspend fun planParts(): Response<com.kairos.app.data.remote.dto.PlanPartsDto>

    /** A part's "where it fits" (server 0.845): same shape as splits. */
    @GET("workouts/parts/{kind}")
    suspend fun partSetup(@Path("kind") kind: String, @Query("plan") plan: String? = null): Response<com.kairos.app.data.remote.dto.SplitsSetupDto>

    @POST("workouts/parts/{kind}")
    suspend fun savePart(@Path("kind") kind: String, @Body body: com.kairos.app.data.remote.dto.SavePartRequest): Response<WorkoutAckDto>

    @POST("workouts/plan/core")
    suspend fun setCoreDay(@Body body: com.kairos.app.data.remote.dto.SetCoreDayRequest): Response<com.kairos.app.data.remote.dto.SaveWarmupDto>

    @GET("workouts/lift-next")
    suspend fun liftNext(@Query("movement") movement: String): Response<com.kairos.app.data.remote.dto.LiftNextResponse>

    @GET("workouts/core-workouts")
    suspend fun coreWorkouts(@Query("kind") kind: String = "core"): Response<com.kairos.app.data.remote.dto.CoreWorkoutsDto>

    @POST("workouts/extras")
    suspend fun addDayExtra(@Body body: com.kairos.app.data.remote.dto.AddDayExtraRequest): Response<WorkoutAckDto>

    @GET("workouts/swap")
    suspend fun swapOptions(): Response<com.kairos.app.data.remote.dto.SwapOptionsDto>

    @POST("workouts/swap")
    suspend fun swapDay(@Body body: com.kairos.app.data.remote.dto.SwapDayRequest): Response<WorkoutAckDto>

    @POST("workouts/extras/remove")
    suspend fun removeDayExtra(@Body body: com.kairos.app.data.remote.dto.DayExtraIdRequest): Response<WorkoutAckDto>

    /** Lift more (server 0.903+): add extra lifts to one day. */
    @POST("workouts/lift-more")
    suspend fun liftMore(@Body body: com.kairos.app.data.remote.dto.LiftMoreRequest): Response<WorkoutAckDto>

    @POST("workouts/lift-more/dismiss")
    suspend fun liftMoreDismiss(@Body body: com.kairos.app.data.remote.dto.LiftMoreDismissRequest): Response<WorkoutAckDto>

    /** Your plan's Extra lifts (server 0.903+). */
    @GET("workouts/extra-lifts")
    suspend fun extraLifts(): Response<com.kairos.app.data.remote.dto.ExtraListsDto>

    @POST("workouts/extra-lifts")
    suspend fun saveExtraLifts(@Body body: com.kairos.app.data.remote.dto.SaveExtraListRequest): Response<WorkoutAckDto>

    @POST("workouts/core-workouts")
    suspend fun saveCoreWorkout(@Body body: com.kairos.app.data.remote.dto.SaveCoreWorkoutRequest): Response<com.kairos.app.data.remote.dto.SaveWarmupDto>

    @POST("workouts/core-workouts/delete")
    suspend fun deleteCoreWorkout(@Body body: com.kairos.app.data.remote.dto.SharedPlanIdRequest): Response<WorkoutAckDto>

    @POST("workouts/plan/warmup")
    suspend fun setPlanWarmup(@Body body: com.kairos.app.data.remote.dto.PlanWarmupRequest): Response<WorkoutAckDto>

    @POST("workouts/plan/shared/withdraw")
    suspend fun withdrawSharedPlan(@Body body: com.kairos.app.data.remote.dto.SharedPlanIdRequest): Response<WorkoutAckDto>

    @POST("workouts/day-warmup")
    suspend fun setDayWarmup(@Body body: com.kairos.app.data.remote.dto.DayWarmupRequest): Response<WorkoutAckDto>

    @POST("workouts/warmup")
    suspend fun setWarmup(@Body body: com.kairos.app.data.remote.dto.WarmupRequest): Response<WorkoutAckDto>

    @POST("workouts/warmup-for")
    suspend fun setWarmupFor(@Body body: com.kairos.app.data.remote.dto.WarmupForRequest): Response<WorkoutAckDto>

    @POST("workouts/warmup-for")
    suspend fun setSportWarmupState(@Body body: com.kairos.app.data.remote.dto.SportWarmupStateRequest): Response<WorkoutAckDto>

    @GET("workouts/order")
    suspend fun dayOrders(): Response<com.kairos.app.data.remote.dto.DayOrdersDto>

    @POST("workouts/order")
    suspend fun saveDayOrder(@Body body: com.kairos.app.data.remote.dto.DayOrderRequest): Response<com.kairos.app.data.remote.dto.DayOrdersDto>

    @POST("workouts/plan/scheme")
    suspend fun setPlanScheme(@Body body: com.kairos.app.data.remote.dto.PlanSchemeRequest): Response<WorkoutAckDto>

    @GET("concept2")
    suspend fun concept2Status(): Response<com.kairos.app.data.remote.dto.Concept2StatusDto>

    @DELETE("concept2")
    suspend fun concept2Disconnect(): Response<WorkoutAckDto>

    @POST("concept2/connect")
    suspend fun concept2Connect(@Body body: com.kairos.app.data.remote.dto.Concept2ConnectRequest): Response<com.kairos.app.data.remote.dto.Concept2StatusDto>

    @POST("concept2/sync")
    suspend fun concept2Sync(@Body body: com.kairos.app.data.remote.dto.Concept2SyncRequest): Response<com.kairos.app.data.remote.dto.Concept2DayDto>

    @POST("concept2/undo")
    suspend fun concept2Undo(@Body body: com.kairos.app.data.remote.dto.Concept2UndoRequest): Response<WorkoutAckDto>

    @POST("workouts/suggestion")
    suspend fun answerSuggestion(@Body body: com.kairos.app.data.remote.dto.SuggestionAnswerRequest): Response<WorkoutAckDto>

    @GET("workouts/weekly")
    suspend fun weeklyTraining(): Response<com.kairos.app.data.remote.dto.WeeklyTrainingDto>

    @GET("workouts/progress")
    suspend fun workoutProgress(): Response<WorkoutProgressDto>

    @GET("workouts/pool")
    suspend fun workoutPool(): Response<WorkoutPoolDto>

    @GET("classes/form")
    suspend fun classForm(): Response<com.kairos.app.data.remote.dto.ClassFormDto>

    @POST("classes")
    suspend fun createClass(
        @Body body: com.kairos.app.data.remote.dto.CreateClassRequest,
    ): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @GET("workouts/week")
    suspend fun workoutWeek(): Response<WeekResponse>

    /** Change a confirmed game's effort / minutes (server 0.656+). */
    @POST("workouts/sport-session")
    suspend fun editSportSession(@Body body: com.kairos.app.data.remote.dto.SportSessionEditRequest): Response<com.kairos.app.data.remote.dto.WorkoutAckDto>

    /** Go light (server 0.654+): options, apply or undo, today only. */
    @POST("workouts/adjust")
    suspend fun adjustShort(@Body body: com.kairos.app.data.remote.dto.AdjustRequest): Response<com.kairos.app.data.remote.dto.ShortAnswerDto>

    /** Family WOD (server 0.679+). */
    @GET("workouts/family-wod")
    suspend fun familyWod(@Query("choices") choices: String? = null): Response<com.kairos.app.data.remote.dto.FamilyWodOverviewDto>

    @POST("workouts/family-wod")
    suspend fun familyWodAction(@Body body: com.kairos.app.data.remote.dto.FamilyWodRequest): Response<com.kairos.app.data.remote.dto.FamilyWodOverviewDto>

    @GET("workouts/pause")
    suspend fun workoutPauses(): Response<com.kairos.app.data.remote.dto.WorkoutPauseListDto>

    @POST("workouts/pause")
    suspend fun setWorkoutPause(@Body body: com.kairos.app.data.remote.dto.WorkoutPauseRequest): Response<com.kairos.app.data.remote.dto.WorkoutPauseListDto>

    @POST("workouts/sore")
    suspend fun setSore(@Body body: com.kairos.app.data.remote.dto.SoreRequest): Response<com.kairos.app.data.remote.dto.SoreListDto>

    @POST("workouts/adjust")
    suspend fun adjustPreview(@Body body: com.kairos.app.data.remote.dto.AdjustRequest): Response<com.kairos.app.data.remote.dto.AdjustPreviewDto>

    @POST("workouts/adjust")
    suspend fun adjust(@Body body: com.kairos.app.data.remote.dto.AdjustRequest): Response<com.kairos.app.data.remote.dto.WorkoutAckDto>

    /** One 8-day page of the week strip (server 0.651+): 0 = up to today. */
    @GET("workouts/strip")
    suspend fun workoutStrip(@Query("page") page: Int): Response<com.kairos.app.data.remote.dto.WorkoutStripDto>

    @GET("workouts/browse")
    suspend fun workoutBrowse(): Response<BrowseResponse>

    @GET("workouts/builder")
    suspend fun workoutBuilder(): Response<com.kairos.app.data.remote.dto.WorkoutBuilderDto>

    @POST("workouts/personal")
    suspend fun createPersonalWorkout(@Body body: com.kairos.app.data.remote.dto.CreatePersonalWorkoutRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("workouts/personal/update")
    suspend fun updatePersonalWorkout(@Body body: com.kairos.app.data.remote.dto.UpdatePersonalWorkoutRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("workouts/personal/share")
    suspend fun shareWorkout(@Body body: com.kairos.app.data.remote.dto.ShareWorkoutRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("workouts/personal/delete")
    suspend fun deletePersonalWorkout(@Body body: com.kairos.app.data.remote.dto.WorkoutIdRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("workouts/movement")
    suspend fun addMovement(@Body body: com.kairos.app.data.remote.dto.AddMovementRequest): Response<com.kairos.app.data.remote.dto.AddMovementResponse>

    @POST("workouts/movement/rename")
    suspend fun renameMovement(@Body body: com.kairos.app.data.remote.dto.RenameMovementRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("workouts/movement/delete")
    suspend fun deleteMovement(@Body body: com.kairos.app.data.remote.dto.MovementIdRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("workouts/plan/start")
    suspend fun setWeeklyStart(@Body body: com.kairos.app.data.remote.dto.AnchorRequest): Response<TaskStatusDto>

    @POST("workouts/plan/start")
    suspend fun setWeeklyEnd(@Body body: com.kairos.app.data.remote.dto.PlanEndRequest): Response<TaskStatusDto>

    @POST("workouts/plan/active")
    suspend fun setWeeklyActive(@Body body: com.kairos.app.data.remote.dto.WeeklyActiveRequest): Response<TaskStatusDto>

    @GET("workouts/plan")
    suspend fun workoutPlan(): Response<PlanResponse>

    @POST("workouts/plan/rest")
    suspend fun planRest(@Body body: PlanRestRequest): Response<TaskStatusDto>

    @POST("workouts/plan/copy")
    suspend fun planCopy(@Body body: PlanCopyRequest): Response<TaskStatusDto>

    @POST("workouts/plan/{id}/remove")
    suspend fun planRemove(@Path("id") id: String): Response<DeleteAckDto>

    @GET("workouts/plan/options")
    suspend fun planOptions(): Response<PlanOptionsDto>

    @POST("workouts/plan/add-pool")
    suspend fun planAddPool(@Body body: AddPoolRequest): Response<TaskStatusDto>

    @POST("workouts/plan/add-hiit")
    suspend fun planAddHiit(@Body body: AddHiitRequest): Response<TaskStatusDto>

    @GET("workouts/rotation")
    suspend fun rotation(): Response<RotationDto>

    @POST("workouts/rotation/start")
    suspend fun rotationStart(): Response<TaskStatusDto>

    @POST("workouts/rotation/stop")
    suspend fun rotationStop(): Response<TaskStatusDto>

    @POST("workouts/rotation/rest-days")
    suspend fun rotationRestDays(@Body body: RestDaysRequest): Response<TaskStatusDto>

    @POST("workouts/rotation/add-slot")
    suspend fun rotationAddSlot(@Body body: AddSlotRequest): Response<TaskStatusDto>

    @POST("workouts/rotation/remove-slot")
    suspend fun rotationRemoveSlot(@Body body: SlotIdRequest): Response<TaskStatusDto>

    @POST("workouts/rotation/move-slot")
    suspend fun rotationMoveSlot(@Body body: MoveSlotRequest): Response<TaskStatusDto>

    @POST("workouts/rotation/anchor")
    suspend fun rotationSetAnchor(@Body body: com.kairos.app.data.remote.dto.AnchorRequest): Response<TaskStatusDto>

    @POST("workouts/log-custom")
    suspend fun logCustom(@Body body: CustomLogRequest): Response<WorkoutAckDto>

    @POST("workouts/sessions/{id}/delete")
    suspend fun deleteWorkoutSession(@Path("id") id: String): Response<DeleteAckDto>

    @GET("reading")
    suspend fun reading(): Response<ReadingDto>

    @GET("game-time")
    suspend fun gameTime(): Response<com.kairos.app.data.remote.dto.GameTimeResponseDto>

    /** One person's week, `offset` weeks back (server 0.904+). */
    @GET("game-time/week")
    suspend fun gameWeek(
        @Query("userId") userId: String,
        @Query("offset") offset: Int,
    ): Response<com.kairos.app.data.remote.dto.GameWeekResponseDto>

    @GET("hockey")
    suspend fun hockey(): Response<com.kairos.app.data.remote.dto.HockeyDto>

    /** Under auth/ so it's never put on the offline queue (it carries passwords). */
    @POST("auth/password")
    suspend fun changePassword(
        @Body body: com.kairos.app.data.remote.dto.ChangePasswordRequest,
    ): Response<com.kairos.app.data.remote.dto.ChangePasswordResultDto>

    @GET("nav")
    suspend fun nav(): Response<com.kairos.app.data.remote.dto.NavDto>

    @GET("scoring/guide")
    suspend fun scoringGuide(): Response<com.kairos.app.data.remote.dto.ScoringGuideDto>

    @GET("notify/prefs")
    suspend fun notifyPrefs(): Response<com.kairos.app.data.remote.dto.NotifyPrefsResponse>

    @POST("notify/prefs")
    suspend fun saveNotifyPrefs(
        @Body body: com.kairos.app.data.remote.dto.NotifyPrefsRequest,
    ): Response<com.kairos.app.data.remote.dto.NotifyPrefsSavedDto>

    @POST("places/web")
    suspend fun placesWeb(
        @Body body: com.kairos.app.data.remote.dto.PlacesWebRequest,
    ): Response<com.kairos.app.data.remote.dto.PlacesWebDto>

    @GET("push/config")
    suspend fun pushConfig(): Response<com.kairos.app.data.remote.dto.PushConfigDto>

    @POST("push/token")
    suspend fun pushToken(
        @Body body: com.kairos.app.data.remote.dto.PushTokenRequest,
    ): Response<com.kairos.app.data.remote.dto.PushAckDto>

    /** acks=1 (server 0.876.13+): unconfirmed ones come again after 2 minutes. */
    @GET("push/inbox")
    suspend fun pushInbox(@Query("acks") acks: Int = 1): Response<com.kairos.app.data.remote.dto.PushInboxDto>

    /** The notifications this phone showed (server 0.876.13+). */
    @POST("push/inbox")
    suspend fun ackPushInbox(@Body body: com.kairos.app.data.remote.dto.PushAckRequest): Response<okhttp3.ResponseBody>

    @POST("hockey/prefs")
    suspend fun saveHockeyPrefs(
        @Body body: com.kairos.app.data.remote.dto.HockeyPrefsRequest,
    ): Response<com.kairos.app.data.remote.dto.HockeyPrefsAckDto>

    @POST("reading/plan")
    suspend fun createReadingPlan(@Body body: PersonalPlanRequest): Response<TaskStatusDto>

    @POST("reading/plan/preview")
    suspend fun previewReadingPlan(@Body body: PersonalPlanRequest): Response<com.kairos.app.data.remote.dto.PlanPreviewDto>

    @POST("reading/plan/delete")
    suspend fun deleteReadingPlan(): Response<TaskStatusDto>

    @GET("reading/tracker")
    suspend fun readingTracker(@Query("scope") scope: String): Response<com.kairos.app.data.remote.dto.TrackerDto>

    @POST("reading/tracker")
    suspend fun readingTrackerAction(
        @Body body: com.kairos.app.data.remote.dto.TrackerActionRequest,
    ): Response<com.kairos.app.data.remote.dto.TrackerDto>

    @GET("reading/library")
    suspend fun readingLibrary(): Response<com.kairos.app.data.remote.dto.LibraryDto>

    @POST("reading/library")
    suspend fun previewLibraryPlan(
        @Body body: com.kairos.app.data.remote.dto.LibraryStartRequest,
    ): Response<com.kairos.app.data.remote.dto.LibraryPreviewDto>

    @POST("reading/library")
    suspend fun startLibraryPlan(
        @Body body: com.kairos.app.data.remote.dto.LibraryStartRequest,
    ): Response<com.kairos.app.data.remote.dto.LibraryStartedDto>

    @POST("reading/log")
    suspend fun logReading(
        @Body body: com.kairos.app.data.remote.dto.LogReadingRequest,
    ): Response<com.kairos.app.data.remote.dto.TrackerDto>

    @POST("reading/plan/add")
    suspend fun addReadings(
        @Body body: com.kairos.app.data.remote.dto.AddReadingsRequest,
    ): Response<com.kairos.app.data.remote.dto.AddReadingsDto>

    @POST("reading/plan/import")
    suspend fun importReadingPlan(
        @Body body: com.kairos.app.data.remote.dto.ImportPlanRequest,
    ): Response<com.kairos.app.data.remote.dto.ImportPlanDto>

    @GET("reading/plan/export")
    suspend fun exportReadingPlan(@Query("scope") scope: String): Response<com.kairos.app.data.remote.dto.ExportPlanDto>

    @POST("reading/mark")
    suspend fun markReading(@Body body: MarkReadingRequest): Response<TaskStatusDto>

    /** Today's reading (server 0.829+): family plan and own plan, with missed days. */
    @GET("reading/today")
    suspend fun readingToday(): Response<com.kairos.app.data.remote.dto.ReadingTodayDto>

    @POST("reading/books")
    suspend fun saveReadingBook(@Body body: SaveBookRequest): Response<TaskStatusDto>

    @POST("reading/books/bulk")
    suspend fun saveReadingBooks(@Body body: SaveBooksRequest): Response<TaskStatusDto>

    @GET("chores")
    suspend fun chores(): Response<ChoresDto>

    @GET("calendar")
    suspend fun calendar(
        @Query("view") view: String?,
        @Query("date") date: String?,
    ): Response<CalendarDto>

    @POST("calendar/prefs")
    suspend fun saveCalendarPrefs(@Body body: CalendarPrefsRequest): Response<TaskStatusDto>

    @POST("calendar/subscribed-reminders")
    suspend fun subscribedReminders(
        @Body body: com.kairos.app.data.remote.dto.SubscribedRemindersRequest,
    ): Response<TaskStatusDto>

    @POST("calendar/event")
    suspend fun createEvent(@Body body: CreateEventRequest): Response<TaskStatusDto>

    @POST("calendar/event/delete")
    suspend fun deleteEvent(@Body body: DeleteEventRequest): Response<TaskStatusDto>

    @POST("calendar/event/update")
    suspend fun updateEvent(@Body body: UpdateEventRequest): Response<TaskStatusDto>

    @POST("chores/claim")
    suspend fun claimChore(@Body body: ClaimChoreRequest): Response<TaskStatusDto>

    @POST("chores/claim-complete")
    suspend fun claimAndCompleteChore(@Body body: ClaimChoreRequest): Response<TaskStatusDto>

    @POST("chores/release")
    suspend fun releaseChore(@Body body: com.kairos.app.data.remote.dto.ReleaseChoreRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("workouts/time")
    suspend fun setWorkoutTime(@Body body: com.kairos.app.data.remote.dto.WorkoutTimeRequest): Response<com.kairos.app.data.remote.dto.WorkoutTimeDto>

    @GET("workouts/usual-times")
    suspend fun usualTimes(): Response<com.kairos.app.data.remote.dto.UsualTimesDto>

    @POST("workouts/usual-times")
    suspend fun setUsualTimes(@Body body: com.kairos.app.data.remote.dto.UsualTimesDto): Response<com.kairos.app.data.remote.dto.UsualTimesDto>

    @POST("sport/confirm")
    suspend fun sportConfirm(@Body body: com.kairos.app.data.remote.dto.SportAnswerRequest): Response<Unit>

    @POST("school/class-prompt")
    suspend fun answerClassPrompt(@Body body: com.kairos.app.data.remote.dto.ClassPromptAnswer): Response<Unit>

    @POST("sport/playing")
    suspend fun sportPlaying(@Body body: com.kairos.app.data.remote.dto.SportPlayingRequest): Response<Unit>

    @POST("sport/decline")
    suspend fun sportDecline(@Body body: com.kairos.app.data.remote.dto.SportAnswerRequest): Response<Unit>

    @POST("chores/always-open")
    suspend fun completeAlwaysOpen(@Body body: AlwaysOpenRequest): Response<TaskStatusDto>

    @POST("school/add-to-today")
    suspend fun addSchoolToToday(@Body body: com.kairos.app.data.remote.dto.AddToTodayRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @GET("devices")
    suspend fun devices(): Response<DevicesResponse>

    @POST("devices/{id}/revoke")
    suspend fun revokeDevice(@Path("id") id: String): Response<RevokeDeviceResponse>

    @GET("money")
    suspend fun money(@Query("user") user: String? = null): Response<com.kairos.app.data.remote.dto.MoneyDto>

    @POST("money/entry")
    suspend fun addMoneyEntry(@Body body: com.kairos.app.data.remote.dto.AddMoneyRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("money/rewards/approve-month")
    suspend fun approveRewardMonth(@Body body: com.kairos.app.data.remote.dto.RewardApproveMonthRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("money/rewards/approve-base")
    suspend fun approveRewardBase(@Body body: com.kairos.app.data.remote.dto.RewardApproveBaseRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("money/approve")
    suspend fun approveMoney(@Body body: com.kairos.app.data.remote.dto.MoneyIdRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("money/unapprove")
    suspend fun unapproveMoney(@Body body: com.kairos.app.data.remote.dto.MoneyIdRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("money/approve-all")
    suspend fun approveAllMoney(): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("money/update")
    suspend fun updateMoney(@Body body: com.kairos.app.data.remote.dto.UpdateMoneyRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("money/delete")
    suspend fun deleteMoney(@Body body: com.kairos.app.data.remote.dto.MoneyIdRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("money/starting")
    suspend fun setStartingFunds(@Body body: com.kairos.app.data.remote.dto.StartingFundsRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @GET("books")
    suspend fun books(): Response<com.kairos.app.data.remote.dto.BooksDto>

    @GET("books/goals")
    suspend fun readingGoals(): Response<com.kairos.app.data.remote.dto.ReadingGoalsResponse>

    @GET("settings/reading-reminder")
    suspend fun readingReminder(): Response<com.kairos.app.data.remote.dto.ReadingReminderDto>

    @POST("settings/reading-reminder")
    suspend fun setReadingReminder(@Body body: com.kairos.app.data.remote.dto.SetReadingReminderRequest): Response<com.kairos.app.data.remote.dto.ReadingReminderDto>

    @POST("books/add")
    suspend fun addBook(@Body body: com.kairos.app.data.remote.dto.AddBookRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("books/log")
    suspend fun logBook(@Body body: com.kairos.app.data.remote.dto.LogBookRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("books/update")
    suspend fun updateBook(@Body body: com.kairos.app.data.remote.dto.UpdateBookRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("books/finish")
    suspend fun finishBook(@Body body: com.kairos.app.data.remote.dto.BookFinishRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("books/shelf")
    suspend fun shelfBook(@Body body: com.kairos.app.data.remote.dto.BookShelfRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("books/delete")
    suspend fun deleteBook(@Body body: com.kairos.app.data.remote.dto.BookIdRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    // ---- Groceries ----
    @GET("groceries")
    suspend fun groceries(): Response<com.kairos.app.data.remote.dto.GroceriesDto>

    @POST("groceries/add")
    suspend fun addGrocery(@Body body: com.kairos.app.data.remote.dto.AddGroceryRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("groceries/add-catalog")
    suspend fun addGroceryFromCatalog(@Body body: com.kairos.app.data.remote.dto.AddCatalogRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("groceries/remove")
    suspend fun removeGrocery(@Body body: com.kairos.app.data.remote.dto.GroceryIdRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("groceries/purchased")
    suspend fun setGroceryPurchased(@Body body: com.kairos.app.data.remote.dto.GroceryPurchasedRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("groceries/trip/start")
    suspend fun startGroceryTrip(@Body body: com.kairos.app.data.remote.dto.StartTripRequest): Response<com.kairos.app.data.remote.dto.StartTripDto>

    @POST("groceries/trip/complete")
    suspend fun completeGroceryTrip(@Body body: com.kairos.app.data.remote.dto.CompleteTripRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("groceries/move")
    suspend fun moveGrocery(@Body body: com.kairos.app.data.remote.dto.MoveGroceryRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("groceries/quantity")
    suspend fun setGroceryQuantity(@Body body: com.kairos.app.data.remote.dto.GroceryQuantityRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @GET("characters")
    suspend fun character(): Response<com.kairos.app.data.remote.dto.CharacterDto>

    @POST("characters/activate")
    suspend fun activateCompanion(
        @Body body: com.kairos.app.data.remote.dto.ActivateCompanionRequest,
    ): Response<com.kairos.app.data.remote.dto.ActivateResultDto>

    @POST("characters/hatch")
    suspend fun hatchCompanion(@Body body: com.kairos.app.data.remote.dto.HatchRequest): Response<com.kairos.app.data.remote.dto.HatchResultDto>

    @POST("me/avatar/companion")
    suspend fun setCompanionAvatar(
        @Body body: com.kairos.app.data.remote.dto.CompanionAvatarRequest,
    ): Response<com.kairos.app.data.remote.dto.CompanionAvatarAckDto>

    @GET("characters/collection")
    suspend fun collection(): Response<com.kairos.app.data.remote.dto.CollectionDto>

    @GET("coop")
    suspend fun coop(): Response<com.kairos.app.data.remote.dto.CoopDto>

    /** The garage's length for a shuttle carry, a parent only (server 0.734+). */
    @POST("workouts/garage")
    suspend fun setGarage(@Body body: com.kairos.app.data.remote.dto.GarageRequest): Response<com.kairos.app.data.remote.dto.GarageAckDto>

    /** Summary: the family goal and the completion grid (server 0.733+). */
    @GET("summary")
    suspend fun summary(
        @Query("view") view: String,
        @Query("at") at: String?,
        @Query("f") filter: String,
        /** "0": skip the family goal, the slow part (server 0.740+). */
        @Query("goal") goal: String? = null,
    ): Response<com.kairos.app.data.remote.dto.SummaryDto>

    /** A person's day log from the grid (server 0.733+). */
    @GET("summary/day")
    suspend fun summaryDay(
        @Query("userId") userId: String,
        @Query("date") date: String,
    ): Response<com.kairos.app.data.remote.dto.DayLogDto>

    @POST("coop/propose")
    suspend fun proposeCoop(@Body body: com.kairos.app.data.remote.dto.ProposeCoopRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("coop/vote")
    suspend fun voteCoop(@Body body: com.kairos.app.data.remote.dto.CoopProposalIdRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("coop/select")
    suspend fun selectCoop(@Body body: com.kairos.app.data.remote.dto.CoopProposalIdRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("coop/grant")
    suspend fun grantCoop(@Body body: com.kairos.app.data.remote.dto.CoopProposalIdRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("coop/plan")
    suspend fun planCoop(@Body body: com.kairos.app.data.remote.dto.PlanCoopRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("coop/remove")
    suspend fun removeCoop(@Body body: com.kairos.app.data.remote.dto.CoopProposalIdRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    /** Fix a reward's name (server 0.856+). */
    @POST("coop/rename")
    suspend fun renameCoop(@Body body: com.kairos.app.data.remote.dto.CoopRenameRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @GET("school")
    suspend fun school(@Query("term") term: String?): Response<com.kairos.app.data.remote.dto.SchoolDto>

    @POST("school/add")
    suspend fun addSchool(@Body body: com.kairos.app.data.remote.dto.AddSchoolRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("school/delete")
    suspend fun deleteSchool(@Body body: com.kairos.app.data.remote.dto.SchoolTaskIdRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @POST("school/rename")
    suspend fun renameSchool(@Body body: com.kairos.app.data.remote.dto.SchoolRenameRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>

    @GET("tasks")
    suspend fun tasksList(): Response<com.kairos.app.data.remote.dto.TasksListDto>

    @POST("tasks/add")
    suspend fun addTask(@Body body: com.kairos.app.data.remote.dto.AddTaskRequest): Response<com.kairos.app.data.remote.dto.OkStatusDto>
}
