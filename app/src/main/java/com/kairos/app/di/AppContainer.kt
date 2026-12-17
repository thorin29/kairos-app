package com.kairos.app.di

import android.content.Context
import coil.ImageLoader
import com.kairos.app.data.appDataStore
import com.kairos.app.data.local.KairosDatabase
import com.kairos.app.data.local.PayloadCacheStore
import com.kairos.app.data.local.SyncScope
import com.kairos.app.data.remote.ApiClient
import com.kairos.app.data.remote.AuthInterceptor
import com.kairos.app.data.remote.NetworkMonitor
import com.kairos.app.data.remote.SyncManager
import com.kairos.app.data.remote.WriteQueue
import com.kairos.app.data.update.UpdateChecker
import com.kairos.app.data.update.UpdateInstaller
import okhttp3.Cache
import okhttp3.OkHttpClient
import java.io.File
import com.kairos.app.data.secure.TokenStore
import com.kairos.app.data.session.SessionRepository
import com.kairos.app.data.settings.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first

/**
 * Manual dependency container, built once in [com.kairos.app.KairosApp]. Chosen
 * over Hilt while the graph is small and codegen-free; revisit if/when
 * background work (WorkManager/FCM) needs injection.
 */
class AppContainer(context: Context) {

    /** Application context, for components (e.g. ViewModels) that need one. */
    val appContext: Context = context.applicationContext

    /** A one-shot navigation target set from a launch intent (e.g. a notification
     *  tap → "calendar"); AppRoot consumes and clears it. */
    val pendingRoute = MutableStateFlow<String?>(null)

    /** An invite token from a `kairos://join` deep link (or pasted), consumed by
     *  the onboarding to show the join / set-password screen. */
    val pendingJoinToken = MutableStateFlow<String?>(null)
    /** The server address from an invitation link (v0.519), for a phone not
     *  connected yet: Setup fills it in and connects. */
    val pendingJoinServer = MutableStateFlow<String?>(null)

    /** A calendar file opened or shared into the app, read and waiting for the
     *  Calendar screen to turn it into a New event (see IcsImport.kt). */
    val pendingIcs = MutableStateFlow<PendingIcs?>(null)

    /** From the home-screen widget: open New event, or one event's details, on
     *  the Calendar screen (which consumes and clears it). */
    val pendingCalendarOpen = MutableStateFlow<CalendarOpen?>(null)
    /** 0.625: Go shopping (Action items) opens Shopping with the store picker up. */
    val pendingShopPick = MutableStateFlow(false)
    /** 0.633: a store row on Action items opens Shopping at that store's list. */
    val pendingGroceryStore = MutableStateFlow<String?>(null)

    /** From the home-screen widget: a task to point out on the Tasks page. */
    val highlightTaskId = MutableStateFlow<String?>(null)

    /** Bumped when the active companion changes outside the character page (a
     *  swap in the gallery), so that page reloads instead of showing the one it
     *  loaded before — its view model outlives the trip to the gallery. */
    val companionRevision = MutableStateFlow(0)

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val dataStore = context.applicationContext.appDataStore

    val settingsStore = SettingsStore(dataStore)
    val tokenStore = TokenStore(dataStore)

    init {
        // Wire the persisted UI breadcrumb trail (Settings -> Diagnostics).
        com.kairos.app.data.diag.Breadcrumbs.init(settingsStore, appScope)
    }

    /** Tracks connectivity; drives the offline banner and the read-through cache. */
    val networkMonitor = NetworkMonitor(context.applicationContext, appScope)

    /** Disk cache for GET responses so screens still render their last-synced
     *  data when offline. 15 MB is plenty for JSON. */
    private val httpCache = Cache(File(context.applicationContext.cacheDir, "api-cache"), 15L * 1024 * 1024)

    /** Writes made while offline, persisted and replayed on reconnect. */
    val writeQueue = WriteQueue(dataStore, ApiClient.json)

    /** Checks GitHub Releases for a newer build (drives the update badge). */
    val updateChecker = UpdateChecker(context.applicationContext)

    /** Downloads and installs an update APK (in-app, no browser). */
    val updateInstaller = UpdateInstaller(context.applicationContext)

    val sessionRepository = SessionRepository(
        settings = settingsStore,
        tokens = tokenStore,
        appScope = appScope,
        httpCache = httpCache,
        networkMonitor = networkMonitor,
        writeQueue = writeQueue,
        onNewOwner = { com.kairos.app.data.session.DeviceReset.run(context.applicationContext) },
        onLockChanged = { com.kairos.app.widget.KairosWidget.refresh(context.applicationContext) },
    )

    /** Replays [writeQueue] when connectivity returns; exposes sync status.
     *  Resolves each queued path against the current base and scopes the token
     *  to that host, so a replay can never target or authenticate to a stale
     *  or different server. */
    val syncManager = SyncManager(
        queue = writeQueue,
        online = networkMonitor.online,
        isOnline = { networkMonitor.isOnline() },
        cache = httpCache,
        tokenProvider = { tokenStore.current() },
        baseUrlProvider = { sessionRepository.baseUrlRaw },
        scope = appScope,
        bannerOffline = { !networkMonitor.online.value },
        onServerAnswer = { networkMonitor.confirmOnline(why = "server answered a probe") },
    )

    /** Coil loader for device-authed avatars: reuses the same bearer token as
     *  the API so photos behind /api/v1 load with the right Authorization. */
    val imageLoader: ImageLoader = ImageLoader.Builder(context.applicationContext)
        .okHttpClient(
            OkHttpClient.Builder()
                .addInterceptor(
                    AuthInterceptor({ tokenStore.current() }) {
                        ApiClient.baseHost(sessionRepository.baseUrlRaw ?: "")
                    },
                )
                .build(),
        )
        .build()

    /** Nav rail expanded/collapsed, per device and persisted: the choice now
     *  survives a relaunch instead of resetting to collapsed. Kept as a hot
     *  StateFlow so the drawer can read it synchronously while composing. */
    val navExpanded = MutableStateFlow(false)

    // Seeded from disk HERE, not in the init block above: Kotlin runs property
    // initialisers and init blocks in declaration order, so a coroutine launched
    // before `navExpanded` is assigned can resume while the field is still null
    // and crash on first touch (NPE on MutableStateFlow.setValue, 0.350.0). An
    // init block placed after the property it touches cannot hit that race.
    init {
        appScope.launch { navExpanded.value = settingsStore.navExpanded.first() }
    }

    fun setNavExpanded(on: Boolean) {
        navExpanded.value = on
        appScope.launch { settingsStore.setNavExpanded(on) }
    }

    /** Local database (the durable read cache). Built lazily so app startup
     *  never touches SQLite; only the first screen that reads/writes the cache
     *  opens it. Nothing consumes this yet — it's lit up screen-by-screen. */
    val database: KairosDatabase by lazy { KairosDatabase.build(appContext) }

    /** Scope-aware read/write over the payload cache. Scope follows the current
     *  server host, so a server switch can't surface another server's rows. */
    val payloadCache: PayloadCacheStore by lazy {
        PayloadCacheStore(
            dao = database.payloadCacheDao(),
            scopeProvider = { SyncScope.scopeId(sessionRepository.baseUrlRaw) },
        )
    }
}

/** The text of an opened calendar file — or null with [tooBig] / unreadable. */
data class PendingIcs(val text: String?, val tooBig: Boolean = false)

/** What the widget asked the Calendar screen to open. */
sealed interface CalendarOpen {
    data object NewEvent : CalendarOpen
    data class ShowEvent(val event: com.kairos.app.data.remote.dto.CalEventDto) : CalendarOpen
    /** New event filled in from elsewhere (a Hockey session), with an event
     *  type to preselect when there is one. */
    /** One event by id on a day (the trip tile's Trip, v0.563). */
    data class ShowEventId(val eventId: String, val dayISO: String) : CalendarOpen
    /** New event on the Backpacking type (Start a… → Backpacking trip, v0.563). */
    data object NewTrip : CalendarOpen
    data class NewFromDraft(
        val draft: com.kairos.app.ui.calendar.IcsDraft,
        val eventTypeId: String? = null,
    ) : CalendarOpen
}
