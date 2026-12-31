package com.kairos.app.data.session

import com.kairos.app.data.remote.ApiClient
import com.kairos.app.data.remote.ApiError
import com.kairos.app.data.remote.ApiException
import com.kairos.app.data.remote.ApiService
import com.kairos.app.data.remote.apiCall
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import com.kairos.app.data.remote.dto.DashboardDto
import com.kairos.app.data.remote.dto.LoginRequest
import com.kairos.app.data.remote.dto.PersonDto
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import com.kairos.app.data.remote.dto.ReauthRequest
import com.kairos.app.data.remote.dto.TaskStatusDto
import com.kairos.app.data.remote.dto.WorkoutAckDto
import com.kairos.app.data.remote.dto.WorkoutDateRequest
import retrofit2.Response
import com.kairos.app.data.secure.TokenStore
import com.kairos.app.data.settings.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

/** Top-level app state derived from stored config + token validity. */
sealed interface SessionState {
    data object Loading : SessionState
    /** No server URL configured yet — first launch. */
    data object NeedsSetup : SessionState
    /** Server known, but no valid device token — needs to redeem a code. */
    data object NeedsEnroll : SessionState
    /** Device still enrolled, but the account password changed — re-enter it. */
    data class NeedsReauth(val person: PersonDto?) : SessionState
    /** Enrolled but logged out — locked to [person]. Username + password (theirs)
     *  gets back in; no new code. A blank phone can't reach this state. */
    data class Locked(val person: PersonDto) : SessionState
    /** Enrolled, but the server rejected this device's token. The token is KEPT
     *  (never destroyed automatically): a later successful validation silently
     *  restores the session, and recovery keeps the credential as evidence. Only
     *  a deliberate re-enroll, server change, or forgetDevice() clears it. */
    data class DeviceInvalid(val person: PersonDto?) : SessionState
    /** Enrolled; [person] came from /me. */
    data class Ready(val person: PersonDto) : SessionState
}

/**
 * Owns identity for the whole app: the configured server, the device token, and
 * the enrolled person. It's the single place that decides which top-level graph
 * shows. The OkHttp service is rebuilt only when the base URL changes; token
 * changes are picked up through the in-memory [TokenStore] the interceptor reads.
 */
class SessionRepository(
    private val settings: SettingsStore,
    private val tokens: TokenStore,
    private val appScope: CoroutineScope,
    private val httpCache: okhttp3.Cache? = null,
    private val networkMonitor: com.kairos.app.data.remote.NetworkMonitor? = null,
    private val writeQueue: com.kairos.app.data.remote.WriteQueue? = null,
    /** The phone changed hands (0.643.6): new server, forgotten device, or a
     *  different person enrolled. Stops and clears the last person's
     *  background work (DeviceReset). */
    private val onNewOwner: suspend () -> Unit = {},
    /** Logged out or back in (0.643.6): the widget empties while locked and
     *  fills again on unlock. */
    private val onLockChanged: () -> Unit = {},
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val _state = MutableStateFlow<SessionState>(SessionState.Loading)
    val state: StateFlow<SessionState> = _state.asStateFlow()

    /** The last person cached from /me, decoded, or null. Used to show a friendly
     *  "reconnect" screen when the device token is rejected without losing who was
     *  enrolled. */
    private suspend fun cachedPerson(): PersonDto? =
        settings.currentCachedPerson()
            ?.let { runCatching { json.decodeFromString<PersonDto>(it) }.getOrNull() }

    /** Fires when a task changes outside the on-screen flow (e.g. completed from a
     *  notification), so an open Home/Tasks screen can refresh instead of showing
     *  a stale checkbox until a manual reload. */
    private val _tasksChanged = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val tasksChanged: SharedFlow<Unit> = _tasksChanged.asSharedFlow()

    /** Raw configured origin (no /api/v1), for resolving avatar URLs later. */
    @Volatile
    var baseUrlRaw: String? = null
        private set

    private var service: ApiService? = null

    init {
        appScope.launch { bootstrap() }
    }

    private fun rebuildService(rawBase: String) {
        baseUrlRaw = rawBase
        service = ApiClient.create(rawBase, httpCache, networkMonitor, writeQueue) { tokens.current() }
    }

    /** Decide the start destination on launch. */
    /** Persist why an enrolled phone lost its session, so the next occurrence is
     *  diagnosable instead of a mystery. Safe metadata only — never the token. */
    private suspend fun noteEnrollLoss(reason: String) {
        runCatching {
            settings.setEnrollLossReason(
                "$reason · v${com.kairos.app.BuildConfig.VERSION_NAME} · ${java.util.Date()}",
            )
        }
    }

    suspend fun bootstrap() {
        val url = settings.currentBaseUrl()
        if (url.isNullOrBlank()) {
            _state.value = SessionState.NeedsSetup
            return
        }
        val hadBlob = tokens.blobExists()
        val token = tokens.load()
        if (token.isNullOrBlank()) {
            noteEnrollLoss(
                if (hadBlob) "decrypt_failed@boot keyAlias=${com.kairos.app.data.secure.TokenCrypto.aliasExists()}"
                else "no_token@boot",
            )
            _state.value = SessionState.NeedsEnroll
            return
        }
        // Build the authenticated service only AFTER the token is loaded, so a
        // concurrent background call (e.g. the notification worker at cold start)
        // can never race a window where the service exists but the token is null.
        rebuildService(url)
        // Logged out on this (still-enrolled) phone: resume to the lock screen.
        settings.currentLockedPerson()?.let { js ->
            runCatching { json.decodeFromString<PersonDto>(js) }.getOrNull()?.let {
                _state.value = SessionState.Locked(it)
                return
            }
        }
        // Validate the stored token by fetching the person. A real auth failure
        // clears the token; a transient failure (server restarting, no network)
        // must NOT look like a lost enrollment, so retry a few times and then
        // resume from the last known person instead of showing "set up this
        // phone".
        repeat(3) { attempt ->
            try {
                val person = apiCall { service!!.me() }
                settings.setCachedPerson(json.encodeToString(person))
                _state.value = SessionState.Ready(person)
                return
            } catch (e: ApiException) {
                when (e.error) {
                    is ApiError.ReauthRequired -> {
                        // Device still enrolled; the password changed. Keep the token.
                        _state.value = SessionState.NeedsReauth(null)
                        return
                    }
                    is ApiError.Unauthenticated -> {
                        // The stored token was rejected. DON'T destroy it: keep it so
                        // a later boot can silently restore the session if this was a
                        // transient/false rejection, and so recovery has the credential
                        // as evidence. Surface a distinct "reconnect" state instead of
                        // a blank re-enroll.
                        noteEnrollLoss("server_unauthenticated@boot")
                        _state.value = SessionState.DeviceInvalid(cachedPerson())
                        return
                    }
                    else -> if (attempt < 2) delay(800)
                }
            }
        }
        // Transient failure persisted, but the token is intact and the device is
        // still enrolled. Resume the last known person (data revalidates on the
        // next call); if we never cached one, ask for the password rather than
        // forcing a whole re-enrollment.
        val cached = settings.currentCachedPerson()
            ?.let { runCatching { json.decodeFromString<PersonDto>(it) }.getOrNull() }
        _state.value =
            if (cached != null) SessionState.Ready(cached)
            else SessionState.NeedsReauth(null)
    }

    suspend fun loadNotifMeta(): com.kairos.app.data.remote.dto.NotifMetaDto =
        runAuthed { requireService().notifMeta() }

    suspend fun listSavedAddresses(): com.kairos.app.data.remote.dto.AddressesResponse =
        runAuthed { requireService().addresses() }

    suspend fun loadEventNames(): List<String> =
        runAuthed(clearOnUnauth = false) { requireService().eventNames() }.names

    suspend fun submitAddress(
        name: String,
        address: String,
        navByName: Boolean,
        force: Boolean,
    ): com.kairos.app.data.remote.dto.SubmitAddressResponse =
        runAuthed { requireService().submitAddress(com.kairos.app.data.remote.dto.SubmitAddressRequest(name, address, navByName, force)) }

    /** Background notification poll — non-nuking: a 401 here (e.g. at boot before
     *  the token is loaded) must not de-enroll the phone. */
    suspend fun loadUpcoming(): com.kairos.app.data.remote.dto.UpcomingDto =
        runAuthed(clearOnUnauth = false) { requireService().upcoming() }

    suspend fun loadClassForm(): com.kairos.app.data.remote.dto.ClassFormDto =
        runAuthed { requireService().classForm() }

    suspend fun createClass(body: com.kairos.app.data.remote.dto.CreateClassRequest) {
        runAuthed { requireService().createClass(body) }
    }

    /** Set my color (ring + calendar + everywhere it's used). Syncs to the web. */
    /** This person's birthday (YYYY-MM-DD), or null when not set. */
    suspend fun loadMyBirthday(): String? =
        runAuthed { requireService().myBirthday() }.birthday

    /** Set or clear (null) this person's birthday; returns what was saved. The
     *  server checks it's a real date from 1900 on and not in the future. */
    suspend fun setMyBirthday(iso: String?): String? =
        runAuthed { requireService().setMyBirthday(com.kairos.app.data.remote.dto.BirthdayDto(iso)) }.birthday

    suspend fun setMyColor(color: String) {
        runAuthed { requireService().setColor(com.kairos.app.data.remote.dto.ColorRequest(color)) }
    }

    /** Upload a new avatar photo and/or re-frame it. Pass null bytes to only
     *  re-frame the existing photo. Syncs to the web. */
    suspend fun setAvatar(imageBytes: ByteArray?, mime: String?, position: String) {
        val posBody = position.toRequestBody("text/plain".toMediaType())
        val part = if (imageBytes != null && mime != null) {
            val ext = when (mime) {
                "image/png" -> "png"; "image/webp" -> "webp"; "image/gif" -> "gif"; else -> "jpg"
            }
            okhttp3.MultipartBody.Part.createFormData(
                "image", "avatar.$ext", imageBytes.toRequestBody(mime.toMediaType()),
            )
        } else {
            null
        }
        runAuthed { requireService().setAvatar(part, posBody) }
    }

    /** Re-fetch the enrolled person after a profile change so the drawer + ring
     *  reflect it. No-op if we're not in the Ready state or offline. */
    suspend fun refreshPerson() {
        val svc = service ?: return
        try {
            val person = apiCall { svc.me() }
            if (_state.value is SessionState.Ready) _state.value = SessionState.Ready(person)
        } catch (_: ApiException) {
        }
    }

    /** Validate a candidate server with the /meta handshake, and adopt it on
     *  success. Throws [ApiException] if it can't be reached or is too new. */
    suspend fun configureServer(rawBase: String) {
        val candidate = ApiClient.create(rawBase, httpCache, networkMonitor, writeQueue) { tokens.current() }
        val meta = apiCall { candidate.meta() }
        if (meta.minClient > CLIENT_BUILD) {
            throw ApiException(
                ApiError.Conflict("This server needs a newer app (build ${meta.minClient})."),
            )
        }
        settings.setBaseUrl(rawBase)
        rebuildService(rawBase)
        clearOfflineWrites() // writes queued against the old server must not replay here
        settings.clearLockedPerson()
        runCatching { onNewOwner() }
        _state.value = SessionState.NeedsEnroll
    }

    /** Verify a password and hold the returned proof for the code step. */
    /** Ask the server to email a password-reset link. Always succeeds quietly —
     *  the server reveals nothing about whether the account exists. Needs the
     *  server configured. */
    suspend fun requestReset(identifier: String) {
        val svc = requireService()
        apiCall { svc.forgot(com.kairos.app.data.remote.dto.ForgotRequest(identifier.trim())) }
    }

    /** Whether a join token is valid, and if the account already has a password. */
    suspend fun joinCheck(token: String): com.kairos.app.data.remote.dto.JoinCheckResponse {
        val svc = requireService()
        return apiCall { svc.joinCheck(com.kairos.app.data.remote.dto.JoinCheckRequest(token.trim())) }
    }

    /** Redeem a join token: set/confirm the password and enroll this phone in one
     *  step, then go Ready. The unified onboarding path. */
    /** Self-service recovery: verify the account's own password server-side; on
     *  success the server emails a one-time join code, which the phone then
     *  redeems via [join]. Needs both the password and the account's email. */
    suspend fun startRecovery(identifier: String, password: String) {
        apiCall {
            requireService().recover(
                com.kairos.app.data.remote.dto.LoginRequest(identifier.trim(), password),
            )
        }
    }

    suspend fun join(token: String, password: String, deviceName: String?) {
        val svc = requireService()
        val before = cachedPerson()?.id
        val res = apiCall {
            svc.join(
                com.kairos.app.data.remote.dto.JoinRequest(
                    token = token.trim(),
                    password = password,
                    deviceName = deviceName?.trim(),
                ),
            )
        }
        tokens.save(res.token)
        runCatching { httpCache?.evictAll() }
        clearOfflineWrites()
        settings.clearLockedPerson()
        // Someone else now (0.643.6): the last person's sharing, trip and
        // reminders stop. The same person re-enrolling keeps theirs.
        if (before != null && before != res.person.id) runCatching { onNewOwner() }
        _state.value = SessionState.Ready(res.person)
    }

    /** Sign out: best-effort server revoke, then wipe the local token. */
    /** "Log out" = lock, not un-enroll. Keep the device token (the phone stays
     *  enrolled) and remember who it's locked to, so getting back in needs only
     *  their username + password — no new code. A parent revoking the device in
     *  admin is the real removal, which forces a fresh code. */
    suspend fun signOut() {
        val person = (_state.value as? SessionState.Ready)?.person
        if (person != null) {
            settings.setLockedPerson(json.encodeToString(person))
            runCatching { httpCache?.evictAll() } // don't leave rendered data behind the lock
            _state.value = SessionState.Locked(person)
            // The home-screen widget too (0.643.6): it empties while locked.
            runCatching { onLockChanged() }
        } else {
            // No known person to lock to (unexpected state). NEVER revoke the
            // device or clear the token here — logout must only ever LOCK, so a
            // UI/state race can't turn "log out" into "unenroll this phone".
            // Resume from a cached person if we have one; otherwise drop to the
            // password/unlock screen with the enrollment fully intact.
            val cached = settings.currentCachedPerson()
                ?.let { runCatching { json.decodeFromString<PersonDto>(it) }.getOrNull() }
            runCatching { httpCache?.evictAll() }
            if (cached != null) {
                settings.setLockedPerson(json.encodeToString(cached))
                _state.value = SessionState.Locked(cached)
            } else {
                _state.value = SessionState.NeedsReauth(null)
            }
        }
    }

    /** Unlock a logged-out phone with the enrolled person's own username +
     *  password. Rejects a different account, so the phone stays theirs. */
    suspend fun unlock(identifier: String, password: String) {
        val svc = requireService()
        val res = apiCall { svc.login(LoginRequest(identifier.trim(), password)) }
        val p = res.person ?: throw ApiException(ApiError.Unknown("Couldn't sign in."))
        val locked = (_state.value as? SessionState.Locked)?.person
        if (locked != null && p.id != locked.id) {
            throw ApiException(
                ApiError.Forbidden(
                    "This phone is set up for ${locked.name}. Sign in with that " +
                        "account, or ask a parent for a new code.",
                ),
            )
        }
        settings.clearLockedPerson()
        _state.value = SessionState.Ready(p)
        runCatching { onLockChanged() }
    }

    /** Change server entirely: revoke where possible, drop the token, and go
     *  back to setup so the user re-enrolls against the new host. */
    suspend fun changeServer() {
        val svc = service
        if (svc != null) {
            runCatching { apiCall { svc.revoke() } }
        }
        tokens.clear()
        clearOfflineWrites()
        runCatching { httpCache?.evictAll() }
        settings.clearBaseUrl()
        settings.clearLockedPerson()
        service = null
        baseUrlRaw = null
        runCatching { onNewOwner() }
        _state.value = SessionState.NeedsSetup
    }

    /** Deliberately forget this device's stored credential and return to
     *  enrollment. This is the user explicitly choosing to start over from a
     *  DeviceInvalid screen; it is the only automatic-free path (besides a server
     *  change or a fresh enroll, which replaces the token) that destroys the
     *  token. */
    suspend fun forgetDevice() {
        tokens.clear()
        clearOfflineWrites()
        runCatching { httpCache?.evictAll() }
        settings.clearLockedPerson()
        runCatching { onNewOwner() }
        _state.value = SessionState.NeedsEnroll
    }

    /** Load the day. A 401 here means the token died server-side, so we drop it
     *  and fall back to enrollment; the error is rethrown for the caller too. */
    suspend fun setWorkoutTime(date: String, time: Int?): com.kairos.app.data.remote.dto.WorkoutTimeDto =
        runAuthed { requireService().setWorkoutTime(com.kairos.app.data.remote.dto.WorkoutTimeRequest(date = date, time = time)) }

    suspend fun usualTimes(): List<Int?> = runAuthed { requireService().usualTimes() }.times

    suspend fun setUsualTimes(times: List<Int?>): List<Int?> =
        runAuthed { requireService().setUsualTimes(com.kairos.app.data.remote.dto.UsualTimesDto(times = times)) }.times

    suspend fun sportConfirm(eventId: String, dateISO: String?) {
        runAuthed { requireService().sportConfirm(com.kairos.app.data.remote.dto.SportAnswerRequest(eventId, dateISO)) }
    }

    suspend fun answerClassPrompt(body: com.kairos.app.data.remote.dto.ClassPromptAnswer) {
        runAuthed { requireService().answerClassPrompt(body) }
    }

    suspend fun sportDecline(eventId: String, dateISO: String?) {
        runAuthed { requireService().sportDecline(com.kairos.app.data.remote.dto.SportAnswerRequest(eventId, dateISO)) }
    }

    /** Playing / Not playing on a sport game (server 0.920+; any sport event, before or after, 0.922+). */
    suspend fun sportPlaying(eventId: String, dateISO: String, playing: Boolean, userId: String?) {
        runAuthed { requireService().sportPlaying(com.kairos.app.data.remote.dto.SportPlayingRequest(eventId, dateISO, playing, userId)) }
    }

    suspend fun loadDashboard(date: String? = null): DashboardDto =
        runAuthed { requireService().dashboard(date) }

    suspend fun completeTask(id: String): TaskStatusDto =
        runAuthed { requireService().completeTask(id) }

    /** Complete a task from a notification action, which may run in a freshly
     *  woken process where the service/token aren't primed yet. Rebuilds and
     *  loads what it needs, then completes. Returns true on success. */
    suspend fun completeTaskFromNotification(id: String): Boolean {
        val base = settings.currentBaseUrl() ?: return false
        if (service == null) rebuildService(base)
        if (tokens.current() == null) tokens.load()
        val svc = service ?: return false
        val ok = runCatching { apiCall { svc.completeTask(id) } }.isSuccess
        if (ok) _tasksChanged.tryEmit(Unit)
        return ok
    }

    /** As [completeTaskFromNotification], but tells a refusal (0.643.6): true
     *  done, false worth trying again, null the server said no for good (the
     *  task is gone, already done elsewhere, or not theirs). */
    suspend fun completeTaskFromNotificationOrRefused(id: String): Boolean? {
        val base = settings.currentBaseUrl() ?: return false
        if (service == null) rebuildService(base)
        if (tokens.current() == null) tokens.load()
        val svc = service ?: return false
        val r = runCatching { apiCall { svc.completeTask(id) } }
        if (r.isSuccess) {
            _tasksChanged.tryEmit(Unit)
            return true
        }
        val err = (r.exceptionOrNull() as? com.kairos.app.data.remote.ApiException)?.error
        return if (err is com.kairos.app.data.remote.ApiError.NotFound || err is com.kairos.app.data.remote.ApiError.Forbidden) null else false
    }

    /** Push work (v0.550) can run in a process the app never opened, so like
     *  [completeTaskFromNotification] it primes the service and token itself. */
    private suspend fun backgroundService(): ApiService? {
        val base = settings.currentBaseUrl() ?: return null
        if (service == null) rebuildService(base)
        if (tokens.current() == null) tokens.load()
        if (tokens.current() == null) return null
        return service
    }

    /** Share my location on/off for the family (0.643.7), from a worker:
     *  true = told, false = try again, null = refused (not to retry). */
    suspend fun reportSharingFromBackground(on: Boolean, reason: String): Boolean? {
        val svc = backgroundService() ?: return false
        val r = runCatching { apiCall { svc.appSharing(com.kairos.app.data.remote.dto.AppSharingRequest(on = on, reason = reason)) } }
        if (r.isSuccess) return true
        val err = (r.exceptionOrNull() as? com.kairos.app.data.remote.ApiException)?.error
        return if (err is com.kairos.app.data.remote.ApiError.Forbidden || err is com.kairos.app.data.remote.ApiError.NotFound) null else false
    }

    /** This person's notification choices (server 0.772+), or null offline. */
    suspend fun notifyPrefsFromBackground(): com.kairos.app.data.remote.dto.NotifyPrefsResponse? {
        val svc = backgroundService() ?: return null
        return runCatching { apiCall { svc.notifyPrefs() } }.getOrNull()
    }

    suspend fun saveNotifyPrefs(prefs: com.kairos.app.data.remote.dto.NotifyPrefsDto): com.kairos.app.data.remote.dto.NotifyPrefsDto? {
        val svc = backgroundService() ?: return null
        return runCatching {
            apiCall { svc.saveNotifyPrefs(com.kairos.app.data.remote.dto.NotifyPrefsRequest(prefs = prefs)) }.prefs
        }.getOrNull()
    }

    /** Waiting notifications, or null when the server can't be reached. */
    suspend fun takePushInboxFromBackground(): List<com.kairos.app.data.remote.dto.PushMessageDto>? {
        val svc = backgroundService() ?: return null
        return runCatching { apiCall { svc.pushInbox() }.messages }.getOrNull()
    }

    /** Tell the server these were shown (0.643.5); otherwise they come again. */
    suspend fun ackPushInboxFromBackground(ids: List<String>): Boolean {
        if (ids.isEmpty()) return true
        val svc = backgroundService() ?: return false
        return runCatching { svc.ackPushInbox(com.kairos.app.data.remote.dto.PushAckRequest(ids = ids)).isSuccessful }.getOrDefault(false)
    }

    suspend fun pushConfigFromBackground(): com.kairos.app.data.remote.dto.PushConfigDto? {
        val svc = backgroundService() ?: return null
        return runCatching { apiCall { svc.pushConfig() } }.getOrNull()
    }

    suspend fun registerPushTokenFromBackground(token: String?): Boolean {
        val svc = backgroundService() ?: return false
        return runCatching {
            apiCall { svc.pushToken(com.kairos.app.data.remote.dto.PushTokenRequest(token = token)) }
        }.isSuccess
    }

    /** The home-screen widget's feed. Like [completeTaskFromNotification], it
     *  can run in a process the app never opened, so it primes the service and
     *  token itself. Null when it can't reach the server or isn't signed in. */
    suspend fun loadWidgetFromBackground(scope: String): com.kairos.app.data.remote.dto.WidgetDto? {
        val base = settings.currentBaseUrl() ?: return null
        if (service == null) rebuildService(base)
        if (tokens.current() == null) tokens.load()
        if (tokens.current() == null) return null
        val svc = service ?: return null
        return runCatching { apiCall { svc.widget(scope) } }.getOrNull()
    }

    suspend fun uncompleteTask(id: String): TaskStatusDto =
        runAuthed { requireService().uncompleteTask(id) }

    suspend fun workoutComplete(date: String): WorkoutAckDto =
        runAuthed { requireService().workoutComplete(WorkoutDateRequest(date)) }

    suspend fun workoutUncomplete(date: String): WorkoutAckDto =
        runAuthed { requireService().workoutUncomplete(WorkoutDateRequest(date)) }

    suspend fun workoutRest(date: String): WorkoutAckDto =
        runAuthed { requireService().workoutRest(WorkoutDateRequest(date)) }

    /** Skip or un-skip one planned movement for [date]; "" = the whole plan. */
    /** Skips (or unskips) one program's workout on a day two programs share. */
    /** Pick 5/3/1's 7th week (v0.561): "deload" or "test". */
    suspend fun seventhWeek(programId: String?, kind: String): com.kairos.app.data.remote.dto.SeventhWeekDto =
        runAuthed { requireService().seventhWeek(com.kairos.app.data.remote.dto.SeventhWeekRequest(programId = programId, kind = kind)) }

    suspend fun workoutProgramSkip(date: String, programId: String, skipped: Boolean): WorkoutAckDto =
        runAuthed {
            requireService().workoutProgramSkip(
                com.kairos.app.data.remote.dto.ProgramSkipRequest(date = date, programId = programId, skipped = skipped),
            )
        }

    suspend fun workoutSkip(
        date: String,
        plannedWorkoutId: String,
        poolExerciseId: String,
        skipped: Boolean,
    ): WorkoutAckDto =
        runAuthed {
            requireService().workoutSkip(
                com.kairos.app.data.remote.dto.WorkoutSkipRequest(
                    date = date,
                    plannedWorkoutId = plannedWorkoutId,
                    poolExerciseId = poolExerciseId,
                    skipped = skipped,
                ),
            )
        }

    suspend fun workoutExpire(date: String): WorkoutAckDto =
        runAuthed { requireService().workoutExpire(WorkoutDateRequest(date)) }

    suspend fun loadWorkout(date: String? = null): com.kairos.app.data.remote.dto.WorkoutPlanDto =
        runAuthed { requireService().workoutPlan(date) }

    /** Adjust today, Short on time: estimates and the preview (server 0.658+). */
    suspend fun adjustShort(minutes: Int, picks: List<String>, cardioMin: Int): com.kairos.app.data.remote.dto.ShortAnswerDto =
        runAuthed {
            requireService().adjustShort(
                com.kairos.app.data.remote.dto.AdjustRequest(action = "short", minutes = minutes, picks = picks, cardioMin = cardioMin),
            )
        }

    /** Adjust today: the preview for Low energy ("low"), Sick or Hurt. */
    suspend fun adjustPreview(mode: String, how: String?, area: String?, replace: Boolean? = null): com.kairos.app.data.remote.dto.AdjustPreviewDto =
        runAuthed {
            requireService().adjustPreview(
                com.kairos.app.data.remote.dto.AdjustRequest(action = "preview", mode = mode, how = how, area = area, replace = replace),
            )
        }

    /** Mark an area sore, or better (server 0.675+). Returns the spots now marked. */
    suspend fun setSore(area: String, sore: Boolean): List<com.kairos.app.data.remote.dto.SoreSpotDto> =
        runAuthed { requireService().setSore(com.kairos.app.data.remote.dto.SoreRequest(area = area, sore = sore)) }.sore

    /** The Family WOD section (server 0.679+); with the workouts one can be. */
    suspend fun familyWod(choices: Boolean = false): com.kairos.app.data.remote.dto.FamilyWodOverviewDto =
        runAuthed { requireService().familyWod(choices = if (choices) "1" else null) }

    /** Join or leave, suggest, withdraw; a parent's set, remove or decline. */
    suspend fun familyWodAction(req: com.kairos.app.data.remote.dto.FamilyWodRequest): com.kairos.app.data.remote.dto.FamilyWodOverviewDto =
        runAuthed { requireService().familyWodAction(req) }

    /** Workout pauses now and ahead (server 0.678+). */
    suspend fun workoutPauses(): List<com.kairos.app.data.remote.dto.WorkoutPauseDto> =
        runAuthed { requireService().workoutPauses() }.pauses

    /** A pause from [from] (30 days back on, server 0.876.7+) through [until]. */
    suspend fun startWorkoutPause(reason: String, from: String, until: String): List<com.kairos.app.data.remote.dto.WorkoutPauseDto> =
        runAuthed { requireService().setWorkoutPause(com.kairos.app.data.remote.dto.WorkoutPauseRequest(reason = reason, until = until, from = from)) }.pauses

    suspend fun endWorkoutPause(id: String): List<com.kairos.app.data.remote.dto.WorkoutPauseDto> =
        runAuthed { requireService().setWorkoutPause(com.kairos.app.data.remote.dto.WorkoutPauseRequest(end = id)) }.pauses

    suspend fun editSportSession(sessionId: String, minutes: Int?, effort: String?, hurt: String?) {
        runAuthed {
            requireService().editSportSession(
                com.kairos.app.data.remote.dto.SportSessionEditRequest(sessionId = sessionId, minutes = minutes, effort = effort, hurt = hurt),
            )
        }
    }

    /** Adjust today with [req] (action "apply"), or undo it (null). */
    suspend fun adjust(req: com.kairos.app.data.remote.dto.AdjustRequest?) {
        runAuthed { requireService().adjust(req ?: com.kairos.app.data.remote.dto.AdjustRequest(action = "undo")) }
    }

    suspend fun loadWorkoutStrip(page: Int): com.kairos.app.data.remote.dto.WorkoutStripDto =
        runAuthed { requireService().workoutStrip(page) }

    suspend fun loadWorkoutProgress(): com.kairos.app.data.remote.dto.WorkoutProgressDto =
        runAuthed { requireService().workoutProgress() }

    suspend fun deleteWorkoutSession(id: String) {
        runAuthed { requireService().deleteWorkoutSession(id) }
    }

    suspend fun loadWorkoutPool(): com.kairos.app.data.remote.dto.WorkoutPoolDto =
        runAuthed { requireService().workoutPool() }

    suspend fun loadWeek(): List<com.kairos.app.data.remote.dto.WeeklyActivityDto> =
        runAuthed { requireService().workoutWeek() }.items

    suspend fun loadBrowse(): List<com.kairos.app.data.remote.dto.BrowseWorkoutDto> =
        runAuthed { requireService().workoutBrowse() }.items

    suspend fun loadWorkoutBuilder(): com.kairos.app.data.remote.dto.WorkoutBuilderDto =
        runAuthed { requireService().workoutBuilder() }

    suspend fun createPersonalWorkout(body: com.kairos.app.data.remote.dto.CreatePersonalWorkoutRequest) {
        runAuthed { requireService().createPersonalWorkout(body) }
    }

    suspend fun updatePersonalWorkout(body: com.kairos.app.data.remote.dto.UpdatePersonalWorkoutRequest) {
        runAuthed { requireService().updatePersonalWorkout(body) }
    }

    suspend fun shareWorkout(workoutId: String, targetUserId: String) {
        runAuthed { requireService().shareWorkout(com.kairos.app.data.remote.dto.ShareWorkoutRequest(workoutId, targetUserId)) }
    }

    suspend fun deletePersonalWorkout(workoutId: String) {
        runAuthed { requireService().deletePersonalWorkout(com.kairos.app.data.remote.dto.WorkoutIdRequest(workoutId)) }
    }

    suspend fun addMovement(category: String, name: String): String? =
        runAuthed { requireService().addMovement(com.kairos.app.data.remote.dto.AddMovementRequest(category, name)) }.id

    suspend fun renameMovement(movementId: String, name: String) {
        runAuthed { requireService().renameMovement(com.kairos.app.data.remote.dto.RenameMovementRequest(movementId, name)) }
    }

    suspend fun deleteMovement(movementId: String) {
        runAuthed { requireService().deleteMovement(com.kairos.app.data.remote.dto.MovementIdRequest(movementId)) }
    }

    suspend fun loadPlan(): com.kairos.app.data.remote.dto.PlanResponse =
        runAuthed { requireService().workoutPlan() }
    suspend fun setWeeklyStart(dateISO: String) {
        runAuthed { requireService().setWeeklyStart(com.kairos.app.data.remote.dto.AnchorRequest(dateISO)) }
    }
    /** The weekly plan's last day, or "" for none (server 0.686+). */
    suspend fun setWeeklyEnd(dateISO: String) {
        runAuthed { requireService().setWeeklyEnd(com.kairos.app.data.remote.dto.PlanEndRequest(end = dateISO)) }
    }
    suspend fun setWeeklyActive(active: Boolean) {
        runAuthed { requireService().setWeeklyActive(com.kairos.app.data.remote.dto.WeeklyActiveRequest(active)) }
    }

    suspend fun planMarkRest(day: Int) {
        runAuthed { requireService().planRest(com.kairos.app.data.remote.dto.PlanRestRequest(day)) }
    }

    suspend fun planCopyDay(from: Int, to: Int) {
        runAuthed { requireService().planCopy(com.kairos.app.data.remote.dto.PlanCopyRequest(from, to)) }
    }

    suspend fun planRemove(id: String) {
        runAuthed { requireService().planRemove(id) }
    }

    suspend fun loadPlanOptions(): com.kairos.app.data.remote.dto.PlanOptionsDto =
        runAuthed { requireService().planOptions() }

    suspend fun planAddPool(body: com.kairos.app.data.remote.dto.AddPoolRequest) {
        runAuthed { requireService().planAddPool(body) }
    }

    suspend fun planAddHiit(day: Int, hiitWorkoutId: String) {
        runAuthed { requireService().planAddHiit(com.kairos.app.data.remote.dto.AddHiitRequest(day, hiitWorkoutId)) }
    }

    suspend fun loadRotation(): com.kairos.app.data.remote.dto.RotationDto =
        runAuthed { requireService().rotation() }

    suspend fun rotationStart() { runAuthed { requireService().rotationStart() } }
    suspend fun rotationStop() { runAuthed { requireService().rotationStop() } }
    suspend fun rotationRestDays(mask: Int) {
        runAuthed { requireService().rotationRestDays(com.kairos.app.data.remote.dto.RestDaysRequest(mask)) }
    }
    suspend fun rotationAddSlot(body: com.kairos.app.data.remote.dto.AddSlotRequest) {
        runAuthed { requireService().rotationAddSlot(body) }
    }
    suspend fun rotationRemoveSlot(slotId: String) {
        runAuthed { requireService().rotationRemoveSlot(com.kairos.app.data.remote.dto.SlotIdRequest(slotId)) }
    }
    suspend fun rotationMoveSlot(slotId: String, dir: Int) {
        runAuthed { requireService().rotationMoveSlot(com.kairos.app.data.remote.dto.MoveSlotRequest(slotId, dir)) }
    }
    suspend fun rotationSetAnchor(dateISO: String) {
        runAuthed { requireService().rotationSetAnchor(com.kairos.app.data.remote.dto.AnchorRequest(dateISO)) }
    }

    suspend fun logCustom(body: com.kairos.app.data.remote.dto.CustomLogRequest): WorkoutAckDto =
        runAuthed { requireService().logCustom(body) }

    /** One planned movement's sets for a day, and last time's (the hints). */
    suspend fun loadMovementSets(date: String, slot: String, doing: String? = null, test: Boolean = false): com.kairos.app.data.remote.dto.MovementLogDto =
        runAuthed { requireService().movementSets(date = date, slot = slot, doing = doing, test = if (test) "1" else null) }

    /** Save every saved set of a planned movement (replaces what it had). Queued
     *  offline like every other write; the whole-list body makes replay safe. */
    suspend fun saveMovementSets(body: com.kairos.app.data.remote.dto.SaveSetsRequest): WorkoutAckDto =
        runAuthed { requireService().saveMovementSets(body) }

    /** How a movement felt, and anything that hurt. The whole answer each
     *  time, so a copy queued offline is safe to replay. */
    suspend fun saveFeedback(body: com.kairos.app.data.remote.dto.FeedbackRequest): WorkoutAckDto =
        runAuthed { requireService().saveFeedback(body) }

    /** Programs to choose from, the running one, and whether to invite. */
    suspend fun loadPrograms(): com.kairos.app.data.remote.dto.ProgramsDto =
        runAuthed { requireService().programs() }.withOptions()

    /** The household's bars and plates (server 0.867+). */
    suspend fun calculatorStock(): com.kairos.app.data.remote.dto.CalculatorStockDto =
        runAuthed { requireService().calculatorStock() }

    /** A new program's week 1 for every lift (server 0.866+). */
    suspend fun previewProgram(body: com.kairos.app.data.remote.dto.ProgramPreviewRequest): com.kairos.app.data.remote.dto.ProgramPreviewDto =
        runAuthed { requireService().previewProgram(body) }

    suspend fun startProgram(body: com.kairos.app.data.remote.dto.StartProgramRequest): WorkoutAckDto =
        runAuthed { requireService().startProgram(body) }

    /** Plan what's next after a cycle (server 0.875+): "continue" or "clear". */
    suspend fun planNext(programId: String?, kind: String, lifts: com.kairos.app.data.remote.dto.NextLiftsDto? = null): WorkoutAckDto =
        runAuthed { requireService().planNext(com.kairos.app.data.remote.dto.PlanNextRequest(programId = programId, kind = kind, lifts = lifts)) }

    suspend fun setGarageFeet(feet: Int): com.kairos.app.data.remote.dto.GarageAckDto =
        runAuthed { requireService().setGarage(com.kairos.app.data.remote.dto.GarageRequest(feet = feet)) }

    suspend fun forgetProgramVersion(key: String): WorkoutAckDto =
        runAuthed { requireService().forgetProgramVersion(com.kairos.app.data.remote.dto.ForgetProgramVersionRequest(key = key)) }

    suspend fun endProgram(restore: Boolean, programId: String? = null): WorkoutAckDto =
        runAuthed { requireService().endProgram(com.kairos.app.data.remote.dto.EndProgramRequest(restore = restore, programId = programId)) }

    suspend fun nextProgramBlock(raise: Boolean, raises: Map<String, Double>? = null, programId: String? = null): WorkoutAckDto =
        runAuthed { requireService().nextBlock(com.kairos.app.data.remote.dto.NextBlockRequest(raise = raise, raises = raises, programId = programId)) }

    /** The Max test week's results (server 0.869+): per lift, use it or keep the training max. */
    suspend fun answerMaxTest(programId: String?, use: Map<String, Boolean>): WorkoutAckDto =
        runAuthed { requireService().answerMaxTest(com.kairos.app.data.remote.dto.MaxTestAnswerRequest(programId = programId, use = use)) }

    suspend fun setTrainingMax(poolExerciseId: String, weight: Double): WorkoutAckDto =
        runAuthed {
            requireService().trainingMax(
                com.kairos.app.data.remote.dto.TrainingMaxRequest(poolExerciseId = poolExerciseId, weight = weight),
            )
        }

    /** Log a row, run, ruck or other cardio for a day; returns the day's cardio. */
    suspend fun logCardio(body: com.kairos.app.data.remote.dto.CardioLogRequest): List<com.kairos.app.data.remote.dto.CardioEntryDto> =
        runAuthed { requireService().logCardio(body) }.cardio

    /** Save a tracked walk, run, ruck or hike (v0.557); queued when offline. */
    /** A tracked outing's or trip day's elevation for Recent workouts (v0.598). */
    suspend fun elevation(sessionId: String): com.kairos.app.data.remote.dto.ElevationDto? =
        runAuthed { requireService().elevation(sessionId) }.elevation

    suspend fun saveTrack(body: com.kairos.app.data.remote.dto.TrackSaveRequest): com.kairos.app.data.remote.dto.TrackSavedDto =
        runAuthed { requireService().saveTrack(body) }

    suspend fun trackFix(id: String): com.kairos.app.data.remote.dto.TrackFixResponse =
        runAuthed { requireService().trackFix(id) }

    suspend fun applyTrackFix(body: com.kairos.app.data.remote.dto.TrackFixRequest) {
        runAuthed { requireService().applyTrackFix(body) }
    }

    /** Today on a backpacking trip, or null (v0.558; server 0.778+). */
    suspend fun backpacking(): com.kairos.app.data.remote.dto.BackpackTodayDto? =
        runAuthed { requireService().backpacking() }.today

    suspend fun answerBackpacking(body: com.kairos.app.data.remote.dto.BackpackRequest): com.kairos.app.data.remote.dto.BackpackTodayDto? =
        runAuthed { requireService().answerBackpacking(body) }.today

    /** Today on a trip and the last finished trip (v0.559; server 0.779+). */
    suspend fun backpackingAll(): com.kairos.app.data.remote.dto.BackpackDto =
        runAuthed { requireService().backpacking() }

    /** Send a trip's GPS points (v0.559); throws when it couldn't. */
    suspend fun sendPhonePoints(points: List<com.kairos.app.data.remote.dto.PhonePointDto>): Int =
        runAuthed { requireService().phonePoints(com.kairos.app.data.remote.dto.PhonePointsRequest(points = points)) }.stored

    /** SOS (v0.601): start, update, safe, extend, found. */
    suspend fun sos(body: com.kairos.app.data.remote.dto.SosRequest): com.kairos.app.data.remote.dto.SosStartedDto =
        runAuthed { requireService().sos(body) }

    suspend fun sosList(): List<com.kairos.app.data.remote.dto.SosDto> = runAuthed { requireService().sosList() }.sos

    /** Set off (or stop) the alarm on someone's phone (v0.601). */
    suspend fun alarm(userId: String, effects: List<String>, stop: Boolean) {
        runAuthed { requireService().alarm(com.kairos.app.data.remote.dto.AlarmRequest(userId = userId, effects = effects, stop = stop)) }
    }

    /** Share my location on/off (v0.600): off on a child's phone tells the parents. */
    suspend fun reportSharing(on: Boolean, reason: String) {
        runAuthed { requireService().appSharing(com.kairos.app.data.remote.dto.AppSharingRequest(on = on, reason = reason)) }
    }

    /** Zones placed in Kairos, for Share my location (v0.595); throws when it couldn't. */
    suspend fun appZones(): List<com.kairos.app.data.remote.dto.AppZoneDto> =
        runAuthed { requireService().appZones() }.zones

    /** Send everyday sharing points (v0.594); throws when it couldn't. */
    suspend fun sendAppPoints(points: List<com.kairos.app.data.remote.dto.AppPointDto>): com.kairos.app.data.remote.dto.AppPointsDto =
        runAuthed { requireService().appPoints(com.kairos.app.data.remote.dto.AppPointsRequest(points = points)) }

    suspend fun removeCardio(date: String, sessionId: String): List<com.kairos.app.data.remote.dto.CardioEntryDto> =
        runAuthed { requireService().removeCardio(com.kairos.app.data.remote.dto.CardioRemoveRequest(date = date, sessionId = sessionId)) }.cardio

    /** A sport day's Warm-up: for the sport, or the planned workout (server 0.662+). */
    /** The sport warm-up done, skipped, or neither ("") (v0.481). */
    suspend fun setSportWarmupState(date: String, state: String): WorkoutAckDto =
        runAuthed { requireService().setSportWarmupState(com.kairos.app.data.remote.dto.SportWarmupStateRequest(date = date, state = state)) }

    suspend fun setWarmupForSport(date: String, forSport: Boolean): WorkoutAckDto =
        runAuthed { requireService().setWarmupFor(com.kairos.app.data.remote.dto.WarmupForRequest(date = date, forSport = forSport)) }

    suspend fun setWarmup(date: String, plannedWorkoutId: String, done: Boolean, completedOn: String?): WorkoutAckDto =
        runAuthed {
            requireService().setWarmup(
                com.kairos.app.data.remote.dto.WarmupRequest(
                    date = date,
                    plannedWorkoutId = plannedWorkoutId,
                    done = done,
                    completedOn = completedOn,
                ),
            )
        }

    /** Pick one: the workouts, the starting version and the equipment (0.617+). */
    suspend fun conditioningChoices(date: String): com.kairos.app.data.remote.dto.ConditioningChoicesDto =
        runAuthed { requireService().conditioningChoices(date) }

    /** Build one: a workout from the household's equipment; nothing saved. */
    suspend fun buildConditioning(minutes: Int, format: String, focus: String, seed: Int): com.kairos.app.data.remote.dto.BuildResponseDto =
        runAuthed {
            requireService().buildConditioning(
                com.kairos.app.data.remote.dto.BuildRequest(minutes = minutes, format = format, focus = focus, seed = seed),
            )
        }

    /** Log a conditioning result: one per workout a day, the earlier replaced. */
    suspend fun logConditioning(body: com.kairos.app.data.remote.dto.ConditioningLogRequest): WorkoutAckDto =
        runAuthed { requireService().logConditioning(body) }

    /** Keep a built workout as the person's own. */
    suspend fun saveBuilt(built: com.kairos.app.data.remote.dto.BuiltWorkoutDto): String =
        runAuthed { requireService().saveBuilt(com.kairos.app.data.remote.dto.SaveBuiltRequest(built = built)) }.hiitWorkoutId

    /** The monthly benchmark: yes, later, never, or skip this month's. */
    suspend fun answerBenchmark(date: String, answer: String): com.kairos.app.data.remote.dto.BenchmarkDto? =
        runAuthed { requireService().answerBenchmark(com.kairos.app.data.remote.dto.BenchmarkRequest(date = date, answer = answer)) }.benchmark

    /** A USMC HITT session (server 0.902+), or null. */
    suspend fun hittSession(date: String, plannedWorkoutId: String): com.kairos.app.data.remote.dto.HittSessionDto? =
        runAuthed { requireService().hittSession(date = date, plannedWorkoutId = plannedWorkoutId) }.session

    /** Save a HITT session as it goes; `finish` logs it. */
    suspend fun saveHitt(
        date: String,
        plannedWorkoutId: String,
        state: com.kairos.app.data.remote.dto.HittStateDto,
        finish: Boolean,
    ): com.kairos.app.data.remote.dto.HittSessionDto? =
        runAuthed {
            requireService().saveHitt(
                com.kairos.app.data.remote.dto.HittSaveRequest(date = date, plannedWorkoutId = plannedWorkoutId, state = state, finish = finish),
            )
        }.session

    /** The person's workouts file as JSON text, with everything logged if asked. */
    suspend fun exportWorkouts(history: Boolean): String =
        runAuthed { requireService().exportWorkouts(if (history) "1" else null) }.string()

    /** What a workouts file holds and would add. */
    suspend fun previewImport(fileText: String): com.kairos.app.data.remote.dto.ImportPreviewDto? =
        runAuthed { requireService().previewImport(com.kairos.app.data.remote.dto.ImportFileRequest(file = fileText, preview = true)) }.preview

    /** Bring a workouts file in: mode replace or add. */
    /** Export for AI (server 0.848). */
    suspend fun aiPack(request: String, lifts: Boolean): String =
        runAuthed { requireService().aiPack(com.kairos.app.data.remote.dto.AiPackRequest(request = request, lifts = lifts)) }.text

    suspend fun applyImport(fileText: String, mode: String): com.kairos.app.data.remote.dto.ImportAddedDto? =
        runAuthed { requireService().applyImport(com.kairos.app.data.remote.dto.ImportFileRequest(file = fileText, mode = mode)) }.added

    /** Send the plan to the parents to share with everyone. */
    suspend fun sharePlan(name: String): WorkoutAckDto =
        runAuthed { requireService().sharePlan(com.kairos.app.data.remote.dto.SharePlanRequest(name = name)) }

    suspend fun sharedPlans(): List<com.kairos.app.data.remote.dto.SharedPlanDto> =
        runAuthed { requireService().sharedPlans() }.plans

    suspend fun previewSharedPlan(id: String): com.kairos.app.data.remote.dto.ImportPreviewDto? =
        runAuthed { requireService().previewSharedPlan(com.kairos.app.data.remote.dto.UseSharedPlanRequest(id = id, preview = true)) }.preview

    suspend fun useSharedPlan(id: String, mode: String): com.kairos.app.data.remote.dto.ImportAddedDto? =
        runAuthed { requireService().useSharedPlan(com.kairos.app.data.remote.dto.UseSharedPlanRequest(id = id, mode = mode)) }.added

    /** Warm-up routines (server 0.622+), or Mobility ones (kind "mobility", server 0.659+). */
    suspend fun warmupRoutines(kind: String = "warmup"): List<com.kairos.app.data.remote.dto.WarmupRoutineDto> =
        runAuthed { requireService().warmupRoutines(kind = kind) }.routines

    /** A lift's next planned top set (v0.480), or null. */
    suspend fun liftNext(movement: String): com.kairos.app.data.remote.dto.LiftNextDto? =
        runAuthed { requireService().liftNext(movement = movement) }.next

    suspend fun coreWorkouts(kind: String = "core"): List<com.kairos.app.data.remote.dto.CoreWorkoutDto> =
        runAuthed { requireService().coreWorkouts(kind = kind) }.workouts

    /** Add to one day only from "+ Additional" (v0.477). */
    suspend fun addDayExtra(date: String, kind: String, ref: String): WorkoutAckDto =
        runAuthed { requireService().addDayExtra(com.kairos.app.data.remote.dto.AddDayExtraRequest(date = date, kind = kind, ref = ref)) }

    /** Swap day (server 0.883.0): today's choices, the later days this week. */
    suspend fun swapOptions(): com.kairos.app.data.remote.dto.SwapOptionsDto =
        runAuthed { requireService().swapOptions() }

    suspend fun swapDay(withDow: Int): WorkoutAckDto =
        runAuthed { requireService().swapDay(com.kairos.app.data.remote.dto.SwapDayRequest(withDow = withDow)) }

    suspend fun removeDayExtra(id: String): WorkoutAckDto =
        runAuthed { requireService().removeDayExtra(com.kairos.app.data.remote.dto.DayExtraIdRequest(id = id)) }

    /** Lift more (server 0.903+): the picked lifts on the day only. */
    suspend fun liftMore(date: String, group: String, ids: List<String>): WorkoutAckDto =
        runAuthed { requireService().liftMore(com.kairos.app.data.remote.dto.LiftMoreRequest(date = date, group = group, ids = ids)) }

    suspend fun liftMoreDismiss(date: String): WorkoutAckDto =
        runAuthed { requireService().liftMoreDismiss(com.kairos.app.data.remote.dto.LiftMoreDismissRequest(date = date)) }

    suspend fun extraLifts(): com.kairos.app.data.remote.dto.ExtraListsDto =
        runAuthed { requireService().extraLifts() }

    /** ids null puts the group's defaults back. */
    suspend fun saveExtraLifts(group: String, ids: List<String>?): WorkoutAckDto =
        runAuthed {
            requireService().saveExtraLifts(
                com.kairos.app.data.remote.dto.SaveExtraListRequest(group = group, ids = ids ?: emptyList(), reset = ids == null),
            )
        }

    suspend fun saveWarmupRoutine(
        id: String?,
        name: String,
        steps: List<com.kairos.app.data.remote.dto.WarmupStepDto>,
        kind: String = "warmup",
    ): String =
        runAuthed {
            requireService().saveWarmupRoutine(
                com.kairos.app.data.remote.dto.SaveWarmupRequest(id = id, name = name, steps = steps, kind = kind),
            )
        }.id

    suspend fun deleteWarmupRoutine(id: String): WorkoutAckDto =
        runAuthed { requireService().deleteWarmupRoutine(com.kairos.app.data.remote.dto.SharedPlanIdRequest(id = id)) }

    /** Goalie splits (server 0.843): Kairos's proposal, or the roles in place. */
    suspend fun splitsSetup(): com.kairos.app.data.remote.dto.SplitsSetupDto =
        runAuthed { requireService().splitsSetup() }

    /** Put Goalie splits in the plan (Sunday first); all "off" takes it out. */
    suspend fun saveSplits(roles: List<String>) {
        runAuthed { requireService().saveSplits(com.kairos.app.data.remote.dto.SaveSplitsRequest(roles = roles)) }
    }

    /** General stretching (server 0.844): Kairos's proposal, or the days in place. */
    suspend fun stretchSetup(): com.kairos.app.data.remote.dto.SplitsSetupDto =
        runAuthed { requireService().stretchSetup() }

    /** Put General stretching in the plan (Sunday first, "on" / "off"); all "off" takes it out. */
    suspend fun saveStretch(roles: List<String>) {
        runAuthed { requireService().saveStretch(com.kairos.app.data.remote.dto.SaveSplitsRequest(roles = roles)) }
    }

    /** Build my plan (server 0.846): hockey on the calendar. */
    suspend fun buildSetup(): com.kairos.app.data.remote.dto.BuildSetupDto =
        runAuthed { requireService().buildSetup() }

    /** Build my plan: the proposal (writes nothing). */
    suspend fun proposeBuild(body: com.kairos.app.data.remote.dto.PlanBuildRequest): com.kairos.app.data.remote.dto.BuildPlanDto =
        runAuthed { requireService().proposeBuild(body = body) }

    /** Build my plan: rest days and the parts (after the program starts). */
    suspend fun startBuild(body: com.kairos.app.data.remote.dto.PlanBuildRequest) {
        runAuthed { requireService().startBuild(body = body) }
    }

    /** Your plan's parts (server 0.845). */
    suspend fun planParts(): com.kairos.app.data.remote.dto.PlanPartsDto =
        runAuthed { requireService().planParts() }

    /** A part's "where it fits" (server 0.845): its days, or Kairos's proposal. */
    suspend fun partSetup(kind: String, plan: String? = null): com.kairos.app.data.remote.dto.SplitsSetupDto =
        runAuthed { requireService().partSetup(kind = kind, plan = plan) }

    /** Put a part in the plan (Sunday first); all "off" takes it out. Cardio's
     *  plan (server 0.847): "c25k", "base" or "any"; null keeps the one it follows. */
    suspend fun savePart(kind: String, roles: List<String>, plan: String? = null) {
        runAuthed { requireService().savePart(kind = kind, body = com.kairos.app.data.remote.dto.SavePartRequest(roles = roles, plan = plan)) }
    }

    /** Make a Core day on `day`, or change `plannedWorkoutId`'s rotation (server 0.637+). */
    suspend fun setCoreDay(plannedWorkoutId: String?, day: Int?, rotation: List<String>, test: Boolean, kind: String = "core"): String =
        runAuthed {
            requireService().setCoreDay(
                com.kairos.app.data.remote.dto.SetCoreDayRequest(
                    plannedWorkoutId = plannedWorkoutId,
                    day = day,
                    rotation = rotation,
                    test = test,
                    kind = kind,
                ),
            )
        }.id

    suspend fun saveCoreWorkout(
        id: String?,
        name: String,
        moves: List<com.kairos.app.data.remote.dto.CoreMoveIn>,
        kind: String = "core",
    ): String =
        runAuthed {
            requireService().saveCoreWorkout(
                com.kairos.app.data.remote.dto.SaveCoreWorkoutRequest(id = id, name = name, moves = moves, kind = kind),
            )
        }.id

    suspend fun deleteCoreWorkout(id: String): WorkoutAckDto =
        runAuthed { requireService().deleteCoreWorkout(com.kairos.app.data.remote.dto.SharedPlanIdRequest(id = id)) }

    suspend fun setPlanWarmup(plannedWorkoutId: String, warmup: String?): WorkoutAckDto =
        runAuthed {
            requireService().setPlanWarmup(com.kairos.app.data.remote.dto.PlanWarmupRequest(plannedWorkoutId = plannedWorkoutId, warmup = warmup))
        }

    /** A Warm-up entry's routine for [date] only (server 0.711+). */
    suspend fun setDayWarmup(date: String, plannedWorkoutId: String, warmup: String?): WorkoutAckDto =
        runAuthed {
            requireService().setDayWarmup(com.kairos.app.data.remote.dto.DayWarmupRequest(date = date, plannedWorkoutId = plannedWorkoutId, warmup = warmup))
        }

    /** My plans (server 0.620+). */
    suspend fun savedPlans(): List<com.kairos.app.data.remote.dto.SavedPlanDto> =
        runAuthed { requireService().savedPlans() }.plans

    suspend fun savePlan(name: String): WorkoutAckDto =
        runAuthed { requireService().savePlan(com.kairos.app.data.remote.dto.SharePlanRequest(name = name)) }

    suspend fun renameSavedPlan(id: String, name: String): WorkoutAckDto =
        runAuthed { requireService().renameSavedPlan(com.kairos.app.data.remote.dto.RenamePlanRequest(id = id, name = name)) }

    suspend fun deleteSavedPlan(id: String): WorkoutAckDto =
        runAuthed { requireService().deleteSavedPlan(com.kairos.app.data.remote.dto.SharedPlanIdRequest(id = id)) }

    suspend fun withdrawSharedPlan(id: String): WorkoutAckDto =
        runAuthed { requireService().withdrawSharedPlan(com.kairos.app.data.remote.dto.SharedPlanIdRequest(id = id)) }

    suspend fun dayOrders(): com.kairos.app.data.remote.dto.DayOrdersDto =
        runAuthed { requireService().dayOrders() }

    suspend fun saveDayOrder(day: Int?, order: List<String>?): com.kairos.app.data.remote.dto.DayOrdersDto =
        runAuthed { requireService().saveDayOrder(com.kairos.app.data.remote.dto.DayOrderRequest(day = day, order = order)) }

    suspend fun setPlanScheme(plannedWorkoutId: String, poolExerciseId: String, scheme: String): WorkoutAckDto =
        runAuthed {
            requireService().setPlanScheme(
                com.kairos.app.data.remote.dto.PlanSchemeRequest(
                    plannedWorkoutId = plannedWorkoutId,
                    poolExerciseId = poolExerciseId,
                    scheme = scheme,
                ),
            )
        }

    /** Concept2 Logbook: connected or not (the token never comes back). */
    suspend fun concept2Status(): com.kairos.app.data.remote.dto.Concept2StatusDto =
        runAuthed { requireService().concept2Status() }

    suspend fun connectConcept2(token: String): com.kairos.app.data.remote.dto.Concept2StatusDto =
        runAuthed { requireService().concept2Connect(com.kairos.app.data.remote.dto.Concept2ConnectRequest(token = token)) }

    suspend fun disconnectConcept2(): WorkoutAckDto =
        runAuthed { requireService().concept2Disconnect() }

    /** Check Concept2 (when due, or `force`) and get the day's rows. */
    suspend fun syncConcept2(date: String, force: Boolean): com.kairos.app.data.remote.dto.Concept2DayDto =
        runAuthed { requireService().concept2Sync(com.kairos.app.data.remote.dto.Concept2SyncRequest(date = date, force = force)) }

    suspend fun undoConcept2(resultId: String): WorkoutAckDto =
        runAuthed { requireService().concept2Undo(com.kairos.app.data.remote.dto.Concept2UndoRequest(resultId = resultId)) }

    /** Answer the plateau card (v0.546): light, swap or keep. */
    suspend fun answerPlateau(answer: String): com.kairos.app.data.remote.dto.PlateauAnswerDto =
        runAuthed { requireService().answerPlateau(com.kairos.app.data.remote.dto.PlateauAnswerRequest(answer = answer)) }

    suspend fun answerProgramInvite(answer: String): WorkoutAckDto =
        runAuthed { requireService().answerInvite(com.kairos.app.data.remote.dto.InviteAnswerRequest(answer = answer)) }

    /** Answer a suggestion card (queued offline like other writes). */
    suspend fun answerSuggestion(body: com.kairos.app.data.remote.dto.SuggestionAnswerRequest): WorkoutAckDto =
        runAuthed { requireService().answerSuggestion(body) }

    /** The last 12 weeks of training and weeks trained in a row. */
    suspend fun loadWeeklyTraining(): com.kairos.app.data.remote.dto.WeeklyTrainingDto =
        runAuthed { requireService().weeklyTraining() }

    suspend fun logWorkout(
        date: String,
        plannedWorkoutId: String,
        entries: List<com.kairos.app.data.remote.dto.PlannedEntryDto>,
        replace: Boolean = false,
        detectConflict: Boolean = false,
        completedOn: String? = null,
    ): WorkoutAckDto =
        runAuthed {
            requireService().logWorkout(
                // Named, not positional: the request gained a field at the end
                // and a positional call is one insertion away from shifting
                // every flag after it.
                com.kairos.app.data.remote.dto.WorkoutLogRequest(
                    date = date,
                    plannedWorkoutId = plannedWorkoutId,
                    entries = entries,
                    replace = replace,
                    detectConflict = detectConflict,
                    completedOn = completedOn,
                ),
            )
        }

    suspend fun loadReading(): com.kairos.app.data.remote.dto.ReadingDto =
        runAuthed { requireService().reading() }

    suspend fun loadChores(): com.kairos.app.data.remote.dto.ChoresDto =
        runAuthed { requireService().chores() }

    suspend fun loadCalendar(
        view: String?,
        date: String?,
    ): com.kairos.app.data.remote.dto.CalendarDto =
        runAuthed { requireService().calendar(view, date) }

    suspend fun saveCalendarPrefs(
        body: com.kairos.app.data.remote.dto.CalendarPrefsRequest,
    ) {
        runAuthed { requireService().saveCalendarPrefs(body) }
    }

    suspend fun setSubscribedReminders(eventId: String, reminders: List<Int>, reset: Boolean = false) {
        runAuthed {
            requireService().subscribedReminders(
                com.kairos.app.data.remote.dto.SubscribedRemindersRequest(eventId = eventId, reminders = reminders, reset = reset),
            )
        }
    }

    suspend fun createCalendarEvent(
        body: com.kairos.app.data.remote.dto.CreateEventRequest,
    ) {
        runAuthed { requireService().createEvent(body) }
    }

    suspend fun loadMoney(user: String?): com.kairos.app.data.remote.dto.MoneyDto =
        runAuthed { requireService().money(user) }

    suspend fun addMoneyEntry(body: com.kairos.app.data.remote.dto.AddMoneyRequest, clientId: String? = null): String? =
        runAuthed { requireService().addMoneyEntry(body.copy(clientId = clientId)) }.id

    suspend fun approveRewardMonth(periodKey: String) {
        runAuthed {
            requireService().approveRewardMonth(
                com.kairos.app.data.remote.dto.RewardApproveMonthRequest(periodKey),
            )
        }
    }

    suspend fun approveRewardBase(userId: String, periodKey: String) {
        runAuthed {
            requireService().approveRewardBase(
                com.kairos.app.data.remote.dto.RewardApproveBaseRequest(userId, periodKey),
            )
        }
    }

    suspend fun approveMoney(id: String) {
        runAuthed { requireService().approveMoney(com.kairos.app.data.remote.dto.MoneyIdRequest(id)) }
    }

    suspend fun unapproveMoney(id: String) {
        runAuthed { requireService().unapproveMoney(com.kairos.app.data.remote.dto.MoneyIdRequest(id)) }
    }

    suspend fun approveAllMoney() {
        runAuthed { requireService().approveAllMoney() }
    }

    suspend fun updateMoney(body: com.kairos.app.data.remote.dto.UpdateMoneyRequest) {
        runAuthed { requireService().updateMoney(body) }
    }

    suspend fun deleteMoney(id: String) {
        runAuthed { requireService().deleteMoney(com.kairos.app.data.remote.dto.MoneyIdRequest(id)) }
    }

    suspend fun setStartingFunds(body: com.kairos.app.data.remote.dto.StartingFundsRequest) {
        runAuthed { requireService().setStartingFunds(body) }
    }

    suspend fun loadBooks(): com.kairos.app.data.remote.dto.BooksDto =
        runAuthed { requireService().books() }

    suspend fun loadReadingGoals(): com.kairos.app.data.remote.dto.ReadingGoalsResponse =
        runAuthed { requireService().readingGoals() }

    suspend fun loadReadingReminder(): com.kairos.app.data.remote.dto.ReadingReminderDto =
        runAuthed { requireService().readingReminder() }

    suspend fun setReadingReminder(leadDays: Int): com.kairos.app.data.remote.dto.ReadingReminderDto =
        runAuthed { requireService().setReadingReminder(com.kairos.app.data.remote.dto.SetReadingReminderRequest(leadDays)) }

    suspend fun loadGameTime(): com.kairos.app.data.remote.dto.GameTimeResponseDto =
        runAuthed { requireService().gameTime() }

    /** One person's week of game time, `offset` weeks back (server 0.904+). */
    suspend fun loadGameWeek(userId: String, offset: Int): com.kairos.app.data.remote.dto.GameWeekDto =
        runAuthed { requireService().gameWeek(userId = userId, offset = offset) }.week

    suspend fun loadHockey(): com.kairos.app.data.remote.dto.HockeyDto =
        runAuthed { requireService().hockey() }

    suspend fun changePassword(current: String, next: String): com.kairos.app.data.remote.dto.ChangePasswordResultDto =
        runAuthed {
            requireService().changePassword(
                com.kairos.app.data.remote.dto.ChangePasswordRequest(current = current, next = next),
            )
        }

    /** A full URL for the Places WebView (a one-time ticket), or null when
     *  Places isn't set up. `to` is /places/embed or /places/embed/<personId>. */
    suspend fun placesWebUrl(to: String = "/places/embed"): String? {
        val res = runAuthed { requireService().placesWeb(com.kairos.app.data.remote.dto.PlacesWebRequest(to = to)) }
        val path = res.path?.takeIf { res.state == "ok" && it.startsWith("/places/embed/start") } ?: return null
        val base = baseUrlRaw ?: return null
        return com.kairos.app.data.remote.ApiClient.resolveUrl(base, path)
    }

    /** The configured server's origin, e.g. https://kairos.example.com. */
    fun serverOrigin(): String? =
        baseUrlRaw?.trim()?.removeSuffix("/")?.removeSuffix("/api/v1")

    suspend fun loadNav(): com.kairos.app.data.remote.dto.NavDto =
        runAuthed { requireService().nav() }

    suspend fun loadScoringGuide(): com.kairos.app.data.remote.dto.ScoringGuideDto =
        runAuthed { requireService().scoringGuide() }

    suspend fun saveHockeyPrefs(order: List<String>, open: List<String>) {
        runAuthed {
            requireService().saveHockeyPrefs(
                com.kairos.app.data.remote.dto.HockeyPrefsRequest(order = order, open = open),
            )
        }
    }

    suspend fun addBook(body: com.kairos.app.data.remote.dto.AddBookRequest, clientId: String? = null): String? =
        runAuthed { requireService().addBook(body.copy(clientId = clientId)) }.id

    suspend fun logBook(id: String, page: Int) {
        runAuthed { requireService().logBook(com.kairos.app.data.remote.dto.LogBookRequest(id, page)) }
    }

    suspend fun updateBook(body: com.kairos.app.data.remote.dto.UpdateBookRequest) {
        runAuthed { requireService().updateBook(body) }
    }

    suspend fun finishBook(id: String, finished: Boolean) {
        runAuthed { requireService().finishBook(com.kairos.app.data.remote.dto.BookFinishRequest(id, finished)) }
    }

    suspend fun shelfBook(id: String, shelved: Boolean) {
        runAuthed { requireService().shelfBook(com.kairos.app.data.remote.dto.BookShelfRequest(id, shelved)) }
    }

    suspend fun deleteBook(id: String) {
        runAuthed { requireService().deleteBook(com.kairos.app.data.remote.dto.BookIdRequest(id)) }
    }

    // ---- Groceries (shared family list) ----
    suspend fun loadGroceries(): com.kairos.app.data.remote.dto.GroceriesDto =
        runAuthed { requireService().groceries() }

    suspend fun addGrocery(name: String, storeId: String, note: String? = null, clientId: String? = null): String? =
        runAuthed { requireService().addGrocery(com.kairos.app.data.remote.dto.AddGroceryRequest(name, storeId, note, clientId)) }.id

    suspend fun addGroceryFromCatalog(catalogId: String, storeId: String? = null, clientId: String? = null): String? =
        runAuthed { requireService().addGroceryFromCatalog(com.kairos.app.data.remote.dto.AddCatalogRequest(catalogId, storeId, clientId)) }.id

    suspend fun removeGrocery(id: String) {
        runAuthed { requireService().removeGrocery(com.kairos.app.data.remote.dto.GroceryIdRequest(id)) }
    }

    suspend fun setGroceryPurchased(id: String, purchased: Boolean) {
        runAuthed { requireService().setGroceryPurchased(com.kairos.app.data.remote.dto.GroceryPurchasedRequest(id, purchased)) }
    }

    suspend fun startGroceryTrip(storeId: String, shopperId: String? = null): com.kairos.app.data.remote.dto.StartTripDto =
        runAuthed { requireService().startGroceryTrip(com.kairos.app.data.remote.dto.StartTripRequest(storeId, shopperId)) }

    suspend fun completeGroceryTrip(tripId: String) {
        runAuthed { requireService().completeGroceryTrip(com.kairos.app.data.remote.dto.CompleteTripRequest(tripId)) }
    }

    suspend fun moveGrocery(id: String, storeId: String) {
        runAuthed { requireService().moveGrocery(com.kairos.app.data.remote.dto.MoveGroceryRequest(id, storeId)) }
    }

    suspend fun setGroceryQuantity(id: String, quantity: Int?) {
        runAuthed {
            requireService().setGroceryQuantity(
                com.kairos.app.data.remote.dto.GroceryQuantityRequest(id, quantity),
            )
        }
    }

    suspend fun loadCharacter(): com.kairos.app.data.remote.dto.CharacterDto =
        runAuthed { requireService().character() }

    suspend fun hatchCompanion(mode: String): com.kairos.app.data.remote.dto.HatchResultDto =
        runAuthed { requireService().hatchCompanion(com.kairos.app.data.remote.dto.HatchRequest(mode)) }

    suspend fun loadCollection(): com.kairos.app.data.remote.dto.CollectionDto =
        runAuthed { requireService().collection() }

    suspend fun activateCompanion(species: String): com.kairos.app.data.remote.dto.ActivateResultDto =
        runAuthed {
            requireService().activateCompanion(
                com.kairos.app.data.remote.dto.ActivateCompanionRequest(species = species),
            )
        }

    /** Make an owned companion, at a stage already reached, the profile picture.
     *  Adopts the person the server sends back so every avatar updates at once. */
    suspend fun setCompanionAvatar(species: String, stage: Int) {
        val ack = runAuthed {
            requireService().setCompanionAvatar(
                com.kairos.app.data.remote.dto.CompanionAvatarRequest(species = species, stage = stage),
            )
        }
        val person = ack.person
        if (person != null && _state.value is SessionState.Ready) {
            _state.value = SessionState.Ready(person)
        } else {
            refreshPerson()
        }
    }

    suspend fun loadCoop(): com.kairos.app.data.remote.dto.CoopDto =
        runAuthed { requireService().coop() }
    suspend fun loadSummary(view: String, at: String?, filter: String, withGoal: Boolean = true): com.kairos.app.data.remote.dto.SummaryDto =
        runAuthed { requireService().summary(view = view, at = at, filter = filter, goal = if (withGoal) null else "0") }
    suspend fun loadDayLog(userId: String, date: String): com.kairos.app.data.remote.dto.DayLogDto =
        runAuthed { requireService().summaryDay(userId = userId, date = date) }
    suspend fun proposeCoop(title: String, detail: String) {
        runAuthed { requireService().proposeCoop(com.kairos.app.data.remote.dto.ProposeCoopRequest(title, detail)) }
    }
    suspend fun voteCoop(proposalId: String) {
        runAuthed { requireService().voteCoop(com.kairos.app.data.remote.dto.CoopProposalIdRequest(proposalId)) }
    }
    suspend fun selectCoop(proposalId: String) {
        runAuthed { requireService().selectCoop(com.kairos.app.data.remote.dto.CoopProposalIdRequest(proposalId)) }
    }
    suspend fun grantCoop(proposalId: String) {
        runAuthed { requireService().grantCoop(com.kairos.app.data.remote.dto.CoopProposalIdRequest(proposalId)) }
    }
    suspend fun planCoop(proposalId: String, date: String, time: String?, addToCalendar: Boolean) {
        runAuthed { requireService().planCoop(com.kairos.app.data.remote.dto.PlanCoopRequest(proposalId = proposalId, date = date, time = time, addToCalendar = addToCalendar)) }
    }
    suspend fun renameCoop(proposalId: String, title: String) {
        runAuthed { requireService().renameCoop(com.kairos.app.data.remote.dto.CoopRenameRequest(proposalId = proposalId, title = title)) }
    }

    suspend fun removeCoop(proposalId: String) {
        runAuthed { requireService().removeCoop(com.kairos.app.data.remote.dto.CoopProposalIdRequest(proposalId)) }
    }

    suspend fun loadSchool(term: String?): com.kairos.app.data.remote.dto.SchoolDto =
        runAuthed { requireService().school(term) }
    suspend fun addSchool(userId: String, title: String, type: String, dueDate: String, subject: String?, classId: String?, clientId: String? = null): String? =
        runAuthed { requireService().addSchool(com.kairos.app.data.remote.dto.AddSchoolRequest(userId, title, type, dueDate, subject, classId, clientId)) }.id
    suspend fun deleteSchool(taskId: String) {
        runAuthed { requireService().deleteSchool(com.kairos.app.data.remote.dto.SchoolTaskIdRequest(taskId)) }
    }
    suspend fun renameSchool(taskId: String, title: String) {
        runAuthed { requireService().renameSchool(com.kairos.app.data.remote.dto.SchoolRenameRequest(taskId, title)) }
    }
    suspend fun loadTasksList(): com.kairos.app.data.remote.dto.TasksListDto =
        runAuthed { requireService().tasksList() }
    suspend fun addTask(
        userId: String,
        title: String,
        dueDate: String?,
        recur: com.kairos.app.data.remote.dto.RecurRequest? = null,
        notifyMinutes: Int? = null,
        clientId: String? = null,
        dueMinute: Int? = null,
        reminders: List<Int>? = null,
        check: com.kairos.app.data.remote.dto.CheckSpecDto? = null,
    ): String? =
        runAuthed {
            requireService().addTask(
                com.kairos.app.data.remote.dto.AddTaskRequest(userId, title, dueDate, recur, notifyMinutes, clientId, dueMinute = dueMinute, reminders = reminders, check = check),
            )
        }.id

    suspend fun loadTaskEdit(id: String): com.kairos.app.data.remote.dto.TaskEditDataDto =
        runAuthed { requireService().taskEditData(id) }

    suspend fun updateTask(
        id: String,
        userId: String,
        title: String,
        dueDate: String?,
        recur: com.kairos.app.data.remote.dto.RecurRequest? = null,
        notifyMinutes: Int? = null,
        dueMinute: Int? = null,
        reminders: List<Int>? = null,
        check: com.kairos.app.data.remote.dto.CheckSpecDto? = null,
    ) {
        runAuthed {
            requireService().updateTask(
                id,
                com.kairos.app.data.remote.dto.AddTaskRequest(userId, title, dueDate, recur, notifyMinutes, dueMinute = dueMinute, reminders = reminders, check = check),
            )
        }
        _tasksChanged.tryEmit(Unit)
    }

    /** "Replaced" on a check-and-replace task (server 0.918+): done, and its
     *  checks start over from today. */
    suspend fun replacedTask(id: String) {
        runAuthed { requireService().replacedTask(id) }
        _tasksChanged.tryEmit(Unit)
    }

    suspend fun deleteTask(id: String) {
        runAuthed { requireService().deleteTask(id) }
        _tasksChanged.tryEmit(Unit)
    }

    suspend fun deleteCalendarEvent(eventId: String, scope: String?, occurrenceISO: String?) {
        runAuthed {
            requireService().deleteEvent(
                com.kairos.app.data.remote.dto.DeleteEventRequest(eventId, scope, occurrenceISO),
            )
        }
    }

    suspend fun updateCalendarEvent(
        body: com.kairos.app.data.remote.dto.UpdateEventRequest,
    ) {
        runAuthed { requireService().updateEvent(body) }
    }

    suspend fun claimChore(taskId: String) {
        runAuthed {
            requireService().claimChore(
                com.kairos.app.data.remote.dto.ClaimChoreRequest(taskId),
            )
        }
    }

    suspend fun claimAndCompleteChore(taskId: String) {
        runAuthed {
            requireService().claimAndCompleteChore(
                com.kairos.app.data.remote.dto.ClaimChoreRequest(taskId),
            )
        }
    }

    suspend fun releaseChore(taskId: String) {
        runAuthed {
            requireService().releaseChore(
                com.kairos.app.data.remote.dto.ReleaseChoreRequest(taskId),
            )
        }
    }

    suspend fun completeAlwaysOpen(choreId: String) {
        runAuthed {
            requireService().completeAlwaysOpen(
                com.kairos.app.data.remote.dto.AlwaysOpenRequest(choreId),
            )
        }
    }

    suspend fun addSchoolToToday(taskId: String) {
        runAuthed {
            requireService().addSchoolToToday(
                com.kairos.app.data.remote.dto.AddToTodayRequest(taskId),
            )
        }
    }

    suspend fun previewReadingPlan(
        body: com.kairos.app.data.remote.dto.PersonalPlanRequest,
    ): com.kairos.app.data.remote.dto.PlanPreviewDto =
        runAuthed { requireService().previewReadingPlan(body) }

    suspend fun createReadingPlan(
        body: com.kairos.app.data.remote.dto.PersonalPlanRequest,
    ) {
        runAuthed { requireService().createReadingPlan(body) }
    }

    suspend fun deleteReadingPlan() {
        runAuthed { requireService().deleteReadingPlan() }
    }

    suspend fun loadReadingTracker(scope: String): com.kairos.app.data.remote.dto.TrackerDto =
        runAuthed { requireService().readingTracker(scope = scope) }

    suspend fun startOverReading(scope: String): com.kairos.app.data.remote.dto.TrackerDto =
        runAuthed {
            requireService().readingTrackerAction(
                com.kairos.app.data.remote.dto.TrackerActionRequest(scope = scope, action = "startOver"),
            )
        }

    /** The plan library (0.887.0). */
    suspend fun readingLibrary(): com.kairos.app.data.remote.dto.LibraryDto =
        runAuthed { requireService().readingLibrary() }

    suspend fun previewLibraryPlan(
        body: com.kairos.app.data.remote.dto.LibraryStartRequest,
    ): com.kairos.app.data.remote.dto.LibraryPreviewDto =
        runAuthed { requireService().previewLibraryPlan(body.copy(preview = true)) }

    suspend fun startLibraryPlan(
        body: com.kairos.app.data.remote.dto.LibraryStartRequest,
    ): com.kairos.app.data.remote.dto.LibraryStartedDto =
        runAuthed { requireService().startLibraryPlan(body.copy(preview = false)) }

    /** "Log a reading" (0.886.0): answers with this person's tracker. */
    suspend fun logReading(passage: String, dateISO: String): com.kairos.app.data.remote.dto.TrackerDto =
        runAuthed {
            requireService().logReading(
                com.kairos.app.data.remote.dto.LogReadingRequest(
                    passage = passage,
                    date = dateISO,
                    clientId = java.util.UUID.randomUUID().toString(),
                ),
            )
        }

    suspend fun resetManualReading(scope: String): com.kairos.app.data.remote.dto.TrackerDto =
        runAuthed {
            requireService().readingTrackerAction(
                com.kairos.app.data.remote.dto.TrackerActionRequest(scope = scope, action = "reset"),
            )
        }

    suspend fun addReadings(
        body: com.kairos.app.data.remote.dto.AddReadingsRequest,
    ): com.kairos.app.data.remote.dto.AddReadingsDto =
        runAuthed { requireService().addReadings(body) }

    suspend fun importReadingPlan(
        body: com.kairos.app.data.remote.dto.ImportPlanRequest,
    ): com.kairos.app.data.remote.dto.ImportPlanDto =
        runAuthed { requireService().importReadingPlan(body) }

    suspend fun exportReadingPlan(scope: String): com.kairos.app.data.remote.dto.ExportPlanDto =
        runAuthed { requireService().exportReadingPlan(scope = scope) }

    suspend fun readingToday(): com.kairos.app.data.remote.dto.ReadingTodayDto =
        runAuthed { requireService().readingToday() }

    suspend fun markReading(passage: String, read: Boolean, iso: String? = null) {
        runAuthed {
            requireService().markReading(
                com.kairos.app.data.remote.dto.MarkReadingRequest(passage = passage, read = read, iso = iso),
            )
        }
    }

    suspend fun saveReadingBook(bookName: String, chapters: List<Int>) {
        runAuthed {
            requireService().saveReadingBook(
                com.kairos.app.data.remote.dto.SaveBookRequest(bookName, chapters),
            )
        }
    }

    suspend fun saveReadingBooks(bookNames: List<String>, read: Boolean) {
        runAuthed {
            requireService().saveReadingBooks(
                com.kairos.app.data.remote.dto.SaveBooksRequest(bookNames, read),
            )
        }
    }

    suspend fun listDevices(): List<com.kairos.app.data.remote.dto.DeviceDto> =
        runAuthed { requireService().devices() }.devices

    suspend fun revokeDevice(id: String) {
        runAuthed { requireService().revokeDevice(id) }
    }

    private fun requireService() =
        service ?: throw ApiException(ApiError.Unknown("No server configured."))

    /** Live connectivity, so optimistic UI can skip the reload (which would read
     *  the stale offline cache and undo the optimistic change) while offline. */
    fun isOnline(): Boolean = networkMonitor?.isOnline() ?: true

    /** The writes still waiting to sync, so a screen can re-apply them on top of a
     *  (possibly cached) load and keep offline changes visible across navigation. */
    suspend fun pendingWrites(): List<com.kairos.app.data.remote.PendingWrite> =
        writeQueue?.snapshot() ?: emptyList()

    /** Discard any queued offline writes. Called whenever identity or server
     *  changes (sign-out, re-enroll, server switch, dead token) so one
     *  person's/server's pending writes can never replay under another. */
    private suspend fun clearOfflineWrites() {
        runCatching { writeQueue?.clear() }
    }

    /** The enrolled person's id, or null — so a screen can tell which queued
     *  writes belong to "me" (e.g. a task added for this device's person). */
    fun currentPersonId(): String? = (_state.value as? SessionState.Ready)?.person?.id

    /** Whether this device's person is an admin (a parent) — the server's rule for
     *  changing family-wide things like the family reading plan. */
    fun currentPersonIsAdmin(): Boolean = (_state.value as? SessionState.Ready)?.person?.role == "ADMIN"

    private suspend fun <T> runAuthed(
        clearOnUnauth: Boolean = true,
        block: suspend () -> Response<T>,
    ): T {
        // #3 defensive invariant: never send an authenticated request without a
        // loaded credential. A tokenless request draws a "missing bearer" 401 that
        // historically wiped enrollment; if the token isn't loaded yet (cold-start
        // race), fail transiently here instead of sending it.
        if (tokens.current() == null) {
            throw ApiException(ApiError.Server("Session not ready - no credential loaded."))
        }
        try {
            // On the app's scope (0.640): leaving a screen cancels only the
            // wait, never the call, so a save already sent still lands.
            return appScope.async { apiCall(block) }.await()
        } catch (e: ApiException) {
            when (e.error) {
                is ApiError.ReauthRequired ->
                    // Keep the device token; the app shows a password prompt.
                    _state.value = SessionState.NeedsReauth(null)
                is ApiError.Unauthenticated -> {
                    if (clearOnUnauth) {
                        // #5: before the drastic step of wiping enrollment, confirm
                        // the token is really dead with a deliberate /me check using
                        // the loaded credential. A spurious endpoint 401 (server
                        // hiccup) then can't strand a valid phone; only a second,
                        // positive "unauthenticated" clears it. 401s are rare, so
                        // this extra call is cheap and only runs on that path.
                        val confirmedDead = try {
                            apiCall { requireService().me() }
                            false
                        } catch (confirm: ApiException) {
                            confirm.error is ApiError.Unauthenticated
                        }
                        if (confirmedDead) {
                            noteEnrollLoss("server_unauthenticated@api (confirmed via /me)")
                            // Keep the token — a later validation can still recover it.
                            _state.value = SessionState.DeviceInvalid(
                                (_state.value as? SessionState.Ready)?.person ?: cachedPerson(),
                            )
                        }
                    }
                }
                else -> {}
            }
            throw e
        }
    }

    /** Re-confirm the password on an enrolled device whose account password
     *  changed. Keeps the same device token; on success returns to Ready. */
    suspend fun reauth(password: String) {
        val svc = requireService()
        val res = apiCall { svc.reauth(ReauthRequest(password)) }
        val person = res.person ?: apiCall { svc.me() }
        _state.value = SessionState.Ready(person)
    }

    suspend fun refreshMe() {
        val svc = service ?: return
        try {
            val person = apiCall { svc.me() }
            _state.value = SessionState.Ready(person)
        } catch (e: ApiException) {
            if (e.error is ApiError.Unauthenticated) {
                noteEnrollLoss("server_unauthenticated@refreshMe")
                // Keep the token — a later validation can still recover it.
                _state.value = SessionState.DeviceInvalid(
                    (_state.value as? SessionState.Ready)?.person ?: cachedPerson(),
                )
            }
        }
    }

    private companion object {
        /** This client's build number; compared against the server's minClient. */
        const val CLIENT_BUILD = 820
    }
}
