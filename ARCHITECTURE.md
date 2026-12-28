# Kairos Android app — architecture

Native Kotlin / Jetpack Compose client for the Kairos household dashboard. Talks
only to the versioned REST API (`/api/v1`) in the web repo's `docs/API.md`. The
web app is the source of truth for behaviour and look; the app **mirrors the web
from source** rather than inventing its own UX.

## Stack / build

- AGP 9.4.0, Gradle 9.9.4, Kotlin 2.2.21, Compose BOM 2026.09.00.
- compileSdk / targetSdk 37, minSdk 26, JDK 17. `applicationId com.kairos.app`.
- Retrofit + OkHttp + `retrofit2-kotlinx-serialization-converter`, kotlinx.serialization.
- DataStore (settings + token blob). Room 3 page cache (`data/local/KairosDatabase`).
  Coil (`io.coil-kt:coil-compose:2.7.0`) for avatars. WorkManager, Glance (widget),
  CameraX + ZXing for the invitation QR (no Google Play code there).
- Firebase Cloud Messaging (`firebase-messaging`, started at runtime from the
  server's values; no google-services plugin) for the Kairos notification ping.
- Navigation-Compose type-safe routes. Manual DI (no Hilt).
- Release APK is signed in CI (`.github/workflows/android.yml`) with secrets
  `KEYSTORE_BASE64`, `KEY_ALIAS`, `KEYSTORE_PASSWORD`, `KEY_PASSWORD`
  (KEY_PASSWORD == KEYSTORE_PASSWORD; PKCS12 requires it). R8 minify OFF for now.

## Versioning — bump all three every release

- `app/build.gradle.kts`: `versionCode` (integer, +1) and `versionName` (semver).
- `SessionRepository`: `const val CLIENT_BUILD` — keep equal to `versionCode`.
- `CHANGELOG.md`: user-facing entry at the top.

## Networking (`data/remote`)

- `ApiClient.create(baseUrl, tokenProvider)` builds the Retrofit `ApiService`.
  `normalizeBase` turns the user's bare origin into `<origin>/api/v1/`.
- `AuthInterceptor(tokenProvider)` attaches `Authorization: Bearer <token>` to
  every request when a token is held (no per-method header). `tokenProvider` is
  `{ tokenStore.current() }` — an in-memory read, never a blocking decrypt on the
  network thread.
- JSON is lenient: `ignoreUnknownKeys = true`, `explicitNulls = false`,
  `coerceInputValues = true`. **Every DTO field should have a default** so a
  status-only response (`{ "status": "ok" }`) still deserialises. (See DECISIONS
  — a required `id` once silently broke a refresh.)
- `Response<T>.bodyOrThrow()` maps the `{ error }` envelope to a typed
  `ApiException(ApiError.*)`. `apiCall {}` turns transport failures into
  `ApiError.Network`.
- `ApiClient.resolveUrl(base, path)` resolves a relative URL (e.g. an avatar
  `/api/v1/avatars/x.png`) against the configured origin.

## Auth / session

- `SessionState` sealed interface: `Loading → NeedsSetup → NeedsEnroll → Ready`.
  It drives all top-level UI, which eliminates soft-navigation bypass as a class.
- Device token stored encrypted (Android Keystore AES-256-GCM) via `TokenStore`;
  `tokenStore.current()` is the in-memory copy used by the interceptor and Coil.
- Layered login+code enrollment; passwordless kids use a code alone.
  Credential-version gate: a password change server-side returns
  `reauth_required` (401) → the app shows the reauth screen (device stays enrolled).

## Dependency container (`di/AppContainer`)

Manual container built once in `KairosApp`. Holds `settingsStore`, `tokenStore`,
`sessionRepository`, `navExpanded` (rail state), and `imageLoader` (a Coil
`ImageLoader` whose OkHttp client reuses `AuthInterceptor { tokenStore.current() }`
so avatar requests carry the device token). Reach it in composables with
`rememberContainer()`.

## Navigation

- Routes are `@Serializable` objects/classes in `ui/nav/Routes.kt`.
- `AppRoot` hosts the `NavHost`; add a screen with `composable<Route.X> { ... }`
  and navigate with `navController.navigate(Route.X)` / `popBackStack()`.
- The nav shell is a custom overlay rail (`ui/nav/KairosRail.kt`), not a Material
  drawer: teal panel `#86A0A3`, collapsed 76dp (icons) / expanded 224dp (labels),
  expand state in `AppContainer.navExpanded`. Icons in `KairosIcons.kt` (SVG paths
  ported from the web). Section metadata in `AppSections.kt`.

## Screen pattern (used everywhere — follow it for new sections)

1. **DTOs** in `data/remote/dto/Dtos.kt` (`@Serializable`, all fields defaulted).
2. **ApiService** method (Retrofit) + **SessionRepository** wrapper using
   `runAuthed { requireService().call() }` (handles reauth/401).
3. **ViewModel** with a `StateFlow<XUiState>`; an `init { load() }`, and an
   `act { ... }` helper that runs a mutation then reloads (so the UI refreshes
   without the user re-navigating). Guard reentrancy with a `busy` flag.
4. **Screen** composable: `rememberContainer()` → build the VM via
   `viewModelFactory`; render loading / error / content; pass navigation as
   lambdas from `AppRoot`.

## Pages, not sheets (`ui/common/FullPage.kt`)

Anything you search, fill in or step through is a **full page**: `FullPage`
(a full-screen Dialog holding a Scaffold + TopAppBar, so it looks like a
navigated page) with `PageCard` for the white top card. Small pop-ups
(`AnimatedDialog`) are only for short choices, confirmations, ⓘ, date pickers
and breakdowns (a tapped Workout days square, a muscle's week). Every pop-up
is `AnimatedDialog`, never Material's stock `AlertDialog` (none left since
0.503.0); its content shrinks first so the buttons stay on screen. There are **no
pull-up sheets**: nothing uses `ModalBottomSheet`. Some file names still say
"Sheet" (`AddWorkoutSheet.kt`, `PlanFileSheets.kt`), but they open pages. The
web follows the same rule: `Modal` in `exercise/plan-file-panel.tsx` is a full
page and `Modal small` a centred pop-up. Selects use `RollPicker` or
`OptionPickerOverlay`; the one drop-down left is the endurance "More ▾"
activity menu, kept on purpose so it sits over the page. A form or settings
list goes on `FullPage(card = true)` with its action as a full-width footer
button and Back to cancel (0.664).

## Settings (`ui/settings/SettingsScreen.kt`)

A profile card on top, then grouped rows under `SettingsLabel`:

- **Account:** Password, Devices (`ui/devices/`, with Revoke), Sign out.
- **Look & feel:** Appearance, holding App (theme, colour, clock), Home screen
  widget, and Workout timer.
- **Notifications & reminders:** with `DefaultRemindersCard` inside it.
- **Connected apps:** Concept2.
- **Parents:** class approvals, admins only.
- **Help & about:** How scoring works, Software update, Diagnostics.

A new setting goes into one of these groups, not a new top-level row.

## Images / avatars

- Uploaded avatars are served by the device-authed `GET /api/v1/avatars/[file]`
  (the web's `/api/avatars/*` sits behind Authelia and the app can't reach it).
- `/me` sends `avatarUrl` (relative, `/api/v1/...`), `avatarIcon` (emoji), and
  `avatarPosition` (`"tx ty scale"`). Render with `SubcomposeAsyncImage`
  (`imageLoader = container.imageLoader`, `ContentScale.Crop`) inside a circle,
  falling back to emoji/initials on null/error. Apply `avatarPosition` with a
  `graphicsLayer { scaleX/Y = scale; translationX = tx/100f*size.width; ... }` —
  this mirrors the web's `translate(tx%, ty%) scale(s)` on an `object-cover` image.
- A companion picture arrives as `avatarCompanion { species, stage, image }` and
  is drawn ONLY through `CompanionAvatarArt` (ui/common/PersonAvatar.kt): fitted
  whole at 76% of the circle, no framing. Any new avatar view must check it
  before `avatarUrl`. It is chosen in the gallery (`StagePickerDialog`) via
  `POST /me/avatar/companion`; the session adopts the returned person.

## Theme

**Type matches the web** (`ui/theme/Type.kt`): IBM Plex Sans for text and
Bricolage Grotesque for headings (display, headline, `titleLarge`), from the
web's own font files converted to TTF in `res/font/` (Bricolage cut to 600 and
700). Titles and labels are a step heavier than Material's defaults. Plain
`Text` picks it up through `MaterialTheme`; don't set `fontFamily` per screen.

**Nine colour schemes, eight backgrounds and a light/dark mode, per device**
(`ui/theme/Theme.kt`).
The mode is `SettingsStore.themeMode`: SYSTEM (default; follows the phone),
LIGHT or DARK — the old on/off `dark_mode` key still decides it for anyone who
set it. `widgetPalette(scheme, dark)` hands the home-screen widget the same
colours.
`ThemeScheme` is the enum — TEAL (default), OLIVE, GREEN, BLUE, PURPLE, PINK,
ORANGE, RED, GRAPHITE — resolved from a stored key with `ThemeScheme.fromKey`, and
`KairosTheme(scheme, darkTheme)` picks `lightScheme(p)` / `darkScheme(p)` and
publishes `KairosThemeState.accent` / `.sidebar` / `.dark` for non-Material
surfaces. `MainActivity` reads both from `SettingsStore` and passes them in.
Settings → Appearance also holds the 24-hour clock option. (The "light only,
dark mode deliberately off" rule this file used to carry was superseded when the
Settings epic shipped; the web has the same colours household-wide from
Admin → Appearance.) `BackgroundScheme` (CLASSIC, STONE, MIST, LINEN, SAGE,
LAVENDER, BLUSH, TWOTONE) is chosen separately from the colour, each with a
light and a dark set.

## Grocery and store icons

Items and stores store a short **icon token**, rendered by `GroceryGlyph`
(`ui/groceries/GroceryGlyph.kt`) — the single renderer for both:

- a bare **emoji** → drawn as text;
- **`ic:<name>`** → `GLYPH_DRAWABLES` (five legacy PNGs);
- **`kairos:<slug>`** → `KAIROS_DRAWABLES` → `R.drawable.grocery_<slug>` in
  `res/drawable-nodpi/`. **Hyphens in the slug become underscores** in the
  resource name (`kairos:baby-wipes` → `grocery_baby_wipes`).
- anything else that looks prefixed (`^[a-z]+:`) → **📦**, never the raw token.

Two rules that follow from this: the web server must ship **before** the app when
a new token is introduced (a phone can only draw art it has bundled — otherwise
the user sees 📦), and every entry added to `KAIROS_DRAWABLES` must have a real
PNG bundled or the build fails on an unresolved resource. The web repo's
`DECISIONS.md` holds the token contract and the icon-sheet slicing pipeline.

## Calendar time model (shared with the server — don't improvise here)

The server sends per-day **segments** for layout (`dayISO`, `startMin`, `endMin`,
where `1440` means end-of-day and is *not* a clock value) plus the event's **true
bounds** (`startDayISO`, `startMinExact`, `endDayISO`, `endMinExact`).
`CalendarAddEvent.kt` initialises the editor from the exact bounds when they are
present and falls back to the segment (rolling a `1440` end forward to 00:00 of
the next day) when they aren't — so an overnight event opens whole regardless of
which day was tapped.

- **Midnight is 00:00 on the next day, never 23:59.** Clock state stays 0–1439.
- `TimePickerDialog` clamps input to 0..23:59 as a **crash guard only**
  (`rememberTimePickerState` throws on hour ≥ 24); it is not the time model.
- **All-day is inclusive in the UI, exclusive on the wire**: the editor shows
  Starts and Ends as the first and last covered day, and sends
  `endDate = endDateIso + 1 day` for `allDay`. A timed event sends its real end
  day. Reverse the conversion when loading.
- Save is disabled and the offending field reddens while the end is at or before
  the start; the All-day switch normalises the dates/times rather than leaving a
  zero-length span.

## Calendar file import (`ui/calendar/IcsImport.kt`)

An `.ics` opened or shared into the app becomes a pre-filled New event:
MainActivity's VIEW/SEND filters → the file read on IO (≤1 MB) into
`AppContainer.pendingIcs` + `pendingRoute = "calendar"` → CalendarScreen waits
for its data, parses on `data.timezone`, and opens `AddEventOverlay(importDraft)`
or explains why not. Only a fresh activity imports (not a rotation/restore).
Both `pendingRoute` and `pendingIcs` are consumed only where
`rememberActivityOnScreen()` is true — several MainActivity instances can be
alive, and a stopped one must not take the hand-off.
`IcsImport.kt` is a line-for-line mirror of the web's
`src/lib/calendar/ics-import.ts`; the web repo's `scripts/ics-parity/check.sh`
compiles this file with `kotlinc` and diffs the two over thousands of files.
Never change one without the other and a parity run.

## Scoring (`ui/character/`, `ui/settings/ScoringGuideScreen.kt`)

The phone computes no scoring. `/api/v1/characters` sends the growth row
(`xpCells`, `cellGaps`, `pendingFrom`, `growthLabel`) and `month`; the How
scoring works screen draws `/api/v1/scoring/guide`. Rules: web docs/SCORING.md.

## Hockey (`ui/hockey/`)

A read-only client of `GET /api/v1/hockey`; the server does all the shaping
(web `buildHockeyView`). Add to calendar goes through
`container.pendingCalendarOpen` (`CalendarOpen.NewFromDraft`) to the Calendar's
New event, with the event type preset via `AddEventOverlay(presetEventTypeId)`.
Layout (order, open sections) comes from the server per person; changes are
applied locally, written to the Room page cache and posted to
`/api/v1/hockey/prefs` (queued when offline).

## Places and notifications (`ui/places/`, `data/push/`)

- Places is a WebView of the server's `/places/embed` pages, opened through a
  one-time link from `POST places/web` (see DECISIONS 0.550.0).
- Notifications: `Push.sync` (start of AppRoot) reads `GET push/config`,
  starts Firebase at runtime, registers `POST push/token`, and schedules the
  inbox check; `KairosMessagingService` turns a ping into `Push.checkNow`
  (`InboxWorker` → `GET push/inbox` → the "Places" channel).

## Home-screen widget (`widget/`)

Glance (`androidx.glance:glance-appwidget`). `KairosWidget` draws
`WidgetStore.state`: the last `GET /api/v1/widget` feed (cached in DataStore,
so it draws offline) plus this phone's theme, colour, event style (SOLID/BAR)
and scope (FAMILY/MINE) from Settings → Appearance. The server colours events
exactly as the person's Calendar does (`personalEventRules` on the web) — never
recolour them here. It refreshes every 30 minutes (`updatePeriodMillis`), when
the app is left (`MainActivity.onStop`), after a sync, after an Appearance
change, and on its own button; `KairosWidget.refresh` does nothing when no
widget is placed. Taps open the app through `Notifications.EXTRA_OPEN`:
"calendar" (+ `EXTRA_EVENT`, the event as JSON → `pendingCalendarOpen`),
"tasks", "task:<id>" (→ `highlightTaskId`), "task-new", "calendar-new". A task's
checkbox completes it with `completeTaskFromNotification`, falling back to
`CompleteTaskWorker` offline. The + button is `WidgetAddActivity`, a
see-through activity drawn as a dialog (a widget can't show one itself). Both
header buttons are bare icons (`HeaderButton`): no fill, full-size tap area.
Rules learned the hard way: the launcher REUSES list rows, so every row must
draw the same views with every modifier set both ways (a background left off
in one branch keeps the last row's — stray "today" circles); light/dark is the
widget's own setting (`widgetTheme`, default "APP" = follow the app);
`SizeMode.Exact` + `LocalSize` shrink the header on narrow widgets (the
month is always written in full); the picker
preview is a static `layout/widget_preview.xml` with made-up events
(`previewLayout`, Android 12+) — never real household data.

## No loops, no storms (0.641, after the 0.640.1 refresh burst)

Every change is checked against these:

1. Background work started by an event (a push, a sync, a setting) is
   **unique** in WorkManager (`enqueueUniqueWork`), so a burst of events can
   never pile up runs. Per-item jobs (completing one task) are the exception.
2. A push from the server never makes the app do something that writes back
   in a way that pushes again.
3. Every `while (true)` has a `delay`, does nothing while there's nothing to
   do, and stops with its scope.
4. Writes run through `runAuthed` (on the app scope), never directly in a
   screen's scope, so leaving a screen doesn't cancel them.
5. Slow calls (2 s+) land in the bug report's breadcrumbs (`SlowCallListener`);
   look there first when something feels slow.

## Docs that must stay current

`CHANGELOG.md` every release (it becomes the in-app release notes), `DECISIONS.md`
whenever a guardrail or a model is settled, and this file whenever the stack,
theming, or a cross-cutting model changes. Doc upkeep is part of the release, not
an afterthought — this file claiming "light only" months after dark mode shipped
is what that rule exists to prevent.

## Where things live

- `ui/<section>/` — screens + view models per feature (e.g. `ui/workout/`).
- `ui/workout/MovementSetsScreen.kt` — one planned movement's sets for a day.
  `WorkoutLogScreen.kt` mirrors the web's blocks.ts: `daySections` / `blockKind`
  (sections and order), `opensSetLogger` (the split rule), `dayProgress` and
  `stripState`; keep them in step.
- `MovementSetsScreen.kt` / `MovementSetsViewModel.kt` — a 5/3/1 set (`pct`
  on the target) shows its % and a plates button instead of ×; a DURATION movement's Timer tile opens the conditioning
  timer and `useSeconds` fills the set. `WorkoutLogScreen.kt` — + Conditioning
  (Pick one / Build one / Write your own) and the extras logged that day
  (`conditioningDone`). `BodyMap.kt` — the posterior-hip region shades Deadlift. `CoreDays.kt` — Core days: rotation picker, own core workout editor, the plan line and its Rotation dialog. `HeatView.kt` — the body map's heat view (flame toggle, range chips, key, muscle pop-up), drawn from the server's `heat`. `PlankBench.kt` — core's plank-test benchmark (tiles + chart) from `heat.plank`.
- `data/remote/` offline writes — `OfflineInterceptor` (ApiClient.kt) queues a
  write the server never saw onto `WriteQueue` (never `concept2/sync` or a
  request with `X-Kairos-No-Queue`); `SyncManager` replays it on reconnect,
  on the server coming back, every 15 s while something waits, and on every
  app resume (`MainActivity.onResume`); `NetworkMonitor.isOnline()` is the
  fresh read or the callback-tracked state. `ServerStatusTracker` ("server
  unavailable") is cleared by the next live success, or by `SyncManager`'s
  15 s `meta` probe while it's set; both transitions leave a breadcrumb.
- `ui/workout/WarmupScreens.kt` — warm-up routines: the day's window with
  a Timer on timed steps, the chooser and editor, the plan editor's line, and
  `WarmupsScreen` (all warm-ups, from the Workouts page; web:
  `warmup-window.tsx`).
- `ui/workout/WarmupTimer.kt` — the warm-up countdown: a timed step and the
  timed steps after it, both sides, get-ready and a pause between (web:
  `warmup-timer.tsx`, `warmup-library.ts`).
- `ui/workout/TimerLive.kt` — a running timer outside the app: `TimerLive`
  (what's running, `inPip`), `TimerService` (the foreground notification with
  a live countdown, a Live Update on Android 16+), `PipTimer` (the floating
  window) and the timer's number font and colour (`timerDigits`).
- `ui/workout/ActivityTrack.kt`, `TrackService.kt`, `TrackScreen.kt` — Go
  for a walk, run, ruck or hike (v0.557): the outing and its file
  (`filesDir/track.json`), the GPS foreground service and its notification,
  and the start / live / summary page with `GoForDialog`. Saved through
  `POST workouts/track` (web: `src/lib/workouts/tracked.ts`).
- `ui/workout/TripTrack.kt` — a backpacking trip's GPS (v0.559): `TripTrack`
  (until, mode, unsent points file) and `TripService` (the location service,
  camp question, sending to `places/phone-points`).
- `ui/common/AccentOutlinedButton.kt` — the accent-outlined secondary button.
- `ui/workout/ProgramsScreen.kt` — programs: the running one and its
  end-of-cycle dialog, the chooser (Programs / My plans / Household via
  `PlanLibrary`), and the four-step `ProgramSetup` (web: `program-card.tsx`,
  `my-plans.tsx`).
- `ui/workout/MovementInfo.kt` — ⓘ for a movement: `MovementInfoButton`, the
  how-to dialog, the inline how-to under a picker row, and `watchUrl` (same
  link as the web's `watch.ts`; keep them in step).
- `ui/workout/CardioBlock.kt` — the day's Cardio (entries, how they felt, Add
  cardio, Concept2 check), the Warm-up card and `parseClock` (web:
  `cardio-card.tsx`, `cardio.ts`). `ui/settings/Concept2Screen.kt` — connect
  Concept2 (web: `profile/concept2-form.tsx`).
- `WorkoutLogScreen.kt` `blockKind` / `sectionOrder` / `daySections` mirror the
  web's blocks.ts (`blockKind`, `cleanOrder`, `daySections`, `withCardio`).
- `ui/workout/Timer.kt` (rules, mirrors the web's timer.ts),
  `ConditioningTimer.kt` (the full-screen timer), `ConditioningPicker.kt`
  (`ConditioningPage`: Pick · Generator, with Create new opening the
  HIIT/CrossFit builder; the "pick on the day" card and the monthly benchmark
  card) and `ConditioningCard.kt` (the day's planned conditioning workout).
  `PlanFileSheets.kt` — export, import and household plans as full pages (web
  `plan-file-panel.tsx`).
- `ui/workout/AdditionalPicker.kt` — `logCategoriesFor` (which log
  categories each kind offers).
- `ui/workout/DayTools.kt` (0.585) — the workout day's Train and Tools tiles
  (`DayTiles`), Log another (`LogAnotherPage`), `RoutinesPage` and the free
  Timer (`FreeTimerPage`).
- `ui/workout/TimerKit.kt` (0.585) — one timer for every timer: `TimerFace`
  (Ring or Full color, bar, now/next), `TimerSettings`, `TimerCues`,
  `TimerSettingsSheet`.
- `ui/workout/FamilyWod.kt` — Family WOD: the day card, the board, the
  screen (`FamilyWodScreen`; the person on the device first, nobody selected
  by default) and the parent's edit page (web `family-wod.tsx`).
- `ui/workout/WorkoutPause.kt` — a person's own pause (Sick / Injured /
  Vacation / Other on a range calendar, up to 180 days, plannable ahead) and
  the "set by a parent" line for an admin's pause (web `workout-pause.tsx`).
- `ui/workout/HeatView.kt` — the training heat map's key and
  `TrainDetailDialog` (this week, the reason line, "+N% since you started"),
  all from the server's `training`. The colours are earned on the server
  (`training-heat.ts`); never recompute them here. `HeatGroupSummary` (a
  muscle with no weight charts) reads the server's "12w" range, which is why
  `HeatMapDto.ranges` stays. The old range view was removed in 0.502.0.
- `ui/workout/EnduranceCharts.kt` — Cardio and Conditioning cards and pages;
  `WorkoutChart.kt` — lift rows and a lift's page; `SoreSpots.kt`,
  `AdjustToday.kt` — sore spots and Adjust today.
- Midnight rollover: `AppRoot` bumps `dataRevision` when `LocalDate.now()`
  changes (checked each minute), so a screen left open reloads for the new
  day.
- `ui/calendar/NoteField.kt`, `ui/calendar/IcsImport.kt` — the two rules mirrored
  from the web (`event-notes.ts`, `ics-import.ts`); keep them in step.
- `ui/common/` — `rememberContainer`, shared composables; `OptionPickerOverlay`
  is the one full-screen pick-one list (use it, not a DropdownMenu).
- `data/remote/` — ApiClient, ApiService, AuthInterceptor, dto/Dtos.kt, ApiError.
- `data/session/` — SessionRepository, SessionState.
- `data/secure/` — TokenStore. `data/settings/` — SettingsStore.
