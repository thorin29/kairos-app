package com.kairos.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.kairos.app.data.session.SessionState
import com.kairos.app.di.AppContainer
import com.kairos.app.ui.auth.AuthFlow
import com.kairos.app.ui.auth.JoinScreen
import com.kairos.app.ui.auth.LockScreen
import com.kairos.app.ui.common.LoadingScreen
import com.kairos.app.ui.common.PlaceholderScreen
import com.kairos.app.ui.common.rememberContainer
import androidx.compose.ui.Alignment
import com.kairos.app.ui.common.OfflineBanner
import com.kairos.app.ui.devices.DevicesScreen
import com.kairos.app.ui.home.HomeScreen
import com.kairos.app.ui.home.ChoresDetailScreen
import com.kairos.app.ui.home.BibleTodayScreen
import com.kairos.app.ui.home.SchoolWorkDetailScreen
import com.kairos.app.ui.nav.KairosRail
import com.kairos.app.ui.nav.Route
import com.kairos.app.ui.nav.sectionFor
import com.kairos.app.ui.bible.BibleScreen
import com.kairos.app.ui.calendar.CalendarScreen
import com.kairos.app.ui.chores.ChoresScreen
import com.kairos.app.ui.money.MoneyScreen
import com.kairos.app.ui.groceries.GroceriesScreen
import com.kairos.app.ui.character.CharacterScreen
import com.kairos.app.ui.character.SummaryScreen
import com.kairos.app.ui.character.GalleryScreen
import com.kairos.app.ui.character.CoopScreen
import com.kairos.app.ui.reading.ReadingGoalsScreen
import com.kairos.app.ui.school.SchoolScreen
import com.kairos.app.ui.school.AddSchoolWorkScreen
import com.kairos.app.ui.common.AnimatedDialog
import com.kairos.app.ui.tasks.TasksScreen
import com.kairos.app.ui.tasks.AssignTaskScreen
import com.kairos.app.ui.groceries.AddGroceryScreen
import com.kairos.app.ui.reading.ReadingScreen
import com.kairos.app.ui.games.GamesScreen
import com.kairos.app.ui.hockey.HockeyScreen
import com.kairos.app.ui.reauth.ReauthScreen
import com.kairos.app.ui.setup.SetupScreen
import com.kairos.app.ui.workout.WorkoutLogScreen
import com.kairos.app.ui.workout.MovementSetsScreen
import com.kairos.app.ui.workout.ProgramsScreen
import com.kairos.app.ui.calendar.CalendarAddClassScreen
import com.kairos.app.ui.workout.BrowseWorkoutsScreen
import com.kairos.app.ui.workout.CreatePersonalWorkoutScreen
import com.kairos.app.ui.workout.EditPlanScreen
import com.kairos.app.ui.workout.SavedPlansScreen
import com.kairos.app.ui.workout.WarmupsScreen
import com.kairos.app.ui.workout.RotationScreen
import com.kairos.app.ui.workout.RecentWorkoutsScreen
import com.kairos.app.ui.workout.WeightCalculatorScreen
import com.kairos.app.ui.workout.WorkoutsScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The single auth gate. It watches [SessionState] and shows exactly one of:
 * setup (no server), enroll (no token), reauth (password changed), or the
 * authenticated app. Losing the token flips state and swaps back automatically.
 */
@Composable
fun AppRoot(container: AppContainer) {
    val session = container.sessionRepository
    val state by session.state.collectAsState()
    val joinToken by container.pendingJoinToken.collectAsState()

    // Android 17 Local Network Protection: a returning user whose saved server is
    // a LAN address needs ACCESS_LOCAL_NETWORK before the app can reach it. Ask
    // once on launch when the stored address is local and we don't have it yet,
    // then re-run the connection once it's granted. Public servers never match.
    val localNetCtx = androidx.compose.ui.platform.LocalContext.current
    val localNetScope = rememberCoroutineScope()
    val localNetLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) localNetScope.launch { session.bootstrap() }
    }
    LaunchedEffect(Unit) {
        val url = container.settingsStore.currentBaseUrl()
        if (com.kairos.app.data.remote.LocalNetwork.needsPermission(localNetCtx, url)) {
            localNetLauncher.launch(com.kairos.app.data.remote.LocalNetwork.PERMISSION)
        }
    }
    LaunchedEffect(state) {
        com.kairos.app.data.diag.Breadcrumbs.drop("session=${state::class.simpleName}")
    }

    // Show the branded splash for at least ~2s on launch, even when the session
    // resolves instantly, so the logo + καιρός is actually seen. Only once per
    // run of the app (0.686.0): coming back to it, the screen Android rebuilt
    // opens straight away, so the screen you were on is restored, not Home.
    var minSplashDone by remember { mutableStateOf(SplashShown.done) }
    LaunchedEffect(Unit) {
        if (!minSplashDone) kotlinx.coroutines.delay(2000)
        SplashShown.done = true
        minSplashDone = true
    }

    val s = state
    if (!minSplashDone || s is SessionState.Loading) {
        LoadingScreen()
        return
    }

    when (s) {
        is SessionState.Loading -> LoadingScreen()
        is SessionState.NeedsSetup -> AuthSurface { SetupScreen() }
        is SessionState.NeedsEnroll -> AuthSurface {
            val jt = joinToken
            if (jt != null) {
                JoinScreen(token = jt, onCancel = { container.pendingJoinToken.value = null })
            } else {
                AuthFlow()
            }
        }
        is SessionState.Locked -> AuthSurface { LockScreen(person = s.person) }
        is SessionState.NeedsReauth -> AuthSurface { ReauthScreen(person = s.person) }
        is SessionState.DeviceInvalid -> AuthSurface {
            val jt = joinToken
            if (jt != null) {
                JoinScreen(token = jt, onCancel = { container.pendingJoinToken.value = null })
            } else {
                AuthFlow(reconnectPerson = s.person)
            }
        }
        is SessionState.Ready -> AuthenticatedApp(person = s.person)
    }
}

/** Pre-enrollment screens are main screens, not background-behind-cards views,
 *  so they sit on the white surface color like the app's other full screens. */
@Composable
private fun AuthSurface(content: @Composable () -> Unit) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        content()
    }
}

/** Cross-fade length for screen changes; matches the drawer's 220ms feel. */
private const val NAV_FADE_MS = 180

private val COLLAPSED_WIDTH = 76.dp
private val EXPANDED_WIDTH = 224.dp

/**
 * The authenticated area. The rail slides straight in from the left (rounded on
 * the top-right, full-height under the status bar); the content behind blurs and dims, and a subtle scrim over the status-bar strip keeps the system icons
 * readable. Opens collapsed; expanding sticks for the session.
 */
@Composable
private fun AuthenticatedApp(person: com.kairos.app.data.remote.dto.PersonDto) {
    val navController = rememberNavController()
    // Durable nav diagnostics: every destination change logs the new route and the
    // full back stack (route short-names only, never user data). A future "white
    // screen" report then points at an exact destination in logcat, and shows
    // whether Home is actually behind a Home-detail screen (the shared-ViewModel
    // assumption). Filter logcat by tag "KairosNav".
    DisposableEffect(navController) {
        val listener = androidx.navigation.NavController.OnDestinationChangedListener { c, dest, _ ->
            val here = dest.route?.substringAfterLast('.')?.substringBefore('/')
            val stack = c.currentBackStack.value.mapNotNull {
                it.destination.route?.substringAfterLast('.')?.substringBefore('/')
            }
            android.util.Log.i("KairosNav", "dest=$here backstack=$stack")
            com.kairos.app.data.diag.Breadcrumbs.drop("nav dest=$here backstack=$stack")
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose { navController.removeOnDestinationChangedListener(listener) }
    }
    val scope = rememberCoroutineScope()
    val container = rememberContainer()

    var confirmSignOut by remember { mutableStateOf(false) }
    val expanded by container.navExpanded.collectAsState()
    val online by container.networkMonitor.online.collectAsState()
    val pendingWrites by container.syncManager.pendingCount.collectAsState()
    val syncing by container.syncManager.syncing.collectAsState()
    val syncRevision by container.syncManager.revision.collectAsState()
    val updateInfo by container.updateChecker.available.collectAsState()
    val pendingRoute by container.pendingRoute.collectAsState()
    val refreshing by com.kairos.app.data.remote.RefreshTracker.active.collectAsState()
    val serverUnavailable by com.kairos.app.data.remote.ServerStatusTracker.unavailable.collectAsState()
    var selectedKey by remember { mutableStateOf("home") }
    val drawerState = androidx.compose.material3.rememberDrawerState(
        androidx.compose.material3.DrawerValue.Closed,
    )
    val drawerScope = rememberCoroutineScope()
    // Which drawer sections to hide, from the server (the web sidebar's rule).
    // Cached, so it's right offline; re-asked on start, after a sync, and each
    // time the drawer opens, so connecting ice-time shows Hockey straight away.
    val navHidden by container.settingsStore.navHidden.collectAsState(initial = emptySet())
    fun refreshNav() {
        drawerScope.launch {
            runCatching { container.sessionRepository.loadNav() }
                .onSuccess { container.settingsStore.setNavHidden(it.hidden) }
        }
    }
    LaunchedEffect(Unit) { refreshNav() }
    fun openDrawer() {
        refreshNav()
        drawerScope.launch { drawerState.open() }
    }
    fun closeDrawer() { drawerScope.launch { drawerState.close() } }
    LaunchedEffect(Unit) { container.updateChecker.check() }
    // Back to the app from the background (0.600): look again, at most every
    // 15 minutes, so a new release shows up without waiting for the 2-hourly
    // background check.
    val appLifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val updateScope = rememberCoroutineScope()
    DisposableEffect(appLifecycle) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME && container.updateChecker.dueFor(15 * 60_000L)) {
                updateScope.launch { container.updateChecker.check() }
            }
        }
        appLifecycle.lifecycle.addObserver(obs)
        onDispose { appLifecycle.lifecycle.removeObserver(obs) }
    }
    // Kairos notifications (v0.550): register this phone with the server's
    // Firebase (or fall back to regular checks), and collect anything waiting.
    LaunchedEffect(Unit) {
        com.kairos.app.data.push.Push.sync(context = container.appContext)
        com.kairos.app.data.push.Push.checkNow(context = container.appContext)
        runCatching { com.kairos.app.data.notifications.NotifySync.run(context = container.appContext) }
    }

    // The app tour (v0.513): the whole tour on first use, then only what's new
    // after an update (when tips are on). Remembered per person on this phone.
    val tourTips by container.settingsStore.tourTips(person.id).collectAsState(initial = true)
    // Seen when it ends (Done or Skip). A tour cut short by the app closing
    // picks up at the same stop on the next open (v0.518).
    fun startTour(stops: List<com.kairos.app.ui.tour.TourStop>, kind: String = "full", at: Int = 0) {
        com.kairos.app.ui.tour.Tour.start(
            list = stops,
            onFinish = {
                scope.launch {
                    container.settingsStore.setTourSeen(person.id, com.kairos.app.ui.tour.TOUR_VERSION)
                    container.settingsStore.setTourAt(person.id, null)
                }
            },
            kind = kind,
            at = at,
        )
    }
    LaunchedEffect(person.id) {
        val store = container.settingsStore
        val seen = store.tourSeen(person.id)
        val tips = store.tourTips(person.id).first()
        val hidden = store.navHidden.first()
        val resume = store.tourAt(person.id)
        if (resume != null) {
            val kind = resume.substringBefore(":")
            val stopId = resume.substringAfter(":")
            val stops = if (kind == "new") {
                com.kairos.app.ui.tour.newStops(seen = seen, tips = true, hidden = hidden)
            } else {
                com.kairos.app.ui.tour.fullTour(hidden)
            }
            if (stops.isNotEmpty()) {
                kotlinx.coroutines.delay(800)
                startTour(stops, kind, stops.indexOfFirst { it.id == stopId }.coerceAtLeast(0))
                return@LaunchedEffect
            }
            store.setTourAt(person.id, null)
        }
        val stops = com.kairos.app.ui.tour.tourFor(seen = seen, tips = tips, hidden = hidden)
        if (stops.isNotEmpty()) {
            kotlinx.coroutines.delay(800)
            startTour(stops, if (seen == 0) "full" else "new")
        } else if (seen in 1 until com.kairos.app.ui.tour.TOUR_VERSION) {
            store.setTourSeen(person.id, com.kairos.app.ui.tour.TOUR_VERSION)
        }
    }

    // Bump each time we come back to Home from another destination, so Home can
    // reload the day. Reliable under our drawer nav, where ON_RESUME doesn't fire.
    val currentEntry by navController.currentBackStackEntryAsState()
    var homeRefresh by remember { mutableStateOf(0) }
    var wasAwayFromHome by remember { mutableStateOf(false) }
    val homeRouteName = remember { Route.Home::class.qualifiedName }
    // The rail's highlight is derived from where we actually ARE, not from the
    // last sidebar tap. Back (gesture or button) pops the stack without going
    // through go(), which used to leave the section you left still highlighted
    // while you sat on Home.
    val sectionRouteName = remember { Route.Section::class.qualifiedName }
    LaunchedEffect(currentEntry) {
        // A page opened from a section (Action items, a workout) belongs to the
        // nearest section below it in the stack (0.633): back from Shopping to
        // Action items lights Home again, not Shopping.
        val owner = navController.currentBackStack.value.lastOrNull { e ->
            val r = e.destination.route
            r == homeRouteName || (sectionRouteName != null && r?.startsWith(sectionRouteName) == true)
        } ?: return@LaunchedEffect
        if (owner.destination.route == homeRouteName) selectedKey = "home"
        else owner.arguments?.getString("key")?.let { selectedKey = it }
    }

    // Swiping anywhere opens the menu — except on the calendar, where every view
    // is a horizontal pager and the swipe belongs to day/week paging. There the
    // logo button opens it, as before.
    val gesturesEnabled = !(
        sectionRouteName != null &&
            currentEntry?.destination?.route?.startsWith(sectionRouteName) == true &&
            currentEntry?.arguments?.getString("key") == "calendar"
        )

    LaunchedEffect(currentEntry) {
        val isHome = currentEntry?.destination?.route == homeRouteName
        if (isHome) {
            if (wasAwayFromHome) {
                homeRefresh++
                wasAwayFromHome = false
            }
        } else if (currentEntry != null) {
            wasAwayFromHome = true
        }
    }

    // Any queue change (a write queued, or one synced) or a sync pass reconciles
    // the visible screens: they reload and re-derive from the durable queue, so an
    // offline change always shows even if an optimistic in-VM update was missed.
    var dataRevision by remember { mutableStateOf(0) }
    // The day turns over (v0.497): an app left open past midnight — the wall
    // tablet — reloads every screen, so "today" is today. Checked each minute
    // while the app runs.
    LaunchedEffect(Unit) {
        var day = java.time.LocalDate.now()
        while (true) {
            kotlinx.coroutines.delay(60_000)
            val now = java.time.LocalDate.now()
            if (now != day) {
                day = now
                dataRevision++
                homeRefresh++
            }
        }
    }
    LaunchedEffect(syncRevision, pendingWrites) {
        if (syncRevision > 0 || pendingWrites > 0) {
            dataRevision++
            homeRefresh++
        }
    }
    val notifCtx = androidx.compose.ui.platform.LocalContext.current
    // A walk, run or ruck still going when the app was closed (v0.557).
    LaunchedEffect(Unit) {
        com.kairos.app.ui.workout.ActivityTrack.restore(notifCtx)
        // A backpacking trip's GPS (v0.559): carry on, and send what's waiting.
        com.kairos.app.ui.workout.TripTrack.restore(notifCtx)
        // Share my location (v0.594): running again if it was on.
        com.kairos.app.data.share.ShareLocation.restore(notifCtx)
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.kairos.app.ui.workout.TripTrack.flush(notifCtx)
        }
    }
    LaunchedEffect(dataRevision) {
        if (dataRevision > 0) {
            com.kairos.app.data.notifications.NotificationWorker.enqueueOnce(notifCtx)
            // Offline changes just synced: the home-screen widget catches up
            // too, once the burst settles (0.643.6): a new revision within
            // 5 seconds restarts this, so a burst is one widget fetch.
            kotlinx.coroutines.delay(5_000)
            com.kairos.app.widget.KairosWidget.refresh(notifCtx)
        }
    }
    // After a sync drains the queue (e.g. a color change made offline), re-fetch
    // the person so the drawer ring and profile reflect it.
    LaunchedEffect(syncRevision) {
        if (syncRevision > 0) {
            container.sessionRepository.refreshPerson()
            refreshNav()
        }
    }

    // The blur needs a 0..1 "how open is it". The stock drawer owns the panel's
    // real position, but that property is experimental and has moved between
    // Material3 releases, so this follows the drawer's TARGET on the same 220ms
    // curve the panel uses. Identical on a tap; on a slow drag the blur runs on
    // its own timer rather than tracking the finger exactly.
    val drawerOpen = drawerState.targetValue == androidx.compose.material3.DrawerValue.Open
    val openProgress by animateFloatAsState(
        targetValue = if (drawerOpen) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "navOpen",
    )
    val railWidth by animateDpAsState(
        targetValue = if (expanded) EXPANDED_WIDTH else COLLAPSED_WIDTH,
        animationSpec = tween(durationMillis = 200),
        label = "railWidth",
    )

    // Drawer breadcrumbs: so a future white-screen trail shows whether the freeze
    // lines up with opening or closing the menu (its animated scrim layer).
    LaunchedEffect(drawerOpen) {
        com.kairos.app.data.diag.Breadcrumbs.drop(if (drawerOpen) "drawer=open" else "drawer=closed")
    }

    fun go(route: Route, key: String) {
        selectedKey = key
        closeDrawer()
        navController.navigate(route) {
            // NOTE: do NOT add saveState/restoreState here. Every sidebar section
            // shares one Route.Section destination (differing only by argument),
            // so restoreState keys off that single destination and brings back the
            // first-visited section instead of the tapped one — which breaks
            // navigation entirely. Instant-return needs per-section destinations
            // or persistent ViewModel scopes first (tracked under offline-first).
            popUpTo(Route.Home)
            launchSingleTop = true
        }
    }

    /**
     * A link from one page to another section (0.633): Action items → Shopping,
     * Workouts → Calendar, "See all" → Chores. Unlike go() (the menu, which
     * starts over from Home), this stacks the section on top, so Back returns
     * to the page the link was on. No launchSingleTop: every section shares
     * one destination, so it would swap the page underneath instead.
     */
    fun push(key: String) {
        closeDrawer()
        navController.navigate(Route.Section(key))
    }

    // Each tour stop opens its page (or the menu) before pointing at it.
    val tourStop = com.kairos.app.ui.tour.Tour.current
    LaunchedEffect(tourStop?.id) {
        val st = tourStop ?: return@LaunchedEffect
        // Where the tour is, in case the app closes before it ends.
        container.settingsStore.setTourAt(person.id, "${com.kairos.app.ui.tour.Tour.kind}:${st.id}")
        val section = st.section
        when {
            st.where == "rail" -> {
                // Not go(): it closes the drawer, which raced this open and won,
                // so the Settings stop showed Home with the menu shut (v0.516).
                if (currentEntry?.destination?.route != homeRouteName) {
                    selectedKey = "home"
                    navController.navigate(Route.Home) {
                        popUpTo(Route.Home)
                        launchSingleTop = true
                    }
                    kotlinx.coroutines.delay(150)
                }
                drawerState.open()
            }
            st.where == "home" -> go(Route.Home, "home")
            st.where == "settings" -> {
                closeDrawer()
                if (currentEntry?.destination?.route != Route.Settings::class.qualifiedName) {
                    navController.navigate(Route.Settings) {
                        popUpTo(Route.Home)
                        launchSingleTop = true
                    }
                }
            }
            section != null -> go(Route.Section(section), section)
        }
    }

    // A notification tap (or other launch intent) can ask to open a section.
    // Only an on-screen activity takes it: an older, stopped MainActivity shares
    // pendingRoute and would otherwise consume it out of sight.
    val onScreen = com.kairos.app.ui.common.rememberActivityOnScreen()
    LaunchedEffect(pendingRoute, onScreen) {
        if (!onScreen) return@LaunchedEffect
        // An SOS alert (0.601): straight to the finder for that person.
        val sosFor = pendingRoute?.takeIf { it.startsWith("sos:") }?.removePrefix("sos:")
        if (!sosFor.isNullOrBlank()) {
            navController.navigate(Route.Finder(userId = sosFor))
            container.pendingRoute.value = null
            return@LaunchedEffect
        }
        when (pendingRoute) {
            "calendar" -> {
                go(Route.Section("calendar"), "calendar")
                container.pendingRoute.value = null
            }
            "tasks" -> {
                go(Route.Section("tasks"), "tasks")
                container.pendingRoute.value = null
            }
            // A walk, run or ruck (v0.557): the notification (open, Finish) and
            // the long-press shortcuts.
            "track", "track-finish", "track:walk", "track:run", "track:ruck", "track:hike" -> {
                val p = pendingRoute ?: ""
                if (p == "track-finish") com.kairos.app.ui.workout.ActivityTrack.finish(notifCtx)
                val going = com.kairos.app.ui.workout.ActivityTrack.session.value != null
                val kind = if (going) "" else p.substringAfter("track:", "")
                if (going || kind.isNotBlank()) {
                    go(Route.Section("workouts"), "workouts")
                    navController.navigate(Route.Track(kind))
                }
                container.pendingRoute.value = null
            }
            "places", "money", "workouts", "chores" -> {
                val key = pendingRoute ?: "home"
                go(Route.Section(key), key)
                container.pendingRoute.value = null
            }
            "home" -> {
                go(Route.Home, "home")
                container.pendingRoute.value = null
            }
            "update" -> {
                navController.navigate(Route.SettingsUpdate)
                container.pendingRoute.value = null
            }
            // The "Sharing location with family" notification (v0.594).
            "share-location" -> {
                navController.navigate(Route.SettingsShareLocation)
                container.pendingRoute.value = null
            }
            // From the home-screen widget's + chooser.
            "task-new" -> {
                go(Route.Section("tasks"), "tasks")
                navController.navigate(Route.AssignTask)
                container.pendingRoute.value = null
            }
            "calendar-new" -> {
                container.pendingCalendarOpen.value = com.kairos.app.di.CalendarOpen.NewEvent
                go(Route.Section("calendar"), "calendar")
                container.pendingRoute.value = null
            }
            else -> {
                // A widget task tap: "task:<id>" opens Tasks with that task
                // pointed out.
                val r = pendingRoute
                if (r != null && r.startsWith("task:")) {
                    container.highlightTaskId.value = r.removePrefix("task:")
                    go(Route.Section("tasks"), "tasks")
                    container.pendingRoute.value = null
                }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        // The stock drawer owns open/close, the drag, the scrim, Back, and focus
        // containment. The rail composable itself is unchanged — it is simply the
        // drawer's panel now instead of a Box we positioned by hand.
        androidx.compose.material3.ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = gesturesEnabled,
            scrimColor = Color.Black.copy(alpha = 0.28f),
            drawerContent = {
                KairosRail(
                    modifier = Modifier.fillMaxHeight().width(railWidth),
                    expanded = expanded,
                    person = person,
                    selectedKey = selectedKey,
                    activeLabel = sectionFor(selectedKey).label,
                    onSection = { section ->
                        if (section.key == "home") go(Route.Home, "home")
                        else go(Route.Section(section.key), section.key)
                    },
                    hiddenKeys = navHidden,
                    onToggleExpanded = { container.setNavExpanded(!expanded) },
                    onLogoClick = { closeDrawer() },
                    onSignOut = { confirmSignOut = true },
                    onOpenSettings = {
                        closeDrawer()
                        navController.navigate(Route.Settings)
                    },
                    updateAvailable = updateInfo != null,
                    onOpenUpdate = {
                        closeDrawer()
                        navController.navigate(Route.SettingsUpdate)
                    },
                )
            },
        ) {
        // Content — blurred while the menu is open. The blur modifier is attached
        // ONLY while the drawer is open or animating (openProgress > 0), so the
        // extra graphics layer exists for that ~220ms and is released the moment
        // the drawer settles closed. It used to be attached permanently, which
        // held the layer for the whole session with nothing to blur — the prime
        // suspect for the intermittent white screen.
        Box(
            Modifier
                .fillMaxSize()
                .then(if (openProgress > 0f) Modifier.blur(radius = (openProgress * 6f).dp) else Modifier),
        ) {
            // Navigation 2.10's default pop transition scales the outgoing screen
            // down toward its centre as the back gesture progresses, which on a
            // full-screen app reads as the whole app imploding — the same shape as
            // the system's leaving-the-app animation. A plain cross-fade still
            // follows the finger (predictive back drives whatever transitions are
            // set) without implying you are exiting.
            NavHost(
                navController = navController,
                startDestination = Route.Home,
                enterTransition = { fadeIn(animationSpec = tween(NAV_FADE_MS)) },
                exitTransition = { fadeOut(animationSpec = tween(NAV_FADE_MS)) },
                popEnterTransition = { fadeIn(animationSpec = tween(NAV_FADE_MS)) },
                popExitTransition = { fadeOut(animationSpec = tween(NAV_FADE_MS)) },
                // A back GESTURE takes a different branch inside NavHost: it calls
                // predictivePopEnter/ExitTransition, not popEnter/popExit. Setting
                // only the latter (0.351.0) left every gesture on the Material
                // default, which scales the outgoing screen toward its centre.
                // These two are the ones that run on a swipe.
                predictivePopEnterTransition = { fadeIn(animationSpec = tween(NAV_FADE_MS)) },
                predictivePopExitTransition = { fadeOut(animationSpec = tween(NAV_FADE_MS)) },
            ) {
                composable<Route.Home> {
                    HomeScreen(
                        person = person,
                        onOpenDrawer = { openDrawer() },
                        onLogWorkout = { date -> navController.navigate(Route.WorkoutLog(date)) },
                        onOpenMoney = { go(Route.Section("money"), "money") },
                        onAssignTask = { navController.navigate(Route.AssignTask) },
                        onOpenChores = { navController.navigate(Route.HomeChores) },
                        onOpenReading = { go(Route.Section("reading"), "reading") },
                        onOpenSchoolWork = { navController.navigate(Route.HomeSchoolWork) },
                        onOpenBibleToday = { navController.navigate(Route.BibleToday) },
                        onOpenCoop = { navController.navigate(Route.Coop) },
                        onOpenPrograms = { navController.navigate(Route.ProgramsBuild) },
                        refreshKey = homeRefresh,
                        onOpenGroceries = { go(Route.Section("groceries"), "groceries") },
                        onOpenTasks = { navController.navigate(Route.HomeTasks) },
                        onOpenActions = { navController.navigate(Route.HomeActions) },
                    )
                }
                composable<Route.Section> { entry ->
                    val key = entry.toRoute<Route.Section>().key
                    if (key == "workouts") {
                        // Bumped by Programs on the way back: a program rewrites the plan.
                        val programsChanged by entry.savedStateHandle
                            .getStateFlow("programsChanged", 0)
                            .collectAsState()
                        WorkoutsScreen(
                            onOpenDrawer = { openDrawer() },
                            onLogWorkout = { date -> navController.navigate(Route.WorkoutLog(date)) },
                            onOpenRecent = { navController.navigate(Route.RecentWorkouts) },
                            onOpenCalculator = { navController.navigate(Route.WeightCalculator()) },
                            onOpenBrowse = { navController.navigate(Route.BrowseWorkouts) },
                            onOpenCreatePersonal = { navController.navigate(Route.CreatePersonalWorkout) },
                            onOpenWarmups = { navController.navigate(Route.Warmups) },
                            onOpenEditPlan = { navController.navigate(Route.EditPlan) },
                            onOpenPrograms = { navController.navigate(Route.Programs) },
                            onChangeProgram = { navController.navigate(Route.ProgramsChange) },
                            onBuildPlan = { navController.navigate(Route.ProgramsBuild) },
                            onPlanNext = { navController.navigate(Route.ProgramsPlan) },
                            onOpenSavedPlans = { navController.navigate(Route.SavedPlans) },
                            onAddProgram = { navController.navigate(Route.ProgramsAdd) },
                            onTryProgram = { key -> navController.navigate(Route.ProgramsStart(key = key)) },
                            refreshKey = dataRevision + programsChanged,
                            onOpenFamilyWod = { navController.navigate(Route.FamilyWod) },
                            onOpenPause = { navController.navigate(Route.WorkoutPause) },
                            onStartTrack = { kind ->
                                // Backpacking trip (v0.563): the calendar's New event on the Backpacking type.
                                if (kind == "backpack") {
                                    container.pendingCalendarOpen.value = com.kairos.app.di.CalendarOpen.NewTrip
                                    push("calendar")
                                } else {
                                    navController.navigate(Route.Track(kind))
                                }
                            },
                            onOpenMap = { push("places") },
                            onOpenTripEvent = { id, day ->
                                container.pendingCalendarOpen.value = com.kairos.app.di.CalendarOpen.ShowEventId(eventId = id, dayISO = day)
                                push("calendar")
                            },
                        )
                    } else if (key == "bible") {
                        BibleScreen(onOpenDrawer = { openDrawer() }, refreshKey = dataRevision)
                    } else if (key == "chores") {
                        ChoresScreen(onOpenDrawer = { openDrawer() })
                    } else if (key == "calendar") {
                        CalendarScreen(
                            onOpenDrawer = { openDrawer() },
                            refreshKey = dataRevision,
                            onAddClass = { rid, subj, sm, em, day, loc, sw ->
                                navController.navigate(Route.AddClass(rid, subj, sm, em, day, loc, sw))
                            },
                        )
                    } else if (key == "money") {
                        MoneyScreen(onOpenDrawer = { openDrawer() }, refreshKey = dataRevision)
                    } else if (key == "reading") {
                        ReadingScreen(onOpenDrawer = { openDrawer() }, refreshKey = dataRevision)
                    } else if (key == "games") {
                        GamesScreen(onOpenDrawer = { openDrawer() }, refreshKey = dataRevision)
                    } else if (key == "hockey") {
                        HockeyScreen(
                            onOpenDrawer = { openDrawer() },
                            // Add opens the calendar's New event, filled in.
                            onAdd = { draft, typeId ->
                                container.pendingCalendarOpen.value =
                                    com.kairos.app.di.CalendarOpen.NewFromDraft(draft = draft, eventTypeId = typeId)
                                push("calendar")
                            },
                            refreshKey = dataRevision,
                        )
                    } else if (key == "places") {
                        com.kairos.app.ui.places.PlacesScreen(
                            onOpenDrawer = { openDrawer() },
                            onFind = { id -> navController.navigate(Route.Finder(userId = id)) },
                        )
                    } else if (key == "tasks") {
                        TasksScreen(
                            onOpenDrawer = { openDrawer() },
                            onOpenAssign = { navController.navigate(Route.AssignTask) },
                            onEditTask = { id -> navController.navigate(Route.EditTask(id)) },
                            refreshKey = dataRevision,
                        )
                    } else if (key == "school") {
                        SchoolScreen(
                            onOpenDrawer = { openDrawer() },
                            onOpenAdd = { navController.navigate(Route.AddSchool) },
                            refreshKey = dataRevision,
                        )
                    } else if (key == "characters") {
                        CharacterScreen(
                            person = person,
                            onOpenDrawer = { openDrawer() },
                            onOpenGallery = { navController.navigate(Route.Gallery) },
                            onOpenCoop = { navController.navigate(Route.Coop) },
                        )
                    } else if (key == "summary") {
                        SummaryScreen(
                            onOpenDrawer = { openDrawer() },
                            onOpenCoop = { navController.navigate(Route.Coop) },
                        )
                    } else if (key == "groceries") {
                        GroceriesScreen(
                            onOpenDrawer = { openDrawer() },
                            onAddItem = { navController.navigate(Route.AddGrocery) },
                            meId = person.id,
                            canDeleteAny = person.kind == "PARENT" || person.role == "ADMIN",
                            refreshKey = dataRevision,
                        )
                    } else {
                        PlaceholderScreen(title = sectionFor(key).label, onOpenDrawer = { openDrawer() })
                    }
                }
                composable<Route.Programs> {
                    // Back to Workouts either way, and have it reload: starting or
                    // ending a program rewrites the plan, and maxes may have changed.
                    val back: () -> Unit = {
                        navController.previousBackStackEntry?.savedStateHandle?.let { h ->
                            h["programsChanged"] = (h.get<Int>("programsChanged") ?: 0) + 1
                        }
                        navController.popBackStack()
                    }
                    ProgramsScreen(
                        onBack = back,
                        onDone = back,
                        onEditPlan = {
                            back()
                            navController.navigate(Route.EditPlan)
                        },
                        onOpenRotation = { navController.navigate(Route.Rotation) },
                    )
                }
                composable<Route.ProgramsChange> {
                    val back: () -> Unit = {
                        navController.previousBackStackEntry?.savedStateHandle?.let { h ->
                            h["programsChanged"] = (h.get<Int>("programsChanged") ?: 0) + 1
                        }
                        navController.popBackStack()
                    }
                    ProgramsScreen(
                        onBack = back,
                        onDone = back,
                        startPicking = true,
                        onEditPlan = {
                            back()
                            navController.navigate(Route.EditPlan)
                        },
                        onOpenRotation = { navController.navigate(Route.Rotation) },
                        onBuildOwn = {
                            back()
                            navController.navigate(Route.EditPlan)
                        },
                    )
                }
                composable<Route.ProgramsStart> { entry ->
                    val back: () -> Unit = {
                        navController.previousBackStackEntry?.savedStateHandle?.let { h ->
                            h["programsChanged"] = (h.get<Int>("programsChanged") ?: 0) + 1
                        }
                        navController.popBackStack()
                    }
                    ProgramsScreen(
                        onBack = back,
                        onDone = back,
                        startPicking = true,
                        startKey = entry.toRoute<Route.ProgramsStart>().key,
                        onEditPlan = {
                            back()
                            navController.navigate(Route.EditPlan)
                        },
                    )
                }
                composable<Route.ProgramsPlan> {
                    val back: () -> Unit = {
                        navController.previousBackStackEntry?.savedStateHandle?.let { h ->
                            h["programsChanged"] = (h.get<Int>("programsChanged") ?: 0) + 1
                        }
                        navController.popBackStack()
                    }
                    ProgramsScreen(
                        onBack = back,
                        onDone = back,
                        onEditPlan = {
                            back()
                            navController.navigate(Route.EditPlan)
                        },
                        startPlanning = true,
                    )
                }
                composable<Route.ProgramsRebuild> {
                    // Back on Your plan, which reloads with the new plan.
                    val rebuilt: () -> Unit = {
                        navController.previousBackStackEntry?.savedStateHandle?.let { h ->
                            h["planChanged"] = (h.get<Int>("planChanged") ?: 0) + 1
                        }
                        navController.popBackStack()
                    }
                    ProgramsScreen(
                        onBack = { navController.popBackStack() },
                        onDone = rebuilt,
                        onEditPlan = rebuilt,
                        startBuilding = true,
                        rebuild = true,
                    )
                }
                composable<Route.ProgramsBuild> {
                    val back: () -> Unit = {
                        navController.previousBackStackEntry?.savedStateHandle?.let { h ->
                            h["programsChanged"] = (h.get<Int>("programsChanged") ?: 0) + 1
                        }
                        navController.popBackStack()
                    }
                    ProgramsScreen(
                        onBack = back,
                        onDone = back,
                        onEditPlan = {
                            back()
                            navController.navigate(Route.EditPlan)
                        },
                        startBuilding = true,
                    )
                }
                composable<Route.ProgramsAdd> {
                    val back: () -> Unit = {
                        navController.previousBackStackEntry?.savedStateHandle?.let { h ->
                            h["programsChanged"] = (h.get<Int>("programsChanged") ?: 0) + 1
                        }
                        navController.popBackStack()
                    }
                    ProgramsScreen(onBack = back, onDone = back, startAdding = true)
                }
                composable<Route.ProgramsEdit> { entry ->
                    ProgramsScreen(
                        editProgramId = entry.toRoute<Route.ProgramsEdit>().programId,
                        onBack = { navController.popBackStack() },
                        onDone = {
                            // The plan page reloads: the program rewrote the plan.
                            navController.previousBackStackEntry?.savedStateHandle?.let { h ->
                                h["planChanged"] = (h.get<Int>("planChanged") ?: 0) + 1
                            }
                            navController.popBackStack()
                        },
                        startEditing = true,
                    )
                }
                composable<Route.SavedPlans> {
                    SavedPlansScreen(onBack = { navController.popBackStack() })
                }
                composable<Route.Track> { entry ->
                    com.kairos.app.ui.workout.TrackScreen(
                        activity = entry.toRoute<Route.Track>().activity,
                        onBack = { navController.popBackStack() },
                        onSaved = {
                            navController.popBackStack()
                            homeRefresh++
                        },
                    )
                }
                composable<Route.Warmups> {
                    WarmupsScreen(onBack = { navController.popBackStack() })
                }
                composable<Route.RecentWorkouts> {
                    RecentWorkoutsScreen(onBack = { navController.popBackStack() })
                }
                composable<Route.FamilyWod> {
                    com.kairos.app.ui.workout.FamilyWodScreen(
                        onBack = { navController.popBackStack() },
                        onEdit = { navController.navigate(it) },
                    )
                }
                composable<Route.FamilyWodEdit> { entry ->
                    com.kairos.app.ui.workout.FamilyWodEditScreen(
                        args = entry.toRoute<Route.FamilyWodEdit>(),
                        onBack = { navController.popBackStack() },
                        onSaved = {
                            // The day it came from reloads (v0.490).
                            navController.previousBackStackEntry?.savedStateHandle?.set("familyChanged", (System.currentTimeMillis() % 1_000_000L).toInt())
                            navController.popBackStack()
                        },
                    )
                }
                composable<Route.WorkoutPause> {
                    com.kairos.app.ui.workout.WorkoutPauseScreen(onBack = { navController.popBackStack() })
                }
                composable<Route.WeightCalculator> { entry ->
                    val calc = entry.toRoute<Route.WeightCalculator>()
                    val forLog = calc.forLog
                    WeightCalculatorScreen(
                        useLabel = calc.useLabel,
                        startTotal = calc.startTotal,
                        startBar = calc.bar,
                        onBack = { navController.popBackStack() },
                        onUseWeight = if (forLog) {
                            { w ->
                                navController.previousBackStackEntry
                                    ?.savedStateHandle?.set("useWeight", w)
                                navController.popBackStack()
                            }
                        } else null,
                    )
                }
                composable<Route.BrowseWorkouts> {
                    BrowseWorkoutsScreen(onBack = { navController.popBackStack() })
                }
                composable<Route.CreatePersonalWorkout> {
                    CreatePersonalWorkoutScreen(onBack = { navController.popBackStack() })
                }
                composable<Route.EditPlan> { entry ->
                    val planChanged by entry.savedStateHandle
                        .getStateFlow("planChanged", 0)
                        .collectAsState()
                    EditPlanScreen(
                        refreshKey = planChanged,
                        onBack = { navController.popBackStack() },
                        onOpenRotation = { navController.navigate(Route.Rotation) },
                        onEditProgram = { id -> navController.navigate(Route.ProgramsEdit(programId = id)) },
                        onRebuild = { navController.navigate(Route.ProgramsRebuild) },
                    )
                }
                composable<Route.AddGrocery> {
                    AddGroceryScreen(
                        parentEntry = navController.previousBackStackEntry,
                        onClose = { navController.popBackStack() },
                    )
                }
                composable<Route.HomeChores> {
                    ChoresDetailScreen(
                        parentEntry = navController.previousBackStackEntry,
                        onBack = { navController.popBackStack() },
                        onOpenAll = { push("chores") },
                    )
                }
                composable<Route.HomeActions> {
                    com.kairos.app.ui.home.ActionItemsScreen(
                        parentEntry = navController.previousBackStackEntry,
                        onBack = { navController.popBackStack() },
                        onOpenGroceries = { push("groceries") },
                        onOpenMoney = { push("money") },
                        onOpenCoop = { navController.navigate(Route.Coop) },
                        onOpenWorkouts = { push("workouts") },
                        onPlanNext = { navController.navigate(Route.ProgramsPlan) },
                    )
                }
                composable<Route.HomeTasks> {
                    com.kairos.app.ui.home.TasksTodayScreen(
                        parentEntry = navController.previousBackStackEntry,
                        onBack = { navController.popBackStack() },
                        onOpenAll = { push("tasks") },
                    )
                }
                composable<Route.BibleToday> {
                    BibleTodayScreen(
                        onBack = { homeRefresh++; navController.popBackStack() },
                        onOpenPlans = { push("bible") },
                    )
                }
                composable<Route.HomeSchoolWork> {
                    SchoolWorkDetailScreen(
                        parentEntry = navController.previousBackStackEntry,
                        onBack = { navController.popBackStack() },
                        onAdd = { navController.navigate(Route.AddSchool) },
                    )
                }
                composable<Route.Settings> {
                    com.kairos.app.ui.settings.SettingsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenAppearance = { navController.navigate(Route.SettingsAppearance) },
                        onOpenProfile = { navController.navigate(Route.SettingsProfile) },
                        onOpenNotifications = { navController.navigate(Route.SettingsNotifications) },
                        person = person,
                        onOpenUpdate = { navController.navigate(Route.SettingsUpdate) },
                        onOpenDiagnostics = { navController.navigate(Route.SettingsDiagnostics) },
                        onOpenScoring = { navController.navigate(Route.SettingsScoring) },
                        onOpenPassword = { navController.navigate(Route.SettingsPassword) },
                        onOpenConcept2 = { navController.navigate(Route.SettingsConcept2) },
                        onOpenWorkoutTimes = { navController.navigate(Route.SettingsWorkoutTimes) },
                        onOpenShareLocation = { navController.navigate(Route.SettingsShareLocation) },
                        // Devices had a screen but no way in (v0.501); Sign out
                        // asks the same "Sign out?" as the side rail.
                        onOpenDevices = { navController.navigate(Route.Devices) },
                        onSignOut = { confirmSignOut = true },
                        updateAvailable = updateInfo != null,
                        onTakeTour = {
                            scope.launch {
                                startTour(com.kairos.app.ui.tour.fullTour(container.settingsStore.navHidden.first()))
                            }
                        },
                        tourTips = tourTips,
                        onToggleTourTips = { scope.launch { container.settingsStore.setTourTips(person.id, !tourTips) } },
                    )
                }
                composable<Route.SettingsAppearance> {
                    com.kairos.app.ui.settings.AppearanceScreen(onBack = { navController.popBackStack() })
                }
                composable<Route.SettingsPassword> {
                    com.kairos.app.ui.settings.PasswordScreen(onBack = { navController.popBackStack() })
                }
                composable<Route.SettingsWorkoutTimes> {
                    com.kairos.app.ui.workout.UsualTimesScreen(onBack = { navController.popBackStack() })
                }
                composable<Route.SettingsConcept2> {
                    com.kairos.app.ui.settings.Concept2Screen(onBack = { navController.popBackStack() })
                }
                composable<Route.SettingsScoring> {
                    com.kairos.app.ui.settings.ScoringGuideScreen(onBack = { navController.popBackStack() })
                }
                composable<Route.SettingsDiagnostics> {
                    com.kairos.app.ui.settings.DiagnosticsScreen(onBack = { navController.popBackStack() })
                }
                composable<Route.SettingsProfile> {
                    com.kairos.app.ui.settings.ProfileScreen(person = person, onBack = { navController.popBackStack() })
                }
                composable<Route.SettingsNotifications> {
                    com.kairos.app.ui.settings.NotificationsScreen(onBack = { navController.popBackStack() })
                }
                composable<Route.SettingsUpdate> {
                    com.kairos.app.ui.settings.UpdateScreen(onBack = { navController.popBackStack() })
                }
                composable<Route.Finder> { entry ->
                    val r = entry.toRoute<Route.Finder>()
                    com.kairos.app.ui.places.FinderScreen(userId = r.userId, onBack = { navController.popBackStack() })
                }
                composable<Route.SettingsShareLocation> {
                    com.kairos.app.ui.settings.ShareLocationScreen(onBack = { navController.popBackStack() })
                }
                composable<Route.SettingsReminders> {
                    com.kairos.app.ui.settings.DefaultRemindersScreen(onBack = { navController.popBackStack() })
                }
                composable<Route.Gallery> {
                    GalleryScreen(onBack = { navController.popBackStack() })
                }
                composable<Route.Coop> {
                    CoopScreen(onBack = { navController.popBackStack() })
                }
                composable<Route.ReadingGoals> {
                    ReadingGoalsScreen(onBack = { navController.popBackStack() })
                }
                composable<Route.AddSchool> {
                    AddSchoolWorkScreen(
                        parentEntry = navController.previousBackStackEntry,
                        onClose = { navController.popBackStack() },
                    )
                }
                composable<Route.AssignTask> {
                    AssignTaskScreen(
                        parentEntry = navController.previousBackStackEntry,
                        onClose = { homeRefresh++; navController.popBackStack() },
                    )
                }
                composable<Route.EditTask> { entry ->
                    AssignTaskScreen(
                        parentEntry = navController.previousBackStackEntry,
                        editTaskId = entry.toRoute<Route.EditTask>().taskId,
                        onClose = { homeRefresh++; navController.popBackStack() },
                    )
                }
                composable<Route.Rotation> {
                    RotationScreen(onBack = { navController.popBackStack() })
                }
                composable<Route.Devices> {
                    DevicesScreen(onBack = { navController.popBackStack() })
                }
                composable<Route.WorkoutLog> { entry ->
                    val usedWeight by entry.savedStateHandle
                        .getStateFlow<String?>("useWeight", null)
                        .collectAsState()
                    val setsSaved by entry.savedStateHandle
                        .getStateFlow("setsSaved", false)
                        .collectAsState()
                    val familyChanged by entry.savedStateHandle
                        .getStateFlow("familyChanged", 0)
                        .collectAsState()
                    val programsChanged by entry.savedStateHandle
                        .getStateFlow("programsChanged", 0)
                        .collectAsState()
                    WorkoutLogScreen(
                        onStartTrack = { kind ->
                            if (kind == "backpack") {
                                container.pendingCalendarOpen.value = com.kairos.app.di.CalendarOpen.NewTrip
                                push("calendar")
                            } else {
                                navController.navigate(Route.Track(kind))
                            }
                        },
                        date = entry.toRoute<Route.WorkoutLog>().date,
                        onDone = { navController.popBackStack() },
                        onOpenCalculator = { navController.navigate(Route.WeightCalculator(forLog = true)) },
                        usedWeight = usedWeight,
                        onWeightConsumed = { entry.savedStateHandle["useWeight"] = null },
                        onOpenSets = { route -> navController.navigate(route) },
                        onOpenCore = { route -> navController.navigate(route) },
                        setsSaved = setsSaved,
                        onSetsConsumed = { entry.savedStateHandle["setsSaved"] = false },
                        onWriteOwn = { navController.navigate(Route.CreatePersonalWorkout) },
                        onEditPlan = { navController.navigate(Route.EditPlan) },
                        onOpenPrograms = { navController.navigate(Route.ProgramsChange) },
                        onOpenFamilyWod = { d -> navController.navigate(Route.FamilyWodEdit(date = d)) },
                        familyChanged = familyChanged,
                        onWhatsNext = { navController.navigate(Route.Programs) },
                        programsChanged = programsChanged,
                    )
                }
                composable<Route.CoreWorkout> { entry ->
                    val r = entry.toRoute<Route.CoreWorkout>()
                    val usedWeight by entry.savedStateHandle
                        .getStateFlow<String?>("useWeight", null)
                        .collectAsState()
                    com.kairos.app.ui.workout.CoreWorkoutScreen(
                        date = r.date,
                        plannedWorkoutId = r.plannedWorkoutId,
                        title = r.title,
                        moves = com.kairos.app.ui.workout.decodeCoreMoves(r.moves),
                        late = r.late,
                        note = r.note,
                        onDone = {
                            navController.previousBackStackEntry?.savedStateHandle?.set("setsSaved", true)
                            navController.popBackStack()
                        },
                        onOpenCalculator = { label, total, bar ->
                            navController.navigate(Route.WeightCalculator(forLog = true, useLabel = label, startTotal = total, bar = bar))
                        },
                        usedWeight = usedWeight,
                        onWeightConsumed = { entry.savedStateHandle["useWeight"] = null },
                    )
                }
                composable<Route.MovementSets> { entry ->
                    val r = entry.toRoute<Route.MovementSets>()
                    val usedWeight by entry.savedStateHandle
                        .getStateFlow<String?>("useWeight", null)
                        .collectAsState()
                    MovementSetsScreen(
                        date = r.date,
                        plannedWorkoutId = r.plannedWorkoutId,
                        slotId = r.slotId,
                        name = r.name,
                        metric = r.metric,
                        unit = r.unit,
                        late = r.late,
                        onDone = {
                            navController.previousBackStackEntry?.savedStateHandle?.set("setsSaved", true)
                            navController.popBackStack()
                        },
                        onOpenCalculator = { label, total, bar ->
                            navController.navigate(Route.WeightCalculator(forLog = true, useLabel = label, startTotal = total, bar = bar))
                        },
                        usedWeight = usedWeight,
                        onWeightConsumed = { entry.savedStateHandle["useWeight"] = null },
                        onOpenPrograms = { navController.navigate(Route.Programs) },
                    )
                }
                composable<Route.AddClass> { entry ->
                    val r = entry.toRoute<Route.AddClass>()
                    CalendarAddClassScreen(
                        replaceEventId = r.replaceEventId,
                        prefill = com.kairos.app.ui.calendar.ClassPrefill(
                            subject = r.subject,
                            startMin = r.startMin,
                            endMin = r.endMin,
                            day = r.day,
                            location = r.location,
                            sharedWith = r.sharedWith.split(",").filter { it.isNotBlank() },
                        ),
                        onDone = { navController.popBackStack() },
                    )
                }
            }
        }
        }

        // Back closes the menu instead of navigating the screen behind it. This
        // sits AFTER the drawer on purpose: back handlers are dispatched
        // last-registered-first, and NavHost registers its own when it composes,
        // so a handler declared earlier would keep losing to it.
        BackHandler(enabled = drawerState.isOpen) { closeDrawer() }

        // Subtle darker shade over the status-bar strip while the menu is open,
        // for icon readability over the blurred content. Sits above the drawer.
        if (openProgress > 0.001f) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(Color.Black.copy(alpha = 0.18f * openProgress)),
            )
        }

        if (confirmSignOut) {
            AnimatedDialog(
                onDismissRequest = { confirmSignOut = false },
                title = "Sign out?",
                confirmButton = {
                    TextButton(onClick = {
                        confirmSignOut = false
                        closeDrawer()
                        com.kairos.app.ui.calendar.CalendarSnapshot.clear()
                        com.kairos.app.ui.common.ScreenSnapshots.clearAll()
                        com.kairos.app.ui.places.PlacesWeb.drop()
                        scope.launch {
                            runCatching { container.payloadCache.clearAll() }
                            container.sessionRepository.signOut()
                        }
                    }) { Text("Sign out") }
                },
                dismissButton = {
                    TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") }
                },
            ) {
                Text("You'll need your password and a device code to sign in again on this phone.")
            }
        }

        if (refreshing > 0) {
            LinearProgressIndicator(
                Modifier.fillMaxWidth().align(Alignment.TopCenter),
            )
        }

        OfflineBanner(online = online, serverUnavailable = serverUnavailable && online, pending = pendingWrites, syncing = syncing, modifier = Modifier.align(Alignment.BottomCenter))

        // Over everything, the menu included.
        com.kairos.app.ui.tour.TourOverlay(isParent = person.kind == "PARENT" || person.role == "ADMIN")
    }
}


/** The launch splash has been shown this run of the app (0.686.0). */
internal object SplashShown {
    @Volatile
    var done = false
}
